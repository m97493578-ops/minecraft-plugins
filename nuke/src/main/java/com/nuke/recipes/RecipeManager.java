package com.nuke.recipes;

import com.nuke.NukePlugin;
import com.nuke.items.NukeItems;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Registers the 19 crafting recipes. Ingredients that are chain items are matched exactly (including their
 * PersistentDataContainer tag), so a plain look-alike never works.
 */
public final class RecipeManager {

    private final NukePlugin plugin;
    private final NukeItems items;
    private final Set<NamespacedKey> keys = new LinkedHashSet<>();

    public RecipeManager(NukePlugin plugin, NukeItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    public Set<NamespacedKey> keys() {
        return keys;
    }

    public boolean isOurs(Recipe recipe) {
        return recipe instanceof Keyed keyed && keys.contains(keyed.getKey());
    }

    /** (Re)registers every recipe according to the current config. Safe to call repeatedly. */
    public void register() {
        unregister();
        if (plugin.cfg() == null || !plugin.cfg().recipesEnabled()) {
            return;
        }
        for (Step step : Steps.ALL) {
            ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(plugin, "step_" + step.id()),
                    items.create(step.id(), step.output()));
            recipe.shape(step.shape().toArray(new String[0]));
            boolean ok = true;
            for (Map.Entry<Character, String> e : step.legend().entrySet()) {
                String spec = e.getValue();
                if (spec.startsWith("@")) {
                    recipe.setIngredient(e.getKey(), new RecipeChoice.ExactChoice(items.create(spec.substring(1), 1)));
                } else {
                    Material material = Material.getMaterial(spec);
                    if (material == null || !material.isItem()) {
                        plugin.getLogger().warning("Step " + step.number() + " (" + step.name()
                                + ") skipped: unknown material " + spec);
                        ok = false;
                        break;
                    }
                    recipe.setIngredient(e.getKey(), material);
                }
            }
            if (!ok) {
                continue;
            }
            if (Bukkit.addRecipe(recipe)) {
                keys.add(recipe.getKey());
            } else {
                plugin.getLogger().warning("Could not register recipe " + recipe.getKey());
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.discoverRecipes(keys);
        }
        plugin.debug("Registered " + keys.size() + " of " + Steps.ALL.size() + " recipes");
    }

    public void unregister() {
        for (NamespacedKey key : keys) {
            Bukkit.removeRecipe(key);
        }
        keys.clear();
    }
}
