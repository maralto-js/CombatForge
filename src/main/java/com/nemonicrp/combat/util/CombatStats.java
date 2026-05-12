package com.nemonicrp.combat.util;

import java.util.concurrent.atomic.AtomicLong;

public class CombatStats {
    private final long startTime = System.currentTimeMillis();
    private final AtomicLong mobHits = new AtomicLong();
    private final AtomicLong mobHitsSkipped = new AtomicLong();
    private final AtomicLong playerHits = new AtomicLong();
    private final AtomicLong killsTracked = new AtomicLong();
    private final AtomicLong xpDistributed = new AtomicLong();

    public long uptimeSeconds() {
        return (System.currentTimeMillis() - startTime) / 1000L;
    }

    public void incrementMobHits() { mobHits.incrementAndGet(); }
    public void incrementMobHitsSkipped() { mobHitsSkipped.incrementAndGet(); }
    public void incrementPlayerHits() { playerHits.incrementAndGet(); }
    public void incrementKillsTracked() { killsTracked.incrementAndGet(); }
    public void addXpDistributed(long amount) { xpDistributed.addAndGet(amount); }

    public long getMobHits() { return mobHits.get(); }
    public long getMobHitsSkipped() { return mobHitsSkipped.get(); }
    public long getPlayerHits() { return playerHits.get(); }
    public long getKillsTracked() { return killsTracked.get(); }
    public long getXpDistributed() { return xpDistributed.get(); }

    public void reset() {
        mobHits.set(0L);
        mobHitsSkipped.set(0L);
        playerHits.set(0L);
        killsTracked.set(0L);
        xpDistributed.set(0L);
    }
}
