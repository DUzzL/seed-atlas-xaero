# Seed Atlas for Xaero's World Map

[![Watch the Seed Atlas showcase on YouTube](https://i.ytimg.com/vi/85zehFZezjs/maxresdefault.jpg)](https://www.youtube.com/watch?v=85zehFZezjs)

A client-side Fabric mod that renders [Seed Atlas](https://github.com/DUzzL/Seed-Atlas)
biomes and structure markers in the fullscreen Xaero's World Map.

## Requirements

- Fabric API
- Xaero's World Map 1.47.3 or newer (specific version depending on release)

## Supported versions

| Minecraft | Fabric | Forge | NeoForge |
|---|---|---|---|
| 26.4 | yes (this branch) | - | - |
| 26.3 | yes | yes | yes |
| 26.2 | yes | yes | yes |
| 26.1.2 | yes | yes | yes |

Every version has its own branch (`mc26.1.2`, `mc26.2`, `mc26.3`); `main` is the newest Minecraft
version. Forge has no 26.4 release, NeoForge only a beta, and Xaero's World Map 26.4 exists for
Fabric/Quilt only, so Forge and NeoForge stay on 26.3 (branch `mc26.3`).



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
