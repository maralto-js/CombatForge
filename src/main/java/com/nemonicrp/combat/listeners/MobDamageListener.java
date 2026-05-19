package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.MobsConfig;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.DebugRateLimiter;
import com.nemonicrp.combat.util.LevelUtil;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.projectiles.ProjectileSource;

public class MobDamageListener
implements Listener {
    private final PluginConfig config;
    private final MobsConfig mobsConfig;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final DebugRateLimiter debugRateLimiter = new DebugRateLimiter();

    public MobDamageListener(PluginConfig config, MobsConfig mobsConfig, NemonicCombatPlugin plugin, CombatStats stats, MythicMobsHook mythicHook) {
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
                // Mob explicitamente configurado em mythic-mobs: usa mult próprio.
                return ranged ? mobsConfig.getMythicRangedDamageMult(id)
                              : mobsConfig.getMythicMeleeDamageMult(id);
            }
            // MythicMob sem entry em mythic-mobs (ex: BLAZE Lv.50 não listado):
            // herda o mult do EntityType vanilla em vez de cair no default(mult=1.0).
            // Confirmado no log: BLAZE MythicMob recebia mult=1,00 em vez de 2,50
            // porque o resolveDamageMult caía em mythicTable.get("default").
            // Fonte: MobsConfig.getMythicRangedDamageMult usa getOrDefault("default"),
            // mas o "default" não tem damage-ranged-mult configurado → retorna 1.0.
        }
        return ranged ? mobsConfig.getVanillaRangedDamageMult(mob.getType())
                      : mobsConfig.getVanillaMeleeDamageMult(mob.getType());
    }

    // FIX P4: HIGHEST garante que NemonicCombat é a "palavra final" no dano mob→player,
    // evitando que plugins em HIGH (armor layers, anti-cheat, etc.) sobrescrevam o scaling.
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
        event.setDamage(scaledDamage);
        this.stats.incrementMobHits();
        if (this.config.isDebugDamageMob() && debugRateLimiter.canLog(config.getDebugRateLimit())) {
            String mobName = (mythicHook != null && mythicHook.isMythicMob(realMob))
                ? mythicHook.getMythicMobId(realMob).orElse(realMob.getType().name())
                : realMob.getType().name();
            this.plugin.getLogger().info(String.format("[NemoDmg] %s Lv.%d -> %s Lv.%d | %s | ratio=%.2f | mult=%.2f | raw=%.1f | final=%.1f", mobName, mobLevel, victim.getName(), playerLevel, ranged ? "ranged" : "melee", ratio, damageMult, scaledDamage, event.getFinalDamage()));
        }
    }

}
