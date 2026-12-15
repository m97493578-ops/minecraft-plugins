package com.nuke.nuke;

import com.nuke.NukeConfig;
import com.nuke.NukePlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The crater. Removes the sphere ring by ring, from the centre outward, a limited number of block positions per
 * tick, so a huge blast grows like a fireball instead of freezing the server for one long tick.
 * Chunks that are not loaded are skipped, never force-loaded. Unbreakable blocks (bedrock...) are left alone.
 */
final class BlastTask extends BukkitRunnable {

    private final NukePlugin plugin;
    private final World world;
    private final Location center;
    private final int cx;
    private final int cy;
    private final int cz;
    private final int[][] shells;
    private final boolean breakBlocks;
    private final int budgetPerTick;
    private final Runnable onDone;

    private int ring;
    private int pos;
    private int ticks;
    private int lastChunkX = Integer.MIN_VALUE;
    private int lastChunkZ = Integer.MIN_VALUE;
    private boolean lastChunkLoaded;

    BlastTask(NukePlugin plugin, NukeConfig cfg, Location center, int[][] shells, Runnable onDone) {
        this.plugin = plugin;
        this.world = center.getWorld();
        this.center = center;
        this.cx = center.getBlockX();
        this.cy = center.getBlockY();
        this.cz = center.getBlockZ();
        this.shells = shells;
        this.breakBlocks = cfg.breakBlocks();
        this.budgetPerTick = cfg.blocksPerTick();
        this.onDone = onDone;
    }

    @Override
    public void run() {
        try {
            step();
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Blast error, stopping it: " + ex);
            finish();
        }
    }

    private void step() {
        ticks++;
        effects();

        int budget = budgetPerTick;
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight();
        while (budget > 0 && ring < shells.length) {
            int[] current = shells[ring];
            while (budget > 0 && pos < current.length) {
                int packed = current[pos++];
                budget--;
                if (!breakBlocks) {
                    continue;
                }
                int x = cx + Shells.dx(packed);
                int y = cy + Shells.dy(packed);
                int z = cz + Shells.dz(packed);
                if (y < minY || y >= maxY || !chunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                Material type = world.getType(x, y, z);
                if (type.isAir() || type.getHardness() < 0) {
                    continue; // nothing to remove, or unbreakable (bedrock, barrier, portal frames...)
                }
                world.getBlockAt(x, y, z).setType(Material.AIR, false);
            }
            if (pos >= current.length) {
                ring++;
                pos = 0;
            }
        }
        if (ring >= shells.length) {
            finish();
        }
    }

    private boolean chunkLoaded(int chunkX, int chunkZ) {
        if (chunkX != lastChunkX || chunkZ != lastChunkZ) {
            lastChunkX = chunkX;
            lastChunkZ = chunkZ;
            lastChunkLoaded = world.isChunkLoaded(chunkX, chunkZ);
        }
        return lastChunkLoaded;
    }

    /** Rolling fireball particles and rumbling, following the crater's current radius. */
    private void effects() {
        try {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double radius = Math.max(2, Math.min(ring, shells.length - 1)) * 0.7;
            for (int i = 0; i < 3; i++) {
                double x = center.getX() + (rnd.nextDouble() * 2 - 1) * radius;
                double y = center.getY() + rnd.nextDouble() * radius * 0.8;
                double z = center.getZ() + (rnd.nextDouble() * 2 - 1) * radius;
                world.spawnParticle(Particle.EXPLOSION_EMITTER, x, y, z, 1);
            }
            if (ticks % 3 == 0) {
                world.spawnParticle(Particle.CLOUD, center.getX(), center.getY() + radius * 0.6, center.getZ(),
                        20, radius * 0.3, radius * 0.3, radius * 0.3, 0.05);
            }
            if (ticks % 4 == 1) {
                world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 6.0f, 0.5f);
            }
        } catch (RuntimeException ex) {
            plugin.debug("Blast effect skipped: " + ex);
        }
    }

    private void finish() {
        cancel();
        onDone.run();
    }
}
