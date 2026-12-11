# A Little More: Held Models

Extend Refined Tools with three-dimensional dials and buckets and choose which
held models to use. Items keep their usual appearance in the inventory.

![A compass shown as an inventory icon, a 3D model, and in both hands.](docs/media/held-compass.png)

## Features

- **Refined Tools controls.** Enable held models by category or by item.
- **Dials and accessories.** Clocks, compasses, goat horns and leads have volume
  in hand. Clock faces and compass needles keep moving.
- **Visible bucket contents.** See the liquid or supported creature you carry.
- **Smoke Screens.** When installed, its arrow and bomb have models you can
  toggle individually under Weapons and ammunition.

## Play

**Minecraft 1.21.1 · NeoForge 21.1.248 · Java 21.** Install on the client with
Modefite 1.0.1+1.21.1 and Puzzle 2.3.0. Enable the
[Refined Tools 3.0 resource pack](https://modrinth.com/resourcepack/refined-tools/version/ndAFoNmO)
under **Options → Resource Packs**. Keep its original filename,
`Refined Tools 3.0.zip`. Open **Mods → Held Models → Configure**
from the title screen to set all items in a category or override one item.
Select **Use category** to clear an individual override. Select **Done** to save.
In Aeroscapes Reimagine, the pack’s **3D held-item models** switch controls the
feature for all items.

[Player guide](https://alittlemore-craft.github.io/docs/en/mods/held-models/) · [Руководство](https://alittlemore-craft.github.io/docs/ru/mods/held-models/) · [Models and integration](https://alittlemore-craft.github.io/docs/en/mods/held-models/integrations/)

[Changelog](CHANGELOG.md)

## Publishing

For the Modrinth version, set the environment to client only and use
[`dependencies.json`](publishing/modrinth/dependencies.json) as the
version's required dependencies. Use exact version IDs so the launcher
can install the resource pack and both loader mods. Verify from a clean
client profile after publishing.

## Credits

Refined Tools is by patovskiz. The add-on models and renderers come from
Aeroscapes Reimagine. Released under
[GPL-3.0-or-later](LICENSE). See [the notices](src/main/resources/META-INF/NOTICE.txt).
