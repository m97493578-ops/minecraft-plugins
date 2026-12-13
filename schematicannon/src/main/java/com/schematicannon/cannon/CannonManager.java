package com.schematicannon.cannon;

import com.schematicannon.Fmt;
import com.schematicannon.SchematicannonPlugin;
import com.schematicannon.schematic.LoadedSchematic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs the cannons. Each firing cannon has one repeating task (one block per run, every 4 ticks by default
 * = 5 blocks per second), so the server stays at a steady 20 TPS.
 */
public final class CannonManager {

    private final SchematicannonPlugin plugin;
    private final Map<CannonKey, CannonJob> jobs = new HashMap<>();
    private final Set<CannonKey> loading = new HashSet<>();

    public CannonManager(SchematicannonPlugin plugin) {
        this.plugin = plugin;
    }

    /** True while a cannon has a job (firing or paused). Used to stop redstone from spitting out its supplies. */
    public boolean hasJob(Block dispenser) {
        return jobs.containsKey(CannonKey.of(dispenser));
    }

    /** Right-click with a Blueprint: start, pause or resume this Dispenser's cannon. */
    public void toggle(Player player, Block dispenser, String blueprintName) {
        CannonKey key = CannonKey.of(dispenser);
        CannonJob job = jobs.get(key);

        if (job != null && job.schemName.equals(blueprintName)) {
            job.owner = player.getUniqueId();
            if (job.running()) {
                pause(job, Component.text("Schematicannon paused (" + job.placed + " blocks placed). "
                        + "Right-click with the Blueprint to resume.", NamedTextColor.YELLOW));
            } else {
                startTask(job);
                player.sendActionBar(Component.text("Schematicannon firing: block " + job.index + " / "
                        + job.schem.size(), NamedTextColor.GREEN));
            }
            return;
        }
        if (job != null) { // a different Blueprint: restart with the new schematic
            cancelTask(job);
            jobs.remove(key);
        }
        if (loading.contains(key)) {
            return;
        }
        if (jobs.size() >= plugin.settings().maxActiveCannons()) {
            player.sendActionBar(Component.text("Too many cannons are firing right now (limit "
                    + plugin.settings().maxActiveCannons() + ").", NamedTextColor.RED));
            return;
        }

        loading.add(key);
        player.sendActionBar(Component.text("Loading blueprint...", NamedTextColor.GRAY));
        plugin.schematics().load(blueprintName, result -> {
            loading.remove(key);
            if (!result.ok()) {
                player.sendActionBar(Component.text(result.error(), NamedTextColor.RED));
                return;
            }
            Block block = key.block();
            if (block == null || block.getType() != Material.DISPENSER || jobs.containsKey(key)) {
                return;
            }
            CannonJob created = new CannonJob(key, blueprintName, result.schematic(), player.getUniqueId(),
                    key.x() + plugin.settings().offsetX(),
                    key.y() + plugin.settings().offsetY(),
                    key.z() + plugin.settings().offsetZ());
            jobs.put(key, created);
            startTask(created);
            player.sendActionBar(Component.text("Schematicannon firing: " + created.schem.size()
                    + " blocks to place.", NamedTextColor.GREEN));
        });
    }

    /** Stops every cannon. Called when the plugin is disabled. */
    public void shutdown() {
        for (CannonJob job : jobs.values()) {
            cancelTask(job);
        }
        jobs.clear();
        loading.clear();
    }

    // ------------------------------------------------------------------ task control

    private void startTask(CannonJob job) {
        job.task = new BukkitRunnable() {
            @Override
            public void run() {
                tick(job);
            }
        }.runTaskTimer(plugin, 1L, plugin.settings().ticksPerBlock());
    }

    private void cancelTask(CannonJob job) {
        if (job.task != null) {
            job.task.cancel();
            job.task = null;
        }
    }

    private void pause(CannonJob job, Component message) {
        cancelTask(job);
        notifyOwner(job, message);
    }

    private void abort(CannonJob job, Component message) {
        cancelTask(job);
        jobs.remove(job.key);
        if (message != null) {
            notifyOwner(job, message);
        }
    }

    private void notifyOwner(CannonJob job, Component message) {
        Player owner = Bukkit.getPlayer(job.owner);
        if (owner != null) {
            owner.sendActionBar(message);
        }
    }

    // ------------------------------------------------------------------ the firing step

    private void tick(CannonJob job) {
        try {
            step(job);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Schematicannon error at " + job.key + ": " + ex);
            pause(job, Component.text("Schematicannon stopped: internal error (see console).", NamedTextColor.RED));
        }
    }

