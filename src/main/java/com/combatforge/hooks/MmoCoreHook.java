package com.combatforge.hooks;

import java.util.logging.Logger;
import net.Indyuce.mmocore.api.player.PlayerData;
import net.Indyuce.mmocore.experience.EXPSource;
import org.bukkit.entity.Player;

/**
 * Fail-safe wrapper around the MMOCore API.
 *
 * XP is delivered via PlayerData#giveExperience instead of dispatching the
 * "mmocore admin exp give" command: no string parsing, no silent syntax
 * failures, and the source is recorded as EXPSource.SOURCE (combat).
 *
 * The native MMOCore hologram is disabled (hologramLocation = null); CombatForge
 * uses its own floating text instead. splitExp = false because the DeathListener
 * already splits XP by damage proportion.
 */
public class MmoCoreHook {

    private final boolean enabled;
    private final Logger logger;
    /** LinkageError = incompatible/missing API; disables the API path for good. */
    private volatile boolean apiUnavailable = false;
    private volatile boolean transientWarned = false;

    public MmoCoreHook(boolean enabled, Logger logger) {
        this.enabled = enabled;
        this.logger = logger;
    }

    public boolean isEnabled() {
        return enabled && !apiUnavailable;
    }

    /**
     * @return true if XP was delivered via the API; false if the caller should
     *         fall back to a console command.
     */
    public boolean giveExperience(Player player, int xp) {
        if (!enabled || apiUnavailable) return false;
        try {
            PlayerData data = PlayerData.get(player.getUniqueId());
            data.giveExperience((double) xp, EXPSource.SOURCE, null, false);
            return true;
        } catch (LinkageError e) {
            // Missing class/method - incompatible MMOCore version.
            apiUnavailable = true;
            logger.warning("[CombatForge] Incompatible MMOCore API (" + e.getClass().getSimpleName()
                + ") - falling back to command delivery permanently.");
            return false;
        } catch (Exception e) {
            // Transient failure (e.g. PlayerData not loaded yet) - only this call falls back.
            if (!transientWarned) {
                transientWarned = true;
                logger.warning("[CombatForge] giveExperience failed for " + player.getName()
                    + " (" + e.getMessage() + ") - falling back to command for this kill.");
            }
            return false;
        }
    }
}
