package com.combatforge.listeners;

import com.combatforge.CombatForgePlugin;
import com.combatforge.config.MobsConfig;
import com.combatforge.config.PluginConfig;
import com.combatforge.hooks.MythicMobsHook;
import com.combatforge.util.CombatStats;
import com.combatforge.util.DebugRateLimiter;
import com.combatforge.util.LevelUtil;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Slime;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.projectiles.ProjectileSource;

public class MobDamageListener
implements Listener {
    private final PluginConfig config;
    private final MobsConfig mobsConfig;
    private final CombatForgePlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final DebugRateLimiter debugRateLimiter = new DebugRateLimiter();

    public MobDamageListener(PluginConfig config, MobsConfig mobsConfig, CombatForgePlugin plugin, CombatStats stats, MythicMobsHook mythicHook) {
        this.config = config;
        this.mobsConfig = mobsConfig;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
    }

    private double resolveDamageMult(LivingEntity mob, boolean ranged) {
        if (mythicHook != null && mythicHook.isMythicMob(mob)) {
            String id = mythicHook.getMythicMobId(mob).orElse(null);
            if (id != null && mobsConfig.isMythicKnown(id)) {
                // Mob explicitly configured under mythic-mobs: use its own multiplier.
                return ranged ? mobsConfig.getMythicRangedDamageMult(id)
                              : mobsConfig.getMythicMeleeDamageMult(id);
            }
            // MythicMob with no mythic-mobs entry: inherit the vanilla EntityType
            // multiplier instead of falling back to the "default" entry (mult=1.0).
        }
        return ranged ? mobsConfig.getVanillaRangedDamageMult(mob.getType())
                      : mobsConfig.getVanillaMeleeDamageMult(mob.getType());
    }

    // HIGHEST makes CombatForge the last word on mob->player damage, so plugins
    // running at HIGH (armor layers, anti-cheat, etc.) can't override the scaling.
    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onMobDamagePlayer(EntityDamageByEntityEvent event) {
        AttributeInstance atk;
        boolean ranged;
        LivingEntity realMob;
        if (!this.config.isMobDamageEnabled()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player victim = (Player)entity;
        if (this.config.isWorldDisabled(victim.getWorld())) {
            return;
        }
        if (event.getDamager() instanceof Player) {
            return;
        }
        Entity damager = event.getDamager();
        if (damager instanceof Projectile) {
            Projectile proj = (Projectile)damager;
            ProjectileSource projectileSource = proj.getShooter();
            if (!(projectileSource instanceof LivingEntity)) {
                return;
            }
            LivingEntity shooter = (LivingEntity)projectileSource;
            if (shooter instanceof Player) {
                return;
            }
            realMob = shooter;
            ranged = true;
        } else if (damager instanceof LivingEntity) {
            realMob = (LivingEntity)damager;
            ranged = false;
        } else {
            return;
        }
        if (!ranged && (atk = realMob.getAttribute(Attribute.ATTACK_DAMAGE)) != null && atk.getBaseValue() < 0.01 && Math.abs(event.getDamage() - atk.getValue()) < 0.5) {
            this.stats.incrementMobHitsSkipped();
            return;
        }
        if (event.getDamage() <= this.config.getMinDamageThreshold()) {
            this.stats.incrementMobHitsSkipped();
            return;
        }
        int playerLevel = LevelUtil.getPlayerLevel(victim);
        int mobLevel = LevelUtil.getMobLevel(realMob);
        if (mobLevel < 1) {
            mobLevel = 1;
        }
        double rawRatio = Math.pow((double)mobLevel / (double)playerLevel, PluginConfig.MOB_DAMAGE_EXPONENT);
        double ratioMax = ranged ? this.config.getRangedRatioMax() : this.config.getMeleeRatioMax();
        double ratio = Math.max(this.config.getRatioMin(), Math.min(ratioMax, rawRatio));
        double base = ranged ? this.config.getRangedBase() : this.config.getMeleeBase();
        double damageMult   = resolveDamageMult(realMob, ranged);
        double scaledDamage = base * ratio * damageMult;
        // The formula REPLACES the mob's original damage, so small slimes/magma
        // cubes would hit as hard as the big one (a post-split swarm one-shots).
        // Scale by slime size: big (4+)=100%, medium (2)=50%, small (1)=25%.
        if (this.config.isSlimeSizeScalingEnabled() && realMob instanceof Slime slime) {
            int size = Math.max(1, slime.getSize());
            scaledDamage *= Math.min(1.0, size / 4.0);
        }
        event.setDamage(scaledDamage);
        this.stats.incrementMobHits();
        if (this.config.isDebugDamageMob() && debugRateLimiter.canLog(config.getDebugRateLimit())) {
            String mobName = (mythicHook != null && mythicHook.isMythicMob(realMob))
                ? mythicHook.getMythicMobId(realMob).orElse(realMob.getType().name())
                : realMob.getType().name();
            this.plugin.getLogger().info(String.format("[CFDmg] %s Lv.%d -> %s Lv.%d | %s | ratio=%.2f | mult=%.2f | raw=%.1f | final=%.1f", mobName, mobLevel, victim.getName(), playerLevel, ranged ? "ranged" : "melee", ratio, damageMult, scaledDamage, event.getFinalDamage()));
        }
    }

}
