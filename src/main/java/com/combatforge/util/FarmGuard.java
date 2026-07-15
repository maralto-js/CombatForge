package com.combatforge.util;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks per-player kill counts per mob type within a rolling time window and applies
 * diminishing returns to prevent a single mob type from being infinitely farmed.
 *
 * Thread-safe: all state is in ConcurrentHashMap; compute() is atomic per entry.
 */
public final class FarmGuard {

    // player UUID → (mobType → [windowStartMs, killCount])
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<String, long[]>> data =
            new ConcurrentHashMap<>();

    private volatile long   windowMs;
    private volatile double drDecrement;
    private volatile double drFloor;
    private volatile boolean enabled;

    public FarmGuard(long windowSeconds, double drDecrement, double drFloor, boolean enabled) {
        this.windowMs    = windowSeconds * 1000L;
        this.drDecrement = drDecrement;
        this.drFloor     = drFloor;
        this.enabled     = enabled;
    }

    public void reload(long windowSeconds, double drDecrement, double drFloor, boolean enabled) {
        this.windowMs    = windowSeconds * 1000L;
        this.drDecrement = drDecrement;
        this.drFloor     = drFloor;
        this.enabled     = enabled;
    }

    /**
     * Returns the XP multiplier (0.0–1.0] for this player + mob type.
     * 1.0 = full XP; drFloor = minimum.
     */
    public double getDrFactor(UUID playerId, String mobType) {
        if (!enabled) return 1.0;
        var pm = data.get(playerId);
        if (pm == null) return 1.0;
        long[] entry = pm.get(mobType);
        if (entry == null) return 1.0;
        if (System.currentTimeMillis() - entry[0] > windowMs) return 1.0;
        long killCount = entry[1];
        return Math.max(drFloor, 1.0 - killCount * drDecrement);
    }

    /**
     * Records a kill for this player + mob type. Call AFTER XP is granted.
     */
    public void registerKill(UUID playerId, String mobType) {
        if (!enabled) return;
        long now = System.currentTimeMillis();
        data.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .compute(mobType, (k, entry) -> {
                if (entry == null || now - entry[0] > windowMs) {
                    return new long[]{now, 1L};
                }
                return new long[]{entry[0], entry[1] + 1L};
            });
    }

    /**
     * Removes expired windows. Call periodically (e.g. from the plugin cleanup task).
     */
    public int cleanup() {
        long now = System.currentTimeMillis();
        int removed = 0;
        for (var pm : data.values()) {
            removed += pm.entrySet().stream()
                .filter(e -> now - e.getValue()[0] > windowMs)
                .map(e -> pm.remove(e.getKey()))
                .mapToInt(v -> v != null ? 1 : 0)
                .sum();
        }
        data.entrySet().removeIf(e -> e.getValue().isEmpty());
        return removed;
    }

    public boolean isEnabled() { return enabled; }

    /** Total de janelas (player × tipo de mob) rastreadas — gauge para /combatforge status. */
    public int trackedEntries() {
        int n = 0;
        for (var pm : data.values()) n += pm.size();
        return n;
    }

    /** Clears all state (e.g. on plugin reload). */
    public void clear() { data.clear(); }
}
