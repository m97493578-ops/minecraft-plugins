package com.createcraft.recipes;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.config.CCConfig;
import com.createcraft.items.CCItems;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Registers CreateCraft's crafting recipes.
 *
 * <pre>
 *  Andesite Alloy (x4)     Conveyor Belt (x6)     Wrench
 *   andesite  nugget        alloy alloy alloy      alloy  alloy
 *   nugget    andesite                              -      stick
 *                                                  -      stick
 * </pre>
 *
 * The belt and wrench recipes only accept the real Andesite Alloy item (matched exactly, including its
 * PersistentDataContainer tag), never a plain look-alike.
 */
public final class RecipeManager {

    private final CreateCraftPlugin plugin;
    private final CCItems items;
    private final Set<NamespacedKey> keys = new LinkedHashSet<>();

    public RecipeManager(CreateCraftPlugin plugin, CCItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    /** The keys of every recipe currently registered by CreateCraft. */
    public Set<NamespacedKey> keys() {
        return keys;
    }

    public boolean isOurs(Recipe recipe) {
        return recipe instanceof Keyed keyed && keys.contains(keyed.getKey());
    }

    /** (Re)registers all recipes according to the current config. Safe to call repeatedly. */
    public void register() {
        unregister();
        CCConfig cfg = plugin.cfg();
        if (cfg == null || !cfg.recipesEnabled()) {
            return;
        }
        RecipeChoice alloy = new RecipeChoice.ExactChoice(items.create(CCItems.Type.ALLOY, 1));

        // Andesite Alloy: a 2x2 of andesite and iron nuggets (the mirrored layout works too)
        ShapedRecipe alloyRecipe = new ShapedRecipe(key("andesite_alloy"),
                items.create(CCItems.Type.ALLOY, cfg.alloyAmount()));
        alloyRecipe.shape("AN", "NA");
        alloyRecipe.setIngredient('A', Material.ANDESITE);
        alloyRecipe.setIngredient('N', Material.IRON_NUGGET);
        add(alloyRecipe);

        // Conveyor Belt: needs Andesite Alloy only (cheap, no ocean or furnace items needed)
        ShapedRecipe beltRecipe = new ShapedRecipe(key("conveyor_belt"),
                items.create(CCItems.Type.BELT, cfg.beltAmount()));
        beltRecipe.shape("AAA");
        beltRecipe.setIngredient('A', alloy);
        add(beltRecipe);

        // Wrench: needs Andesite Alloy
        ShapedRecipe wrenchRecipe = new ShapedRecipe(key("wrench"), items.create(CCItems.Type.WRENCH, 1));
        wrenchRecipe.shape("AA", " S", " S");
        wrenchRecipe.setIngredient('A', alloy);
        wrenchRecipe.setIngredient('S', Material.STICK);
        add(wrenchRecipe);

        // Funnel: five Andesite Alloy in a hopper shape
        ShapedRecipe funnelRecipe = new ShapedRecipe(key("funnel"), items.create(CCItems.Type.FUNNEL, 1));
        funnelRecipe.shape("A A", "A A", " A ");
        funnelRecipe.setIngredient('A', alloy);
        add(funnelRecipe);

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.discoverRecipes(keys); // show them in the recipe book
        }
        plugin.debug("Registered " + keys.size() + " recipes");
    }

    /** Removes every recipe this plugin registered. */
    public void unregister() {
        for (NamespacedKey key : keys) {
            Bukkit.removeRecipe(key);
        }
        keys.clear();
    }

    private NamespacedKey key(String path) {
        return new NamespacedKey(plugin, path);
    }

    private void add(ShapedRecipe recipe) {
        if (Bukkit.addRecipe(recipe)) {
            keys.add(recipe.getKey());
        } else {
            plugin.getLogger().warning("Could not register recipe " + recipe.getKey());
        }
    }
}
