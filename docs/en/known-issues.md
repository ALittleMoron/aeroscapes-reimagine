---
title: Compatibility and support
description: Supported modes, saved worlds and reporting problems.
status: available
---

## Game mode and world type

Singleplayer is the main game mode. Multiplayer and a separate server distribution are deferred.

New worlds use the **Island** world type. It applies the pack’s island generation to the Overworld and uses BetterX for the Nether and the End.

## Saved worlds

Before `1.0.0`, updates may require a new world. Saves created with `1.0.0` are the first supported starting point for updates. From that version onward, updates are expected to preserve your world and progress. If an update requires action, such as regenerating a dimension, the release notes will tell you before you install it what data you could lose, what to back up, and how to proceed.

Create a new world for the Y−128…383 height and island layout described in [world generation](../experience/world/generation/). Generation changes apply to new chunks. Existing islands and structures are not rebuilt automatically, and lower layers are not added beneath explored terrain; boundaries between old and new terrain may differ.

Replacing the external [Aero Islands](https://modrinth.com/mod/tGVwBATM) mod removes its biomes and custom content. Saves created with that mod have no supported conversion; create a new world when making that switch.

Keep an untouched world backup before updating. To roll back, restore both the previous pack and that backup.

When a world from `0.8.1` loads in `0.8.2`, Easy Magic tables become Immersive Enchanting tables. The table keeps its contents, custom name, and lock where present. Previously enchanted equipment and books retain their levels.

When a `0.8.0` character first loads in `0.8.1`, learned profession talents move to their own trees and available points are recalculated from practice in each profession. The recipe book drops old entries for the vanilla diamond equipment and iron-blasting recipes replaced by Overgeared. Existing equipment stays in the world.

The added [Hybrid Aquatic](https://modrinth.com/mod/hybrid-aquatic) habitats apply to newly generated chunks. Previously explored areas retain their stored biomes and terrain, with possible visible boundaries. Added equipment and survival systems also save new item and player data; removing their mods from an updated save is not a supported rollback.

The Open Sky biome applies to newly generated chunks. Previously explored empty space keeps its saved biomes, so biome colors and weather can change at the boundary. A save written with Open Sky contains a new biome ID; use the untouched backup when returning to a version that predates it.

Blackstone ore variants add saved block and item IDs. Existing ore blocks and explored dungeons are not rebuilt by the new placement rules; use the untouched backup when returning to a pack without those IDs.

## In-game language

The pack supplies missing English and Russian names, descriptions and interface text for its included content. Select **English (US)** or **Русский** in Minecraft's language settings. Mod and resourcepack project names retain their original spelling. [Saplanting](https://modrinth.com/mod/saplanting)'s administrative commands use their separate native language setting; `/saplanting language ru_ru` selects Russian for those messages.

## Feedback

Report bugs in English using the Bug report form. [Open the form](https://github.com/ALittleMoron/aeroscapes-reimagine/issues/new/choose)

When reporting a problem, include the pack version, expected and actual behavior, and a short way to reproduce it. For world-generation issues, add the seed, coordinates and whether the chunks were newly generated. For visual problems, graphics settings and the shader name are useful.

For installation or gameplay questions, use GitHub Discussions. [Ask a question](https://github.com/ALittleMoron/aeroscapes-reimagine/discussions/categories/q-a)

[How to suggest an idea](../suggestions/)
