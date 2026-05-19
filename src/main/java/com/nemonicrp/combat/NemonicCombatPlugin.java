package com.nemonicrp.combat;

import com.nemonicrp.combat.commands.CombatCommandHandler;
import com.nemonicrp.combat.config.MobsConfig;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.listeners.DeathListener;
import com.nemonicrp.combat.listeners.MobDamageListener;
import com.nemonicrp.combat.listeners.PlayerDamageListener;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.XpFloatingTextHandler;
import com.nemonicrp.combat.util.XpTracker;
import java.io.File;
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

public final class NemonicCombatPlugin extends JavaPlugin implements Listener {

    private PluginConfig cfg;
    private MobsConfig mobsConfig;
    private XpTracker xpTracker;
    private CombatStats stats;
    private DeathListener deathListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cfg = new PluginConfig(getConfig(), getLogger());

        saveResource("mobs.yml", false);
        mobsConfig = new MobsConfig();
        mobsConfig.reload(loadMobsYml(), getLogger());

        stats = new CombatStats();
        xpTracker = new XpTracker(cfg.getMaxTrackedMobs());

        LevelUtil.init();
        LevelUtil.setPlayerCacheTtl(cfg.getPlayerLevelCacheMs());
        LevelUtil.setMobCacheTtl(cfg.getMobLevelCacheMs());

        boolean hasMythic = getServer().getPluginManager().getPlugin("MythicMobs") != null;
        MythicMobsHook mythicHook = new MythicMobsHook(hasMythic);
        LevelUtil.setMythicHook(mythicHook);
        if (hasMythic) {
            getLogger().info("[NemonicCombat] MythicMobs detectado — integração ativada.");
        } else {
            getLogger().info("[NemonicCombat] MythicMobs não encontrado — modo vanilla.");
        }

        boolean hasMMOCore = getServer().getPluginManager().getPlugin("MMOCore") != null;
        if (!hasMMOCore) {
            getLogger().warning("[NemonicCombat] MMOCore não encontrado — XP de kill não será distribuído!");
        }

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new MobDamageListener(cfg, mobsConfig, this, stats, mythicHook), this);
        pm.registerEvents(new PlayerDamageListener(cfg, this, stats, mythicHook), this);
        // Passa cfg (não a string capturada) — leitura dinâmica garante que
        // /nemoniccombat reload propaga mudanças em floating-text.on-xp-command.
        XpFloatingTextHandler floatingText = new XpFloatingTextHandler(this, cfg);
        deathListener = new DeathListener(cfg, mobsConfig, xpTracker, this, stats, mythicHook, floatingText);
        pm.registerEvents(deathListener, this);
        pm.registerEvents(this, this);

        CombatCommandHandler cmdHandler = new CombatCommandHandler(this, cfg, mobsConfig, stats, xpTracker);
        PluginCommand cmd = getCommand("nemoniccombat");
        if (cmd != null) {
            cmd.setExecutor(cmdHandler);
            cmd.setTabCompleter(cmdHandler);
        }

        getServer().getScheduler().runTaskTimer((Plugin) this, () -> {
            int xpRemoved = xpTracker.cleanupStale(300000L);
            int cacheRemoved = LevelUtil.cleanupCaches();
            if ((xpRemoved > 0 || cacheRemoved > 0) && cfg.isDebugCleanup()) {
                getLogger().info(String.format(
                    "[Cleanup] xpTracker=%d | levelCache=%d entradas removidas", xpRemoved, cacheRemoved
                ));
            }
        }, 6000L, 6000L);

        logStatus("ativado");
    }

    @Override
    public void onDisable() {
        getServer().getScheduler().cancelTasks((Plugin) this);
        xpTracker.cleanupStale(0);
        LevelUtil.clearCaches();
        getLogger().info("NemonicCombat desativado.");
    }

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
            // FIX P1: limpar cache de nível do mob ao sair do mundo (morte, despawn, chunk unload)
            deathListener.invalidateMobLevelCache(id);
        }
    }

    public FileConfiguration loadMobsYml() {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), "mobs.yml"));
    }

    public MobsConfig getMobsConfig() { return mobsConfig; }

    private void logStatus(String action) {
        getLogger().info("NemonicCombat " + action
            + " | mob-dmg=" + cfg.isMobDamageEnabled()
            + " | player-dmg=" + cfg.isPlayerDamageEnabled()
            + " | xp=" + cfg.isXpEnabled()
            + " | melee=" + cfg.getMeleeBase() + "×[" + cfg.getRatioMin() + "," + cfg.getMeleeRatioMax() + "]"
            + " | ranged=" + cfg.getRangedBase() + "×[" + cfg.getRatioMin() + "," + cfg.getRangedRatioMax() + "]");
    }
}
