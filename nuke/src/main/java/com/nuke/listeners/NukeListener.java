package com.nuke.listeners;

import com.nuke.items.NukeItems;
import com.nuke.nuke.NukeManager;
import com.nuke.nuke.NukeRegistry;
import com.nuke.recipes.Steps;
import com.nuke.util.Msg;
import com.nuke.world.BlockKey;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/** Placing, lighting, breaking and persisting Nukes. */
public final class NukeListener implements Listener {

    private final NukeRegistry registry;
    private final NukeManager manager;
    private final NukeItems items;

    public NukeListener(NukeRegistry registry, NukeManager manager, NukeItems items) {
        this.registry = registry;
        this.manager = manager;
        this.items = items;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        registry.loadChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        registry.unloadChunk(event.getChunk());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlacePermission(BlockPlaceEvent event) {
        if (items.isNuke(event.getItemInHand()) && !event.getPlayer().hasPermission("nuke.use")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Msg.err("You are not allowed to place a Nuke."));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!items.isNuke(event.getItemInHand())) {
            return;
        }
        registry.register(event.getBlockPlaced());
        event.getPlayer().sendMessage(Msg.info("Nuke placed. Light it with flint and steel, redstone or fire - "
                + "then run."));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        BlockKey key = BlockKey.of(block);
        if (!registry.isNuke(key)) {
            return;
        }
        registry.unregister(key);
        event.setDropItems(false); // no plain TNT: drop the real Nuke instead
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5),
                    items.create(Steps.NUKE_ID, 1));
        }
    }

    /**
     * Every way of lighting TNT (flint and steel, fire, redstone, an explosion, a burning arrow) ends up here.
     * For a Nuke the vanilla ignition is cancelled and the Nuke's own countdown starts instead.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTntPrime(TNTPrimeEvent event) {
        Block block = event.getBlock();
        if (!registry.isNuke(BlockKey.of(block))) {
            return;
        }
        event.setCancelled(true);
        Player igniter = playerBehind(event.getPrimingEntity());
        if (igniter != null && !igniter.hasPermission("nuke.use")) {
            igniter.sendMessage(Msg.err("You are not allowed to light a Nuke."));
            return;
        }
        manager.arm(block, igniter);
    }

    /** Backup: an armed Nuke's primed TNT must never produce a normal vanilla explosion. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        if (manager.isArmedEntity(event.getEntity())) {
            event.setCancelled(true);
            event.getEntity().remove();
        }
    }

    /** Nukes cannot be pushed by pistons (that would desync the registry). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (registry.isNuke(BlockKey.of(b))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (registry.isNuke(BlockKey.of(b))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private static Player playerBehind(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
