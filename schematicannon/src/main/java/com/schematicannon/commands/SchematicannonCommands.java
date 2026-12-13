package com.schematicannon.commands;

import com.schematicannon.Fmt;
import com.schematicannon.SchematicannonPlugin;
import com.schematicannon.cannon.Supply;
import com.schematicannon.schematic.LoadedSchematic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /schematicannon, /materials, /materialbook and /missing. */
public final class SchematicannonCommands implements CommandExecutor, TabCompleter {

    private static final int PER_PAGE = 10;
    private static final int BOOK_LINES = 11;
    private static final int MAX_BOOK_PAGES = 100;
    private static final int BOOK_LINE_WIDTH = 19;

    /** One row of a paginated list. */
    private record Line(String label, int amount, int stackSize) {
    }

    /** A block of lines that must stay together on one book page. */
    private record Unit(List<Component> lines, int height) {
    }

    private final SchematicannonPlugin plugin;

    public SchematicannonCommands(SchematicannonPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        boolean paged = cmd.equals("materials") || cmd.equals("missing");
        if (args.length == 0) {
            sender.sendMessage(error("Usage: /" + label + " <schem_filename>" + (paged ? " [page]" : "")));
            return true;
        }
        String name = args[0];
        int page = 1;
        if (paged && args.length > 1) {
            try {
                page = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(error("'" + args[1] + "' is not a page number."));
                return true;
            }
        }

        switch (cmd) {
            case "schematicannon" -> {
                Player player = playerOnly(sender);
                if (player != null) {
                    give(player, name);
                }
            }
            case "materials" -> materials(sender, name, page);
            case "materialbook" -> {
                Player player = playerOnly(sender);
                if (player != null) {
                    book(player, name);
                }
            }
            case "missing" -> {
                Player player = playerOnly(sender);
                if (player != null) {
                    missing(player, name, page);
                }
            }
            default -> sender.sendMessage(error("Unknown command."));
        }
        return true;
    }

    private Player playerOnly(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        sender.sendMessage(error("This command can only be used by a player."));
        return null;
    }

    // ------------------------------------------------------------------ /schematicannon

