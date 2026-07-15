package com.combatforge.config;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

public class PluginConfig {

    public static final double MOB_DAMAGE_EXPONENT    = 0.8;
    public static final double XP_RATIO_EXPONENT_DEFAULT = 2.0;
    public static final double PLAYER_DAMAGE_EXPONENT = 0.5;

    private final Logger logger;
    private volatile boolean mobDamageEnabled;
    private volatile boolean playerDamageEnabled;
    private volatile boolean xpEnabled;
    private volatile boolean debugDamageMob;
    private volatile boolean debugDamagePlayer;
    private volatile boolean debugXp;
    private volatile boolean debugCleanup;
    private volatile double meleeBase;
    private volatile double meleeRatioMax;
    private volatile double rangedBase;
    private volatile double rangedRatioMax;
    private volatile double ratioMin;
    private volatile double minDamageThreshold;
    private volatile double playerRatioMin;
    private volatile double playerRatioMax;
    // Slime/Magma Cube damage scales with size (big=100%, medium=50%, small=25%)
    private volatile boolean slimeSizeScaling;
    private volatile double xpRatioMin;
    private volatile double xpRatioMax;
    private volatile double xpRatioExponent;
    private volatile int xpPerKillMin;
    private volatile int xpPerKillMax;
    private volatile long playerLevelCacheMs;
    private volatile long mobLevelCacheMs;
    private volatile int maxTrackedMobs;
    private volatile int debugRateLimit;
    private volatile String floatingTextCommand;

    // ── Level source (universal integration) ──────────────────────────────────
    private volatile String playerPlaceholder;
    private volatile int    playerDefaultLevel;
    private volatile String mobNametagPattern;
    private volatile boolean readMobPdc;

    // ── Entrega de XP ─────────────────────────────────────────────────────────
    private volatile String xpDeliveryMode;
    private volatile String xpGiveCommand;

    // ── Disabled worlds ───────────────────────────────────────────────────────
    private volatile Set<String> disabledWorlds = Set.of();

    // ── Language ──────────────────────────────────────────────────────────────
    private volatile String language;

    // ── Integrations ──────────────────────────────────────────────────────────
    // Default true so existing configs without the key keep NemonicOrb bow stats.
    private volatile boolean nemonicOrbBowStats;

    // ── Anti-farm ─────────────────────────────────────────────────────────────
    private volatile boolean antiFarmEnabled;
    private volatile long    antiFarmWindowSeconds;
    private volatile double  antiFarmDrDecrement;
    private volatile double  antiFarmDrFloor;

    // ── Overlevel XP penalty (Patch Zonas 0-1, 2026-06-23) ───────────────────
    private volatile boolean xpOverlevelPenaltyEnabled;
    private volatile int     xpOverlevelThreshold1;  // level diff ≥ this → factor1
    private volatile double  xpOverlevelFactor1;
    private volatile int     xpOverlevelThreshold2;  // level diff ≥ this → factor2
    private volatile double  xpOverlevelFactor2;

    public PluginConfig(FileConfiguration config, Logger logger) {
        this.logger = logger;
        this.reload(config);
    }

