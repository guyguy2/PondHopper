# Pond Hopper - 16-Bit Frogger Spiritual Successor Design & Implementation Plan

## 1. Frogger Historical Research Summary (Arcade, Amiga, PC & Mobile Evolution)

### 1.1 1981 Arcade Original (Konami / Sega-Gremlin)
Released in 1981 by Konami and distributed internationally by Sega/Gremlin, *Frogger* defined the discrete-grid timing-and-traffic arcade genre with tight spatial geometry and unforgiving predator ecosystems:
- **Hardware & Display:** Powered by dual Z80 CPUs with a General Instrument AY-3-8910 sound chip driving a vertical `224 x 256` raster display (`14` columns by `13` playable rows).
- **Controls & Neutral-Return Rule:** Controlled exclusively with a 4-way directional joystick (`Up`, `Down`, `Left`, `Right`) with no separate jump button. Each deflection hops the frog exactly one grid step; critically, the cabinet required returning the stick to neutral before registering the next hop in the same or a new direction.
- **Exact Playfield Layout (Bottom to Top):**
  1. **Start Curb (1 row):** Safe bottom sidewalk where each frog spawns near center column.
  2. **Highway (5 alternating lanes):** Lane 1 (yellow dune buggies/cabs, `LEFT`), Lane 2 (bulldozers, `RIGHT`), Lane 3 (sedans, `LEFT`), Lane 4 (fast sports/race cars, `RIGHT`), Lane 5 (long semi-trucks, `LEFT`). Even grazing a bumper or fender costs a life.
  3. **Middle Median (1 row):** Safe purple/stone curb separating road and river; from Stage 2 onward, slithering **Snakes** patrol horizontally across the median to discourage camping.
  4. **River (5 alternating lanes):** Lane 1 (groups of 3 **Turtles**, `LEFT`, with periodic diving groups), Lane 2 (**Short Logs**, `RIGHT`, plus swimming **Otters** near log edges on higher stages), Lane 3 (**Long Logs**, `LEFT` / alternating patterns, hosting piggyback **Lady Frogs** and **Log Snakes** on upper stages), Lane 4 (groups of 2 **Turtles**, `LEFT`/`RIGHT`, with diving groups), Lane 5 (**Medium Logs**, `RIGHT`, joined by patrolling **Alligators** whose backs are safe but open jaws are fatal).
  5. **Home Bays (5 alcoves):** Five recessed pond bays separated by hazardous shrubbery walls. Players must align cleanly into an open bay center; hitting the dividers, jumping into an already-occupied bay, or landing in a bay occupied by an alligator head costs a life.
- **Timer & Exact Scoring Rules:**
  - **Countdown Timer:** `60` ticks (`~30` real seconds) per frog, displayed as a shrinking bottom bar that turns red with `10` seconds remaining. Running out of time kills the frog.
  - **Scoring:** `+10` pts per *new furthest forward row* reached on the current crossing (anti-farming rule: hopping backward and forward on the same row does not re-award points), `+50` pts entering an empty home bay, `+10` pts per remaining half-second/tick time bonus, `+200` pts eating a bonus **Fly** inside a home bay, `+200` pts escorting a piggyback **Lady Frog** from a river log into a home bay, `+1,000` pts clearing all 5 home bays to complete the stage, and an extra life at `20,000` pts.
- **Music Heritage (Copyright Hygiene):** The original 1981 arcade ROM played Japanese licensed/traditional tunes (*To the Rock River* from *Rascal the Raccoon* and *The Policeman Dog* / *Inu no Omawarisan*), which were swapped out in later Western home releases due to licensing. **Pond Hopper** uses 100% original 16-bit compositions so there is zero copyright risk.

### 1.2 Commodore Amiga & 16-Bit Era
- **Absence of a Commercial Amiga Port:** While 8-bit home computers (C64, Atari 800, ZX Spectrum, Apple II) received official conversions via Parker Brothers and Sierra On-Line, and 16-bit consoles eventually saw late 1998 Majesco re-releases on SNES/Genesis, Konami never shipped an official commercial Commodore Amiga port during the Amiga's retail lifespan.
- **Coverdisk & PD Clones (*Croak!* & *Croak 2*):** The Amiga community filled the gap through polished magazine coverdisk and public-domain releases, most notably Selwyn Stevens's ***Croak!*** (*Amiga Format* Issue #35, June 1992, Hall of Light #5397) and its sequel ***Croak 2: Amphibian Migration Simulation*** (1995, HOL #5575). These delivered smooth 50 Hz 16-bit scrolling, vibrant sprite shading, and crisp Amiga Paula sampled effects, while Team17's *Superfrog* (1993) established the gold standard for colorful 16-bit Amiga amphibian pixel art.
- **Modern Retro Preservation (*Frogger500*, 2023):** In late 2023, RMJ and JoeJoe released *Frogger500*, transcoding the original 1981 Z80 arcade assembly directly into Motorola 68000 machine code via `z80268k.py` with remastered Paula audio by NO9 to run 1:1 on a stock 512 KB Amiga 500.

