package com.combatforge.listeners;

import com.combatforge.CombatForgePlugin;
import com.combatforge.config.PluginConfig;
import com.combatforge.hooks.MythicMobsHook;
import com.combatforge.integration.NemonicOrbBowStats;
import com.combatforge.util.CombatStats;
import com.combatforge.util.DebugRateLimiter;
import com.combatforge.util.LevelUtil;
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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDamageListener implements Listener {

    private final PluginConfig config;
    private final CombatForgePlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final DebugRateLimiter debugRateLimiter = new DebugRateLimiter();

    private final Map<UUID, ItemStack> recentBows = new ConcurrentHashMap<>();

    // NemonicOrb integration (optional). Null when disabled or MythicLib absent.
    // Remove this field and its two use sites for a public build.
    private final NemonicOrbBowStats bowStats;

    public PlayerDamageListener(PluginConfig config, CombatForgePlugin plugin, CombatStats stats, MythicMobsHook mythicHook) {
        this.config = config;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
        boolean mythicLib = plugin.getServer().getPluginManager().isPluginEnabled("MythicLib")
            || plugin.getServer().getPluginManager().isPluginEnabled("MythicMobs");
        this.bowStats = (mythicLib && config.isNemonicOrbBowStats()) ? new NemonicOrbBowStats() : null;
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
        if (config.isDebugDamagePlayer() && bowStats != null) {
            plugin.getLogger().info("[CFBow] " + bowStats.debugString(bow));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        recentBows.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerBowMeleePlayer(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof Player)) return;
        Material held = attacker.getInventory().getItemInMainHand().getType();
        if (RANGED_MATERIALS.contains(held)) {
            event.setCancelled(true);
        }
    }

    // HIGHEST: runs after MythicLib (NORMAL) and other damage plugins (HIGH).
    // The level ratio is the last transformation, scaling total damage (base + class bonuses).
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerMeleeMob(EntityDamageByEntityEvent event) {
        if (!config.isPlayerDamageEnabled()) return;
        if (!(event.getDamager() instanceof Player attacker)) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity victim) || victim instanceof Player) return;

        // Vanilla bow and crossbow must not deal melee damage
        Material held = attacker.getInventory().getItemInMainHand().getType();
        if (RANGED_MATERIALS.contains(held)) {
            event.setCancelled(true);
            return;
        }

        applyPlayerRatio(event, attacker, victim, "melee", 0);
    }

    // HIGHEST: same reasoning as melee - the level ratio is the last transformation.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerProjectileMob(EntityDamageByEntityEvent event) {
        if (!config.isPlayerDamageEnabled()) return;

        Entity damager = event.getDamager();
        if (!(damager instanceof Projectile proj)) return;

        ProjectileSource shooter = proj.getShooter();
        if (!(shooter instanceof Player attacker)) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity victim) || victim instanceof Player) return;

        // Optional NemonicOrb bow stats. Use .get() (not .remove()): Crossbow Multishot
        // fires 3 arrows from one shot; the entry is cleared on quit or on the next shot.
        double extraDamage = bowStats != null
            ? bowStats.extraDamage(recentBows.get(attacker.getUniqueId())) : 0;

        applyPlayerRatio(event, attacker, victim, "ranged", extraDamage);
    }

    private void applyPlayerRatio(EntityDamageByEntityEvent event, Player attacker, LivingEntity victim, String type, double extraDamage) {
        if (config.isWorldDisabled(attacker.getWorld())) return;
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
                "[CFPDmg] %s Lv.%d -> %s Lv.%d | %s | ratio=%.2f | extra=%.1f | damage=%.1f",
                attacker.getName(), playerLevel, mobName, mobLevel, type, ratio, extraDamage, event.getDamage()
            ));
        }
    }

}
