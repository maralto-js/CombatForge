package com.combatforge.util;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * All-time per-player kill and XP totals, backing the server ranking and its
 * PlaceholderAPI placeholders. Persisted to leaderboard.yml in the data folder.
 *
 * Thread-safe: a LongAdder per player; save() is synchronized and does file IO.
 */
public final class PlayerLeaderboard {

    private static final class Entry {
        volatile String name;
        final LongAdder kills = new LongAdder();
        final LongAdder xp = new LongAdder();
        Entry(String name) { this.name = name; }
    }

    public record Row(String name, long kills, long xp) {}

    private final ConcurrentHashMap<UUID, Entry> byPlayer = new ConcurrentHashMap<>();

    public void record(UUID id, String name, int xp, boolean countKill) {
        Entry e = byPlayer.computeIfAbsent(id, k -> new Entry(name));
        e.name = name;
        if (xp > 0) e.xp.add(xp);
        if (countKill) e.kills.increment();
    }

    public long kills(UUID id) {
        Entry e = byPlayer.get(id);
        return e != null ? e.kills.sum() : 0L;
    }

    public long xp(UUID id) {
        Entry e = byPlayer.get(id);
        return e != null ? e.xp.sum() : 0L;
    }

    /** 1-based rank by kills; 0 if the player has no record. */
    public int rankByKills(UUID id) {
        Entry me = byPlayer.get(id);
        if (me == null) return 0;
        long mine = me.kills.sum();
        int higher = 0;
        for (Entry e : byPlayer.values()) if (e.kills.sum() > mine) higher++;
        return higher + 1;
    }

    /** 1-based rank by XP; 0 if the player has no record. */
    public int rankByXp(UUID id) {
        Entry me = byPlayer.get(id);
        if (me == null) return 0;
        long mine = me.xp.sum();
        int higher = 0;
        for (Entry e : byPlayer.values()) if (e.xp.sum() > mine) higher++;
        return higher + 1;
    }

    public List<Row> topByKills(int limit) {
        return top(limit, Comparator.comparingLong(Row::kills).reversed());
    }

    public List<Row> topByXp(int limit) {
        return top(limit, Comparator.comparingLong(Row::xp).reversed());
    }

    private List<Row> top(int limit, Comparator<Row> order) {
        List<Row> rows = new ArrayList<>(byPlayer.size());
        for (Entry e : byPlayer.values()) rows.add(new Row(e.name, e.kills.sum(), e.xp.sum()));
        rows.sort(order);
        return rows.size() > limit ? rows.subList(0, limit) : rows;
    }

    public int size() {
        return byPlayer.size();
    }

    public void load(File file, Logger logger) {
        if (!file.isFile()) return;
        try {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
            if (!yml.isConfigurationSection("players")) return;
            for (String key : yml.getConfigurationSection("players").getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String name = yml.getString("players." + key + ".name", key);
                    long kills = yml.getLong("players." + key + ".kills", 0L);
                    long xp = yml.getLong("players." + key + ".xp", 0L);
                    Entry e = new Entry(name);
                    e.kills.add(kills);
                    e.xp.add(xp);
                    byPlayer.put(id, e);
                } catch (IllegalArgumentException ignored) {}
            }
        } catch (Exception e) {
            logger.warning("[CombatForge] Failed to load leaderboard.yml: " + e.getMessage());
        }
    }

    public synchronized void save(File file, Logger logger) {
        try {
            YamlConfiguration yml = new YamlConfiguration();
            for (var entry : byPlayer.entrySet()) {
                String base = "players." + entry.getKey();
                Entry e = entry.getValue();
                yml.set(base + ".name", e.name);
                yml.set(base + ".kills", e.kills.sum());
                yml.set(base + ".xp", e.xp.sum());
            }
            yml.save(file);
        } catch (Exception e) {
            logger.warning("[CombatForge] Failed to save leaderboard.yml: " + e.getMessage());
        }
    }
}
