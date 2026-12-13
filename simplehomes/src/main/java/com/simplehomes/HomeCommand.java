package com.simplehomes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /home, /home set [name], /home delete [name], /home list, /home help, and /homes. */
public final class HomeCommand implements CommandExecutor, TabCompleter {

    private final SimpleHomesPlugin plugin;
    private final HomeStorage storage;

    public HomeCommand(SimpleHomesPlugin plugin, HomeStorage storage) {
        this.plugin = plugin;
        this.storage = storage;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(err("Only players can use homes."));
            return true;
        }
        if (!player.hasPermission("simplehomes.use")) {
            player.sendMessage(err("You do not have permission to use homes."));
            return true;
        }
        if (label.equalsIgnoreCase("homes")) {
            list(player);
            return true;
        }
        if (args.length == 0) {
            Map<String, Home> homes = storage.homes(player.getUniqueId());
            // No name given: use "home"; if that doesn't exist but there is exactly one home, use that one.
            if (!homes.containsKey(HomeNames.DEFAULT) && homes.size() == 1) {
                teleport(player, homes.keySet().iterator().next());
            } else {
                teleport(player, HomeNames.DEFAULT);
            }
            return true;
        }
        String first = args[0].toLowerCase(Locale.ROOT);
        switch (first) {
            case "set" -> set(player, args.length > 1 ? args[1] : HomeNames.DEFAULT);
            case "delete", "del", "remove" -> delete(player, args.length > 1 ? args[1] : HomeNames.DEFAULT);
            case "list" -> list(player);
            case "help" -> help(player, label);
            default -> teleport(player, first);
        }
        return true;
    }

    private void set(Player player, String rawName) {
        String name = HomeNames.normalize(rawName);
        if (name == null) {
            player.sendMessage(err("Invalid home name. Use 1-" + HomeNames.MAX_LENGTH
                    + " letters, numbers, - or _ (not set/delete/list/help)."));
            return;
        }
        UUID id = player.getUniqueId();
        Map<String, Home> homes = storage.homes(id);
        boolean replacing = homes.containsKey(name);
        if (!replacing && homes.size() >= plugin.maxHomes() && !player.hasPermission("simplehomes.unlimited")) {
            player.sendMessage(err("You already have " + homes.size() + " homes (limit " + plugin.maxHomes()
                    + "). Delete one with /home delete <name> or overwrite an existing name."));
            return;
        }
        Location l = player.getLocation();
        homes.put(name, new Home(l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        storage.save(id);
        player.sendMessage(ok(replacing ? "Home '" + name + "' moved to your current location."
                : "Home '" + name + "' set."));
    }

    private void teleport(Player player, String rawName) {
        String name = rawName.toLowerCase(Locale.ROOT);
        Map<String, Home> homes = storage.homes(player.getUniqueId());
        Home home = homes.get(name);
        if (home == null) {
            if (homes.isEmpty()) {
                player.sendMessage(err("You have no homes yet. Use /home set [name]."));
            } else {
                player.sendMessage(err("No home named '" + name + "'. Your homes: " + String.join(", ", homes.keySet())));
            }
            return;
        }
        World world = Bukkit.getWorld(home.world());
        if (world == null) {
            player.sendMessage(err("The world for home '" + name + "' (" + home.world() + ") is not loaded."));
            return;
        }
        Location target = new Location(world, home.x(), home.y(), home.z(), home.yaw(), home.pitch());
        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.COMMAND).thenAccept(success ->
                player.sendMessage(success ? ok("Teleported to '" + name + "'.")
                        : err("Teleport to '" + name + "' was cancelled.")));
    }

    private void delete(Player player, String rawName) {
        String name = rawName.toLowerCase(Locale.ROOT);
        UUID id = player.getUniqueId();
        Map<String, Home> homes = storage.homes(id);
        if (homes.remove(name) == null) {
            player.sendMessage(err("No home named '" + name + "'."));
            return;
        }
        storage.save(id);
        player.sendMessage(ok("Home '" + name + "' deleted."));
    }

    private void list(Player player) {
        Map<String, Home> homes = storage.homes(player.getUniqueId());
        if (homes.isEmpty()) {
            player.sendMessage(info("You have no homes. Use /home set [name]."));
            return;
        }
        player.sendMessage(info("Your homes (" + homes.size() + "): " + String.join(", ", homes.keySet())));
    }

    private void help(Player player, String label) {
        player.sendMessage(info("Home commands:"));
        player.sendMessage(Component.text("  /" + label + " [name]", NamedTextColor.YELLOW)
                .append(Component.text(" - teleport (default name: home)", NamedTextColor.GRAY)));
        player.sendMessage(Component.text("  /" + label + " set [name]", NamedTextColor.YELLOW)
                .append(Component.text(" - set a home here", NamedTextColor.GRAY)));
        player.sendMessage(Component.text("  /" + label + " delete [name]", NamedTextColor.YELLOW)
                .append(Component.text(" - delete a home", NamedTextColor.GRAY)));
        player.sendMessage(Component.text("  /" + label + " list", NamedTextColor.YELLOW)
                .append(Component.text(" - list your homes", NamedTextColor.GRAY)));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!(sender instanceof Player player) || !player.hasPermission("simplehomes.use")) {
            return out;
        }
        Map<String, Home> homes = storage.homes(player.getUniqueId());
        if (args.length == 1) {
            add(out, args[0], "set", "delete", "list", "help");
            add(out, args[0], homes.keySet().toArray(new String[0]));
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("set") || sub.equals("delete") || sub.equals("del") || sub.equals("remove")) {
                add(out, args[1], homes.keySet().toArray(new String[0]));
            }
        }
        return out;
    }

    private static void add(List<String> out, String typed, String... options) {
        String t = typed.toLowerCase(Locale.ROOT);
        for (String o : options) {
            if (o.startsWith(t)) {
                out.add(o);
            }
        }
    }

    private static Component ok(String s) {
        return Component.text(s, NamedTextColor.GREEN);
    }

    private static Component err(String s) {
        return Component.text(s, NamedTextColor.RED);
    }

    private static Component info(String s) {
        return Component.text(s, NamedTextColor.GRAY);
    }
}
