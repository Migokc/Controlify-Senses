<img align="right" src="src/pack.png" width="100" height="100" alt="Controlify Senses icon">

# Controlify Senses

**DualSense support for Minecraft Java Edition on Forge and NeoForge.**

Walk from wool onto gravel and feel the change in the grips. Mine stone with your fist, then switch to a pickaxe and feel R2 ease up. Controlify Senses uses the sounds Minecraft actually plays, so a resource pack can change how a block feels.

> **Windows x64 · USB and Bluetooth**<br>
> Download **0.5.8** for [Forge](https://github.com/Migokc/Controlify-Senses/releases/download/v0.5.8/controlify-senses-0.5.8-forge.jar) or [NeoForge](https://github.com/Migokc/Controlify-Senses/releases/download/v0.5.8/controlify-senses-0.5.8-neoforge.jar). Install **one** jar in your instance's `mods` folder. It includes Controlify and YACL and selects your Minecraft version automatically.

For legacy NeoForge 1.20.1, use the Forge jar. On NeoForge 26.1 and 26.1.1, remove any separate Controlify 4.1 jar and use the bundled version. [Installation guide](GUIDE.md#install) · [All releases](https://github.com/Migokc/Controlify-Senses/releases)

[Setup and settings](GUIDE.md) · [Supported versions](#supported-versions) · [Server setup](#analog-bows-and-multiplayer) · [Report a bug](https://github.com/Migokc/Controlify-Senses/issues/new)

## What the controller does

| Feature | In Minecraft |
| --- | --- |
| HD haptics | Feel individual footsteps, mining hits, damage, swimming strokes, thrown items and ender pearl arrivals. Elytra wind builds with speed. Blasts and thunder fade with distance. |
| Adaptive triggers | Pull through the resistance to swing a weapon or fire a loaded crossbow. Mining follows break time. [Shields raise at 60% and lower at 50%](GUIDE.md#trigger-travel) when blocking is available. |
| Controller speaker | Hear player sounds such as taking damage, landing and equipping armor. Music stays on your usual audio device. |
| Lightbar and player LEDs | [Context lighting](GUIDE.md#context-lighting) follows health, furnace fuel, brewing progress and liquid colors. Pause fades the lightbar to black over half a second. Set the player LEDs separately. |
| Touchpad | Point anywhere on the pad to reach the corresponding spot on the screen. Touch works even in menus where Controlify's virtual mouse is disabled. The fading cursor trail is optional. |

[Controlify](https://github.com/isXander/Controlify) handles buttons, movement and menus. Senses adds its settings under **Controlify → Advanced → Senses**. Try **Speaker & grip test** or **Preview lights** before entering a world.

Senses pauses automatic feedback when Controlify switches to keyboard and mouse. Use the DualSense again to resume, or enable **Mixed Input** in Controlify to keep feedback active while switching devices.

## Supported versions

| Loader | Minecraft Java Edition |
| --- | --- |
| Forge | 1.20.1, [1.21.1](port/forge1211/README.md) |
| NeoForge | 1.20.4, 1.20.6 |
| NeoForge | 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11 |
| NeoForge | 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 |

The client targets one **DualSense or DualSense Edge**. Testing so far has focused on the standard DualSense. Bluetooth behavior can vary by adapter. NeoForge 26.4 uses a beta loader.

## Build from source

Install **Python 3.12** and **JDK 25** on Windows. Prepare the [Forge 1.21.1 development libraries](port/forge1211/README.md#build) for the port step. Make sure `python`, `java` and `javac` are on your PATH. From the repository root, run these commands in PowerShell.

```powershell
python build.py build
python build.py test
python forge1211.py
python tools/check_selection.py
python universal.py
```

The first build downloads pinned dependencies and checks their hashes. The port step adds Forge 1.21.1. The final command packages all 17 targets into two offline client jars. It verifies each target against the original build, checks cache reuse and tests recovery from a corrupt cache.

### Install your build

1. Open `dist/Forge/<mod-version>/` or `dist/NeoForge/<mod-version>/`. Copy the **single jar at the top of your loader’s folder** into `mods`. Replace any older Senses jar. The loader selects your Minecraft version automatically. For legacy NeoForge 1.20.1 use the Forge jar.
2. Connect by USB with the controller's four-channel audio device enabled, or pair over Bluetooth and unplug USB. Close DSX and other tools that control the same pad. Keep Minecraft audio on your usual speakers or headphones.
3. In Controlify, enable **HD Haptics**. If Senses manages your triggers, turn off Controlify's **Trigger Effects** where available.

Both jars include Controlify and YetAnotherConfigLib (YACL). An existing compatible copy of either mod can stay installed. Keep at most one external jar per mod, built for your loader and Minecraft version. See [how automatic selection works](GUIDE.md#automatic-version-selection).

For Modrinth, import the matching `.mrpack` from the build's `modrinth/` folder into a new instance. The `standalone/` adapter is for custom setups with separately installed dependencies.

## Analog bows and multiplayer

All controller feedback works with a client-only installation. **Analog bow draw requires server support.** Singleplayer includes it automatically.

On a dedicated server, install the matching loader's jar from the build's `server/` folder. Players without Senses can still join. The server needs no controller, Controlify or YACL.

Hold L2 halfway to cap a shot at 50% power. Release quickly to shoot or ease off slowly to cancel. Squeezing fully still takes the usual 20 ticks to reach full power. Servers without Senses use vanilla bow behavior. To disable analog draw on a Senses server, set `analogBow=false` in `config/controlify-senses-server.properties` and restart.

## Optional integrations

- [Presence Footsteps](https://modrinth.com/mod/presence-footsteps-forge) supplies extra footstep sounds for the grips.
- [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered) supplies room and filtering data for an approximation of the game's reverb.
- [Diegesis stations](GUIDE.md#hands-on-mods-and-diegesis) support the virtual cursor and grip feedback in Hands-On Delight, Vanilla, Furniture and Let's Do. Use motion to [toss food in the skillet](GUIDE.md#hands-on-delight-skillet), stir with roll and pitch or perform [board gestures](GUIDE.md#hands-on-delight-board-gestures). [Extra stations](GUIDE.md#extra-stations-and-world-interactions) add rolling pins, a dough cutter and a cocktail shaker.
- [Hands-On Fishing](GUIDE.md#hands-on-fishing) lets you hold L2 and flick the controller to cast. Feel nibbles and fish runs through the grips and line tension while reeling.
- [Hands-On Alchemy](GUIDE.md#hands-on-alchemy) adds a Diegesis interface to the Alchemist Cauldron from Iron's Spells 'n Spellbooks. Grab the rod to stir with roll and pitch, feel the rod move through the liquid and see the brew color on the lightbar.

Install these mods separately on compatible versions.

## Feedback and credits

When [reporting an issue](https://github.com/Migokc/Controlify-Senses/issues/new), include the Minecraft, loader and Senses versions, your controller model, USB or Bluetooth, and steps to reproduce. Include relevant `[Controlify Senses]` log lines after removing personal details.

This is an independent project, unaffiliated with Controlify, Sony, Mojang or Microsoft. See the [design notes](DESIGN.md) for implementation details.

## License

Controlify Senses is licensed under the [GNU Lesser General Public License, version 3 or later](LICENSE) (`LGPL-3.0-or-later`). The LGPL incorporates the [GPLv3 terms](licenses/GPL-3.0.txt).

[`BluetoothReport.java`](src/main/dev/senses/BluetoothReport.java) remains under [MPL-2.0](licenses/MPL-2.0.txt). Bundled libraries and other third-party material retain their own licenses. See [NOTICE.md](NOTICE.md) for attribution, sources and exceptions.
