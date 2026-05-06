/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.TextComponent
 *  net.kyori.adventure.text.format.NamedTextColor
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.text.format.TextDecoration
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Display$Billboard
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.EntityType
 *  org.bukkit.entity.LivingEntity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.entity.TextDisplay
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDeathEvent
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.util.Transformation
 *  org.joml.AxisAngle4f
 *  org.joml.Vector3f
 */
package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.MobUtil;
import com.nemonicrp.combat.util.XpTracker;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public class DeathListener
implements Listener {
    private final PluginConfig config;
    private final XpTracker xpTracker;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;

    public DeathListener(PluginConfig config, XpTracker xpTracker, NemonicCombatPlugin plugin, CombatStats stats) {
        this.config = config;
        this.xpTracker = xpTracker;
        this.plugin = plugin;
        this.stats = stats;
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Player player;
        if (!this.config.isXpEnabled()) {
            return;
        }
        if (event.getEntity() instanceof Player) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        LivingEntity mob = (LivingEntity)entity;
        Entity entity2 = event.getDamager();
        if (entity2 instanceof Player) {
            Player p;
            player = p = (Player)entity2;
        } else {
            Projectile proj;
            entity2 = event.getDamager();
            if (entity2 instanceof Projectile && (entity2 = (proj = (Projectile)entity2).getShooter()) instanceof Player) {
                Player p;
                player = p = (Player)entity2;
            } else {
                return;
            }
        }
        this.xpTracker.addDamage(mob.getUniqueId(), player.getUniqueId(), event.getDamage());
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity mob = event.getEntity();
        UUID mobId = mob.getUniqueId();
        if (!this.config.isXpEnabled()) {
            return;
        }
        if (mob instanceof Player) {
            return;
        }
        Map<UUID, Double> damageMap = this.xpTracker.popDamage(mobId);
        if (damageMap == null || damageMap.isEmpty()) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }
        if (MobUtil.isPassiveMob(mob.getType())) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }
        int baseXp = MobUtil.getMobBaseXp(mob.getType());
        int mobLevel = LevelUtil.getMobLevel(mob);
        double quality = MobUtil.getMobQuality(mob);
        LevelUtil.invalidateMobLevel(mobId);
        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalDamage <= 0.0) {
            return;
        }
        this.stats.killsTracked.incrementAndGet();
        for (Map.Entry<UUID, Double> entry : damageMap.entrySet()) {
            Player player = Bukkit.getPlayer((UUID)entry.getKey());
            if (player == null || !player.isOnline()) continue;
            double proportion = entry.getValue() / totalDamage;
            int playerLevel = LevelUtil.getPlayerLevel(player);
            int xp = this.calcXp(baseXp, mobLevel, playerLevel, quality, proportion);
            if (Bukkit.getPluginManager().isPluginEnabled("MMOCore")) {
                boolean ok = Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)("mmocore admin exp give " + player.getName() + " main " + xp));
                if (!ok && this.config.isDebugXp()) {
                    this.plugin.getLogger().warning("[NemoXP] dispatch falhou para " + player.getName());
                }
            } else if (this.config.isDebugXp()) {
                this.plugin.getLogger().warning("[NemoXP] MMOCore inativo \u2014 XP perdido para " + player.getName());
            }
            this.stats.xpDistributed.addAndGet(xp);
            this.spawnXpFloatingText(mob.getLocation().add(0.0, 1.2, 0.0), xp, quality);
            if (this.config.isDebugXp()) {
                this.plugin.getLogger().info(String.format("[NemoXP] %s +%d xp | mob=%s lv.%d player lv.%d base=%d Q=%.1f prop=%.2f", player.getName(), xp, mob.getType().name(), mobLevel, playerLevel, baseXp, quality, proportion));
            }
            String playerName = player.getName();
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)("skrankupdate " + playerName)), 1L);
        }
    }

    private void spawnXpFloatingText(Location loc, int xp, double quality) {
        NamedTextColor color = quality >= 2.5 ? NamedTextColor.GOLD : NamedTextColor.YELLOW;
        Component text = ((TextComponent)Component.text((String)("+" + xp + " XP"), (TextColor)color).decoration(TextDecoration.BOLD, true)).decoration(TextDecoration.ITALIC, false);
        TextDisplay td = (TextDisplay)loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
        td.text(text);
        td.setBillboard(Display.Billboard.CENTER);
        td.setSeeThrough(false);
        td.setViewRange(24.0f);
        td.setShadowed(true);
        td.setTransformation(new Transformation(new Vector3f(0.0f, 0.0f, 0.0f), new AxisAngle4f(0.0f, 0.0f, 0.0f, 1.0f), new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f(0.0f, 0.0f, 0.0f, 1.0f)));
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> {
            if (!td.isValid()) {
                return;
            }
            td.setInterpolationDelay(0);
            td.setInterpolationDuration(20);
            td.setTransformation(new Transformation(new Vector3f(0.0f, 0.8f, 0.0f), new AxisAngle4f(0.0f, 0.0f, 0.0f, 1.0f), new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f(0.0f, 0.0f, 0.0f, 1.0f)));
        }, 1L);
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> {
            if (td.isValid()) {
                td.remove();
            }
        }, 30L);
    }

    private int calcXp(int base, int mobLevel, int playerLevel, double quality, double proportion) {
        double ratio = Math.pow((double)mobLevel / (double)playerLevel, 1.2);
        ratio = Math.max(this.config.getXpRatioMin(), Math.min(this.config.getXpRatioMax(), ratio));
        int xp = (int)Math.floor((double)base * ratio * quality * proportion);
        return Math.max(this.config.getXpPerKillMin(), Math.min(this.config.getXpPerKillMax(), xp));
    }
}
