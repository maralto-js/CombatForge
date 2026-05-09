package com.nemonicrp.combat.hooks;

import io.lumine.mythic.bukkit.MythicBukkit;
import org.bukkit.entity.Entity;
import java.util.Optional;

/**
 * Wrapper fail-safe para a API do MythicMobs.
 * Todas as chamadas retornam valores seguros se MythicMobs não estiver presente.
 */
public class MythicMobsHook {

    private final boolean enabled;

    public MythicMobsHook(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Retorna true se a entidade é um mob registrado no MythicMobs. */
    public boolean isMythicMob(Entity entity) {
        if (!enabled) return false;
        try {
            return MythicBukkit.inst().getMobManager()
                .getActiveMob(entity.getUniqueId()).isPresent();
        } catch (Exception e) {
            return false;
        }
    }

    /** Retorna o internalName do MythicMob, ou Optional.empty() se não for MM. */
    public Optional<String> getMythicMobId(Entity entity) {
        if (!enabled) return Optional.empty();
        try {
            return MythicBukkit.inst().getMobManager()
                .getActiveMob(entity.getUniqueId())
                .map(mob -> mob.getType().getInternalName());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** Retorna o nível do MythicMob, ou -1 se não for MM ou não tiver nível definido. */
    public int getMythicMobLevel(Entity entity) {
        if (!enabled) return -1;
        try {
            return MythicBukkit.inst().getMobManager()
                .getActiveMob(entity.getUniqueId())
                .map(mob -> (int) mob.getLevel())
                .orElse(-1);
        } catch (Exception e) {
            return -1;
        }
    }
}
