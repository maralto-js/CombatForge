package com.combatforge.listeners;

import com.combatforge.CombatForgePlugin;
import com.combatforge.api.CombatXpGainEvent;
import com.combatforge.config.MobsConfig;
import com.combatforge.config.PluginConfig;
import com.combatforge.hooks.MythicMobsHook;
import com.combatforge.util.CombatStats;
import com.combatforge.util.CombatTelemetry;
import com.combatforge.util.FarmGuard;
import com.combatforge.util.LevelUtil;
import com.combatforge.util.MobUtil;
import com.combatforge.util.PlayerLeaderboard;
import com.combatforge.util.XpCalculator;
import com.combatforge.util.XpDispatcher;
import com.combatforge.util.XpFloatingTextHandler;
import com.combatforge.util.XpTracker;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;

public class DeathListener implements Listener {

    private final Set<String> warnedMythicIds = ConcurrentHashMap.newKeySet();
    // Populated in onDamage (mob alive, hook reliable) and consumed in onMobDeath.
    // Fixes MythicMobs deregistering at LOWEST priority before our MONITOR handler runs.
    private final ConcurrentHashMap<UUID, Optional<String>> mythicIdCache = new ConcurrentHashMap<>();
    // Mob level captured while the mob is alive, to survive cache TTL expiry
    // during long boss fights (mob-level-cache-ms may be shorter than the fight).
    private final ConcurrentHashMap<UUID, Integer> mobLevelCache = new ConcurrentHashMap<>();

    private final PluginConfig config;
    private final MobsConfig mobsConfig;
    private final XpTracker xpTracker;
    private final CombatForgePlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;
    private final XpFloatingTextHandler floatingText;
    private final FarmGuard farmGuard;
    private final XpDispatcher xpDispatcher;
    private final CombatTelemetry telemetry;
    private final PlayerLeaderboard leaderboard;

    public DeathListener(PluginConfig config, MobsConfig mobsConfig, XpTracker xpTracker,
                         CombatForgePlugin plugin, CombatStats stats, MythicMobsHook mythicHook,
                         XpFloatingTextHandler floatingText, FarmGuard farmGuard,
                         XpDispatcher xpDispatcher, CombatTelemetry telemetry,
                         PlayerLeaderboard leaderboard) {
        this.config = config;
        this.mobsConfig = mobsConfig;
        this.xpTracker = xpTracker;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
        this.floatingText = floatingText;
        this.farmGuard = farmGuard;
        this.xpDispatcher = xpDispatcher;
        this.telemetry = telemetry;
        this.leaderboard = leaderboard;
    }

    public void clearWarnedMythicIds() {
        warnedMythicIds.clear();
    }

    public void invalidateMythicCache(UUID mobId) {
        mythicIdCache.remove(mobId);
    }

