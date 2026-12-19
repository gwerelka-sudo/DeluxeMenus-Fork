package com.extendedclip.deluxemenus.creator;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

public final class CreatorMessages {
    private CreatorMessages() {}

    public static Component prefix() {
        return Component.empty()
                .append(Component.text("Deluxe", NamedTextColor.GOLD).decorate(TextDecoration.BOLD))
                .append(Component.text("Menus+", NamedTextColor.YELLOW))
                .append(Component.text(" » ", NamedTextColor.DARK_GRAY));
    }

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(prefix().append(Component.text(message, NamedTextColor.WHITE)));
    }
}
