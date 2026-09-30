package de.nitrox.localesManager.event;

import de.nitrox.localesManager.locale.LocaleService;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public final class LocaleReloadEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final LocaleService.ReloadInfo info;

    public LocaleReloadEvent(LocaleService.ReloadInfo info) {
        this.info = info;
    }

    public LocaleService.ReloadInfo info() {
        return info;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
