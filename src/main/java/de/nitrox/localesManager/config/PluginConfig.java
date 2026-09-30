package de.nitrox.localesManager.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public record PluginConfig(String defaultLanguage,
                           String fallbackLanguage,
                           boolean useClientLocale,
                           boolean autoReload,
                           boolean logMissingKeys,
                           Map<String, String> languageNames) {

    public static PluginConfig load(Plugin plugin) {
        var config = plugin.getConfig();
        config.addDefault("default-language", "en_us");
        config.addDefault("fallback-language", "en_us");
        config.addDefault("use-client-locale", true);
        config.addDefault("auto-reload", true);
        config.addDefault("log-missing-keys", true);
        config.options().copyDefaults(true);

        Map<String, String> names = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("language-names");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                Object value = section.get(key);
                if (value != null) {
                    names.put(key.toLowerCase(Locale.ROOT), String.valueOf(value));
                }
            }
        }

        return new PluginConfig(
                config.getString("default-language", "en_us").toLowerCase(Locale.ROOT),
                config.getString("fallback-language", "en_us").toLowerCase(Locale.ROOT),
                config.getBoolean("use-client-locale", true),
                config.getBoolean("auto-reload", true),
                config.getBoolean("log-missing-keys", true),
                Map.copyOf(names));
    }

    public String displayLanguage(String code) {
        String normalized = code.toLowerCase(Locale.ROOT);
        String name = languageNames.get(normalized);
        if (name == null || name.isEmpty() || name.equalsIgnoreCase(normalized)) {
            return normalized;
        }
        return name + " (" + normalized + ")";
    }
}
