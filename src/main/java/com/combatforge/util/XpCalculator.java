package com.combatforge.util;

/**
 * Pure XP formula, extracted from DeathListener so it can be unit-tested without
 * Bukkit/Paper.
 *
 * Formula: floor(base * clamp(ratioMin, ratioMax, (mobLv/playerLv)^exp) * quality * proportion)
 * with an overlevel penalty and a final clamp to [xpMin, xpMax].
 */
public final class XpCalculator {

    private XpCalculator() {}

    /**
     * Calculates the XP a specific player earns from a kill.
     *
     * @param base          mob base XP (from mobs.yml)
     * @param mobLevel      mob level
     * @param playerLevel   player level
     * @param quality       elite multiplier (1.0 = none, 1.5 = elite, etc.)
     * @param proportion    share of damage attributed to this player (0.0-1.0)
     * @param ratioExponent ratio exponent (config: xp.ratio-exponent)
     * @param ratioMin      lower clamp of the ratio
     * @param ratioMax      upper clamp of the ratio
     * @param overlevelEnabled  overlevel penalty flag
     * @param threshold1    minimum level diff to apply factor1
     * @param factor1       multiplier for threshold1
     * @param threshold2    minimum level diff to apply factor2
     * @param factor2       multiplier for threshold2
     * @param xpMin         global minimum cap
     * @param xpMax         global maximum cap
     * @return final XP (integer >= xpMin)
     */
    public static int calcXp(
            int base, int mobLevel, int playerLevel,
            double quality, double proportion,
            double ratioExponent, double ratioMin, double ratioMax,
            boolean overlevelEnabled,
            int threshold1, double factor1,
            int threshold2, double factor2,
            int xpMin, int xpMax) {

        double ratio = Math.pow((double) mobLevel / (double) playerLevel, ratioExponent);
        ratio = Math.max(ratioMin, Math.min(ratioMax, ratio));
        double xpD = base * ratio * quality * proportion;

        if (overlevelEnabled) {
            int diff = playerLevel - mobLevel;
            if (diff >= threshold2) {
                xpD *= factor2;
            } else if (diff >= threshold1) {
                xpD *= factor1;
            }
        }

        int xp = (int) Math.floor(xpD);
        return Math.max(xpMin, Math.min(xpMax, xp));
    }

    /**
     * Damage scale factor for Slime/Magma Cube. Returns 1.0 when scaling is off
     * or the mob is not a Slime.
     *
     * @param slimeSizeScalingEnabled config flag
     * @param isSlime                 true if the mob is a Slime
     * @param slimeSize               slime size (1=small, 2=medium, 4=big)
     * @return damage multiplier in [0.25, 1.0]
     */
    public static double slimeSizeFactor(boolean slimeSizeScalingEnabled, boolean isSlime, int slimeSize) {
        if (!slimeSizeScalingEnabled || !isSlime) return 1.0;
        return Math.min(1.0, Math.max(1, slimeSize) / 4.0);
    }
}
