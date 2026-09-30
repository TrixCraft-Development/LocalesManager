package de.nitrox.localesManager.placeholder;

import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PlaceholderService {

    private static final Pattern PATTERN = Pattern.compile("%([a-zA-Z0-9_]+)%");

    private final Map<String, Function<@Nullable Player, @Nullable String>> resolvers = new ConcurrentHashMap<>();

    public void register(String name, Function<@Nullable Player, @Nullable String> resolver) {
        resolvers.put(name.toLowerCase(Locale.ROOT), resolver);
    }

    public void unregister(String name) {
        resolvers.remove(name.toLowerCase(Locale.ROOT));
    }

    public String apply(String template, @Nullable Player player, Map<String, String> placeholders) {
        Matcher matcher = PATTERN.matcher(template);
        StringBuilder result = new StringBuilder(template.length() + 16);
        while (matcher.find()) {
            String name = matcher.group(1).toLowerCase(Locale.ROOT);
            String value = placeholders.get(name);
            if (value == null) {
                Function<@Nullable Player, @Nullable String> resolver = resolvers.get(name);
                if (resolver != null) {
                    value = resolver.apply(player);
                }
            }
            String replacement = value == null ? Matcher.quoteReplacement(matcher.group(0)) : Matcher.quoteReplacement(value);
            matcher.appendReplacement(result, replacement);
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