### 1.3 PC Heritage (1983 DOS -> 1997 Windows -> Modern Mobile)
- **Sierra On-Line *Frogger* (1983, IBM PC Booter / MS-DOS):** A faithful single-screen overhead grid translation for early PCs using rigid cardinal keyboard taps and the classic 5-lane highway / 5-lane river loop.
- **Hasbro Interactive / SCE Studio Cambridge *Frogger: He's Back!* (1997, Windows 95/98 & PlayStation):** Reimagined the formula into 33 multi-screen 3D grid-aligned levels across 9 themed worlds to rescue 5 colored baby frogs before a timer expired. Crucially, it introduced the **Super-Hop** (an extended/high leap able to clear obstacles or skip tiles), adding tactical depth while keeping crisp tile snapping.
- **Mobile Touch Era (*Crossy Road*, 2014+):** Validated portrait one-handed play, instant-threshold 4-way swipe + tap-to-hop-forward ergonomics, snappy ~115 ms parabolic hop arcs, and input buffering so rapid consecutive hops feel responsive on glass.

### 1.4 Mobile Touch UX Challenges & Concrete Solutions

| Mobile UX Friction Point | Root Cause on Smartphones | Pond Hopper Mobile Solution |
|---|---|---|
| **Thumb Occlusion of Frog & Lanes** | Tapping directly on the playfield covers Row 0 and obscures incoming Lane 1-2 traffic. | **Dedicated Bottom Thumb Deck (`y = 0..268 u`):** All touch controls sit cleanly below the `y = 272..856 u` playfield so the player's thumb never covers the frog or traffic. |
| **Dropped or Sluggish Rapid Hops** | Arcade neutral-return sticks punish rapid bursts, while glass touchscreens lose inputs made mid-animation. | **115 ms Hop Arc + 140 ms Input Buffer:** Snappy parabolic hop animation paired with a 1-hop input queue that buffers any directional gesture made during flight and fires on landing frame 0. |
| **Swipe vs. Tap Ambiguity & Gesture Conflicts** | Requiring finger lift before registering swipes feels laggy, and edge swipes trigger Android back navigation. | **Hybrid `SWIPE + TAP` Default + Presets:** Single tap hops forward; dragging `>= 18 u` in any cardinal direction fires immediately without waiting for finger lift, inset `>= 20 u` from screen edges. Settings also offer **`VIRTUAL D-PAD`** (`>= 64 u` buttons) and **`TAP ZONES`**. |
| **Unfair 1-Pixel River Edge Splashes** | Touchscreens lack microswitch precision; grazing a log edge by 1 px or brushing a bay bush feels cheap on phones. | **`ARCADE 16-BIT` Forgiveness:** `+6 u` horizontal landing grace on logs/turtles and `+/- 8 u` bay-entry funnel snapping. Pure pixel-tight classic hitboxes remain intact in **`CLASSIC 1981`** mode. |
| **Diving Turtle & Bay Croc Unreadability** | Tiny color flips on diving turtles or sudden bay crocs are easy to miss on bright mobile displays. | **3-Stage Visual + Audio Telegraphs:** Diving turtles show `SURFACE -> WARN_BUBBLES (0.75 s) -> HALF_SUBMERGED (0.45 s) -> UNDERWATER (1.6 s)` with pulsing bubble rings; Bay Croc peeks a harmless snout for `0.85 s` before opening jaws for `1.4 s`. |
| **Mobile Session Interruptions** | Incoming calls, `HOME`, or back gestures leave players stranded mid-river upon returning. | **Auto-Pause + Safe Resume:** Android `onPause()` and `BACK` immediately pause `PLAYING -> PAUSED`, silence active timers, and show a clean resume modal so players never die blindsided. |

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Pond Hopper
- **Repository Directory:** `/Users/guy/dev/android/games/pond-hopper/`
- **Package ID:** `com.happypuppy.pondhopper`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original IP & Comic-Mischief Rating (`E`):** Uses original studio naming (**Pond Hopper**), vibrant 16-bit nature/roadway worlds, cartoon star-bonk pancakes on vehicle collisions, and bubble splashes in water (zero blood/gore, zero Konami trademark reuse).
  2. **Portrait Orientation (`portrait`) & `540 x 960` Viewport:** Matches the vertical `224 x 256` 1981 arcade layout natively using `ExtendViewport(540f, 960f)` (Y-up) with cover-aspect biome backdrops, enabling comfortable one-handed portrait thumb play.
  3. **Dual Game Modes:**
     - **`ARCADE 16-BIT` (Default):** Cycles through 5 themed 16-bit biomes, includes the `1997`-inspired **Super-Hop** (2-tile leap charge earned via Golden Dragonflies or stage clears), chain-hop combo multipliers (`x1..x4`), **Clock Beetle** (`+8 s`) pickups, and mobile-friendly `+6 u` river landing / `+/- 8 u` bay-funnel forgiveness.
     - **`CLASSIC 1981`:** Authentic Konami coin-op rule set with strict hitboxes, `30 s` (`60`-tick) timer, classic alternating lane geometry, Fly + Lady Frog + Croc + Snake + Otter mechanics, single-tile hops only, and `20,000` pt extra-life threshold.
  4. **Pure-Kotlin Deterministic 60 Hz Simulation (`sim/`):** Zero `android.*` or `com.badlogic.gdx.*` imports inside `sim/`, allowing deterministic JVM unit tests and mathematical lane-solvability proofs (`StageCatalogFairnessTest.kt`).
  5. **Original 16-Bit Art & Normalized Audio:** `5` portrait `9:16` 16-bit Amiga/SNES biome backdrops and `32` `#FF00FF` alpha-cut sprites processed via `scripts/process_sprites.py`, paired with `20` peak-normalized (`-0.7 dB`) `.wav` SFX and `3` original (`-6.0 dB`) `.wav` looping chiptune tracks via `scripts/generate_sfx.py`.
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`, Java 21 test toolchain.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/pond-hopper
    ```
