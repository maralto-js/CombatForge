package com.combatforge.util;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class DebugRateLimiter {

    private final AtomicLong window = new AtomicLong(0L);
    private final AtomicInteger count = new AtomicInteger();

    public boolean canLog(int limit) {
        long now = System.currentTimeMillis();
        long w = window.get();
        if (now - w > 1000L && window.compareAndSet(w, now)) {
            count.set(0);
        }
        return count.getAndIncrement() < limit;
    }
}
