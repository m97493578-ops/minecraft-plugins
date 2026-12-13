package com.schematicannon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Creates and identifies the Schematicannon and Blueprint items (PersistentDataContainer based). */
public final class Items {

    private final NamespacedKey cannonKey;
    private final NamespacedKey blueprintKey;

    public Items(Plugin plugin) {
        this.cannonKey = new NamespacedKey(plugin, "cannon");
        this.blueprintKey = new NamespacedKey(plugin, "blueprint");
    }

    public ItemStack cannon() {
        ItemStack stack = new ItemStack(Material.DISPENSER);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("Schematicannon", NamedTextColor.GOLD, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                line("Place it and stock it with Gunpowder and blocks.", NamedTextColor.GRAY),
                line("Right-click it holding a Blueprint to start or pause.", NamedTextColor.GRAY),
                line("Chests next to it (below, N, S, E, W) are used as supply.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(cannonKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack blueprint(String schematicName) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("Blueprint: " + schematicName, NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(line("Right-click a Dispenser with this to fire it.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(blueprintKey, PersistentDataType.STRING, schematicName);
        stack.setItemMeta(meta);
        return stack;
    }

    /** The schematic name stored in a Blueprint, or null when the stack is not a Blueprint. */
    public String blueprintName(ItemStack stack) {
        if (stack == null || stack.getType() != Material.PAPER || !stack.hasItemMeta()) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(blueprintKey, PersistentDataType.STRING);
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
