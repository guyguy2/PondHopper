# Frog Hopper

> Play display name: **Frog Hopper** (repo: `pond-hopper`, package: `com.happypuppy.pondhopper`).

A 16-bit Amiga/SNES-inspired portrait arcade river-crossing game for Android (`com.happypuppy.pondhopper`), built with **libGDX 1.14.2**, **Kotlin**, and a 100% pure-Kotlin deterministic 60 Hz simulation core.

Licensed under the [MIT](LICENSE) License (`Copyright (c) 2026 guyguy2`).

## Heritage & Design

Pond Hopper draws directly from the discrete-grid timing lineage of:
- **1981 Arcade Original:** 5 alternating highway lanes, safe median, 5 alternating river lanes (diving turtle pods, logs, alligators, otters, snakes), 5 home bays with bonus Flies and peeking Bay Crocs, 30 s countdown timer, anti-farming forward-row scoring, and 20,000-point extra life.
- **16-Bit Amiga / SNES Era:** Crisp dark-outlined 16-bit sprite shading, cycling themed biomes, and peak-normalized chiptune music & SFX.
- **PC & Mobile Evolution:** 2-tile **Super-Hop** leaps over intermediate hazards, `115 ms` parabolic hop arcs, a `140 ms` input buffer, and a dedicated `268 u` bottom thumb control deck so thumbs never obscure traffic or the frog.

## Dual Modes

- **`ARCADE 16-BIT` (Default):**
  - Cycles through 5 themed 16-bit biomes: **Sunny Meadow**, **Twilight Suburb**, **Autumn Timber**, **Cyber Overpass**, and **Stormy Bayou** (`+12%` speed tier per loop).
  - **Super-Hop:** 2-tile power leap charged by **Golden Dragonfly** pickups (`+300` pts) and stage clears.
  - **Chain-Hop Combo:** `x1..x4` multiplier on consecutive forward hops within `1.2 s`.
  - **Clock Beetle (`+8 s`, `+100` pts)** and mobile-friendly `+6 u` river landing / `+/- 8 u` bay-entry funnel forgiveness.
- **`CLASSIC 1981`:**
  - Authentic Konami coin-op hitboxes (`0 u` river grace, strict bay alignment), single-tile hops only, progressive Snake/Alligator/Otter/Bay Croc introduction, and one-time `20,000` pt extra life.

## Controls & Accessibility

- **Bottom Thumb Deck (`y = 0..268 u`):** Dedicated control zone below the `540 x 960` Y-up playfield with 3 selectable presets in Settings:
  1. **`SWIPE + TAP` (Default):** Tap anywhere in the deck to hop forward; swipe `>= 18 u` in any cardinal direction without waiting for lift.
  2. **`VIRTUAL D-PAD`:** `64 x 64 u` directional buttons with `10 u` gaps.
  3. **`TAP ZONES`:** Large 4-direction tap regions.
- **Hardware Keyboard:** `WASD` / Arrow keys, `Space` / `Shift` for Super-Hop, `P` / `Esc` / Android `BACK` to pause.
- **Auto-Pause & Privacy:** Automatically pauses on `onPause()` / `HOME` / `BACK`. Zero `INTERNET` permission, zero ads, zero telemetry.
- **Accessibility:** Honors system `ANIMATOR_DURATION_SCALE == 0` plus an in-app **Reduced Motion** toggle, WCAG `>= 4.5:1` text contrast (`ThemeContrastTest`), and wired **Sound**, **Music**, and **Haptics** toggles.

## Screenshots (`Pixel_10`, `1080x2424`)

| Title | Arcade 16-Bit | River & Super-Hop | Virtual D-Pad |
|---|---|---|---|
| ![Title](screenshots/01_title.png) | ![Arcade Gameplay](screenshots/02_arcade_gameplay.png) | ![River Crossing](screenshots/03_arcade_river_superhop.png) | ![Virtual D-Pad](screenshots/05_virtual_dpad.png) |

| Classic 1981 | Settings | Pause | Game Over |
|---|---|---|---|
| ![Classic 1981](screenshots/06_classic_1981.png) | ![Settings](screenshots/04_settings.png) | ![Pause](screenshots/07_pause.png) | ![Game Over](screenshots/10_game_over.png) |

| How To Play | About |
|---|---|
| ![How To Play](screenshots/08_how_to_play.png) | ![About](screenshots/09_about.png) |

## Architecture

```text
app/src/main/java/com/happypuppy/pondhopper/
├── AndroidLauncher.kt            # Android 12+ splash hold, edge-to-edge bars, ANIMATOR_DURATION_SCALE
├── PondHopperGdxGame.kt          # Thin ApplicationAdapter, ExtendViewport(540, 960), lifecycle
├── sim/                          # 100% pure Kotlin (zero android.* or com.badlogic.gdx.* imports)
│   ├── PondLayout.kt             # 540x960 Y-up row/col geometry, bay centers, hitbox constants
│   ├── PondModels.kt             # State models, enums, SplitMix64 PRNG, SimEvent stream
│   ├── StageCatalog.kt           # 5 Arcade biomes, Classic 1981 progression, fairness metrics
│   ├── LaneEntitySystem.kt       # Traffic/river wrapping, diving turtles, crocs, snakes, otters, bonuses
│   ├── CollisionResolver.kt      # Vehicle, river platform, alligator head, bay & Lady Frog checks
│   ├── PondEngine.kt             # Fixed 60 Hz timestep, 140 ms input buffer, Super-Hop, scoring
│   └── PondSaveCodec.kt          # Corruption-safe local preference codec
├── render/                       # PondSprites, BiomeBackdropRenderer, PondWorldRenderer (zero-GC)
├── input/                        # PondInputController (pointer-isolated touch presets & keyboard)
├── audio/                        # PondAudioController (cooldown SFX, 3 music tracks, haptics, trauma)
├── ui/                           # PondTheme (pure Kotlin), StartupSplashController, GameUiPrimitives, PondHudAndModals
└── data/                         # GameRepository (local libGDX Preferences wrapper)
```

## Build, Test & Verify

```bash
# Run all 43 deterministic JVM unit tests (including StageCatalogFairnessTest), lintDebug, and release APK
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease

# Install and launch on Pixel_10 (explicit serial)
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.pondhopper/.AndroidLauncher
```