- **Reference Templates:**
  - `/Users/guy/dev/android/games/simple-snake/` (portrait `ExtendViewport(540, 960)` layout, swipe/D-pad input controller, Option A modals)
  - `/Users/guy/dev/android/games/carrier-fury/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 / `libGDX 1.14.2` / R8 / splash / Option A UI patterns)
  - `/Users/guy/dev/android/games/root-beer-rush/` (16-bit sprite alpha-cut + normalized `.wav` audio scripts)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Playfield Geometry, Pure-Kotlin Simulation (`sim/`), Dual Modes & 5 Biomes

All rules, grid/hop physics, lane traffic/river motion, diving timers, collision resolution, stage progression, and save serialization live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/pondhopper/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports.

### 3.1 Exact Portrait `540 x 960` Y-Up World Geometry (`PondLayout.kt`)
Using libGDX Y-up coordinates (`y = 0` at bottom, `y = 960` at top), the playfield spans `13` columns of `40 u` each (`x = 10..530`, center `x = 270`, column centers `30, 70, ..., 510`) and `13` playable rows (`Row 0..12`):

| Y Range (u) | Height | Zone / Row | Contents & Behavior |
|---|---|---|---|
| `896..960` | `64 u` | **Top HUD Bar** | Score, High Score, Stage/Biome pill, Lives (`4` frog icons max + counter), `>= 48 u` Pause button (respects top cutout inset). |
| `860..896` | `36 u` | **Timer & Charge Strip** | `30.0 s` countdown bar (emerald -> amber -> pulsing `#FB7185` red `<= 10 s`) + Super-Hop charge pips (`0..2`, `ARCADE 16-BIT`) + active Chain Combo pill (`x2..x4`). |
| `800..856` | `56 u` | **Row 12: 5 Home Bays** | 5 lilypad alcoves centered at `x = 62, 166, 270, 374, 478` (`56 u` opening, `48 u` shrub dividers). Hosts bonus **Fly** and occasional peeking **Bay Croc**. |
| `580..800` | `220 u` | **Rows 7..11: River (5 x `44 u`)** | Row 7: 3-Turtle pods (`LEFT`, diving); Row 8: Short Logs + **Otters** (`RIGHT`); Row 9: Long Logs + **Lady Frog** + **Log Snakes** (`LEFT`/`RIGHT`); Row 10: 2-Turtle pods (`LEFT`/`RIGHT`, diving); Row 11: Medium Logs + **Alligators** (`RIGHT`). |
| `536..580` | `44 u` | **Row 6: Safe Median** | Rest bank between road and river; hosts patrolling **Median Snake** from Stage 2+ and **Clock Beetle** (`+8 s`) pickup in `ARCADE 16-BIT`. |
| `316..536` | `220 u` | **Rows 1..5: Highway (5 x `44 u`)** | Row 1: Yellow Cars (`LEFT`); Row 2: Bulldozers (`RIGHT`); Row 3: Sedans (`LEFT`); Row 4: Fast Race Cars (`RIGHT`); Row 5: Semi-Trucks (`LEFT`). |
| `272..316` | `44 u` | **Row 0: Start Curb** | Player spawn at `col = 6` (`x = 270, y = 294`), safe from vehicles. |
| `0..268` | `268 u` | **Bottom Thumb Control Deck** | Dedicated touch zone below the playfield (`SWIPE + TAP` pad + `>= 56 u` Super-Hop button, `VIRTUAL D-PAD` 4-way cluster, or `TAP ZONES`). |

