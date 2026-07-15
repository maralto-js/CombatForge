package com.combatforge.papi;

import com.combatforge.util.CombatStats;
import com.combatforge.util.CombatTelemetry;
import com.combatforge.util.PlayerLeaderboard;
import java.util.List;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * Exposes CombatForge metrics and the player ranking to PlaceholderAPI so servers
 * can show them on scoreboards, holograms and menus.
 *
 * Daily telemetry:
 *   %combatforge_kills_today%   %combatforge_xp_today%
 *   %combatforge_top_mob%       %combatforge_top_mob_xp%
 *   %combatforge_mob_types%
 * Server totals:
 *   %combatforge_total_kills%   %combatforge_total_xp%
 * Current player (all-time):
 *   %combatforge_player_kills%  %combatforge_player_xp%
 *   %combatforge_rank_kills%    %combatforge_rank_xp%
 * Leaderboard (N = 1..): name and value, by kills or by xp:
 *   %combatforge_top_kills_name_N%   %combatforge_top_kills_value_N%
 *   %combatforge_top_xp_name_N%      %combatforge_top_xp_value_N%
 */
public class CombatForgeExpansion extends PlaceholderExpansion {

    private final JavaPlugin plugin;
    private final CombatStats stats;
    private final CombatTelemetry telemetry;
    private final PlayerLeaderboard leaderboard;

    public CombatForgeExpansion(JavaPlugin plugin, CombatStats stats, CombatTelemetry telemetry,
                                PlayerLeaderboard leaderboard) {
        this.plugin = plugin;
        this.stats = stats;
        this.telemetry = telemetry;
        this.leaderboard = leaderboard;
    }

    @Override public @NotNull String getIdentifier() { return "combatforge"; }
    @Override public @NotNull String getAuthor() { return "maralto-js"; }
    @Override public @NotNull String getVersion() { return plugin.getPluginMeta().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        String p = params.toLowerCase();

        if (p.startsWith("top_kills_name_")) return topName(leaderboard.topByKills(index(p)), index(p));
        if (p.startsWith("top_kills_value_")) return topKills(leaderboard.topByKills(index(p)), index(p));
        if (p.startsWith("top_xp_name_")) return topName(leaderboard.topByXp(index(p)), index(p));
        if (p.startsWith("top_xp_value_")) return topXp(leaderboard.topByXp(index(p)), index(p));

        List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
        switch (p) {
            case "kills_today": return Long.toString(snap.stream().mapToLong(CombatTelemetry.MobStat::kills).sum());
            case "xp_today": return Long.toString(snap.stream().mapToLong(CombatTelemetry.MobStat::xp).sum());
            case "top_mob": return snap.isEmpty() ? "-" : snap.get(0).mob();
            case "top_mob_xp": return snap.isEmpty() ? "0" : Long.toString(snap.get(0).xp());
            case "mob_types": return Integer.toString(telemetry.trackedMobTypes());
            case "total_kills": return Long.toString(stats.getKillsTracked());
            case "total_xp": return Long.toString(stats.getXpDistributed());
            default: break;
        }

        if (player == null) return null;
        switch (p) {
            case "player_kills": return Long.toString(leaderboard.kills(player.getUniqueId()));
            case "player_xp": return Long.toString(leaderboard.xp(player.getUniqueId()));
            case "rank_kills": return Integer.toString(leaderboard.rankByKills(player.getUniqueId()));
            case "rank_xp": return Integer.toString(leaderboard.rankByXp(player.getUniqueId()));
            default: return null;
        }
    }

    // Parses the 1-based index at the end of a placeholder (e.g. top_xp_name_3 -> 3).
    private static int index(String params) {
        int us = params.lastIndexOf('_');
        try {
            return Integer.parseInt(params.substring(us + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String topName(List<PlayerLeaderboard.Row> rows, int rank) {
        return (rank >= 1 && rank <= rows.size()) ? rows.get(rank - 1).name() : "-";
    }

    private static String topKills(List<PlayerLeaderboard.Row> rows, int rank) {
        return (rank >= 1 && rank <= rows.size()) ? Long.toString(rows.get(rank - 1).kills()) : "0";
    }

    private static String topXp(List<PlayerLeaderboard.Row> rows, int rank) {
        return (rank >= 1 && rank <= rows.size()) ? Long.toString(rows.get(rank - 1).xp()) : "0";
    }
}
