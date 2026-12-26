# Controlify Senses guide

[Project overview and build instructions](README.md) · [Supported versions](README.md#supported-versions)

## Install

1. Pair the controller with Windows and unplug USB for Bluetooth, or connect by USB and leave the four-channel playback device enabled. Keep your speakers or headphones selected for Minecraft.
2. Download **one** client jar for your loader from [GitHub Releases](https://github.com/Migokc/Controlify-Senses/releases). Copy it to `mods` and replace older Senses jars. For legacy NeoForge 1.20.1 use the Forge jar. If you built from source, use the jar directly inside `dist/Forge/<mod-version>/` or `dist/NeoForge/<mod-version>/`, or import the matching `.mrpack` from the `modrinth/` subfolder into a new instance.
3. Configure movement and buttons in Controlify. Leave Controlify vibration and **HD Haptics** on for inventory and menu feedback. Disable its **Trigger Effects** if present when Senses handles the triggers. Check Steam Input or DS4Windows if Windows only exposes an Xbox pad.
4. Enter a world. Walk on different materials, mine a block, and draw a bow. Look for `[Controlify Senses]` and either `Bluetooth HID opened` or `Quad audio: true` in the log. Opening a menu releases the triggers and stops gameplay audio. Configured lights, menu clicks and station feedback can continue. Focus loss and normal exit release the effects.

All feedback features work with a client-only install. Analog bow draw requires server support. A compatible standalone copy of YACL or Controlify can take precedence over the nested mod. Keep one external copy at most per mod ID. Use the build for the same loader and Minecraft version. A NeoForge YACL jar cannot replace a Forge build. Avoid listing these embedded dependencies as required downloads in mod managers. The `standalone/` subfolder holds the adapter for custom setups with separately installed dependencies. Releases before 0.4.0 contain only this adapter.

## Switching input devices

When Controlify switches to keyboard and mouse, Senses releases the adaptive triggers, stops speaker and grip effects, and gives up control of the lights. Menu and station cues also pause. Use the DualSense again to resume. Touching the pad in a menu can switch you back to controller input.

Turn on **Mixed Input** in Controlify to keep feedback active while using the keyboard or mouse alongside the selected DualSense. The **Speaker & grip test** and **Preview lights** buttons still work when clicked with a mouse.

## Trigger travel

With **Adaptive triggers** enabled, a light pull lets you feel the resistance before a swing or shot. Reach the press point to act, then ease back to the release point to reset the trigger. A shield stays up between the two points once raised.

| Action | Press | Release |
| --- | ---: | ---: |
| Shield, sword, spear melee, loaded crossbow | 60% | 50% |
| Axe swing | 70% | 60% |
| Mace swing | 80% | 70% |

Bind attack and use directly to R2 and L2. If you reverse them, enable **Swap L2 and R2** in Senses. The thresholds apply to the selected DualSense. Keyboard, mouse, bow draw and weapon charging keep their own controls.

With a shield in your offhand, aim a hoe at stone and then at tillable dirt. The trigger should stay stiff on stone and relax when the hoe can till. Shovels check for paths and lit campfires. Minecraft versions that prioritize the shield may require sneaking to use the tool.

## Automatic version selection

The universal jar is a loader service. Leave it in `mods` and start Minecraft normally. It reads the Minecraft version from the loader, reconstructs one matching bundle offline and saves it in `.controlify-senses/` inside the instance. Later launches check the file against its expected hash before reusing it. Removing this cache while the game is closed is safe. Never copy the cached file into `mods`.

On Minecraft 26.1 and 26.1.1, the universal NeoForge jar selects Controlify 3.0.1. Early NeoForge builds lack the `TagsUpdatedEvent.ClientPacketReceived` event used by Controlify 4.1. If you have a separate Controlify 4.1 jar on these releases, remove that copy and use the bundled version. Minecraft 26.1.2 continues to use Controlify 4.1.

The loader resolves Controlify and YACL by mod ID. A JarSelector warning ending with **Using Mod File** for an existing dependency indicates that the loader selected the installed copy. Senses leaves your files untouched. Incompatible external versions and multiple loose copies can still cause a loader error. If so, update the external mod or use the bundled copy.

If a launcher rejects early loader services, remove the universal jar and use only the matching client jar under `versions/`. Never install both forms at once. The server build is unchanged.

## Analog bows and server installation

In singleplayer the client bundle includes the integrated server hook. On a dedicated server open the local `dist/Forge/` or `dist/NeoForge/` directory after [building the mod](README.md#build-from-source), select the Senses version and copy **one** jar from its `server/` subfolder to the server's `mods` directory. The small server jars cover the same Minecraft versions as their corresponding clients. The server needs no controller, SDL, YACL or Controlify. Players can join without Senses.

The first launch creates `config/controlify-senses-server.properties` with `analogBow=true`. To disable the feature, set it to `false` and restart. A server without the matching channel, including a server with analog bows disabled, gets ordinary vanilla shots. Clients can also turn off **Advanced → Senses → Analog bow**.

With a vanilla bow, drawing starts at **5% travel** on the use trigger (normally L2). Once started, the draw stays active until you drop below 3%. Interactions such as opening a chest still use the normal button threshold.

**Let go quickly to fire, or ease off slowly to lower the bow without shooting.** A quick release takes about 120 ms or less. Hold at halfway for a 50% power limit. If you lower the draw to a new position, hold it steady for about a tenth of a second before releasing quickly. Full power still requires the normal 20 ticks. The server limits shots to the power earned by the draw. Crossbows, tridents and ordinary mouse shots retain their usual behavior.

## Bluetooth

Replace the old Senses jar and keep your existing settings. Connect a single real Sony controller before starting the game. Close DSX and other utilities controlling the pad. Senses uses the Bluetooth HID connection directly, without a virtual audio device, USB bridge or extra driver.

In **Controlify → Advanced → Senses / Sound & haptics**, choose **Bluetooth audio**. Full is the default. Haptics only reduces traffic if you experience stutters. Off retains wireless triggers and lighting. USB and Bluetooth use the same mixer levels. Legacy `btGain` values are ignored pending a controlled comparison. The speaker and grip preview separates two notes from a later grip pulse. Set the speaker to zero or choose Haptics only to isolate the actuators.

Starting in 0.4.1, Senses can play Controlify's own HD clips over Bluetooth. Look for `Controlify HD haptics connected over Bluetooth` in the log. The Bluetooth warning is skipped only for a controller with a working Senses HD connection. If Bluetooth audio was Off when the controller connected, select Full or Haptics only, save and reconnect the pad. Keep Controlify's HD haptics enabled.

One Windows DualSense test confirmed speaker notes and two separate grip intensities. In Forge 1.21.1 the tester also felt Controlify's navigation clicks over Bluetooth with the speaker disabled. Other adapters, DualSense Edge and in-game wireless timing remain experimental. The controller headset jack and microphone are outside this integration.

## Tune the controller

Open your controller's **Advanced** tab in Controlify and scroll to **Senses**. On Controlify 4 the mod adds a dedicated Advanced tab. Press **Speaker & grip test** to try two soft notes and a short grip pulse, or **Preview lights** to try the selected colors for three seconds. The previews use pending edits. Save the screen to apply them to gameplay. Settings are shared across profiles.

Upgrading from 0.1.0? Replace the old Senses jar. Music stays on your main audio output and the former `music` property is ignored. The speaker defaults to 24%. Senses requests the built-in speaker while playing and the headset route in menus. Set **Player speaker** to zero if you use the controller's headphone jack. For manual edits use `config/controlify-senses.properties` in your instance and restart.

| Property | Default | Effect |
| --- | --- | --- |
| `haptics` | `0.48` | Output level for impacts, footfalls and weapon cues. Set to 0 to silence the actuators. |
| `speaker` | `0.24` | Player sounds including hurt variants, falls, eating and equipment. |
| `bluetooth` | `Full` | Full, Haptics only or Off. Only applies over Bluetooth. |
| `bass`, `sharpness` | `0.50` each | Low-frequency emphasis and attack detail. |
| `damage`, `steps`, `blocks` | `0.80`, `0.72`, `0.85` | Individual grip levels. |
| `water`, `throwables` | `0.75`, `0.85` | Water entry, swimming and bubble columns, and thrown items including pearl arrivals. |
| `fishing` | `0.80` | Grip feedback from your own Hands-On Fishing line. |
| `castGyro` | `0.50` | Fishing gyro sensitivity. Set to zero to use timed casts. |
| `stationCursor`, `stationGyro`, `stations` | `true`, `0`, `0.80` | Automatic virtual cursor, motion sensitivity and grip feedback at Diegesis stations. |
| `trackpad`, `trail` | `1`, `true` | Absolute trackpad pointing and fading cursor copies. Existing positive sensitivity values enable pointing. |
| `analogBow` | `true` | Allow trigger-controlled draw on supported servers. |
| `flight`, `blasts`, `lightning` | `0.55`, `0.85`, `0.80` | Elytra wind, explosive impacts and thunder. |
| `mining` | `1.0` | Scales resistance. Targets taking six ticks or less have no mining force. |
| `suppress` | `true` | Filter overlapping Controlify gameplay rumble when Senses has a working audio stream. |
| `mode`, `dots` | `Unchanged` | Lightbar animation and player LED pattern. Health mode reflects current health and the bar flashes on damage. |
| `color`, `accent`, `brightness` | `#269CFF`, `#FF422D`, `0.55` | Base color, low-health color and lightbar intensity. |
| `reverb` | `0.55` | Amount of the approximate reverb tail driven by Sound Physics Remastered. |
| `keepFullscreen` | `true` | On Windows with GLFW, keep a fullscreen window from minimizing automatically when it loses focus. |
| `triggers` | `true` | Apply adaptive trigger reports. Use false to let another mod handle triggers. |
| `swapTriggers` | `false` | Default attack is R2 and use is L2. Enable this if you swapped those bindings. |
| `debug` | `false` | Log matched sound IDs, routing and room values. |

Gains run from 0 to 1. Start low. Use the game's existing sliders to control which sounds play. The USB audio device must expose four channels. The bridge refuses ambiguous matches and never sends PCM to a generic default audio device. Use a single controller.

### Menu trackpad

With a DualSense selected in Controlify, touch the pad to point at the corresponding location on the entire Minecraft screen. The center points to the center and the corners reach the screen edges. Lifting and touching a new spot moves the cursor there. Use the virtual mouse click binding to select or drag. Touch can activate the cursor even where you turned off virtual mouse in Controlify. Lift your finger and use the D-pad or left stick to return to the screen's usual controls. Senses never edits the saved list of cursor-enabled menus.

Adjust **Menu trackpad** and **Cursor trail** in **Advanced → Senses → Controls & vibration**. During touch navigation the trail stores one position per rendered frame, including stationary frames. Each copy fades over 125 ms. The buffer holds at most 64 samples and resets when leaving the screen.

### Context lighting

Choose **Advanced → Senses → Lightbar → Context**. The lightbar follows health and damage during play. Opening Pause fades it to black and resuming fades it back. Screen changes use a **0.5-second sine ease-in-out**. If you switch screens during a fade, the next fade starts at the color you see. Damage flashes immediately in both Health and Context modes and fades with Minecraft's hurt timer. Fuel, brewing and liquid colors keep their own timing within each station. **Player LEDs** stay independent.

| Screen or station | Lightbar at full brightness |
| --- | --- |
| Furnace, smoker or blast furnace | Both vanilla and Hands-On menus follow the vanilla flame meter. Orange (`#ff4a00`) fades toward black as the current fuel burns, even between items or with an empty input slot. New fuel restores orange. The light turns dark gray (`#171717`) when the flame goes out. |
| Crafting table, crafting bowl or cutting board | Dark brown (`#160a03`) |
| Hands-On cooking pot, mixing bowl, melting pot, vat or Alchemist Cauldron | Matches the visible liquid. Empty pots are dark brown and empty cauldrons are dark plum. |
| Chiller, oven and palm bar | Ice blue for the chiller, stove orange for the oven and coral for the palm bar. |
| Brewing stand | Deep purple when idle. Violet shifts toward mint as the brew progresses. |
| Inventory and storage | Gray |
| Anvil and smithing table | Steel blue |
| Trading, enchanting and fishing | Emerald green, violet and deep blue respectively |

Other Diegesis stations default to teal. Unrecognized menus use your base color.

### Hands-On mods and Diegesis

Install [Diegesis](https://modrinth.com/mod/pyljrXOa) and your chosen station mods separately. Match the loader and Minecraft version for each dependency. None of the station mods are bundled.

| Station add-on | Also install | Examples of feedback |
| --- | --- | --- |
| [Hands-On Fishing](https://www.curseforge.com/minecraft/mc-mods/hands-on-fishing) | Install Fishing and Diegesis on the client and server | Fitting rod parts, nibbles, strikes, running fish and line breaks |
| [Hands-On Vanilla](https://modrinth.com/mod/handson-vanilla) | No extra content mod | Slot changes, anvil hits, grindstone use, page turns and pattern selection |
| [Hands-On Delight](https://modrinth.com/mod/handson-delight/) | Farmer's Delight | Stirring, cuts and skillet tosses |
| [Hands-On Alchemy](https://www.curseforge.com/minecraft/mc-mods/hands-on-alchemy-irons-alchemist-cauldron) | Iron's Spells 'n Spellbooks | Stirring, splashes, bottle fills and page turns |
| [Hands-On Furniture](https://modrinth.com/mod/handson-furniture) | [MrCrayfish's Furniture Mod Refurbished](https://www.curseforge.com/minecraft/mc-mods/refurbished-furniture) and Framework | Doors, storage and controls |
| [Hands-On Let's Do](https://modrinth.com/mod/handson-letsdo) | A supported Let's Do mod and its dependencies, for example Farm & Charm and Architectury | Turning a crank, pressing, drawing liquid and pouring |

1. Open **Advanced → Senses** and leave **Station cursor** on. The Controlify virtual mouse can be used with the stick alone. To add motion, try **Station gyro** at **35%** and save. Higher values move the board tool, ladle and skillet farther for the same hand movement. A small noise filter stays active at every setting. Station gyro defaults to zero and requires a controller with gyro available to Controlify.
2. Focus the cooking pot and grab the ladle with Controlify's virtual mouse click. Roll the controller side to side and tilt its nose up and down to trace a circle. Turning left or right (yaw) has no effect on stirring.
3. At the cutting board, aim with the stick or touchpad. Gyro activates as soon as the tool appears. Keep aiming at the mark and use the motion below. With **Station gyro** above zero and a gyro controller active, use motion for board strokes, stirring and skillet tosses. Buttons still grab and release tools, move ingredients and assemble dishes. With mixed input off, switching to keyboard and mouse restores normal station controls. Set **Station gyro** to **0%** to use clicks and cursor controls on the controller too.
4. Adjust **Station feedback** to feel stirring, cuts, skillet tosses, pouring and controls. The cooking pot and Alchemist Cauldron use brown noise that grows with the actual stirring speed up to the station's swirl limit. The knife uses the cutting sound played by Farmer's Delight, so muting that sound also mutes the cutting feedback.
5. Enable Controlify's **HD Haptics** for inventory navigation. Moving across slots in the Diegesis inventory drawer requests Controlify's own navigation cue. Moving within a single slot should stay quiet.

#### Extra stations and world interactions

These stations appear when you install the matching content mod and its Hands-On integration. Use the cursor to select a tool. With **Station gyro** enabled, use the following motions while holding it.

| Station | Motion | Grip feedback |
| --- | --- | --- |
| Extra Delight mixing bowl | Grab the spoon and trace a circle with pitch and roll, as with the cooking pot. | Brown noise follows the spoon's speed. |
| Extra Delight dough shaping | Pick up the pin and tilt forward and back. Once the sheet is ready, select the cutter, aim with the stick or touchpad and tip the controller down. Lift between cuts. | Rolling texture follows progress. A short tap confirms a cut. |
| Ube's Delight baking mat | Hold the rolling pin and tip forward and back across the mat. | Rolling texture and a pulse when the roll is submitted. |
| Beach Party palm bar | Grab the shaker and alternate quick up and down tilts or left and right turns. | The contents rattle on counted reversals, followed by a softer pour. |

The melting pot and vat give small pulses for bubbles and dips. The chiller gives a short pulse for the tray. **Station feedback** also controls petting, item frame placement and rotation, and dressing or undressing armor stands in Hands-On Vanilla. To pet an animal, use an empty main hand and follow the mod's usual interaction rules.

#### Hands-On Alchemy

For Alchemy 1.1.0 with Diegesis beta.29 or beta.30, Senses calls Alchemy's drawer layout functions for the extra inventory rows. Alchemy's older hotbar hook can still log a warning at startup.

Use an empty hand to open the Alchemist Cauldron. Aim with the stick or touchpad to move ingredients, use bottles and browse the recipe book. Alchemy keeps its usual automatic or manual stirring rules.

With **Station gyro** above zero, grab the stirring rod with the virtual mouse. Tap to pick it up and tap again to let go, or hold the button and release it when done. Roll left and right and tip the controller forward and back to trace a circle. Motion follows your view of the pot and stops when you let go. At **0%**, the cursor steers the rod.

The grips follow the rod's speed in the liquid. Splashes, bottle fills, page turns and brewing effects use Alchemy's own sound cues. Adjust **Station feedback** to change their strength.

#### Hands-On Delight skillet

Hold the interaction button on the **handle** to lift the skillet slightly above the stove. Turn left or right to swing the pan, tilt the controller nose up or down to tip it, or roll the controller to lower one side. Flick the nose upward to toss the food. **Keep holding the handle** for more flips. Lower the nose or pause briefly, then flick up again after the skillet's normal cooldown. Sliding or lifting the controller without rotating it has no effect.

The pan smooths out small jolts and holds its angle when you stop rotating. Release the handle and the pan eases back onto the stove over a quarter second. You can grab it again mid-return. With open space below, the pan can swing as far down as it can to either side. A stove, slab or other block stops the rim or handle at its collision surface.

At a block or rotation limit, keep turning the controller to push the skillet back against the spring. As the pan moves back, it can turn up to about 9° farther where the rim and handle have room. You can still tilt or roll the skillet while pressing sideways against a wall. Hold the controller still to keep the angle, or ease back to release the pressure gradually. Faster block impacts give a sharper initial rebound. These movements are local to your station view. Hands-On Delight handles the actual toss.

Both grips give a short tap when the skillet hits a block. Faster hits feel stronger. Holding the pan against a block stays quiet. The built-in rotation limits have only a visual rebound.

The grips also follow the skillet's actual sizzle sound. Tossing food mutes the sizzle in the grips while Minecraft keeps playing the sound normally. A **75 Hz** pulse hits both grips when the food lands and fades over **280 ms**. The sizzle resumes immediately at its normal strength when the toss animation ends. Sizzling and landing also work with button controls when **Station gyro** is zero. **Station feedback** adjusts all three effects.

#### Hands-On Delight board gestures

The recipe determines the action, so the same tool can use different motions. For a two-part gesture, start the second motion promptly and finish it within 1.2 seconds of the first. Hiding the tool or leaving the station clears the gesture.

| Action | Motion |
| --- | --- |
| Cut | Tilt the nose down. Lift it to prepare the next cut. |
| Chop (axe) | Lift the nose first, then swing down. |
| Strip (axe) | Use the same downward stroke and lift as the knife. The grips play a continuous 200 ms white-noise scrape while the axe slides down the bark. |
| Smash | Flick the nose down quickly, then lift to reset. |
| Dig | Tip down, then scoop up. |
| Pry | Tilt the nose up, then lower to reset. |
| Snip | Sweep the nose briefly left or right along the cutting line. Return to center to reset. |
| Split (axe) | Lift the nose a little higher than for Chop, then swing down. |
| Grate | Sweep the nose left or right and back in one motion. |

Split and grate require a Hands-On Delight version with those actions. At zero sensitivity the station keeps its usual mouse controls. Other mods using Diegesis' shared screen inherit the cursor.

### Hands-On Fishing

Sneak and use a rod blank to fit parts. The station cursor and **Station feedback** apply during assembly.

With a rigged rod in either hand, hold the **Use trigger** (normally L2) and aim with the stick. Flick forward, or draw to one side and swing back across. The rod follows your wrist. The hook launches automatically as the swing stops, even if you keep L2 held. Both swing speed and how sharply you stop affect distance within the limits of your pole or reel. A small rebound is fine.

Release before starting the fling to cancel. Once the fling is underway, you can let go during the stroke or keep holding through the stop. Release and press again to strike or reel.

**Fishing gyro** in Advanced starts at 50%. Set it to zero for timed casts. Motion casting uses the hand casting channel in Hands-On Fishing 1.2.0. Keyboard and mouse, older versions without that channel and controllers without gyro keep timed casting. Hold Use to charge and release to cast.

The use trigger relaxes while you wait. Light taps mark individual nibbles. A stronger tug means the fish took the bait. With a spoon, release use and press again to strike.

During a fight, reeling resistance follows the tension sent by the mod. Release use to free the trigger. Grip pulses continue when the fish runs. Senses never hooks a fish or reels for you. Adjust **Advanced → Senses → Sound & haptics → Fishing** for the grip cues. The general **Adaptive triggers** switch controls resistance. The vanilla rod throw sound still uses the existing throwable sound setting.

### Returning to Minecraft on Windows

**Advanced → Senses → Keep fullscreen** changes the [GLFW auto-iconify setting](https://www.glfw.org/docs/3.3/window_guide.html#window_attribs) while fullscreen. Turn it off to restore automatic minimization. Other applications can still take focus. Senses never switches focus back or changes the game’s pause setting.

USB speaker and grip audio reopen when you return after at least three seconds away. A missing four-channel device, failed write or stalled queue triggers a retry every two seconds. Senses waits for one matching DualSense audio device and leaves other audio outputs alone. If the issue persists, check the log for `USB audio retry` and `Quad audio: true` after reconnecting.

## What to try

* Walk on wool, gravel, wood and stone. Short sounds use the decoded sample Minecraft selected, including resource-pack variations, with pitch, gain, alternating grip emphasis and low-frequency filtering. Install [Presence Footsteps Forge](https://modrinth.com/mod/presence-footsteps-forge) separately on a compatible version. Both `presencefootsteps` and `presencefootstepsmono` are recognized.
* Compare the same block with a fist, a pickaxe and an enchanted pickaxe. Mining resistance begins only while the attack trigger is pressed and Minecraft is breaking the targeted block. Each eligible hit and break starts its own waveform. Instant, creative and unbreakable targets get no mining force.
* Equip an offhand shield. The use trigger should resist over stone and relax when you can open a chest, eat or trade. An axe frees it when you can strip a log, scrape oxidation or remove wax. Some Minecraft versions give the shield priority unless you sneak. Conditional modded interactions can defer resistance until the shield rises.
* Swords, axes, maces and spears give the attack trigger their own resistance whether you aim at air, a block or an entity. Once you start mining, resistance follows the block's break time. Bow and crossbow draws, trident throws, spear charges and fishing work without an entity under the crosshair.
* With [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered) installed, compare a tunnel to a field. Senses reads the source's four reverb sends, direct gain and direct cutoff. The controller gets a filtered approximation. The original OpenAL mix stays intact.
* Compare fall damage, drowning and fire damage in a test world. Listen for the actual clips and feel the impact pulse. Check the inventory still has its normal feedback. Compare leaves, bare-hand stone and a pickaxe on the same stone.
* Glide with an elytra and accelerate to feel wind build in the grips. Nearby explosions, firework blasts, thunder and lightning impacts follow the selected sound clips with distance falloff. Sound-based effects depend on the corresponding game audio being enabled.
* Dive into water, swim and enter a bubble column. Expect a stronger splash and alternating strokes. With duplicate rumble suppression enabled, Senses filters Controlify's water impact while its own water feedback is active.
* Throw eggs, snowballs, potions and ender pearls. The grips follow your throw sounds. A pearl arrival uses the teleport sound when available. On versions with silent arrivals, a server position update after your pearl throw can trigger a short fallback pulse. Other server corrections during flight can fool this detection. Modded items with unconventional sound IDs may need their own mapping.

### Known limits

In multiplayer, hit another player and listen for your own attack sounds. Their hurt sound should stay on the game audio. Senses checks the source entity when available. For sounds with coordinates only, it compares nearby player positions and checks your recent actions. Hurt sounds without an owner need a matching local damage event. Overlapping players and delayed server sounds can still be ambiguous. Explosions and thunder remain shared world effects.

Custom audio engines that bypass Minecraft's channels cannot be captured. The static sound copy is limited to the first two seconds of signed 16-bit mono or stereo audio. Speaker routing cannot recover a previous custom controller route. The trigger profiles assume default or swapped controls. Controlify and the controller firmware can override effects. Controlify 2 and 3 group multiple effects together, so the vibration filter also checks the calling method. A fork that renames these methods can still produce duplicate rumble.

## Build and verify

Use Python 3.12 and JDK 25 on PATH. The build targets Java 17 bytecode, allowing one implementation to span the older and newer runtimes. Minecraft itself needs the Java version appropriate for the selected release.

```powershell
python build.py build
python build.py test
python forge1211.py
python tools/check_selection.py
python universal.py
python build.py probe
```

Run the hardware checks only with a controller you intend to test. The optional commands `python build.py bluetooth-test` and `python build.py grip-test` send real effects to a paired Bluetooth controller. The first plays two notes followed by a pulse. The second sends two pulses with the speaker disabled.

The build checks SHA-256 hashes for compile dependencies and the Windows SDL and Opus runtimes, compiles both loader adapters and assembles 16 upstream bundles and packs. Run `python forge1211.py` to add the Forge 1.21.1 port after [preparing its build dependencies](port/forge1211/README.md). Run `python tools/check_selection.py` to exercise the real JarJar dependency selectors on the built jars. Dependencies are cached under `.work`. The test runner uses Java assertions with `-ea` so the PCM and report checks run without a game, hardware, or an additional test framework. The optional Windows probe initializes SDL, checks for one Sony pad and one quad endpoint, and opens a silent stream when both exist. It simulates 3.2 seconds of focus loss and checks audio availability on return. It sends no speaker or trigger commands. Java 25 may print a native access warning for JNA.

[TransformCheck](tools/TransformCheck.java) is an additional offline integration test. See [the runner](tools/transform.py) for inputs. It applies Sponge Mixin to actual client, loader and optional sound-mod bytecode without starting a world. Game jars are local test inputs and are never packaged.

Version 0.5.0-alpha adds the two universal client jars. In isolated launches, Forge 1.20.1 reached Controlify with no external dependencies and with external Controlify. Forge 1.21.1 reached a Minecraft screen with external YACL. NeoForge 1.21.1 reached a Minecraft screen with both external dependencies. A separate NeoForge 26.4 discovery test used FancyModLoader 13.0.0 with a simulated launch context and resolved all three mod IDs exactly once in each of those four configurations. It did not start a Minecraft world.

In 0.4.3-alpha, a Forge 47.4.10 client on 1.20.1 loaded Hands-On Vanilla 1.5.0, Furniture 1.4.0, Let's Do 1.3.2 and Delight 1.9.1 together with Diegesis 1.0.0-beta.28. The launch verified the station hooks and a reversible GLFW attribute change. A separate silent USB probe reopened the DualSense quad stream after simulated focus loss. Actual focus interruptions, station interactions and physical effects need gameplay testing.

In 0.4.2-alpha an isolated Forge 1.21.1 integrated server received simulated bow pressures. The half-power shot measured 1.50 blocks per tick, a regular full draw 2.99, and a full-pressure five-tick shot 0.57. Disabling the server option restored a vanilla shot at 3.02 for the same half-pressure test. These checks used simulated pressure. Dedicated network play and physical input still need testing.

In 0.4.1-alpha, a Forge 47.4.10 client on 1.20.1 loaded the bundle with Hands-On Delight, Diegesis and Farmer's Delight. It loaded the station hooks and rendered a cursor trail using simulated positions. The 0.4.2 changes to absolute touch positioning, light initialization and flight feedback still need hardware testing.

In 0.4.0-alpha, Forge 47.4.10 recognized Senses pack metadata on 1.20.1. The Forge 52.1.22 port opened Controlify and rendered a YACL controller profile with all three Senses groups using a test controller and an external copy of the ported YACL. A separate launch detected a physical Bluetooth DualSense.

Version 0.2.0 bytecode checks covered Forge 1.20.1, legacy NeoForge 1.20.1, NeoForge 1.21.1 and NeoForge 26.4 with the matching Controlify and YACL jars. The legacy 1.20.1 NeoForge loader still uses Forge APIs, so use the **Forge** Senses jar there. The checks cover injection sites. In-game menus, physical output and compatibility with other mods still need playtesting. Some isolated runs reported absent optional classes and unrelated superclass metadata. See [design and licensing notes](DESIGN.md) and [third-party notices](NOTICE.md).
