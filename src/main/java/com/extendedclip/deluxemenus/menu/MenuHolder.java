package com.extendedclip.deluxemenus.menu;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.options.MenuOptions;
import com.extendedclip.deluxemenus.utils.StringUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public class MenuHolder implements InventoryHolder {

    private final DeluxeMenus plugin;
    private final Player viewer;

    private Player placeholderPlayer;
    private String menuName;
    private Set<MenuItem> activeItems;
    private List<MenuItem> randomItems = List.of();

    public void setRandomItems(List<MenuItem> items) {
        randomItems = List.copyOf(items);
    }

    void applyRandomItems(Set<MenuItem> items) {
        for (MenuItem item : randomItems) {
            if (item.options().viewRequirements().isPresent()
                    && !item.options().viewRequirements().get().evaluate(this)) continue;
            int slot = item.options().slot();
            items.removeIf(existing -> existing.options().slot() == slot);
            items.add(item);
        }
    }
    private BukkitTask updateTask = null;
    private BukkitTask refreshTask = null;
    private BukkitTask animationTask;
    private MenuLoop loop;
    private ItemFrameAnimator itemFrames;
    private MenuVisualAnimations visualAnimations;
    private boolean animating;
    private Inventory inventory;
    private final Map<Integer, ItemStack> virtualItems = new java.util.HashMap<>();
    private boolean virtualActive;
    private com.extendedclip.deluxemenus.utils.VirtualInventoryGuard inventoryGuard;
    private boolean virtualResyncPending;
    private BukkitTask handTask;
    private int hiddenHotbar = -1;
    public void setMenuItem(int slot, ItemStack item) {
        if (slot < inventory.getSize()) {
            inventory.setItem(slot, item);
        } else {
            if (item == null) virtualItems.remove(slot); else virtualItems.put(slot, item);
            if (inventoryGuard != null) inventoryGuard.setSlot(slot, item);
            if (virtualActive)
                com.extendedclip.deluxemenus.utils.VirtualSlots.send(this, slot, item);
        }
    }

    public ItemStack getMenuItem(int slot) {
        return slot < inventory.getSize() ? inventory.getItem(slot) : virtualItems.get(slot);
    }

    public void clearMenuItems() {
        inventory.clear();
        for (int slot : new ArrayList<>(virtualItems.keySet())) setMenuItem(slot, null);
    }

    public void enableVirtualInventory() {
        boolean hideHand = getMenu().map(Menu::options).map(MenuOptions::hideHand).orElse(false);
        boolean hideInventory = getMenu().map(Menu::options).map(MenuOptions::hideInventory).orElse(false);
        if (!hideHand && !hideInventory) return;
        try {
            inventoryGuard = com.extendedclip.deluxemenus.utils.VirtualInventoryGuard.install(
                    plugin, viewer, inventory.getSize(), hideInventory,
                    hideHand ? viewer.getInventory().getHeldItemSlot() : -1, virtualItems);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            plugin.getLogger().warning("Inventory packet protection unavailable; using slot resynchronization: " + exception);
        }
        if (hideHand) {
            hideHand();
            handTask = Bukkit.getScheduler().runTaskTimer(plugin, (Runnable) this::hideHand, 5L, 5L);
        }
        if (!hideInventory) return;
        virtualActive = true;
        int top = inventory.getSize();
        for (int slot = top; slot < top + 36; slot++) {
            com.extendedclip.deluxemenus.utils.VirtualSlots.send(this, slot, virtualItems.get(slot));
        }
    }

    public void resyncVirtualInventory() {
        if (virtualResyncPending) return;
        virtualResyncPending = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            virtualResyncPending = false;
            if (!viewer.isOnline() || viewer.getOpenInventory().getTopInventory().getHolder() != this) return;
            if (virtualActive) {
                int top = inventory.getSize();
                for (int slot = top; slot < top + 36; slot++) {
                    com.extendedclip.deluxemenus.utils.VirtualSlots.send(this, slot, virtualItems.get(slot));
                }
            }
            if (handTask != null) hideHand();
        });
    }

    private void hideHand() {
        hideHand(viewer.getInventory().getHeldItemSlot());
    }

    public void updateHiddenHotbar(int selected) {
        if (handTask != null) hideHand(selected);
    }

    private void hideHand(int selected) {
        if (!viewer.isOnline() || viewer.getOpenInventory().getTopInventory().getHolder() != this) return;
        if (inventoryGuard != null) inventoryGuard.hideHotbar(selected);
        int top = inventory.getSize();
        boolean hiddenInventory = getMenu().map(Menu::options).map(MenuOptions::hideInventory).orElse(false);
        if (hiddenHotbar >= 0 && hiddenHotbar != selected) {
            int raw = top + 27 + hiddenHotbar;
            ItemStack previous = hiddenInventory ? virtualItems.get(raw) : viewer.getInventory().getItem(hiddenHotbar);
            com.extendedclip.deluxemenus.utils.VirtualSlots.send(this, raw, previous);
        }
        hiddenHotbar = selected;
        int selectedRawSlot = top + 27 + selected;
        // A virtual menu icon must remain visible even in the selected hotbar slot.
        com.extendedclip.deluxemenus.utils.VirtualSlots.send(this, selectedRawSlot,
                hiddenInventory ? virtualItems.get(selectedRawSlot) : null);
        for (Player observer : viewer.getWorld().getPlayers()) {
            if (observer != viewer) observer.sendEquipmentChange(viewer, org.bukkit.inventory.EquipmentSlot.HAND,
                    new ItemStack(org.bukkit.Material.AIR));
        }
    }

    public void stopVirtualInventory() {
        boolean restoreInventory = virtualActive || inventoryGuard != null;
        virtualActive = false;
        if (inventoryGuard != null) inventoryGuard.close();
        inventoryGuard = null;
        if (restoreInventory && plugin.isEnabled()) {
            // InventoryCloseEvent can fire before the client has switched containers.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!viewer.isOnline()) return;
                var current = viewer.getOpenInventory().getTopInventory().getHolder();
                if (current instanceof MenuHolder next) {
                    if (next != this) next.resyncVirtualInventory();
                    return;
                }
                viewer.updateInventory();
            }, 2L);
        }
    }

    public void stopHideHand() {
        if (handTask == null) return;
        handTask.cancel();
        handTask = null;
        for (Player observer : viewer.getWorld().getPlayers()) {
            if (observer != viewer) observer.sendEquipmentChange(viewer, org.bukkit.inventory.EquipmentSlot.HAND,
                    viewer.getInventory().getItemInMainHand());
        }
        hiddenHotbar = -1;
        Bukkit.getScheduler().runTask(plugin, () -> { if (viewer.isOnline()) viewer.updateInventory(); });
    }
    private boolean updating;
    private boolean parsePlaceholdersInArguments;
    private boolean parsePlaceholdersAfterArguments;
    private Map<String, String> typedArgs;

    public MenuHolder(final @NotNull DeluxeMenus plugin, final @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    public MenuHolder(final @NotNull DeluxeMenus plugin, final @NotNull Player viewer, final @NotNull String menuName,
                      final @NotNull Set<@NotNull MenuItem> activeItems, final @NotNull Inventory inventory) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.menuName = menuName;
        this.activeItems = activeItems;
        this.inventory = inventory;
    }

    public String getViewerName() {
        return viewer.getName();
    }

    public BukkitTask getUpdateTask() {
        return updateTask;
    }

    public boolean isAnimating() { return animating; }
    public void setAnimating(boolean value) { animating = value; }
    public void setAnimationTask(BukkitTask task) { animationTask = task; }
    public void stopAnimation() {
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
        animating = false;
    }

    public Player getViewer() {
        return viewer;
    }

    public String getMenuName() {
        return menuName;
    }

    public void setMenuName(String menuName) {
        this.menuName = menuName;
    }

    public Set<MenuItem> getActiveItems() {
        return activeItems;
    }

    public void setActiveItems(Set<MenuItem> items) {
        this.activeItems = items;
    }

    public MenuHolder getHolder() {
        return this;
    }

    public void startItemFrames(Menu menu) {
        stopItemFrames();
        itemFrames = new ItemFrameAnimator(this, menu);
        itemFrames.start();
    }

    public void stopItemFrames() {
        if (itemFrames != null) itemFrames.stop();
        itemFrames = null;
    }

    public void startVisualAnimations(Menu menu) {
        stopVisualAnimations();
        visualAnimations = new MenuVisualAnimations(this, menu);
        visualAnimations.start();
    }

    public void stopVisualAnimations() {
        if (visualAnimations != null) visualAnimations.stop();
        visualAnimations = null;
    }

    void renderMenuItem(int slot, MenuItem item) {
        if (itemFrames != null) {
            itemFrames.show(slot, item);
            return;
        }
        ItemStack stack = item == null ? null : item.getItemStack(this);
        if (stack != null) stack = plugin.getMenuItemMarker().mark(stack);
        setMenuItem(slot, stack);
    }

    public void startLoop(Menu menu) {
        stopLoop();
        loop = new MenuLoop(this, menu);
        loop.start();
    }

    public void stopLoop() {
        if (loop != null) loop.stop();
        loop = null;
    }

    public MenuItem getItem(int slot) {
        MenuItem overlay = loop == null ? null : loop.getItem(slot);
        return overlay != null ? overlay : getBaseItem(slot);
    }

    MenuItem getBaseItem(int slot) {
        if (activeItems == null) return null;
        for (MenuItem item : activeItems) {
            if (item.options().slot() == slot) {
                return item;
            }
        }
        return null;
    }

    public Optional<Menu> getMenu() {
        return Menu.getMenuByName(menuName);
    }

    public @NotNull String setPlaceholdersAndArguments(final @NotNull String string) {
        if (parsePlaceholdersAfterArguments) {
            return setPlaceholders(setArguments(string));
        }
        return setArguments(setPlaceholders(string));
    }

    public @NotNull String setPlaceholders(final @NotNull String string) {
        final Player player = this.placeholderPlayer != null ? this.placeholderPlayer : this.getViewer();
        if (player == null) {
            return string;
        }

        return StringUtils.replacePlaceholders(string, player);
    }

    public @NotNull String setArguments(final @NotNull String string) {
        final Player player = this.placeholderPlayer != null ? this.placeholderPlayer : this.getViewer();

        return StringUtils.replaceArguments(
                string,
                this.typedArgs,
                player,
                this.parsePlaceholdersInArguments
        );
    }

    public void refreshMenu() {
        if (animating) return;

        Optional<Menu> optionalMenu = getMenu();
        if (optionalMenu.isEmpty()) {
            return;
        }

        Menu menu = optionalMenu.get();

        setUpdating(true);

        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {

            final Set<MenuItem> active = new HashSet<>();

            for (int i = 0; i < menu.options().size(); i++) {
                TreeMap<Integer, MenuItem> e = menu.getMenuItems().get(i);

                if (e == null) {
                    continue;
                }

                for (MenuItem item : e.values()) {

                    if (menu.options().animation() && item.options().tick() > 0
                            && !item.options().stayEndAnimation()) {
                        continue;
                    }
                    if (item.options().viewRequirements().isPresent()) {

                        if (item.options().viewRequirements().get().evaluate(this)) {
                            active.add(item);
                            break;
                        }
                    } else {
                        active.add(item);
                        break;
                    }
                }

            }

            if (menu.options().animation()) {
                Set<Integer> occupied = new HashSet<>();
                active.forEach(item -> occupied.add(item.options().slot()));
                Map<Integer, MenuItem> persistent = new java.util.HashMap<>();
                for (MenuItem item : menu.selectAnimationItems(this)) {
                    if (!item.options().stayEndAnimation() || occupied.contains(item.options().slot())) continue;
                    persistent.merge(item.options().slot(), item,
                            (a, b) -> a.options().tick() >= b.options().tick() ? a : b);
                }
                active.addAll(persistent.values());
            }
            applyRandomItems(active);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewer.isOnline() || viewer.getOpenInventory().getTopInventory().getHolder() != this) {
                    setUpdating(false);
                    return;
                }
                if (active.isEmpty() && !menu.hasLoop()) {
                    setUpdating(false);
                    Menu.closeMenu(plugin, getViewer(), true);
                    return;
                }

                boolean update = false;
                Map<Integer, MenuItem> selected = new java.util.HashMap<>();
                for (MenuItem item : active) {
                    int slot = item.options().slot();
                    if (slot < 0 || slot >= menu.options().size()) continue;
                    selected.put(slot, item);
                    if (item.options().updatePlaceholders()) update = true;
                }

                // Apply the final contents on the server thread without clearing visible items first.
                for (int slot = 0; slot < menu.options().size(); slot++) {
                    if (loop != null && loop.getItem(slot) != null) continue;
                    MenuItem item = selected.get(slot);
                    // The frame animator renders its current frame below.
                    if (itemFrames != null && item != null && item.frameSequence() != null) continue;
                    ItemStack stack = item == null ? null : item.getItemStack(this);
                    if (stack != null) stack = plugin.getMenuItemMarker().mark(stack);
                    if (!java.util.Objects.equals(getMenuItem(slot), stack)) setMenuItem(slot, stack);
                }

                setActiveItems(active);
                if (loop != null) loop.reapply();
                if (itemFrames != null) itemFrames.reapply();

                if (update && updateTask == null) {
                    startUpdatePlaceholdersTask();
                } else if(!update && updateTask != null) {
                    stopPlaceholderUpdate();
                }

                setUpdating(false);
            });
        });
    }

    public void stopPlaceholderUpdate() {
        if (updateTask != null) {
            try {
                updateTask.cancel();
            } catch (Exception ignored) {
            }
            updateTask = null;
        }
    }

    public void stopRefreshTask() {
        if(refreshTask != null) {
            try {
                refreshTask.cancel();
            } catch (Exception ignored) {
            }
            refreshTask = null;
        }
    }

    public void startRefreshTask() {
        if(refreshTask != null) {
            stopRefreshTask();
        }

        refreshTask = new BukkitRunnable() {
            @Override
            public void run() {
                refreshMenu();
            }
        }.runTaskTimerAsynchronously(plugin, 20L,
                20L * Menu.getMenuByName(menuName)
                        .map(Menu::options)
                        .map(MenuOptions::refreshInterval)
                        .orElse(10));
    }

    public void startUpdatePlaceholdersTask() {

        if (updateTask != null) {
            stopPlaceholderUpdate();
        }

        updateTask = new BukkitRunnable() {

            @Override
            public void run() {

                if (updating) {
                    return;
                }

                Set<MenuItem> items = getActiveItems();

                if (items == null) {
                    return;
                }

                for (MenuItem item : items) {

                    if (item.options().updatePlaceholders()) {
                        if (loop != null && loop.getItem(item.options().slot()) != null) continue;
                        if (itemFrames != null && item.frameSequence() != null) continue;

                        ItemStack i = getMenuItem(item.options().slot());

                        if (i == null) {
                            continue;
                        }

                        int amt = i.getAmount();

                        if (item.options().dynamicAmount().isPresent()) {
                            try {
                                amt = Integer.parseInt(setPlaceholdersAndArguments(item.options().dynamicAmount().get()));
                                if (amt <= 0) {
                                    amt = 1;
                                }
                            } catch (Exception exception) {
                                plugin.printStacktrace(
                                        "Something went wrong while updating item in slot " + item.options().slot() +
                                                ". Invalid dynamic amount: " + setPlaceholdersAndArguments(item.options().dynamicAmount().get()),
                                        exception
                                );
                            }
                        }

                        ItemMeta meta = i.getItemMeta();

                        if (item.options().displayNameHasPlaceholders() && item.options().displayName().isPresent()) {
                            meta.displayName(StringUtils.colorItemText(setPlaceholdersAndArguments(item.options().displayName().get()), plugin.getGeneralConfig().suppressDefaultItalics()));
                        }

                        if (item.options().loreHasPlaceholders()) {
                            meta.lore(item.getMenuItemLore(getHolder(), item.options().lore()));
                        }

                        i.setItemMeta(meta);
                        i.setAmount(amt);
                    }
                }
            }

        }.runTaskTimerAsynchronously(plugin, 20L,
                20L * Menu.getMenuByName(menuName)
                        .map(Menu::options)
                        .map(MenuOptions::updateInterval)
                        .orElse(10));
    }

    public boolean isUpdating() {
        return updating;
    }

    public void setUpdating(boolean updating) {
        this.updating = updating;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return this.inventory;
    }

    public void setInventory(Inventory i) {
        this.inventory = i;
    }

    public Map<String, String> getTypedArgs() {
        return typedArgs;
    }

    public void setTypedArgs(Map<String, String> typedArgs) {
        this.typedArgs = typedArgs;
    }

    public void parsePlaceholdersInArguments(final boolean parsePlaceholdersInArguments) {
        this.parsePlaceholdersInArguments = parsePlaceholdersInArguments;
    }

    public void parsePlaceholdersAfterArguments(final boolean parsePlaceholdersAfterArguments) {
        this.parsePlaceholdersAfterArguments = parsePlaceholdersAfterArguments;
    }

    public boolean parsePlaceholdersInArguments() {
        return parsePlaceholdersInArguments;
    }

    public boolean parsePlaceholdersAfterArguments() {
        return parsePlaceholdersAfterArguments;
    }

    public void setPlaceholderPlayer(Player placeholderPlayer) {
        this.placeholderPlayer = placeholderPlayer;
    }

    public Player getPlaceholderPlayer() {
        return placeholderPlayer;
    }

    public @NotNull DeluxeMenus getPlugin() {
        return plugin;
    }
}