### 3.2 Deterministic `60 Hz` Simulation Loop (`PondEngine.kt`)
- **Fixed Timestep:** `STEP = 1f / 60f` (`60 Hz`), `rawDt` clamped at `<= 0.05f`, max `4` substeps per frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` drives bonus Fly timing, Bay Croc schedules, Lady Frog spawns, Golden Dragonfly spawns, and Clock Beetle spawns so gameplay and unit tests are reproducible.
- **Per-Tick Execution Order:**
  1. **Timer Update:** Decrement frog countdown timer (`30.0 s` base; capped at `36.0 s` if boosted by Clock Beetle). Emit `TIMER_LOW` cue at `10.0 s`. Reaching `0.0 s` triggers `TIMEOUT` death.
  2. **Lane Entity & Hazard Update (`LaneEntitySystem.kt`):**
     - Advance every highway vehicle and river platform horizontally (`x += speed * dt`), wrapping seamlessly across `[WRAP_MIN = -160f, WRAP_MAX = 700f]`.
     - Step diving turtle state machines (`SURFACE` -> `WARN_BUBBLES` `0.75 s` -> `HALF_SUBMERGED` `0.45 s` -> `UNDERWATER` `1.60 s` -> `SURFACE`).
     - Step alligator jaw cycles (`CLOSED_SAFE` `2.4 s` -> `OPEN_LETHAL` `1.3 s`), Bay Croc schedules (`HIDDEN` -> `PEEK_SAFE` `0.85 s` -> `SNAP_OPEN` `1.40 s`), Median/Log Snakes (patrolling `[24..516]` or back-and-forth along a long log), and River Otters (swimming up to log trailing/leading edges to ambush edge-campers).
     - Step transient pickups (`Fly` `5.5 s` in empty bays, `Golden Dragonfly` `6.5 s` hovering above river rows, `Clock Beetle` `7.0 s` on median).
  3. **Frog Hop & Platform Drift (`PondEngine.kt`):**
     - If `frog.isHopping`: advance `hopProgress += dt / hopDuration` (`0.115 s` for normal 1-tile hop, `0.165 s` for 2-tile Super-Hop). Snap to target cell `(targetCol, targetRow)` at `1.0f`, clearing `isHopping` and immediately consuming any queued direction within the `140 ms` input buffer.
     - Super-Hop (`ARCADE 16-BIT` only): leaps `2` rows forward (or `2` columns laterally if already on Row 11/12) cleanly *over* the skipped intermediate row's hazards/water, landing directly two tiles ahead. Cannot leap off the top past Row 12 or outside playfield columns `0..12`.
     - While grounded on River Rows `7..11`: move `frog.x += ridingPlatform.speed * dt` and align `frog.col` continuously to nearest column center on lateral hops (`+/- 40 u` relative to platform).
  4. **Collision & Goal Resolution (`CollisionResolver.kt`):**
     - **Off-Screen Drift:** If `frog.x < 10f` or `frog.x > 530f`, trigger `OFF_SCREEN` death.
     - **Highway (`Row 1..5`):** Check frog hurtbox (`22 x 22 u` in `ARCADE 16-BIT`, `28 x 28 u` in `CLASSIC 1981`) against lane vehicles -> `ROAD_BONK` death.
     - **Median (`Row 6`):** Check Median Snake overlap -> `SNAKE_BITE` death. Check Clock Beetle overlap -> `+100` pts and `+8.0 s` timer.
     - **River (`Row 7..11`):**
       - Check active platform under frog (`Log`, non-`UNDERWATER` `Turtle`, or `Alligator`). Apply `+6 u` horizontal edge forgiveness in `ARCADE 16-BIT` (`0 u` in `CLASSIC 1981`).
       - If riding an `Alligator` with `jawOpen == true` inside head hitbox (`30 u` front segment) -> `CROC_BITE` death.
       - Check `Otter` overlap -> `OTTER_BITE` death; check `Log Snake` overlap -> `SNAKE_BITE` death.
       - If no safe platform supports frog -> `DROWNED` death.
       - If platform carries `Lady Frog` and `frog.hasLadyFrog == false`, attach piggyback (`+0` until home bay, emits `LADY_PICKUP`).
       - If `Golden Dragonfly` overlaps frog -> `+300` pts and `+1` Super-Hop charge (max `2`, emits `DRAGONFLY_PICKUP`).
     - **Home Bays (`Row 12`):**
       - Check if `frog.x` falls inside one of the 5 bay openings (width `56 u`, plus `+/- 8 u` funnel in `ARCADE 16-BIT`).
       - If bay is already `occupied`, or `Bay Croc` is in `SNAP_OPEN` -> death (`BAY_OCCUPIED` / `CROC_BITE`).
       - If frog lands on shrubbery between bays -> `SHRUB_BONK` death.
       - Otherwise: mark bay `occupied`, award `+50` base + `(remainingSeconds.toInt() * 10)` time bonus + (`+200` if `Fly` present) + (`+200` if `hasLadyFrog`), increment `baysFilled`, and if `baysFilled == 5` award `+1,000` stage clear bonus and transition to `STAGE_CLEAR` (`1.6 s` celebration before advancing stage/biome).
  5. **Anti-Farming Forward Row & Chain-Hop Combo:**
     - Award `+10 * comboMultiplier` (`comboMultiplier = 1` in `CLASSIC 1981`; `1..4` in `ARCADE 16-BIT` when consecutive forward hops occur within `1.2 s`) only when `frog.row > frog.maxRowReachedThisLife`.
     - Check extra-life milestones (`20,000` pts in `CLASSIC 1981`; `20,000` pts and every `+50,000` pts in `ARCADE 16-BIT`, capped at `5` reserve lives).

### 3.3 5-Biome Progression (`StageCatalog.kt`) & Fairness Proof
In `ARCADE 16-BIT`, stages cycle cleanly across 5 distinct 16-bit ecosystems before looping at `Loop Tier +1` (`1.12x` lane speeds, higher hazard cadence):

| Stage | Biome & Backdrop | Visual Theme & Highway / River Flavor | Key Mechanics Active |
|---|---|---|---|
| **1** | **Sunny Meadow** (`bg_biome_meadow`) | Country asphalt & cobalt brook; sedans, tractors, classic logs & 3-turtles | Core traffic + diving turtles + Fly + Lady Frog |
| **2** | **Twilight Suburb** (`bg_biome_twilight`) | Warm streetlamps & violet dusk creek; delivery vans, sports cars, turtles | Introduces Median Snake + Golden Dragonfly |
| **3** | **Autumn Timberland** (`bg_biome_autumn`) | Leaf-lined logging road & amber river; log trucks, faster racers, shorter logs | Introduces River Alligators + Clock Beetle |
| **4** | **Cyber Neon Overpass** (`bg_biome_neon`) | Synthwave grid highway & glowing cyan canal; hover-cabs, neon semis | Introduces River Otters + Bay Crocodile peeks |
| **5** | **Stormy Bayou** (`bg_biome_bayou`) | Rain-slicked causeway & misty emerald swamp; dense staggered rush hour | All hazards active: Log Snakes, Otters, Alligators, Diving Turtles |

- **Mathematical Lane Fairness Invariant (`StageCatalogFairnessTest.kt`):**
  Every stage definition generated by `StageCatalog.kt` is verified by unit tests to guarantee:
  1. Every highway lane has inter-vehicle clear gap `>= 64 u` (`>= 1.6x` grid column width) so a frog always has safe entry windows.
  2. Every river lane maintains `>= 36%` total platform coverage at all times, and diving turtle groups in adjacent pods are phase-staggered so no river lane ever turns `100%` submerged simultaneously.

### 3.4 Canonical `GamePhase` State Machine & Save Codec (`PondSaveCodec.kt`)

```text
INTRO ---> READY (TITLE) ---> PLAYING <---> PAUSED (BACK / onPause)
                                |               |
                                v               v
                          STAGE_CLEAR     (RESTART -> PLAYING / MENU -> READY)
                                |
                                v
                            GAME_OVER ---> (PLAY AGAIN -> PLAYING / MENU -> READY)
