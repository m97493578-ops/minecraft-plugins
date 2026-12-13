# Schematicannon 1.0.0

A survival Schematicannon for **Paper 26.3** (Java 25, Maven), inspired by the Create mod.
It reads `.schem` / `.schematic` files **directly** through the WorldEdit API (FastAsyncWorldEdit 2.16.x),
without pasting anything into the world, and builds them block by block from chests.

> **Status:** not yet compiled against Paper/FAWE or run on a server. Only a Java syntax check
> and the pure formatting helpers were run. See "Testing status".

## Requirements

- Paper 26.3, Java 25
- FastAsyncWorldEdit (or WorldEdit) installed. Schematics are read from `plugins/FastAsyncWorldEdit/schematics/`
  (change `schematic-folder` in `config.yml` if yours differs)

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/schematicannon <schem>` (alias `/scannon`) | `schematicannon.give` (op) | Gives a Dispenser named **Schematicannon** and a Paper named **Blueprint: <schem>** |
| `/materials <schem> [page]` | `schematicannon.use` (everyone) | Paginated list (10 per page, most needed first) with `stacks + remainder`, total blocks and Gunpowder needed |
| `/materialbook <schem>` | `schematicannon.use` | Written book with the same information, paginated |
| `/missing <schem> [page]` | `schematicannon.use` | Looks at the Dispenser you are facing (6 blocks) and lists only what is still missing |

`<schem>` is the file name with or without `.schem` / `.schematic`. Tab completion lists your schematics.

## Using the cannon

1. `/schematicannon castle`, then place the Schematicannon (a normal Dispenser).
2. Put **Gunpowder in the Dispenser** itself, and the building blocks in the Dispenser or in storage directly
   **below, north, south, east or west** of it. A double chest counts as one inventory.
3. **Right-click the Dispenser holding the Blueprint** to start, pause, and resume. Without a Blueprint, right-click opens the normal GUI.

The cannon places **one block every 4 ticks (5 per second), bottom to top**, starting with the schematic's minimum
corner **3 blocks East and 3 blocks North** of the Dispenser (same height; adjustable in `config.yml`).
Blocks that already match exactly are skipped. It consumes **1 Gunpowder per 10 blocks**.
Placing keeps the exact block state (stair orientation, trapdoor state, log axis, slab type...) while the survival
item is matched by base Material (an oriented `OAK_STAIRS` costs one `OAK_STAIRS` item).

It shows `Particle.CLOUD` above the Dispenser and plays a quiet explosion plus a stone-place sound at each target.
If it runs out of Gunpowder or a material, it **pauses with an action-bar warning**. Restock and right-click again.

## Design notes and limits

- Blocks that cost nothing extra: the top half of doors and tall plants, and the head half of beds. Double slabs cost 2, snow layers / candles / sea pickles / turtle eggs cost their count.
- Water, lava, fire, portals and unknown (modded) blocks cannot be built from items and are skipped. `/materials` reports how many.
- Block entities are not copied (chest contents, sign text, banner patterns...). Only block states are placed.
- The cannon never overwrites itself or its four side containers and the one below it.
- Only real storage is used as supply (chest, barrel, shulker box, hopper, dispenser, dropper). Never furnaces or brewing stands.
- Powering the Dispenser with redstone will not make a cannon spit its supplies out while it has a job.
- Jobs are not saved across restarts. Right-click again; already-built blocks are skipped automatically.
- Schematics are read off the main thread and the last 4 are cached. Large files are limited by `max-schematic-volume`.
- Only worlds' loaded chunks are touched. If the build area or cannon chunk is unloaded, the cannon pauses.

## Build

```
mvn -B clean package -pl schematicannon -am   # -> schematicannon/target/Schematicannon-1.0.0.jar
build.cmd                                      # Windows, in the repo root (builds all plugins)
```

The Paper API is `26.3.build.258-stable` (property `paper.version` in the root `pom.xml`). The WorldEdit API comes from
`FastAsyncWorldEdit-Core:2.16.2` (property `fawe.version`, on Maven Central), `provided` scope, so nothing is shaded.

## Testing status

| Area | Status |
|---|---|
| Java syntax of every source file | Checked (javac; only unresolved Paper/FAWE symbols remained) |
| `Fmt` helpers (names, stacks + remainder, paging) | Logic executed standalone, output correct |
| Compilation against Paper 26.3 + FAWE | **Not done.** The GitHub Action does it |
| Everything that touches the server | **Not tested** |

Checklist for a real server: load/enable with FAWE; `/schematicannon <name>` gives both items; `/materials` sorted and paged;
`/materialbook` opens with sensible pages; `/missing` while looking at a stocked/unstocked dispenser incl. a double chest;
right-click Dispenser with Blueprint starts, again pauses, again resumes; stairs/trapdoors/logs keep orientation;
Gunpowder is used 1 per 10 blocks; pauses with an action-bar warning when out of Gunpowder or a block; the TPS stays at 20.
