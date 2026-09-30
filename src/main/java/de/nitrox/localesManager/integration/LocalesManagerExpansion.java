package de.nitrox.localesManager.integration;

import de.nitrox.localesManager.LocalesManager;
import de.nitrox.localesManager.api.LocalesManagerAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

public final class LocalesManagerExpansion extends PlaceholderExpansion {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final LocalesManager plugin;
    private final String identifier;

    public LocalesManagerExpansion(LocalesManager plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = identifier;
    }

    @Override
    public @NotNull String getIdentifier() {
        return identifier;
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(@Nullable Player player, @NotNull String identifier) {
        if (!LocalesManagerAPI.isAvailable()) {
            return null;
        }
        String key = identifier;
        Format format = Format.MINI;
        if (key.startsWith("legacy_")) {
            format = Format.LEGACY;
            key = key.substring(7);
        } else if (key.startsWith("plain_")) {
            format = Format.PLAIN;
            key = key.substring(6);
        }
        if (key.isEmpty()) {
            return null;
        }
        Component component = LocalesManagerAPI.translate(player, key);
        return switch (format) {
            case LEGACY -> LEGACY.serialize(component);
            case PLAIN -> PLAIN.serialize(component);
            case MINI -> MINI.serialize(component);
        };
    }

    private enum Format {
        MINI, LEGACY, PLAIN
    }
}