```

- **Corruption-Safe Persistence (`PondSaveCodec.kt`):** Persists `arcadeHighScore`, `classicHighScore`, `bestStageArcade`, `bestStageClassic`, `soundEnabled`, `musicEnabled`, `hapticsEnabled`, `controlScheme` (`SWIPE_TAP`, `VIRTUAL_DPAD`, `TAP_ZONES`), and `reducedMotion`, wrapping reads with strict defaults on missing or malformed values.

---

## 4. 16-Bit Art Direction, Sprite & Backdrop Pipeline, and Normalized Audio

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly for cohesive, license-safe visual and audio assets.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit Amiga SNES top-down arcade pixel art, crisp dark outlines, vibrant saturated retro shading, clean readable silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All foreground sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, canonical facing direction (`RIGHT` for rightward vehicles/crocs/snakes/otters, `UP` for frog/turtles), and **strictly zero pink or magenta colors anywhere on any subject** (Lady Frog uses bright golden-yellow `#FACC15` and warm cream spots instead of pink so chroma-key never cuts holes in her sprite).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy`: corner-seeded 4-neighbor BFS flood-fill alpha-cut, enclosed interior cutout pass (critical for truck wheel arches, log notches, turtle shell gaps, dragonfly wings, and shrub rings), 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet rendering for visual QA before Phase 3.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)

