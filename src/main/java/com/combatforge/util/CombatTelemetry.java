package com.combatforge.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Logger;

/**
 * Per-mob kill/XP aggregates with a daily CSV snapshot. Surfaces XP-source
 * imbalances (a single mob dominating the day's XP) via /combatforge top and
 * the metrics/ CSV, instead of manual log analysis.
 *
 * Thread-safe: a LongAdder per mob; flush() is synchronized and should be called
 * from an async thread (it does file IO).
 */
public final class CombatTelemetry {

    /** A mob type above this share of the daily XP triggers a console alert. */
    private static final double ALERT_SHARE = 0.30;
    /** The alert only fires past a minimum daily XP volume (avoids false positives). */
    private static final long ALERT_MIN_TOTAL_XP = 100_000L;

    private static final class Agg {
        final LongAdder kills = new LongAdder();
        final LongAdder xp = new LongAdder();
    }

    public record MobStat(String mob, long kills, long xp) {}

    private final ConcurrentHashMap<String, Agg> byMob = new ConcurrentHashMap<>();
    private volatile String day = LocalDate.now().toString();
    private volatile boolean alertFired = false;

    /** Called on the XP grant (main thread); cost: two atomic increments. */
    public void record(String mobKey, int xp) {
        Agg a = byMob.computeIfAbsent(mobKey, k -> new Agg());
        a.kills.increment();
        a.xp.add(xp);
    }

    /** Snapshot ordenado por XP desc. */
    public List<MobStat> snapshot() {
        List<MobStat> list = new ArrayList<>(byMob.size());
        byMob.forEach((k, a) -> list.add(new MobStat(k, a.kills.sum(), a.xp.sum())));
        list.sort(Comparator.comparingLong(MobStat::xp).reversed());
        return list;
    }

    public int trackedMobTypes() {
        return byMob.size();
    }

    /**
     * Grava o snapshot do dia em metricsDir/&lt;data&gt;.csv (sobrescreve o do dia).
     * Na virada de dia, grava o arquivo do dia anterior e zera os contadores.
     * Chamar de thread ASYNC — faz IO de arquivo.
     */
    public synchronized void flush(Path metricsDir, Logger logger) {
        String today = LocalDate.now().toString();
        String fileDay = day;
        List<MobStat> snap = snapshot();
        if (!today.equals(day)) {
            // Virada de dia: o snapshot pertence ao dia anterior; zera para o novo dia.
            byMob.clear();
            day = today;
            alertFired = false;
        }
        if (snap.isEmpty()) return;

        long totalXp = snap.stream().mapToLong(MobStat::xp).sum();
        StringBuilder sb = new StringBuilder("mob,kills,xp,share\n");
        for (MobStat s : snap) {
            double share = totalXp > 0 ? (double) s.xp() / totalXp : 0.0;
            sb.append(s.mob()).append(',').append(s.kills()).append(',')
              .append(s.xp()).append(',').append(String.format(java.util.Locale.ROOT, "%.4f", share)).append('\n');
        }
        try {
            Files.createDirectories(metricsDir);
            Files.writeString(metricsDir.resolve(fileDay + ".csv"), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            logger.warning("[CombatForge] Falha ao gravar metrics CSV: " + e.getMessage());
        }

        // Balance alert: flags a single mob dominating the day's XP.
        MobStat top = snap.get(0);
        double topShare = totalXp > 0 ? (double) top.xp() / totalXp : 0.0;
        if (!alertFired && totalXp >= ALERT_MIN_TOTAL_XP && topShare > ALERT_SHARE) {
            alertFired = true;
            logger.warning(String.format(java.util.Locale.ROOT,
                "[CombatForge] BALANCE ALERT: %s holds %.0f%% of today's XP (%d xp across %d kills). Check /combatforge top.",
                top.mob(), topShare * 100, top.xp(), top.kills()));
        }
    }
}
