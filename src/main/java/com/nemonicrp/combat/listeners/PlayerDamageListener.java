package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.DebugRateLimiter;
import com.nemonicrp.combat.util.LevelUtil;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.projectiles.ProjectileSource;

public class PlayerDamageListener implements Listener {

    private final PluginConfig config;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final DebugRateLimiter debugRateLimiter = new DebugRateLimiter();

    public PlayerDamageListener(PluginConfig config, NemonicCombatPlugin plugin, CombatStats stats, MythicMobsHook mythicHook) {
        this.config = config;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerDamageMob(EntityDamageByEntityEvent event) {
        if (!config.isPlayerDamageEnabled()) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity victim) || victim instanceof Player) return;

        Player attacker;
        Entity damager = event.getDamager();
        if (damager instanceof Player p) {
            attacker = p;
        } else if (damager instanceof Projectile proj) {
            // getShooter() retorna ProjectileSource — não é diretamente um Entity
            ProjectileSource shooter = proj.getShooter();
            if (shooter instanceof Player p) {
                attacker = p;
            } else {
                return;
            }
        } else {
            return;
        }

        int playerLevel = LevelUtil.getPlayerLevel(attacker);
        int mobLevel = LevelUtil.getMobLevel(victim);
        if (playerLevel < 1 || mobLevel < 1) return;

        double ratio = Math.pow((double) playerLevel / (double) mobLevel, PluginConfig.PLAYER_DAMAGE_EXPONENT);
        ratio = Math.max(config.getPlayerRatioMin(), Math.min(config.getPlayerRatioMax(), ratio));
        event.setDamage(event.getDamage() * ratio);
        stats.incrementPlayerHits();

        if (config.isDebugDamagePlayer() && debugRateLimiter.canLog(config.getDebugRateLimit())) {
            String mobName = (mythicHook != null && mythicHook.isMythicMob(victim))
                ? mythicHook.getMythicMobId(victim).orElse(victim.getType().name())
                : victim.getType().name();
            plugin.getLogger().info(String.format(
                "[NemoPDmg] %s Lv.%d -> %s Lv.%d | ratio=%.2f | damage=%.1f",
                attacker.getName(), playerLevel, mobName, mobLevel, ratio, event.getDamage()
            ));
        }
    }

}