    private void give(Player player, String name) {
        plugin.schematics().load(name, result -> {
            if (!result.ok()) {
                player.sendMessage(error(result.error()));
                return;
            }
            Map<Integer, ItemStack> leftover = player.getInventory()
                    .addItem(plugin.items().cannon(), plugin.items().blueprint(name));
            for (ItemStack rest : leftover.values()) { // full inventory: drop at their feet, never lose items
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
            LoadedSchematic s = result.schematic();
            player.sendMessage(Component.text("You received a Schematicannon and the Blueprint for '" + s.name()
                    + "' (" + s.size() + " blocks, " + s.sizeX() + "x" + s.sizeY() + "x" + s.sizeZ() + ").",
                    NamedTextColor.GREEN));
            player.sendMessage(Component.text("Place the Schematicannon, stock it with Gunpowder and blocks, then "
                    + "right-click it holding the Blueprint. Use /materials " + name + " to see what you need.",
                    NamedTextColor.GRAY));
        });
    }

    // ------------------------------------------------------------------ /materials

    private void materials(CommandSender sender, String name, int page) {
        plugin.schematics().load(name, result -> {
            if (!result.ok()) {
                sender.sendMessage(error(result.error()));
                return;
            }
            LoadedSchematic s = result.schematic();
            List<Line> lines = new ArrayList<>();
            for (Map.Entry<Material, Integer> e : s.sortedRequirements()) {
                lines.add(new Line(Fmt.pretty(e.getKey()), e.getValue(), e.getKey().getMaxStackSize()));
            }
            int gunpowder = s.gunpowderNeeded(plugin.settings().blocksPerGunpowder());
            List<Component> header = new ArrayList<>();
            header.add(Component.text("Total blocks: " + s.size() + "   Gunpowder: " + gunpowder
                    + " (" + Fmt.amount(gunpowder, 64) + ")", NamedTextColor.YELLOW));
            if (s.unplaceable() > 0) {
                header.add(Component.text(s.unplaceable() + " blocks (water, fire, unknown...) cannot be built and "
                        + "are skipped.", NamedTextColor.DARK_GRAY));
            }
            printPage(sender, "Materials: " + s.name(), header, lines, page, "materials", name);
        });
    }

    // ------------------------------------------------------------------ /missing

    private void missing(Player player, String name, int page) {
        Block target = player.getTargetBlockExact(6);
        if (target == null || target.getType() != Material.DISPENSER) {
            player.sendMessage(error("Look at a Dispenser (within 6 blocks) first."));
            return;
        }
        plugin.schematics().load(name, result -> {
            if (!result.ok()) {
                player.sendMessage(error(result.error()));
                return;
            }
            if (target.getType() != Material.DISPENSER) {
                player.sendMessage(error("That Dispenser is gone."));
                return;
            }
            LoadedSchematic s = result.schematic();
            List<Inventory> supply = Supply.inventories(target);
            Map<Material, Integer> stock = Supply.stock(supply);

            List<Line> lines = new ArrayList<>();
            for (Map.Entry<Material, Integer> e : s.sortedRequirements()) {
                int have = stock.getOrDefault(e.getKey(), 0);
                if (have < e.getValue()) {
                    lines.add(new Line(Fmt.pretty(e.getKey()), e.getValue() - have, e.getKey().getMaxStackSize()));
                }
            }
            int gunpowderNeeded = s.gunpowderNeeded(plugin.settings().blocksPerGunpowder());
            Inventory own = Supply.dispenserInventory(target);
            int gunpowderHave = own == null ? 0 : Supply.count(List.of(own), Material.GUNPOWDER);
            if (gunpowderHave < gunpowderNeeded) {
                lines.add(new Line("Gunpowder (in the Dispenser)", gunpowderNeeded - gunpowderHave, 64));
            }
            lines.sort(Comparator.comparingInt(Line::amount).reversed());

            List<Component> header = new ArrayList<>();
            if (lines.isEmpty()) {
                header.add(Component.text("Nothing is missing - the cannon is fully stocked for '" + s.name() + "'.",
                        NamedTextColor.GREEN));
            } else {
                header.add(Component.text(lines.size() + " item types still needed for " + s.size() + " blocks.",
                        NamedTextColor.YELLOW));
            }
            printPage(player, "Missing: " + s.name(), header, lines, page, "missing", name);
        });
    }

    // ------------------------------------------------------------------ /materialbook

    private void book(Player player, String name) {
        plugin.schematics().load(name, result -> {
            if (!result.ok()) {
                player.sendMessage(error(result.error()));
                return;
            }
            LoadedSchematic s = result.schematic();
            int gunpowder = s.gunpowderNeeded(plugin.settings().blocksPerGunpowder());

            List<Unit> units = new ArrayList<>();
            List<Component> head = new ArrayList<>();
            head.add(Component.text("Blueprint", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
            head.add(Component.text(clip(s.name(), BOOK_LINE_WIDTH), NamedTextColor.DARK_GRAY));
            head.add(Component.text("Blocks: " + s.size(), NamedTextColor.BLACK));
            head.add(Component.text("Gunpowder: " + gunpowder, NamedTextColor.BLACK));
            head.add(Component.text(Fmt.amount(gunpowder, 64), NamedTextColor.DARK_GRAY));
            units.add(new Unit(head, head.size()));
            for (Map.Entry<Material, Integer> e : s.sortedRequirements()) {
                String pretty = Fmt.pretty(e.getKey());
                String amount = Fmt.amount(e.getValue(), e.getKey().getMaxStackSize());
                int height = (int) Math.ceil(pretty.length() / (double) BOOK_LINE_WIDTH) + 1;
                units.add(new Unit(List.of(
                        Component.text(pretty, NamedTextColor.BLACK),
                        Component.text("  " + amount, NamedTextColor.DARK_GRAY)), height));
            }

            List<Component> pages = new ArrayList<>();
            List<Component> current = new ArrayList<>();
            int used = 0;
            boolean truncated = false;
            for (Unit unit : units) {
                if (used + unit.height() > BOOK_LINES && !current.isEmpty()) {
                    pages.add(Component.join(JoinConfiguration.newlines(), current));
                    current = new ArrayList<>();
                    used = 0;
                    if (pages.size() >= MAX_BOOK_PAGES) {
                        truncated = true;
                        break;
                    }
                }
                current.addAll(unit.lines());
                used += unit.height();
            }
            if (!truncated && !current.isEmpty()) {
                pages.add(Component.join(JoinConfiguration.newlines(), current));
            }

            ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
            BookMeta meta = (BookMeta) book.getItemMeta();
            String title = "Blueprint: " + s.name();
            meta.title(Component.text(title.length() > 32 ? title.substring(0, 32) : title));
            meta.author(Component.text("Schematicannon"));
            meta.pages(pages);
            book.setItemMeta(meta);

            for (ItemStack rest : player.getInventory().addItem(book).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
            player.sendMessage(Component.text("Materials book created (" + pages.size() + " pages"
                    + (truncated ? ", truncated at " + MAX_BOOK_PAGES + " pages" : "") + ").", NamedTextColor.GREEN));
        });
    }

    // ------------------------------------------------------------------ shared output

    private void printPage(CommandSender sender, String title, List<Component> header, List<Line> lines,
                           int requestedPage, String command, String schemName) {
        int pages = Fmt.pages(lines.size(), PER_PAGE);
        int page = Math.max(1, Math.min(requestedPage, pages));

        sender.sendMessage(Component.text("=== " + title + " (page " + page + "/" + pages + ") ===",
                NamedTextColor.GOLD));
        for (Component h : header) {
            sender.sendMessage(h);
        }
        for (Line line : Fmt.slice(lines, page, PER_PAGE)) {
            String detail = Fmt.amount(line.amount(), line.stackSize());
            if (line.stackSize() > 1 && line.amount() >= line.stackSize()) {
                detail += " (" + line.amount() + ")";
            }
            sender.sendMessage(Component.text(" - ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(line.label(), NamedTextColor.WHITE))
                    .append(Component.text(": " + detail, NamedTextColor.GRAY)));
        }
        if (pages > 1) {
            Component nav = Component.empty();
            if (page > 1) {
                nav = nav.append(Component.text("<< Prev  ", NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.runCommand("/" + command + " " + schemName + " " + (page - 1))));
            }
            nav = nav.append(Component.text("Page " + page + "/" + pages, NamedTextColor.GRAY));
            if (page < pages) {
                nav = nav.append(Component.text("  Next >>", NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.runCommand("/" + command + " " + schemName + " " + (page + 1))));
            }
            sender.sendMessage(nav);
        }
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "~";
    }

    private static Component error(String text) {
        return Component.text(text, NamedTextColor.RED);
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String typed = args[0].toLowerCase(Locale.ROOT);
            for (String n : plugin.schematics().listNames()) {
                if (n.toLowerCase(Locale.ROOT).startsWith(typed)) {
                    out.add(n);
                }
            }
        } else if (args.length == 2) {
            String cmd = command.getName().toLowerCase(Locale.ROOT);
            if (cmd.equals("materials") || cmd.equals("missing")) {
                out.add("1");
            }
        }
        return out;
    }
}
