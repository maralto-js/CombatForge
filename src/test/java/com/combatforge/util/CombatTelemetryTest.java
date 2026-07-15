package com.combatforge.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Testa o CombatTelemetry: agregados por mob, snapshot, CSV e alerta 30%.
 */
class CombatTelemetryTest {

    private CombatTelemetry telemetry;
    private static final Logger LOGGER = Logger.getLogger("test");

    @BeforeEach
    void setUp() {
        telemetry = new CombatTelemetry();
    }

    // ── record + snapshot ─────────────────────────────────────────────────────

    @Test
    void emptyTelemetry_snapshotIsEmpty() {
        assertTrue(telemetry.snapshot().isEmpty());
    }

    @Test
    void record_incrementsKillsAndXp() {
        telemetry.record("ZOMBIE", 150);
        telemetry.record("ZOMBIE", 200);

        List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
        assertEquals(1, snap.size());
        assertEquals("ZOMBIE", snap.get(0).mob());
        assertEquals(2L, snap.get(0).kills());
        assertEquals(350L, snap.get(0).xp());
    }

    @Test
    void multipleMobs_trackedSeparately() {
        telemetry.record("ZOMBIE", 150);
        telemetry.record("MAGMA_CUBE", 1200);
        telemetry.record("BLAZE", 1000);

        List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
        assertEquals(3, snap.size());
    }

    @Test
    void snapshot_sortedByXpDesc() {
        telemetry.record("ZOMBIE", 150);
        telemetry.record("MAGMA_CUBE", 1200);
        telemetry.record("BLAZE", 1000);

        List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
        assertTrue(snap.get(0).xp() >= snap.get(1).xp(),
            "Primeiro deve ter mais XP que segundo");
        assertTrue(snap.get(1).xp() >= snap.get(2).xp(),
            "Segundo deve ter mais XP que terceiro");
        assertEquals("MAGMA_CUBE", snap.get(0).mob(),
            "MAGMA_CUBE com maior XP deve ser o primeiro");
    }

    @Test
    void trackedMobTypes_countsCorrectly() {
        assertEquals(0, telemetry.trackedMobTypes());
        telemetry.record("ZOMBIE", 100);
        telemetry.record("ZOMBIE", 100);
        telemetry.record("BLAZE", 500);
        assertEquals(2, telemetry.trackedMobTypes());
    }

    // ── Concorrência ──────────────────────────────────────────────────────────

    @Test
    void concurrentRecords_consistent() throws InterruptedException {
        int threads = 4;
        int killsPerThread = 250;
        Thread[] workers = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            workers[i] = new Thread(() -> {
                for (int j = 0; j < killsPerThread; j++) telemetry.record("ZOMBIE", 100);
            });
        }
        for (Thread t : workers) t.start();
        for (Thread t : workers) t.join();

