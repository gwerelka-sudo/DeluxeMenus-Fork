package com.extendedclip.deluxemenus.action;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.utils.RegistryUtils;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class ParticleActions {
    private ParticleActions() {}

    static void show(DeluxeMenus plugin, Player player, boolean world, String input) {
        try {
            String[] parts = input.trim().split("\\s+");
            if (parts[0].isEmpty()) throw new IllegalArgumentException("Expected a particle type");
            Particle particle = RegistryUtils.byNameOrKey(Registry.PARTICLE_TYPE, parts[0]);
            if (particle == null) throw new IllegalArgumentException("Unknown particle: " + parts[0]);

            double[] delta = {0.3, 0.3, 0.3};
            if (parts.length > 1) {
                String[] axes = parts[1].split(",", -1);
                if (axes.length != 1 && axes.length != 3)
                    throw new IllegalArgumentException("Delta must be a number or x,y,z");
                for (int i = 0; i < 3; i++) {
                    delta[i] = Double.parseDouble(axes[axes.length == 1 ? 0 : i]);
                    if (!Double.isFinite(delta[i]) || delta[i] < 0)
                        throw new IllegalArgumentException("Delta must be finite and nonnegative");
                }
            }
            int count = parts.length > 2 ? Integer.parseInt(parts[2]) : 10;
            if (count < 1) throw new IllegalArgumentException("Count must be positive");

            Class<?> dataType = particle.getDataType();
            Object data = null;
            int next = 3;
            if (dataType == Particle.DustOptions.class) {
                Color color = parts.length > next ? color(parts[next++]) : Color.RED;
                float size = parts.length > next ? size(parts[next++]) : 1f;
                data = new Particle.DustOptions(color, size);
            } else if (dataType == Particle.DustTransition.class) {
                if (parts.length < next + 2)
                    throw new IllegalArgumentException("Dust transition requires two hex colors");
                Color from = color(parts[next++]);
                Color to = color(parts[next++]);
                float size = parts.length > next ? size(parts[next++]) : 1f;
                data = new Particle.DustTransition(from, to, size);
            } else if (dataType == Color.class) {
                if (parts.length <= next) throw new IllegalArgumentException("Expected a hex color");
                data = color(parts[next++]);
            } else if (dataType == Integer.class || dataType == Float.class) {
                if (parts.length <= next) throw new IllegalArgumentException("Expected particle data");
                if (dataType == Integer.class) {
                    data = Integer.valueOf(parts[next++]);
                } else {
                    float value = Float.parseFloat(parts[next++]);
                    if (!Float.isFinite(value)) throw new IllegalArgumentException("Particle data must be finite");
                    data = value;
                }
            } else if (dataType == BlockData.class || dataType == ItemStack.class) {
                if (parts.length <= next) throw new IllegalArgumentException("Expected a material");
                Material material = Material.matchMaterial(parts[next++]);
                if (material == null || material.isAir()) throw new IllegalArgumentException("Invalid material");
                if (dataType == BlockData.class) {
                    if (!material.isBlock()) throw new IllegalArgumentException("Expected a block material");
                    data = material.createBlockData();
                } else {
                    if (!material.isItem()) throw new IllegalArgumentException("Expected an item material");
                    data = new ItemStack(material);
                }
            } else if (dataType != Void.class && dataType != Void.TYPE) {
                throw new IllegalArgumentException("Unsupported particle data type: " + dataType.getSimpleName());
            }
            if (parts.length > next) throw new IllegalArgumentException("Unexpected particle arguments");

            Location location = player.getLocation().add(0, 1, 0);
            if (world) {
                player.getWorld().spawnParticle(particle, location, count, delta[0], delta[1], delta[2], 0, data);
            } else {
                player.spawnParticle(particle, location, count, delta[0], delta[1], delta[2], 0, data);
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Invalid particle action '" + input + "': " + exception.getMessage());
        }
    }

    private static Color color(String input) {
        if (!input.matches("#?[0-9a-fA-F]{6}"))
            throw new IllegalArgumentException("Expected a hex color such as #ff0000");
        return Color.fromRGB(Integer.parseInt(input.replace("#", ""), 16));
    }

    private static float size(String input) {
        float size = Float.parseFloat(input);
        if (!Float.isFinite(size) || size <= 0 || size > 4)
            throw new IllegalArgumentException("Dust size must be greater than 0 and at most 4");
        return size;
    }
}
