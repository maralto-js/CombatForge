package com.nemonicrp.combat.util;

import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

public final class MobUtil {

    private MobUtil() {}

    public static double getMobQuality(LivingEntity mob) {
        Component component = mob.customName();
        String name = component != null ? PlainTextComponentSerializer.plainText().serialize(component) : null;
        if (name != null) {
            if (name.contains("[Evento]")) return 3.0;
            if (name.contains("[Boss]")) return 2.5;
            if (name.contains("ELITE")) return 1.5;
        }
        return 1.0;
    }

    /**
     * Retorna o XP base do mob, priorizando a tabela de MythicMobs quando disponível.
     * Para mobs vanilla ou quando MM não estiver ativo, usa o switch de EntityType.
     */
    public static int getMobBaseXp(LivingEntity mob, MythicMobsHook hook, PluginConfig config) {
        if (hook != null && hook.isMythicMob(mob)) {
            String id = hook.getMythicMobId(mob).orElse("default");
            return config.getMythicMobXp(id);
        }
        return getMobBaseXp(mob.getType());
    }

    /** Overload para EntityType (mantém compatibilidade com /simulate e código legado). */
    public static int getMobBaseXp(EntityType type) {
        return switch (type) {
            case EntityType.ZOMBIE -> 150;
            case EntityType.SKELETON -> 150;
            case EntityType.SPIDER -> 380;
            case EntityType.CREEPER -> 150;
            case EntityType.ENDERMAN -> 700;
            case EntityType.WITCH -> 450;
            case EntityType.HUSK -> 300;
            case EntityType.STRAY -> 300;
            case EntityType.DROWNED -> 300;
            case EntityType.CAVE_SPIDER -> 380;
            case EntityType.WITHER_SKELETON -> 1100;
            case EntityType.SLIME -> 150;
            case EntityType.PHANTOM -> 600;
            case EntityType.BLAZE -> 1000;
            case EntityType.GHAST -> 1000;
            case EntityType.MAGMA_CUBE -> 700;
            case EntityType.PIGLIN -> 850;
            case EntityType.ZOMBIFIED_PIGLIN -> 850;
            case EntityType.HOGLIN -> 850;
            case EntityType.ZOGLIN -> 850;
            case EntityType.VEX -> 850;
            case EntityType.GUARDIAN -> 1500;
            case EntityType.ELDER_GUARDIAN -> 1500;
            case EntityType.SHULKER -> 1200;
            case EntityType.WARDEN -> 1000;
            case EntityType.PILLAGER -> 1200;
            case EntityType.VINDICATOR -> 1200;
            case EntityType.RAVAGER -> 1200;
            case EntityType.EVOKER -> 1200;
            case EntityType.ILLUSIONER -> 1200;
            case EntityType.WITHER -> 2400;
            case EntityType.ENDER_DRAGON -> 4000;
            default -> 100;
        };
    }

    public static boolean isPassiveMob(EntityType type) {
        return switch (type) {
            case EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN,
                 EntityType.RABBIT, EntityType.HORSE, EntityType.DONKEY, EntityType.MULE,
                 EntityType.CAT, EntityType.WOLF, EntityType.OCELOT, EntityType.PARROT,
                 EntityType.FOX, EntityType.TURTLE, EntityType.AXOLOTL, EntityType.GOAT,
                 EntityType.FROG, EntityType.CAMEL, EntityType.SNIFFER, EntityType.VILLAGER,
                 EntityType.WANDERING_TRADER, EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM,
                 EntityType.BAT, EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.DOLPHIN,
                 EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.PUFFERFISH,
                 EntityType.BEE, EntityType.STRIDER, EntityType.ALLAY, EntityType.TADPOLE,
                 EntityType.ARMOR_STAND -> true;
            default -> false;
        };
    }
}
