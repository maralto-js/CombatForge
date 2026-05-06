/*
 * Decompiled with CFR 0.152.
 */
package com.nemonicrp.combat.util;

import java.util.concurrent.atomic.AtomicLong;

public class CombatStats {
    private final long startTime = System.currentTimeMillis();
    public final AtomicLong mobHits = new AtomicLong();
    public final AtomicLong mobHitsSkipped = new AtomicLong();
    public final AtomicLong playerHits = new AtomicLong();
    public final AtomicLong killsTracked = new AtomicLong();
    public final AtomicLong xpDistributed = new AtomicLong();

    public long uptimeSeconds() {
        return (System.currentTimeMillis() - this.startTime) / 1000L;
    }

    public void reset() {
        this.mobHits.set(0L);
        this.mobHitsSkipped.set(0L);
        this.playerHits.set(0L);
        this.killsTracked.set(0L);
        this.xpDistributed.set(0L);
    }
}
