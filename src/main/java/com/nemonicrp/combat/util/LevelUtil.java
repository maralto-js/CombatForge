/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  me.clip.placeholderapi.PlaceholderAPI
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
 *  org.bukkit.Bukkit
 *  org.bukkit.entity.EntityType
 *  org.bukkit.entity.LivingEntity
 *  org.bukkit.entity.Player
 */
package com.nemonicrp.combat.util;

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
    private static boolean papiAvailable = false;
    private static final ConcurrentHashMap<UUID, long[]> playerLevelCache = new ConcurrentHashMap();
    private static final ConcurrentHashMap<UUID, long[]> mobLevelCache = new ConcurrentHashMap();
    private static long playerCacheTtl = 1000L;
    private static long mobCacheTtl = 60000L;

    private LevelUtil() {
    }

    public static void init() {
        papiAvailable = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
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
            return (int)cached[0];
        }
        int level = LevelUtil.fetchPlayerLevel(player);
        playerLevelCache.put(id, new long[]{level, System.currentTimeMillis()});
        return level;
    }

    private static int fetchPlayerLevel(Player player) {
        if (!papiAvailable) {
            return 1;
        }
        String raw = PlaceholderAPI.setPlaceholders((Player)player, (String)"%mmocore_level%");
        try {
            int lvl = Integer.parseInt(raw.trim());
            return Math.max(1, lvl);
        }
        catch (NumberFormatException e) {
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
            return (int)cached[0];
        }
        int level = LevelUtil.computeMobLevel(mob);
        mobLevelCache.put(id, new long[]{level, System.currentTimeMillis()});
        return level;
    }

    private static int computeMobLevel(LivingEntity mob) {
        int start;
        int end;
        int idx;
        Component component;
        String name = mob.getCustomName();
        if (name == null && (component = mob.customName()) != null) {
            name = PlainTextComponentSerializer.plainText().serialize(component);
        }
        if (name != null && (idx = name.indexOf("Lv.")) >= 0 && (end = name.indexOf(93, start = idx + 3)) > start) {
            String numPart = name.substring(start, end).replaceAll("\u00a7.", "").replaceAll("<[^>]+>", "").trim();
            try {
                int lvl = Integer.parseInt(numPart);
                if (lvl >= 1) {
                    return lvl;
                }
            }
            catch (NumberFormatException numberFormatException) {
                // empty catch block
            }
        }
        return LevelUtil.getNonMMLevel(mob.getType());
    }

    public static void invalidateMobLevel(UUID mobId) {
        mobLevelCache.remove(mobId);
    }

    public static int cleanupCaches() {
        long now = System.currentTimeMillis();
        int removed = 0;
        Iterator<Map.Entry<UUID, long[]>> playerIt = playerLevelCache.entrySet().iterator();
        while (playerIt.hasNext()) {
            if (now - playerIt.next().getValue()[1] <= playerCacheTtl * 10L) continue;
            playerIt.remove();
            ++removed;
        }
        Iterator<Map.Entry<UUID, long[]>> mobIt = mobLevelCache.entrySet().iterator();
        while (mobIt.hasNext()) {
            if (now - mobIt.next().getValue()[1] <= mobCacheTtl * 2L) continue;
            mobIt.remove();
            ++removed;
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
            case EntityType.SLIME -> 1;
            case EntityType.PHANTOM -> 5;
            case EntityType.VEX -> 8;
            case EntityType.BLAZE, EntityType.GHAST, EntityType.MAGMA_CUBE, EntityType.PIGLIN, EntityType.ZOMBIFIED_PIGLIN, EntityType.HOGLIN, EntityType.ZOGLIN -> 10;
            case EntityType.GUARDIAN, EntityType.SHULKER, EntityType.PILLAGER, EntityType.VINDICATOR -> 15;
            case EntityType.ELDER_GUARDIAN, EntityType.RAVAGER, EntityType.EVOKER, EntityType.ILLUSIONER -> 20;
            case EntityType.WARDEN -> 35;
            case EntityType.WITHER -> 30;
            case EntityType.ENDER_DRAGON -> 50;
            default -> 1;
        };
    }
}
