package de.nitrox.localesManager.locale;

import de.nitrox.localesManager.LocalesManager;
import de.nitrox.localesManager.event.LocaleReloadEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class LocaleService {

    public record ReloadInfo(int files, int languages, int namespaces, int keys) {}

    public record Snapshot(Map<String, Map<String, Map<String, String>>> data) {
        public static final Snapshot EMPTY = new Snapshot(Map.of());

        public Set<String> rootLanguages() {
            Map<String, Map<String, String>> root = data.get("");
            return root == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(root.keySet()));
        }

        public Set<String> namespaces() {
            return Collections.unmodifiableSet(data.keySet());
        }
    }

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final String ROOT = "";

    private final LocalesManager plugin;
    private final Path rootDir;
    private final Map<String, Path> apiNamespaces = new ConcurrentHashMap<>();
    private volatile Snapshot snapshot = Snapshot.EMPTY;
    private final Set<String> loggedMissing = ConcurrentHashMap.newKeySet();

    public LocaleService(LocalesManager plugin) {
        this.plugin = plugin;
        this.rootDir = plugin.getDataFolder().toPath().resolve("locales");
    }

    public Path rootDirectory() {
        return rootDir;
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    public ReloadInfo reload() {
        long start = System.nanoTime();
        Map<String, Map<String, Map<String, String>>> data = new LinkedHashMap<>();
        List<File> files = new ArrayList<>();
        int keys = 0;

        Map<String, Map<String, String>> rootLangs = new LinkedHashMap<>();
        data.put(ROOT, rootLangs);
        for (File file : yamlFiles(rootDir.toFile())) {
            rootLangs.put(languageName(file), flatten(file));
            files.add(file);
        }

        File[] subDirs = rootDir.toFile().listFiles(File::isDirectory);
        if (subDirs != null) {
            for (File dir : subDirs) {
                String ns = dir.getName().toLowerCase(Locale.ROOT);
                Map<String, Map<String, String>> nsLangs = data.computeIfAbsent(ns, k -> new LinkedHashMap<>());
                for (File file : yamlFiles(dir)) {
                    nsLangs.put(languageName(file), flatten(file));
                    files.add(file);
                }
            }
        }

        for (Map.Entry<String, Path> entry : apiNamespaces.entrySet()) {
            Map<String, Map<String, String>> nsLangs = data.computeIfAbsent(entry.getKey(), k -> new LinkedHashMap<>());
            for (File file : yamlFiles(entry.getValue().toFile())) {
                nsLangs.put(languageName(file), flatten(file));
                files.add(file);
            }
        }

        for (Map<String, Map<String, String>> langs : data.values()) {
            for (Map<String, String> entries : langs.values()) {
                keys += entries.size();
            }
        }

        snapshot = new Snapshot(Map.copyOf(data));
        long ms = (System.nanoTime() - start) / 1_000_000L;
        plugin.getLogger().info("Loaded " + keys + " locale keys from " + files.size()
                + " file(s) (" + rootLanguages().size() + " language(s), " + data.size() + " namespace(s)) in " + ms + "ms");
        plugin.getServer().getPluginManager().callEvent(new LocaleReloadEvent(new ReloadInfo(files.size(), rootLanguages().size(), data.size(), keys)));
        return new ReloadInfo(files.size(), rootLanguages().size(), data.size(), keys);
    }

    public Set<String> rootLanguages() {
        return snapshot.rootLanguages();
    }

    public boolean isAvailable(String language) {
        return rootLanguages().contains(language.toLowerCase(Locale.ROOT));
    }

    public boolean registerNamespace(String namespace, Path folder) {
        String ns = namespace.toLowerCase(Locale.ROOT);
        if (ns.isEmpty() || ns.contains(".")) {
            return false;
        }
        apiNamespaces.put(ns, folder);
        reload();
        return true;
    }

    public boolean unregisterNamespace(String namespace) {
        if (apiNamespaces.remove(namespace.toLowerCase(Locale.ROOT)) != null) {
            reload();
            return true;
        }
        return false;
    }

    public boolean createLocaleFile(String language) {
        String lang = language.toLowerCase(Locale.ROOT);
        if (!lang.matches("[a-z]{2}(_[a-z]{2})?")) {
            return false;
        }
        Path target = rootDir.resolve(lang + ".yml");
        if (Files.exists(target)) {
            return false;
        }
        try {
            Files.createDirectories(rootDir);
            Path template = rootDir.resolve(plugin.localeConfig().defaultLanguage() + ".yml");
            if (Files.exists(template)) {
                Files.copy(template, target);
            } else {
                try (InputStream in = plugin.getResource("locales/" + plugin.localeConfig().defaultLanguage() + ".yml")) {
                    if (in == null) {
                        return false;
                    }
                    Files.copy(in, target);
                }
            }
            reload();
            return true;
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not create locale file for " + lang + ": " + exception.getMessage());
            return false;
        }
    }

    public boolean removeLocaleFile(String language) {
        String lang = language.toLowerCase(Locale.ROOT);
        if (lang.equals(plugin.localeConfig().defaultLanguage()) || lang.equals(plugin.localeConfig().fallbackLanguage())) {
            return false;
        }
        try {
            if (Files.deleteIfExists(rootDir.resolve(lang + ".yml"))) {
                reload();
                return true;
            }
            return false;
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not remove locale file for " + lang + ": " + exception.getMessage());
            return false;
        }
    }

    public @Nullable String findValue(@Nullable String language, String key) {
        Resolved resolved = resolveKey(key);
        String ns = resolved.namespace();
        String stripped = resolved.key();
        Map<String, Map<String, String>> nsData = snapshot.data().get(ns);
        if (nsData == null) {
            return null;
        }
        List<String> chain = new ArrayList<>();
        if (language != null) {
            chain.add(language.toLowerCase(Locale.ROOT));
        }
        String def = plugin.localeConfig().defaultLanguage();
        String fb = plugin.localeConfig().fallbackLanguage();
        if (!chain.contains(def)) {
            chain.add(def);
        }
        if (!chain.contains(fb)) {
            chain.add(fb);
        }
        for (String lang : chain) {
            Map<String, String> entries = nsData.get(lang);
            if (entries != null) {
                String value = entries.get(stripped);
                if (value != null) {
                    return value;
                }
            }
        }
        if (plugin.localeConfig().logMissingKeys() && loggedMissing.add(ns + ":" + stripped)) {
            plugin.getLogger().warning("[missing-key] '" + key + "' not found (searched languages: " + String.join(", ", chain) + ")");
        }
        return null;
    }

    public String raw(@Nullable String language, String key, String fallback) {
        String value = findValue(language, key);
        return value == null ? fallback : value;
    }

    public Component translate(@Nullable String language, String key, @Nullable Player player, Map<String, String> placeholders) {
        String value = findValue(language, key);
        if (value == null) {
            return Component.text(key);
        }
        String resolved = plugin.placeholderService().apply(value, player, placeholders);
        return MINI.deserialize(resolved);
    }

    public List<Component> translateList(@Nullable String language, String key, @Nullable Player player, Map<String, String> placeholders) {
        String value = findValue(language, key);
        if (value == null) {
            return List.of(Component.text(key));
        }
        String resolved = plugin.placeholderService().apply(value, player, placeholders);
        List<Component> out = new ArrayList<>();
        for (String line : resolved.split("\n")) {
            out.add(MINI.deserialize(line));
        }
        return out;
    }

    private record Resolved(String namespace, String key) {}

    private Resolved resolveKey(String key) {
        int dot = key.indexOf('.');
        if (dot > 0) {
            String candidate = key.substring(0, dot).toLowerCase(Locale.ROOT);
            if (snapshot.data().containsKey(candidate)) {
                return new Resolved(candidate, key.substring(dot + 1));
            }
        }
        return new Resolved(ROOT, key);
    }

    private static List<File> yamlFiles(File dir) {
        List<File> out = new ArrayList<>();
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml") || name.toLowerCase(Locale.ROOT).endsWith(".yaml"));
        if (files != null) {
            Collections.addAll(out, files);
        }
        Collections.sort(out);
        return out;
    }

    private static String languageName(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static Map<String, String> flatten(File file) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        Map<String, String> entries = new LinkedHashMap<>();
        for (String key : config.getKeys(true)) {
            if (config.isConfigurationSection(key)) {
                continue;
            }
            Object value = config.get(key);
            if (value instanceof List<?> list) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) {
                        sb.append('\n');
                    }
                    sb.append(String.valueOf(list.get(i)));
                }
                entries.put(key, sb.toString());
            } else if (value != null) {
                entries.put(key, String.valueOf(value));
            }
        }
        return entries;
    }
}
