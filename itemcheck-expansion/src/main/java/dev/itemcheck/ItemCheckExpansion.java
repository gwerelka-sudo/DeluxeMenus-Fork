package dev.itemcheck;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ItemCheckExpansion extends PlaceholderExpansion {
    private record Snapshot(String itemId, Map<String, Integer> enchantments, Set<String> supported) {}

    private final Map<UUID, Snapshot> snapshots = new ConcurrentHashMap<>();
    private BukkitTask refreshTask;

    @Override public @NotNull String getIdentifier() { return "itemcheck"; }
    @Override public @NotNull String getAuthor() { return "ItemCheck"; }
    @Override public @NotNull String getVersion() { return "1.3.0"; }

    @Override
    public boolean register() {
        if (!super.register()) return false;
        Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papi != null) {
            refreshTask = Bukkit.getScheduler().runTaskTimer(papi, () -> {
                if (getPlaceholderAPI().getLocalExpansionManager()
                        .findExpansionByIdentifier(getIdentifier()).orElse(null) != this) {
                    if (refreshTask != null) refreshTask.cancel();
                    snapshots.clear();
                    return;
                }
                Map<UUID, Snapshot> current = new HashMap<>();
                Map<Material, Set<String>> supportedByMaterial = new HashMap<>();
                for (Player player : Bukkit.getOnlinePlayers()) {
                    current.put(player.getUniqueId(), capture(player, supportedByMaterial));
                }
                snapshots.keySet().retainAll(current.keySet());
                snapshots.putAll(current);
            }, 1L, 5L);
        }
        return true;
    }

    private Snapshot capture(Player player, Map<Material, Set<String>> supportedByMaterial) {
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) return new Snapshot("", Map.of(), Set.of());
        Map<String, Integer> enchants = new HashMap<>();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getEnchants().forEach((enchant, level) -> enchants.put(enchant.getKey().toString(), level));
            if (meta instanceof EnchantmentStorageMeta stored) {
                stored.getStoredEnchants().forEach((enchant, level) ->
                        enchants.merge(enchant.getKey().toString(), level, Math::max));
            }
        }
        Set<String> supported = supportedByMaterial == null ? Set.of()
                : supportedByMaterial.computeIfAbsent(item.getType(), ignored -> {
                    Set<String> keys = new HashSet<>();
                    for (Enchantment enchant : Registry.ENCHANTMENT) {
                        if (enchant.canEnchantItem(item)) keys.add(enchant.getKey().toString());
                    }
                    return Set.copyOf(keys);
                });
        return new Snapshot(item.getType().getKey().getKey(), Map.copyOf(enchants), supported);
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (!params.startsWith("enchantments:") && !params.startsWith("itemname_contains_")
                && !params.startsWith("can_enchant:")) return null;
        if (player == null) return "no";
        String input = params.toLowerCase(Locale.ROOT);
        if (input.startsWith("can_enchant:")) {
            try {
                NamespacedKey key = NamespacedKey.fromString(input.substring("can_enchant:".length()));
                if (key == null) return "no";
                if (!Bukkit.isPrimaryThread()) {
                    Snapshot snapshot = snapshots.get(player.getUniqueId());
                    return snapshot != null && snapshot.supported().contains(key.toString()) ? "yes" : "no";
                }
                Player online = player.getPlayer();
                if (online == null) return "no";
                ItemStack item = online.getInventory().getItemInMainHand();
                Enchantment enchant = Registry.ENCHANTMENT.get(key);
                return !item.getType().isAir() && enchant != null && enchant.canEnchantItem(item) ? "yes" : "no";
            } catch (IllegalArgumentException exception) {
                return "no";
            }
        }
        Snapshot snapshot;
        if (Bukkit.isPrimaryThread()) {
            Player online = player.getPlayer();
            snapshot = online == null ? null : capture(online, null);
        } else {
            snapshot = snapshots.get(player.getUniqueId());
        }
        if (snapshot == null || snapshot.itemId().isEmpty()) return "no";
        if (input.startsWith("itemname_contains_")) {
            for (String part : input.substring("itemname_contains_".length()).split(",")) {
                String needle = part.trim();
                if (!needle.isEmpty() && snapshot.itemId().contains(needle)) return "yes";
            }
            return "no";
        }
        String[] parts = input.substring("enchantments:".length()).split("=", -1);
        if (parts.length != 2 || parts[0].isEmpty()) return "no";
        try {
            LevelRange levels = LevelRange.parse(parts[1]);
            if (levels == null) return "no";
            NamespacedKey key = NamespacedKey.fromString(parts[0]);
            if (key == null) return "no";
            Enchantment enchant = Registry.ENCHANTMENT.get(key);
            if (enchant == null) return "no";
            return levels.matches(snapshot.enchantments().getOrDefault(enchant.getKey().toString(), 0)) ? "yes" : "no";
        } catch (IllegalArgumentException exception) {
            return "no";
        }
    }
}
