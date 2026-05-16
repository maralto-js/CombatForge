package com.nemonicrp.combat.listeners;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.DebugRateLimiter;
import com.nemonicrp.combat.util.LevelUtil;
import io.lumine.mythic.lib.api.item.NBTItem;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDamageListener implements Listener {

    private final PluginConfig config;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final DebugRateLimiter debugRateLimiter = new DebugRateLimiter();

    private final Map<UUID, ItemStack> recentBows = new ConcurrentHashMap<>();
    private static final Gson GSON = new Gson();
    private static final Type MOD_LIST_TYPE =
        new TypeToken<List<Map<String, Object>>>() {}.getType();

    public PlayerDamageListener(PluginConfig config, NemonicCombatPlugin plugin, CombatStats stats, MythicMobsHook mythicHook) {
        this.config = config;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
    }

    private static final java.util.Set<Material> RANGED_MATERIALS = java.util.Set.of(
        Material.BOW, Material.CROSSBOW
    );

    // Capture the bow used to shoot so we can read its stats on arrow impact
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack bow = event.getBow();
        if (bow == null) return;
        recentBows.put(player.getUniqueId(), bow.clone());
        if (config.isDebugDamagePlayer()) {
            NBTItem nbt = NBTItem.get(bow);
            String modsJson = nbt.hasTag("NEMONICORB_MODS") ? nbt.getString("NEMONICORB_MODS") : "(none)";
            plugin.getLogger().info(String.format(
                "[NemoBow] ITEM_ID='%s' NEMONICORB_MODS=%s",
                nbt.getString("MMOITEMS_ITEM_ID"),
                modsJson.length() > 120 ? modsJson.substring(0, 120) + "..." : modsJson
            ));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        recentBows.remove(event.getPlayer().getUniqueId());
    }

    // Melee: roda em LOWEST — attack-damage do MMOItems já está no evento via atributo Minecraft
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerMeleeMob(EntityDamageByEntityEvent event) {
        if (!config.isPlayerDamageEnabled()) return;
        if (!(event.getDamager() instanceof Player attacker)) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity victim) || victim instanceof Player) return;

        // Arco e crossbow vanilla não devem causar dano melee
        Material held = attacker.getInventory().getItemInMainHand().getType();
        if (RANGED_MATERIALS.contains(held)) {
            event.setCancelled(true);
            return;
        }

        applyPlayerRatio(event, attacker, victim, "melee", 0);
    }

    // Projétil: roda em HIGH — depois do MMOItems/MythicLib sobrescrever event.getDamage() em NORMAL
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerProjectileMob(EntityDamageByEntityEvent event) {
        if (!config.isPlayerDamageEnabled()) return;

        Entity damager = event.getDamager();
        if (!(damager instanceof Projectile proj)) return;

        ProjectileSource shooter = proj.getShooter();
        if (!(shooter instanceof Player attacker)) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity victim) || victim instanceof Player) return;

        // Para bows vanilla com NemonicOrb, MythicLib não processa projectile-damage
        // pois o item não está registrado no MMOItems. Lemos o JSON NEMONICORB_MODS
        // diretamente e somamos os stats relevantes para flechas.
        double extraDamage = getUnregisteredBowExtraDamage(recentBows.remove(attacker.getUniqueId()));

        applyPlayerRatio(event, attacker, victim, "ranged", extraDamage);
    }

    /**
     * Lê os modificadores NemonicOrb do JSON NEMONICORB_MODS na bow e retorna
     * o bônus de dano flat a ser somado antes do ratio.
     *
     * Stats aplicados (todos flat, igual ao DpsCalculator do NemonicOrb):
     *   attack-damage, weapon-damage, physical-damage, magic-damage
     *   projectile-damage (não está no DPH mas faz sentido para flechas)
     *   fire/ice/lightning/earth/water/wind-damage (ElementalEffectListener
     *   do NemonicOrb ignora projéteis — aplicamos aqui manualmente)
     *
     * Itens registrados no MMOItems (MMOITEMS_ITEM_ID não vazio) são pulados —
     * MythicLib já os processa em NORMAL.
     */
    private double getUnregisteredBowExtraDamage(ItemStack bow) {
        if (bow == null || bow.getType() == Material.AIR) return 0;
        NBTItem nbt = NBTItem.get(bow);
        String itemId = nbt.getString("MMOITEMS_ITEM_ID");
        if (itemId != null && !itemId.isEmpty()) return 0;
        if (!nbt.hasTag("NEMONICORB_MODS")) return 0;
        String modsJson = nbt.getString("NEMONICORB_MODS");
        if (modsJson == null || modsJson.isEmpty()) return 0;
        try {
            List<Map<String, Object>> mods = GSON.fromJson(modsJson, MOD_LIST_TYPE);
            double extra = 0;
            for (var mod : mods) {
                if (!(mod.get("stats") instanceof Map<?, ?> statMap)) continue;
                // Flat — mesma lógica do DpsCalculator (modDamage += value)
                extra += extractStat(statMap, "attack-damage");
                extra += extractStat(statMap, "weapon-damage");
                extra += extractStat(statMap, "physical-damage");
                extra += extractStat(statMap, "magic-damage");
                extra += extractStat(statMap, "projectile-damage");
                // Elementais — ElementalEffectListener pula projéteis; aplicamos aqui
                extra += extractStat(statMap, "fire-damage");
                extra += extractStat(statMap, "ice-damage");
                extra += extractStat(statMap, "lightning-damage");
                extra += extractStat(statMap, "earth-damage");
                extra += extractStat(statMap, "water-damage");
                extra += extractStat(statMap, "wind-damage");
            }
            return extra;
        } catch (Exception e) {
            plugin.getLogger().warning("[NemonicCombat] Falha ao ler NEMONICORB_MODS: " + e.getMessage());
            return 0;
        }
    }

    private static double extractStat(Map<?, ?> stats, String key) {
        Object val = stats.get(key);
        return val instanceof Number n ? n.doubleValue() : 0;
    }

    private void applyPlayerRatio(EntityDamageByEntityEvent event, Player attacker, LivingEntity victim, String type, double extraDamage) {
        int playerLevel = LevelUtil.getPlayerLevel(attacker);
        int mobLevel = LevelUtil.getMobLevel(victim);
        if (playerLevel < 1 || mobLevel < 1) return;

        double ratio = Math.pow((double) playerLevel / (double) mobLevel, PluginConfig.PLAYER_DAMAGE_EXPONENT);
        ratio = Math.max(config.getPlayerRatioMin(), Math.min(config.getPlayerRatioMax(), ratio));
        event.setDamage((event.getDamage() + extraDamage) * ratio);
        stats.incrementPlayerHits();

        if (config.isDebugDamagePlayer() && debugRateLimiter.canLog(config.getDebugRateLimit())) {
            String mobName = (mythicHook != null && mythicHook.isMythicMob(victim))
                ? mythicHook.getMythicMobId(victim).orElse(victim.getType().name())
                : victim.getType().name();
            plugin.getLogger().info(String.format(
                "[NemoPDmg] %s Lv.%d -> %s Lv.%d | %s | ratio=%.2f | extra=%.1f | damage=%.1f",
                attacker.getName(), playerLevel, mobName, mobLevel, type, ratio, extraDamage, event.getDamage()
            ));
        }
    }

}
