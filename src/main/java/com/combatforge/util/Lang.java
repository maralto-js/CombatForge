package com.combatforge.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Loads player-facing messages from bundled lang/messages_[lang].yml files.
 * English is always loaded as the fallback for any key missing in the selected
 * language. Console/log output is not routed here and stays in English.
 */
public final class Lang {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Map<String, String> messages = new HashMap<>();
    private final Map<String, String> fallback = new HashMap<>();
    private volatile String prefix = "";

    public void load(JavaPlugin plugin, String language) {
        fallback.clear();
        messages.clear();
        loadInto(plugin, "en", fallback);
        String lang = (language == null || language.isBlank()) ? "en" : language;
        if (lang.equals("en")) {
            messages.putAll(fallback);
        } else {
            loadInto(plugin, lang, messages);
        }
        prefix = get("prefix");
    }

    private void loadInto(JavaPlugin plugin, String lang, Map<String, String> target) {
        try (InputStream in = plugin.getResource("lang/messages_" + lang + ".yml")) {
            if (in == null) return;
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(
                new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String key : yml.getKeys(true)) {
                if (yml.isString(key)) target.put(key, yml.getString(key));
            }
        } catch (Exception ignored) {}
    }

    public String get(String key) {
        String v = messages.get(key);
        if (v == null) v = fallback.get(key);
        return v != null ? v : key;
    }

    public Component msg(String key, Object... kv) {
        String s = get(key).replace("{prefix}", prefix);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            s = s.replace("{" + kv[i] + "}", String.valueOf(kv[i + 1]));
        }
        return MM.deserialize(s);
    }

    public void send(CommandSender to, String key, Object... kv) {
        to.sendMessage(msg(key, kv));
    }
}
