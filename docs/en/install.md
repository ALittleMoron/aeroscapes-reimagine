---
title: Installation
description: Installing a supplied modpack file in Modrinth App.
status: partial
---

Import a downloaded or supplied `.mrpack` as a new instance in Modrinth App.

1. In Modrinth App 0.22.0, open the app settings → **Instance defaults → Java and memory**. Find **Java 25 location** in the Java installations list and click **Install recommended**. The launcher downloads Java for you; no separate system JDK installation is needed.
2. Import the `.mrpack` as a new instance and let it download the pack's files. The pack specifies Minecraft 1.21.1 and NeoForge.
3. Open this instance's settings → **Java and memory**, enable **Custom Java installation**, click **Detect** and select the entry with version **25**. Wait for a successful Java check. Installing Java 25 in the app settings alone is insufficient: this Minecraft version needs the instance override.
4. Start the instance and create a world with the **Island** world type. Menu locations may differ in other app versions.

In 0.8.5 and earlier builds with Fabric Smooth Scrolling, a first launch may stop at `CreativeScreenHandlerMixin_CC#itemCount`. Launch the same instance again to reuse the transformed mod saved by Connector. [Smooth Scrolling compatibility notes](https://modrinth.com/mod/smooth-scroll#neoforge-compatibility)

For existing worlds and updates, read [Compatibility and support](../known-issues/) and keep a backup before changing versions.

## Install from the full ZIP

When a GitHub release offers `aeroscapes-reimagine-<version>-client-full.zip`, extract it into a new game folder. In the Minecraft Launcher, create a separate installation with **Minecraft 1.21.1**, **NeoForge 21.1.248** and **Java 25**, then select the extracted folder as its game directory. The ZIP contains the mods, resource packs and pack settings. Install NeoForge and Java separately. [NeoForge installation guide](https://docs.neoforged.net/user/docs/client/)
