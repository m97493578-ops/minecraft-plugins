package com.createcraft.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Small helper for consistently styled chat messages. */
public final class Msg {

    private static final Component PREFIX = Component.text("[CreateCraft] ", NamedTextColor.GOLD);

    private Msg() {
    }

    public static Component info(String text) {
        return PREFIX.append(Component.text(text, NamedTextColor.GRAY));
    }

    public static Component ok(String text) {
        return PREFIX.append(Component.text(text, NamedTextColor.GREEN));
    }

    public static Component err(String text) {
        return PREFIX.append(Component.text(text, NamedTextColor.RED));
    }

    public static Component plain(String text, NamedTextColor color) {
        return Component.text(text, color);
    }
}
