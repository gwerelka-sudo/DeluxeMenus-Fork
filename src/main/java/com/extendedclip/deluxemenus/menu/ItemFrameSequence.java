package com.extendedclip.deluxemenus.menu;

import java.util.List;

public record ItemFrameSequence(int ticks, Mode mode, List<MenuItem> items) {
    public ItemFrameSequence {
        ticks = Math.max(1, ticks);
        items = List.copyOf(items);
    }

    public enum Mode { FORWARD, PING_PONG, RANDOM }
}
