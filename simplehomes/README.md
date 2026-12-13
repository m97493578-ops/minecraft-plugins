# SimpleHomes 0.1.0

Set homes and teleport back to them. Server-side plugin for **Paper 26.3** (Java 25, Maven).

## Commands

| Command | What it does |
|---|---|
| `/home` | Teleport to your home named `home`. If you have no `home` but exactly one home, goes to that one |
| `/home <name>` | Teleport to the home with that name |
| `/home set` | Set a home named `home` at your location |
| `/home set <name>` | Set a named home (setting an existing name moves it) |
| `/home delete [name]` | Delete a home (aliases: `del`, `remove`) |
| `/home list` or `/homes` | List your homes |
| `/home help` | Show help |

Names: 1-16 characters, letters, numbers, `-` and `_`, case-insensitive. `set`, `delete`, `del`, `remove`, `list` and `help` are reserved because they are subcommands.
Tab completion suggests subcommands and your home names.

## Permissions

| Permission | Default | Meaning |
|---|---|---|
| `simplehomes.use` | everyone | use all home commands |
| `simplehomes.unlimited` | op | ignore the `max-homes` limit |

## Config

`plugins/SimpleHomes/config.yml`: `max-homes` (default 3, range 1-100). Invalid values are corrected with a console warning.

## Storage

One YAML file per player in `plugins/SimpleHomes/data/<uuid>.yml`. Homes are loaded when first used and freed when the player leaves.

## Build

```
mvn -B clean package -pl simplehomes -am   # -> simplehomes/target/SimpleHomes-0.1.0.jar
build.cmd                                # Windows, in the repo root (builds all plugins)
```

## Testing status

- Java syntax checked locally; **not yet compiled against Paper 26.3 or run on a server.**
- `HomeNamesTest` unit test written, **not run.**
- Gameplay checklist (see below) **not tested.**

Checklist: `/home set` then `/home` returns you; `/home set base` + `/home base`; unknown name gives an error listing your homes;
overwrite moves a home; limit blocks the 4th home but allows overwriting; `/home delete`; `/home list`; homes survive a restart;
home in another world/dimension works; reserved names are refused; tab completion works; console gets a "players only" message.

Not included yet: teleport warmup/cooldown, safe-location checks, home sharing.
