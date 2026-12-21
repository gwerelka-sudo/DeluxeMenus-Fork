package com.extendedclip.deluxemenus.menu;

import com.extendedclip.deluxemenus.utils.SoundUtils;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class MenuAnimation {
    private MenuAnimation() {}

    public static void start(MenuHolder holder, Map<MenuItem, ItemStack> items, Runnable onFinished) {
        String tickSound = holder.getMenu().map(Menu::options).map(options -> options.animationTickSound()).orElse("");
        String endSound = holder.getMenu().map(Menu::options).map(options -> options.animationEndSound()).orElse("");
        Runnable playTick = sound(holder, tickSound);
        Runnable playEnd = sound(holder, endSound);
        TreeMap<Integer, List<MenuItem>> frames = new TreeMap<>();
        Map<Integer, List<MenuItem>> removals = new HashMap<>();
        Set<MenuItem> finalItems = new HashSet<>();
        items.keySet().forEach(item -> {
            if (item.options().tick() > 0) {
                frames.computeIfAbsent(item.options().tick(), ignored -> new ArrayList<>()).add(item);
                int removeTick = item.options().removeTick();
                if (removeTick > item.options().tick()) {
                    removals.computeIfAbsent(removeTick, ignored -> new ArrayList<>()).add(item);
                    frames.putIfAbsent(removeTick, new ArrayList<>());
                } else if (item.options().stayEndAnimation()) finalItems.add(item);
            } else {
                finalItems.add(item);
            }
        });
        Set<Integer> normalSlots = new HashSet<>();
        finalItems.stream().filter(item -> item.options().tick() == 0)
                .forEach(item -> normalSlots.add(item.options().slot()));
        finalItems.removeIf(item -> item.options().tick() > 0 && normalSlots.contains(item.options().slot()));
        if (frames.isEmpty()) {
            items.forEach((item, stack) -> holder.setMenuItem(item.options().slot(), stack));
            playEnd.run();
            onFinished.run();
            return;
        }
        int lastTick = frames.lastKey();
        for (int tick : new ArrayList<>(frames.keySet())) {
            if (tick < lastTick) frames.putIfAbsent(tick + 1, List.of());
        }
        holder.setAnimating(true);
        int frameDelay = holder.getMenu().map(Menu::options).map(options -> options.animationTicks()).orElse(1);
        Map<Integer, MenuItem> visible = new HashMap<>();
        List<Integer> ticks = new ArrayList<>(frames.keySet());
        class Frames implements Runnable {
            int index;

            @Override
            public void run() {
                if (holder.getViewer().getOpenInventory().getTopInventory().getHolder() != holder) {
                    holder.stopAnimation();
                    return;
                }
                if (index == ticks.size()) {
                    holder.clearMenuItems();
                    // Persistent animation items go down first. Normal menu items take precedence.
                    finalItems.stream().filter(item -> item.options().tick() > 0)
                            .forEach(item -> holder.setMenuItem(item.options().slot(), items.get(item)));
                    finalItems.stream().filter(item -> item.options().tick() == 0)
                            .forEach(item -> holder.setMenuItem(item.options().slot(), items.get(item)));
                    holder.setActiveItems(finalItems);
                    holder.stopAnimation();
                    playEnd.run();
                    onFinished.run();
                    return;
                }
                visible.entrySet().removeIf(entry -> {
                    if (entry.getValue().options().removeTick() > 0
                            || entry.getValue().options().stayWhileAnimation()) return false;
                    holder.setMenuItem(entry.getKey(), null);
                    return true;
                });
                int tick = ticks.get(index);
                boolean removed = false;
                for (MenuItem item : removals.getOrDefault(tick, List.of())) {
                    int slot = item.options().slot();
                    // A later frame may already have replaced this item.
                    if (visible.get(slot) == item) {
                        visible.remove(slot);
                        holder.setMenuItem(slot, null);
                        removed = true;
                    }
                }
                if (removed || !frames.get(tick).isEmpty()) playTick.run();
                for (MenuItem item : frames.get(tick)) {
                    int slot = item.options().slot();
                    holder.setMenuItem(slot, items.get(item));
                    visible.put(slot, item);
                }
                index++;
                long delay = index == ticks.size() ? frameDelay : ((long) ticks.get(index) - tick) * frameDelay;
                holder.setAnimationTask(Bukkit.getScheduler().runTaskLater(holder.getPlugin(), this, delay));
            }
        }
        long firstDelay = 1L + ((long) ticks.get(0) - 1) * frameDelay;
        holder.setAnimationTask(Bukkit.getScheduler().runTaskLater(holder.getPlugin(), new Frames(), firstDelay));
    }

    private static Runnable sound(MenuHolder holder, String name) {
        if (name.isBlank()) return () -> {};
        Sound resolved = SoundUtils.getSound(name);
        if (resolved != null) {
            return () -> holder.getViewer().playSound(holder.getViewer().getLocation(), resolved, 1f, 1f);
        }
        if (name.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            return () -> holder.getViewer().playSound(holder.getViewer().getLocation(), name, 1f, 1f);
        }
        holder.getPlugin().getLogger().warning("Unknown animation sound: " + name);
        return () -> {};
    }
}
