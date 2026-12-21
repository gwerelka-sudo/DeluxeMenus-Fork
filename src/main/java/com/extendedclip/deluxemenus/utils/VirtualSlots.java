package com.extendedclip.deluxemenus.utils;

import com.extendedclip.deluxemenus.menu.MenuHolder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/** Sends client-only container slots on Mojang-mapped Paper servers. */
public final class VirtualSlots {
    private VirtualSlots() {}

    public static void send(MenuHolder holder, int rawSlot, ItemStack stack) {
        Player player = holder.getViewer();
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(holder.getPlugin(), () -> send(holder, rawSlot, stack));
            return;
        }
        // A delayed update must never target the player's inventory or a different menu.
        if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != holder) return;
        int topSize = player.getOpenInventory().getTopInventory().getSize();
        if (rawSlot < topSize || rawSlot >= topSize + 36) return;
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object menu = handle.getClass().getField("containerMenu").get(handle);
            int id = menu.getClass().getField("containerId").getInt(menu);
            // Container zero is the player's own inventory (46 slots).
            if (id == 0) return;
            int state = (int) menu.getClass().getMethod("getStateId").invoke(menu);
            Class<?> craft = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
            Object nms = craft.getMethod("asNMSCopy", ItemStack.class).invoke(null,
                    stack == null ? new ItemStack(org.bukkit.Material.AIR) : stack);
            Class<?> packetClass = Class.forName("net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket");
            Class<?> nmsItem = Class.forName("net.minecraft.world.item.ItemStack");
            Constructor<?> constructor = packetClass.getConstructor(int.class, int.class, int.class, nmsItem);
            Object packet = constructor.newInstance(id, state, rawSlot, nms);
            Object connection = handle.getClass().getField("connection").get(handle);
            Method send = connection.getClass().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet"));
            send.invoke(connection, packet);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            throw new IllegalStateException("Virtual inventory slots are unavailable on this server", exception);
        }
    }
}
