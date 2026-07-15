package com.combatforge;

import com.combatforge.commands.CombatCommandHandler;
import com.combatforge.config.MobsConfig;
import com.combatforge.config.PluginConfig;
import com.combatforge.hooks.MmoCoreHook;
import com.combatforge.hooks.MythicMobsHook;
import com.combatforge.listeners.DeathListener;
import com.combatforge.listeners.MobDamageListener;
import com.combatforge.listeners.PlayerDamageListener;
import com.combatforge.papi.CombatForgeExpansion;
import com.combatforge.util.CombatStats;
import com.combatforge.util.CombatTelemetry;
import com.combatforge.util.FarmGuard;
import com.combatforge.util.Lang;
import com.combatforge.util.LevelUtil;
import com.combatforge.util.PlayerLeaderboard;
import com.combatforge.util.XpDispatcher;
import com.combatforge.util.XpFloatingTextHandler;
import com.combatforge.util.XpTracker;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class CombatForgePlugin extends JavaPlugin implements Listener {

    private PluginConfig cfg;
    private MobsConfig mobsConfig;
    private XpTracker xpTracker;
    private CombatStats stats;
    private DeathListener deathListener;
    private FarmGuard farmGuard;
    private CombatTelemetry telemetry;
    private PlayerLeaderboard leaderboard;
    private final Lang lang = new Lang();

    @Override
    public void onEnable() {
        migrateLegacyDataFolder();
        saveDefaultConfig();
        cfg = new PluginConfig(getConfig(), getLogger());
        lang.load(this, cfg.getLanguage());
        applyLevelSource();

        saveResource("mobs.yml", false);
        mobsConfig = new MobsConfig();
        mobsConfig.reload(loadMobsYml(), getLogger());

        stats = new CombatStats();
        xpTracker = new XpTracker(cfg.getMaxTrackedMobs());
        farmGuard = new FarmGuard(cfg.getAntiFarmWindowSeconds(), cfg.getAntiFarmDrDecrement(),
                                  cfg.getAntiFarmDrFloor(), cfg.isAntiFarmEnabled());

        LevelUtil.init();
        LevelUtil.setPlayerCacheTtl(cfg.getPlayerLevelCacheMs());
        LevelUtil.setMobCacheTtl(cfg.getMobLevelCacheMs());

        boolean hasMythic = getServer().getPluginManager().getPlugin("MythicMobs") != null;
        MythicMobsHook mythicHook = new MythicMobsHook(hasMythic);
        LevelUtil.setMythicHook(mythicHook);
        if (hasMythic) {
            getLogger().info("[CombatForge] MythicMobs detected - integration enabled.");
        } else {
            getLogger().info("[CombatForge] MythicMobs not found - vanilla mode.");
        }

        boolean hasMMOCore = getServer().getPluginManager().getPlugin("MMOCore") != null;
        MmoCoreHook mmoCoreHook = new MmoCoreHook(hasMMOCore, getLogger());
        getLogger().info("[CombatForge] XP delivery mode: " + cfg.getXpDeliveryMode()
            + (hasMMOCore ? " (MMOCore detected)" : ""));
        XpDispatcher xpDispatcher = new XpDispatcher(this, cfg, mmoCoreHook);

        telemetry = new CombatTelemetry();
        leaderboard = new PlayerLeaderboard();
        leaderboard.load(new File(getDataFolder(), "leaderboard.yml"), getLogger());

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new MobDamageListener(cfg, mobsConfig, this, stats, mythicHook), this);
        pm.registerEvents(new PlayerDamageListener(cfg, this, stats, mythicHook), this);
        XpFloatingTextHandler floatingText = new XpFloatingTextHandler(this, cfg);
        deathListener = new DeathListener(cfg, mobsConfig, xpTracker, this, stats, mythicHook,
                                          floatingText, farmGuard, xpDispatcher, telemetry, leaderboard);
        pm.registerEvents(deathListener, this);
        pm.registerEvents(this, this);

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new CombatForgeExpansion(this, stats, telemetry, leaderboard).register();
            getLogger().info("[CombatForge] PlaceholderAPI expansion registered (%combatforge_...%).");
        }

        CombatCommandHandler cmdHandler = new CombatCommandHandler(this, cfg, mobsConfig, stats, xpTracker,
                                                                    farmGuard, telemetry, leaderboard, lang);
        PluginCommand cmd = getCommand("combatforge");
        if (cmd != null) {
            cmd.setExecutor(cmdHandler);
            cmd.setTabCompleter(cmdHandler);
        }

        getServer().getScheduler().runTaskTimer((Plugin) this, () -> {
            int xpRemoved = xpTracker.cleanupStale(300000L);
            int cacheRemoved = LevelUtil.cleanupCaches();
            int drRemoved = farmGuard.cleanup();
            if ((xpRemoved > 0 || cacheRemoved > 0 || drRemoved > 0) && cfg.isDebugCleanup()) {
                getLogger().info(String.format(
                    "[Cleanup] xpTracker=%d | levelCache=%d | farmGuard=%d entries removed",
                    xpRemoved, cacheRemoved, drRemoved
                ));
            }
            // Daily CSV snapshot and leaderboard save on an async thread (both do file IO).
            getServer().getScheduler().runTaskAsynchronously((Plugin) this, () -> {
                telemetry.flush(new File(getDataFolder(), "metrics").toPath(), getLogger());
                leaderboard.save(new File(getDataFolder(), "leaderboard.yml"), getLogger());
            });
        }, 6000L, 6000L);

        logStatus("enabled");
    }

    @Override
    public void onDisable() {
        getServer().getScheduler().cancelTasks((Plugin) this);
        xpTracker.cleanupStale(0);
        LevelUtil.clearCaches();
        farmGuard.clear();
        // Final snapshot of the day; synchronous IO is acceptable during shutdown.
        telemetry.flush(new File(getDataFolder(), "metrics").toPath(), getLogger());
        leaderboard.save(new File(getDataFolder(), "leaderboard.yml"), getLogger());
        getLogger().info("CombatForge disabled.");
    }

    // One-time copy of config.yml/mobs.yml from a legacy plugins/NemonicCombat/
    // folder on first run. The old folder is left untouched as a backup.
    private void migrateLegacyDataFolder() {
        File newDir = getDataFolder();
        File oldDir = new File(newDir.getParentFile(), "NemonicCombat");
        if (newDir.exists() || !oldDir.isDirectory()) return;
        try {
            Files.createDirectories(newDir.toPath());
            for (String name : new String[]{"config.yml", "mobs.yml"}) {
                File src = new File(oldDir, name);
                if (src.isFile()) {
                    Files.copy(src.toPath(), new File(newDir, name).toPath(),
                               StandardCopyOption.REPLACE_EXISTING);
                }
            }
            getLogger().info("[CombatForge] Migrated config from plugins/NemonicCombat/ (originals kept as backup).");
        } catch (IOException e) {
            getLogger().severe("[CombatForge] Failed to migrate legacy config: " + e.getMessage()
                + " - defaults will be used. Copy config.yml/mobs.yml manually.");
        }
    }

    public void reloadFarmGuard() {
        farmGuard.reload(cfg.getAntiFarmWindowSeconds(), cfg.getAntiFarmDrDecrement(),
                         cfg.getAntiFarmDrFloor(), cfg.isAntiFarmEnabled());
    }

    public void applyLevelSource() {
        LevelUtil.setPlayerSource(cfg.getPlayerPlaceholder(), cfg.getPlayerDefaultLevel(),
                                  cfg.getMobNametagPattern(), cfg.isReadMobPdc());
    }

    public void reloadLang() {
        lang.load(this, cfg.getLanguage());
    }

    public Lang getLang() { return lang; }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        LevelUtil.invalidatePlayerLevel(e.getPlayer().getUniqueId());
    }

    public void clearMythicWarnings() {
        deathListener.clearWarnedMythicIds();
    }

    @EventHandler
    public void onEntityRemoveFromWorld(EntityRemoveFromWorldEvent e) {
        if (e.getEntity() instanceof Mob) {
            UUID id = e.getEntity().getUniqueId();
            LevelUtil.invalidateMobLevel(id);
            xpTracker.popDamage(id);
            deathListener.invalidateMythicCache(id);
            // Clear the mob level cache when it leaves the world (death, despawn, chunk unload)
            deathListener.invalidateMobLevelCache(id);
        }
    }

    public FileConfiguration loadMobsYml() {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), "mobs.yml"));
    }

    public MobsConfig getMobsConfig() { return mobsConfig; }

    private void logStatus(String action) {
        getLogger().info("CombatForge " + action
            + " | mob-dmg=" + cfg.isMobDamageEnabled()
            + " | player-dmg=" + cfg.isPlayerDamageEnabled()
            + " | xp=" + cfg.isXpEnabled()
            + " | melee=" + cfg.getMeleeBase() + "×[" + cfg.getRatioMin() + "," + cfg.getMeleeRatioMax() + "]"
            + " | ranged=" + cfg.getRangedBase() + "×[" + cfg.getRatioMin() + "," + cfg.getRangedRatioMax() + "]");
    }
}
