# Biome Pylons

A NeoForge mod for Minecraft 1.21.1: pylons that teleport players between biomes, after Terraria. It needs no other mod. EMI and JEI are supported if installed.

- **A type of pylon** is one file, `data/<namespace>/biomepylons/pylon/<name>.json`, plus a model in `assets/<namespace>/models/block/pylon/`, its front to the north (it must be in that
  folder) and the names `pylon.<namespace>.<name>` and, for the tooltip, `pylon.<namespace>.<name>.where`. No code, so a datapack and resource pack can add one. `PylonType` has the fields.
- **Models, types and recipes** of the 14 built-in pylons are in `models/`, laid out like a jar; the build copies them in.
- **Give one:** `/give @s biomepylons:pylon[biomepylons:type="biomepylons:snow"]`
- **Settings:** `config/biomepylons-server.toml`, or the mod list's config button inside a world.
- **Build and test:** `./gradlew runGameTestServer jar` (needs Java 21). The jar lands in `build/libs/`.

The crystal is drawn by `PylonRenderer`; the stand is part of the chunk (`PylonModel`), so it costs nothing per frame.

Licence: [MIT](LICENSE).
