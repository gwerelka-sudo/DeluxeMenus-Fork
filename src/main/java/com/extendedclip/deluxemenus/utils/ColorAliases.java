package com.extendedclip.deluxemenus.utils;

import com.extendedclip.deluxemenus.DeluxeMenus;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorAliases {
    private record Aliases(Map<String, String> values, Pattern pattern) {}
    private static volatile Aliases aliases = new Aliases(Map.of(), null);

    private ColorAliases() {}

    public static void load(DeluxeMenus plugin) {
        File file = new File(plugin.getDataFolder(), "colors.yml");
        if (!file.exists()) {
            plugin.saveResource("colors.yml", false);
        }
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(file);
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not load colors.yml: " + exception.getMessage());
            return;
        }
        Map<String, String> values = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("colors");
        if (section != null) {
            for (Map.Entry<String, Object> entry : section.getValues(false).entrySet()) {
                String value = entry.getKey();
                if (!(entry.getValue() instanceof String alias) || alias.isEmpty() || value.isEmpty()) continue;
                String replacement = value;
                if (value.startsWith("[") && value.endsWith("]")) {
                    String color = value.substring(1, value.length() - 1);
                    if (NamedTextColor.NAMES.value(color) != null) replacement = "<" + color + ">";
                }
                values.put(alias, replacement);
                if (alias.startsWith("[") && alias.endsWith("]")) {
                    String name = alias.substring(1, alias.length() - 1);
                    if (name.matches("[A-Za-z0-9_]+")) values.putIfAbsent("<" + name + ">", replacement);
                }
            }
        }
        ArrayList<String> keys = new ArrayList<>(values.keySet());
        keys.sort(Comparator.comparingInt(String::length).reversed());
        Pattern pattern = keys.isEmpty() ? null : Pattern.compile(
                String.join("|", keys.stream().map(Pattern::quote).toList()));
        aliases = new Aliases(Map.copyOf(values), pattern);
    }

    public static String expand(String input) {
        Aliases current = aliases;
        if (current.pattern() == null) return input;
        Matcher matcher = current.pattern().matcher(input);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(current.values().get(matcher.group())));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
