package com.combatforge.commands;

import com.combatforge.CombatForgePlugin;
import com.combatforge.config.MobsConfig;
import com.combatforge.config.PluginConfig;
import com.combatforge.util.CombatStats;
import com.combatforge.util.CombatTelemetry;
import com.combatforge.util.FarmGuard;
import com.combatforge.util.Lang;
import com.combatforge.util.LevelUtil;
import com.combatforge.util.PlayerLeaderboard;
import com.combatforge.util.XpTracker;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;

public class CombatCommandHandler implements CommandExecutor, TabCompleter {

    private final CombatForgePlugin plugin;
    private final PluginConfig cfg;
    private final MobsConfig mobsConfig;
    private final CombatStats stats;
    private final XpTracker xpTracker;
    private final FarmGuard farmGuard;
    private final CombatTelemetry telemetry;
    private final PlayerLeaderboard leaderboard;
    private final Lang lang;

    public CombatCommandHandler(CombatForgePlugin plugin, PluginConfig cfg,
                                MobsConfig mobsConfig, CombatStats stats, XpTracker xpTracker,
                                FarmGuard farmGuard, CombatTelemetry telemetry,
                                PlayerLeaderboard leaderboard, Lang lang) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.mobsConfig = mobsConfig;
        this.stats = stats;
        this.xpTracker = xpTracker;
        this.farmGuard = farmGuard;
        this.telemetry = telemetry;
        this.leaderboard = leaderboard;
        this.lang = lang;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // The legacy node is still accepted so existing LuckPerms groups keep working.
        if (!sender.hasPermission("combatforge.admin") && !sender.hasPermission("nemoniccombat.admin")) {
            lang.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            lang.send(sender, "usage");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                cfg.reload(plugin.getConfig());
                mobsConfig.reload(plugin.loadMobsYml(), plugin.getLogger());
                xpTracker.setMaxTrackedMobs(cfg.getMaxTrackedMobs());
                LevelUtil.setPlayerCacheTtl(cfg.getPlayerLevelCacheMs());
                LevelUtil.setMobCacheTtl(cfg.getMobLevelCacheMs());
                plugin.applyLevelSource();
                plugin.reloadLang();
                plugin.clearMythicWarnings();
                plugin.reloadFarmGuard();
                LevelUtil.resetWarnings();
                plugin.getLogger().info("[CombatForge] Reloaded | mob-dmg=" + cfg.isMobDamageEnabled()
                    + " | player-dmg=" + cfg.isPlayerDamageEnabled() + " | xp=" + cfg.isXpEnabled()
                    + " | anti-farm=" + cfg.isAntiFarmEnabled() + " | xp-delivery=" + cfg.getXpDeliveryMode());
                lang.send(sender, "reloaded",
                    "mobdmg", cfg.isMobDamageEnabled(), "pdmg", cfg.isPlayerDamageEnabled(),
                    "xp", cfg.isXpEnabled(), "antifarm", cfg.isAntiFarmEnabled());
            }
            case "debug" -> {
                if (args.length < 2) {
                    lang.send(sender, "debug-usage");
                    return true;
                }
                boolean enable = args[1].equalsIgnoreCase("on");
                cfg.setDebugAll(enable);
                lang.send(sender, enable ? "debug-on" : "debug-off");
                plugin.getLogger().info("Debug: " + (enable ? "ON" : "OFF") + " by " + sender.getName());
            }
            case "status" -> {
                if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
                    stats.reset();
                    lang.send(sender, "metrics-reset");
                    plugin.getLogger().info("Metrics reset by " + sender.getName());
                    return true;
                }
                long uptime = stats.uptimeSeconds();
                lang.send(sender, "status-header");
                lang.send(sender, "status-uptime", "h", uptime / 3600L, "m", uptime % 3600L / 60L, "s", uptime % 60L);
                lang.send(sender, "status-toggles", "mobdmg", cfg.isMobDamageEnabled(),
                    "pdmg", cfg.isPlayerDamageEnabled(), "xp", cfg.isXpEnabled());
                lang.send(sender, "status-debug", "mob", cfg.isDebugDamageMob(), "player", cfg.isDebugDamagePlayer(),
                    "xp", cfg.isDebugXp(), "cleanup", cfg.isDebugCleanup());
                lang.send(sender, "status-melee", "base", cfg.getMeleeBase(), "max", cfg.getMeleeRatioMax());
                lang.send(sender, "status-ranged", "base", cfg.getRangedBase(), "max", cfg.getRangedRatioMax());
                lang.send(sender, "status-metrics", "mobhits", stats.getMobHits(),
                    "skipped", stats.getMobHitsSkipped(), "phits", stats.getPlayerHits());
                lang.send(sender, "status-kills", "kills", stats.getKillsTracked(), "xp", stats.getXpDistributed());
                lang.send(sender, "status-tracker", "tracked", xpTracker.trackedMobs(), "max", cfg.getMaxTrackedMobs());
                lang.send(sender, "status-cache", "players", LevelUtil.playerCacheSize(), "mobs", LevelUtil.mobCacheSize());
                lang.send(sender, "status-farmguard", "windows", farmGuard.trackedEntries(), "types", telemetry.trackedMobTypes());
            }
            case "top" -> {
                boolean byKills = args.length >= 2 && args[1].equalsIgnoreCase("kills");
                List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
                if (snap.isEmpty()) {
                    lang.send(sender, "top-empty");
                    return true;
                }
                if (byKills) snap.sort(Comparator.comparingLong(CombatTelemetry.MobStat::kills).reversed());
                long totalXp = snap.stream().mapToLong(CombatTelemetry.MobStat::xp).sum();
                lang.send(sender, "top-header",
                    "by", lang.get(byKills ? "top-by-kills" : "top-by-xp"), "total", totalXp);
                int rank = 1;
                for (CombatTelemetry.MobStat s : snap) {
                    if (rank > 10) break;
                    double share = totalXp > 0 ? 100.0 * s.xp() / totalXp : 0.0;
                    String color = share > 30.0 ? "<red>" : (share > 15.0 ? "<yellow>" : "<white>");
                    lang.send(sender, "top-line", "rank", rank++, "color", color, "mob", s.mob(),
                        "kills", s.kills(), "xp", s.xp(), "share", String.format(Locale.ROOT, "%.1f", share));
                }
            }
            case "simulate" -> {
                if (args.length < 3) {
                    lang.send(sender, "simulate-usage");
                    return true;
                }
                try {
                    int mobLv = Integer.parseInt(args[1]);
                    int playerLv = Integer.parseInt(args[2]);
                    if (mobLv < 1 || playerLv < 1) throw new NumberFormatException();

                    double rawRatio = Math.pow((double) mobLv / playerLv, PluginConfig.MOB_DAMAGE_EXPONENT);
                    double meleeR = Math.max(cfg.getRatioMin(), Math.min(cfg.getMeleeRatioMax(), rawRatio));
                    double rangedR = Math.max(cfg.getRatioMin(), Math.min(cfg.getRangedRatioMax(), rawRatio));
                    double melee = cfg.getMeleeBase() * meleeR;
                    double ranged = cfg.getRangedBase() * rangedR;
                    double xpRatio = Math.pow((double) mobLv / playerLv, cfg.getXpRatioExponent());
                    xpRatio = Math.max(cfg.getXpRatioMin(), Math.min(cfg.getXpRatioMax(), xpRatio));
                    double pRatio = Math.pow((double) playerLv / mobLv, PluginConfig.PLAYER_DAMAGE_EXPONENT);
                    pRatio = Math.max(cfg.getPlayerRatioMin(), Math.min(cfg.getPlayerRatioMax(), pRatio));

                    lang.send(sender, "simulate-header", "mob", mobLv, "player", playerLv);
                    lang.send(sender, "simulate-melee", "base", fmt(cfg.getMeleeBase()), "ratio", fmt2(meleeR), "dmg", fmt(melee));
                    lang.send(sender, "simulate-ranged", "base", fmt(cfg.getRangedBase()), "ratio", fmt2(rangedR), "dmg", fmt(ranged));
                    lang.send(sender, "simulate-pratio", "ratio", fmt2(pRatio), "min", fmt(cfg.getPlayerRatioMin()), "max", fmt(cfg.getPlayerRatioMax()));
                    lang.send(sender, "simulate-xpratio", "ratio", fmt3(xpRatio), "min", fmt2(cfg.getXpRatioMin()), "max", fmt(cfg.getXpRatioMax()));
                    lang.send(sender, "simulate-examples", "cap", cfg.getXpPerKillMax());
                    for (EntityType et : new EntityType[]{ EntityType.ZOMBIE, EntityType.ENDERMAN, EntityType.WARDEN, EntityType.WITHER, EntityType.ENDER_DRAGON }) {
                        int base = mobsConfig.getVanillaBaseXp(et);
                        double elite = mobsConfig.getVanillaEliteMultiplier(et);
                        int xp = Math.max(cfg.getXpPerKillMin(), Math.min(cfg.getXpPerKillMax(), (int) Math.floor(base * xpRatio * elite)));
                        String eliteTag = elite > 1.0 ? String.format(Locale.ROOT, " <green>x%.1f</green>", elite) : "";
                        lang.send(sender, "simulate-example", "mob", et.name().toLowerCase(Locale.ROOT),
                            "base", base, "elite", eliteTag, "xp", xp);
                    }
                } catch (NumberFormatException e) {
                    lang.send(sender, "simulate-invalid");
                }
            }
            case "ranking" -> {
                boolean byKills = args.length >= 2 && args[1].equalsIgnoreCase("kills");
                List<PlayerLeaderboard.Row> rows = byKills
                    ? leaderboard.topByKills(10) : leaderboard.topByXp(10);
                if (rows.isEmpty()) {
                    lang.send(sender, "ranking-empty");
                    return true;
                }
                lang.send(sender, "ranking-header",
                    "by", lang.get(byKills ? "top-by-kills" : "top-by-xp"));
                int rank = 1;
                for (PlayerLeaderboard.Row r : rows) {
                    lang.send(sender, "ranking-line", "rank", rank++, "player", r.name(),
                        "kills", r.kills(), "xp", r.xp());
                }
            }
            default -> lang.send(sender, "usage");
        }
        return true;
    }

    private static String fmt(double v)  { return String.format(Locale.ROOT, "%.1f", v); }
    private static String fmt2(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static String fmt3(double v) { return String.format(Locale.ROOT, "%.3f", v); }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("reload", "debug", "status", "top", "ranking", "simulate");
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) return List.of("on", "off");
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) return List.of("reset");
        if (args.length == 2 && args[0].equalsIgnoreCase("top")) return List.of("xp", "kills");
        if (args.length == 2 && args[0].equalsIgnoreCase("ranking")) return List.of("xp", "kills");
        return List.of();
    }
}
