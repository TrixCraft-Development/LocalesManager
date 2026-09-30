package de.nitrox.localesManager.command;

import de.nitrox.localesManager.LocalesManager;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LocalesManagerCommand implements BasicCommand {

    private final LocalesManager plugin;

    public LocalesManagerCommand(LocalesManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public String permission() {
        return "localesmanager.admin";
    }

    @Override
    public void execute(CommandSourceStack stack, String[] args) {
        CommandSender sender = stack.getSender();
        @Nullable Player player = sender instanceof Player p ? p : null;
        String language = plugin.playerLocales().getLanguage(player);
        if (args.length == 0) {
            sendHelp(sender, language);
            return;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("localesmanager.admin")) {
                    sendNoPermission(sender, language);
                    return;
                }
                LocaleServiceReloadResult result = reloadNow();
                sender.sendMessage(plugin.localeService().translate(language, "cmd.reload.success",
                        player, Map.of(
                                "files", String.valueOf(result.files()),
                                "languages", String.valueOf(result.languages()),
                                "keys", String.valueOf(result.keys()))));
            }
            case "gui", "language", "lang" -> {
                if (args.length >= 2 && (sub.equals("lang") || sub.equals("language"))) {
                    setLanguage(sender, args[1]);
                    return;
                }
                if (player != null) {
                    plugin.languageGUI().open(player);
                } else {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.gui.player-only",
                            null, Map.of()));
                }
            }
            case "set" -> {
                if (args.length < 2) {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.usage",
                            sender instanceof Player p ? p : null, Map.of("usage", "/lm set <language>")));
                    return;
                }
                setLanguage(sender, args[1]);
            }
            case "list" -> {
                sender.sendMessage(plugin.localeService().translate(language, "cmd.list.header", player,
                        Map.of("languages", String.valueOf(plugin.localeService().rootLanguages().size()))));
                for (String lang : plugin.localeService().rootLanguages()) {
                    boolean current = lang.equalsIgnoreCase(language);
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.list.entry", player, Map.of(
                            "language", lang,
                            "name", plugin.localeConfig().displayLanguage(lang),
                            "marker", current ? plugin.localeService().raw(language, "cmd.list.current", "") : "")));
                }
            }
            case "add" -> {
                if (!sender.hasPermission("localesmanager.admin")) {
                    sendNoPermission(sender, language);
                    return;
                }
                if (args.length < 2) {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.usage",
                            sender instanceof Player p ? p : null, Map.of("usage", "/lm add <language>")));
                    return;
                }
                if (plugin.localeService().createLocaleFile(args[1])) {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.add.success",
                            sender instanceof Player p ? p : null, Map.of("language", args[1])));
                } else {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.add.exists",
                            sender instanceof Player p ? p : null, Map.of("language", args[1])));
                }
            }
            case "remove" -> {
                if (!sender.hasPermission("localesmanager.admin")) {
                    sendNoPermission(sender, language);
                    return;
                }
                if (args.length < 2) {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.usage",
                            sender instanceof Player p ? p : null, Map.of("usage", "/lm remove <language>")));
                    return;
                }
                if (plugin.localeService().removeLocaleFile(args[1])) {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.remove.success",
                            sender instanceof Player p ? p : null, Map.of("language", args[1])));
                } else {
                    sender.sendMessage(plugin.localeService().translate(language, "cmd.remove.failed",
                            sender instanceof Player p ? p : null, Map.of("language", args[1])));
                }
            }
            default -> sendHelp(sender, language);
        }
    }

    private void setLanguage(CommandSender sender, String languageArg) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.localeService().translate(plugin.localeConfig().defaultLanguage(),
                    "cmd.gui.player-only", null, Map.of()));
            return;
        }
        String from = plugin.playerLocales().getLanguage(player);
        if (plugin.playerLocales().setLanguage(player, player.getUniqueId(), languageArg)) {
            player.sendMessage(plugin.localeService().translate(languageArg.toLowerCase(Locale.ROOT),
                    "locale.changed", player, Map.of("language", languageArg.toLowerCase(Locale.ROOT),
                            "name", plugin.localeConfig().displayLanguage(languageArg.toLowerCase(Locale.ROOT)))));
        } else {
            player.sendMessage(plugin.localeService().translate(from, "cmd.set.unknown", player,
                    Map.of("language", languageArg)));
        }
    }

    private void sendNoPermission(CommandSender sender, String language) {
        sender.sendMessage(plugin.localeService().translate(language, "cmd.no-permission",
                sender instanceof Player p ? p : null, Map.of()));
    }

    private void sendHelp(CommandSender sender, String language) {
        @Nullable Player player = sender instanceof Player p ? p : null;
        for (var line : plugin.localeService().translateList(language, "cmd.help", player, Map.of())) {
            sender.sendMessage(line);
        }
    }

    private LocaleServiceReloadResult reloadNow() {
        var info = plugin.reloadAll();
        return new LocaleServiceReloadResult(info.files(), info.languages(), info.keys());
    }

    private record LocaleServiceReloadResult(int files, int languages, int keys) {}

    @Override
    public Collection<String> suggest(CommandSourceStack stack, String[] args) {
        List<String> out = new ArrayList<>();
        String current = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length <= 1) {
            for (String sub : List.of("reload", "gui", "list", "add", "remove", "help")) {
                if (sub.startsWith(current)) {
                    out.add(sub);
                }
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("list") || sub.equals("gui") || sub.equals("help")) {
                return List.of();
            }
            for (String lang : plugin.localeService().rootLanguages()) {
                if (lang.startsWith(current)) {
                    out.add(lang);
                }
            }
        }
        return out;
    }
}
