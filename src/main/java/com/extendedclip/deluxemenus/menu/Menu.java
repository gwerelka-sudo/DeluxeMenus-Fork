package com.extendedclip.deluxemenus.menu;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.events.DeluxeMenusOpenMenuEvent;
import com.extendedclip.deluxemenus.events.DeluxeMenusPreOpenMenuEvent;
import com.extendedclip.deluxemenus.menu.command.RegistrableMenuCommand;
import com.extendedclip.deluxemenus.menu.options.MenuOptions;
import com.extendedclip.deluxemenus.requirement.RequirementList;
import com.extendedclip.deluxemenus.utils.DebugLevel;
import com.extendedclip.deluxemenus.utils.StringUtils;
import com.extendedclip.minimessage.animation.AnimationTags;

import java.util.*;
import java.util.Map.Entry;
import java.util.logging.Level;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class Menu {

    private static final Map<String, Menu> menus = new HashMap<>();
    private static final Set<MenuHolder> menuHolders = new HashSet<>();
    private static final Map<UUID, Menu> lastOpenedMenus = new HashMap<>();

    private final DeluxeMenus plugin;
    private final MenuOptions options;
    private final Map<Integer, TreeMap<Integer, MenuItem>> items;
    private final List<MenuItem> animationItems;
    private final List<LoopFrame> loopItems;
    private final int loopTicks;
    private final List<RandomPlacement> randomPlacements;

    public record LoopFrame(int frame, MenuItem item) {}
    public record RandomPlacement(MenuItem template, List<Integer> slots, int count) {
        public RandomPlacement {
            slots = List.copyOf(slots);
        }
    }

    /** Choose distinct overlay slots once per viewer opening. Earlier definitions reserve slots first. */
    private List<MenuItem> placeRandomItems(MenuHolder holder) {
        Set<Integer> used = new HashSet<>();
        List<MenuItem> result = new ArrayList<>();
        for (RandomPlacement placement : randomPlacements) {
            MenuItem template = placement.template();
            if (template.options().viewRequirements().isPresent()
                    && !template.options().viewRequirements().get().evaluate(holder)) continue;
            List<Integer> candidates = new ArrayList<>(placement.slots());
            candidates.removeIf(used::contains);
            Collections.shuffle(candidates);
            for (int i = 0; i < Math.min(placement.count(), candidates.size()); i++) {
                int slot = candidates.get(i);
                used.add(slot);
                MenuItem item = new MenuItem(plugin, template.options().asBuilder().slot(slot).build());
                item.setFrameSequence(template.frameSequence());
                result.add(item);
            }
        }
        return result;
    }
    public List<LoopFrame> loopItems() { return loopItems; }
    public boolean hasLoop() { return loopTicks > 0 && !loopItems.isEmpty(); }
    public int loopTicks() { return loopTicks; }
    public boolean hasItemFrames() {
        return !itemFrameSlots().isEmpty();
    }

    Set<Integer> animatedTextSlots() {
        Set<Integer> slots = new HashSet<>();
        java.util.function.Consumer<MenuItem> collect = new java.util.function.Consumer<>() {
            @Override public void accept(MenuItem item) {
                var options = item.options();
                if (options.displayName().map(AnimationTags::contains).orElse(false)
                        || options.lore().stream().anyMatch(AnimationTags::contains))
                    slots.add(options.slot());
                if (item.frameSequence() != null) item.frameSequence().items().forEach(this);
            }
        };
        items.values().forEach(group -> group.values().forEach(collect));
        animationItems.forEach(collect);
        loopItems.forEach(frame -> collect.accept(frame.item()));
        for (RandomPlacement placement : randomPlacements) {
            MenuItem item = placement.template();
            if (item.hasAnimatedText() || (item.frameSequence() != null
                    && item.frameSequence().items().stream().anyMatch(MenuItem::hasAnimatedText)))
                slots.addAll(placement.slots());
        }
        slots.removeIf(slot -> slot < 0 || slot >= options.size());
        return slots;
    }

    public Set<Integer> itemFrameSlots() {
        Set<Integer> slots = new HashSet<>();
        items.values().forEach(group -> group.values().forEach(item -> {
            if (item.frameSequence() != null) slots.add(item.options().slot());
        }));
        animationItems.forEach(item -> {
            if (item.frameSequence() != null) slots.add(item.options().slot());
        });
        loopItems.forEach(frame -> {
            if (frame.item().frameSequence() != null) slots.add(frame.item().options().slot());
        });
        for (RandomPlacement placement : randomPlacements)
            if (placement.template().frameSequence() != null) slots.addAll(placement.slots());
        slots.removeIf(slot -> slot < 0 || slot >= options.size());
        return slots;
    }

    private record FrameSlot(int slot, int tick) {}
    // menu path starting from the plugin directory
    private final String path;

    private RegistrableMenuCommand command = null;

    public Menu(
            final @NotNull DeluxeMenus plugin,
            final @NotNull MenuOptions options,
            final @NotNull Map<Integer, TreeMap<Integer, MenuItem>> items,
            final @NotNull List<MenuItem> animationItems,
            final @NotNull List<LoopFrame> loopItems,
            final int loopTicks,
            final @NotNull List<RandomPlacement> randomPlacements,
            final @NotNull String path
    ) {
        this.plugin = plugin;
        this.options = options;
        this.items = items;
        this.animationItems = List.copyOf(animationItems);
        this.loopItems = List.copyOf(loopItems);
        this.loopTicks = loopTicks;
        this.randomPlacements = List.copyOf(randomPlacements);
        this.path = path;

        if (this.options.registerCommands() && !this.options.argumentHints()) {
            this.command = new RegistrableMenuCommand(plugin, this);
            this.command.register();
        }

        menus.put(this.options.name(), this);
    }

    public static void unload(final @NotNull DeluxeMenus plugin, final @NotNull String name) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isInMenu(p, name)) {
                closeMenu(plugin, p, true);
            }
        }

        Optional<Menu> optionalMenu = Menu.getMenuByName(name);
        if (optionalMenu.isEmpty()) {
            return;
        }

        optionalMenu.get().unregisterCommand();
        menus.remove(name);
    }

    public static void unload(final @NotNull DeluxeMenus plugin) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isInMenu(p)) {
                closeMenu(plugin, p, true);
            }
        }
        for (Menu menu : Menu.getAllMenus()) {
            menu.unregisterCommand();
        }
        menus.clear();
        menuHolders.clear();
        lastOpenedMenus.clear();
    }

    private void unregisterCommand() {
        if (this.command != null) {
            this.command.unregister();
        }

        // WARNING! A reference to the command is stored by CraftBukkit for their `/help` command. There is currently
        // no way to remove this reference!
        this.command = null;
    }

    public static void unloadForShutdown(final @NotNull DeluxeMenus plugin) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isInMenu(player)) {
                closeMenuForShutdown(plugin, player);
            }
        }
        menus.clear();
    }

    public static int getLoadedMenuSize() {
        return menus.size();
    }

    public static @NotNull Set<String> getAllMenuNames() {
        return menus.keySet();
    }

    public static @NotNull Collection<Menu> getAllMenus() {
        return menus.values();
    }

    // Menus need to be stored in a list because config.yml can contain multiple menus.
    // This can be changed once we remove support for menus inside the config file.
    public static @NotNull TreeMap<String, List<Menu>> getPathSortedMenus() {
        return menus.values().stream().map(m -> Map.entry(m.path(), m)).collect(
                TreeMap::new, (tree, entry) -> {
                    final List<Menu> list = tree.computeIfAbsent(entry.getKey(), k -> new ArrayList<>());
                    list.add(entry.getValue());
                    tree.put(entry.getKey(), list);
                },
                (tree1, tree2) -> {
                    for (Entry<String, List<Menu>> entry : tree2.entrySet()) {
                        final List<Menu> list = tree1.computeIfAbsent(entry.getKey(), k -> new ArrayList<>());
                        list.addAll(entry.getValue());
                        tree1.put(entry.getKey(), list);
                    }
                }
        );
    }

    public static @NotNull Optional<Menu> getMenuByName(final @NotNull String name) {
        return menus.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name)).findFirst().map(Entry::getValue);
    }

    public static @NotNull Optional<Menu> getMenuByCommand(final @NotNull String command) {
        return menus.values().stream().filter(m -> m.getMenuCommandUsed(command).isPresent()).findFirst();
    }

    public static boolean isMenuCommand(final @NotNull String command) {
        return getMenuByCommand(command).isPresent();
    }

    public static boolean isInMenu(final @NotNull Player player) {
        return menuHolders.stream().anyMatch(h -> h.getViewerName().equals(player.getName()));
    }

    public static boolean isInMenu(final @NotNull Player player, final @NotNull String menu) {
        return menuHolders.stream().anyMatch(h -> h.getMenuName().equals(menu) && h.getViewerName().equals(player.getName()));
    }

    public static Optional<MenuHolder> getMenuHolder(final @NotNull Player player) {
        return menuHolders.stream().filter(h -> h.getViewerName().equals(player.getName())).findFirst();
    }

    public static Optional<Menu> getOpenMenu(final @NotNull Player player) {
        return getMenuHolder(player).flatMap(MenuHolder::getMenu);
    }

    public static Optional<Menu> getLastMenu(final @NotNull Player player) {
        return Optional.ofNullable(lastOpenedMenus.get(player.getUniqueId()));
    }

    public static void cleanInventory(final @NotNull DeluxeMenus plugin, final @NotNull Player player) {
        for (final ItemStack itemStack : player.getInventory().getContents()) {
            if (itemStack == null) continue;
            if (!plugin.getMenuItemMarker().isMarked(itemStack)) continue;

            plugin.debug(
                    DebugLevel.LOWEST,
                    Level.INFO,
                    "Found a DeluxeMenus item in a player's inventory. Removing it."
            );
            player.getInventory().remove(itemStack);
        }
        player.updateInventory();
    }

    public static void closeMenu(final @NotNull DeluxeMenus plugin, final @NotNull Player player, final boolean close, final boolean executeCloseActions) {
        Optional<MenuHolder> optionalHolder = getMenuHolder(player);
        if (optionalHolder.isEmpty()) {
            return;
        }

        MenuHolder holder = optionalHolder.get();

        holder.stopPlaceholderUpdate();
        holder.stopRefreshTask();
        holder.stopAnimation();
        holder.stopLoop();
        holder.stopItemFrames();
        holder.stopVisualAnimations();
        holder.stopVirtualInventory();
        holder.stopHideHand();

        if (executeCloseActions) {
            holder.getMenu().map(Menu::options).map(MenuOptions::closeHandler).flatMap(h -> h).ifPresent(h -> h.onClick(holder));
        }

        if (close) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                if (player.getOpenInventory().getTopInventory().getHolder() == holder) {
                    player.closeInventory();
                    cleanInventory(plugin, player);
                }
            });
        }
        menuHolders.remove(holder);
        lastOpenedMenus.put(player.getUniqueId(), holder.getMenu().orElse(null));
    }

    public static void closeMenuForShutdown(final @NotNull DeluxeMenus plugin, final @NotNull Player player) {
        getMenuHolder(player).ifPresent(MenuHolder::stopPlaceholderUpdate);
        getMenuHolder(player).ifPresent(MenuHolder::stopAnimation);
        getMenuHolder(player).ifPresent(MenuHolder::stopLoop);
        getMenuHolder(player).ifPresent(MenuHolder::stopItemFrames);
        getMenuHolder(player).ifPresent(MenuHolder::stopVisualAnimations);
        getMenuHolder(player).ifPresent(MenuHolder::stopVirtualInventory);
        getMenuHolder(player).ifPresent(MenuHolder::stopHideHand);

        player.closeInventory();
        cleanInventory(plugin, player);
    }

    public static void closeMenu(final @NotNull DeluxeMenus plugin, final @NotNull Player player, final boolean close) {
        closeMenu(plugin, player, close, false);
    }

    private boolean hasOpenBypassPerm(final @NotNull Player viewer) {
        return viewer.hasPermission("deluxemenus.openrequirement.bypass." + this.options.name())
                || viewer.hasPermission("deluxemenus.openrequirement.bypass.*");
    }

    private boolean handleOpenRequirements(final @NotNull MenuHolder holder) {
        if (this.options.openRequirements().isEmpty()) {
            return true;
        }

        final RequirementList openRequirements = this.options.openRequirements().get();
        if (openRequirements.getRequirements() == null) {
            return true;
        }

        if (holder.getViewer() != null && (this.options.enableBypassPerm() && this.hasOpenBypassPerm(holder.getViewer()))) {
            return true;
        }

        if (!openRequirements.evaluate(holder)) {
            if (openRequirements.getDenyHandler() != null) {
                openRequirements.getDenyHandler().onClick(holder);
            }
            return false;
        }
        return true;
    }

    private boolean handleArgRequirements(final @NotNull MenuHolder holder) {
        for (RequirementList rl : this.options.argumentRequirements()) {
            if (rl.getRequirements() == null) {
                continue;
            }

            if (!rl.evaluate(holder)) {
                if (rl.getDenyHandler() != null) {
                    rl.getDenyHandler().onClick(holder);
                }
                return false;
            }
        }

        return true;
    }

    public void openMenu(final @NotNull Player viewer) {
        openMenu(viewer, null, null);
    }

    public void openMenu(final @NotNull Player viewer, final @Nullable Map<String, String> args, final @Nullable Player placeholderPlayer) {
        if (items == null || (items.isEmpty() && animationItems.isEmpty() && loopItems.isEmpty() && randomPlacements.isEmpty())) {
            return;
        }

        DeluxeMenusPreOpenMenuEvent preOpenEvent = new DeluxeMenusPreOpenMenuEvent(viewer);
    Bukkit.getPluginManager().callEvent(preOpenEvent);

    if (preOpenEvent.isCancelled()) return;

    final MenuHolder holder = new MenuHolder(plugin, viewer);
        if (placeholderPlayer != null) {
            holder.setPlaceholderPlayer(placeholderPlayer);
        }
        holder.setTypedArgs(args);
        holder.parsePlaceholdersInArguments(this.options.parsePlaceholdersInArguments());
        holder.parsePlaceholdersAfterArguments(this.options.parsePlaceholdersAfterArguments());

        if (!this.handleArgRequirements(holder)) {
            return;
        }

        if (!this.handleOpenRequirements(holder)) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {

            Set<MenuItem> activeItems = new HashSet<>();

            for (Entry<Integer, TreeMap<Integer, MenuItem>> entry : items.entrySet()) {

                for (MenuItem item : entry.getValue().values()) {

                    int slot = item.options().slot();

                    if (slot >= this.options.size()) {
                        plugin.debug(
                                DebugLevel.HIGHEST,
                                Level.WARNING,
                                "Item set to slot " + slot + " for menu: " + this.options.name() + " exceeds the inventory size!",
                                "This item will not be added to the menu!"
                        );
                        continue;
                    }

                    if (item.options().viewRequirements().isPresent()) {

                        if (item.options().viewRequirements().get().evaluate(holder)) {

                            activeItems.add(item);
                            break;
                        }
                    } else {

                        activeItems.add(item);
                        break;
                    }
                }
            }

            activeItems.addAll(selectAnimationItems(holder));
            holder.setRandomItems(placeRandomItems(holder));
            holder.applyRandomItems(activeItems);
            if (activeItems.isEmpty() && !hasLoop()) {
                return;
            }

            holder.setMenuName(this.options.name());
            holder.setActiveItems(activeItems);

            this.options.openHandler().ifPresent(h -> h.onClick(holder));

            Component title = StringUtils.color(holder.setPlaceholdersAndArguments(this.options.title()));

            Inventory inventory;

            if (this.options.type() != InventoryType.CHEST) {
                inventory = Bukkit.createInventory(holder, this.options.type(), title);
            } else {
                inventory = Bukkit.createInventory(holder, this.options.chestSize(), title);
            }

            holder.setInventory(inventory);

            boolean update = false;
            Map<MenuItem, ItemStack> animationItems = new LinkedHashMap<>();

            for (MenuItem item : activeItems) {

                ItemStack iStack = item.getItemStack(holder);

                if (iStack == null) {
                    continue;
                }

                iStack = plugin.getMenuItemMarker().mark(iStack);

                int slot = item.options().slot();

                if (slot >= this.options.size()) {
                    plugin.debug(
                            DebugLevel.HIGHEST,
                            Level.WARNING,
                            "Item set to slot " + slot + " for menu: " + this.options.name() + " exceeds the inventory size!",
                            "This item will not be added to the menu!"
                    );
                    continue;
                }

                if (item.options().updatePlaceholders()) {
                    update = true;
                }

                if (options.animation()) {
                    animationItems.put(item, iStack);
                } else {
                    holder.setMenuItem(item.options().slot(), iStack);
                }
            }

            final boolean updatePlaceholders = update;

            Bukkit.getScheduler().runTask(plugin, () -> {
                if(!options.animation() && options.refresh()) {
                    holder.startRefreshTask();
                }

                if (isInMenu(holder.getViewer())) {
                    closeMenu(plugin, holder.getViewer(), false);
                }

                viewer.openInventory(inventory);
                menuHolders.add(holder);
                try {
                    holder.enableVirtualInventory();
                } catch (IllegalStateException exception) {
                    plugin.getLogger().warning(exception.getMessage());
                    closeMenu(plugin, viewer, true);
                    return;
                }

                holder.startVisualAnimations(this);

                if (options.animation()) {
                    MenuAnimation.start(holder, animationItems, () -> {
                        if (hasLoop()) holder.startLoop(this);
                        if (hasItemFrames()) holder.startItemFrames(this);
                        if (options.refresh()) holder.startRefreshTask();
                        if (updatePlaceholders) holder.startUpdatePlaceholdersTask();
                    });
                } else {
                    if (hasLoop()) holder.startLoop(this);
                    if (hasItemFrames()) holder.startItemFrames(this);
                    if (updatePlaceholders) holder.startUpdatePlaceholdersTask();
                }
      });

      Bukkit.getScheduler().runTask(plugin, () -> {
        DeluxeMenusOpenMenuEvent openEvent = new DeluxeMenusOpenMenuEvent(viewer, holder);
        Bukkit.getPluginManager().callEvent(openEvent);
      });
    });
  }

    public void refreshForAll() {
        menuHolders.stream().filter(menuHolder -> menuHolder.getMenuName().equalsIgnoreCase(options.name())).forEach(MenuHolder::refreshMenu);
    }

    public @NotNull Map<Integer, TreeMap<Integer, MenuItem>> getMenuItems() {
        return this.items;
    }

    public Set<MenuItem> selectAnimationItems(MenuHolder holder) {
        Map<FrameSlot, TreeMap<Integer, MenuItem>> groups = new HashMap<>();
        for (MenuItem item : animationItems) {
            if (item.options().slot() < 0 || item.options().slot() >= options.size()) continue;
            FrameSlot key = new FrameSlot(item.options().slot(), item.options().tick());
            groups.computeIfAbsent(key, ignored -> new TreeMap<>()).put(item.options().priority(), item);
        }
        Set<MenuItem> selected = new HashSet<>();
        for (TreeMap<Integer, MenuItem> group : groups.values()) {
            for (MenuItem item : group.values()) {
                if (item.options().viewRequirements().isEmpty()
                        || item.options().viewRequirements().get().evaluate(holder)) {
                    selected.add(item);
                    break;
                }
            }
        }
        return selected;
    }

    public @NotNull Optional<String> getMenuCommandUsed(final @NotNull String command) {
        return this.options.commands().stream().filter(c -> c.equalsIgnoreCase(command)).findFirst();
    }

    public @NotNull MenuOptions options() {
        return this.options;
    }

    public @NotNull String path() {
        return this.path;
    }

    public int activeViewers() {
        return (int) menuHolders.stream().filter(holder -> holder.getMenuName().equalsIgnoreCase(options.name())).count();
    }

}
