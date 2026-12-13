package com.createcraft.items;

import com.createcraft.conveyor.Conveyor;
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

/** Creates and identifies CreateCraft items. Identification is by PersistentDataContainer only. */
public final class CCItems {

    public enum Type {
        BELT, WRENCH;

        public static Type parse(String s) {
            for (Type t : values()) {
                if (t.name().equalsIgnoreCase(s)) {
                    return t;
                }
            }
            return null;
        }
    }

    private final NamespacedKey key;

    public CCItems(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "item");
    }

    public ItemStack create(Type type, int amount) {
        Material material = type == Type.BELT ? Conveyor.BLOCK_MATERIAL : Material.BLAZE_ROD;
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta meta = stack.getItemMeta();
        if (type == Type.BELT) {
            meta.displayName(name("Conveyor Belt", NamedTextColor.GOLD));
            meta.lore(List.of(
                    name("Place it, then right-click it", NamedTextColor.GRAY),
                    name("while holding an item to put the item on the belt.", NamedTextColor.GRAY)));
        } else {
            meta.displayName(name("Wrench", NamedTextColor.AQUA));
            meta.lore(List.of(
                    name("Right-click a belt: rotate it.", NamedTextColor.GRAY),
                    name("Sneak + right-click: toggle manual mode.", NamedTextColor.GRAY)));
            meta.setMaxStackSize(1);
        }
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.name());
        stack.setItemMeta(meta);
        return stack;
    }

    /** Returns the CreateCraft type of a stack, or null when it is not a CreateCraft item. */
    public Type typeOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        String value = stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return value == null ? null : Type.parse(value);
    }

    public boolean isBelt(ItemStack stack) {
        return typeOf(stack) == Type.BELT;
    }

    public boolean isWrench(ItemStack stack) {
        return typeOf(stack) == Type.WRENCH;
    }

    private static Component name(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
