package com.nemonicrp.combat.commands;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.MobsConfig;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.XpTracker;
import java.util.List;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;

public class CombatCommandHandler implements CommandExecutor, TabCompleter {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final NemonicCombatPlugin plugin;
    private final PluginConfig cfg;
    private final MobsConfig mobsConfig;
    private final CombatStats stats;
    private final XpTracker xpTracker;

    public CombatCommandHandler(NemonicCombatPlugin plugin, PluginConfig cfg,
                                MobsConfig mobsConfig, CombatStats stats, XpTracker xpTracker) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.mobsConfig = mobsConfig;
        this.stats = stats;
        this.xpTracker = xpTracker;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nemoniccombat.admin")) {
            sender.sendMessage(MM.deserialize("<red>Sem permissão."));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(MM.deserialize("<gold>/nemoniccombat <white><reload | debug <on|off> | status [reset] | simulate <mobLv> <playerLv>>"));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                cfg.reload(plugin.getConfig());
                mobsConfig.reload(plugin.loadMobsYml(), plugin.getLogger());
                xpTracker.setMaxTrackedMobs(cfg.getMaxTrackedMobs());
                LevelUtil.setPlayerCacheTtl(cfg.getPlayerLevelCacheMs());
                LevelUtil.setMobCacheTtl(cfg.getMobLevelCacheMs());
                plugin.clearMythicWarnings();
                String msg = "Recarregado | mob-dmg=" + cfg.isMobDamageEnabled()
                    + " | player-dmg=" + cfg.isPlayerDamageEnabled()
                    + " | xp=" + cfg.isXpEnabled()
                    + " | ranged=" + cfg.getRangedBase() + "×[0.2," + cfg.getRangedRatioMax() + "]"
                    + " | melee=" + cfg.getMeleeBase() + "×[0.2," + cfg.getMeleeRatioMax() + "]";
                plugin.getLogger().info("[NemonicCombat] " + msg);
                sender.sendMessage(MM.deserialize("<green>[NemonicCombat] <white>" + msg));
            }
            case "debug" -> {
                if (args.length < 2) {
                    sender.sendMessage(MM.deserialize("<gold>Uso: <white>/nemoniccombat debug <on|off>"));
                    return true;
                }
                boolean enable = args[1].equalsIgnoreCase("on");
                cfg.setDebugAll(enable);
                sender.sendMessage(MM.deserialize("<gold>[NemonicCombat] <white>Debug: "
                    + (enable ? "<green>ON" : "<red>OFF")
                    + " <gray>(damage-mob, damage-player, xp, cleanup)"));
                plugin.getLogger().info("Debug: " + (enable ? "ON" : "OFF") + " — por " + sender.getName());
            }
            case "status" -> {
                if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
                    stats.reset();
                    sender.sendMessage(MM.deserialize("<green>[NemonicCombat] <white>Métricas resetadas."));
                    plugin.getLogger().info("Métricas resetadas por " + sender.getName());
                    return true;
                }
                long uptime = stats.uptimeSeconds();
                sender.sendMessage(MM.deserialize("<gold>[NemonicCombat] <white>Status:"));
                sender.sendMessage(MM.deserialize("  <gray>Uptime: <white>"
                    + uptime / 3600L + "h " + uptime % 3600L / 60L + "m " + uptime % 60L + "s"));
                sender.sendMessage(MM.deserialize("  <gray>mob-dmg: <white>" + cfg.isMobDamageEnabled()
                    + " <gray>| player-dmg: <white>" + cfg.isPlayerDamageEnabled()
                    + " <gray>| xp: <white>" + cfg.isXpEnabled()));
                sender.sendMessage(MM.deserialize("  <gray>debug: <white>mob=" + cfg.isDebugDamageMob()
                    + " player=" + cfg.isDebugDamagePlayer()
                    + " xp=" + cfg.isDebugXp()
                    + " cleanup=" + cfg.isDebugCleanup()));
                sender.sendMessage(MM.deserialize("  <gray>Melee: <white>base=" + cfg.getMeleeBase()
                    + " max=" + cfg.getMeleeRatioMax()));
                sender.sendMessage(MM.deserialize("  <gray>Ranged: <white>base=" + cfg.getRangedBase()
                    + " max=" + cfg.getRangedRatioMax()));
                sender.sendMessage(MM.deserialize("  <gray>Métricas: <white>mob-hits=" + stats.getMobHits()
                    + " skipped=" + stats.getMobHitsSkipped()
                    + " player-hits=" + stats.getPlayerHits()));
                sender.sendMessage(MM.deserialize("  <gray>Kills: <white>" + stats.getKillsTracked()
                    + " <gray>| XP total: <white>" + stats.getXpDistributed()));
                sender.sendMessage(MM.deserialize("  <gray>XpTracker: <white>"
                    + xpTracker.trackedMobs() + "/" + cfg.getMaxTrackedMobs() + " mobs"));
                sender.sendMessage(MM.deserialize("  <gray>LevelCache: <white>players="
                    + LevelUtil.playerCacheSize() + " mobs=" + LevelUtil.mobCacheSize()));
            }
            case "simulate" -> {
                if (args.length < 3) {
                    sender.sendMessage(MM.deserialize("<gold>Uso: <white>/nemoniccombat simulate <mobLv> <playerLv>"));
                    return true;
                }
                try {
                    int mobLv = Integer.parseInt(args[1]);
                    int playerLv = Integer.parseInt(args[2]);
                    if (mobLv < 1 || playerLv < 1) throw new NumberFormatException();

                    double rawRatio = Math.pow((double) mobLv / playerLv, PluginConfig.MOB_DAMAGE_EXPONENT);
                    double meleeR = Math.max(cfg.getRatioMin(), Math.min(cfg.getMeleeRatioMax(), rawRatio));
                    double rangedR = Math.max(cfg.getRatioMin(), Math.min(cfg.getRangedRatioMax(), rawRatio));
                    double melee = cfg.getMeleeBase() * meleeR;
                    double ranged = cfg.getRangedBase() * rangedR;
                    double xpRatio = Math.pow((double) mobLv / playerLv, PluginConfig.XP_RATIO_EXPONENT);
                    xpRatio = Math.max(cfg.getXpRatioMin(), Math.min(cfg.getXpRatioMax(), xpRatio));
                    double pRatio = Math.pow((double) playerLv / mobLv, PluginConfig.PLAYER_DAMAGE_EXPONENT);
                    pRatio = Math.max(cfg.getPlayerRatioMin(), Math.min(cfg.getPlayerRatioMax(), pRatio));

                    sender.sendMessage(MM.deserialize("<gold>[Simulate] <white>Mob Lv." + mobLv + " vs Player Lv." + playerLv));
                    sender.sendMessage(MM.deserialize(String.format("  <gray>Mob→Player Melee : <white>%.1f×%.2f = <yellow>%.1f dmg", cfg.getMeleeBase(), meleeR, melee)));
                    sender.sendMessage(MM.deserialize(String.format("  <gray>Mob→Player Ranged: <white>%.1f×%.2f = <yellow>%.1f dmg", cfg.getRangedBase(), rangedR, ranged)));
                    sender.sendMessage(MM.deserialize(String.format("  <gray>Player→Mob ratio : <white>×%.2f <gray>(clamp %.1f–%.1f)", pRatio, cfg.getPlayerRatioMin(), cfg.getPlayerRatioMax())));
                    sender.sendMessage(MM.deserialize(String.format("  <gray>XP ratio         : <white>×%.3f <gray>(clamp %.2f–%.1f)", xpRatio, cfg.getXpRatioMin(), cfg.getXpRatioMax())));
                    sender.sendMessage(MM.deserialize("  <gray>XP exemplos <dark_gray>(base × xp-ratio × elite | cap " + cfg.getXpPerKillMax() + "):"));
                    for (EntityType et : new EntityType[]{ EntityType.ZOMBIE, EntityType.ENDERMAN, EntityType.WARDEN, EntityType.WITHER, EntityType.ENDER_DRAGON }) {
                        int base = mobsConfig.getVanillaBaseXp(et);
                        double elite = mobsConfig.getVanillaEliteMultiplier(et);
                        int xp = Math.max(cfg.getXpPerKillMin(), Math.min(cfg.getXpPerKillMax(), (int) Math.floor(base * xpRatio * elite)));
                        String eliteTag = elite > 1.0 ? String.format(" <green>×%.1f</green>", elite) : "";
                        sender.sendMessage(MM.deserialize(
                            "    <gray>" + et.name().toLowerCase() + " <dark_gray>base=" + base + eliteTag + String.format(" <gray>→ <yellow>%d xp", xp)));
                    }
                } catch (NumberFormatException e) {
                    sender.sendMessage(MM.deserialize("<red>Números inválidos. Uso: /nemoniccombat simulate <mobLv> <playerLv>"));
                }
            }
            default -> sender.sendMessage(MM.deserialize("<gold>/nemoniccombat <white><reload | debug <on|off> | status [reset] | simulate <mobLv> <playerLv>>"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("reload", "debug", "status", "simulate");
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) return List.of("on", "off");
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) return List.of("reset");
        return List.of();
    }
}