    public void reload(FileConfiguration config) {
        this.mobDamageEnabled = config.getBoolean("enable-mob-damage-scaling", true);
        this.playerDamageEnabled = config.getBoolean("enable-player-damage-scaling", true);
        this.xpEnabled = config.getBoolean("enable-xp-system", true);
        this.debugDamageMob = config.getBoolean("debug.damage-mob", false);
        this.debugDamagePlayer = config.getBoolean("debug.damage-player", false);
        this.debugXp = config.getBoolean("debug.xp", false);
        this.debugCleanup = config.getBoolean("debug.cleanup", false);
        this.meleeBase = config.getDouble("damage.melee-base", 60.0);
        this.meleeRatioMax = config.getDouble("damage.melee-ratio-max", 1.4);
        this.rangedBase = config.getDouble("damage.ranged-base", 20.0);
        this.rangedRatioMax = config.getDouble("damage.ranged-ratio-max", 2.0);
        this.ratioMin = config.getDouble("damage.ratio-min", 0.2);
        this.minDamageThreshold = config.getDouble("damage.min-damage-threshold", 1.0);
        this.playerRatioMin = config.getDouble("damage.player-ratio-min", 0.7);
        this.playerRatioMax = config.getDouble("damage.player-ratio-max", 1.5);
        this.slimeSizeScaling = config.getBoolean("damage.slime-size-scaling", true);
        this.xpRatioMin = config.getDouble("xp.ratio-min", 0.05);
        this.xpRatioMax = config.getDouble("xp.ratio-max", 3.0);
        this.xpRatioExponent = config.getDouble("xp.ratio-exponent", XP_RATIO_EXPONENT_DEFAULT);
        this.xpPerKillMin = config.getInt("xp.per-kill-min", 1);
        this.xpPerKillMax = config.getInt("xp.per-kill-max", 5000);
        this.playerLevelCacheMs = config.getLong("performance.player-level-cache-ms", 3000L);
        this.mobLevelCacheMs = config.getLong("performance.mob-level-cache-ms", 60000L);
        this.maxTrackedMobs = config.getInt("performance.max-tracked-mobs", 2000);
        this.debugRateLimit = config.getInt("performance.debug-rate-limit", 20);
        this.floatingTextCommand = config.getString("floating-text.on-xp-command", "");

        this.playerPlaceholder  = config.getString("level.player-placeholder", "%mmocore_level%");
        this.playerDefaultLevel = config.getInt("level.player-default", 1);
        this.mobNametagPattern  = config.getString("level.mob-nametag-pattern", "(?i)(?:lvl?|level)\\.?\\s*(\\d+)");
        this.readMobPdc         = config.getBoolean("level.read-mob-pdc", true);

        this.xpDeliveryMode = config.getString("xp-delivery.mode", "mmocore").trim().toLowerCase(Locale.ROOT);
        this.xpGiveCommand  = config.getString("xp-delivery.give-command", "mmocore admin exp give {player} main {xp}");
        this.language = config.getString("language", "en").trim().toLowerCase(Locale.ROOT);
        this.nemonicOrbBowStats = config.getBoolean("integrations.nemonicorb-bow-stats", true);

        Set<String> worlds = new HashSet<>();
        for (String w : config.getStringList("worlds.disabled")) {
            if (w != null && !w.isBlank()) worlds.add(w.toLowerCase(Locale.ROOT));
        }
        this.disabledWorlds = Set.copyOf(worlds);

        this.antiFarmEnabled       = config.getBoolean("anti-farm.enabled", true);
        this.antiFarmWindowSeconds = config.getLong("anti-farm.window-seconds", 600L);
        this.antiFarmDrDecrement   = config.getDouble("anti-farm.dr-decrement", 0.05);
        this.antiFarmDrFloor       = config.getDouble("anti-farm.dr-floor", 0.20);

        this.xpOverlevelPenaltyEnabled = config.getBoolean("xp.overlevel-penalty.enabled", true);
        this.xpOverlevelThreshold1     = config.getInt("xp.overlevel-penalty.threshold1", 10);
        this.xpOverlevelFactor1        = config.getDouble("xp.overlevel-penalty.factor1", 0.25);
        this.xpOverlevelThreshold2     = config.getInt("xp.overlevel-penalty.threshold2", 15);
        this.xpOverlevelFactor2        = config.getDouble("xp.overlevel-penalty.factor2", 0.11);

        this.validate();
    }

