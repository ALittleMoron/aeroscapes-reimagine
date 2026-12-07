---
title: Graphics, sound and animation
description: Character rendering, ambient sound, visual details and shader choices.
status: available
---

More detailed animations, environmental sound and small visual effects add to Minecraft’s standard presentation.

Enable **Options → Accessibility Settings → Show Subtitles** for directional captions of nearby sounds. The pack supplies missing English and Russian captions for important Iron's Spells casting, attacks and impacts, including boss warnings. Music and editing-interface ticks are excluded; resource packs retain their own captions where provided.

## Interface

The **Aeroscapes Reimagine — Island Atlas** resource pack gives the main menu a chart of floating islands, with matching menus, inventories, workstations, reforging, the nutrition panel and the EMI recipe viewer. Modded containers such as Sophisticated Storage and the Tom’s Simple Storage terminals use lighter slate panels for their dark labels. The opening NeoForge window shows its own startup diagnostics until Minecraft can load the pack artwork. Turn off Island Atlas in **Options → Resource Packs** to use the standard artwork again.

## Biome names

[Traveler's Titles](https://modrinth.com/mod/travelers-titles) briefly shows a biome's localized name when you enter it. Titles also work on lower islands and inside buildings. Recently visited biomes are remembered to limit repeated announcements. The open-sky biome between islands is omitted. This display does not change the world's biome selection.

## Character and camera

[Not Enough Animations](https://modrinth.com/project/MPCX6s5C) adds and improves third-person animations. 3D Skin Layers renders the outer skin layer with depth. First person uses the normal hand view: rendering the whole animated body could obstruct the view during flight.

[Fresh Animations: Player Extension](https://modrinth.com/resourcepack/fa-player-extension) adds more expressive player movement and poses through Entity Model Features and Entity Texture Features. It remains alongside Not Enough Animations for third-person presentation. Consecutive attacks with daggers and kitchen knives cycle through a forward jab, a slicing cut and an overhead stab with a reverse grip. Both views mirror the moves for a left-handed character.

[Punchy](https://modrinth.com/mod/punchy-fpa) handles first-person hands, with different movements for mining, chopping, digging and using items. The initial profile disables authored camera motion, extra walking/sprinting/falling movements and decorative overlays/particles. Inspection starts unbound and can be assigned in **Options → Controls**; Punchy's settings are available through **F8**. Combat rules remain unchanged.

[Refined Tools](https://modrinth.com/resourcepack/refined-tools) gives supported vanilla tools and other held items more detailed three-dimensional models, while tools keep flat inventory icons. Modefite and Puzzle provide its model support on this Minecraft version. The **Aeroscapes Reimagine — Refined Tools compatibility** resource pack supplies missing model parents, the held-trident rendering route and additional models for modded equipment. Inventory icons retain their original textures and active states, except for the greenhouse monitor’s redesigned face. AgriCraft gardening tools and Animal Husbandry care equipment have volumetric hand models; the monitor’s new icon also remains when hand models are disabled.

3D item models are enabled by default. To return to the original models, open **Mods → Aeroscapes Reimagine → Config → Client presentation**, turn off **3D held-item models** and save. This switches all added item models together and reloads resources without restarting the game; leave both resource packs selected. Item states and hand animations remain active. Native block forms and special item rendering, such as the vanilla trident, retain their original volume.

[Shoulder Surfing](https://modrinth.com/mod/shoulder-surfing-reloaded) places the third-person camera slightly to the side, using the framing of Otherworld D&D. The ordinary perspective key (**F5** by default) still switches views. Movement follows the normal player direction, the camera inherits the player's field of view, and first person remains available. Shoulder switching can be assigned in **Options → Controls**.

For racial appearance, prepared abilities and plans for action combat, see [character and combat](../../character-and-combat/).

## Creatures, foliage and machinery

[Fresh Animations](https://modrinth.com/resourcepack/fresh-animations) gives existing creatures more expressive movement and poses. Entity Model Features and Entity Texture Features provide its client rendering support. The player animation setup remains a separate layer.

[Fresh Animations: Quivers](https://modrinth.com/resourcepack/fresh-animations-quivers) adds a matching quiver to the backs of skeletons, strays and bogged. The pack's client adapter retains their current Fresh Animations models and movement, including the bogged's mushrooms. These are visual details, with no new equipment or ammunition rules. Keep Quivers above Fresh Animations in **Options → Resource Packs**; new installations select this order automatically.

[Fresh Animations: Details](https://modrinth.com/resourcepack/fresh-animations-details) adds features such as ears, fins and tails to existing creatures. Cows, pigs, chickens and sheep use the base Fresh Animations models so their inherited Animal Husbandry coats fit. [Fresh Animations: Objects](https://modrinth.com/resourcepack/fresh-animations-objects) animates chests, shulker boxes, boats and minecarts. Keep both above Fresh Animations in the resource pack list.

[Armory Conglomery](https://modrinth.com/resourcepack/armory-conglomery) remodels equipped vanilla armor and its smithing trims through Entity Model Features. Keep it above Fresh Animations: Player Extension so the leggings use the matching armor textures.

[Motschen’s Better Leaves](https://modrinth.com/resourcepack/better-leaves) gives tree canopies a fuller silhouette. It covers vanilla and Quark foliage, most Nature’s Spirit leaves and Chipped’s leaf variants. Nature’s Spirit coconut leaves retain their original model. The pack changes leaf appearance rather than tree generation.

[Wild Vanilla](https://modrinth.com/resourcepack/wildvanilla) remodels vegetation such as ferns, flowers and mushrooms. [Simple Grass Flowers](https://modrinth.com/resourcepack/simple-grass-flowers) scatters small details across grass blocks, podzol, mycelium and nylium. Better Leaves keeps priority for tree canopies.

[Fancy Crops](https://modrinth.com/resourcepack/fancy-crops) gives wheat, carrots, potatoes, beetroot and sugar cane new models and covers Farmer’s Delight onions and cabbage. [Crops 3D Reforged](https://www.curseforge.com/minecraft/texture-packs/crops-3d-reforged/files/7215691) adds models for Nether wart, melon and pumpkin stems, potted fungi and other plants. AgriCraft crops on sticks keep their own shapes and can pick up the shared textures. [Improved Cake](https://modrinth.com/resourcepack/improved-cake) changes the placed cake, down to its last slice.

[Falling Leaves](https://modrinth.com/mod/fallingleavesforge) adds drifting leaf particles. Cherry blossoms retain their existing particles, and the pack leaves flowering azalea petals to Subtle Effects to avoid a second ambient leaf effect on those blocks.

[Create Touch-Ups](https://modrinth.com/resourcepack/create-touch-ups) adjusts Create's machinery, tools and copper textures toward a simpler vanilla style.

[Fusion Connected Blocks](https://modrinth.com/resourcepack/fusion-connected-blocks) connects textures on supported building materials, including bookshelves and polished andesite. [Fusion Block Transitions](https://modrinth.com/resourcepack/fusion-block-transitions) blends supported neighboring natural surfaces. Both use the existing Fusion engine and change block appearance rather than terrain generation.

## Glass and portable light

[Fusion Connected Glass](https://modrinth.com/resourcepack/fusion-connected-glass), supported by Fusion, joins the textures of adjacent vanilla glass blocks and panes. It includes stained and tinted glass; it does not automatically change glass added by other mods.

[LambDynamicLights](https://modrinth.com/mod/lambdynamiclights) provides client-side light from held light sources. [Extended Illumina NEA](https://modrinth.com/resourcepack/extended-illumina-not-enough-animations) gives held torches and lanterns three-dimensional models and adjusted poses. These models and the emitted light are separate features; disabling the resourcepack does not disable LambDynamicLights.

These resourcepacks and the small atmosphere integration pack are selected in new installations. Each can be disabled in **Options → Resource Packs**. Fresh Animations and its Player Extension need both EMF and ETF while enabled. Existing profiles keep their selected packs and settings.

## Sound and visual details

Players and nearby creatures leave footprints on suitable solid surfaces. The prints fade after a few seconds. Adjust or turn off the effect in **Mods → Imprint → Config**. [Imprint](https://modrinth.com/mod/imprint)

[AmbientSounds](https://modrinth.com/mod/ambientsounds) adds environmental sound, while [Sounds](https://modrinth.com/mod/sound) supplies material footsteps and expands everyday interaction sounds. [Subtle Effects](https://modrinth.com/mod/subtle-effects) adds sounds for landing droplets and visual effects such as waterfall mist, water splashes and ripples, fireflies and sparks.

The **Aeroscapes Reimagine atmosphere integration** resourcepack gives milk buckets the same liquid interaction sound as water buckets instead of a cow's voice. Keep it enabled for this adjustment.

[Ambient Environment](https://modrinth.com/mod/ambient-environment) varies vegetation colors within biomes. [Better Smoke](https://modrinth.com/mod/better-smoke) gives campfires wind-blown plumes that combine when campfires are close together. [Eating Animations](https://modrinth.com/mod/eating-animations) changes supported food and drink sprites as they are consumed. [Visuality: Reforged](https://modrinth.com/mod/visuality-forge) adds hit particles and subtle ore sparkles, while [Particle Interactions](https://modrinth.com/mod/particle-interactions) adds feedback for placing blocks and using tools. Water ripples, axe stripping and fire sparks remain with Subtle Effects.

[Atmospheric Fauna](https://modrinth.com/mod/atmospheric-fauna) adds decorative birds, including above the void and on lower islands. These birds are visual particles; they cannot be caught or bred.

[Cool Rain Reforged](https://modrinth.com/mod/cool-rain-reforged) changes the sound of rainfall according to the surface it hits, including glass, metal, foliage, wool and water. Its sounds use Minecraft's **Weather** volume control.

[ImmersiveThunder](https://www.curseforge.com/minecraft/mc-mods/immersivethunder) changes individual lightning strikes according to their distance: close cracks, medium-distance thunder and distant rumbles. AmbientSounds continues to supply the storm background. Thunder uses the **Weather** volume control.

[Particle Rain](https://modrinth.com/mod/particle-rain) replaces rain and snow with wind-driven particles and adds weather fog and surface streaks. The initial profile keeps wind at lower island heights. Subtle Effects retains rain impacts and water ripples; Particle Rain's duplicate ripple/splatter effects are disabled. Cool Rain still supplies material rain sounds: keep Particle Rain's rain volume above zero, because zero suppresses that sound path too.

[Puddles & Floods](https://modrinth.com/mod/puddles-floods) adds temporary puddles on exposed flat ground during rain, including without shaders. Walking through them makes a small splash; they gradually disappear after the rain. Flooding and raised water levels are disabled. Drip puddles are also disabled because the shared particle hook can mistake Subtle Effects' villager sweat for water. The mod and its [Forgified Fabric API](https://modrinth.com/mod/forgified-fabric-api) dependency are client-only here: flowing water, broken cauldrons and melting snow do not create server-side puddles. Rain placement uses the top exposed surface in each column, so a higher island shelters the ground below it.

[Wakes Reforged](https://modrinth.com/mod/wakes-reforged/version/Z3Ic8n5N) draws water trails from swimmers, boats and floating structures. The effect follows the water surface and fades behind the moving object.

[Aeronautics Wind Sound](https://modrinth.com/mod/aeronautics-wind-sound) adds the rush of oncoming wind while you are aboard a moving ship. It grows louder with the ship's speed and quieter when something shelters you ahead. It uses the **Ambient/Environment** volume control.

In the interface, Chat Animation animates chat, while Smooth Gui animates menu opening.

[Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered) adds reverberation and changes how obstacles muffle sounds. It processes acoustics alongside the existing environmental and interaction sounds. Sound-category volume controls remain available in Minecraft's sound settings.

## Sky

The atmosphere resourcepack uses [Polytone](https://modrinth.com/mod/polytone) to slightly deepen each biome's daytime sky colors and give dawn and dusk soft peach and amber tones. Most stars remain small, with occasional larger points that make the night sky more varied. A round pixel-art Sun has a golden rim and a small halo; the cool blue Moon has seas and craters that stay in place through all eight phases. Weather and night darkening remain active, without photographic panoramas or a Milky Way backdrop.

Smooth Skies smooths the distant color gradient, and Clear Void removes the black lower part of the skybox. [Complementary](https://modrinth.com/shader/complementary-reimagined) supplies its own procedural sky and stars, with a denser star field in the prepared profile; [MakeUp](https://modrinth.com/shader/makeup-ultra-fast-shaders) retains the vanilla star geometry and its varied sizes.

In [Complementary](https://modrinth.com/shader/complementary-reimagined), the **Reimagined** Sun/Moon Style uses these textures, with the shader's own brightness and colors. The **Unbound** styles draw their own sun and moon instead.

[Spyglass Astronomy for NeoForge](https://www.curseforge.com/minecraft/mc-mods/spyglass-astronomy-neoforge/files/8338853) supplies the interactive stars and planets. While looking through a spyglass, press **Pick Block** to cycle observation modes. In constellation mode, hold **Attack** and draw between stars. Use `/sga:name` to name the selected object and `/sga:info` to examine it.

Distant islands and ridges can hide stars and constellation lines even when you look through the spyglass with shaders enabled.

[Celestia](https://modrinth.com/mod/celestia-sky) sends shooting stars across every night and, from time to time, meteor showers from one point in the sky. When a star passes near the centre of your view you make a wish and, once per night, receive **Luck I** for a minute.

On some nights an aurora spreads overhead. Without shaders, [Auroras](https://modrinth.com/mod/auroras) draws it: the aurora follows changing "solar activity", so several nights in a row may have it or lack it. MakeUp has no aurora of its own, so Auroras draws it there too. Complementary draws its own aurora on full-moon nights and in snowy regions, and the Auroras display is hidden so the sky never shows two.

## Rendering

Sodium handles world rendering. ImmediatelyFast batches drawing work, Flerovium reduces the work needed to render models and particles, and BadOptimizations reuses lighting and sky calculations. Entity Culling and More Culling skip rendering hidden objects and block faces.

Vanillin uses Flywheel to render vanilla chests, shulker boxes and bells.

### Distant islands

[Distant Horizons](https://modrinth.com/mod/distanthorizons) draws simplified terrain beyond Minecraft's normal render distance. The starting radius is 64 chunks, about 1,024 blocks from the player. Nearby terrain keeps normal block detail; distant islands become less detailed. This does not extend simulation, creature visibility or interactions, and moving ships are not included in the distant terrain.

In singleplayer, the pack turns off background generation to reduce processor load and save growth. Unexplored terrain stays out of the distant view until the game loads it during exploration or you prepare it manually. The mod can reuse the saved distant view of explored areas. For updates and rollback, follow the [saved-world guidance](../../../known-issues/).

Spyglass zoom draws finer distant terrain, sometimes after a short delay. Once the horizontal detail reaches one block, further zoom enlarges the same geometry. Both supplied shaders use averaged block colors for distant terrain. Thin surfaces and distant water remain approximate. During fast flight, gaps can appear while nearby chunks replace the distant view.

Open the mod's menu from the video settings to adjust the radius. A smaller radius reduces the rendering load. For terrain preparation before flying, set **Distant Generator Plan** to **Chunks Only** and **Chunk Generator Mode** to **Full - Save Chunks**. This uses processor time and adds full chunks to the save. Return the plan to **Disabled** for ordinary exploration.

Surface-only generation can misrepresent distant islands. The pack uses **High** vertical quality and leaves cave culling off to preserve more of the lower layers, overhangs and overlapping islands. Lowering vertical quality saves memory at the cost of some of these details.

## Shaders

The pack includes [Complementary Reimagined](https://modrinth.com/project/HVnmMxH1) and [MakeUp Ultra Fast](https://modrinth.com/project/izsIPI7a), with prepared starting profiles. Shaders are disabled by default and remain optional for play.

The prepared Complementary profile disables **Waving Water Height** so puddles stay above the ground. Water surface normals retain their wave detail. If using your own shader settings, disable that option if puddles dip into blocks. MakeUp's prepared profile does not displace water vertices.

[Better Clouds](https://modrinth.com/mod/better-clouds) supplies the clouds. Both prepared shader profiles use **Vanilla** cloud mode for this. Keep clouds enabled in Minecraft's video settings. When using your own shader profile, also check that it allows Minecraft cloud rendering.

Colorwheel connects Iris shaders to the Flywheel rendering used by Create and Vanillin.
