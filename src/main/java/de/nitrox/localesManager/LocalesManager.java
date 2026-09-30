package de.nitrox.localesManager;

import de.nitrox.localesManager.api.LocalesManagerAPI;
import de.nitrox.localesManager.command.LanguageCommand;
import de.nitrox.localesManager.command.LocalesManagerCommand;
import de.nitrox.localesManager.integration.LocalesManagerExpansion;
import de.nitrox.localesManager.config.PluginConfig;
import de.nitrox.localesManager.gui.LanguageGUI;
import de.nitrox.localesManager.locale.LocaleService;
import de.nitrox.localesManager.placeholder.PlaceholderService;
import de.nitrox.localesManager.player.PlayerLocaleService;
import de.nitrox.localesManager.watcher.LocaleFileWatcher;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LocalesManager extends JavaPlugin {

    private PluginConfig localeConfig;
    private LocaleService localeService;
    private PlaceholderService placeholderService;
    private PlayerLocaleService playerLocales;
    private LanguageGUI languageGUI;
    private LocaleFileWatcher watcher;
    private final List<LocalesManagerExpansion> placeholderExpansions = new ArrayList<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        localeConfig = PluginConfig.load(this);
        ensureLocaleFiles();

        placeholderService = new PlaceholderService();
        localeService = new LocaleService(this);
        playerLocales = new PlayerLocaleService(this);
        registerBuiltInPlaceholders();

        languageGUI = new LanguageGUI(this);
        getServer().getPluginManager().registerEvents(languageGUI, this);
        getServer().getPluginManager().registerEvents(new ConnectionListener(), this);

        LocalesManagerAPI.bind(this);
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            for (String id : List.of("localesmanager", "lm")) {
                LocalesManagerExpansion expansion = new LocalesManagerExpansion(this, id);
                if (expansion.register()) {
                    placeholderExpansions.add(expansion);
                    getLogger().info("PlaceholderAPI expansion '" + id + "' registered.");
                }
            }
        }
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var registrar = event.registrar();
            registrar.register("localesmanager", "Manage LocalesManager languages and locale files",
                    List.of("lm", "locmanager"), new LocalesManagerCommand(this));
            registrar.register("language", "Choose your language",
                    List.of("lang"), new LanguageCommand(this));
        });

        LocaleService.ReloadInfo info = localeService.reload();
        getLogger().info("Ready: " + info.languages() + " language(s), default '"
                + localeConfig.defaultLanguage() + "', fallback '" + localeConfig.fallbackLanguage() + "'");
        applyWatcherState();
    }

    @Override
    public void onDisable() {
        if (watcher != null) {
            watcher.close();
            watcher = null;
        }
        for (LocalesManagerExpansion expansion : placeholderExpansions) {
            expansion.unregister();
        }
        placeholderExpansions.clear();
        LocalesManagerAPI.unbind(this);
    }

    public LocaleService.ReloadInfo reloadAll() {
        reloadConfig();
        localeConfig = PluginConfig.load(this);
        LocaleService.ReloadInfo info = localeService.reload();
        applyWatcherState();
        return info;
    }

    private void applyWatcherState() {
        if (localeConfig.autoReload()) {
            if (watcher == null) {
                LocaleFileWatcher newWatcher = new LocaleFileWatcher(this,
                        localeService.rootDirectory(), localeService::reload);
                if (newWatcher.start()) {
                    watcher = newWatcher;
                    getLogger().info("Live reload watching " + localeService.rootDirectory());
                }
            }
        } else if (watcher != null) {
            watcher.close();
            watcher = null;
            getLogger().info("Live reload disabled");
        }
    }

    private void ensureLocaleFiles() {
        File locales = new File(getDataFolder(), "locales");
        if (!locales.exists()) {
            locales.mkdirs();
        }
        for (String name : List.of("en_us.yml", "de_de.yml")) {
            File out = new File(locales, name);
            if (!out.exists()) {
                saveResource("locales/" + name, false);
            }
        }
    }

    private void registerBuiltInPlaceholders() {
        placeholderService.register("player_name", player -> player == null ? "" : player.getName());
        placeholderService.register("player_locale", player -> playerLocales.getLanguage(player));
        placeholderService.register("prefix", player ->
                localeService.raw(playerLocales.getLanguage(player), "prefix", ""));
    }

    public PluginConfig localeConfig() {
        return localeConfig;
    }

    public LocaleService localeService() {
        return localeService;
    }

    public PlaceholderService placeholderService() {
        return placeholderService;
    }

    public PlayerLocaleService playerLocales() {
        return playerLocales;
    }

    public LanguageGUI languageGUI() {
        return languageGUI;
    }

    private final class ConnectionListener implements Listener {

        @EventHandler
        public void onJoin(PlayerJoinEvent event) {
            String language = playerLocales.getLanguage(event.getPlayer());
            event.getPlayer().sendMessage(localeService.translate(language, "locale.welcome", event.getPlayer(),
                    Map.of("player", event.getPlayer().getName(), "language", language,
                            "name", localeConfig.displayLanguage(language))));
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent event) {
            playerLocales.unload(event.getPlayer().getUniqueId());
        }
    }
}