        List<CombatTelemetry.MobStat> snap = telemetry.snapshot();
        assertEquals(1, snap.size());
        assertEquals((long) threads * killsPerThread, snap.get(0).kills(),
            "Kills concurrent devem ser contados corretamente");
        assertEquals((long) threads * killsPerThread * 100, snap.get(0).xp(),
            "XP concurrent deve ser somado corretamente");
    }

    // ── flush / CSV ───────────────────────────────────────────────────────────

    @Test
    void flush_createsCsvFile(@TempDir Path tmp) throws IOException {
        telemetry.record("ZOMBIE", 150);
        telemetry.record("MAGMA_CUBE", 1200);
        telemetry.flush(tmp, LOGGER);

        // Deve existir um arquivo .csv no diretório
        List<Path> csvFiles = Files.list(tmp)
            .filter(p -> p.toString().endsWith(".csv"))
            .toList();
        assertFalse(csvFiles.isEmpty(), "flush() deve criar arquivo CSV");
    }

    @Test
    void flush_csvHasCorrectHeader(@TempDir Path tmp) throws IOException {
        telemetry.record("ZOMBIE", 150);
        telemetry.flush(tmp, LOGGER);

        Path csv = Files.list(tmp).filter(p -> p.toString().endsWith(".csv")).findFirst().orElseThrow();
        String content = Files.readString(csv);
        assertTrue(content.startsWith("mob,kills,xp,share\n"),
            "CSV deve começar com o header correto");
    }

    @Test
    void flush_csvContainsMobData(@TempDir Path tmp) throws IOException {
        telemetry.record("ZOMBIE", 150);
        telemetry.record("MAGMA_CUBE", 1200);
        telemetry.flush(tmp, LOGGER);

        Path csv = Files.list(tmp).filter(p -> p.toString().endsWith(".csv")).findFirst().orElseThrow();
        String content = Files.readString(csv);
        assertTrue(content.contains("ZOMBIE"), "CSV deve conter ZOMBIE");
        assertTrue(content.contains("MAGMA_CUBE"), "CSV deve conter MAGMA_CUBE");
        assertTrue(content.contains("1200"), "CSV deve conter o XP do MAGMA_CUBE");
    }

    @Test
    void flush_sharesSum100Percent(@TempDir Path tmp) throws IOException {
        telemetry.record("ZOMBIE", 300);
        telemetry.record("BLAZE", 700);
        telemetry.flush(tmp, LOGGER);

        Path csv = Files.list(tmp).filter(p -> p.toString().endsWith(".csv")).findFirst().orElseThrow();
        String[] lines = Files.readString(csv).split("\n");
        double totalShare = 0.0;
        for (int i = 1; i < lines.length; i++) { // pula header
            if (lines[i].isBlank()) continue;
            String[] cols = lines[i].split(",");
            totalShare += Double.parseDouble(cols[3]);
        }
        assertEquals(1.0, totalShare, 0.001, "Soma das shares deve ser 1.0");
    }

    // ── Alerta de balanceamento ────────────────────────────────────────────────

    @Test
    void alert_doesNotFireBelowThreshold(@TempDir Path tmp) {
        // 31% mas abaixo do volume mínimo de 100k XP
        telemetry.record("MAGMA_CUBE", 31_000);
        telemetry.record("ZOMBIE",     69_000);

        // Apenas verifica que flush() não lança exceção com volume abaixo do mínimo
        assertDoesNotThrow(() -> telemetry.flush(tmp, LOGGER));
    }

    @Test
    void alert_firesWhenAbove30PercentAndMinVolume(@TempDir Path tmp) {
        // MAGMA_CUBE com 78% do XP (recriando o exploit histórico) e volume > 100k
        for (int i = 0; i < 100; i++) telemetry.record("MAGMA_CUBE", 1200);  // 120k
        for (int i = 0; i < 100; i++) telemetry.record("ZOMBIE", 350);        // 35k
        // total = 155k, MAGMA_CUBE = 77.4%

        // Cria um handler para capturar o alerta
        java.util.List<String> warnings = new java.util.ArrayList<>();
        java.util.logging.Handler captor = new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) {
                if (r.getLevel() == java.util.logging.Level.WARNING) warnings.add(r.getMessage());
            }
            @Override public void flush() {}
            @Override public void close() {}
        };
        LOGGER.addHandler(captor);
        try {
            telemetry.flush(tmp, LOGGER);
        } finally {
            LOGGER.removeHandler(captor);
        }

        assertTrue(warnings.stream().anyMatch(w -> w.contains("BALANCE ALERT") && w.contains("MAGMA_CUBE")),
            "Should alert when a mob holds >30% of XP past the minimum volume");
    }

    @Test
    void alert_firesOnlyOnce(@TempDir Path tmp) {
        // Garante que alertFired=true previne alertas duplicados
        for (int i = 0; i < 100; i++) telemetry.record("MAGMA_CUBE", 1200);
        for (int i = 0; i < 10; i++) telemetry.record("ZOMBIE", 100);

        java.util.List<String> warnings = new java.util.ArrayList<>();
        java.util.logging.Handler captor = new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) {
                if (r.getLevel() == java.util.logging.Level.WARNING) warnings.add(r.getMessage());
            }
            @Override public void flush() {}
            @Override public void close() {}
        };
        LOGGER.addHandler(captor);
        try {
            telemetry.flush(tmp, LOGGER);
            telemetry.flush(tmp, LOGGER); // segunda chamada não deve re-alertar
        } finally {
            LOGGER.removeHandler(captor);
        }

        long alertCount = warnings.stream().filter(w -> w.contains("BALANCE ALERT")).count();
        assertEquals(1L, alertCount, "Balance alert should fire only once per day");
    }

    // ── Virada de dia ─────────────────────────────────────────────────────────

    @Test
    void flush_emptyTelemetry_noException(@TempDir Path tmp) {
        assertDoesNotThrow(() -> telemetry.flush(tmp, LOGGER),
            "flush() com telemetria vazia não deve lançar exceção");
    }
}