- **5 Portrait Biome Backdrops (`sprites/bg_*.png`, `576 x 1024`, `0.76x` attenuated brightness + edge vignette, scaled with cover aspect):**
  1. `bg_biome_meadow.png` (Daylight country 5-lane asphalt road + lush grass median + clear cobalt stream + top lily-bank alcoves)
  2. `bg_biome_twilight.png` (Dusk suburban avenue + warm stone median + indigo twilight canal)
  3. `bg_biome_autumn.png` (Maple-bordered timber road + moss median + amber forest river)
  4. `bg_biome_neon.png` (16-bit synthwave grid causeway + glowing slate median + deep teal cyber canal)
  5. `bg_biome_bayou.png` (Weathered boardwalk highway + cypress median + misty emerald swamp water)
- **32 Alpha-Cut Sprites (`sprites/`):**
  - **Player & Family (`6`):** `frog_idle.png` (`38px`), `frog_hop.png` (`44px`), `frog_superhop.png` (`48px`), `frog_home.png` (`36px`), `lady_frog.png` (`32px`), `fx_frog_bonk.png` (`42px`)
  - **Highway Vehicles (`6`):** `car_yellow.png` (`44px` w), `car_sedan.png` (`46px` w), `car_racer.png` (`50px` w), `truck_bulldozer.png` (`54px` w), `truck_semi.png` (`96px` w), `car_hover_neon.png` (`48px` w)
  - **River Platforms (`7`):** `log_short.png` (`84px` w), `log_medium.png` (`126px` w), `log_long.png` (`176px` w), `turtle_surface_1.png` (`38px`), `turtle_surface_2.png` (`38px`), `turtle_half.png` (`38px`), `alligator_closed.png` (`116px` w)
  - **Predators & Hazards (`6`):** `alligator_open.png` (`116px` w), `bay_croc_peek.png` (`40px`), `bay_croc_open.png` (`46px`), `snake_1.png` (`56px` w), `snake_2.png` (`56px` w), `otter_swim.png` (`42px` w)
  - **Home Bays & Bonuses (`7`):** `bay_lilypad.png` (`56px`), `bay_shrub.png` (`48px`), `bonus_fly.png` (`30px`), `bonus_dragonfly_1.png` (`34px`), `bonus_dragonfly_2.png` (`34px`), `bonus_clock_beetle.png` (`32px`), `fx_splash_ring.png` (`44px`)
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace numerals + Option A HUD/modal glyph set)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` for `INTRO` & `ABOUT`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector frog emblem launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Painter's Order (`PondWorldRenderer.kt`)
Batch cleanly with zero per-frame allocations and `GameUiPrimitives.beginBlendedShapes()` (`GL_BLEND` re-enabled after `SpriteBatch.end()`):
1. **Backdrop pass (`SpriteBatch`):** Full-bleed cover-aspect biome backdrop (`0.94f` tint) so ultra-tall screens never show black bars.
2. **River & Road Accent pass (`ShapeRenderer`):** Subtle scrolling water current chevrons, dashed lane dividers, diving turtle bubble rings, and safe bay funnel glow (`ARCADE 16-BIT`).
3. **Entity Sprite pass (`SpriteBatch`):** Home bay pads/shrubs, river logs/turtles/alligators (flipped cleanly per lane direction), lane vehicles, snakes/otters, bonus pickups, Lady Frog piggyback, and player frog with parabolic hop scale (`1.0f..1.32f`, `1.48f` on Super-Hop) and drop shadow.
4. **Vector FX pass (`ShapeRenderer`):** Expanding splash rings, comic star-bonk bursts, Super-Hop cyan arc trail, and pooled confetti particles on Stage Clear.
5. **Text & HUD pass (`SpriteBatch` + `ShapeRenderer`):** Floating `+200` / `SUPER HOP!` popups, Option A top HUD bar, timer strip, bottom thumb control deck, and modal overlays.

### 4.4 Audio Manifest (`scripts/generate_sfx.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (zero licensing risk, instant `SoundPool` load, verified with `ffmpeg -af volumedetect`):
- **20 Peak-Normalized SFX (`-0.7 dB` peak, `>= 45 ms` per-sound cooldown, max 6 concurrent streams):**
  - `hop.wav`, `super_hop.wav`, `hop_wood.wav`, `combo_up.wav`
  - `splash_drown.wav`, `road_bonk.wav`, `croc_snap.wav`, `snake_hiss.wav`, `otter_chirp.wav`, `shrub_bump.wav`
  - `turtle_bubble.wav`, `lady_pickup.wav`, `fly_eat.wav`, `dragonfly_get.wav`, `clock_get.wav`
  - `bay_safe.wav`, `stage_clear.wav`, `extra_life.wav`, `timer_warn.wav`, `ui_click.wav`
- **3 Peak-Normalized Original Music Tracks (`-6.0 dB` peak):**
  1. `music/title_theme.wav` - upbeat 16-bit Amiga-inspired chiptune pond melody (original composition)
  2. `music/crossing_theme.wav` - energetic rhythmic bassline + cheerful square-wave arcade crossing theme
  3. `music/hurry_theme.wav` - brisk tempo-shifted reprise triggered when timer drops `<= 10.0 s`

---

