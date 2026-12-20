package com.extendedclip.deluxemenus.menu;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Advances each visible item's visual frames independently for one viewer. */
final class ItemFrameAnimator implements Runnable {
    private static final class State {
        final MenuItem item;
        int index;
        int direction = 1;
        long nextFrame;
        long nextUpdate;

        State(MenuItem item, long nextFrame, long nextUpdate) {
            this.item = item;
            this.nextFrame = nextFrame;
            this.nextUpdate = nextUpdate;
        }
    }

    private final MenuHolder holder;
    private final java.util.Set<Integer> slots;
    private final long updateInterval;
    private final Map<Integer, State> states = new HashMap<>();
    private long clock;
    private BukkitTask task;

    ItemFrameAnimator(MenuHolder holder, Menu menu) {
        this.holder = holder;
        slots = menu.itemFrameSlots();
        updateInterval = 20L * Math.max(1, menu.options().updateInterval());
    }

    void start() {
        reapply();
        task = Bukkit.getScheduler().runTaskTimer(holder.getPlugin(), this, 1L, 1L);
    }

    void stop() {
        if (task != null) task.cancel();
        task = null;
        states.clear();
    }

    void show(int slot, MenuItem item) {
        if (item == null || item.frameSequence() == null) {
            states.remove(slot);
            render(slot, item);
            return;
        }
        State state = state(slot, item);
        render(slot, item.frameSequence().items().get(state.index));
    }

    private State state(int slot, MenuItem item) {
        State state = states.get(slot);
        if (state == null || state.item != item) {
            state = new State(item, clock + item.frameSequence().ticks(), clock + updateInterval);
            states.put(slot, state);
        }
        return state;
    }

    @Override
    public void run() {
        if (holder.getViewer().getOpenInventory().getTopInventory().getHolder() != holder) {
            stop();
            return;
        }
        clock++;
        for (int slot : slots) {
            MenuItem item = holder.getItem(slot);
            if (item == null || item.frameSequence() == null) {
                states.remove(slot);
                continue;
            }
            State previous = states.get(slot);
            State state = state(slot, item);
            boolean changed = previous != state;
            ItemFrameSequence sequence = item.frameSequence();
            if (clock >= state.nextFrame) {
                int count = sequence.items().size();
                if (count > 1) {
                    switch (sequence.mode()) {
                        case FORWARD -> state.index = (state.index + 1) % count;
                        case PING_PONG -> {
                            if (state.index + state.direction >= count || state.index + state.direction < 0)
                                state.direction = -state.direction;
                            state.index += state.direction;
                        }
                        case RANDOM -> state.index = (state.index + 1 + ThreadLocalRandom.current().nextInt(count - 1)) % count;
                    }
                }
                state.nextFrame = clock + sequence.ticks();
                changed = true;
            }
            if (item.options().updatePlaceholders() && clock >= state.nextUpdate) {
                state.nextUpdate = clock + updateInterval;
                changed = true;
            }
            if (changed) render(slot, sequence.items().get(state.index));
        }
    }

    void reapply() {
        for (int slot : slots) {
            MenuItem item = holder.getItem(slot);
            if (item != null && item.frameSequence() != null) show(slot, item);
            else states.remove(slot);
        }
    }

    private void render(int slot, MenuItem item) {
        ItemStack stack = item == null ? null : item.getItemStack(holder);
        if (stack != null) stack = holder.getPlugin().getMenuItemMarker().mark(stack);
        holder.setMenuItem(slot, stack);
    }
}
