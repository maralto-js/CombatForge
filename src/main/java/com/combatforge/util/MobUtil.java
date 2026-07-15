package com.combatforge.util;

import com.combatforge.config.MobsConfig;
import com.combatforge.hooks.MythicMobsHook;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

public final class MobUtil {

    private MobUtil() {}

    /**
     * Returns the elite quality multiplier using a pre-computed mythic identity.
     * Use this overload in death handlers where the mob may already be deregistered.
     */
    public static double getMobQuality(boolean isMythic, String mythicId, LivingEntity mob, MobsConfig mobs) {
        if (isMythic && mythicId != null && mobs.isMythicKnown(mythicId)) {
            return mobs.getMythicEliteMultiplier(mythicId);
        }
        double mult = mobs.getVanillaEliteMultiplier(mob.getType());
        if (mult > 1.0) return mult;
        Component component = mob.customName();
        String name = component != null ? PlainTextComponentSerializer.plainText().serialize(component) : null;
        return mobs.detectQualityFromName(name);
    }

    /**
     * Returns the elite quality multiplier. Only call while the mob is still alive.
     */
    public static double getMobQuality(LivingEntity mob, MythicMobsHook hook, MobsConfig mobs) {
        if (hook != null && hook.isMythicMob(mob)) {
            String id = hook.getMythicMobId(mob).orElse(null);
            return getMobQuality(true, id, mob, mobs);
        }
        return getMobQuality(false, null, mob, mobs);
    }

    /**
     * Returns the base XP for this mob using a pre-computed mythic identity.
     * Use this overload in death handlers where the mob may already be deregistered.
     */
    public static int getMobBaseXp(boolean isMythic, String mythicId, LivingEntity mob, MobsConfig mobs) {
        if (isMythic && mythicId != null && mobs.isMythicKnown(mythicId)) {
            return mobs.getMythicBaseXp(mythicId);
        }
        return mobs.getVanillaBaseXp(mob.getType());
    }

    /**
     * Returns the base XP for this mob. Only call while the mob is still alive.
     */
    public static int getMobBaseXp(LivingEntity mob, MythicMobsHook hook, MobsConfig mobs) {
        if (hook != null && hook.isMythicMob(mob)) {
            String id = hook.getMythicMobId(mob).orElse(null);
            return getMobBaseXp(true, id, mob, mobs);
        }
        return getMobBaseXp(false, null, mob, mobs);
    }

    /**
     * Returns the per-kill XP cap override for this mob, or -1 if the global cap applies.
     * Use this overload in death handlers where the mob may already be deregistered.
     */
    public static int getMobPerKillMax(boolean isMythic, String mythicId, LivingEntity mob, MobsConfig mobs) {
        if (isMythic && mythicId != null && mobs.isMythicKnown(mythicId)) {
            return mobs.getMythicPerKillMax(mythicId);
        }
        return mobs.getVanillaPerKillMax(mob.getType());
    }

    public static boolean isPassiveMob(EntityType type) {
        return switch (type) {
            case EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN,
                 EntityType.RABBIT, EntityType.HORSE, EntityType.DONKEY, EntityType.MULE,
                 EntityType.CAT, EntityType.OCELOT, EntityType.PARROT,
                 EntityType.FOX, EntityType.TURTLE, EntityType.AXOLOTL, EntityType.GOAT,
                 EntityType.FROG, EntityType.CAMEL, EntityType.SNIFFER, EntityType.ARMADILLO,
                 EntityType.VILLAGER, EntityType.WANDERING_TRADER, EntityType.IRON_GOLEM,
                 EntityType.SNOW_GOLEM, EntityType.BAT, EntityType.SQUID, EntityType.GLOW_SQUID,
                 EntityType.DOLPHIN, EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH,
                 EntityType.PUFFERFISH, EntityType.STRIDER, EntityType.ALLAY,
                 EntityType.TADPOLE, EntityType.ARMOR_STAND -> true;
            default -> false;
        };
    }
}
