# Pond Hopper - AGENTS.md

Repo-specific contract for **Pond Hopper**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.pondhopper`
- **Stack:** libGDX `1.14.2` (Kotlin, JVM 17 target, JDK 21 toolchain); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; portrait (`ExtendViewport(540f, 960f)`, Y-up); zero `INTERNET` permission.

## Architecture & Invariants
- `sim/`, `ui/PondTheme.kt`, and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests execute deterministically.
- `render/`, `input/`, `audio/`, `ui/`, and `data/` (`GameRepository`) preserve zero-GC `render()` loops, cover-aspect backdrops, `GL_BLEND` restoration after `SpriteBatch.end()`, and full resource disposal in `dispose()`.
- Preserve core gameplay invariants:
  - `ARCADE 16-BIT` (5 cycling biomes, Super-Hop 2-tile leap, chain-hop combo x1..x4, Golden Dragonfly + Clock Beetle pickups, `+6 u` river grace, `+/- 8 u` bay funnel).
  - `CLASSIC 1981` (strict Konami coin-op hitboxes, 30 s timer, Fly, Lady Frog, Diving Turtles, Alligators, Bay Crocs, Snakes, Otters, 20,000 pt extra life).
  - Fairness proofs: highway inter-vehicle gap `>= 64 u` and non-submerged river platform coverage `>= 36%` across all stages.

## Build & Verify
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```
Target `Pixel_10` explicitly with `-s emulator-5564` (never bare `adb` or physical devices).

## Agent Execution

- Use subagents (`invoke_subagent`, `run_workflow`, `/swarm`) and/or Rex panes running separate `agy` instances (`rex split` / `rex window new ... -- agy -i "..."` or `agy -p "..."`) as needed when parallelism, context isolation, or a live monitorable session makes sense. Skip delegation for trivial edits; isolate concurrent writers via `workspace: "share"` or `git worktree add`, and follow `/Users/guy/dev/android/AGENTS.md` (Section 4) and `android-orchestration`.
- Prompt the user **one decision or action at a time** (multiple choice via `ask_question` when available, with `(Recommended)` first and a brief reason; see `/Users/guy/dev/android/AGENTS.md` Section 5).
- **UI Controls:** Prefer clear, recognizable icons over text labels in buttons, toolbars, and compact controls whenever the meaning is obvious (pair icon-only controls with localized `contentDescription`, tooltips where helpful, and `>= 48.dp` touch targets; keep concise text only when an icon alone would be ambiguous).
