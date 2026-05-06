/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.LivingEntity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 */
package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public class PlayerDamageListener
implements Listener {
    private final PluginConfig config;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private long debugWindow = 0L;
    private int debugCount = 0;

    public PlayerDamageListener(PluginConfig config, NemonicCombatPlugin plugin, CombatStats stats) {
        this.config = config;
        this.plugin = plugin;
        this.stats = stats;
    }

    @EventHandler(priority=EventPriority.LOWEST, ignoreCancelled=true)
    public void onPlayerDamageMob(EntityDamageByEntityEvent event) {
        Player attacker;
        if (!this.config.isPlayerDamageEnabled()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        LivingEntity victim = (LivingEntity)entity;
        if (victim instanceof Player) {
            return;
        }
        Entity entity2 = event.getDamager();
        if (entity2 instanceof Player) {
            Player p;
            attacker = p = (Player)entity2;
        } else {
            Projectile proj;
            entity2 = event.getDamager();
            if (entity2 instanceof Projectile && (entity2 = (proj = (Projectile)entity2).getShooter()) instanceof Player) {
                Player p;
                attacker = p = (Player)entity2;
            } else {
                return;
            }
        }
        int playerLevel = LevelUtil.getPlayerLevel(attacker);
        int mobLevel = LevelUtil.getMobLevel(victim);
        if (playerLevel <= 1 || mobLevel <= 1) {
            return;
        }
        double ratio = Math.pow((double)playerLevel / (double)mobLevel, 0.5);
        ratio = Math.max(this.config.getPlayerRatioMin(), Math.min(this.config.getPlayerRatioMax(), ratio));
        event.setDamage(event.getDamage() * ratio);
        this.stats.playerHits.incrementAndGet();
        if (this.config.isDebugDamagePlayer() && this.canDebugLog()) {
            this.plugin.getLogger().info(String.format("[NemoPDmg] %s Lv.%d -> %s Lv.%d | ratio=%.2f | damage=%.1f", attacker.getName(), playerLevel, victim.getType().name(), mobLevel, ratio, event.getDamage()));
        }
    }

    private boolean canDebugLog() {
        long now = System.currentTimeMillis();
        if (now - this.debugWindow > 1000L) {
            this.debugWindow = now;
            this.debugCount = 0;
        }
        return this.debugCount++ < this.config.getDebugRateLimit();
    }
}
