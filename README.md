<p align="center">
  <img src=".github/images/readme/icon.png" width="128" alt="SorbetDS icon: an ice lolly, pixels on the left, smooth on the right" />
</p>

<h1 align="center">SorbetDS</h1>

<p align="center">Remastering Nintendo DS games on the fly. An experiment for one handheld, the AYN Thor.</p>

<p align="center"><a href="https://artemnovichkov.github.io/SorbetDS/"><b>Compare before and after on the website</b></a> · <a href="https://github.com/artemnovichkov/SorbetDS/releases/latest"><b>Download the APK</b></a></p>

![Phantom Hourglass, the original on the left and SorbetDS on the right](.github/images/readme/zelda.webp)
![Super Mario 64 DS, the original on the left and SorbetDS on the right](.github/images/readme/mario.webp)
![Animal Crossing: Wild World, the original on the left and SorbetDS on the right](.github/images/readme/animal-crossing.webp)

SorbetDS is a fork of [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS), an Android emulator based on [melonDS](https://github.com/melonDS-emu/melonDS). It changes how the game is drawn while it runs: the ROM stays as it is, and no game art is included. Every improvement is a separate switch in the settings, and nothing changes until you turn them on.

## Before you try it

- **It is tested on one device**, the AYN Thor (Snapdragon 8 Gen 2, Adreno 740, Android 13). Other devices may be slow or show a wrong picture.
- **It is tuned for three games, USA versions only:** Super Mario 64 DS, Phantom Hourglass and Animal Crossing: Wild World. Other games get the general features only.
- **It is an experiment.** Expect bugs, I do not promise support. For everyday play use [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS).
- You need your own copies of the games. Please do not ask for ROMs.

## Features

In Settings > Screens select the Vulkan renderer, most features work only there, and set the internal resolution to 4x.

### Any game

**Upscale textures 4x.** Redraws textures with xBRZ in the background. Also works with the Compute renderer.

![Roof and wall, pixels against sharp textures](.github/images/readme/textures.webp)

**Smooth models.** Rounds off characters and objects with curved triangles.

![Link, straight edges against curves](.github/images/readme/smooth-models.webp)

**Ambient occlusion** and **Rim light.** Soft shadows in corners and light on upper edges. Also work with Compute.

![Town hall desk without and with soft shadows](.github/images/readme/ambient-occlusion.webp)

**60 fps.** Adds frames in between to games which run at 20 or 30 fps. Controls react one frame later. Slowed down 4x here.

![Walking at 20 and at 60 fps](.github/images/readme/fps.webp)

**Widescreen 16:9.** Shows more of the world instead of stretching it. In games other than the three above, objects may disappear near the edges.

**Replace textures** and **Dump textures.** PNG packs, see [below](#texture-packs).

### Tuned for a game

**Sun shadows.** Animal Crossing and Phantom Hourglass.

![Trees without and with shadows](.github/images/readme/sun-shadows.webp)

**Smooth font.** All three games.

![Speech with pixel and smooth letters](.github/images/readme/smooth-font.webp)

**3D models instead of flat pictures.** Pots, barrels, stones and bushes in Phantom Hourglass.

![Flat pots against round ones](.github/images/readme/props.webp)

**Detailed item icons.** Phantom Hourglass. Drawn from the 3D models in your copy of the game.

![Item icons as pixels and as models](.github/images/readme/item-icons.webp)

**Camera zoom-out**, up to 1.5x. All three games.

**Sticks instead of the stylus**, **Map in the corner**, **Stronger perspective**, **Even shading at walls.** Phantom Hourglass.

Controls in Phantom Hourglass: the left stick walks, A talks, takes and throws, B slashes, X spins, Y walks slowly. The right stick moves a cursor, R2 holds the stylus down. Menus stay on the d-pad.

## Speed

Vulkan, 4x resolution, 16:9, everything on, 1000 frames on the Thor. A frame has 16.7 ms.

| Scene | fps | Frame time, median / 95% / 99% |
|---|---|---|
| Phantom Hourglass, walking in the field | 59.6 | 9.5 / 11.4 / 12.2 ms |
| Animal Crossing, walking in the town | 59.6 | 6.3 / 13.3 / 13.9 ms |
| Super Mario 64 DS, running at the castle | 59.6 | 6.2 / 12.1 / 13.6 ms |

## Known problems

- Smooth font does not cover every screen, for example some symbols on the Animal Crossing keyboard.
- Sun shadows come only from what is on the screen. At dungeon entrances in Phantom Hourglass a shadow cuts the patch of light in half.
- With 60 fps on, the HUD and text still move at the speed of the game.
- Compute is too slow for Animal Crossing.
- RetroAchievements sees SorbetDS as a client of its own, so hardcore mode may not be available.

## Texture packs

1. Turn on **Dump textures** and play. The textures appear in `Android/data/<app>/files/textures/<game code>/dump`.
2. Edit the PNG files and keep the names. A replacement can be 1, 2, 4 or 8 times larger, up to 2048×2048.
3. Put them into `replace` next to `dump`; subfolders are fine. Turn **Replace textures** off and on to reload the pack.

Please do not publish packs made from the original art of the games.

## Install

Download the APK from the [latest release](https://github.com/artemnovichkov/SorbetDS/releases/latest). It installs next to WatermelonDS and does not touch its data. Use copies of your saves.

## Building

You need the Android SDK, NDK `30.0.16248370`, CMake 3.22.1, JDK 21 and Rust with the `aarch64-linux-android` target. Only `arm64-v8a` is built.

```bash
git clone --recurse-submodules https://github.com/artemnovichkov/SorbetDS.git
cd SorbetDS
export ANDROID_NDK_HOME=<sdk>/ndk/30.0.16248370
./gradlew :app:assembleGitHubProdDebug
```

The APK is in `app/build/outputs/apk/gitHubProd/debug`. It installs next to WatermelonDS and does not touch its data.

The render code is in the submodule [melonDS-android-lib](https://github.com/artemnovichkov/melonDS-android-lib). [CLAUDE.md](CLAUDE.md) (in Russian) explains how each feature works, with addresses and measurements. Tests:

```bash
./gradlew :app:testGitHubProdReleaseUnitTest :app:checkVulkanSpirv
```

## Credits

Almost everything here is the work of others:

- [WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS) by SapphireRhodonite: the app and the Vulkan renderer. SorbetDS starts from commit `5545a758`, December 2026.
- [melonDS](https://github.com/melonDS-emu/melonDS) by Arisotura and contributors: the emulator core.
- [melonDS Android](https://github.com/rafaelvcaetano/melonDS-android) by rafaelvcaetano: the Android port.
- xBRZ by Zenju: the texture filter, in the version from [PPSSPP](https://github.com/hrydgard/ppsspp).
- [stb_image](https://github.com/nothings/stb) by Sean Barrett, [librashader](https://github.com/SnowflakePowered/librashader), [rcheevos](https://github.com/RetroAchievements/rcheevos).

The changes on top of WatermelonDS were written by Claude, an AI model by Anthropic, directed and play-tested by [Artem Novichkov](https://github.com/artemnovichkov). The idea comes from the reDS announcement; the projects are not related.

## License

[GPL-3.0](LICENSE), like WatermelonDS and melonDS.

SorbetDS is not affiliated with or endorsed by Nintendo or AYN. The games in the pictures belong to their owners.
