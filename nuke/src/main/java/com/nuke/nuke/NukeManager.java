package com.nuke.nuke;

import com.nuke.NukeConfig;
import com.nuke.NukePlugin;
import com.nuke.items.NukeItems;
import com.nuke.recipes.Steps;
import com.nuke.util.Msg;
import com.nuke.world.BlockKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Arms Nukes and runs them: countdown with warnings, then the blast. At most {@code max-active-nukes} Nukes are
 * counting down or exploding at once.
 */
public final class NukeManager {

    private final NukePlugin plugin;
    private final NukeRegistry registry;
    private final NukeItems items;
    private final NamespacedKey armedKey;
    private final Set<Countdown> countdowns = new HashSet<>();
    private final Set<BlastTask> blasts = new HashSet<>();

    public NukeManager(NukePlugin plugin, NukeRegistry registry, NukeItems items) {
        this.plugin = plugin;
        this.registry = registry;
        this.items = items;
        this.armedKey = new NamespacedKey(plugin, "armed_nuke");
    }

    public int active() {
        return countdowns.size() + blasts.size();
    }

    /** True for the primed-TNT entity that stands in for a Nuke during its countdown. */
    public boolean isArmedEntity(Entity entity) {
        return entity instanceof TNTPrimed
                && entity.getPersistentDataContainer().has(armedKey, PersistentDataType.BYTE);
    }

    /** Turns the Nuke block into a counting-down primed TNT. Returns false when the active limit is reached. */
    public boolean arm(Block block, Player igniter) {
        NukeConfig cfg = plugin.cfg();
        if (active() >= cfg.maxActive()) {
            if (igniter != null) {
                igniter.sendMessage(Msg.err("Too many Nukes are active right now (limit " + cfg.maxActive() + ")."));
            }
            return false;
        }
        registry.unregister(BlockKey.of(block));
        World world = block.getWorld();
        Location at = block.getLocation().add(0.5, 0.0, 0.5);
        block.setType(Material.AIR, false);

        // The vanilla fuse is only a backup; the Countdown below decides when the blast starts.
        int backupFuse = cfg.fuseTicks() + 200;
        TNTPrimed tnt = world.spawn(at, TNTPrimed.class, t -> {
            t.setFuseTicks(backupFuse);
            t.getPersistentDataContainer().set(armedKey, PersistentDataType.BYTE, (byte) 1);
        });

        Countdown countdown = new Countdown(world, at, tnt, cfg.fuseSeconds(), igniter == null ? null : igniter.getUniqueId());
        countdowns.add(countdown);
        countdown.runTaskTimer(plugin, 20L, 20L);

        // Work out the crater's geometry now, off the main thread, so the blast starts without any delay.
        int radius = cfg.radius();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> Shells.get(radius));

        announce(world, at, cfg, Component.text("NUKE ARMED", NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("Detonation in " + cfg.fuseSeconds() + " seconds - RUN!", NamedTextColor.YELLOW));
        plugin.getLogger().info("Nuke armed at " + world.getName() + " " + at.getBlockX() + " " + at.getBlockY()
                + " " + at.getBlockZ() + (igniter == null ? "" : " by " + igniter.getName()));
        return true;
    }

    /** Stops everything. Counting-down Nukes are returned as items, so nothing is lost on a reload or restart. */
    public void shutdown() {
        for (Countdown c : new HashSet<>(countdowns)) {
            c.cancelQuietly();
            if (c.tnt.isValid()) {
                c.tnt.remove();
                c.world.dropItemNaturally(c.origin, items.create(Steps.NUKE_ID, 1));
            }
        }
        countdowns.clear();
        for (BlastTask b : new HashSet<>(blasts)) {
            b.cancel();
        }
        blasts.clear();
    }

    // ------------------------------------------------------------------ countdown

    private final class Countdown extends BukkitRunnable {
        final World world;
        final Location origin;
        final TNTPrimed tnt;
        final UUID igniter;
        int remaining;
        boolean scheduled = true;

        Countdown(World world, Location origin, TNTPrimed tnt, int seconds, UUID igniter) {
            this.world = world;
            this.origin = origin;
            this.tnt = tnt;
            this.remaining = seconds;
            this.igniter = igniter;
        }

        @Override
        public void run() {
            remaining--;
            if (!tnt.isValid()) {
                fizzle(this);
                return;
            }
            if (remaining <= 0) {
                detonate(this);
                return;
            }
            Component bar = Component.text("\u2622 Detonation in " + remaining + "s", NamedTextColor.RED);
            float pitch = remaining <= 5 ? 2.0f : 1.0f;
            for (Player p : nearby(world, tnt.getLocation(), plugin.cfg().warnRadius())) {
                p.sendActionBar(bar);
                if (remaining <= 10) {
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, pitch);
                }
            }
        }

        void cancelQuietly() {
            if (scheduled) {
                scheduled = false;
                cancel();
            }
        }
    }

    private void fizzle(Countdown c) {
        countdowns.remove(c);
        c.cancelQuietly();
        Player p = c.igniter == null ? null : Bukkit.getPlayer(c.igniter);
        if (p != null) {
            p.sendMessage(Msg.info("The Nuke was disarmed (its primed TNT disappeared)."));
        }
    }

    private void detonate(Countdown c) {
        countdowns.remove(c);
        c.cancelQuietly();
        NukeConfig cfg = plugin.cfg();
        Location center = c.tnt.getLocation(); // a Nuke pushed by water explodes where it ended up
        c.tnt.remove();
        World world = center.getWorld();

        announce(world, center, cfg, Component.text("DETONATION", NamedTextColor.DARK_RED, TextDecoration.BOLD),
                Component.empty());
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 16.0f, 0.5f);
        world.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 16.0f, 0.5f);
        if (cfg.damageEntities()) {
            damageEntities(world, center, cfg);
        }

        // The blast removes itself from the active set when it finishes.
        BlastTask[] holder = new BlastTask[1];
        holder[0] = new BlastTask(plugin, cfg, center, Shells.get(cfg.radius()), () -> blasts.remove(holder[0]));
        blasts.add(holder[0]);
        holder[0].runTaskTimer(plugin, 1L, 1L);
    }

    // ------------------------------------------------------------------ helpers

    private void announce(World world, Location at, NukeConfig cfg, Component title, Component subtitle) {
        for (Player p : nearby(world, at, cfg.warnRadius())) {
            p.showTitle(Title.title(title, subtitle));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 0.6f);
        }
    }

    private static Iterable<Player> nearby(World world, Location at, int radius) {
        Set<Player> out = new HashSet<>();
        double r2 = (double) radius * radius;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(at) <= r2) {
                out.add(p);
            }
        }
        return out;
    }

    /** Hurts and flings living entities inside 1.5x the radius; the effect fades with distance. */
    private void damageEntities(World world, Location center, NukeConfig cfg) {
        double reach = cfg.radius() * 1.5;
        for (Entity entity : world.getNearbyEntities(center, reach, reach, reach)) {
            if (!(entity instanceof LivingEntity living)) {
                continue;
            }
            double distance = living.getLocation().distance(center);
            if (distance > reach) {
                continue;
            }
            double falloff = 1.0 - distance / reach;
            living.damage(Math.max(1.0, cfg.maxDamage() * falloff));
            Vector away = living.getLocation().toVector().subtract(center.toVector());
            if (away.lengthSquared() > 0.0001) {
                living.setVelocity(away.normalize().multiply(2.0 * falloff).setY(0.4 + 0.8 * falloff));
            }
        }
    }
}
