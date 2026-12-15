package com.nuke.items;

import com.nuke.recipes.Step;
import com.nuke.recipes.Steps;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Creates and identifies the chain's items. Identification is by PersistentDataContainer only. */
public final class NukeItems {

    private final NamespacedKey key;

    public NukeItems(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "step");
    }

    public ItemStack create(String id, int amount) {
        Step step = Steps.byId(id);
        if (step == null) {
            throw new IllegalArgumentException("Unknown step: " + id);
        }
        Material base = Material.getMaterial(step.base());
        if (base == null || !base.isItem()) {
            base = Material.PAPER; // a renamed material must never break the plugin
        }
        ItemStack stack = new ItemStack(base, amount);
        ItemMeta meta = stack.getItemMeta();

        NamedTextColor color = step.isNuke() ? NamedTextColor.RED
                : step.number() <= 6 ? NamedTextColor.YELLOW
                : step.number() <= 12 ? NamedTextColor.GOLD : NamedTextColor.LIGHT_PURPLE;
        Component title = Component.text(step.name(), color);
        if (step.isNuke()) {
            title = title.decoration(TextDecoration.BOLD, true);
        }
        meta.displayName(title.decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        if (step.isNuke()) {
            lore.add(line("Place it, then light it with flint and steel,", NamedTextColor.GRAY));
            lore.add(line("redstone or fire. Then run.", NamedTextColor.GRAY));
        } else {
            lore.add(line("Nuke chain: step " + step.number() + " of " + Steps.ALL.size(), NamedTextColor.GRAY));
            List<String> usedIn = Steps.usedIn(id);
            if (!usedIn.isEmpty()) {
                lore.add(line("Used in: " + String.join(", ", usedIn), NamedTextColor.DARK_GRAY));
            }
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, step.id());
        stack.setItemMeta(meta);
        return stack;
    }

    /** The chain step id stored in an item, or null when the stack is not one of ours. */
    public String idOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return null;
        }
        String value = stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return value != null && Steps.byId(value) != null ? value : null;
    }

    public boolean isNuke(ItemStack stack) {
        return Steps.NUKE_ID.equals(idOf(stack));
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
