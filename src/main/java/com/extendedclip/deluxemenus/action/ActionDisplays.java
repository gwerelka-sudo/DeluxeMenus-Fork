package com.extendedclip.deluxemenus.action;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.utils.StringUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ActionDisplays {
    private static final Pattern DURATION = Pattern.compile("^(.*)\\s+(\\d+(?:\\.\\d+)?)\\s*$", Pattern.DOTALL);
    private record ActiveTitle(Component title, long expiresAt) {}
    private static final Map<UUID, ActiveTitle> TITLES = new HashMap<>();
    private static final Map<UUID, BukkitTask> BARS = new HashMap<>();

    private ActionDisplays() {}

    static void show(DeluxeMenus plugin, Player player, ActionType type, String input) {
        Matcher match = DURATION.matcher(input);
        boolean hasDuration = match.matches();
        String text = hasDuration ? match.group(1) : input;
        double seconds = hasDuration ? Math.min(86400, Double.parseDouble(match.group(2))) : 3;
        long millis = Math.round(seconds * 1000);
        Component component = StringUtils.color(text);
        UUID id = player.getUniqueId();

        if (type == ActionType.ACTION_BAR) {
            BukkitTask old = BARS.remove(id);
            if (old != null) old.cancel();
            player.sendActionBar(component);
            if (!hasDuration) return;
            final long end = System.currentTimeMillis() + millis;
            BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                Player online = Bukkit.getPlayer(id);
                if (online == null || System.currentTimeMillis() >= end) {
                    BukkitTask current = BARS.remove(id);
                    if (current != null) current.cancel();
                    if (online != null) online.sendActionBar(Component.empty());
                } else {
                    online.sendActionBar(component);
                }
            }, 1L, 20L);
            BARS.put(id, task);
            return;
        }

        ActiveTitle previous = TITLES.get(id);
        Component title = type == ActionType.TITLE ? component
                : previous != null && previous.expiresAt() > System.currentTimeMillis()
                    ? previous.title() : Component.text(" ");
        Component subtitle = type == ActionType.SUBTITLE ? component : Component.empty();
        long expiresAt = System.currentTimeMillis() + millis;
        ActiveTitle active = new ActiveTitle(title, expiresAt);
        TITLES.put(id, active);
        player.showTitle(Title.title(title, subtitle,
                Title.Times.times(Duration.ZERO, Duration.ofMillis(millis), Duration.ZERO)));
        Bukkit.getScheduler().runTaskLater(plugin, () -> TITLES.remove(id, active),
                Math.max(1L, (millis + 49) / 50));
    }
}
