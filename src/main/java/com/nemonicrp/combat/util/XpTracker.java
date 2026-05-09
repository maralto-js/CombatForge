/*
 * Decompiled with CFR 0.152.
 */
package com.nemonicrp.combat.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class XpTracker {
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, Double>> damageMap = new ConcurrentHashMap();
    private final ConcurrentHashMap<UUID, Long> timestampMap = new ConcurrentHashMap();
    private int maxTrackedMobs;

    public XpTracker(int maxTrackedMobs) {
        this.maxTrackedMobs = maxTrackedMobs;
    }

    public void setMaxTrackedMobs(int max) {
        this.maxTrackedMobs = max;
    }

    public void addDamage(UUID mobId, UUID playerId, double damage) {
        if (!this.damageMap.containsKey(mobId) && this.damageMap.size() >= this.maxTrackedMobs) {
            return;
        }
        this.damageMap.computeIfAbsent(mobId, k -> new ConcurrentHashMap<>()).merge(playerId, damage, Double::sum);
        this.timestampMap.put(mobId, System.currentTimeMillis());
    }

    public Map<UUID, Double> popDamage(UUID mobId) {
        this.timestampMap.remove(mobId);
        ConcurrentHashMap<UUID, Double> map = this.damageMap.remove(mobId);
        return map != null && !map.isEmpty() ? new HashMap<UUID, Double>(map) : null;
    }

    public int cleanupStale(long maxAgeMs) {
        long cutoff = System.currentTimeMillis() - maxAgeMs;
        int removed = 0;
        for (UUID mobId : new ArrayList<>(this.timestampMap.keySet())) {
            Long ts = this.timestampMap.get(mobId);
            if (ts == null || ts >= cutoff) continue;
            this.timestampMap.remove(mobId);
            this.damageMap.remove(mobId);
            ++removed;
        }
        return removed;
    }

    public int trackedMobs() {
        return this.damageMap.size();
    }
}
