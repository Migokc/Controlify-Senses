# Controlify Senses is an unofficial add-on

Copyright © 2026 Migokc and Controlify Senses contributors.

The original Controlify Senses code is free software. You may redistribute and modify it under the GNU Lesser General Public License as published by the Free Software Foundation, either version 3 or, at your option, any later version (LGPL-3.0-or-later). It comes without any warranty, including the implied warranties of merchantability and fitness for a particular purpose. The [project repository](https://github.com/Migokc/Controlify-Senses) provides the source and build scripts. The LGPLv3 and GPLv3 texts accompany the code.

Files with separate license notices and third-party components retain their respective licenses.

This independent project is unaffiliated with isXander, EchoEllet, Sony, Mojang, Microsoft or the mod loaders. The loose adapter contains no Controlify or YACL binary. Bundled editions include replaceable copies under META-INF/jarjar. META-INF/senses-inputs.json lists the original downloads and hashes. The unofficial Forge 1.21.1 port changes the loader code and packaging of both libraries. See META-INF/forge-port.txt and META-INF/port-source inside those libraries. Install compatible external jars or use the loose adapter with separate libraries to replace them. No restrictions are imposed on modification of the LGPL libraries or reverse engineering to debug such modifications.

* [Controlify](https://github.com/isXander/Controlify) by isXander and contributors uses LGPL-3.0-or-later. [3.0.1 LTS source](https://github.com/isXander/Controlify/tree/fd816773a67cc41d4fa242911eae4cc6e36bca12) and [4.1.0 source](https://github.com/isXander/Controlify/tree/4.1.0).
* [Controlify Forgified](https://github.com/echoEllet/controlify/tree/2.1.9-mc1.20.1-forge) by isXander, EchoEllet and contributors is an unofficial Forge port under LGPL-3.0-or-later.
* [YetAnotherConfigLib](https://modrinth.com/mod/yacl) by isXander and contributors uses LGPL-3.0-or-later. Sources for [3.6.6](https://github.com/isXander/YetAnotherConfigLib/tree/ae66e4c77c13e4e153da5afb9271ed59a359589e), [3.8.2](https://github.com/isXander/YetAnotherConfigLib/tree/e0c9a70ff09ae14605f7d6ad3578cc3675ac9959) and [3.9.12](https://github.com/isXander/YetAnotherConfigLib/tree/830a955d6e63368ed215a93e33a1c7cd97d05e4d).
* The 1.21.1 Forge port includes [MixinExtras Forge 0.5.0](https://github.com/LlamaLad7/MixinExtras/tree/0.5.0) by LlamaLad7 under the MIT license.
* The Senses jar includes unmodified [SDL 3.4.22](https://github.com/libsdl-org/SDL/releases/tag/release-3.4.22) for Windows x64. Its zlib license and notices are in META-INF/SDL-LICENSE.txt.
* BluetoothReport.java adapts the report layout from [DS5Dongle](https://github.com/awalol/DS5Dongle/blob/main/src/audio.cpp) by awalol and [DS5 BT Haptics](https://github.com/yyusvf/ds5-bt-haptics) by yyusvf. This file is distributed under MPL-2.0. Its source is included in the jar under META-INF/source/dev/senses/BluetoothReport.java with the license in META-INF/MPL-2.0.txt.
* The Windows x64 Opus library comes from [LWJGL Opus 3.4.3](https://repo.maven.apache.org/maven2/org/lwjgl/lwjgl-opus/3.4.3/). The Opus license and copyright notice are included in META-INF/Opus.txt.
* The LGPLv3 and GPLv3 texts accompany the bundles and packs. Minecraft, Forge, NeoForge, Presence Footsteps and Sound Physics Remastered are not redistributed in the Senses jar.
