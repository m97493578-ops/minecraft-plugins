package com.schematicannon.schematic;

import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.block.BlockState;
import com.schematicannon.SchematicannonPlugin;
import org.bukkit.Bukkit;
import org.bukkit.plugin.IllegalPluginAccessException;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Reads schematics straight from the WorldEdit/FAWE schematics folder through the WorldEdit API.
 * Nothing is ever pasted into the world. Files are read off the main thread, and the callback
 * always runs on the main thread.
 */
public final class SchematicService {

    public record Result(LoadedSchematic schematic, String error) {
        public boolean ok() {
            return schematic != null;
        }
    }

    private record CacheEntry(long modified, long length, LoadedSchematic schematic) {
    }

    private static final int CACHE_SIZE = 4;

    private final SchematicannonPlugin plugin;
    private final Map<String, CacheEntry> cache = new LinkedHashMap<>();

    public SchematicService(SchematicannonPlugin plugin) {
        this.plugin = plugin;
    }

    public File folder() {
        return new File(plugin.getDataFolder().getParentFile(), plugin.settings().schematicFolder());
    }

    /** Finds the schematic file for a name ("castle", "castle.schem" or "castle.schematic"), or null. */
    public File resolve(String name) {
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\")
                || name.contains("..") || name.contains(":")) {
            return null;
        }
        File dir = folder();
        String lower = name.toLowerCase(Locale.ROOT);
        List<String> candidates = lower.endsWith(".schem") || lower.endsWith(".schematic")
                ? List.of(name) : List.of(name + ".schem", name + ".schematic");
        for (String c : candidates) {
            File f = new File(dir, c);
            if (f.isFile()) {
                return f;
            }
        }
        return null;
    }

    /** Names (without extension) of all .schem / .schematic files, for tab completion. */
    public List<String> listNames() {
        TreeSet<String> out = new TreeSet<>();
        File[] files = folder().listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                String lower = n.toLowerCase(Locale.ROOT);
                if (f.isFile() && (lower.endsWith(".schem") || lower.endsWith(".schematic"))) {
                    out.add(stripExtension(n));
                }
            }
        }
        return new ArrayList<>(out);
    }

    /** Loads a schematic. The callback runs on the main thread. */
    public void load(String name, Consumer<Result> callback) {
        File file = resolve(name);
        if (file == null) {
            callback.accept(new Result(null, "Schematic '" + name + "' was not found in "
                    + plugin.settings().schematicFolder() + " (.schem or .schematic)."));
            return;
        }
        long modified = file.lastModified();
        long length = file.length();
        String key = file.getName();
        CacheEntry cached = cache.get(key);
        if (cached != null && cached.modified == modified && cached.length == length) {
            callback.accept(new Result(cached.schematic, null));
            return;
        }
        int maxVolume = plugin.settings().maxVolume();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            RawSchematic raw = null;
            String error = null;
            try {
                raw = readRaw(file, maxVolume);
            } catch (Throwable t) {
                error = "Could not read '" + file.getName() + "': " + (t.getMessage() == null ? t.toString() : t.getMessage());
                plugin.getLogger().warning(error);
            }
            RawSchematic finalRaw = raw;
            String finalError = error;
            try {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (finalError != null) {
                        callback.accept(new Result(null, finalError));
                        return;
                    }
                    try {
                        LoadedSchematic loaded = LoadedSchematic.build(stripExtension(file.getName()), finalRaw);
                        cache.put(key, new CacheEntry(modified, length, loaded));
                        trimCache();
                        callback.accept(new Result(loaded, null));
                    } catch (RuntimeException ex) {
                        plugin.getLogger().warning("Could not prepare '" + file.getName() + "': " + ex);
                        callback.accept(new Result(null, "Could not prepare '" + file.getName() + "': " + ex.getMessage()));
                    }
                });
            } catch (IllegalPluginAccessException ignored) {
                // The plugin was disabled while the file was loading.
            }
        });
    }

    private void trimCache() {
        Iterator<String> it = cache.keySet().iterator();
        while (cache.size() > CACHE_SIZE && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    /** Reads the clipboard with WorldEdit. Runs off the main thread, so it must not touch Bukkit objects. */
    private static RawSchematic readRaw(File file, int maxVolume) throws IOException {
        ClipboardFormat format = ClipboardFormats.findByFile(file);
        if (format == null) {
            throw new IOException("unknown schematic format");
        }
        try (InputStream in = new FileInputStream(file); ClipboardReader reader = format.getReader(in)) {
            Clipboard clipboard = reader.read();
            Region region = clipboard.getRegion();
            BlockVector3 min = region.getMinimumPoint();
            BlockVector3 max = region.getMaximumPoint();
            int sizeX = max.getBlockX() - min.getBlockX() + 1;
            int sizeY = max.getBlockY() - min.getBlockY() + 1;
            int sizeZ = max.getBlockZ() - min.getBlockZ() + 1;
            long volume = (long) sizeX * sizeY * sizeZ;
            if (volume > maxVolume) {
                throw new IOException("schematic is too large (" + volume + " blocks in its bounding box, limit "
                        + maxVolume + " - see max-schematic-volume in config.yml)");
            }

            Map<BlockState, Integer> index = new HashMap<>();
            List<String> palette = new ArrayList<>();
            int cap = 1024;
            int[] xs = new int[cap];
            int[] ys = new int[cap];
            int[] zs = new int[cap];
            int[] ps = new int[cap];
            int n = 0;

            for (int y = min.getBlockY(); y <= max.getBlockY(); y++) {          // bottom to top
                for (int x = min.getBlockX(); x <= max.getBlockX(); x++) {
                    for (int z = min.getBlockZ(); z <= max.getBlockZ(); z++) {
                        BlockState state = clipboard.getBlock(BlockVector3.at(x, y, z));
                        if (state.getBlockType().getMaterial().isAir()) {
                            continue;
                        }
                        Integer pi = index.get(state);
                        if (pi == null) {
                            pi = palette.size();
                            palette.add(state.getAsString());
                            index.put(state, pi);
                        }
                        if (n == cap) {
                            cap *= 2;
                            xs = Arrays.copyOf(xs, cap);
                            ys = Arrays.copyOf(ys, cap);
                            zs = Arrays.copyOf(zs, cap);
                            ps = Arrays.copyOf(ps, cap);
                        }
                        xs[n] = x - min.getBlockX();
                        ys[n] = y - min.getBlockY();
                        zs[n] = z - min.getBlockZ();
                        ps[n] = pi;
                        n++;
                    }
                }
            }
            return new RawSchematic(sizeX, sizeY, sizeZ, n,
                    Arrays.copyOf(xs, n), Arrays.copyOf(ys, n), Arrays.copyOf(zs, n), Arrays.copyOf(ps, n),
                    palette.toArray(new String[0]));
        }
    }
}
