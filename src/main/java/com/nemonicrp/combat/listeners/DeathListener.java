package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.MobsConfig;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.MobUtil;
import com.nemonicrp.combat.util.XpFloatingTextHandler;
import com.nemonicrp.combat.util.XpTracker;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;

public class DeathListener implements Listener {

    private final Set<String> warnedMythicIds = ConcurrentHashMap.newKeySet();
    // Populated in onDamage (mob alive, hook reliable) and consumed in onMobDeath.
    // Fixes MythicMobs deregistering at LOWEST priority before our MONITOR handler runs.
    private final ConcurrentHashMap<UUID, Optional<String>> mythicIdCache = new ConcurrentHashMap<>();

    private final PluginConfig config;
    private final MobsConfig mobsConfig;
    private final XpTracker xpTracker;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final XpFloatingTextHandler floatingText;

    public DeathListener(PluginConfig config, MobsConfig mobsConfig, XpTracker xpTracker,
                         NemonicCombatPlugin plugin, CombatStats stats, MythicMobsHook mythicHook,
                         XpFloatingTextHandler floatingText) {
        this.config = config;
        this.mobsConfig = mobsConfig;
        this.xpTracker = xpTracker;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
        this.floatingText = floatingText;
    }

    public void clearWarnedMythicIds() {
        warnedMythicIds.clear();
    }

    public void invalidateMythicCache(UUID mobId) {
        mythicIdCache.remove(mobId);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!config.isXpEnabled()) return;
        if (event.getEntity() instanceof Player) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity mob)) return;

        Player player;
        Entity damager = event.getDamager();
        if (damager instanceof Player p) {
            player = p;
        } else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            player = p;
        } else {
            return;
        }

        mythicIdCache.computeIfAbsent(mob.getUniqueId(), k ->
            mythicHook.isMythicMob(mob) ? mythicHook.getMythicMobId(mob) : Optional.empty()
        );

        xpTracker.addDamage(mob.getUniqueId(), player.getUniqueId(), event.getDamage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity mob = event.getEntity();
        UUID mobId = mob.getUniqueId();
        if (!config.isXpEnabled()) return;
        if (mob instanceof Player) return;

        Map<UUID, Double> damageMap = xpTracker.popDamage(mobId);

        Optional<String> cached = mythicIdCache.remove(mobId);
        final boolean isMythic = cached != null ? cached.isPresent() : mythicHook.isMythicMob(mob);
        final String mythicId  = cached != null ? cached.orElse(null)
                                                : (isMythic ? mythicHook.getMythicMobId(mob).orElse(null) : null);

        if (damageMap == null || damageMap.isEmpty()) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }
        if (MobUtil.isPassiveMob(mob.getType())) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }

        if (isMythic) {
            if (mythicId != null && mobsConfig.isMythicKnown(mythicId)) {
                if (!mobsConfig.isMythicEnabled(mythicId)) {
                    LevelUtil.invalidateMobLevel(mobId);
                    return;
                }
            } else {
                if (mythicId != null && warnedMythicIds.add(mythicId)) {
                    plugin.getLogger().warning("[MobsConfig] MythicMob '" + mythicId
                        + "' nao esta em mobs.yml — usando config vanilla de " + mob.getType().name() + ".");
                }
                if (!mobsConfig.isVanillaEnabled(mob.getType())) {
                    LevelUtil.invalidateMobLevel(mobId);
                    return;
                }
            }
        } else if (!mobsConfig.isVanillaEnabled(mob.getType())) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }

        int baseXp = MobUtil.getMobBaseXp(isMythic, mythicId, mob, mobsConfig);
        int mobLevel = LevelUtil.getMobLevel(mob);
        double quality = MobUtil.getMobQuality(isMythic, mythicId, mob, mobsConfig);
        LevelUtil.invalidateMobLevel(mobId);

        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalDamage <= 0.0) return;

        stats.incrementKillsTracked();
        Location textLoc = mob.getLocation().add(0.0, 1.2, 0.0);
        final String mobDisplayName = (isMythic && mythicId != null) ? mythicId : mob.getType().name();

        for (Map.Entry<UUID, Double> entry : damageMap.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) continue;

            double proportion = entry.getValue() / totalDamage;
            int playerLevel = LevelUtil.getPlayerLevel(player);
            int xp = calcXp(baseXp, mobLevel, playerLevel, quality, proportion);

            if (Bukkit.getPluginManager().isPluginEnabled("MMOCore")) {
                boolean ok = Bukkit.dispatchCommand(
                    Bukkit.getConsoleSender(),
                    "mmocore admin exp give " + player.getName() + " main " + xp
                );
                if (!ok) {
                    plugin.getLogger().warning("[NemoXP] dispatch falhou para " + player.getName()
                        + " (mob=" + mobDisplayName + " xp=" + xp + ")");
                }
            } else {
                plugin.getLogger().warning("[NemoXP] MMOCore inativo — XP perdido para "
                    + player.getName() + " (" + xp + " xp)");
            }

            stats.addXpDistributed(xp);

            if (config.isDebugXp()) {
                plugin.getLogger().info(String.format(
                    "[NemoXP] %s +%d xp | mob=%s lv.%d player lv.%d base=%d Q=%.1f prop=%.2f",
                    player.getName(), xp, mobDisplayName, mobLevel, playerLevel, baseXp, quality, proportion
                ));
            }

            String playerName = player.getName();
            int finalXp = xp;
            double finalQuality = quality;
            Bukkit.getScheduler().runTaskLater((Plugin) plugin, () ->
                floatingText.spawn(textLoc, finalXp, finalQuality, playerName), 1L);
        }
    }

    private int calcXp(int base, int mobLevel, int playerLevel, double quality, double proportion) {
        double ratio = Math.pow((double) mobLevel / (double) playerLevel, PluginConfig.XP_RATIO_EXPONENT);
        ratio = Math.max(config.getXpRatioMin(), Math.min(config.getXpRatioMax(), ratio));
        int xp = (int) Math.floor((double) base * ratio * quality * proportion);
        return Math.max(config.getXpPerKillMin(), Math.min(config.getXpPerKillMax(), xp));
    }
}