    /** Called by CombatForgePlugin.onEntityRemoveFromWorld to keep caches clean. */
    public void invalidateMobLevelCache(UUID mobId) {
        mobLevelCache.remove(mobId);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!config.isXpEnabled()) return;
        if (event.getEntity() instanceof Player) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity mob)) return;
        if (config.isWorldDisabled(mob.getWorld())) return;

        Player player;
        Entity damager = event.getDamager();
        if (damager instanceof Player p) {
            player = p;
        } else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            player = p;
        } else {
            return;
        }

        UUID mobUUID = mob.getUniqueId();

        mythicIdCache.computeIfAbsent(mobUUID, k ->
            mythicHook.isMythicMob(mob) ? mythicHook.getMythicMobId(mob) : Optional.empty()
        );

        // Lock the mob's level on first hit so the death event has the correct
        // value regardless of how long the fight lasts vs the cache TTL.
        mobLevelCache.computeIfAbsent(mobUUID, k -> LevelUtil.getMobLevel(mob));

        xpTracker.addDamage(mobUUID, player.getUniqueId(), event.getDamage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity mob = event.getEntity();
        UUID mobId = mob.getUniqueId();
        if (!config.isXpEnabled()) return;
        if (mob instanceof Player) return;
        if (config.isWorldDisabled(mob.getWorld())) {
            xpTracker.popDamage(mobId);
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }

        Map<UUID, Double> damageMap = xpTracker.popDamage(mobId);

        Optional<String> cached = mythicIdCache.remove(mobId);
        final boolean isMythic = cached != null ? cached.isPresent() : mythicHook.isMythicMob(mob);
        final String mythicId  = cached != null ? cached.orElse(null)
                                                : (isMythic ? mythicHook.getMythicMobId(mob).orElse(null) : null);

        // Use the level captured during combat; fall back to a live query if the
        // mob died without taking player damage (passive kill, environment, etc.).
        Integer cachedLevel = mobLevelCache.remove(mobId);
        final int mobLevel;
        if (cachedLevel != null) {
            mobLevel = cachedLevel;
        } else {
            int live = LevelUtil.getMobLevel(mob);
            mobLevel = live >= 1 ? live : 1;
        }

        if (damageMap == null || damageMap.isEmpty()) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }

        // Known MythicMobs bypass the passive check: IRON_GOLEM, ALLAY, WOLF etc.
        // are used as base types for hostile mobs and must not be silenced here.
        if (isMythic) {
            if (mythicId != null && mobsConfig.isMythicKnown(mythicId)) {
                if (!mobsConfig.isMythicEnabled(mythicId)) {
                    LevelUtil.invalidateMobLevel(mobId);
                    return;
                }
                // Known + enabled MythicMob: skip passive check entirely
            } else {
                if (mythicId != null && warnedMythicIds.add(mythicId)) {
                    plugin.getLogger().warning("[MobsConfig] MythicMob '" + mythicId
                        + "' is not in mobs.yml - using the vanilla config for " + mob.getType().name() + ".");
                }
                if (MobUtil.isPassiveMob(mob.getType())) {
                    LevelUtil.invalidateMobLevel(mobId);
                    return;
                }
                if (!mobsConfig.isVanillaEnabled(mob.getType())) {
                    LevelUtil.invalidateMobLevel(mobId);
                    return;
                }
            }
        } else {
            if (MobUtil.isPassiveMob(mob.getType())) {
                LevelUtil.invalidateMobLevel(mobId);
                return;
            }
            if (!mobsConfig.isVanillaEnabled(mob.getType())) {
                LevelUtil.invalidateMobLevel(mobId);
                return;
            }
        }

        int baseXp = MobUtil.getMobBaseXp(isMythic, mythicId, mob, mobsConfig);
        double quality = MobUtil.getMobQuality(isMythic, mythicId, mob, mobsConfig);
        LevelUtil.invalidateMobLevel(mobId);

        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalDamage <= 0.0) return;

        // The kill is credited to the player who dealt the most damage.
        UUID topDamager = damageMap.entrySet().stream()
            .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);

        stats.incrementKillsTracked();
        Location textLoc = mob.getLocation().add(0.0, 1.2, 0.0);
        final String mobDisplayName = (isMythic && mythicId != null) ? mythicId : mob.getType().name();
        // mobDisplayName doubles as the farm-guard key (unique per mob archetype)
        final int perMobMax = MobUtil.getMobPerKillMax(isMythic, mythicId, mob, mobsConfig);

        for (Map.Entry<UUID, Double> entry : damageMap.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) continue;

            double proportion = entry.getValue() / totalDamage;
            int playerLevel = LevelUtil.getPlayerLevel(player);
            int xp = XpCalculator.calcXp(baseXp, mobLevel, playerLevel, quality, proportion,
                        config.getXpRatioExponent(), config.getXpRatioMin(), config.getXpRatioMax(),
                        config.isXpOverlevelPenaltyEnabled(),
                        config.getXpOverlevelThreshold1(), config.getXpOverlevelFactor1(),
                        config.getXpOverlevelThreshold2(), config.getXpOverlevelFactor2(),
                        config.getXpPerKillMin(), config.getXpPerKillMax());

            // per-mob cap override (e.g. bosses)
            if (perMobMax > 0) xp = Math.min(xp, perMobMax);

            // anti-farm diminishing returns
            if (config.isAntiFarmEnabled()) {
                double drFactor = farmGuard.getDrFactor(player.getUniqueId(), mobDisplayName);
                if (drFactor < 1.0) {
                    xp = Math.max(config.getXpPerKillMin(), (int) Math.floor(xp * drFactor));
                    if (config.isDebugXp()) plugin.getLogger().info(String.format(
                        "[CFXP] Anti-farm DR %.0f%%: %s mob=%s", drFactor * 100, player.getName(), mobDisplayName));
                }
                farmGuard.registerKill(player.getUniqueId(), mobDisplayName);
            }

            // Let other plugins boost or veto the gain before delivery.
            CombatXpGainEvent xpEvent = new CombatXpGainEvent(player, mobDisplayName, mobLevel, playerLevel, xp);
            Bukkit.getPluginManager().callEvent(xpEvent);
            if (xpEvent.isCancelled()) continue;
            xp = xpEvent.getXp();

            if (!xpDispatcher.give(player, xp)) {
                plugin.getLogger().warning("[CFXP] Could not deliver XP to " + player.getName()
                    + " (mob=" + mobDisplayName + " xp=" + xp + "). Check xp-delivery in config.yml.");
            }

            stats.addXpDistributed(xp);
            telemetry.record(mobDisplayName, xp);
            leaderboard.record(player.getUniqueId(), player.getName(), xp,
                player.getUniqueId().equals(topDamager));

            if (config.isDebugXp()) {
                plugin.getLogger().info(String.format(
                    "[CFXP] %s +%d xp | mob=%s lv.%d player lv.%d base=%d Q=%.1f prop=%.2f",
                    player.getName(), xp, mobDisplayName, mobLevel, playerLevel, baseXp, quality, proportion
                ));
            }

            String playerName = player.getName();
            int finalXp = xp;
            double finalQuality = quality;
            Bukkit.getScheduler().runTaskLater((Plugin) plugin, () ->
                floatingText.spawn(textLoc, finalXp, finalQuality, playerName), 1L);
        }
    }

}
