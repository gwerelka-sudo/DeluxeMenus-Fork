package dev.itemcheck;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

record LevelRange(int min, int max) {
    private static final Pattern SYNTAX = Pattern.compile("([0-9]+)(?:(\\+)|-([0-9]+))?");

    static LevelRange parse(String value) {
        Matcher matcher = SYNTAX.matcher(value);
        if (!matcher.matches()) return null;
        try {
            int min = Integer.parseInt(matcher.group(1));
            int max = matcher.group(2) != null ? Integer.MAX_VALUE
                    : matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : min;
            return min > 0 && max >= min ? new LevelRange(min, max) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    boolean matches(int level) {
        return level >= min && level <= max;
    }
}
