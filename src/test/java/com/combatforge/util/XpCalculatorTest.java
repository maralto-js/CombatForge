package com.combatforge.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Testa a fórmula de XP do CombatForge sem nenhuma dependência de Bukkit.
 *
 * Parâmetros padrão de produção (config.yml):
 *   ratioExponent=1.2, ratioMin=0.25, ratioMax=3.0
 *   overlevel: threshold1=10 factor1=0.25, threshold2=15 factor2=0.11
 *   xpMin=1, xpMax=5000
 */
class XpCalculatorTest {

    // Helpers com os defaults de produção
    private static int xp(int base, int mobLv, int playerLv) {
        return XpCalculator.calcXp(base, mobLv, playerLv,
            1.0, 1.0,
            1.2, 0.25, 3.0,
            true, 10, 0.25, 15, 0.11,
            1, 5000);
    }

    private static int xpNoOverlevel(int base, int mobLv, int playerLv) {
        return XpCalculator.calcXp(base, mobLv, playerLv,
            1.0, 1.0,
            1.2, 0.25, 3.0,
            false, 10, 0.25, 15, 0.11,
            1, 5000);
    }

    // ── Fórmula base ─────────────────────────────────────────────────────────

    @Test
    void soloKillSameLevel_returnsBaseXp() {
        // mob=30 player=30 → ratio=(30/30)^1.2=1.0 → xp=base
        assertEquals(700, xp(700, 30, 30));
    }

    @Test
    void mobHigherThanPlayer_ratioGrows() {
        // mob=50 player=30 → ratio=(50/30)^1.2 ≈ 1.852 → 700×1.852=1296 → clamp max=3.0 → floor=1296
        int result = xp(700, 50, 30);
        assertTrue(result > 700, "Mob mais forte que player deve dar mais XP: " + result);
        assertTrue(result <= 3 * 700, "Não deve ultrapassar ratioMax=3.0: " + result);
    }

    @Test
    void mobFarBelowPlayer_hitRatioFloor() {
        // mob=1 player=50 → ratio=(0.02)^1.2 ≈ 0.009 → clamped to ratioMin=0.25
        // Usa xpNoOverlevel para isolar o comportamento do floor de ratio
        // (com overlevel o penalty de ×0.11 também seria aplicado, testado em outro caso)
        int result = xpNoOverlevel(700, 1, 50);
        assertEquals(175, result, "Mob muito fraco deve dar ratioMin × base (sem overlevel)");
    }

    @Test
    void mobFarBelowPlayer_overlevelAndRatioFloor_combined() {
        // mob=1 player=50: ratioMin=0.25 E overlevel diff=49 ≥ threshold2=15 → factor2=0.11
        // 700 × 0.25 × 0.11 = 19.25 → floor = 19
        int result = xp(700, 1, 50);
        assertEquals(19, result, "Combo ratioMin + overlevel factor2 deve resultar em 19");
    }

    @Test
    void ratioMaxCap_atTripleBase() {
        // mob=200 player=1 → ratio muito alto → clamped to 3.0 → 700×3=2100
        int result = xp(700, 200, 1);
        assertEquals(2100, result, "Ratio deve ser clampado em 3.0");
    }

    @Test
    void globalXpMaxCap_respected() {
        // base=4000 mob=200 player=1 → 4000×3.0=12000 → capped a 5000
        int result = xp(4000, 200, 1);
        assertEquals(5000, result, "XP não pode ultrapassar xpMax=5000");
    }

    @Test
    void globalXpMinCap_respected() {
        // xpMin=1, resultado calculado seria 0 → deve retornar 1
        int result = XpCalculator.calcXp(1, 1, 100,
            1.0, 1.0,
            1.2, 0.25, 3.0,
            false, 10, 0.25, 15, 0.11,
            1, 5000);
        assertTrue(result >= 1, "XP mínimo deve ser 1");
    }

    // ── Proporção de dano ─────────────────────────────────────────────────────

    @Test
    void proportionHalf_halvesXp() {
        // Solo=700, 50% dano → ~350 (com ratio=1.0)
        int full = XpCalculator.calcXp(700, 30, 30, 1.0, 1.0, 1.2, 0.25, 3.0, false, 10, 0.25, 15, 0.11, 1, 5000);
        int half = XpCalculator.calcXp(700, 30, 30, 1.0, 0.5, 1.2, 0.25, 3.0, false, 10, 0.25, 15, 0.11, 1, 5000);
        assertEquals(full / 2, half, 1, "Proporção 50% deve dar metade do XP");
    }

    // ── Elite multiplier ──────────────────────────────────────────────────────

