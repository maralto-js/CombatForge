package com.combatforge.util;

import com.combatforge.hooks.MythicMobsHook;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class LevelUtil {

    private static volatile boolean papiAvailable = false;
    private static volatile boolean mmcorePlaceholderWarned = false;
    private static volatile MythicMobsHook mythicHook = null;
    private static final ConcurrentHashMap<UUID, long[]> playerLevelCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, long[]> mobLevelCache = new ConcurrentHashMap<>();
    private static volatile long playerCacheTtl = 3000L;
    private static volatile long mobCacheTtl = 60000L;

    // ── Configurable level source (universal integration) ────────────────────
    private static volatile String playerPlaceholder = "%mmocore_level%";
    private static volatile int    playerDefaultLevel = 1;
    private static volatile boolean readMobPdc = true;
    private static volatile Pattern mobNametagPattern = Pattern.compile("(?i)(?:lvl?|level)\\.?\\s*(\\d+)");

    private LevelUtil() {}

    /** Applies the level source from config (called on enable and reload). */
    public static void setPlayerSource(String placeholder, int defaultLevel,
                                       String nametagRegex, boolean pdc) {
        playerPlaceholder  = placeholder != null ? placeholder.trim() : "";
        playerDefaultLevel = Math.max(1, defaultLevel);
        readMobPdc         = pdc;
        try {
            mobNametagPattern = Pattern.compile(nametagRegex);
        } catch (RuntimeException e) {
            mobNametagPattern = Pattern.compile("(?i)(?:lvl?|level)\\.?\\s*(\\d+)");
        }
    }

    public static void init() {
        papiAvailable = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
        mmcorePlaceholderWarned = false;
    }

    /** Resets the placeholder warning flag so errors are logged again after reload. */
    public static void resetWarnings() {
        mmcorePlaceholderWarned = false;
    }

    public static void setMythicHook(MythicMobsHook hook) {
        mythicHook = hook;
    }

    public static void setPlayerCacheTtl(long ms) {
        playerCacheTtl = ms;
    }

    public static void setMobCacheTtl(long ms) {
        mobCacheTtl = ms;
    }

    public static int getPlayerLevel(Player player) {
        UUID id = player.getUniqueId();
        long[] cached = playerLevelCache.get(id);
        if (cached != null && System.currentTimeMillis() - cached[1] < playerCacheTtl) {
            return (int) cached[0];
        }
        int level = fetchPlayerLevel(player);
        playerLevelCache.put(id, new long[]{level, System.currentTimeMillis()});
        return level;
    }

    private static int fetchPlayerLevel(Player player) {
        String ph = playerPlaceholder;
        if (!papiAvailable || ph == null || ph.isBlank()) return playerDefaultLevel;
        String raw = PlaceholderAPI.setPlaceholders(player, ph);
        try {
            return Math.max(1, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            if (!mmcorePlaceholderWarned) {
                mmcorePlaceholderWarned = true;
                Bukkit.getLogger().warning("[CombatForge] Level placeholder '" + ph
                    + "' returned a non-numeric value: '" + raw + "'. Is the expansion registered?"
                    + " All players fall back to level " + playerDefaultLevel + ".");
            }
            return playerDefaultLevel;
        }
    }

    public static void invalidatePlayerLevel(UUID playerId) {
        playerLevelCache.remove(playerId);
    }

    public static int getMobLevel(LivingEntity mob) {
        UUID id = mob.getUniqueId();
        long[] cached = mobLevelCache.get(id);
        if (cached != null && System.currentTimeMillis() - cached[1] < mobCacheTtl) {
            return (int) cached[0];
        }
        int level = computeMobLevel(mob);
        mobLevelCache.put(id, new long[]{level, System.currentTimeMillis()});
        return level;
    }

    private static int computeMobLevel(LivingEntity mob) {
        // 1. MythicMobs level (authoritative for custom mobs)
        if (mythicHook != null && mythicHook.isMythicMob(mob)) {
            int level = mythicHook.getMythicMobLevel(mob);
            if (level >= 1) return level;
        }

        // 2. PersistentDataContainer "level" key (LevelledMobs and similar)
        if (readMobPdc) {
            int pdc = readPdcLevel(mob);
            if (pdc >= 1) return pdc;
        }

        // 3. Name tag matching the configured pattern (e.g. "[Lv.50]", "Level 50")
        Component component = mob.customName();
        String name = component != null ? PlainTextComponentSerializer.plainText().serialize(component) : null;
        if (name != null) {
            Matcher m = mobNametagPattern.matcher(name);
            if (m.find() && m.groupCount() >= 1) {
                try {
                    int lvl = Integer.parseInt(m.group(1));
                    if (lvl >= 1) return lvl;
                } catch (NumberFormatException ignored) {}
            }
        }

        // 3. Fallback por EntityType vanilla
        return getNonMMLevel(mob.getType());
    }

    public static void invalidateMobLevel(UUID mobId) {
        mobLevelCache.remove(mobId);
    }

    // Reads a mob level from any PDC key named "level" (INTEGER, LONG or DOUBLE).
    // Namespace-agnostic so it works with LevelledMobs and similar plugins.
    private static int readPdcLevel(LivingEntity mob) {
        try {
            PersistentDataContainer pdc = mob.getPersistentDataContainer();
            for (NamespacedKey key : pdc.getKeys()) {
                if (!"level".equals(key.getKey())) continue;
                Integer i = pdc.get(key, PersistentDataType.INTEGER);
                if (i != null) return i;
                Long l = pdc.get(key, PersistentDataType.LONG);
                if (l != null) return l.intValue();
                Double d = pdc.get(key, PersistentDataType.DOUBLE);
                if (d != null) return (int) Math.floor(d);
            }
        } catch (RuntimeException ignored) {}
        return -1;
    }

    public static int cleanupCaches() {
        long now = System.currentTimeMillis();
        int removed = 0;
        Iterator<Map.Entry<UUID, long[]>> playerIt = playerLevelCache.entrySet().iterator();
        while (playerIt.hasNext()) {
            if (now - playerIt.next().getValue()[1] > playerCacheTtl * 2L) {
                playerIt.remove();
                removed++;
            }
        }
        Iterator<Map.Entry<UUID, long[]>> mobIt = mobLevelCache.entrySet().iterator();
        while (mobIt.hasNext()) {
            if (now - mobIt.next().getValue()[1] > mobCacheTtl * 2L) {
                mobIt.remove();
                removed++;
            }
        }
        return removed;
    }

    public static void clearCaches() {
        playerLevelCache.clear();
        mobLevelCache.clear();
    }

    public static int playerCacheSize() {
        return playerLevelCache.size();
    }

    public static int mobCacheSize() {
        return mobLevelCache.size();
    }

    public static int getNonMMLevel(EntityType type) {
        return switch (type) {
            // Basic - early progression
            case EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER,
                 EntityType.SPIDER, EntityType.CAVE_SPIDER -> 3;
            // Early-mid variants
            case EntityType.HUSK, EntityType.STRAY, EntityType.DROWNED,
                 EntityType.SLIME, EntityType.PHANTOM, EntityType.BOGGED -> 5;
            // Mid-tier
            case EntityType.VEX -> 8;
            case EntityType.WITCH -> 12;
            case EntityType.WITHER_SKELETON -> 18;
            // Nether
            case EntityType.BLAZE, EntityType.GHAST, EntityType.MAGMA_CUBE,
                 EntityType.PIGLIN, EntityType.ZOMBIFIED_PIGLIN, EntityType.HOGLIN,
                 EntityType.ZOGLIN -> 10;
            // Late-game
            case EntityType.GUARDIAN, EntityType.SHULKER, EntityType.PILLAGER,
                 EntityType.VINDICATOR, EntityType.BREEZE -> 15;
            case EntityType.ELDER_GUARDIAN, EntityType.RAVAGER, EntityType.EVOKER,
                 EntityType.ILLUSIONER -> 20;
            // Boss-tier
            case EntityType.WARDEN -> 35;
            case EntityType.WITHER -> 30;
            case EntityType.ENDER_DRAGON -> 50;
            default -> 1;
        };
    }
}
