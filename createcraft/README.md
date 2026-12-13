# CreateCraft 0.1.0

A server-side, **vanilla-compatible** industrial machinery plugin for Paper, inspired by the Create mod.
Players need no mods and no resource pack. Everything uses vanilla blocks and vanilla item entities.

* Java 25, Paper 26.3 (API `26.3.build.258-stable`), Apache Maven
* Build (from the repo root): `mvn -B clean package -pl createcraft -am` -> `createcraft/target/CreateCraft-0.1.0.jar`
* Windows: run `build.cmd` in the repo root (builds every plugin)

> **Status:** this is a full rewrite. It has **not been compiled against the Paper API or run on a server yet.**
> Only a Java syntax check was done. See "Testing status" below before trusting any feature.

## Commands and permissions

| Command | Permission |
|---|---|
| `/cc`, `/cc help`, `/cc version` | none |
| `/cc give <belt\|wrench> [player] [amount]` | `createcraft.give` |
| `/cc reload` | `createcraft.reload` |

`createcraft.admin` grants both. All three default to ops. Tab completion is permission-aware, and the console can use `give` when it names a player.

## Using it

* **Belt** (gray concrete placeholder): place it; it faces the way you face. A belt feeds the block in front of it, so a line of belts pointing the same way, or turning, connects automatically.
* **Insert an item:** hold any item and right-click a belt. Exactly one item is placed on it; survival consumes one, creative consumes none. An empty hand does nothing. Sneaking (or holding a belt) keeps normal vanilla block placement so you can build against belts.
* **Wrench** (blaze rod): right-click rotates the belt clockwise. Sneak + right-click toggles manual mode. The wrench never inserts, places or breaks anything. Manual mode is only stored and displayed. It is reserved for future junctions and does nothing else yet.
* **Chest output:** a belt whose front block is a chest, barrel, shulker box, hopper, dispenser or dropper delivers into it. If it is full or only partly fits, the leftover stays on the belt and retries. Nothing is deleted.

## How the transport works

* One repeating task visits only items registered with the controller. There are no world or entity scans in the tick path.
* A transported item gets: gravity off, `setUnlimitedLifetime(true)` (no despawn), infinite pickup delay, no mob pickup, and a PersistentDataContainer marker. This is applied before the entity enters the world.
* Each tick, velocity is set along the belt, with a pull toward the lane centre and a hold at belt-surface height (`1.0 + surface-offset` above the belt block's base). Items are moved by velocity, not teleported. Players are never touched.
* Merging, player/hopper pickup and damage (fire, lava, explosions) are cancelled for tracked items.
* Items keep spacing from the item in front, queue up at blocked ends, and cross belt-to-belt (including turns). Head-on belts are not a valid output.
* If a belt is broken, exploded or removed by other means, its items are released as normal vanilla items.
* Chunk unload: the controller forgets the entity and keeps the marker; on load the item is re-adopted if its belt exists, otherwise released. Items whose belt chunk is unloaded wait instead of being released.
* Plugin disable: every tracked item is returned to vanilla behaviour. Nothing is left frozen or unpickable.
* Persistence: belts are stored in each chunk's PersistentDataContainer.

## Design notes and known limits

* Belts are same-level only (no slopes yet). Pistons cannot move belts; explosions destroy them and drop the belt item.
* A wrench in hand cancels left-click breaking of belts.
* Players are never teleported or given velocity. The earlier "moved too quickly" log cannot come from this design, but whether the old code caused it is unknown, because the old code was not available.
* Not implemented (by design): junction routing, power, shafts, gears, custom visuals.

## Configuration

See `config.yml`. Every value is validated; bad values are clamped or defaulted with a console warning and never crash the plugin.

## Testing status

| # | Test | Status |
|---|---|---|
| - | Java syntax of all sources | Checked (javac 21; only unresolved Paper symbols remained) |
| - | Compilation against Paper 26.3 | **Not done** (no Maven/Paper access where this was written). The included GitHub Action does it |
| - | Unit test (`DirsTest`) | Written, **not run** |
| 1-14 | Everything in the gameplay checklist (loads, commands, placing, wrench, insertion, items stay up, movement, belt-to-belt, no despawn, chest output, full chest, player movement, chunk unload) | **Not tested.** Needs a real Paper 26.3 server |

If something fails to compile, the most likely cause is a Paper API signature that differs from what was assumed (for example `Item#setUnlimitedLifetime`, `Block#getState(boolean)`, `World#dropItem(..., Consumer)`). Please send the compiler output.

## Layout

```
com.createcraft
  CreateCraftPlugin        entry point, config reload, wiring
  commands/CCCommand       /cc ...
  config/CCConfig          validated config snapshot
  conveyor/                Conveyor, ConveyorManager (registry + chunk persistence), BlockKey, ChunkKey
  items/CCItems            belt and wrench items (PDC identified)
  listeners/               ConveyorListener, ItemProtectionListener, ChunkListener
  transport/               TransportController, TransportedItem
  util/                    Dirs, Msg
```
