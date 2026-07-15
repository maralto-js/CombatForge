package com.combatforge.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Testa o FarmGuard: janela deslizante de diminishing returns.
 *
 * Config de produção: window=600s, decrement=5%, floor=20%
 */
class FarmGuardTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final String MOB = "MAGMA_CUBE";
    private static final long WINDOW_S = 10L;  // janela curta para os testes
    private static final double DECREMENT = 0.05;
    private static final double FLOOR = 0.20;

    private FarmGuard guard;

    @BeforeEach
    void setUp() {
        guard = new FarmGuard(WINDOW_S, DECREMENT, FLOOR, true);
    }

    // ── Estado inicial ────────────────────────────────────────────────────────

    @Test
    void noKills_returns100Percent() {
        assertEquals(1.0, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Sem kills registrados o fator deve ser 1.0");
    }

    @Test
    void unknownPlayer_returns100Percent() {
        assertEquals(1.0, guard.getDrFactor(UUID.randomUUID(), MOB), 0.001);
    }

    @Test
    void unknownMobType_returns100Percent() {
        guard.registerKill(PLAYER, MOB);
        assertEquals(1.0, guard.getDrFactor(PLAYER, "ZOMBIE"), 0.001,
            "Tipo de mob diferente não deve ser afetado");
    }

    // ── Decremento por kill ───────────────────────────────────────────────────

    @Test
    void firstKill_factorStillFull() {
        // getDrFactor é chamado ANTES de registerKill (comportamento correto)
        assertEquals(1.0, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Antes do primeiro kill o fator é 1.0");
        guard.registerKill(PLAYER, MOB);
    }

    @Test
    void after1Kill_factorDrops5Percent() {
        guard.registerKill(PLAYER, MOB);
        assertEquals(1.0 - DECREMENT, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Após 1 kill o fator deve cair 5%");
    }

    @Test
    void after5Kills_factor75Percent() {
        for (int i = 0; i < 5; i++) guard.registerKill(PLAYER, MOB);
        assertEquals(0.75, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Após 5 kills o fator deve ser 75%");
    }

    @Test
    void after16Kills_factorAtFloor() {
        // 1.0 - 16×0.05 = 0.20 (floor exato)
        for (int i = 0; i < 16; i++) guard.registerKill(PLAYER, MOB);
        assertEquals(FLOOR, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Após 16 kills o fator deve estar no floor (20%)");
    }

    @Test
    void after20Kills_floorEnforced() {
        // 1.0 - 20×0.05 = 0.0 → clampado para floor=0.20
        for (int i = 0; i < 20; i++) guard.registerKill(PLAYER, MOB);
        assertEquals(FLOOR, guard.getDrFactor(PLAYER, MOB), 0.001,
            "Floor nunca pode ser ultrapassado");
    }

    // ── Independência entre jogadores ─────────────────────────────────────────

    @Test
    void differentPlayers_areIndependent() {
        UUID other = UUID.randomUUID();
        for (int i = 0; i < 10; i++) guard.registerKill(PLAYER, MOB);
        assertEquals(1.0, guard.getDrFactor(other, MOB), 0.001,
            "Kills de um jogador não afetam outro");
    }

    // ── Expiração da janela ────────────────────────────────────────────────────

    @Test
    void windowExpired_resetsToFull() throws InterruptedException {
        FarmGuard shortGuard = new FarmGuard(0L, DECREMENT, FLOOR, true); // janela 0s = expira imediatamente
        shortGuard.registerKill(PLAYER, MOB);
        Thread.sleep(5); // qualquer tempo é suficiente para janela de 0s
        assertEquals(1.0, shortGuard.getDrFactor(PLAYER, MOB), 0.001,
            "Janela expirada deve resetar o fator para 1.0");
    }

    // ── Flag enabled=false ────────────────────────────────────────────────────

    @Test
    void disabled_alwaysReturnsFull() {
        FarmGuard disabled = new FarmGuard(WINDOW_S, DECREMENT, FLOOR, false);
        for (int i = 0; i < 20; i++) disabled.registerKill(PLAYER, MOB);
        assertEquals(1.0, disabled.getDrFactor(PLAYER, MOB), 0.001,
            "FarmGuard desabilitado deve sempre retornar 1.0");
    }

    // ── Reload ───────────────────────────────────────────────────────────────

    @Test
    void reload_updatesConfig() {
        for (int i = 0; i < 5; i++) guard.registerKill(PLAYER, MOB);
        guard.reload(WINDOW_S, 0.10, 0.50, true); // decrement maior
        // Kills já registrados continuam contando
        assertEquals(Math.max(0.50, 1.0 - 5 * 0.10), guard.getDrFactor(PLAYER, MOB), 0.001,
            "Reload deve atualizar parâmetros imediatamente");
    }

    // ── Gauge trackedEntries ──────────────────────────────────────────────────

    @Test
    void trackedEntries_countCorrect() {
        assertEquals(0, guard.trackedEntries());
        guard.registerKill(PLAYER, "ZOMBIE");
        guard.registerKill(PLAYER, "MAGMA_CUBE");
        UUID other = UUID.randomUUID();
        guard.registerKill(other, "ZOMBIE");
        assertEquals(3, guard.trackedEntries(),
            "Deve contar player×mob como entradas separadas");
    }

    @Test
    void cleanup_removesExpiredWindows() throws InterruptedException {
        FarmGuard shortGuard = new FarmGuard(0L, DECREMENT, FLOOR, true);
        shortGuard.registerKill(PLAYER, MOB);
        Thread.sleep(5);
        int removed = shortGuard.cleanup();
        assertEquals(1, removed, "Janela expirada deve ser removida no cleanup");
        assertEquals(0, shortGuard.trackedEntries(), "Após cleanup não deve haver entradas");
    }

    @Test
    void clear_removesAllState() {
        guard.registerKill(PLAYER, MOB);
        guard.clear();
        assertEquals(0, guard.trackedEntries());
        assertEquals(1.0, guard.getDrFactor(PLAYER, MOB), 0.001);
    }
}
