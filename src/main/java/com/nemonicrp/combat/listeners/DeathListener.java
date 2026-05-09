package com.nemonicrp.combat.listeners;

import com.nemonicrp.combat.NemonicCombatPlugin;
import com.nemonicrp.combat.config.PluginConfig;
import com.nemonicrp.combat.hooks.MythicMobsHook;
import com.nemonicrp.combat.util.CombatStats;
import com.nemonicrp.combat.util.LevelUtil;
import com.nemonicrp.combat.util.MobUtil;
import com.nemonicrp.combat.util.XpTracker;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

public class DeathListener implements Listener {

    private final PluginConfig config;
    private final XpTracker xpTracker;
    private final NemonicCombatPlugin plugin;
    private final CombatStats stats;
    private final MythicMobsHook mythicHook;

    public DeathListener(PluginConfig config, XpTracker xpTracker, NemonicCombatPlugin plugin,
                         CombatStats stats, MythicMobsHook mythicHook) {
        this.config = config;
        this.xpTracker = xpTracker;
        this.plugin = plugin;
        this.stats = stats;
        this.mythicHook = mythicHook;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!config.isXpEnabled()) return;
        if (event.getEntity() instanceof Player) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof LivingEntity mob)) return;

        Player player;
        Entity damager = event.getDamager();
        if (damager instanceof Player p) {
            player = p;
        } else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            player = p;
        } else {
            return;
        }
        xpTracker.addDamage(mob.getUniqueId(), player.getUniqueId(), event.getDamage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMobDeath(EntityDeathEvent event) {
        LivingEntity mob = event.getEntity();
        UUID mobId = mob.getUniqueId();
        if (!config.isXpEnabled()) return;
        if (mob instanceof Player) return;

        Map<UUID, Double> damageMap = xpTracker.popDamage(mobId);
        if (damageMap == null || damageMap.isEmpty()) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }
        if (MobUtil.isPassiveMob(mob.getType())) {
            LevelUtil.invalidateMobLevel(mobId);
            return;
        }

        int baseXp = MobUtil.getMobBaseXp(mob, mythicHook, config);
        int mobLevel = LevelUtil.getMobLevel(mob);
        double quality = MobUtil.getMobQuality(mob);
        LevelUtil.invalidateMobLevel(mobId);

        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalDamage <= 0.0) return;

        stats.killsTracked.incrementAndGet();
        Location textLoc = mob.getLocation().add(0.0, 1.2, 0.0);

        for (Map.Entry<UUID, Double> entry : damageMap.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) continue;

            double proportion = entry.getValue() / totalDamage;
            int playerLevel = LevelUtil.getPlayerLevel(player);
            int xp = calcXp(baseXp, mobLevel, playerLevel, quality, proportion);

            if (Bukkit.getPluginManager().isPluginEnabled("MMOCore")) {
                boolean ok = Bukkit.dispatchCommand(
                    Bukkit.getConsoleSender(),
                    "mmocore admin exp give " + player.getName() + " main " + xp
                );
                if (!ok && config.isDebugXp()) {
                    plugin.getLogger().warning("[NemoXP] dispatch falhou para " + player.getName());
                }
            } else if (config.isDebugXp()) {
                plugin.getLogger().warning("[NemoXP] MMOCore inativo — XP perdido para " + player.getName());
            }

            stats.xpDistributed.addAndGet(xp);

            if (config.isDebugXp()) {
                plugin.getLogger().info(String.format(
                    "[NemoXP] %s +%d xp | mob=%s lv.%d player lv.%d base=%d Q=%.1f prop=%.2f",
                    player.getName(), xp, (mythicHook != null && mythicHook.isMythicMob(mob)) ? mythicHook.getMythicMobId(mob).orElse(mob.getType().name()) : mob.getType().name(), mobLevel, playerLevel, baseXp, quality, proportion
                ));
            }

            // Spawn floating text e skrankupdate em uma única task (economiza 1 BukkitTask por player/kill)
            String playerName = player.getName();
            int finalXp = xp;
            double finalQuality = quality;
            Bukkit.getScheduler().runTaskLater((Plugin) plugin, () ->
                spawnXpFloatingText(textLoc, finalXp, finalQuality, playerName), 1L);
        }
    }

    private void spawnXpFloatingText(Location loc, int xp, double quality, String playerName) {
        // Dispatch skrankupdate na mesma task do spawn do texto (economiza 1 task vs código anterior)
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "skrankupdate " + playerName);

        World world = loc.getWorld();
        if (world == null) return;

        NamedTextColor color = quality >= 2.5 ? NamedTextColor.GOLD : NamedTextColor.YELLOW;
        Component text = Component.text("+" + xp + " XP", color)
            .decoration(TextDecoration.BOLD, true)
            .decoration(TextDecoration.ITALIC, false);

        TextDisplay td = (TextDisplay) world.spawnEntity(loc, EntityType.TEXT_DISPLAY);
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

        // Animação no tick seguinte (cliente precisa receber o spawn packet antes da interpolação)
        Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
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

        Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
            if (td.isValid()) td.remove();
        }, 30L);
    }

    private int calcXp(int base, int mobLevel, int playerLevel, double quality, double proportion) {
        double ratio = Math.pow((double) mobLevel / (double) playerLevel, 1.2);
        ratio = Math.max(config.getXpRatioMin(), Math.min(config.getXpRatioMax(), ratio));
        int xp = (int) Math.floor((double) base * ratio * quality * proportion);
        return Math.max(config.getXpPerKillMin(), Math.min(config.getXpPerKillMax(), xp));
    }
}
