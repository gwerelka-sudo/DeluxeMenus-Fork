package com.extendedclip.deluxemenus.creator;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Base64;

public final class CreatorListener implements Listener {
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof CreatorHolder)
                || !(event.getPlayer() instanceof Player player)) return;

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.createSection("items");
        for (int slot = 0; slot < event.getInventory().getSize(); slot++) {
            ItemStack item = event.getInventory().getItem(slot);
            if (item == null || item.getType().isAir()) continue;
            String path = "items.item_" + slot + ".";
            yaml.set(path + "material", item.getType().name());
            yaml.set(path + "slot", slot);
            yaml.set(path + "item_data", Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            // Return the physical items after exporting the snapshot.
            event.getInventory().setItem(slot, null);
            player.getInventory().addItem(item).values()
                    .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
        String content = yaml.saveToString();
        Component message = CreatorMessages.prefix()
                .append(Component.text("Done! Menu created ", NamedTextColor.WHITE))
                .append(Component.text("[COPY]", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.copyToClipboard(content)));
        player.sendMessage(message);
    }
}
