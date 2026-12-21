# Design and distribution notes

## Game references

[Deathloop's designers](https://blog.playstation.com/2020/11/23/immerse-yourself-in-deathloop-on-ps5-with-the-dualsense-controller/) describe distinct sensations for rough terrain and snow, weapon-specific resistance and local speaker cues. Minecraft already chooses a material-specific clip at each footfall or mining hit. Capturing that clip preserves the cadence, pitch and texture selected by the game. The controller speaker mirrors nearby player cues including hurt, falls, eating and equipment sounds. Each layer plays independently. A separate damage pulse watches health and the hurt animation, with a two-tick debounce.

[Horizon Forbidden West's developers](https://blog.playstation.com/2021/10/25/horizon-forbidden-west-master-aloys.-new-abilities/) describe changing tension and a cue at full draw. Senses adds a short 132 Hz bow cue at tick 20 and a lower 82 Hz trident cue at tick 10. Use-side resistance follows the active stack after Minecraft resolves the interaction. A shield in the other hand stays idle while eating or opening a container. Crossbow resistance follows loading and releases when loading ends. Attack profiles, including axes, are independent. Mining resistance scales force and the point where it engages using the current block's destroy progress per tick. Breaks of up to six ticks are free. The remaining bands end at 10, 15, 22, 31, 43 and 70 ticks, reaching force 7 above 70. This lets a tool upgrade change the feel without a hand-maintained hardness table.

[Controlify's existing presets](https://github.com/isXander/Controlify/blob/4.1.0/src/main/resources/assets/controlify/controller/contextual/trigger_effect/in_game.json) include bow and crossbow effects. [Forgified](https://github.com/echoEllet/controlify/tree/2.1.9-mc1.20.1-forge) ships an older driver. The common implementation builds feedback, weapon and vibration reports so both families can use the same tuning. The presets are implemented independently. Controlify supplies input mapping in the pack.

## PC output

[Sony's PC guidance](https://www.playstation.com/en-us/pc/pc-accessories/) recommends USB for full feature coverage. [SDL3's controller test](https://github.com/libsdl-org/SDL/blob/release-3.4.22/test/testcontroller.c) demonstrates speaker selection and effect reports. [SDL audio streams](https://wiki.libsdl.org/SDL3/SDL_OpenAudioDeviceStream) support queued playback and format conversion. Minecraft supplies JNA. Senses reuses a loaded SDL3.dll where possible and otherwise extracts its pinned Windows runtime. No external mapping utility or system mixer change is required.

The controller endpoint accepts 48 kHz four-channel PCM. The first pair carries mono player audio to the speaker, and the last pair drives the two actuators. Speaker routing, preamp control and LED masks follow the [DualSense driver report layout](https://kernel.googlesource.com/pub/scm/linux/kernel/git/stable/linux-stable/+/master/drivers/hid/hid-playstation.c). A worker fills short blocks independently of the game tick. The decoder hook copies a duplicate buffer without moving Minecraft's read position. Channel attachment associates the sample with the actual source. Loader playback events decide whether to start a voice. Weak keys release copied samples when the game drops its buffers.

[Sound Physics Remastered](https://github.com/henkelmax/sound-physics-remastered) adds OpenAL filters and auxiliary sends after decoding. Raw samples do not include that processing. The optional mixin observes setEnvironment, keyed by OpenAL source number. Senses uses the gains for its own short decaying delay and filtering. It does not reproduce the exact EFX impulse response. Presence Footsteps requires no asset extraction or copying.

## Bluetooth transport

The same mixer renders 512 frames per wireless interval, approximately 10.67 ms. SDL identifies the physical pad and its HID path. A separate writer sends the two grip channels as signed 8-bit stereo at 3 kHz. Haptics-only reports use ID 0x32. Speaker activity switches to ID 0x36 with the same grip data plus 200 bytes of constant-rate Opus. The speaker encoder interpolates 512 frames to 480 and uses the 48 kHz low-delay stereo mode. No desktop audio is captured. Audio stops sending after a short tail. SDL continues to handle gamepad input, triggers and lighting.

Protocol references include [DS5Dongle](https://github.com/awalol/DS5Dongle), [DS5 BT Haptics](https://github.com/yyusvf/ds5-bt-haptics), and the [Windows SDL haptics measurements](https://github.com/boykopovar/AnyPS5/issues/2056). The wireless writer uses [SDL HID output](https://wiki.libsdl.org/SDL3/SDL_hid_write). The Opus dependency is included with the mod. The packet builder source and license travel inside the jar.

Controlify's Bluetooth driver can register a stereo actuator output when the physical pad has an open wireless writer and no existing HD component. Controlify 2 and 3 deliver signed PCM clips. Controlify 4 writes float frames. A bounded queue mixes both channels into the grips, including while gameplay audio is paused. The warning check is limited to the registered controller while the writer is available. USB continues to use Controlify's own HD path.

## Server-authorized bow draw

Forge registers an optional SimpleChannel. NeoForge registers an optional play payload. Disabling analog bows at startup skips registration. Multiplayer clients check for the server channel before changing input and again before sending. An integrated server uses the same registration as its client. The client sends one byte on release before Minecraft's ordinary release packet. Intermediate trigger pressures stay local.

The server binds a pending cap to the sending player and current bow stack, consumes it once and rejects values outside 1–100 or older than three ticks. It caps the power that Minecraft calculated after the normal draw duration and mod hooks. Client trigger data cannot add power. The dedicated server build strips all client mixins, controller libraries and native code.

## Trackpad menus

The SDL gamepad supplies normalized finger coordinates on USB and Bluetooth. Each touch maps absolute normalized coordinates to the full window, clamped to the last valid pixel. While the screen is active, movement updates the virtual mouse target and leaves interpolation, hover, drag and click dispatch with Controlify. Controlify 2 and 3 also test the same physical button during their right-click branch. Senses filters those two button states during a touch session while preserving the actual right-click binding.

The renderer reuses Controlify's cursor resource. A ring holds 64 coordinate pairs and timestamps. Each rendered frame appends one sample. Prior samples draw oldest first with quadratic age-based opacity over 125 ms. Leaving the screen, losing focus or resuming ordinary navigation releases the temporary cursor request.

## Focused station interactions

Optional Mixins recognize the Diegesis focus screen. Controlify retains the stick, button mapping, click dispatch and cursor interpolation. Senses adds angular movement to the cursor target and clamps it to the window. Older sensor rates are integrated over elapsed time. Controlify 4 already integrates the samples. A small dead zone limits drift. A held virtual click supplements physical button polling for recipe books and is cleared on release, focus loss or a screen change.

The client station's action result drives short, rate-limited grip cues. Server-authoritative actions can be predicted locally, so feedback indicates the interaction and does not confirm a recipe succeeded. The integration sends no additional gameplay packets. Neither cooking mod is needed to run Senses.

## License decision

[Controlify](https://github.com/isXander/Controlify) and [Controlify Forgified](https://modrinth.com/mod/controlify-forgified) identify their license as LGPL-3.0-or-later. A port and redistribution are generally permitted subject to the license terms. The project name signals compatibility only. No endorsement, trademark permission or right to third-party artwork is assumed.

The universal client registers an early FML locator. Forge uses an IModLocator, as does NeoForge 20.4. Later NeoForge releases use IModFileCandidateLocator. The locator submits one regular mod file before dependency resolution. All locator classes live outside the game's mod packages.

The packer groups identical file contents by the versions using them. It keeps ZIP metadata per version, including the original entry order, resources and nested jars. Only the groups referenced by the selected recipe are read. Reconstructed files must match the SHA-256 digest of the versioned build before they replace the cache. The bootstrap makes no network requests.

Bundled clients use the [Forge](https://docs.minecraftforge.net/en/fg-6.x/dependencies/jarinjar/) and [NeoForge](https://docs.neoforged.net/toolchain/docs/dependencies/jarinjar/) JarJar mechanism. The two dependency jars retain their own mod IDs and their transitive dependencies. YACL uses the same Maven coordinate as the copy nested inside Controlify LTS. A separate mod with the same ID can win resolution. The outer jar declares compatible version ranges, and each pack has an empty download list. The loose adapter remains available for replacement libraries.

The 1.21.1 Forge port translates the two pinned mods during the build. Compatible references are remapped with ASM. Forge-specific code handles startup, configuration, client events, resource loading, and registration. The port replaces NeoForge MixinExtras with Forge MixinExtras and moves YACL to the outer dependency list. See [the port](port/forge1211/) and the bundled change notices. Other bundles preserve upstream jars byte for byte.

Before publishing a fork or rehosting a binary, preserve copyright and license notices, identify and date modifications, use LGPL-compatible terms for the library, and provide the exact corresponding source and build scripts under the applicable distribution method. For a combined work, preserve the user's ability to replace or relink the library and reverse engineer for debugging modifications. Check bundled dependencies and asset terms separately. See [LGPLv3 sections 2 and 4](https://opensource.org/license/lgpl-3-0) and [GPLv3 sections 5 and 6](https://opensource.org/license/gpl-3-0). This is an engineering assessment of the published terms.

Senses has no public license grant yet. Its loader metadata reserves rights to the original code until the project owner chooses a license. This does not change any upstream license.
