package com.nemonicrp.combat.util;

import com.nemonicrp.combat.hooks.MythicMobsHook;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

public final class LevelUtil {

    private static volatile boolean papiAvailable = false;
    private static volatile boolean mmcorePlaceholderWarned = false;
    private static volatile MythicMobsHook mythicHook = null;
    private static final ConcurrentHashMap<UUID, long[]> playerLevelCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, long[]> mobLevelCache = new ConcurrentHashMap<>();
    private static volatile long playerCacheTtl = 3000L;
    private static volatile long mobCacheTtl = 60000L;

    private LevelUtil() {}

    public static void init() {
        papiAvailable = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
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
        if (!papiAvailable) return 1;
        String raw = PlaceholderAPI.setPlaceholders(player, "%mmocore_level%");
        try {
            return Math.max(1, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            if (!mmcorePlaceholderWarned) {
                mmcorePlaceholderWarned = true;
                Bukkit.getLogger().warning("[NemonicCombat] %mmocore_level% retornou valor nao-numerico: '"
                    + raw + "'. Expansao MMOCore nao registrada? Todos players = Lv.1!");
            }
            return 1;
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
        // 1. MythicMobs level — autoritativo para custom mobs
        if (mythicHook != null && mythicHook.isMythicMob(mob)) {
            int level = mythicHook.getMythicMobLevel(mob);
            if (level >= 1) return level;
        }

        // 2. Custom name tag no formato [Lv.X]
        Component component = mob.customName();
        String name = component != null ? PlainTextComponentSerializer.plainText().serialize(component) : null;
        if (name != null) {
            int idx = name.indexOf("Lv.");
            if (idx >= 0) {
                int start = idx + 3;
                int end = name.indexOf(']', start);
                if (end > start) {
                    String numPart = name.substring(start, end)
                        .replaceAll("§.", "")
                        .replaceAll("<[^>]+>", "")
                        .trim();
                    try {
                        int lvl = Integer.parseInt(numPart);
                        if (lvl >= 1) return lvl;
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        // 3. Fallback por EntityType vanilla
        return getNonMMLevel(mob.getType());
    }

    public static void invalidateMobLevel(UUID mobId) {
        mobLevelCache.remove(mobId);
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
            // Básicos — início de progressão
            case EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER,
                 EntityType.SPIDER, EntityType.CAVE_SPIDER -> 3;
            // Variantes early-mid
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
