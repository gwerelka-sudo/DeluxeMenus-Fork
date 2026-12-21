package com.extendedclip.deluxemenus.menu.command;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.Menu;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;

import java.util.List;

public final class MenuArgumentHints {

    private MenuArgumentHints() {
    }

    public static void register(DeluxeMenus plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            for (Menu menu : Menu.getAllMenus()) {
                if (!menu.options().registerCommands() || !menu.options().argumentHints()) {
                    continue;
                }

                String menuName = menu.options().name();
                List<String> commands = List.copyOf(menu.options().commands());
                List<String> arguments = List.copyOf(menu.options().arguments());
                Command<CommandSourceStack> execute = context -> {
                    var current = Menu.getMenuByName(menuName);
                    if (current.isEmpty() || !current.get().options().registerCommands()
                            || !current.get().options().argumentHints()
                            || !current.get().options().commands().equals(commands)
                            || !current.get().options().arguments().equals(arguments)) {
                        context.getSource().getSender().sendMessage(
                                "DeluxeMenus+: Command configuration changed. Restart the server.");
                        return 0;
                    }
                    String input = context.getInput();
                    int separator = input.indexOf(' ');
                    String remainder = separator < 0 ? "" : input.substring(separator + 1).trim();
                    String[] typed = remainder.isEmpty() ? new String[0] : remainder.split("\\s+");
                    new RegistrableMenuCommand(plugin, current.get()).execute(
                            context.getSource().getSender(), commands.getFirst(), typed);
                    return Command.SINGLE_SUCCESS;
                };

                ArgumentBuilder<CommandSourceStack, ?> child = null;
                for (int i = arguments.size() - 1; i >= 0; i--) {
                    var argument = Commands.argument(arguments.get(i),
                            i == arguments.size() - 1 ? StringArgumentType.greedyString() : StringArgumentType.word())
                            .executes(execute);
                    if (child != null) argument.then(child);
                    child = argument;
                }
                var root = Commands.literal(commands.getFirst()).executes(execute);
                if (child != null) root.then(child);
                event.registrar().register(root.build(), "DeluxeMenus+ menu",
                        commands.subList(1, commands.size()));
            }
        });
    }
}
