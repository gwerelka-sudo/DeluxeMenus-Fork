package com.extendedclip.deluxemenus.utils;

import com.extendedclip.deluxemenus.DeluxeMenus;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps client-only inventory slots intact when the server sends a container update. */
public final class VirtualInventoryGuard {
    private static final String HANDLER = "deluxemenus_virtual_inventory";

    private record View(int containerId, int topSize, boolean hideInventory, int hiddenHotbar,
                        Map<Integer, Object> slots) {}

    private volatile View view;
    private final Object pipeline;
    private final Class<?> pipelineType;
    private final Method remove;
    private final Method asNms;
    private final Object air;
    private final Method contextWrite;
    private final Class<?> contentType, slotType, playerSlotType;
    private final Method contentId, contentState, contentItems, contentCursor;
    private final Method slotId, slotState, slotIndex;
    private final Method playerSlotIndex;
    private final Constructor<?> contentConstructor, slotConstructor, playerSlotConstructor;
    private final DeluxeMenus plugin;
    private boolean warned;

    private VirtualInventoryGuard(DeluxeMenus plugin, Player player) throws ReflectiveOperationException {
        this.plugin = plugin;
        Class<?> channelType = Class.forName("io.netty.channel.Channel");
        pipelineType = Class.forName("io.netty.channel.ChannelPipeline");
        Class<?> handlerType = Class.forName("io.netty.channel.ChannelHandler");
        Class<?> outboundType = Class.forName("io.netty.channel.ChannelOutboundHandler");
        Class<?> contextType = Class.forName("io.netty.channel.ChannelHandlerContext");
        Class<?> promiseType = Class.forName("io.netty.channel.ChannelPromise");
        Object handle = player.getClass().getMethod("getHandle").invoke(player);
        Object listener = field(handle, "connection");
        Object connection = field(listener, "connection");
        Object channel = field(connection, "channel");
        pipeline = channelType.getMethod("pipeline").invoke(channel);

        Class<?> nmsItem = Class.forName("net.minecraft.world.item.ItemStack");
        Class<?> craftItem = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
        asNms = craftItem.getMethod("asNMSCopy", ItemStack.class);
        air = asNms.invoke(null, new ItemStack(Material.AIR));
        String prefix = "net.minecraft.network.protocol.game.";
        contentType = Class.forName(prefix + "ClientboundContainerSetContentPacket");
        slotType = Class.forName(prefix + "ClientboundContainerSetSlotPacket");
        playerSlotType = Class.forName(prefix + "ClientboundSetPlayerInventoryPacket");
        contentId = contentType.getMethod("containerId");
        contentState = contentType.getMethod("stateId");
        contentItems = contentType.getMethod("items");
        contentCursor = contentType.getMethod("carriedItem");
        contentConstructor = contentType.getConstructor(int.class, int.class, List.class, nmsItem);
        slotId = slotType.getMethod("getContainerId");
        slotState = slotType.getMethod("getStateId");
        slotIndex = slotType.getMethod("getSlot");
        slotConstructor = slotType.getConstructor(int.class, int.class, int.class, nmsItem);
        playerSlotIndex = playerSlotType.getMethod("slot");
        playerSlotConstructor = playerSlotType.getConstructor(int.class, nmsItem);
        contextWrite = contextType.getMethod("write", Object.class, promiseType);
        remove = pipelineType.getMethod("remove", String.class);

        Object handler = Proxy.newProxyInstance(outboundType.getClassLoader(), new Class<?>[]{outboundType},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (name) {
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> HANDLER;
                        };
                    }
                    if (name.equals("handlerAdded") || name.equals("handlerRemoved")) return null;
                    Object ctx = args[0];
                    try {
                        if (name.equals("write")) {
                            Object packet = args[1];
                            try {
                                packet = rewrite(packet);
                            } catch (ReflectiveOperationException | RuntimeException exception) {
                                if (!warned) {
                                    warned = true;
                                    plugin.getLogger().warning("Could not preserve virtual inventory update: " + exception);
                                }
                            }
                            contextWrite.invoke(ctx, packet, args[2]);
                        } else {
                            String forward = name.equals("exceptionCaught") ? "fireExceptionCaught" : name;
                            Class<?>[] types = method.getParameterTypes();
                            Class<?>[] forwardedTypes = java.util.Arrays.copyOfRange(types, 1, types.length);
                            Object[] forwardedArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
                            contextType.getMethod(forward, forwardedTypes).invoke(ctx, forwardedArgs);
                        }
                    } catch (InvocationTargetException exception) {
                        throw exception.getCause();
                    }
                    return null;
                });
        pipelineType.getMethod("addBefore", String.class, String.class, handlerType)
                .invoke(pipeline, "packet_handler", HANDLER, handler);
    }

    public static VirtualInventoryGuard install(DeluxeMenus plugin, Player player, int topSize,
                                                 boolean hideInventory, int hiddenHotbar,
                                                 Map<Integer, ItemStack> items) throws ReflectiveOperationException {
        VirtualInventoryGuard guard = new VirtualInventoryGuard(plugin, player);
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object menu = field(handle, "containerMenu");
            int id = ((Number) field(menu, "containerId")).intValue();
            Map<Integer, Object> converted = new HashMap<>();
            for (var entry : items.entrySet()) converted.put(entry.getKey(), guard.convert(entry.getValue()));
            guard.view = new View(id, topSize, hideInventory, hiddenHotbar, Map.copyOf(converted));
            return guard;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            guard.close();
            throw exception;
        }
    }

    private Object convert(ItemStack item) throws ReflectiveOperationException {
        return item == null || item.getType().isAir() ? air : asNms.invoke(null, item);
    }

    public void setSlot(int rawSlot, ItemStack item) {
        View current = view;
        if (current == null || !current.hideInventory()) return;
        try {
            Map<Integer, Object> slots = new HashMap<>(current.slots());
            if (item == null || item.getType().isAir()) slots.remove(rawSlot);
            else slots.put(rawSlot, convert(item));
            view = new View(current.containerId(), current.topSize(), true, current.hiddenHotbar(), Map.copyOf(slots));
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("Could not update virtual inventory slot: " + exception);
        }
    }

    public void hideHotbar(int slot) {
        View current = view;
        if (current != null) view = new View(current.containerId(), current.topSize(), current.hideInventory(),
                slot, current.slots());
    }

    private Object displayed(View current, int rawSlot) {
        if (current.hideInventory() && rawSlot >= current.topSize() && rawSlot < current.topSize() + 36)
            return current.slots().getOrDefault(rawSlot, air);
        if (current.hiddenHotbar() >= 0 && rawSlot == current.topSize() + 27 + current.hiddenHotbar()) return air;
        return null;
    }

    private int rawPlayerSlot(View current, int slot) {
        if (slot < 0 || slot >= 36) return -1;
        return slot < 9 ? current.topSize() + 27 + slot : current.topSize() + slot - 9;
    }

    private Object rewrite(Object packet) throws ReflectiveOperationException {
        View current = view;
        if (current == null || packet == null) return packet;
        if (contentType.isInstance(packet) && (int) contentId.invoke(packet) == current.containerId()) {
            List<?> original = (List<?>) contentItems.invoke(packet);
            List<Object> items = new ArrayList<>(original);
            for (int i = current.topSize(); i < Math.min(items.size(), current.topSize() + 36); i++) {
                Object replacement = displayed(current, i);
                if (replacement != null) items.set(i, replacement);
            }
            return contentConstructor.newInstance(current.containerId(), (int) contentState.invoke(packet),
                    items, contentCursor.invoke(packet));
        }
        if (slotType.isInstance(packet)) {
            int id = (int) slotId.invoke(packet);
            int slot = (int) slotIndex.invoke(packet);
            int raw = id == current.containerId() ? slot : id == -2 ? rawPlayerSlot(current, slot) : -1;
            Object replacement = displayed(current, raw);
            if (replacement != null)
                return slotConstructor.newInstance(id, (int) slotState.invoke(packet), slot, replacement);
        }
        if (playerSlotType.isInstance(packet)) {
            int slot = (int) playerSlotIndex.invoke(packet);
            Object replacement = displayed(current, rawPlayerSlot(current, slot));
            if (replacement != null) return playerSlotConstructor.newInstance(slot, replacement);
        }
        return packet;
    }

    public void close() {
        view = null;
        try {
            remove.invoke(pipeline, HANDLER);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The connection may already have closed.
        }
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(object);
            } catch (NoSuchFieldException ignored) {
                // Check the superclass.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
