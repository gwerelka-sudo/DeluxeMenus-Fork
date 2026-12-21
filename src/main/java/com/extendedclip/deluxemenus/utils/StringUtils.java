package com.extendedclip.deluxemenus.utils;

import com.extendedclip.minimessage.animation.AnimationTags;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StringUtils {

    private static final char SECTION_CHAR = '§';
    private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";
    private static final Pattern LEGACY_TAG = Pattern.compile("(?i)[&§](#[0-9a-f]{6}|[0-9a-fk-or])");
    private static final String[] LEGACY_COLORS = {
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
            "yellow", "white"
    };

    private final static Pattern HEX_PATTERN = Pattern
            .compile("&(#[a-f0-9]{6})", Pattern.CASE_INSENSITIVE);

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character(SECTION_CHAR)
            .hexCharacter('#')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    /**
     * Translates the ampersand color codes like '&7' to their section symbol counterparts like '§7'.
     * <br>
     * It also translates hex colors like '&#aaFF00' to their section symbol counterparts like '§x§a§a§F§F§0§0'.
     *
     * @param input The string in which to translate the color codes.
     * @return The string with the translated colors.
     */
    @NotNull
    public static String legacyColor(@NotNull String input) {
        final Matcher matcher = HEX_PATTERN.matcher(input);
        final StringBuilder builder = new StringBuilder();

        while (matcher.find()) {
            final StringBuilder replacement = new StringBuilder().append(SECTION_CHAR).append('x');
            for (final char character : matcher.group(1).substring(1).toCharArray()) {
                replacement.append(SECTION_CHAR).append(character);
            }
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(builder);

        final char[] characters = builder.toString().toCharArray();
        for (int i = 0; i < characters.length - 1; i++) {
            if (characters[i] != '&' || COLOR_CODES.indexOf(characters[i + 1]) == -1) continue;
            characters[i] = SECTION_CHAR;
            characters[i + 1] = Character.toLowerCase(characters[i + 1]);
        }

        return new String(characters);
    }

    /**
     * Parses a configured string into a component. Section symbols already present in the input,
     * such as those produced by PlaceholderAPI, are honoured alongside the '&' codes.
     */
    @NotNull
    public static Component color(@NotNull final String input) {
        String expanded = ColorAliases.expand(input);
        if (expanded.indexOf('<') < 0) {
            return SERIALIZER.deserialize(legacyColor(expanded));
        }
        // Translate legacy codes before parsing so both formats can occur in one string.
        Matcher matcher = LEGACY_TAG.matcher(expanded);
        StringBuilder text = new StringBuilder();
        while (matcher.find()) {
            String code = matcher.group(1).toLowerCase(java.util.Locale.ROOT);
            int index = code.length() == 1 ? "0123456789abcdef".indexOf(code.charAt(0)) : -1;
            String tag = code.startsWith("#") ? code : index >= 0 ? LEGACY_COLORS[index] : switch (code) {
                case "k" -> "obfuscated";
                case "l" -> "bold";
                case "m" -> "strikethrough";
                case "n" -> "underlined";
                case "o" -> "italic";
                case "r" -> "reset";
                default -> "reset";
            };
            matcher.appendReplacement(text, Matcher.quoteReplacement("<" + tag + ">"));
        }
        matcher.appendTail(text);
        return MiniMessage.miniMessage().deserialize(text.toString(), AnimationTags.resolver(System.currentTimeMillis() / 50));
    }

    /**
     * Parses item display name / lore text.
     *
     * @param suppressDefaultItalics when {@code true}, italics are turned off for any part of the
     *                               text that does not set them, so item text is non-italic unless
     *                               the author writes {@code &o}. When {@code false} italics are
     *                               left untouched and the server's default applies. On 1.20.6
     *                               that renders unformatted text italic. See
     *                               {@code GeneralConfig#suppressDefaultItalics}.
     */
    @NotNull
    public static Component colorItemText(@NotNull final String input, final boolean suppressDefaultItalics) {
        final Component component = color(input);
        return suppressDefaultItalics
                ? component.applyFallbackStyle(TextDecoration.ITALIC.withState(false))
                : component;
    }

    /**
     * Serializes a component back into a legacy section symbol string, for comparison against
     * configured values.
     */
    @NotNull
    public static String legacy(@Nullable final Component component) {
        return component == null ? "" : SERIALIZER.serialize(component);
    }

    @NotNull
    public static String replacePlaceholdersAndArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                                         final @Nullable Player player,
                                                         final boolean parsePlaceholdersInsideArguments,
                                                         final boolean parsePlaceholdersAfterArguments) {
        if (player == null) {
            return replaceArguments(input, arguments, null, parsePlaceholdersInsideArguments);
        }

        if (parsePlaceholdersAfterArguments) {
            return replacePlaceholders(replaceArguments(input, arguments, player, parsePlaceholdersInsideArguments), player);
        }

        return replaceArguments(replacePlaceholders(input, player), arguments, player, parsePlaceholdersInsideArguments);
    }

    @NotNull
    public static String replacePlaceholders(final @NotNull String input, final @NotNull Player player) {
        return PlaceholderAPI.setPlaceholders(player, input);
    }

    @NotNull
    public static String replaceArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                          final @Nullable Player player, boolean parsePlaceholdersInsideArguments) {
        if (arguments == null || arguments.isEmpty()) {
            return input;
        }

        for (final Map.Entry<String, String> entry : arguments.entrySet()) {
            final String value = player != null && parsePlaceholdersInsideArguments
                    ? replacePlaceholders(entry.getValue(), player)
                    : entry.getValue();
            input = input.replace("{" + entry.getKey() + "}", value);
        }

        return input;
    }

    @Nullable
    public static Color parseRGBColor(@NotNull final String input) {
        final String[] parts = input.split(",");
        try {
            return Color.fromRGB(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim())
            );
        } catch (final Exception exception) {
            return null;
        }
    }
}