    private void step(CannonJob job) {
        World world = Bukkit.getWorld(job.key.world());
        if (world == null) {
            abort(job, null);
            return;
        }
        if (!world.isChunkLoaded(job.key.x() >> 4, job.key.z() >> 4)) {
            pause(job, Component.text("Schematicannon paused: its chunk is not loaded.", NamedTextColor.YELLOW));
            return;
        }
        Block dispenser = world.getBlockAt(job.key.x(), job.key.y(), job.key.z());
        if (dispenser.getType() != Material.DISPENSER) {
            abort(job, Component.text("The Dispenser was removed - Schematicannon stopped.", NamedTextColor.RED));
            return;
        }

        LoadedSchematic schem = job.schem;
        int maxSkip = plugin.settings().maxSkipPerTick();
        int looked = 0;
        Block target = null;

        // Find the next block that still has to be placed (bottom to top), skipping those that already match.
        while (job.index < schem.size()) {
            int i = job.index;
            int px = job.baseX + schem.x(i);
            int py = job.baseY + schem.y(i);
            int pz = job.baseZ + schem.z(i);

            if (py < world.getMinHeight() || py >= world.getMaxHeight() || isCannonSpace(job, px, py, pz)) {
                job.index++;
            } else {
                if (!world.isChunkLoaded(px >> 4, pz >> 4)) {
                    pause(job, Component.text("Schematicannon paused: the build area is not loaded. "
                            + "Move closer and right-click again.", NamedTextColor.YELLOW));
                    return;
                }
                Block block = world.getBlockAt(px, py, pz);
                if (block.getBlockData().equals(schem.data(i))) {
                    job.index++; // already correct: skip
                } else {
                    target = block;
                    break;
                }
            }
            if (++looked >= maxSkip) {
                return; // keep the tick cheap; carry on next run
            }
        }

        if (target == null) {
            finish(job, world, dispenser);
            return;
        }

        int i = job.index;
        BlockData data = schem.data(i);
        Material item = schem.item(i);
        int qty = schem.quantity(i);
        List<Inventory> supply = Supply.inventories(dispenser);

        // 1) the building material (from the Dispenser or any adjacent container)
        if (qty > 0) {
            int have = Supply.count(supply, item);
            if (have < qty) {
                pause(job, Component.text("Schematicannon paused: out of " + Fmt.pretty(item)
                        + " (need " + qty + ", have " + have + "). Restock and right-click again.", NamedTextColor.RED));
                return;
            }
        }
        // 2) Gunpowder, only from the Dispenser itself
        if (job.fuelLeft <= 0) {
            Inventory own = Supply.dispenserInventory(dispenser);
            if (own == null || !Supply.remove(List.of(own), Material.GUNPOWDER, 1)) {
                pause(job, Component.text("Schematicannon paused: out of Gunpowder in the Dispenser. "
                        + "Restock and right-click again.", NamedTextColor.RED));
                return;
            }
            job.fuelLeft = plugin.settings().blocksPerGunpowder();
        }

        // 3) pay, place (exact BlockData, no physics), and show it
        if (qty > 0) {
            Supply.remove(supply, item, qty);
        }
        target.setBlockData(data, false);
        job.fuelLeft--;
        job.placed++;
        job.index++;

        Location above = new Location(world, job.key.x() + 0.5, job.key.y() + 1.1, job.key.z() + 0.5);
        world.spawnParticle(Particle.CLOUD, above, 6, 0.15, 0.1, 0.15, 0.01);
        Location at = target.getLocation().add(0.5, 0.5, 0.5);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.15f, 2.0f);
        world.playSound(at, Sound.BLOCK_STONE_PLACE, 0.8f, 1.0f);

        if (job.placed % 25 == 0) {
            int total = schem.size();
            notifyOwner(job, Component.text("Schematicannon: " + job.index + " / " + total + " ("
                    + (job.index * 100L / Math.max(1, total)) + "%)", NamedTextColor.GREEN));
        }
    }

    /** Never build over the cannon itself or the supply containers next to it. */
    private static boolean isCannonSpace(CannonJob job, int x, int y, int z) {
        int cx = job.key.x();
        int cy = job.key.y();
        int cz = job.key.z();
        if (y == cy) {
            if (x == cx && z == cz) {
                return true;
            }
            if (x == cx && (z == cz - 1 || z == cz + 1)) {
                return true;
            }
            if (z == cz && (x == cx - 1 || x == cx + 1)) {
                return true;
            }
        }
        return x == cx && z == cz && y == cy - 1;
    }

    private void finish(CannonJob job, World world, Block dispenser) {
        cancelTask(job);
        jobs.remove(job.key);
        notifyOwner(job, Component.text("Schematicannon finished: " + job.placed + " blocks placed.",
                NamedTextColor.GREEN));
        world.playSound(dispenser.getLocation().add(0.5, 0.5, 0.5), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.0f);
    }
}
