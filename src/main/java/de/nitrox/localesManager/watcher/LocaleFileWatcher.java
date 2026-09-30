package de.nitrox.localesManager.watcher;

import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public final class LocaleFileWatcher implements AutoCloseable {

    private static final long DEBOUNCE_MILLIS = 500L;
    private static final long POLL_MILLIS = 200L;

    private final Plugin plugin;
    private final Path root;
    private final Runnable onChange;
    private @Nullable WatchService watchService;
    private @Nullable Thread thread;
    private volatile boolean running = true;

    public LocaleFileWatcher(Plugin plugin, Path root, Runnable onChange) {
        this.plugin = plugin;
        this.root = root;
        this.onChange = onChange;
    }

    public boolean start() {
        try {
            if (!Files.exists(root)) {
                Files.createDirectories(root);
            }
            WatchService service = FileSystems.getDefault().newWatchService();
            this.watchService = service;
            registerAll(service);
            Thread t = new Thread(() -> loop(service), "LocalesManager-LocaleWatcher");
            t.setDaemon(true);
            this.thread = t;
            t.start();
            return true;
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not start locale file watcher: " + exception.getMessage());
            return false;
        }
    }

    private void loop(WatchService service) {
        boolean dirty = false;
        long lastChange = 0L;
        while (running) {
            WatchKey key = null;
            try {
                key = service.poll(POLL_MILLIS, TimeUnit.MILLISECONDS);
            } catch (ClosedWatchServiceException | InterruptedException exception) {
                break;
            }
            if (key != null) {
                for (WatchEvent<?> event : key.pollEvents()) {
                    WatchEvent.Kind<?> kind = event.kind();
                    if (kind == StandardWatchEventKinds.OVERFLOW) {
                        dirty = true;
                        lastChange = System.currentTimeMillis();
                        continue;
                    }
                    Path name = (Path) event.context();
                    Path resolved = ((Path) key.watchable()).resolve(name);
                    if (kind == StandardWatchEventKinds.ENTRY_CREATE && Files.isDirectory(resolved)) {
                        try {
                            registerAll(service);
                        } catch (IOException ignored) {
                            // directory may already be registered
                        }
                    }
                    String fileName = name.toString().toLowerCase(Locale.ROOT);
                    if (fileName.endsWith(".yml") || fileName.endsWith(".yaml")) {
                        dirty = true;
                        lastChange = System.currentTimeMillis();
                    }
                }
                if (!key.reset()) {
                    break;
                }
            }
            if (dirty && System.currentTimeMillis() - lastChange > DEBOUNCE_MILLIS) {
                dirty = false;
                plugin.getServer().getScheduler().runTask(plugin, onChange);
            }
        }
        closeQuietly(service);
    }

    private void registerAll(WatchService service) throws IOException {
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isDirectory).forEach(dir -> {
                try {
                    dir.register(service,
                            StandardWatchEventKinds.ENTRY_CREATE,
                            StandardWatchEventKinds.ENTRY_MODIFY,
                            StandardWatchEventKinds.ENTRY_DELETE);
                } catch (IOException ignored) {
                    // directory became inaccessible
                }
            });
        }
    }

    @Override
    public void close() {
        running = false;
        Thread t = thread;
        if (t != null) {
            t.interrupt();
        }
        WatchService service = watchService;
        if (service != null) {
            closeQuietly(service);
        }
    }

    private static void closeQuietly(WatchService service) {
        try {
            service.close();
        } catch (IOException ignored) {
            // already closed
        }
    }
}
