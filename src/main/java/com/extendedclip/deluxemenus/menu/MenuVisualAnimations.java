package com.extendedclip.deluxemenus.menu;

import com.extendedclip.deluxemenus.utils.StringUtils;
import com.extendedclip.minimessage.animation.AnimationTags;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.Set;

/** Updates titles and animated MiniMessage text without reopening the server inventory. */
final class MenuVisualAnimations implements Runnable {
    private final MenuHolder holder;
    private final Menu menu;
    private final Set<Integer> slots;
    private final boolean animateTitle;
    private final long started = System.nanoTime();
    private Component lastTitle;
    private BukkitTask task;
    private boolean titleFailed;

    MenuVisualAnimations(MenuHolder holder, Menu menu) {
        this.holder = holder;
        this.menu = menu;
        this.slots = menu.animatedTextSlots();
        this.animateTitle = menu.options().titleAnimation() || AnimationTags.contains(menu.options().title());
        this.lastTitle = StringUtils.color(holder.setPlaceholdersAndArguments(menu.options().title()));
    }

    void start() {
        if (animateTitle || !slots.isEmpty())
            task = Bukkit.getScheduler().runTaskTimer(holder.getPlugin(), this, 1L, 1L);
    }

    void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    @Override public void run() {
        if (!holder.getViewer().isOnline()
                || holder.getViewer().getOpenInventory().getTopInventory().getHolder() != holder) {
            stop();
            return;
        }
        if (animateTitle && !titleFailed) {
            var options = menu.options();
            String title = options.title();
            if (options.titleAnimation()) {
                long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
                int index = (int) ((elapsedMs / options.titleInterval()) % options.titleFrames().size());
                title = options.titleFrames().get(index);
            }
            Component component = StringUtils.color(holder.setPlaceholdersAndArguments(title));
            if (!component.equals(lastTitle)) {
                try {
                    // Paper's inventory view updates the client title while retaining the same inventory.
                    holder.getViewer().getOpenInventory().setTitle(StringUtils.legacy(component));
                    lastTitle = component;
                } catch (RuntimeException exception) {
                    titleFailed = true;
                    holder.getPlugin().getLogger().warning("Could not animate inventory title: " + exception);
                }
            }
        }
        if (!holder.isAnimating()) {
            for (int slot : slots) {
                MenuItem item = holder.getItem(slot);
                if (item != null && item.hasAnimatedText()) holder.renderMenuItem(slot, item);
                else if (item != null && item.frameSequence() != null) holder.renderMenuItem(slot, item);
            }
        }
    }
}