    private void validate() {
        if (this.meleeBase <= 0.0) {
            this.warn("damage.melee-base", this.meleeBase, 60.0);
            this.meleeBase = 60.0;
        }
        if (this.rangedBase <= 0.0) {
            this.warn("damage.ranged-base", this.rangedBase, 20.0);
            this.rangedBase = 20.0;
        }
        if (this.minDamageThreshold < 0.0) {
            this.warn("damage.min-damage-threshold", this.minDamageThreshold, 1.0);
            this.minDamageThreshold = 1.0;
        }
        if (this.ratioMin >= this.meleeRatioMax) {
            this.logger.warning("[CombatForge] damage.ratio-min (" + this.ratioMin + ") >= melee-ratio-max (" + this.meleeRatioMax + ") - using defaults 0.2/1.4");
            this.ratioMin = 0.2;
            this.meleeRatioMax = 1.4;
        }
        if (this.ratioMin >= this.rangedRatioMax) {
            this.logger.warning("[CombatForge] damage.ratio-min (" + this.ratioMin + ") >= ranged-ratio-max (" + this.rangedRatioMax + ") - using defaults 0.2/2.0");
            this.ratioMin = 0.2;
            this.rangedRatioMax = 2.0;
        }
        if (this.playerRatioMin >= this.playerRatioMax) {
            this.logger.warning("[CombatForge] player-ratio-min (" + this.playerRatioMin + ") >= player-ratio-max (" + this.playerRatioMax + ") - using defaults 0.7/1.5");
            this.playerRatioMin = 0.7;
            this.playerRatioMax = 1.5;
        }
        if (this.xpRatioMin <= 0.0 || this.xpRatioMin >= this.xpRatioMax) {
            this.logger.warning("[CombatForge] xp ratio-min/max invalid (" + this.xpRatioMin + "/" + this.xpRatioMax + ") - using defaults 0.05/3.0");
            this.xpRatioMin = 0.05;
            this.xpRatioMax = 3.0;
        }
        if (this.xpRatioExponent <= 0.0 || !Double.isFinite(this.xpRatioExponent)) {
            this.warn("xp.ratio-exponent", this.xpRatioExponent, XP_RATIO_EXPONENT_DEFAULT);
            this.xpRatioExponent = XP_RATIO_EXPONENT_DEFAULT;
        }
        if (this.xpPerKillMin > this.xpPerKillMax) {
            this.logger.warning("[CombatForge] xp.per-kill-min (" + this.xpPerKillMin + ") > per-kill-max (" + this.xpPerKillMax + ") - using defaults 1/5000");
            this.xpPerKillMin = 1;
            this.xpPerKillMax = 5000;
        }
        if (this.maxTrackedMobs < 1) {
            this.warn("performance.max-tracked-mobs", this.maxTrackedMobs, 2000);
            this.maxTrackedMobs = 2000;
        }
        if (this.debugRateLimit < 1) {
            this.warn("performance.debug-rate-limit", this.debugRateLimit, 20);
            this.debugRateLimit = 20;
        }
        if (this.playerDefaultLevel < 1) {
            this.warn("level.player-default", this.playerDefaultLevel, 1);
            this.playerDefaultLevel = 1;
        }
        switch (this.xpDeliveryMode) {
            case "mmocore", "command", "vanilla", "none" -> { /* valid */ }
            default -> {
                this.logger.warning("[CombatForge] Invalid xp-delivery.mode ('" + this.xpDeliveryMode
                    + "') - using 'mmocore'. Valid: mmocore, command, vanilla, none");
                this.xpDeliveryMode = "mmocore";
            }
        }
        try {
            java.util.regex.Pattern.compile(this.mobNametagPattern);
        } catch (java.util.regex.PatternSyntaxException e) {
            this.logger.warning("[CombatForge] Invalid level.mob-nametag-pattern - using default. " + e.getMessage());
            this.mobNametagPattern = "(?i)(?:lvl?|level)\\.?\\s*(\\d+)";
        }
    }

    private void warn(String key, double value, double fallback) {
        this.logger.warning("[CombatForge] Invalid config: " + key + "=" + value + " - using fallback " + fallback);
    }