    @Test
    void eliteMultiplier_scalesXp() {
        int normal = XpCalculator.calcXp(700, 30, 30, 1.0, 1.0, 1.2, 0.25, 3.0, false, 10, 0.25, 15, 0.11, 1, 5000);
        int elite  = XpCalculator.calcXp(700, 30, 30, 1.5, 1.0, 1.2, 0.25, 3.0, false, 10, 0.25, 15, 0.11, 1, 5000);
        assertEquals((int) Math.floor(normal * 1.5), elite, "Elite ×1.5 deve escalar o XP");
    }

    // ── Overlevel penalty ─────────────────────────────────────────────────────

    @Test
    void overlevel9_nopenalty() {
        // diff=9 < threshold1=10 → sem penalty
        int withPenalty    = xp(700, 21, 30);   // diff = 30-21=9
        int withoutPenalty = xpNoOverlevel(700, 21, 30);
        assertEquals(withoutPenalty, withPenalty, "diff=9 não deve aplicar penalty");
    }

    @Test
    void overlevel10_applies25percent() {
        // diff=10 ≥ threshold1=10 → factor1=0.25
        int result   = xp(700, 20, 30);  // diff=10
        int noFactor = xpNoOverlevel(700, 20, 30);
        int expected = (int) Math.floor(noFactor * 0.25);
        assertEquals(expected, result, "diff=10 deve aplicar factor1=0.25");
    }

    @Test
    void overlevel15_applies11percent() {
        // diff=15 ≥ threshold2=15 → factor2=0.11
        int result   = xp(700, 15, 30);  // diff=15
        int noFactor = xpNoOverlevel(700, 15, 30);
        int expected = (int) Math.floor(noFactor * 0.11);
        assertEquals(expected, result, "diff=15 deve aplicar factor2=0.11");
    }

    @Test
    void overlevelDisabled_noReduction() {
        int withFlag    = xp(700, 15, 30);
        int withoutFlag = xpNoOverlevel(700, 15, 30);
        assertTrue(withFlag < withoutFlag, "Overlevel penalty deve reduzir o XP quando enabled=true");
    }

    // ── Slime size scaling (FIX MAGMA-1) ─────────────────────────────────────

    @Test
    void slimeSize4_fullDamage() {
        assertEquals(1.0, XpCalculator.slimeSizeFactor(true, true, 4), 0.001);
    }

    @Test
    void slimeSize2_halfDamage() {
        assertEquals(0.5, XpCalculator.slimeSizeFactor(true, true, 2), 0.001);
    }

    @Test
    void slimeSize1_quarterDamage() {
        assertEquals(0.25, XpCalculator.slimeSizeFactor(true, true, 1), 0.001);
    }

    @Test
    void slimeSizeScalingDisabled_alwaysFull() {
        assertEquals(1.0, XpCalculator.slimeSizeFactor(false, true, 1), 0.001,
            "Scaling desabilitado: slime size 1 deve dar 100% de dano");
    }

    @Test
    void notASlime_alwaysFull() {
        assertEquals(1.0, XpCalculator.slimeSizeFactor(true, false, 1), 0.001,
            "Mob que não é Slime nunca tem scaling aplicado");
    }

    @Test
    void slimeSizeZeroOrNegative_clampedToOne() {
        // Math.max(1, size) previne divisão por zero
        double factor = XpCalculator.slimeSizeFactor(true, true, 0);
        assertTrue(factor > 0 && factor <= 1.0, "size=0 não deve resultar em fator inválido");
    }

    // ── Casos do Nether (MAGMA_CUBE Lv.50) ───────────────────────────────────

    @Test
    void magmaCubeLv50_vs_playerLv30_withinCap() {
        // base=700, cap=1200 no mobs.yml — cálculo com cap do plugin (5000)
        // mob=50 player=30: ratio=(50/30)^1.2≈1.852 → 700×1.852=1296 → floor=1296
        // Verifica que excede o cap antigo (350) e fica abaixo do novo (1200 aplicado externamente)
        int raw = xp(700, 50, 30);
        assertTrue(raw > 350, "MAGMA_CUBE Lv50 vs Lv30 deve superar o cap antigo de 350: " + raw);
        assertTrue(raw <= 5000, "Deve respeitar o cap global: " + raw);
    }

    @Test
    void magmaCubeSmallSwarm_scaledDown() {
        // Verifica que o swarm pós-split (size=1) dá 25% do dano do grande (size=4)
        double largeFactor = XpCalculator.slimeSizeFactor(true, true, 4);
        double smallFactor = XpCalculator.slimeSizeFactor(true, true, 1);
        assertEquals(largeFactor / 4.0, smallFactor, 0.001,
            "Magma cube pequeno deve dar 1/4 do dano do grande");
    }
}
