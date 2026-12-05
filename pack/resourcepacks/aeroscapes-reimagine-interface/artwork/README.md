# Island Atlas artwork

These SVGs are the editable sources for the pack's menu, loading screen, widgets and inventory.
The artwork is original vector composition written with AI assistance. The colors and
Liberation Serif / Liberation Sans lettering follow the project's documentation site.
Rendering uses the installed fonts under SIL OFL 1.1. The pack distributes the artwork
as raster textures.

Render the SVG files with `rsvg-convert`. Keep the specified canvas sizes and transparent
padding. The inventory uses Minecraft 1.21.1's 176 × 166 logical panel in a 256 × 256 atlas.
The three widget textures use 200 × 20 canvases with three-pixel nine-slice borders.

Render `field_guide_icon.svg` into the companion mod's
`assets/aeroscapes_reimagine/textures/item/field_guide_icon.png` at 16 × 16.
The held book uses its own model and texture.

Render `splash.svg` to a temporary PNG and convert its 960 × 240 horizontal canvas into the
two-band layout expected by both loading overlays:

```sh
rsvg-convert splash.svg --output /tmp/aeroscapes-splash.png
magick /tmp/aeroscapes-splash.png -crop 480x240 +repage -append PNG32:../assets/aeroscapes_reimagine/textures/gui/interface/splash.png
```

The original container panels under `containers/` use Minecraft 1.21.1's slot positions
and texture dimensions. Each station SVG renders to the corresponding 256 × 256 PNG in
`assets/minecraft/textures/gui/container/`. The chest atlas uses a variable-height top
strip and a shared inventory strip beginning at y126. Furnace, blast furnace and smoker
share the same panel. The three creative tab panels go in `container/creative_inventory/`.
The four creative tab state SVGs each supply seven numbered 26 × 32 sprites under
`gui/sprites/container/creative_inventory/`. The scroller sources render to the same
sprite directory. [The EMI atlas](emi.md) has separate provenance and render instructions.

Render `containers/end_stone_smelter.svg` into `assets/betterend/textures/gui/smelter_gui.png`.
BetterEnd uses the furnace layout with a second ingredient slot, a wider gap before
the result, and burning and progress strips starting at x176. Its recipe-book button
uses the shared vanilla sprites.

The reforging source preserves Hero’s Tiered’s 176 × 166 panel, its 18 × 18 button states
at x176, x194 and x212, the occupied-slot tile at (8,84) and the transparent unique-item
indicator at (0,166). Render it into `assets/tieredneo/textures/gui/reforging_screen.png`.

The pinned third-party panel index under `assets/aeroscapes_reimagine/atlas/panels.json`
contains SHA-256 digests of the installed providers’ PNG bytes. It ships no copies of
those PNGs. The companion mod substitutes a few neutral panel and slot colors at decode
time, leaving alpha and colored states intact. Chipped’s workbench and the Iron’s Lib
transmog table also have verified replacements for their painted panel fills. Keep the light panel surface where the
provider draws dark text. When updating an entry, verify the actual screen’s asset path,
all cropped regions, dynamic states, label contrast and the new provider file digest.

The 256 × 256 SVGs under `engineering/` preserve the texture layouts of Create Big Cannons
5.11.7 and Create: Connected 1.3.3. Render them with `rsvg-convert` into the matching
provider paths. Preserve the selector strips, ammo slot coordinates, pulse sequencer rows
and transparent center of the gas mask. The fixed cannon mount uses Create’s shared value screen.

The two 123 × 24 row sprites under `progression/` render into
`assets/pmmo/textures/gui/sprites/` for Project MMO's inventory skills panel. Their
outline, ring and fill follow the panel index recolor of `player_stats.png`, which
turns the provider's dark grays into Atlas navy.

Overgeared 1.7.1 uses the same digest-guarded panel recoloring. It retains the
native slot placement, labels, fuel gauges, and stroke-timing colors. Render
`overgeared-anvil-filter.svg` and crop the four 26 × 16 sprites into
`assets/overgeared/textures/gui/sprites/recipe_book/`, in disabled,
disabled-highlighted, enabled, enabled-highlighted order. The four sprites
are original Atlas vector artwork.

Immersive Enchanting 6.0.1 uses the same digest-guarded recoloring for the main
panel, both canvas tiles and the book tab widgets. The original slot positions,
tab geometry, enchantment icons and node graphics remain in the provider textures.

## Seasonal calendar

The 100 × 100 wheel at
`assets/aeroscapes_reimagine/textures/gui/season/season_wheel.png` follows the
approved 0.11.0 calendar mockup. An AI-assisted deterministic Python script
rasterized the four forest scenes, the circular frame and transparent padding
using the standard library. The companion renders the localized labels and
the date marker over the wheel.

The companion's original 12 × 12 calendar button states are
`assets/aeroscapes_reimagine/textures/gui/sprites/skills/calendar.png` and
`assets/aeroscapes_reimagine/textures/gui/sprites/skills/calendar_highlighted.png`.
The same deterministic composition produced these sprites.
