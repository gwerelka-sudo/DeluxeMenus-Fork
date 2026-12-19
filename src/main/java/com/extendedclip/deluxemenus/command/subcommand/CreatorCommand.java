package com.extendedclip.deluxemenus.command.subcommand;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.creator.CreatorHolder;
import com.extendedclip.deluxemenus.creator.CreatorMessages;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Locale;

public final class CreatorCommand extends SubCommand {
    private static final List<InventoryType> TYPES = List.of(InventoryType.CHEST,
            InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER,
            InventoryType.BARREL, InventoryType.SHULKER_BOX);

    public CreatorCommand(DeluxeMenus plugin) {
        super(plugin);
    }

    @Override
    public String getName() {
        return "creator";
    }

    @Override
    public void execute(CommandSender sender, List<String> args) {
        if (!(sender instanceof Player player)) {
            CreatorMessages.send(sender, "Only players can use the creator.");
            return;
        }
        if (!player.hasPermission("deluxemenus.creator")) {
            CreatorMessages.send(player, "You do not have permission to use the creator.");
            return;
        }
        if (args.isEmpty() || args.size() > 2) {
            CreatorMessages.send(player, "Usage: /dm creator <chest|hopper|dispenser|dropper|barrel|shulker_box> [rows]");
            return;
        }
        try {
            InventoryType type = InventoryType.valueOf(args.get(0).toUpperCase(Locale.ROOT));
            if (!TYPES.contains(type) || (type != InventoryType.CHEST && args.size() > 1)) {
                CreatorMessages.send(player, "Invalid GUI type or row count.");
                return;
            }
            int rows = args.size() == 2 ? Integer.parseInt(args.get(1)) : 6;
            if (rows < 1 || rows > 6) {
                CreatorMessages.send(player, "The row count must be between 1 and 6.");
                return;
            }
            CreatorHolder holder = new CreatorHolder();
            Component title = Component.text("DeluxeMenus+ Creator");
            Inventory inventory = type == InventoryType.CHEST
                    ? Bukkit.createInventory(holder, rows * 9, title)
                    : Bukkit.createInventory(holder, type, title);
            holder.setInventory(inventory);
            player.openInventory(inventory);
        } catch (IllegalArgumentException exception) {
            CreatorMessages.send(player, "Invalid GUI type or row count.");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, List<String> args) {
        if (!sender.hasPermission("deluxemenus.creator")) return null;
        if (args.isEmpty() || args.size() == 1) {
            return "creator".startsWith(args.isEmpty() ? "" : args.get(0).toLowerCase(Locale.ROOT))
                    ? List.of("creator") : null;
        }
        if (!args.get(0).equalsIgnoreCase("creator")) return null;
        if (args.size() == 2) {
            String prefix = args.get(1).toLowerCase(Locale.ROOT);
            return TYPES.stream().map(t -> t.name().toLowerCase(Locale.ROOT))
                    .filter(t -> t.startsWith(prefix)).toList();
        }
        if (args.size() == 3 && args.get(1).equalsIgnoreCase("chest")) {
            return List.of("1", "2", "3", "4", "5", "6").stream()
                    .filter(row -> row.startsWith(args.get(2))).toList();
        }
        return null;
    }
}