## 5. Mobile Touch Controls, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch & Control Presets (`PondInputController.kt`)
- **Viewport Unprojection & Pointer Isolation:** All pointers unprojected through `ExtendViewport(540f, 960f)`. Swipes/taps inside `y <= 268 u` (bottom thumb deck) or on the playfield never leak through visible modal overlays.
- **3 Selectable Touch Schemes (Persisted in Settings):**
  1. **`SWIPE + TAP` (Default):** Single tap inside the bottom thumb deck hops `UP` (`+1` row); dragging `>= 18 u` in any cardinal direction immediately triggers that directional hop without waiting for finger lift; dedicated `>= 56 x 56 u` **`SUPER`** button in bottom-right (`ARCADE 16-BIT`) triggers a 2-tile Super-Hop when charged.
  2. **`VIRTUAL D-PAD`:** Crisp `4`-button directional pad (`>= 64 x 64 u` hit targets, `>= 8 u` gaps) centered in the bottom deck plus `SUPER` button on the right.
  3. **`TAP ZONES`:** Large 4-quadrant/edge tap regions across the bottom deck (`LEFT`, `RIGHT`, `UP`, `DOWN`) for one-thumb rapid tapping without swiping.
- **Hardware Keyboard Support:** `WASD` / Arrow keys for 4-way hops, `Space` / `Shift` for Super-Hop, `P` / `Esc` / Android `BACK` to pause/resume cleanly.

### 5.2 HappyPuppyApps Option A Dark-First UI & Modals (`PondHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:**
  - `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `ThemeContrastTest.kt` asserts `>= 4.5:1` text contrast and `>= 3.0:1` UI accent contrast across all palette pairs.
- **Screens & Modals (`>= 48 u` touch targets, `<= 420 u` card width, tabular monospace HUD digits):**
  - **Splash & Studio Intro (`StartupSplashController.kt`):** Android 12+ `#0B1020` system splash with adaptive frog emblem + `splash_branding_happy_puppy.webp`, handing over smoothly into `~1.1 s` tap-to-skip Happy Puppy Presents + Pond Hopper intro.
  - **Title Screen (`READY`):** Mode switcher/CTAs for **`PLAY ARCADE 16-BIT`** (primary emerald/cyan button) and **`CLASSIC 1981`** (secondary card), showing each mode's High Score + Best Stage, plus **`HOW TO PLAY`** (3 visual rule cards: Dodge Traffic & Ride River, Save Lady Frog & Dodge Crocs, Super-Hop & Controls), **`SETTINGS`**, and **`ABOUT`**.
  - **Active Gameplay HUD (`PLAYING`):** Score, High Score, Stage/Biome label, reserve frog icons, `PAUSE` button (`>= 48 u`), shrinking countdown bar, Super-Hop charges, and combo pill.
  - **Pause Modal (`PAUSED`):** **`RESUME`**, **`RESTART`**, **`SETTINGS`**, **`MAIN MENU`** (also triggered automatically on Android `onPause()` / `HOME` / `BACK`).
  - **Game Over Modal (`GAME_OVER`):** Final Score, High Score (`NEW BEST!` badge when beaten), Stage reached, Bays filled, Best Combo, **`PLAY AGAIN`**, and **`MAIN MENU`**.
  - **Settings Modal (Option A Grouped Cards, Every Toggle Wired):**
    1. **Audio & Feedback:** Sound Effects (`On/Off`), Music (`On/Off`), Haptics (`On/Off`).
    2. **Controls:** Touch Preset (`SWIPE + TAP`, `VIRTUAL D-PAD`, `TAP ZONES`).
    3. **Accessibility:** Reduced Motion (`Off/On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
    4. **Data & About:** Reset High Scores (confirmation modal with safe **`Cancel`** default) + **About Pond Hopper** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"` trust pill, Privacy Policy link, Rate on Play link).

---

## 6. Target Repository & Package Tree

