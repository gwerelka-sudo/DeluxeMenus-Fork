package com.extendedclip.deluxemenus.menu;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Per-viewer looping frames, layered over the normal menu items. */
final class MenuLoop implements Runnable {
    private final MenuHolder holder;
    private final Menu menu;
    private final Map<Integer, Map<Integer, TreeMap<Integer, MenuItem>>> frames = new HashMap<>();
    private Map<Integer, MenuItem> visible = new HashMap<>();
    private int frame;
    private int firstFrame = Integer.MAX_VALUE;
    private int lastFrame;
    private BukkitTask task;

    MenuLoop(MenuHolder holder, Menu menu) {
        this.holder = holder;
        this.menu = menu;
        for (Menu.LoopFrame entry : menu.loopItems()) {
            MenuItem item = entry.item();
            int slot = item.options().slot();
            if (slot < 0 || slot >= menu.options().size()) continue;
            frames.computeIfAbsent(entry.frame(), ignored -> new HashMap<>())
                    .computeIfAbsent(slot, ignored -> new TreeMap<>())
                    .put(item.options().priority(), item);
            firstFrame = Math.min(firstFrame, entry.frame());
            lastFrame = Math.max(lastFrame, entry.frame());
        }
    }

    void start() {
        if (lastFrame == 0) return;
        run();
        task = Bukkit.getScheduler().runTaskTimer(holder.getPlugin(), this, menu.loopTicks(), menu.loopTicks());
    }

    MenuItem getItem(int slot) {
        return visible.get(slot);
    }

    void stop() {
        if (task != null) task.cancel();
        task = null;
        visible.clear();
    }

    @Override
    public void run() {
        if (holder.getViewer().getOpenInventory().getTopInventory().getHolder() != holder) {
            stop();
            return;
        }
        // Start and wrap at the first configured frame, even when it is numbered above 1.
        frame = frame == 0 || frame >= lastFrame ? firstFrame : frame + 1;
        Map<Integer, MenuItem> next = new HashMap<>();
        Map<Integer, TreeMap<Integer, MenuItem>> groups = frames.get(frame);
        if (groups != null) {
            for (var entry : groups.entrySet()) {
                for (MenuItem item : entry.getValue().values()) {
                    if (item.options().viewRequirements().isEmpty()
                            || item.options().viewRequirements().get().evaluate(holder)) {
                        next.put(entry.getKey(), item);
                        break;
                    }
                }
            }
        }

        Set<Integer> changed = new HashSet<>(visible.keySet());
        changed.addAll(next.keySet());
        Map<Integer, MenuItem> previous = visible;
        visible = next;
        for (int slot : changed) {
            MenuItem item = next.get(slot);
            if (item == previous.get(slot) && (item == null || !item.options().updatePlaceholders())) continue;
            render(slot, item != null ? item : holder.getBaseItem(slot));
        }
    }

    void reapply() {
        visible.forEach(this::render);
    }

    private void render(int slot, MenuItem item) {
        holder.renderMenuItem(slot, item);
    }
}
