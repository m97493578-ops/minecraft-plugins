package com.createcraft.listeners;

import com.createcraft.items.CCItems;
import com.createcraft.recipes.RecipeManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/** Recipe book discovery, and a guard that keeps CreateCraft items out of vanilla recipes. */
public final class RecipeListener implements Listener {

    private final RecipeManager recipes;
    private final CCItems items;

    public RecipeListener(RecipeManager recipes, CCItems items) {
        this.recipes = recipes;
        this.items = items;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipes(recipes.keys());
    }

    /**
     * Andesite Alloy is built on a vanilla base item, so without this guard it could be used as that item
     * in vanilla recipes. Any craft that contains a CreateCraft item is blocked unless it is one of our recipes.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        Recipe recipe = event.getRecipe();
        if (recipe == null || recipes.isOurs(recipe)) {
            return;
        }
        for (ItemStack stack : event.getInventory().getMatrix()) {
            if (items.typeOf(stack) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
