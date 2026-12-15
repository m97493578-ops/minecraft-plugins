package com.nuke.listeners;

import com.nuke.items.NukeItems;
import com.nuke.recipes.RecipeManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/** Recipe book discovery, and a guard that keeps the chain's items out of vanilla recipes. */
public final class CraftGuardListener implements Listener {

    private final RecipeManager recipes;
    private final NukeItems items;

    public CraftGuardListener(RecipeManager recipes, NukeItems items) {
        this.recipes = recipes;
        this.items = items;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipes(recipes.keys());
    }

    /**
     * The chain's items are built on vanilla items (brick, TNT, copper ingot...). Without this guard they could be
     * used as those items in vanilla recipes. Any craft containing one is blocked unless it is one of ours.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        Recipe recipe = event.getRecipe();
        if (recipe == null || recipes.isOurs(recipe)) {
            return;
        }
        for (ItemStack stack : event.getInventory().getMatrix()) {
            if (items.idOf(stack) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
