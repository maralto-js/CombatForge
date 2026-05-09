package com.nemonicrp.combat.config;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public class PluginConfig {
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
    private volatile double xpRatioMin;
    private volatile double xpRatioMax;
    private volatile int xpPerKillMin;
    private volatile int xpPerKillMax;
    private volatile long playerLevelCacheMs;
    private volatile long mobLevelCacheMs;
    private volatile int maxTrackedMobs;
    private volatile int debugRateLimit;
    private volatile Map<String, Integer> mythicMobXpTable = Collections.emptyMap();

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
        this.xpRatioMin = config.getDouble("xp.ratio-min", 0.25);
        this.xpRatioMax = config.getDouble("xp.ratio-max", 3.0);
        this.xpPerKillMin = config.getInt("xp.per-kill-min", 1);
        this.xpPerKillMax = config.getInt("xp.per-kill-max", 5000);
        this.playerLevelCacheMs = config.getLong("performance.player-level-cache-ms", 3000L);
        this.mobLevelCacheMs = config.getLong("performance.mob-level-cache-ms", 60000L);
        this.maxTrackedMobs = config.getInt("performance.max-tracked-mobs", 2000);
        this.debugRateLimit = config.getInt("performance.debug-rate-limit", 20);

        Map<String, Integer> table = new HashMap<>();
        ConfigurationSection mmSection = config.getConfigurationSection("mythic-mobs.mob-xp-table");
        if (mmSection != null) {
            for (String key : mmSection.getKeys(false)) {
                int xp = mmSection.getInt(key, 500);
                if (xp > 0) table.put(key, xp);
            }
        }
        if (!table.containsKey("default")) table.put("default", 500);
        this.mythicMobXpTable = Collections.unmodifiableMap(table);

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
            this.logger.warning("[NemonicCombat] damage.ratio-min (" + this.ratioMin + ") >= melee-ratio-max (" + this.meleeRatioMax + ") — usando padrões 0.2/1.4");
            this.ratioMin = 0.2;
            this.meleeRatioMax = 1.4;
        }
        if (this.ratioMin >= this.rangedRatioMax) {
            this.logger.warning("[NemonicCombat] damage.ratio-min (" + this.ratioMin + ") >= ranged-ratio-max (" + this.rangedRatioMax + ") — usando padrões 0.2/2.0");
            this.ratioMin = 0.2;
            this.rangedRatioMax = 2.0;
        }
        if (this.playerRatioMin >= this.playerRatioMax) {
            this.logger.warning("[NemonicCombat] player-ratio-min (" + this.playerRatioMin + ") >= player-ratio-max (" + this.playerRatioMax + ") — usando padrões 0.7/1.5");
            this.playerRatioMin = 0.7;
            this.playerRatioMax = 1.5;
        }
        if (this.xpRatioMin <= 0.0 || this.xpRatioMin >= this.xpRatioMax) {
            this.logger.warning("[NemonicCombat] xp ratio-min/max inválidos (" + this.xpRatioMin + "/" + this.xpRatioMax + ") — usando padrões 0.25/3.0");
            this.xpRatioMin = 0.25;
            this.xpRatioMax = 3.0;
        }
        if (this.xpPerKillMin > this.xpPerKillMax) {
            this.logger.warning("[NemonicCombat] xp.per-kill-min (" + this.xpPerKillMin + ") > per-kill-max (" + this.xpPerKillMax + ") — usando padrões 1/5000");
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
    }

    private void warn(String key, double value, double fallback) {
        this.logger.warning("[NemonicCombat] Config inválida: " + key + "=" + value + " — usando fallback " + fallback);
    }

    private void warn(String key, int value, int fallback) {
        this.logger.warning("[NemonicCombat] Config inválida: " + key + "=" + value + " — usando fallback " + fallback);
    }

    /**
     * Retorna o XP base para um MythicMob pelo seu internalName.
     * Usa 'default' como fallback se o mob não estiver listado.
     */
    public int getMythicMobXp(String internalName) {
        Integer val = mythicMobXpTable.get(internalName);
        if (val != null) return val;
        return mythicMobXpTable.getOrDefault("default", 500);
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
    public double getXpRatioMin() { return this.xpRatioMin; }
    public double getXpRatioMax() { return this.xpRatioMax; }
    public int getXpPerKillMin() { return this.xpPerKillMin; }
    public int getXpPerKillMax() { return this.xpPerKillMax; }
    public long getPlayerLevelCacheMs() { return this.playerLevelCacheMs; }
    public long getMobLevelCacheMs() { return this.mobLevelCacheMs; }
    public int getMaxTrackedMobs() { return this.maxTrackedMobs; }
    public int getDebugRateLimit() { return this.debugRateLimit; }
}
