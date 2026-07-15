package com.combatforge.config;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;

public class MobsConfig {

    private record MobEntry(boolean enabled, int baseXp, double eliteMultiplier,
                             double damageMeleeMult, double damageRangedMult,
                             int perKillMax) {} // -1 = use global cap

    private volatile Map<EntityType, MobEntry> vanillaTable  = Map.of();
    private volatile Map<String, MobEntry>     mythicTable   = Map.of();
    private volatile Map<String, Double>       elitePatterns = Map.of();

    public void reload(FileConfiguration cfg, Logger logger) {
        // 1. elite-tiers: nome → multiplicador
        Map<String, Double> tiers = new HashMap<>();
        ConfigurationSection tierSec = cfg.getConfigurationSection("elite-tiers");
        if (tierSec != null) {
            for (String k : tierSec.getKeys(false)) {
                tiers.put(k, tierSec.getDouble(k, 1.0));
            }
        }
        tiers.putIfAbsent("none", 1.0);

        // 2. elite-detection: keyword → multiplicador (ordem preservada — maior ganha)
        Map<String, Double> patterns = new LinkedHashMap<>();
        ConfigurationSection detSec = cfg.getConfigurationSection("elite-detection");
        if (detSec != null) {
            for (String k : detSec.getKeys(false)) {
                patterns.put(k, detSec.getDouble(k, 1.0));
            }
        }
        this.elitePatterns = Collections.unmodifiableMap(patterns);

        // 3. vanilla: EntityType → MobEntry
        Map<EntityType, MobEntry> vanilla = new EnumMap<>(EntityType.class);
        ConfigurationSection vanSec = cfg.getConfigurationSection("vanilla");
        if (vanSec != null) {
            for (String key : vanSec.getKeys(false)) {
                try {
                    EntityType type = EntityType.valueOf(key);
                    ConfigurationSection mob = vanSec.getConfigurationSection(key);
                    if (mob == null) continue;
                    boolean enabled    = mob.getBoolean("enabled", true);
                    int baseXp         = mob.getInt("base-xp", 100);
                    double mult        = tiers.getOrDefault(mob.getString("elite-tier", "none"), 1.0);
                    double meleeMult   = mob.getDouble("damage-melee-mult",  1.0);
                    double rangedMult  = mob.getDouble("damage-ranged-mult", 1.0);
                    int    perKillMax  = mob.getInt("per-kill-max", -1);
                    vanilla.put(type, new MobEntry(enabled, baseXp, mult, meleeMult, rangedMult, perKillMax));
                } catch (IllegalArgumentException e) {
                    logger.warning("[MobsConfig] EntityType desconhecido em mobs.yml: " + key);
                }
            }
        }
        this.vanillaTable = Collections.unmodifiableMap(vanilla);

        // 4. mythic-mobs: internalName → MobEntry
        Map<String, MobEntry> mythic = new HashMap<>();
        ConfigurationSection mmSec = cfg.getConfigurationSection("mythic-mobs");
        if (mmSec != null) {
            for (String key : mmSec.getKeys(false)) {
                ConfigurationSection mob = mmSec.getConfigurationSection(key);
                if (mob == null) continue;
                boolean enabled   = mob.getBoolean("enabled", true);
                int baseXp        = mob.getInt("base-xp", 500);
                double mult       = tiers.getOrDefault(mob.getString("elite-tier", "none"), 1.0);
                double meleeMult  = mob.getDouble("damage-melee-mult",  1.0);
                double rangedMult = mob.getDouble("damage-ranged-mult", 1.0);
                int    perKillMax = mob.getInt("per-kill-max", -1);
                mythic.put(key, new MobEntry(enabled, baseXp, mult, meleeMult, rangedMult, perKillMax));
            }
        }
        mythic.putIfAbsent("default", new MobEntry(true, 500, 1.0, 1.0, 1.0, -1));
        this.mythicTable = Collections.unmodifiableMap(mythic);
    }

    // ── Vanilla ───────────────────────────────────────────────────────────────

    public boolean isVanillaEnabled(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e == null || e.enabled();
    }

    public int getVanillaBaseXp(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e != null ? e.baseXp() : 100;
    }

    public double getVanillaEliteMultiplier(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e != null ? e.eliteMultiplier() : 1.0;
    }

    public double getVanillaMeleeDamageMult(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e != null ? e.damageMeleeMult() : 1.0;
    }

    public double getVanillaRangedDamageMult(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e != null ? e.damageRangedMult() : 1.0;
    }

    /** Returns the per-kill XP cap for this vanilla mob, or -1 if the global cap should be used. */
    public int getVanillaPerKillMax(EntityType type) {
        MobEntry e = vanillaTable.get(type);
        return e != null ? e.perKillMax() : -1;
    }

    // ── MythicMobs ────────────────────────────────────────────────────────────

    public boolean isMythicKnown(String id) {
        return mythicTable.containsKey(id);
    }

    public boolean isMythicEnabled(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e == null || e.enabled();
    }

    public int getMythicBaseXp(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e != null ? e.baseXp() : 500;
    }

    public double getMythicEliteMultiplier(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e != null ? e.eliteMultiplier() : 1.0;
    }

    public double getMythicMeleeDamageMult(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e != null ? e.damageMeleeMult() : 1.0;
    }

    public double getMythicRangedDamageMult(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e != null ? e.damageRangedMult() : 1.0;
    }

    /** Returns the per-kill XP cap for this mythic mob, or -1 if the global cap should be used. */
    public int getMythicPerKillMax(String id) {
        MobEntry e = mythicTable.getOrDefault(id, mythicTable.get("default"));
        return e != null ? e.perKillMax() : -1;
    }

    // ── Name-based detection (fallback) ───────────────────────────────────────
    // Used when the mob has no explicitly configured elite-tier > 1.0.

    public double detectQualityFromName(String plainName) {
        if (plainName == null) return 1.0;
        return elitePatterns.entrySet().stream()
            .filter(e -> plainName.contains(e.getKey()))
            .mapToDouble(Map.Entry::getValue)
            .max()
            .orElse(1.0);
    }
}
