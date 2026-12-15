package com.nuke.commands;

import com.nuke.NukePlugin;
import com.nuke.items.NukeItems;
import com.nuke.recipes.Step;
import com.nuke.recipes.Steps;
import com.nuke.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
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

/** /nuke help | recipe | give | reload | version. */
public final class NukeCommand implements CommandExecutor, TabCompleter {

    private final NukePlugin plugin;
    private final NukeItems items;

    public NukeCommand(NukePlugin plugin, NukeItems items) {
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
            case "recipe" -> recipe(sender, label, args);
            case "give" -> give(sender, label, args);
            case "reload" -> reload(sender);
            case "version" -> sender.sendMessage(Msg.info("Nuke v" + plugin.getPluginMeta().getVersion() + " - "
                    + plugin.recipes().keys().size() + " recipes registered, "
                    + plugin.manager().active() + " nukes active."));
            default -> sender.sendMessage(Msg.err("Unknown subcommand '" + args[0] + "'. Try /" + label + " help"));
        }
        return true;
    }

    private void help(CommandSender sender, String label) {
        sender.sendMessage(Msg.info("Nuke commands:"));
        line(sender, "/" + label + " recipe [step]", "the 19-step crafting chain");
        line(sender, "/" + label + " give <step|nuke|all> [player] [amount]", "give items (nuke.give)");
        line(sender, "/" + label + " reload", "reload config.yml (nuke.reload)");
        line(sender, "/" + label + " version", "version and status");
    }

    private static void line(CommandSender sender, String usage, String text) {
        sender.sendMessage(Component.text("  " + usage, NamedTextColor.YELLOW)
                .append(Component.text(" - " + text, NamedTextColor.GRAY)));
    }

    // ------------------------------------------------------------------ recipe

    private void recipe(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("nuke.recipe")) {
            sender.sendMessage(Msg.err("You do not have permission (nuke.recipe)."));
            return;
        }
        if (args.length >= 2) {
            Step step = parseStep(args[1]);
            if (step == null) {
                sender.sendMessage(Msg.err("Unknown step '" + args[1] + "'. Use a number 1-" + Steps.ALL.size()
                        + " or a step name."));
                return;
            }
            List<String> lines = Steps.describe(step);
            sender.sendMessage(Component.text(lines.get(0), NamedTextColor.GOLD));
            for (int i = 1; i < lines.size(); i++) {
                sender.sendMessage(Component.text(lines.get(i), NamedTextColor.WHITE));
            }
            List<String> usedIn = Steps.usedIn(step.id());
            if (!usedIn.isEmpty()) {
                sender.sendMessage(Component.text("  Used in: " + String.join(", ", usedIn), NamedTextColor.DARK_GRAY));
            }
            return;
        }
        sender.sendMessage(Component.text("=== The Nuke: " + Steps.ALL.size() + " crafting steps (click one) ===",
                NamedTextColor.GOLD));
        for (Step step : Steps.ALL) {
            sender.sendMessage(Component.text(String.format("%2d. ", step.number()), NamedTextColor.DARK_GRAY)
                    .append(Component.text(step.name() + " x" + step.output(),
                            step.isNuke() ? NamedTextColor.RED : NamedTextColor.WHITE))
                    .append(Component.text(" - " + Steps.summary(step), NamedTextColor.GRAY))
                    .clickEvent(ClickEvent.runCommand("/" + label + " recipe " + step.number())));
        }
    }

    private static Step parseStep(String text) {
        try {
            return Steps.byNumber(Integer.parseInt(text));
        } catch (NumberFormatException ex) {
            return Steps.byId(text);
        }
    }

    // ------------------------------------------------------------------ give

    private void give(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission("nuke.give")) {
            sender.sendMessage(Msg.err("You do not have permission (nuke.give)."));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Msg.err("Usage: /" + label + " give <step|nuke|all> [player] [amount]"));
            return;
        }
        boolean all = args[1].equalsIgnoreCase("all");
        Step step = all ? null : parseStep(args[1]);
        if (!all && step == null) {
            sender.sendMessage(Msg.err("Unknown item '" + args[1] + "'. Use all, nuke, a step number or a step name."));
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
            sender.sendMessage(Msg.err("The console must name a player."));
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
        List<Step> toGive = all ? Steps.ALL : List.of(step);
        for (Step s : toGive) {
            Map<Integer, ItemStack> leftover = target.getInventory().addItem(items.create(s.id(), amount));
            for (ItemStack rest : leftover.values()) { // full inventory: drop at the feet, never lose items
                target.getWorld().dropItemNaturally(target.getLocation(), rest);
            }
        }
        sender.sendMessage(Msg.ok("Gave " + amount + " x " + (all ? "every chain item" : step.name())
                + " to " + target.getName() + "."));
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("nuke.reload")) {
            sender.sendMessage(Msg.err("You do not have permission (nuke.reload)."));
            return;
        }
        plugin.reloadSettings();
        sender.sendMessage(Msg.ok("Configuration reloaded. Invalid values were corrected; see the console for warnings."));
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            add(out, args[0], "help", "recipe", "version");
            if (sender.hasPermission("nuke.give")) {
                add(out, args[0], "give");
            }
            if (sender.hasPermission("nuke.reload")) {
                add(out, args[0], "reload");
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("recipe")) {
            for (Step s : Steps.ALL) {
                add(out, args[1], String.valueOf(s.number()), s.id());
            }
        } else if (args[0].equalsIgnoreCase("give") && sender.hasPermission("nuke.give")) {
            if (args.length == 2) {
                add(out, args[1], "all");
                for (Step s : Steps.ALL) {
                    add(out, args[1], s.id());
                }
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
        String t = typed.toLowerCase(Locale.ROOT);
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(t)) {
                out.add(o);
            }
        }
    }
}