```text
/Users/guy/dev/android/games/pond-hopper/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── DESIGN_PLAN.md                           # This research & implementation plan
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_sfx.py                      # 20 SFX + 3 music WAVs + volumedetect audit
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # portrait, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # title_theme, crossing_theme, hurry_theme
        │   │   ├── sfx/                     # 20 normalized WAV effects
        │   │   └── sprites/                 # 5 portrait biome backdrops + 32 alpha-cut sprites
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/pondhopper/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── PondHopperGdxGame.kt     # Thin ApplicationAdapter, ExtendViewport(540, 960), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── PondModels.kt        # GameMode, GamePhase, Direction, LaneEntity, FrogState, SimEvent
        │       │   ├── PondLayout.kt        # Exact 540x960 row/col geometry, bay centers, hurtbox constants
        │       │   ├── StageCatalog.kt      # 5 Arcade biomes + Classic 1981 ramp + fairness-checked lanes
        │       │   ├── LaneEntitySystem.kt  # Wrapping, diving turtles, bay crocs, snakes, otters, bonuses
        │       │   ├── CollisionResolver.kt # Vehicles, river platforms, edge grace, bay funnel, Lady Frog
        │       │   ├── PondEngine.kt        # 60 Hz accumulator, 140 ms input buffer, Super-Hop, scoring, lives
        │       │   └── PondSaveCodec.kt     # Corruption-safe high scores, best stage, control & audio prefs
        │       ├── render/
        │       │   ├── PondSprites.kt       # Texture loader & centralized dispose()
        │       │   ├── BiomeBackdropRenderer.kt # Cover-aspect biome backdrop + animated water/lane cues
        │       │   └── PondWorldRenderer.kt # Painter's order, hop scale/shadow, bonk/splash FX, GL_BLEND
        │       ├── input/
        │       │   └── PondInputController.kt # SWIPE+TAP, VIRTUAL D-PAD, TAP ZONES, Super-Hop, hotkeys
        │       ├── audio/
        │       │   └── PondAudioController.kt # Cooldown SFX, hurry music switch, haptics, reducedMotion
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── PondHudAndModals.kt  # HUD, Timer/Charge bar, Title, How To Play, Pause, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences wrapper backed by PondSaveCodec
        └── test/java/com/happypuppy/pondhopper/sim/
            ├── PondMovementAndBufferTest.kt # Grid hops, 140 ms input buffer, Super-Hop, anti-farming score
            ├── RiverAndHazardsTest.kt       # Log riding, diving turtles, alligator jaw/back, snakes, otters
            ├── HomeBaysAndScoringTest.kt    # 5 bays, funnel vs classic, Fly, Lady Frog, stage clear, 20k life
            ├── StageCatalogFairnessTest.kt  # Proves >= 64 u road gaps & >= 36% river coverage on all stages
            └── SaveCodecAndThemeTest.kt     # Save round-trip, corrupt fallback, WCAG >= 4.5:1 / >= 3.0:1
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & Fairness Proofs
1. Create `/Users/guy/dev/android/games/pond-hopper/` with Gradle `9.9.2` / AGP `9.5.2` / libGDX `1.14.2` config (`targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21), `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills via `sync-skills.sh`.
2. Implement all `sim/` modules (`PondModels.kt`, `PondLayout.kt`, `StageCatalog.kt`, `LaneEntitySystem.kt`, `CollisionResolver.kt`, `PondEngine.kt`, `PondSaveCodec.kt`) with zero Android or libGDX imports.
3. Write `>= 40` deterministic JVM unit tests across the 5 test suites, including `StageCatalogFairnessTest.kt` proving road gap safety and non-submerged river path coverage across all 5 biomes and Classic 1981 stages.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Normalized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit Amiga/SNES arcade pixel-art prefix to generate all `5` portrait biome backdrops and `32` foreground sprites on flat `#FF00FF` magenta (strictly zero pink/magenta on subjects).
2. Run `scripts/process_sprites.py` via `uv` for corner BFS alpha-cut, enclosed interior cutout pass, 2px despill, tight-crop/resize, and dark checkerboard contact-sheet rendering; inspect the contact sheet visually and regenerate any asset with uncut pockets or fringe halos.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png` plus adaptive vector frog emblem launcher icon and `#0B1020` system splash resources.
4. Run `scripts/generate_sfx.py` to synthesize all `20` SFX (`-0.7 dB` peak) and `3` music tracks (`-6.0 dB` peak), and verify every WAV file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Mobile Touch Controls, Audio & Option A UI
1. Implement `PondSprites.kt`, `BiomeBackdropRenderer.kt`, and `PondWorldRenderer.kt` (painter's order, parabolic hop arc + shadow, diving turtle bubble warnings, splash/bonk FX, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `PondInputController.kt` (`SWIPE + TAP`, `VIRTUAL D-PAD`, `TAP ZONES`, `140 ms` input buffer, Super-Hop button, hardware keyboard shortcuts) and `PondAudioController.kt` (cooldown SFX, hurry-up track transition at `<= 10 s`, haptics, `reducedMotion`).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `PondHudAndModals.kt` (Top HUD Bar, Timer/Charge Strip, Title, How To Play, Pause, Game Over, Settings with wired toggles, About), `GameRepository.kt`, `PondHopperGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `am start -W`.
   - Exercise Title, `ARCADE 16-BIT` gameplay (Swipe+Tap, Super-Hop, river crossing, home bay scoring), `CLASSIC 1981` gameplay, Settings control preset switching (`VIRTUAL D-PAD` / `TAP ZONES`), Pause/Resume + `HOME` auto-pause, Game Over, How To Play, and About screen.
   - Confirm clean `logcat` (zero crashes/ANRs/OpenGL errors) and capture verified screenshots into `screenshots/`.
4. Write `README.md` with screenshot gallery, Frogger arcade/Amiga/PC heritage summary, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
