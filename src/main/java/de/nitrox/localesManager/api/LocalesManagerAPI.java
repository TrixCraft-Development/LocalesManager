package de.nitrox.localesManager.api;

import de.nitrox.localesManager.LocalesManager;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Static public API for other plugins. Add LocalesManager as a soft dependency
 * (load order) and use these methods; the instance is discovered automatically.
 */
public final class LocalesManagerAPI {

    private static @Nullable LocalesManager plugin;

    private LocalesManagerAPI() {
    }

    public static void bind(LocalesManager instance) {
        plugin = instance;
    }

    public static void unbind(LocalesManager instance) {
        if (plugin == instance) {
            plugin = null;
        }
    }

    public static boolean isAvailable() {
        return requireOrNull() != null;
    }

    private static @Nullable LocalesManager requireOrNull() {
        LocalesManager local = plugin;
        if (local != null && local.isEnabled()) {
            return local;
        }
        org.bukkit.plugin.Plugin found = org.bukkit.Bukkit.getPluginManager().getPlugin("LocalesManager");
        if (found instanceof LocalesManager manager && manager.isEnabled()) {
            plugin = manager;
            return manager;
        }
        return null;
    }

    private static LocalesManager require() {
        LocalesManager local = requireOrNull();
        if (local == null) {
            throw new IllegalStateException("LocalesManager is not loaded or not enabled");
        }
        return local;
    }

    public static String getLanguage(@Nullable Player player) {
        return require().playerLocales().getLanguage(player);
    }

    public static void setLanguage(Player player, String language) {
        require().playerLocales().setLanguage(player, player.getUniqueId(), language);
    }

    public static Set<String> getAvailableLanguages() {
        return require().localeService().rootLanguages();
    }

    public static Component translate(@Nullable String language, String key, String... placeholders) {
        return require().localeService().translate(language, key, null, toMap(placeholders));
    }

    public static Component translate(@Nullable String language, String key, Map<String, String> placeholders) {
        return require().localeService().translate(language, key, null, placeholders);
    }

    public static Component translate(Player player, String key, String... placeholders) {
        LocalesManager local = require();
        String language = local.playerLocales().getLanguage(player);
        return local.localeService().translate(language, key, player, toMap(placeholders));
    }

    public static List<Component> translateList(@Nullable String language, String key, Map<String, String> placeholders) {
        return require().localeService().translateList(language, key, null, placeholders);
    }

    public static void send(CommandSender receiver, String key, String... placeholders) {
        LocalesManager local = require();
        String language = receiver instanceof Player player
                ? local.playerLocales().getLanguage(player)
                : local.localeConfig().defaultLanguage();
        receiver.sendMessage(local.localeService().translate(language, key,
                receiver instanceof Player p ? p : null, toMap(placeholders)));
    }

    public static void send(CommandSender receiver, String key, Map<String, String> placeholders) {
        LocalesManager local = require();
        String language = receiver instanceof Player player
                ? local.playerLocales().getLanguage(player)
                : local.localeConfig().defaultLanguage();
        receiver.sendMessage(local.localeService().translate(language, key,
                receiver instanceof Player p ? p : null, placeholders));
    }

    public static boolean registerNamespace(String namespace, File folder) {
        return require().localeService().registerNamespace(namespace, folder.toPath());
    }

    public static boolean unregisterNamespace(String namespace) {
        return require().localeService().unregisterNamespace(namespace);
    }

    public static void registerPlaceholder(String name, java.util.function.Function<@Nullable Player, @Nullable String> resolver) {
        require().placeholderService().register(name, resolver);
    }

    public static void unregisterPlaceholder(String name) {
        require().placeholderService().unregister(name);
    }

    public static String raw(@Nullable String language, String key, String fallback) {
        return require().localeService().raw(language, key, fallback);
    }

    private static Map<String, String> toMap(String... placeholders) {
        if (placeholders.length == 0) {
            return Map.of();
        }
        if (placeholders.length % 2 != 0) {
            throw new IllegalArgumentException("Placeholders must be key/value pairs");
        }
        Map<String, String> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i < placeholders.length; i += 2) {
            map.put(placeholders[i], placeholders[i + 1]);
        }
        return map;
    }
}
