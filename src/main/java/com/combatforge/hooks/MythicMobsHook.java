package com.combatforge.hooks;

import io.lumine.mythic.bukkit.MythicBukkit;
import org.bukkit.entity.Entity;
import java.util.Optional;

/**
 * Fail-safe wrapper around the MythicMobs API.
 * All calls return safe values when MythicMobs is not present.
 */
public class MythicMobsHook {

    private final boolean enabled;

    public MythicMobsHook(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Returns true if the entity is a mob registered with MythicMobs. */
    public boolean isMythicMob(Entity entity) {
        if (!enabled) return false;
        try {
            return MythicBukkit.inst().getMobManager()
                .getActiveMob(entity.getUniqueId()).isPresent();
        } catch (Exception e) {
            return false;
        }
    }

    /** Returns the MythicMob internalName, or Optional.empty() if not a MythicMob. */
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

    /** Returns the MythicMob level, or -1 if not a MythicMob or no level is set. */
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
