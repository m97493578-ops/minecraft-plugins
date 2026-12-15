# Minecraft plugins (mono repo)

Server-side plugins for **Paper 26.3** (Java 25, Maven), built together from one repository.

| Plugin | Folder | Version | What it does | Status |
|---|---|---|---|---|
| **CreateCraft** | [`createcraft/`](createcraft) | 0.0.3 | Create-inspired machinery for vanilla players: Andesite Alloy, conveyor belts, funnels, wrench, chest output | Verified on a real Paper 26.3 server (43/43 checklist items) |
| **SimpleHomes** | [`simplehomes/`](simplehomes) | 0.1.0 | `/home set [name]`, `/home [name]`, delete and list | Syntax-checked only, not yet compiled or run |
| **Schematicannon** | [`schematicannon/`](schematicannon) | 1.0.0 | Survival Schematicannon that builds FAWE schematics from chests | Syntax-checked only, not yet compiled or run. Needs FastAsyncWorldEdit |
| **Nuke** | [`nuke/`](nuke) | 0.1.0 | Craftable nuke with a 19-step crafting chain, countdown fuse and a staged, lag-friendly blast | Syntax-checked only, not yet compiled or run |

Each folder has its own README with commands, permissions, configuration and a test checklist.

## Build

```bash
mvn -B clean package                   # build every plugin
mvn -B clean package -pl createcraft -am   # build just one (createcraft | simplehomes | schematicannon | nuke)
```

Windows: run `build.cmd`.

Jars land in each module's `target/` folder:

```
createcraft/target/CreateCraft-0.0.3.jar
simplehomes/target/SimpleHomes-0.1.0.jar
schematicannon/target/Schematicannon-1.0.0.jar
nuke/target/Nuke-0.1.0.jar
```

Copy the ones you want into your server's `plugins/` folder. They are independent of each other.
GitHub Actions builds everything on every push and uploads all jars as the `plugins` artifact.

## Layout

```
pom.xml                 parent: Java 25, Paper API version, plugin versions, shared build config
createcraft/            one Maven module per plugin (own pom.xml, src/, README.md)
simplehomes/
schematicannon/
nuke/
AGENTS.md               guidance for AI coding agents and contributors
build.cmd               Windows build
.github/workflows/      CI
```

The Paper API version is set once in the root `pom.xml` (`paper.version`). Schematicannon also
compiles against `FastAsyncWorldEdit-Core` (`fawe.version` in its own pom); the EngineHub Maven repository in the root `pom.xml` is needed for its dependencies.

## Adding another plugin

1. Create a new folder (for example `myplugin/`) with `src/main/java`, `src/main/resources/plugin.yml`, and a `pom.xml` whose `<parent>` is `com.mcplugins:mc-plugins:1.0.0` (copy `simplehomes/pom.xml`).
2. Add `<module>myplugin</module>` to the root `pom.xml`.
3. Add its jar path to `.github/workflows/build.yml` and `build.cmd`.
4. Add a row to the table above.
