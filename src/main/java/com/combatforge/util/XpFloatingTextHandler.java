package com.combatforge.util;

import com.combatforge.config.PluginConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public final class XpFloatingTextHandler {

    private final Plugin plugin;
    // Config is read at each spawn (not captured up front) so /combatforge reload
    // propagates floating-text.on-xp-command changes without a restart.
    private final PluginConfig cfg;

    public XpFloatingTextHandler(Plugin plugin, PluginConfig cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    public void spawn(Location loc, int xp, double quality, String playerName) {
        String onXpCommand = cfg.getFloatingTextCommand();
        if (onXpCommand != null && !onXpCommand.isBlank()) {
            String cmd = onXpCommand.replace("{player}", playerName);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }

        World world = loc.getWorld();
        if (world == null) return;

        NamedTextColor color = quality >= 2.5 ? NamedTextColor.GOLD : NamedTextColor.YELLOW;
        Component text = Component.text("+" + xp + " XP", color)
            .decoration(TextDecoration.BOLD, true)
            .decoration(TextDecoration.ITALIC, false);

        TextDisplay td = (TextDisplay) world.spawnEntity(loc, EntityType.TEXT_DISPLAY);
        if (td == null) return;
        td.text(text);
        td.setBillboard(Display.Billboard.CENTER);
        td.setSeeThrough(false);
        td.setViewRange(24.0f);
        td.setShadowed(true);
        td.setTransformation(new Transformation(
            new Vector3f(0f, 0f, 0f),
            new AxisAngle4f(0f, 0f, 0f, 1f),
            new Vector3f(0.6f, 0.6f, 0.6f),
            new AxisAngle4f(0f, 0f, 0f, 1f)
        ));

        // Animate on the next tick — client needs to receive the spawn packet before interpolation
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!td.isValid()) return;
            td.setInterpolationDelay(0);
            td.setInterpolationDuration(20);
            td.setTransformation(new Transformation(
                new Vector3f(0f, 0.8f, 0f),
                new AxisAngle4f(0f, 0f, 0f, 1f),
                new Vector3f(0.6f, 0.6f, 0.6f),
                new AxisAngle4f(0f, 0f, 0f, 1f)
            ));
        }, 1L);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (td.isValid()) td.remove();
        }, 30L);
    }
}
