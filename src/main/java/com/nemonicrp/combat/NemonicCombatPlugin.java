/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.minimessage.MiniMessage
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.PluginCommand
 *  org.bukkit.command.TabCompleter
 *  org.bukkit.entity.EntityType
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.PluginManager
 *  org.bukkit.plugin.java.JavaPlugin
 */
package com.nemonicrp.combat;

import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.listeners.DeathListener;
import com.nemonicrp.combat.listeners.MobDamageListener;
import com.nemonicrp.combat.listeners.PlayerDamageListener;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.MobUtil;
import com.nemonicrp.combat.util.XpTracker;
import java.util.List;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class NemonicCombatPlugin
extends JavaPlugin
implements CommandExecutor,
TabCompleter,
Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private PluginConfig cfg;
    private XpTracker xpTracker;
    private CombatStats stats;

    public void onEnable() {
        this.saveDefaultConfig();
        this.cfg = new PluginConfig(this.getConfig(), this.getLogger());
        this.stats = new CombatStats();
        this.xpTracker = new XpTracker(this.cfg.getMaxTrackedMobs());
        LevelUtil.init();
        LevelUtil.setPlayerCacheTtl(this.cfg.getPlayerLevelCacheMs());
        LevelUtil.setMobCacheTtl(this.cfg.getMobLevelCacheMs());
        PluginManager pm = this.getServer().getPluginManager();
        pm.registerEvents((Listener)new MobDamageListener(this.cfg, this, this.stats), (Plugin)this);
        pm.registerEvents((Listener)new PlayerDamageListener(this.cfg, this, this.stats), (Plugin)this);
        pm.registerEvents((Listener)new DeathListener(this.cfg, this.xpTracker, this, this.stats), (Plugin)this);
        pm.registerEvents((Listener)this, (Plugin)this);
        PluginCommand cmd = this.getCommand("nemoniccombat");
        if (cmd != null) {
            cmd.setExecutor((CommandExecutor)this);
            cmd.setTabCompleter((TabCompleter)this);
        }
        this.getServer().getScheduler().runTaskTimer((Plugin)this, () -> {
            int xpRemoved = this.xpTracker.cleanupStale(300000L);
            int cacheRemoved = LevelUtil.cleanupCaches();
            if ((xpRemoved > 0 || cacheRemoved > 0) && this.cfg.isDebugCleanup()) {
                this.getLogger().info(String.format("[Cleanup] xpTracker=%d | levelCache=%d entradas removidas", xpRemoved, cacheRemoved));
            }
        }, 6000L, 6000L);
        this.logStatus("ativado");
    }

    public void onDisable() {
        this.getServer().getScheduler().cancelTasks((Plugin)this);
        LevelUtil.clearCaches();
        this.getLogger().info("NemonicCombat desativado.");
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        LevelUtil.invalidatePlayerLevel(e.getPlayer().getUniqueId());
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nemoniccombat.admin")) {
            sender.sendMessage(MM.deserialize((Object)"<red>Sem permiss\u00e3o."));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(MM.deserialize((Object)"<gold>/nemoniccombat <white><reload | debug <on|off> | status [reset] | simulate <mobLv> <playerLv>>"));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload": {
                this.reloadConfig();
                this.cfg.reload(this.getConfig());
                this.xpTracker.setMaxTrackedMobs(this.cfg.getMaxTrackedMobs());
                LevelUtil.setPlayerCacheTtl(this.cfg.getPlayerLevelCacheMs());
                LevelUtil.setMobCacheTtl(this.cfg.getMobLevelCacheMs());
                String msg = "Recarregado | mob-dmg=" + this.cfg.isMobDamageEnabled() + " | player-dmg=" + this.cfg.isPlayerDamageEnabled() + " | xp=" + this.cfg.isXpEnabled() + " | ranged=" + this.cfg.getRangedBase() + "\u00d7[0.2," + this.cfg.getRangedRatioMax() + "] | melee=" + this.cfg.getMeleeBase() + "\u00d7[0.2," + this.cfg.getMeleeRatioMax() + "]";
                this.getLogger().info("[NemonicCombat] " + msg);
                sender.sendMessage(MM.deserialize((Object)("<green>[NemonicCombat] <white>" + msg)));
                break;
            }
            case "debug": {
                if (args.length < 2) {
                    sender.sendMessage(MM.deserialize((Object)"<gold>Uso: <white>/nemoniccombat debug <on|off>"));
                    return true;
                }
                boolean enable = args[1].equalsIgnoreCase("on");
                this.cfg.setDebugAll(enable);
                sender.sendMessage(MM.deserialize((Object)("<gold>[NemonicCombat] <white>Debug: " + (enable ? "<green>ON" : "<red>OFF") + " <gray>(damage-mob, damage-player, xp, cleanup)")));
                this.getLogger().info("Debug: " + (enable ? "ON" : "OFF") + " \u2014 por " + sender.getName());
                break;
            }
            case "status": {
                if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
                    this.stats.reset();
                    sender.sendMessage(MM.deserialize((Object)"<green>[NemonicCombat] <white>M\u00e9tricas resetadas."));
                    this.getLogger().info("M\u00e9tricas resetadas por " + sender.getName());
                    return true;
                }
                long uptime = this.stats.uptimeSeconds();
                sender.sendMessage(MM.deserialize((Object)"<gold>[NemonicCombat] <white>Status:"));
                sender.sendMessage(MM.deserialize((Object)("  <gray>Uptime: <white>" + uptime / 3600L + "h " + uptime % 3600L / 60L + "m " + uptime % 60L + "s")));
                sender.sendMessage(MM.deserialize((Object)("  <gray>mob-dmg: <white>" + this.cfg.isMobDamageEnabled() + " <gray>| player-dmg: <white>" + this.cfg.isPlayerDamageEnabled() + " <gray>| xp: <white>" + this.cfg.isXpEnabled())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>debug: <white>mob=" + this.cfg.isDebugDamageMob() + " player=" + this.cfg.isDebugDamagePlayer() + " xp=" + this.cfg.isDebugXp() + " cleanup=" + this.cfg.isDebugCleanup())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>Melee: <white>base=" + this.cfg.getMeleeBase() + " max=" + this.cfg.getMeleeRatioMax())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>Ranged: <white>base=" + this.cfg.getRangedBase() + " max=" + this.cfg.getRangedRatioMax())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>M\u00e9tricas: <white>mob-hits=" + this.stats.mobHits.get() + " skipped=" + this.stats.mobHitsSkipped.get() + " player-hits=" + this.stats.playerHits.get())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>Kills: <white>" + this.stats.killsTracked.get() + " <gray>| XP total: <white>" + this.stats.xpDistributed.get())));
                sender.sendMessage(MM.deserialize((Object)("  <gray>XpTracker: <white>" + this.xpTracker.trackedMobs() + "/" + this.cfg.getMaxTrackedMobs() + " mobs")));
                sender.sendMessage(MM.deserialize((Object)("  <gray>LevelCache: <white>players=" + LevelUtil.playerCacheSize() + " mobs=" + LevelUtil.mobCacheSize())));
                break;
            }
            case "simulate": {
                if (args.length < 3) {
                    sender.sendMessage(MM.deserialize((Object)"<gold>Uso: <white>/nemoniccombat simulate <mobLv> <playerLv>"));
                    return true;
                }
                try {
                    int mobLv = Integer.parseInt(args[1]);
                    int playerLv = Integer.parseInt(args[2]);
                    if (mobLv < 1 || playerLv < 1) {
                        throw new NumberFormatException();
                    }
                    double rawRatio = Math.pow((double)mobLv / (double)playerLv, 0.8);
                    double meleeR = Math.max(this.cfg.getRatioMin(), Math.min(this.cfg.getMeleeRatioMax(), rawRatio));
                    double rangedR = Math.max(this.cfg.getRatioMin(), Math.min(this.cfg.getRangedRatioMax(), rawRatio));
                    double melee = this.cfg.getMeleeBase() * meleeR;
                    double ranged = this.cfg.getRangedBase() * rangedR;
                    double xpRatio = Math.pow((double)mobLv / (double)playerLv, 1.2);
                    xpRatio = Math.max(this.cfg.getXpRatioMin(), Math.min(this.cfg.getXpRatioMax(), xpRatio));
                    int xpZombie = (int)Math.floor((double)MobUtil.getMobBaseXp(EntityType.ZOMBIE) * xpRatio);
                    int xpSkeleton = (int)Math.floor((double)MobUtil.getMobBaseXp(EntityType.SKELETON) * xpRatio);
                    int xpWitch = (int)Math.floor((double)MobUtil.getMobBaseXp(EntityType.WITCH) * xpRatio);
                    double pRatio = Math.pow((double)playerLv / (double)mobLv, 0.5);
                    pRatio = Math.max(this.cfg.getPlayerRatioMin(), Math.min(this.cfg.getPlayerRatioMax(), pRatio));
                    sender.sendMessage(MM.deserialize((Object)("<gold>[Simulate] <white>Mob Lv." + mobLv + " vs Player Lv." + playerLv)));
                    sender.sendMessage(MM.deserialize((Object)String.format("  <gray>Mob\u2192Player Melee : <white>%.1f\u00d7%.2f = <yellow>%.1f dmg", this.cfg.getMeleeBase(), meleeR, melee)));
                    sender.sendMessage(MM.deserialize((Object)String.format("  <gray>Mob\u2192Player Ranged: <white>%.1f\u00d7%.2f = <yellow>%.1f dmg", this.cfg.getRangedBase(), rangedR, ranged)));
                    sender.sendMessage(MM.deserialize((Object)String.format("  <gray>Player\u2192Mob ratio : <white>\u00d7%.2f <gray>(clamp %.1f\u2013%.1f)", pRatio, this.cfg.getPlayerRatioMin(), this.cfg.getPlayerRatioMax())));
                    sender.sendMessage(MM.deserialize((Object)String.format("  <gray>XP ratio         : <white>\u00d7%.3f", xpRatio)));
                    sender.sendMessage(MM.deserialize((Object)String.format("  <gray>XP zombie=<yellow>%d <gray>skeleton=<yellow>%d <gray>witch=<yellow>%d", xpZombie, xpSkeleton, xpWitch)));
                }
                catch (NumberFormatException e) {
                    sender.sendMessage(MM.deserialize((Object)"<red>N\u00fameros inv\u00e1lidos. Uso: /nemoniccombat simulate <mobLv> <playerLv>"));
                }
                break;
            }
            default: {
                sender.sendMessage(MM.deserialize((Object)"<gold>/nemoniccombat <white><reload | debug <on|off> | status [reset] | simulate <mobLv> <playerLv>>"));
            }
        }
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("reload", "debug", "status", "simulate");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) {
            return List.of("on", "off");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) {
            return List.of("reset");
        }
        return List.of();
    }

    private void logStatus(String action) {
        this.getLogger().info("NemonicCombat " + action + " | mob-dmg=" + this.cfg.isMobDamageEnabled() + " | player-dmg=" + this.cfg.isPlayerDamageEnabled() + " | xp=" + this.cfg.isXpEnabled() + " | melee=" + this.cfg.getMeleeBase() + "\u00d7[" + this.cfg.getRatioMin() + "," + this.cfg.getMeleeRatioMax() + "] | ranged=" + this.cfg.getRangedBase() + "\u00d7[" + this.cfg.getRatioMin() + "," + this.cfg.getRangedRatioMax() + "]");
    }
}
