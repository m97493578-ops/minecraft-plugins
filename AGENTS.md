# AGENTS.md

Guidance for AI coding agents (and humans) working in this mono repo.

## Repo

Maven multi-module repository of **Paper 26.3** plugins. Java 25. The root `pom.xml` is the parent:
it pins the Paper API (`paper.version`), the compiler release, JUnit, and the shared resource filtering
(`plugin.yml` gets `${project.version}`; `config.yml` is copied unfiltered). Every module inherits it.

| Module | Plugin | Package | Notes |
|---|---|---|---|
| `createcraft/` | CreateCraft 0.0.3 | `com.createcraft` | Conveyor belts, wrench, chest output. **Verified on a real server** |
| `simplehomes/` | SimpleHomes 0.1.0 | `com.simplehomes` | `/home set [name]`, `/home [name]`. Not yet compiled or run |
| `schematicannon/` | Schematicannon 1.0.0 | `com.schematicannon` | Needs FastAsyncWorldEdit. Not yet compiled or run |
| `nuke/` | Nuke 0.1.0 | `com.nuke` | 19-step crafting chain, countdown, staged blast. Not yet compiled or run |

## Commands

```bash
mvn -B clean package                       # all modules + unit tests (this is what CI runs)
mvn -B clean package -pl createcraft -am   # one module
```

Output: `<module>/target/<ArtifactId>-<version>.jar`. There is no automated gameplay test.
Gameplay is verified on a real Paper 26.3 server.

## Rules for every plugin

- Main thread only for Bukkit/Paper API calls. Do slow I/O (files, schematics) off-thread and hand the result back with `runTask`. No Folia support.
- **Config never crashes a plugin.** Validate every value (clamp or default, log a warning).
- No per-tick allocation or global entity/world scans in hot paths. One scheduler task per feature, started idempotently, cancelled in `onDisable`.
- Clean up everything: registrations, tasks, caches (for example drop per-player data on quit, per-chunk data on chunk unload).
- Never lose or duplicate items. A refused or failed action must not consume the player's item.
- Check `isChunkLoaded` before touching blocks that may be in unloaded chunks.
- Keep the vanilla-only rule: no resource packs, custom models or client mods.
- Do not claim something works until it has been tested. State what was compiled, what was run on a server, and what was not.
- Use string lookups (`Material.getMaterial("NAME")`) for constants that may be renamed between Minecraft versions where compile safety matters.
- Messages use Adventure `Component`. Add a unit test for any new pure logic (it must not need a running server).

## Paper API caution

The Paper API for 26.3 is new. If a signature does not match, check the Javadocs
(`https://jd.papermc.io/paper/26.3/`) instead of guessing. APIs worth re-checking after an update:
`Item#setUnlimitedLifetime`, `Item#setPickupDelay`, `World#dropItem(Location, ItemStack, Consumer)`,
`Block#getState(boolean)`, `Entity#getLocation(Location)`, `Player#teleportAsync`, `JavaPlugin#getPluginMeta()`,
`EntitiesLoadEvent` / `EntitiesUnloadEvent`, `ItemMeta#setMaxStackSize`.

## CreateCraft (`createcraft/`)