    private void warn(String key, int value, int fallback) {
        this.logger.warning("[CombatForge] Invalid config: " + key + "=" + value + " - using fallback " + fallback);
    }

    public boolean isMobDamageEnabled() { return this.mobDamageEnabled; }
    public boolean isPlayerDamageEnabled() { return this.playerDamageEnabled; }
    public boolean isXpEnabled() { return this.xpEnabled; }
    public boolean isDebugDamageMob() { return this.debugDamageMob; }
    public boolean isDebugDamagePlayer() { return this.debugDamagePlayer; }
    public boolean isDebugXp() { return this.debugXp; }
    public boolean isDebugCleanup() { return this.debugCleanup; }

    public void setDebugAll(boolean value) {
        this.debugDamageMob = value;
        this.debugDamagePlayer = value;
        this.debugXp = value;
        this.debugCleanup = value;
    }

    public boolean isAnyDebugEnabled() {
        return this.debugDamageMob || this.debugDamagePlayer || this.debugXp || this.debugCleanup;
    }

    public double getMeleeBase() { return this.meleeBase; }
    public double getMeleeRatioMax() { return this.meleeRatioMax; }
    public double getRangedBase() { return this.rangedBase; }
    public double getRangedRatioMax() { return this.rangedRatioMax; }
    public double getRatioMin() { return this.ratioMin; }
    public double getMinDamageThreshold() { return this.minDamageThreshold; }
    public double getPlayerRatioMin() { return this.playerRatioMin; }
    public double getPlayerRatioMax() { return this.playerRatioMax; }
    public boolean isSlimeSizeScalingEnabled() { return this.slimeSizeScaling; }
    public double getXpRatioMin() { return this.xpRatioMin; }
    public double getXpRatioMax() { return this.xpRatioMax; }
    public double getXpRatioExponent() { return this.xpRatioExponent; }
    public int getXpPerKillMin() { return this.xpPerKillMin; }
    public int getXpPerKillMax() { return this.xpPerKillMax; }
    public long getPlayerLevelCacheMs() { return this.playerLevelCacheMs; }
    public long getMobLevelCacheMs() { return this.mobLevelCacheMs; }
    public int getMaxTrackedMobs() { return this.maxTrackedMobs; }
    public int getDebugRateLimit() { return this.debugRateLimit; }
    public String getFloatingTextCommand() { return this.floatingTextCommand; }

    public boolean isAntiFarmEnabled()        { return this.antiFarmEnabled; }
    public long    getAntiFarmWindowSeconds()  { return this.antiFarmWindowSeconds; }
    public double  getAntiFarmDrDecrement()    { return this.antiFarmDrDecrement; }
    public double  getAntiFarmDrFloor()        { return this.antiFarmDrFloor; }

    public boolean isXpOverlevelPenaltyEnabled() { return this.xpOverlevelPenaltyEnabled; }
    public int     getXpOverlevelThreshold1()    { return this.xpOverlevelThreshold1; }
    public double  getXpOverlevelFactor1()       { return this.xpOverlevelFactor1; }
    public int     getXpOverlevelThreshold2()    { return this.xpOverlevelThreshold2; }
    public double  getXpOverlevelFactor2()       { return this.xpOverlevelFactor2; }

    public String  getPlayerPlaceholder()  { return this.playerPlaceholder; }
    public int     getPlayerDefaultLevel()  { return this.playerDefaultLevel; }
    public String  getMobNametagPattern()   { return this.mobNametagPattern; }
    public boolean isReadMobPdc()           { return this.readMobPdc; }
    public String  getXpDeliveryMode()      { return this.xpDeliveryMode; }
    public String  getXpGiveCommand()       { return this.xpGiveCommand; }
    public String  getLanguage()            { return this.language; }
    public boolean isNemonicOrbBowStats()   { return this.nemonicOrbBowStats; }

    public boolean isWorldDisabled(World world) {
        if (world == null || this.disabledWorlds.isEmpty()) return false;
        return this.disabledWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }
}
