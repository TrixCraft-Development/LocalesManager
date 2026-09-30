package de.nitrox.localesManager.event;

import org.bukkit.OfflinePlayer;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

public final class PlayerLocaleChangeEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final OfflinePlayer player;
    private final @Nullable String oldLanguage;
    private final String newLanguage;

    public PlayerLocaleChangeEvent(OfflinePlayer player, @Nullable String oldLanguage, String newLanguage) {
        this.player = player;
        this.oldLanguage = oldLanguage;
        this.newLanguage = newLanguage;
    }

    public OfflinePlayer getPlayer() {
        return player;
    }

    public @Nullable String getOldLanguage() {
        return oldLanguage;
    }

    public String getNewLanguage() {
        return newLanguage;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
