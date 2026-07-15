package com.combatforge.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired for each player about to receive combat XP from a kill, before the XP is
 * delivered. Other plugins may change the amount (e.g. weekend boosts) or cancel
 * the gain entirely (e.g. inside arenas). Cancelling skips delivery, floating
 * text and telemetry for that player.
 */
public class CombatXpGainEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String mobId;
    private final int mobLevel;
    private final int playerLevel;
    private int xp;
    private boolean cancelled;

    public CombatXpGainEvent(Player player, String mobId, int mobLevel, int playerLevel, int xp) {
        this.player = player;
        this.mobId = mobId;
        this.mobLevel = mobLevel;
        this.playerLevel = playerLevel;
        this.xp = xp;
    }

    public Player getPlayer() { return player; }

    /** MythicMob internal id, or the vanilla EntityType name. */
    public String getMobId() { return mobId; }

    public int getMobLevel() { return mobLevel; }

    public int getPlayerLevel() { return playerLevel; }

    public int getXp() { return xp; }

    public void setXp(int xp) { this.xp = Math.max(0, xp); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
