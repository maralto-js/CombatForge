package com.nemonicrp.combat.util;

public final class DebugRateLimiter {

    private long window = 0L;
    private int count = 0;

    public boolean canLog(int limit) {
        long now = System.currentTimeMillis();
        if (now - window > 1000L) {
            window = now;
            count = 0;
        }
        return count++ < limit;
    }
}
