# Forge 1.21.1 client port

This unofficial adaptation targets Forge 52.1.22 on Minecraft 1.21.1. It uses the actual [Controlify 3.0.1 LTS](https://github.com/isXander/Controlify/tree/fd816773a67cc41d4fa242911eae4cc6e36bca12) and [YACL 3.8.2](https://github.com/isXander/YetAnotherConfigLib/tree/e0c9a70ff09ae14605f7d6ad3578cc3675ac9959) libraries. Both ports and the Java changes here use LGPL-3.0-or-later. Upstream copyright belongs to isXander and contributors. The mod is client-only. The upstream LTS NeoForge implementation's optional server handshake and packet stubs remain unchanged in behavior.

## Build

1. Run `python build.py build` in the project root using Python 3.12 and JDK 25.
2. Prepare a clean development instance under `.work/launch` with Minecraft 1.21.1 and [Forge 52.1.22](https://maven.minecraftforge.net/net/minecraftforge/forge/1.21.1-52.1.22/forge-1.21.1-52.1.22-installer.jar). Use the installer with Java 21 and `--installClient .work/launch`. Alternatively copy the matching installed libraries into `.work/launch/libraries` with their Maven directory layout. The client installer needs a launcher profile and Minecraft client. Never redistribute the Minecraft or Forge client jars.
3. Run `python forge1211.py` and then `python tools/check_selection.py`. The port builder checks [libraries.json](libraries.json) and fetches missing pinned Mojang compile dependencies and Forge MixinExtras. It reads the two pinned NeoForge archives from the 1.21.1 profile in `packs.lock.json`. No network request or binary translation runs at mod startup as part of the port. Controlify itself may check for native drivers.
4. Run `python universal.py` to include this port in the universal Forge client. The individually packaged 1.21.1 client is in `dist/Forge/<Senses version>/versions/`. For development the nested jars may also be extracted and installed with the adapter in `standalone/`. Use the ported version of YACL or a compatible Forge replacement.

## How it works

The Java adapters implement the Forge mod constructors, event registration, asset reload, screen rendering, HUD, packs and registries. Port.java uses ASM to translate binary-compatible loader references in selected classes at build time. It also adapts virtual keyboard clicks and inventory callbacks to Forge's Minecraft patches and Mixin behavior. Internal package names remain stable for linkage. The port keeps the upstream screens, controller drivers, profiles, key mappings, assets and access transformers. The nested YACL dependency in upstream Controlify is supplied once by the outer jar. Each modified library includes the patches and build inputs under META-INF/port-source and a list of changed classes.

## Checks

An isolated Java 21 client detected a physical Bluetooth DualSense. A separate run with an external YACL copy reached the title and Controlify settings screens and rendered YACL with all three Senses groups using a test profile. A clean bundle reached a single-player creative world and opened the creative inventory. Manual checks still needed include in-world physical input, controller calibration, optional mod integrations and multiplayer. Recheck each new Forge version against real client classes, especially injection signatures, UI events and nested dependencies.
