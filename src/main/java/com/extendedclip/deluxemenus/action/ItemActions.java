package com.extendedclip.deluxemenus.action;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import com.extendedclip.deluxemenus.utils.RawComponents;
import com.extendedclip.deluxemenus.utils.RegistryUtils;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;

final class ItemActions {
    private ItemActions() {}

    static void apply(DeluxeMenus plugin, Player player, MenuHolder holder, ActionType type, String input) {
        ItemStack original = player.getInventory().getItemInMainHand();
        if (original.getType().isAir()) return;
        ItemStack item = original.clone();
        try {
            if (type == ActionType.ENCHANT) {
                String[] parts = input.trim().split("\\s+");
                if (parts.length != 2) throw new IllegalArgumentException("Expected enchantment and level");
                Enchantment enchantment = RegistryUtils.byNameOrKey(Registry.ENCHANTMENT, parts[0]);
                if (enchantment == null) throw new IllegalArgumentException("Unknown enchantment: " + parts[0]);
                int level = Integer.parseInt(parts[1]);
                if (level < 1) throw new IllegalArgumentException("Level must be positive");
                ItemMeta meta = item.getItemMeta();
                if (meta == null) return;
                meta.addEnchant(enchantment, level, true);
                item.setItemMeta(meta);
            } else {
                String[] parts = input.trim().split("\\s+", 2);
                if (parts[0].isEmpty() || (!parts[0].startsWith("!") && parts.length != 2))
                    throw new IllegalArgumentException("Expected component and SNBT value, or !component");
                RawComponents.apply(item, Map.of(parts[0], parts.length == 2 ? parts[1] : ""), holder, plugin);
            }
            player.getInventory().setItemInMainHand(item);
            if (holder != null) holder.resyncVirtualInventory();
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Invalid " + type.getIdentifier() + " action: " + exception.getMessage());
        }
    }
}
