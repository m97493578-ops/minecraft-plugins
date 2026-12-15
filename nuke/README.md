# Nuke 0.1.0

A craftable **nuke** for Paper 26.3: a **19-step crafting chain**, a countdown fuse with warnings, and a blast that
grows outward like a fireball instead of freezing the server.

> **Status:** not yet compiled against Paper or run on a server. The 19-step chain and the blast geometry were
> checked by a standalone program; everything that touches the server is **untested**. See "Testing status".

> **Safety:** this really destroys terrain. Placing and lighting a Nuke needs the `nuke.use` permission (ops only by
> default), and the plugin does **not** know about protection plugins like WorldGuard. Use `break-blocks: false` for harmless pranks.

## Getting one

Craft the chain (recipes appear in the recipe book), or `/nuke give nuke` as an admin. Each of steps 1-18 crafts an
intermediate item from vanilla materials and items from earlier steps; step 19 crafts the Nuke. The intermediates are
real tagged items: look-alikes never work, and vanilla recipes that contain them are blocked. In-game: `/nuke recipe`
lists all 19 steps, `/nuke recipe 7` (or a name) shows the crafting grid.

| # | Item | Makes | Ingredients |
|---|---|---|---|
| 1 | Lead Lining | 4 | 2 Coal + 2 Iron Ingot |
| 2 | Steel Plate | 2 | 2 Iron Ingot + 2 Lead Lining |
| 3 | Copper Coil | 2 | 8 Copper Ingot + 1 Redstone |
| 4 | Circuit Board | 1 | 2 Copper Coil + 2 Gold Ingot + 4 Redstone + 1 Steel Plate |
| 5 | Fuse Wire | 3 | 1 Gunpowder + 1 Lead Lining + 2 String |
| 6 | Blast Core | 1 | 4 Fuse Wire + 4 Gunpowder + 1 TNT |
| 7 | Nether Alloy | 2 | 2 Steel Plate + 2 Quartz |
| 8 | Heat Shield | 1 | 3 Magma Cream + 6 Nether Alloy |
| 9 | Thermal Core | 1 | 2 Blaze Rod + 2 Fire Charge + 1 Heat Shield |
| 10 | Glowstone Catalyst | 2 | 1 Circuit Board + 8 Glowstone Dust |
| 11 | Containment Frame | 1 | 1 Blast Core + 4 Obsidian + 4 Steel Plate |
| 12 | Reactor Rod | 2 | 1 Blaze Powder + 2 Glowstone Catalyst + 2 Thermal Core |
| 13 | Diamond Lens | 1 | 5 Diamond + 4 Glass |
| 14 | Focusing Array | 1 | 1 Containment Frame + 2 Diamond Lens + 1 Reactor Rod |
| 15 | Ender Capacitor | 2 | 1 Circuit Board + 4 Ender Pearl + 4 Copper Coil |
| 16 | Void Stabilizer | 1 | 2 Ender Capacitor + 1 Focusing Array |
| 17 | Neutron Source | 1 | 1 Nether Star + 7 Quartz + 1 Void Stabilizer |
| 18 | Warhead Shell | 1 | 4 Obsidian + 4 Steel Plate + 1 Neutron Source |
| 19 | **Nuke** | 1 | 2 Blast Core + 2 Fuse Wire + 4 TNT + 1 Warhead Shell |

Step 17 needs a **Nether Star**, so a Wither fight is part of the road to the Nuke.

## Using it

1. Place the Nuke (it is a TNT block). Needs `nuke.use`.
2. Light it with flint and steel, redstone, fire, a burning arrow, or another explosion. Every way of igniting TNT is caught.
3. The Nuke turns into a primed TNT and counts down (`fuse-seconds`). Players within `warn-radius` get a title, an action-bar
   countdown and beeps that speed up in the last 5 seconds.
4. At zero: thunder and a huge explosion sound, entities within 1.5x the radius are hurt and flung (fading with distance), and the
   crater grows from the centre outward, `blocks-per-tick` block positions per tick.

A primed Nuke that is pushed (water, for example) explodes where it ends up. Breaking a placed Nuke gives the Nuke item back. Pistons cannot push Nukes.

## Commands and permissions

| Command | Permission | What it does |
|---|---|---|
| `/nuke recipe [step]` | `nuke.recipe` (everyone) | the 19 steps, or the crafting grid of one |
| `/nuke give <step\|nuke\|all> [player] [amount]` | `nuke.give` (op) | give chain items |
| `/nuke reload` | `nuke.reload` (op) | reload `config.yml` and recipes |
| `/nuke version` | none | version, recipes, active nukes |

`nuke.use` (op) is needed to place or light a Nuke.

## Configuration

See `config.yml`: `fuse-seconds`, `radius` (5-100), `blocks-per-tick`, `break-blocks`, `damage-entities`, `max-damage`,
`warn-radius`, `max-active-nukes`, `recipes.enabled`. Every value is validated; bad values are corrected with a console warning.

## Limits

- Blocks are removed without drops and without physics updates; containers lose their contents.
- Unbreakable blocks (bedrock, barriers...) survive. Chunks that are not loaded are skipped, never force-loaded.
- A Nuke whose primed TNT is killed or whose chunk unloads during the countdown is disarmed. If the plugin is disabled mid-countdown, the Nuke is dropped as an item.
- At most `max-active-nukes` Nukes may be counting down or exploding at once.
- Large radii need memory for the blast geometry (about 17 MB at radius 100) and are removed gradually, so very large craters take a while.

## Build

```
mvn -B clean package -pl nuke -am   # -> nuke/target/Nuke-0.1.0.jar
build.cmd                           # Windows, in the repo root (builds all plugins)
```

## Testing status

| Area | Status |
|---|---|
| Java syntax of all sources | Checked (javac; only unresolved Paper symbols remained) |
| The 19-step chain (valid grids, references only to earlier steps, every intermediate feeds the Nuke) and the blast sphere geometry | Run standalone, all checks passed |
| Compilation against Paper 26.3 | **Not done** (the GitHub Action does it) |
| Everything on a real server | **Not tested** |

Checklist for a server: all 19 recipes craft in order (and look-alikes do not); vanilla recipes refuse the chain items; the Nuke places, and
every ignition method starts the countdown; warnings and sounds appear; the crater grows without lag at default settings;
`break-blocks: false` only does effects and damage; breaking a placed Nuke gives the item back; restarting keeps placed Nukes; non-ops cannot place or light one.
