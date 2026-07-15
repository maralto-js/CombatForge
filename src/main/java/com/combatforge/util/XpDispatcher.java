package com.combatforge.util;

import com.combatforge.config.PluginConfig;
import com.combatforge.hooks.MmoCoreHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Delivers calculated XP to a player using the mode configured in xp-delivery.
 * Keeps CombatForge independent from any single RPG plugin.
 */
public final class XpDispatcher {

    public enum Mode { MMOCORE, COMMAND, VANILLA, NONE }

    private final JavaPlugin plugin;
    private final PluginConfig config;
    private final MmoCoreHook mmoCoreHook;

    public XpDispatcher(JavaPlugin plugin, PluginConfig config, MmoCoreHook mmoCoreHook) {
        this.plugin = plugin;
        this.config = config;
        this.mmoCoreHook = mmoCoreHook;
    }

    public static Mode parseMode(String raw) {
        if (raw == null) return Mode.MMOCORE;
        return switch (raw.trim().toLowerCase()) {
            case "command" -> Mode.COMMAND;
            case "vanilla" -> Mode.VANILLA;
            case "none" -> Mode.NONE;
            default -> Mode.MMOCORE;
        };
    }

    public static String renderCommand(String template, String playerName, int xp) {
        return template.replace("{player}", playerName).replace("{xp}", Integer.toString(xp));
    }

    /** Delivers xp to the player. Returns false only when nothing could be delivered. */
    public boolean give(Player player, int xp) {
        switch (parseMode(config.getXpDeliveryMode())) {
            case NONE -> {
                return true;
            }
            case VANILLA -> {
                player.giveExp(xp);
                return true;
            }
            case COMMAND -> {
                return runCommand(player, xp);
            }
            case MMOCORE -> {
                if (mmoCoreHook.giveExperience(player, xp)) return true;
                // Fall back to the configured command when the API is unavailable.
                return runCommand(player, xp);
            }
        }
        return false;
    }

    private boolean runCommand(Player player, int xp) {
        String template = config.getXpGiveCommand();
        if (template == null || template.isBlank()) return false;
        String cmd = renderCommand(template, player.getName(), xp);
        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
    }
}
