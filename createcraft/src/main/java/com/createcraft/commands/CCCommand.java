package com.createcraft.commands;

import com.createcraft.CreateCraftPlugin;
import com.createcraft.items.CCItems;
import com.createcraft.util.Msg;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /cc, /cc help, /cc give, /cc reload, /cc version. */
public final class CCCommand implements CommandExecutor, TabCompleter {

    private final CreateCraftPlugin plugin;
    private final CCItems items;

    public CCCommand(CreateCraftPlugin plugin, CCItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(sender, label);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> give(sender, label, args);
            case "reload" -> reload(sender);
            case "version" -> sender.sendMessage(Msg.info("CreateCraft v" + plugin.getPluginMeta().getVersion()
                    + " - " + plugin.conveyors().count() + " belts loaded, "
                    + plugin.transport().trackedCount() + " items in transport."));
            default -> sender.sendMessage(Msg.err("Unknown subcommand '" + args[0] + "'. Try /" + label + " help"));
        }
        return true;
    }

    private void help(CommandSender sender, String label) {
        sender.sendMessage(Msg.info("CreateCraft commands:"));
        sender.sendMessage(Msg.plain("  /" + label + " help", NamedTextColor.YELLOW)
                .append(Msg.plain(" - show this list", NamedTextColor.GRAY)));
        sender.sendMessage(Msg.plain("  /" + label + " give <belt|wrench|alloy|funnel> [player] [amount]", NamedTextColor.YELLOW)
                .append(Msg.plain(" - give items (createcraft.give)", NamedTextColor.GRAY)));
        sender.sendMessage(Msg.plain("  /" + label + " reload", NamedTextColor.YELLOW)
                .append(Msg.plain(" - reload config.yml (createcraft.reload)", NamedTextColor.GRAY)));
        sender.sendMessage(Msg.plain("  /" + label + " version", NamedTextColor.YELLOW)
                .append(Msg.plain(" - show version and status", NamedTextColor.GRAY)));
    }

    private void give(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("createcraft.give")) {
            sender.sendMessage(Msg.err("You do not have permission (createcraft.give)."));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Msg.err("Usage: /" + label + " give <belt|wrench|alloy|funnel> [player] [amount]"));
            return;
        }
        CCItems.Type type = CCItems.Type.parse(args[1]);
        if (type == null) {
            sender.sendMessage(Msg.err("Unknown item '" + args[1] + "'. Choose belt, wrench, alloy or funnel."));
            return;
        }
        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                sender.sendMessage(Msg.err("Player '" + args[2] + "' is not online."));
                return;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            sender.sendMessage(Msg.err("The console must name a player: /" + label + " give " + args[1] + " <player> [amount]"));
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(Msg.err("'" + args[3] + "' is not a whole number."));
                return;
            }
            if (amount < 1 || amount > 64) {
                sender.sendMessage(Msg.err("Amount must be between 1 and 64."));
                return;
            }
        }
        if (type == CCItems.Type.WRENCH) {
            amount = 1; // wrenches do not stack
        }
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(items.create(type, amount));
        for (ItemStack rest : leftover.values()) { // full inventory: drop at the player's feet, never lose items
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
        sender.sendMessage(Msg.ok("Gave " + amount + " " + type.name().toLowerCase() + " to " + target.getName() + "."));
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("createcraft.reload")) {
            sender.sendMessage(Msg.err("You do not have permission (createcraft.reload)."));
            return;
        }
        plugin.reloadSettings();
        sender.sendMessage(Msg.ok("Configuration reloaded. Invalid values were corrected; see the console for warnings."));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            add(out, args[0], "help", "version");
            if (sender.hasPermission("createcraft.give")) {
                add(out, args[0], "give");
            }
            if (sender.hasPermission("createcraft.reload")) {
                add(out, args[0], "reload");
            }
        } else if (args[0].equalsIgnoreCase("give") && sender.hasPermission("createcraft.give")) {
            if (args.length == 2) {
                add(out, args[1], "belt", "wrench", "alloy", "funnel");
            } else if (args.length == 3) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    add(out, args[2], p.getName());
                }
            } else if (args.length == 4) {
                add(out, args[3], "1", "16", "64");
            }
        }
        return out;
    }

    private static void add(List<String> out, String typed, String... options) {
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(typed.toLowerCase(Locale.ROOT))) {
                out.add(o);
            }
        }
    }
}
