package de.nitrox.localesManager.command;

import de.nitrox.localesManager.LocalesManager;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LanguageCommand implements BasicCommand {

    private final LocalesManager plugin;

    public LanguageCommand(LocalesManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack stack, String[] args) {
        CommandSender sender = stack.getSender();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.localeService().translate(plugin.localeConfig().defaultLanguage(),
                    "cmd.gui.player-only", null, Map.of()));
            return;
        }
        String from = plugin.playerLocales().getLanguage(player);
        if (args.length == 0) {
            plugin.languageGUI().open(player);
            return;
        }
        String language = args[0].toLowerCase(Locale.ROOT);
        if (plugin.playerLocales().setLanguage(player, player.getUniqueId(), language)) {
            player.sendMessage(plugin.localeService().translate(language, "locale.changed", player,
                    Map.of("language", language, "name", plugin.localeConfig().displayLanguage(language))));
        } else {
            player.sendMessage(plugin.localeService().translate(from, "cmd.set.unknown", player,
                    Map.of("language", args[0])));
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack stack, String[] args) {
        if (args.length > 1) {
            return List.of();
        }
        String current = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String lang : plugin.localeService().rootLanguages()) {
            if (lang.startsWith(current)) {
                out.add(lang);
            }
        }
        return out;
    }
}
