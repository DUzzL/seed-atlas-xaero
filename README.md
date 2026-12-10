# Seed Atlas for Xaero's World Map

[![Watch the Seed Atlas showcase on YouTube](https://i.ytimg.com/vi/85zehFZezjs/maxresdefault.jpg)](https://www.youtube.com/watch?v=85zehFZezjs)

A client-side Fabric and NeoForge mod that renders [Seed Atlas](https://github.com/DUzzL/Seed-Atlas)
biomes and structure markers in the fullscreen Xaero's World Map.

## Requirements

- Fabric API (Fabric only)
- Xaero's World Map 1.47.3 or newer on Fabric, 1.47.4 or newer on NeoForge 26.4 (specific version depending on release)

## Supported versions

| Minecraft | Fabric | Forge | NeoForge |
|---|---|---|---|
| 26.4 | yes (this branch) | - | yes (this branch, NeoForge beta) |
| 26.3 | yes | yes | yes |
| 26.2 | yes | yes | yes |
| 26.1.2 | yes | yes | yes |

Every version has its own branch (`mc26.1.2`, `mc26.2`, `mc26.3`); `main` is the newest Minecraft
version. Forge has no 26.4 release yet, so Forge stays on 26.3 (branch `mc26.3`).

NeoForge 26.4 is built against NeoForge 26.4.0.5-beta and Xaero's World Map 1.47.4
(`cd neoforge && ./gradlew build`). Xaero's World Map 1.47.4 itself only starts on NeoForge up to
26.4.0.5-beta: from 26.4.0.6-beta on it fails with `NoClassDefFoundError:
net/neoforged/neoforge/client/gui/GuiLayer`, before Seed Atlas is involved. Use NeoForge
26.4.0.5-beta until Xaero ships an update.

On NeoForge 26.4 no mixin may touch Xaero's `GuiMap`: the loader recomputes the stack frames of every
mixin target, and its ASM version gives up on `GuiMap`'s render method ("Too many operations"). The
NeoForge build therefore reaches the full map through screen events and mixins on the classes
`GuiMap` calls (`GuiMapHooks`); Fabric keeps `GuiMapMixin`.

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