- Belt block is `Conveyor.BLOCK_MATERIAL` (gray concrete). Only registered belts are machinery. Belts persist in the chunk's PersistentDataContainer.
- `TransportController` is the single transport task. Transported items: gravity off, `setUnlimitedLifetime(true)`, pickup delay 32767, no mob pickup, PDC marker; moved by `setVelocity`, never teleported.
- **Never touch players** (no teleport, no velocity, no conveyor maths on players). Only registered `Item` entities.
- Chest output only into CHEST, BARREL, SHULKER_BOX, HOPPER, DISPENSER, DROPPER. Partial inserts keep the rest on the entity.
- Manual mode is stored only. It is reserved for future junctions and must not pretend to route.
- Dropped items: `DropCatcher` watches only items a player just dropped (capped, task exists only while the list is non-empty, skipped when no belts are loaded). When one comes to rest on a registered belt, `TransportController.adopt` takes it over, subject to the tracked-item and per-belt limits. No world scans.
- Funnels: a funnel is a vanilla hopper placed from a Funnel item (registry in `funnel/FunnelManager`, chunk PDC, facing forced DOWN). `FunnelController` runs one task: each interval a funnel takes ONE item from its hopper inventory and drops it just below itself; `DropCatcher.watchForced` adopts it when it lands on a belt up to `funnel.max-drop` blocks below (at least 1 air block is required: a hopper's spout collides with items directly on a belt). Respects the hopper's `enabled` flag (redstone). Explosions drop the hopper's contents manually before removing it.
- Recipes (`recipes/RecipeManager`): Andesite Alloy is a 2x2 of andesite and iron nuggets; the belt and wrench recipes require the real alloy via `RecipeChoice.ExactChoice`. `RecipeListener` blocks any vanilla recipe that contains a CreateCraft item (alloy is a flint with a PDC tag). Recipes are registered on enable and on `/cc reload`, removed on disable. Keep new custom items off vanilla base items that have smelting uses.
- Do not reset item age on a timer as a workaround. Find the root cause.
- Debug aid: `debug: true`, then `/data get entity @e[type=item,limit=1,sort=nearest]` should show `Age: -32768s`, `NoGravity: 1b`, `PickupDelay: 32767s`. Speed tests with `/tick rate 100`, restore with `/tick rate 20`.
- Roadmap: more reliability soak tests, then junctions, branch routing, mechanical power. Do not start those while the basic conveyor is broken.

## SimpleHomes (`simplehomes/`)

- Storage: one YAML per player in `plugins/SimpleHomes/data/<uuid>.yml`, loaded lazily, freed on quit.
- Names: 1-16 of `[a-z0-9_-]`, lower-cased; `set`, `delete`, `del`, `remove`, `list`, `help` are reserved (`HomeNames`, unit tested).
- Teleport with `Player#teleportAsync`. Limit homes with `max-homes` unless the player has `simplehomes.unlimited`.
- Not implemented: warmup/cooldown, safe-location check, sharing.

## Schematicannon (`schematicannon/`)

- Reads `.schem` / `.schematic` from `plugins/FastAsyncWorldEdit/schematics/` through the WorldEdit API (`ClipboardFormats`), off the main thread, into `RawSchematic` (plain data). `LoadedSchematic.build` runs on the main thread and parses `BlockData`.
- Exact `BlockData` is placed (`setBlockData(data, false)`); the survival cost is the base Material from `BlockItems` (wall variants, crops, double slabs, doors and tall plants are special-cased).
- `CannonManager`: one `BukkitRunnable` per firing cannon, one block per run, bottom to top. Gunpowder comes only from the Dispenser; building blocks from the Dispenser and the containers below, N, S, E, W (`Supply`). Pauses with an action-bar warning when out of Gunpowder or a material.
- Never build over the cannon or its supply containers. Cancel `BlockDispenseEvent` for cannons that have a job.
- Not saved across restarts. Block entity data (chests, signs) is not copied.

## Nuke (`nuke/`)

- `recipes/Steps` is the single source of truth for the 19-step chain (pure Java, unit tested): each step lists a grid and a legend of vanilla material names or `@id` references to EARLIER steps. `RecipeManager` turns it into shaped recipes with `RecipeChoice.ExactChoice` for chain items; `NukeItems` tags every item with its step id in the PDC. Keep every intermediate used by a later step (`StepsTest` checks it).
- `CraftGuardListener` blocks any vanilla recipe containing a chain item (they sit on vanilla base items like brick and TNT).
- A Nuke is a TNT block placed from the Nuke item, registered in the chunk PDC (`NukeRegistry`). `TNTPrimeEvent` is the single ignition hook: it is cancelled for Nukes and `NukeManager.arm` starts the countdown instead (primed TNT entity tagged in its PDC, one `BukkitRunnable` per countdown, vanilla fuse only as a backup).
- The blast (`BlastTask`) removes a pre-computed sphere (`Shells`, ring by ring from the centre) at most `blocks-per-tick` positions per tick, with `setType(AIR, false)`, skipping unloaded chunks and unbreakable blocks. Never force-load chunks. Geometry is computed off-thread at arm time.
- Destructive by design: placing and lighting need `nuke.use` (op by default). There is no protection-plugin integration. Keep `max-active-nukes` low.
- Particle names (`EXPLOSION_EMITTER`, `CLOUD`) are the most likely compile fix after a Paper update.

## Git

- Small, focused commits. Do not commit `target/`.
- CI (`.github/workflows/build.yml`) must stay green: it runs `mvn -B clean package` on Java 25 and uploads all plugin jars.
- A new module needs: its folder and `pom.xml` (parent `com.mcplugins:mc-plugins`), a `<module>` entry in the root `pom.xml`, the CI and `build.cmd` jar paths, and a row in `README.md` and in the table above.
