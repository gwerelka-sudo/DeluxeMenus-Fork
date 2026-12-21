package com.extendedclip.minimessage.animation;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.internal.parser.node.ValueNode;
import net.kyori.adventure.text.minimessage.internal.parser.node.TagNode;
import net.kyori.adventure.text.minimessage.tag.Inserting;
import net.kyori.adventure.text.minimessage.tag.Modifying;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tree.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** MiniMessage tags whose colors are sampled at the supplied animation frame. */
public final class AnimationTags {
    private AnimationTags() {}

    public static boolean contains(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("<anim:") || lower.contains("<animation:");
    }

    public static TagResolver resolver(long frame) {
        return TagResolver.resolver(Set.of("anim", "animation"), (args, context) -> create(args, context, frame));
    }

    private static Tag create(ArgumentQueue args, Context context, long frame) {
        String mode = args.popOr("Expected animation mode").lowerValue();
        if (!Set.of("bouncing", "left_to_right", "right_to_left", "full_text_cycle").contains(mode))
            throw context.newException("Unknown animation mode: " + mode, args);
        int width = args.popOr("Expected width").asInt().orElse(0);
        if (width < 1 || width > 1000) throw context.newException("Width must be 1–1000", args);
        TextDecoration decoration = null;
        if (args.hasNext()) {
            String format = args.peek().lowerValue();
            if (Set.of("bold", "italic", "underlined", "underline", "obfuscated", "none").contains(format)) {
                args.pop();
                decoration = switch (format) {
                    case "bold" -> TextDecoration.BOLD;
                    case "italic" -> TextDecoration.ITALIC;
                    case "underlined", "underline" -> TextDecoration.UNDERLINED;
                    case "obfuscated" -> TextDecoration.OBFUSCATED;
                    default -> null;
                };
            }
        }
        TextColor running = color(args.popOr("Expected running color").value(), args, context);
        List<TextColor> colors = new ArrayList<>();
        while (args.hasNext()) colors.add(color(args.pop().value(), args, context));
        if (colors.isEmpty()) throw context.newException("Expected at least one gradient color", args);
        return new Wave(mode, width, decoration, running, colors, frame);
    }

    private static TextColor color(String input, ArgumentQueue args, Context context) {
        String value = input.toLowerCase(Locale.ROOT);
        TextColor color = value.startsWith("#") ? TextColor.fromHexString(value) : NamedTextColor.NAMES.value(value);
        if (color == null && value.matches("[0-9a-f]{6}")) color = TextColor.fromHexString("#" + value);
        if (color == null) throw context.newException("Unknown color: " + input, args);
        return color;
    }

    private static final class Wave implements Modifying {
        private final String mode;
        private final int width;
        private final TextDecoration decoration;
        private final TextColor running;
        private final List<TextColor> colors;
        private final long frame;
        private final TextColor cycleColor;
        private int size;
        private int index;

        private Wave(String mode, int width, TextDecoration decoration, TextColor running,
                     List<TextColor> colors, long frame) {
            this.mode = mode;
            this.width = width;
            this.decoration = decoration;
            this.running = running;
            this.colors = colors;
            this.frame = frame;
            List<TextColor> cycle = new ArrayList<>(colors.size() + 1);
            cycle.add(running);
            cycle.addAll(colors);
            int step = Math.floorMod(Math.floorDiv(frame, 20), cycle.size());
            this.cycleColor = mix(cycle.get(step), cycle.get((step + 1) % cycle.size()), Math.floorMod(frame, 20) / 20.0);
        }

        @Override public void visit(Node node, int depth) {
            if (node instanceof ValueNode value) size += value.value().codePointCount(0, value.value().length());
            else if (node instanceof TagNode tag && tag.tag() instanceof Inserting inserting)
                size += length(inserting.value());
        }

        private int length(Component component) {
            int count = component instanceof TextComponent text
                    ? text.content().codePointCount(0, text.content().length()) : 0;
            for (Component child : component.children()) count += length(child);
            return count;
        }

        @Override public Component apply(Component current, int depth) {
            if (!(current instanceof TextComponent text) || text.content().isEmpty())
                return current.children(List.of());
            Component result = Component.empty();
            var points = text.content().codePoints().iterator();
            while (points.hasNext()) {
                int point = points.nextInt();
                double center = center();
                double distance = Math.abs(index - center);
                TextColor shade;
                boolean accent;
                if (mode.equals("full_text_cycle")) {
                    shade = cycleColor;
                    accent = true;
                } else {
                    TextColor base = gradient(size <= 1 ? 0 : (double) index / (size - 1));
                    double weight = Math.max(0, 1 - distance / width);
                    shade = mix(base, running, weight);
                    accent = distance < 0.5;
                }
                Component character = Component.text(new String(Character.toChars(point)), text.style().color(shade));
                if (accent && decoration != null) character = character.decorate(decoration);
                result = result.append(character);
                index++;
            }
            return result;
        }

        private double center() {
            if (size <= 1) return 0;
            if (mode.equals("bouncing")) {
                long period = 2L * (size - 1);
                long position = Math.floorMod(frame, period);
                return position < size ? position : period - position;
            }
            long period = (long) size + 2L * (width - 1);
            double position = Math.floorMod(frame, period) - (width - 1);
            return mode.equals("right_to_left") ? size - 1 - position : position;
        }

        private TextColor gradient(double position) {
            if (colors.size() == 1) return colors.get(0);
            double scaled = Math.max(0, Math.min(1, position)) * (colors.size() - 1);
            int left = Math.min((int) scaled, colors.size() - 2);
            return mix(colors.get(left), colors.get(left + 1), scaled - left);
        }

        private static TextColor mix(TextColor a, TextColor b, double t) {
            return TextColor.color((int) Math.round(a.red() + (b.red() - a.red()) * t),
                    (int) Math.round(a.green() + (b.green() - a.green()) * t),
                    (int) Math.round(a.blue() + (b.blue() - a.blue()) * t));
        }
    }
}
