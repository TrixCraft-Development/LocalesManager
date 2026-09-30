package de.nitrox.localesManager.player;

import de.nitrox.localesManager.LocalesManager;
import de.nitrox.localesManager.event.PlayerLocaleChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerLocaleService {

    private final LocalesManager plugin;
    private final Map<UUID, String> active = new ConcurrentHashMap<>();

    public PlayerLocaleService(LocalesManager plugin) {
        this.plugin = plugin;
    }

    public String getLanguage(@Nullable Player player) {
        if (player == null) {
            return plugin.localeConfig().defaultLanguage();
        }
        return getLanguage(player.getUniqueId(), player);
    }

    public String getLanguage(UUID uuid, @Nullable Player onlinePlayer) {
        String stored = active.get(uuid);
        if (stored != null) {
            return stored;
        }
        String fromFile = readFromDisk(uuid);
        if (fromFile != null && plugin.localeService().isAvailable(fromFile)) {
            active.put(uuid, fromFile);
            return fromFile;
        }
        if (plugin.localeConfig().useClientLocale() && onlinePlayer != null) {
            String client = normalize(onlinePlayer.locale().toString());
            if (plugin.localeService().isAvailable(client)) {
                return client;
            }
        }
        return plugin.localeConfig().defaultLanguage();
    }

    public String getLanguage(OfflinePlayer player) {
        return getLanguage(player.getUniqueId(), player.getPlayer());
    }

    public boolean setLanguage(@Nullable Player player, UUID uuid, String language) {
        String lang = normalize(language);
        if (!plugin.localeService().isAvailable(lang)) {
            return false;
        }
        String previous = active.put(uuid, lang);
        if (previous == null) {
            previous = readFromDisk(uuid);
        }
        if (lang.equalsIgnoreCase(previous)) {
            writeToDisk(uuid, lang);
            return true;
        }
        writeToDisk(uuid, lang);
        OfflinePlayer offline = player != null ? player : Bukkit.getOfflinePlayer(uuid);
        Bukkit.getPluginManager().callEvent(new PlayerLocaleChangeEvent(offline, previous, lang));
        return true;
    }

    public void unload(UUID uuid) {
        active.remove(uuid);
    }

    public void reloadAll() {
        active.clear();
    }

    private static String normalize(String language) {
        return language.toLowerCase(Locale.ROOT).replace('-', '_');
    }

    private File file(UUID uuid) {
        return new File(plugin.getDataFolder(), "players" + File.separator + uuid + ".yml");
    }

    private @Nullable String readFromDisk(UUID uuid) {
        File f = file(uuid);
        if (!f.isFile()) {
            return null;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        return cfg.getString("language");
    }

    private void writeToDisk(UUID uuid, String language) {
        File f = file(uuid);
        File parent = f.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Could not create players directory: " + parent);
            return;
        }
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("language", language);
        try {
            cfg.save(f);
        } catch (IOException exception) {
            plugin.getLogger().severe("Failed to save locale for " + uuid + ": " + exception.getMessage());
        }
    }
}
