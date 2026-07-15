package com.combatforge.integration;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import io.lumine.mythic.lib.api.item.NBTItem;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Optional integration: reads NemonicOrb weapon modifiers from a bow's
 * NEMONICORB_MODS NBT tag (requires MythicLib). Kept isolated so it can be
 * removed for a public build by deleting this file, the two references in
 * PlayerDamageListener, and the integrations.nemonicorb-bow-stats config key.
 */
public final class NemonicOrbBowStats {

    private static final Gson GSON = new Gson();
    private static final Type MOD_LIST_TYPE =
        new TypeToken<List<Map<String, Object>>>() {}.getType();

    /**
     * Flat damage bonus to add before the level ratio. Items registered in
     * MMOItems are skipped (MythicLib already processes them). Returns 0 on any
     * miss so callers can add it unconditionally.
     */
    public double extraDamage(ItemStack bow) {
        if (bow == null || bow.getType() == Material.AIR) return 0;
        NBTItem nbt = NBTItem.get(bow);
        String itemId = nbt.getString("MMOITEMS_ITEM_ID");
        if (itemId != null && !itemId.isEmpty()) return 0;
        if (!nbt.hasTag("NEMONICORB_MODS")) return 0;
        String modsJson = nbt.getString("NEMONICORB_MODS");
        if (modsJson == null || modsJson.isEmpty()) return 0;
        try {
            List<Map<String, Object>> mods = GSON.fromJson(modsJson, MOD_LIST_TYPE);
            double extra = 0;
            for (var mod : mods) {
                if (!(mod.get("stats") instanceof Map<?, ?> statMap)) continue;
                extra += extractStat(statMap, "attack-damage");
                extra += extractStat(statMap, "weapon-damage");
                extra += extractStat(statMap, "physical-damage");
                extra += extractStat(statMap, "magic-damage");
                extra += extractStat(statMap, "projectile-damage");
                extra += extractStat(statMap, "fire-damage");
                extra += extractStat(statMap, "ice-damage");
                extra += extractStat(statMap, "lightning-damage");
                extra += extractStat(statMap, "earth-damage");
                extra += extractStat(statMap, "water-damage");
                extra += extractStat(statMap, "wind-damage");
            }
            return extra;
        } catch (Exception e) {
            return 0;
        }
    }

    /** Short NBT summary for the [CFBow] debug line. */
    public String debugString(ItemStack bow) {
        NBTItem nbt = NBTItem.get(bow);
        String modsJson = nbt.hasTag("NEMONICORB_MODS") ? nbt.getString("NEMONICORB_MODS") : "(none)";
        if (modsJson.length() > 120) modsJson = modsJson.substring(0, 120) + "...";
        return "ITEM_ID='" + nbt.getString("MMOITEMS_ITEM_ID") + "' NEMONICORB_MODS=" + modsJson;
    }

    private static double extractStat(Map<?, ?> stats, String key) {
        Object val = stats.get(key);
        return val instanceof Number n ? n.doubleValue() : 0;
    }
}
