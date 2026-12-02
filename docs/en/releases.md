---
title: Releases and versions
description: Major, minor and patch milestones, release preparation and the connection to Git.
status: available
---

An Aeroscapes Reimagine release records a completed scope of pack changes and the source code used to produce its archive. Its number follows **`major.minor.patch`**, such as `0.1.1`. The three parts describe the scale of the completed work.

## Reading the number

| Part  | What it records                                          | Example |
| ----- | -------------------------------------------------------- | ------- |
| Major | A substantial stage in the development of the whole pack | `1.0.0` |
| Minor | Completion of an agreed content area or development goal | `0.2.0` |
| Patch | Another set of additions and refinements                 | `0.1.1` |

### Major: a substantial completed stage

The major number changes when the pack reaches a new large goal. That transition **does not inherently mean breaking changes** or incompatibility with the previous release. It identifies the project stage that has been completed.

The project's major goals are:

| Milestone | Result                                                                                                                                                                                                                              |
| --------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `1.0.0`   | The complete agreed core: required major mods and refinements are implemented and checked together.                                                                                                                                 |
| `2.0.0`   | Deep integration between systems: for example, magical tools help players learn and develop engineering, and activities across different areas support each other. Additional quests or a quest line may explain those connections. |

### 3.0.0: difficult deferred work

The `2.x` development cycle will tackle difficult changes that earlier stages deferred or left unexplored. Some need a new approach after an unsuccessful prototype. `3.0.0` marks completion of that work. The timing of individual projects within `2.x` is open.

- **Nether islands.** Build on the island prototype and revisit natural structure placement, lava containment and island shapes.
- **Overworld rivers.** Develop supported riverbeds and natural banks that fit the floating islands.
- **End island generation.** Evaluate additional island forms and vertical variation around the existing End habitats. The design and scope are open.

### Minor: a completed development goal

A minor version is a target: by that version, an agreed area of the pack should be complete. `0.1.0` established the initial foundation: the island world, [Create](https://modrinth.com/mod/create) and [Aeronautics](https://modrinth.com/mod/create-aeronautics), basic optimization and convenience.

The main development stages are:

| Milestone | Direction                                                                                                                   |
| --------- | --------------------------------------------------------------------------------------------------------------------------- |
| `0.2.0`   | Graphics, sound, weather and animation.                                                                                     |
| `0.3.0`   | Everyday conveniences: inventory, recipes, controls and tree handling.                                                      |
| `0.4.0`   | Island exploration, local nature, discoveries and expedition preparation.                                                   |
| `0.5.0`   | The first magic set, equipment quality and random reforging.                                                                |
| `0.6.0`   | Engineering expansion: material processing, fuel, foundry work, machine controls and artillery.                             |
| `0.7.0`   | Characters: races, classes, professions and development through activities; sky rays and cloud-jelly colonies.              |
| `0.8.0`   | Island geography, resources and expedition routes, with local habitats, small discoveries and landing sites.                |
| `0.9.0`   | Expanded equipment, workshop crafting, library enchanting, curse cleansing, mastery, combat techniques and workshop traces. |
| `0.10.0`  | Subclasses and detailed combat and profession talent trees.                                                                 |
| `0.11.0`  | Detailed construction, seasons, responsive plants, gardens and peaceful daily life.                                         |
| `0.12.0`  | New places, creatures and activities in the Nether.                                                                         |
| `0.13.0`  | Inhabited island villages, individual dwellings and player-founded or reclaimed colonies.                                   |
| `0.14.0`  | New places, encounters and discoveries in the End.                                                                          |
| `0.15.0`  | Resident errands, rescue calls, airship freight, a personal quest journal and landing-post keepers.                         |
| `0.16.0`  | Workshop crafting for equipment from across the pack, with tailoring for cloth and leather gear.                            |
| `0.18.0`  | Shared stamina for movement, general talents for stamina and health, and a Poisoner bow option.                             |
| `0.19.0`  | Airship controls, fittings and cabins, plus wired workshop pumps and servos if compatibility is confirmed.                  |
| `0.20.0`  | Wheeled, tracked and walking vehicles, cargo boats, bridges and multilevel docks with shore-driven machinery.               |
| `1.0.0`   | The pack's core systems work together.                                                                                      |

Character creation offers four races, four classes and four professions. Magic should offer worthwhile activities in both combat and daily life.

The `0.9.0` equipment stage includes Overgeared smithing and Immersive Enchanting. Crafting talents will unlock manufacture from iron tools onward. Higher-tier tools can also be found on expeditions. To apply an advanced enchantment, the player needs the corresponding book found through exploration and sufficient enchanting mastery. A book opens its enchantment up to its own level. This stage also includes paid curse cleansing, additional cursed finds and a very small curse chance during manufacture. Applying enchantments will not add new curses.

The environment additions follow the same stages: island wildlife and discoveries accompany expeditions, while nesting, gardens, earthen path wear and meal presentation accompany peaceful life. Landing sites can appear before their keepers. Acoustic travel postcards remain a low-priority idea after `1.0.0`; their release number and first scope are still open. Conditional additions retain their technical and design requirements.

The order and content can change as selections develop. Small patches build each stage; the final minor release records completion of the selected goal and may mainly contain fixes.

### Patch: further additions and fixes

Patches can include new mods, resourcepacks, settings, compatibility work and fixes. The last number does not restrict a release to bug fixes.

For example, after `0.1.0`, an initial animation and resourcepack wave could be `0.1.1`, followed by another refinement in `0.1.2`. Each group keeps its selected number through preparation and integration into `main`. A separate group after that integration uses the next patch even if the previous publication failed. Local rebuilds and preparatory commits do not increment it on their own.

## Release readiness and compatibility

Public releases use ordinary numerical versions without alpha, beta or test suffixes. Each records a completed and accepted scope of work. Releases numbered `0.x.y` also have their own agreed scope while the broader vision of the pack continues to develop.

Saved-world compatibility depends on the actual changes, not on which number increased. Release notes explain the update conditions; practical world-handling instructions are in the [saved-world guidance](../known-issues/#saved-worlds).

## From changes to a release

1. Pack changes are collected into **one final PR or push to `main`**. It may contain several preparatory commits; intermediate commits within one push do not produce separate versions.
2. `pack/pack.toml` defines the version. Each changelog has one heading per release. A milestone such as `0.8.0` has its own entry and groups the patches that led to it, such as `0.7.5`.
3. The PR title and the first line of the final commit reaching `main` include the number, for example `feat: [0.1.1] animations and foliage`. A squash or merge commit must preserve the number in its final title too.
4. CI checks the source and export. For a new version, it also validates the number in the integration title and both changelog sections. Only a successful main push supplies the checked archive for publication.
5. Automation binds the `v0.1.1` tag to the final commit's exact SHA and publishes the checked `.mrpack` with a checksum. Change descriptions come from that version's section in the same source snapshot. Preparatory commits may appear as work history, but the release belongs to one checked state of the pack.

Site documentation and infrastructure changes that preserve the exported pack's contents can retain the same pack version. CI establishes this by comparing archive contents with the published version; a filename or changed source path does not replace that comparison.

## A missing version in the title

For a PR, correct its title: editing the title triggers CI again. If the mistake has already reached `main`, the check prevents publication. A normal follow-up commit with the correct number in its title can repair it. Recovery of that group keeps its number; a failed publication does not undo the integrated version.

Published version contents are immutable. Further changes need the next number; the tag, archive and checksum identify the original release independently of wording in Git history.

[Download and install](../install/) · [Changelog](../changelog/)
