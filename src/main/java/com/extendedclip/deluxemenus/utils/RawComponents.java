package com.extendedclip.deluxemenus.utils;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import io.papermc.paper.datacomponent.DataComponentType;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RawComponents {
    private RawComponents() {}

    public static Map<String, String> read(ConfigurationSection section) {
        Map<String, String> result = new LinkedHashMap<>();
        if (section == null) return result;
        for (Map.Entry<String, Object> entry : section.getValues(false).entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            String id = key.contains(":") ? key : "minecraft:" + key;
            if (value instanceof List<?> list && list.isEmpty()
                    && (id.equals("minecraft:glider") || id.equals("minecraft:custom_model_data"))) {
                result.put(key, "{}");
            } else {
                result.put(key, value instanceof String s ? s : snbt(value));
            }
        }
        return result;
    }

    private static String snbt(Object value) {
        if (value instanceof ConfigurationSection section) value = section.getValues(false);
        if (value instanceof Map<?, ?> map) {
            return "{" + String.join(",", map.entrySet().stream()
                    .map(e -> quote(String.valueOf(e.getKey())) + ":" + snbt(e.getValue())).toList()) + "}";
        }
        if (value instanceof List<?> list) {
            return "[" + String.join(",", list.stream().map(RawComponents::snbt).toList()) + "]";
        }
        if (value instanceof String s) return quote(s);
        if (value instanceof Double d) return d + "d";
        if (value instanceof Float f) return f + "f";
        if (value == null) throw new IllegalArgumentException("Null is not an SNBT value");
        return String.valueOf(value);
    }

    private static String quote(String value) {
        String slash = String.valueOf((char) 92);
        String quote = String.valueOf((char) 34);
        return quote + value.replace(slash, slash + slash).replace(quote, slash + quote) + quote;
    }

    public static void apply(ItemStack item, Map<String, String> components, MenuHolder holder, DeluxeMenus plugin) {
        components.forEach((key, raw) -> {
            boolean remove = key.startsWith("!");
            String name = remove ? key.substring(1) : key;
            String id = name.contains(":") ? name : "minecraft:" + name;
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                plugin.getLogger().warning("Invalid item component ID: " + key);
                return;
            }
            try {
                if (remove) {
                    item.getDataTypes().stream().filter(type -> type.getKey().toString().equals(id))
                            .findFirst().ifPresent(item::unsetData);
                    return;
                }
                String value = holder == null ? raw : holder.setPlaceholdersAndArguments(raw);
                ItemStack parsed = Bukkit.getItemFactory().createItemStack("minecraft:stone[" + id + "=" + value + "]");
                DataComponentType type = parsed.getDataTypes().stream()
                        .filter(t -> t.getKey().toString().equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Component missing from parsed item"));
                if (type instanceof DataComponentType.Valued<?> valued) copyValue(parsed, item, valued);
                else if (type instanceof DataComponentType.NonValued unit) item.setData(unit);
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Invalid item component " + key + ": " + exception.getMessage());
            }
        });
    }

    private static <T> void copyValue(ItemStack source, ItemStack target, DataComponentType.Valued<T> type) {
        T value = source.getData(type);
        if (value != null) target.setData(type, value);
    }
}
