# Seed Atlas for Xaero's World Map

[![Watch the Seed Atlas showcase on YouTube](https://i.ytimg.com/vi/85zehFZezjs/maxresdefault.jpg)](https://www.youtube.com/watch?v=85zehFZezjs)

A client-side Fabric, Forge and NeoForge mod that renders [Seed Atlas](https://github.com/DUzzL/Seed-Atlas)
biomes and structure markers in the fullscreen Xaero's World Map.

## Requirements

- Fabric API (Fabric only)
- Xaero's World Map 1.47.5 or newer on Fabric, 1.47.7 or newer on NeoForge, and 1.47.8 or newer on Forge for Minecraft 26.4 / 26.4.1
- Optional, Fabric: [Xaero's Map: 3D](https://www.curseforge.com/minecraft/mc-mods/xaeros-map-3d) also shows the seed layer in its 3D view

## Supported versions

| Minecraft | Fabric | Forge | NeoForge |
|---|---|---|---|
| 26.4 / 26.4.1 | yes (this branch) | yes (this branch) | yes (this branch, NeoForge beta) |
| 26.3 | yes | yes | yes |
| 26.2 | yes | yes | yes |
| 26.1.2 | yes | yes | yes |

Every version line has its own branch (`mc26.1.2`, `mc26.2`, `mc26.3`); `main` is the newest
Minecraft version (built against 26.4.1 and compatible with 26.4 and 26.4.1).

- **Fabric**: `./gradlew build` (Fabric API `0.170.0+26.4.1`, Xaero's World Map `1.47.5`+)
- **Forge**: `cd forge && ./gradlew build` (Forge `26.4.1-68.0.1`, compatible with Forge `67.0.6`–`68.x` and Xaero's World Map `1.47.8`+)
- **NeoForge**: `cd neoforge && ./gradlew build` (NeoForge `26.4.1.3-beta`, compatible with NeoForge `26.4.0.16-beta`+ and Xaero's World Map `1.47.7`+)

On NeoForge 26.4 no mixin may touch Xaero's `GuiMap`: the loader recomputes the stack frames of every
mixin target, and its ASM version gives up on `GuiMap`'s render method ("Too many operations"). The
NeoForge build therefore reaches the full map through screen events and mixins on the classes
`GuiMap` calls (`GuiMapHooks`); Fabric and Forge keep `GuiMapMixin`.

Native libraries are bundled for Windows x64, Linux x64/arm64, macOS (Intel & Apple Silicon), and
Android arm64 (Java launchers such as Zalith or Pojav).

## Commands

- `/seedatlas seed <number-or-text>` sets the seed for the current Xaero map.
- `/seedatlas clear` removes it.
- `/seedatlas status` shows the active context and generator settings.
- `/seedatlas settings` opens the settings screen.
- `/seedatlas dimension-seed <nether|end> <number-or-text>` sets a separate seed for the Nether or End.
- `/seedatlas clear <nether|end>` removes the separate seed for that dimension and returns it to the main seed.
- `/seedatlas version <version|auto>` sets the Minecraft version used for world generation; `auto` follows the running game. Use `/seedatlas version` to show the current setting.

Singleplayer seeds are detected automatically. Multiplayer seeds are stored
per Xaero map/server context. Only vanilla normal and Large Biomes world
generation are supported; custom worldgen datapacks and modded dimensions
are currently not supported.


Not affiliated with Xaero
