package com.extendedclip.minimessage.animation;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class AnimationTagsCheck {
    private static String text(Component component) {
        StringBuilder result = new StringBuilder();
        if (component instanceof TextComponent t) result.append(t.content());
        component.children().forEach(child -> result.append(text(child)));
        return result.toString();
    }

    private static Component parse(String input, long frame) {
        return MiniMessage.miniMessage().deserialize(input, AnimationTags.resolver(frame));
    }

    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        String input = "<anim:bouncing:2:bold:#ffffff:#ff0000:#0000ff>Hi <italic>🌟there</italic></anim> outside";
        Component first = parse(input, 0), second = parse(input, 2);
        check(text(first).equals("Hi 🌟there outside"), "closing tag and unicode");
        check(!first.equals(second), "bouncing moves");
        String omitted = "<anim:bouncing:2:#ffffff:#ff0000:#0000ff>Hi</anim>!";
        String explicit = "<anim:bouncing:2:none:#ffffff:#ff0000:#0000ff>Hi</anim>!";
        check(text(parse(omitted, 0)).equals("Hi!"), "optional decoration text");
        check(parse(omitted, 0).equals(parse(explicit, 0)), "omitted equals none");
        check(!parse(omitted, 0).equals(parse(omitted, 1)), "optional decoration moves");
        check(text(parse("<anim:left_to_right:1:white:red:blue>abc</anim>", 0)).equals("abc"), "named colors without decoration");
        for (String mode : new String[]{"left_to_right", "right_to_left", "full_text_cycle"}) {
            String tag = "<animation:" + mode + ":1:italic:yellow:red:blue>abc</animation>!";
            check(text(parse(tag, 0)).equals("abc!"), mode + " text");
            check(!parse(tag, 0).equals(parse(tag, 1)), mode + " moves");
        }
        System.out.println("Animation tag checks passed");
    }
}
