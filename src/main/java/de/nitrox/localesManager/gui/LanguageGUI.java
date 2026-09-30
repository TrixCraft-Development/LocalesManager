package de.nitrox.localesManager.gui;

import de.nitrox.localesManager.LocalesManager;
import de.nitrox.localesManager.event.LocaleReloadEvent;
import de.nitrox.localesManager.event.PlayerLocaleChangeEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LanguageGUI implements Listener {

    private final LocalesManager plugin;
    private final Map<UUID, LanguageHolder> open = new ConcurrentHashMap<>();

    public LanguageGUI(LocalesManager plugin) {
        this.plugin = plugin;
    }

    private static final class LanguageHolder implements InventoryHolder {
        private final UUID playerId;
        private List<String> languages;
        private @Nullable Inventory inventory;

        private LanguageHolder(UUID playerId, List<String> languages) {
            this.playerId = playerId;
            this.languages = languages;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public void open(Player player) {
        String language = plugin.playerLocales().getLanguage(player);
        List<String> languages = limitedLanguages();
        int size = Math.max(9, ((languages.size() + 8) / 9) * 9);
        LanguageHolder holder = new LanguageHolder(player.getUniqueId(), languages);
        Inventory inventory = Bukkit.createInventory(holder, size,
                plugin.localeService().translate(language, "gui.language.title", player, Map.of()));
        holder.inventory = inventory;
        fill(holder, player);
        open.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
    }

    private List<String> limitedLanguages() {
        List<String> languages = new ArrayList<>(plugin.localeService().rootLanguages());
        if (languages.size() > 54) {
            languages = new ArrayList<>(languages.subList(0, 54));
        }
        return languages;
    }

    private void fill(LanguageHolder holder, Player player) {
        String language = plugin.playerLocales().getLanguage(player);
        Inventory inventory = holder.inventory;
        if (inventory == null) {
            return;
        }
        inventory.clear();
        int slot = 0;
        for (String lang : holder.languages) {
            boolean selected = lang.equalsIgnoreCase(language);
            ItemStack item = new ItemStack(selected ? Material.LIME_DYE : Material.GRAY_DYE);
            Component name = plugin.localeService().translate(language, "gui.language.entry", player,
                    Map.of("language", lang, "name", plugin.localeConfig().displayLanguage(lang)))
                    .decoration(TextDecoration.ITALIC, false);
            List<Component> lore = new ArrayList<>();
            lore.add(plugin.localeService().translate(language,
                    selected ? "gui.language.selected" : "gui.language.click-to-select", player, Map.of())
                    .decoration(TextDecoration.ITALIC, false));
            ItemMeta meta = item.getItemMeta();
            meta.displayName(name);
            meta.lore(lore);
            item.setItemMeta(meta);
            inventory.setItem(slot++, item);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof LanguageHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        int index = event.getRawSlot();
        if (index < 0 || index >= holder.languages.size()) {
            return;
        }
        String language = holder.languages.get(index);
        if (plugin.playerLocales().setLanguage(player, player.getUniqueId(), language)) {
            fill(holder, player);
            player.sendMessage(plugin.localeService().translate(language, "locale.changed", player,
                    Map.of("language", language, "name", plugin.localeConfig().displayLanguage(language))));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        open.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        open.remove(event.getPlayer().getUniqueId());
        plugin.playerLocales().unload(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onLocaleChange(PlayerLocaleChangeEvent event) {
        Player player = event.getPlayer().getPlayer();
        if (player == null) {
            return;
        }
        LanguageHolder holder = open.get(player.getUniqueId());
        if (holder != null) {
            fill(holder, player);
        }
    }

    @EventHandler
    public void onReload(LocaleReloadEvent event) {
        for (Map.Entry<UUID, LanguageHolder> entry : open.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            LanguageHolder holder = entry.getValue();
            if (player == null) {
                open.remove(entry.getKey());
                continue;
            }
            holder.languages = limitedLanguages();
            holder.inventory = Bukkit.createInventory(holder,
                    Math.max(9, ((holder.languages.size() + 8) / 9) * 9),
                    plugin.localeService().translate(plugin.playerLocales().getLanguage(player),
                            "gui.language.title", player, Map.of()));
            fill(holder, player);
            player.openInventory(holder.inventory);
        }
    }
}
