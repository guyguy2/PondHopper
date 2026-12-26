package com.happypuppy.pondhopper.sim

import com.happypuppy.pondhopper.ui.PondTheme
import com.happypuppy.pondhopper.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveCodecAndThemeTest {

    private class InMemoryStore : KeyValueStore {
        val ints = mutableMapOf<String, Int>()
        val bools = mutableMapOf<String, Boolean>()
        var throwOnRead = false

        override fun getInt(key: String, defaultValue: Int): Int {
            if (throwOnRead) error("Corrupt read")
            return ints[key] ?: defaultValue
        }

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
            if (throwOnRead) error("Corrupt read")
            return bools[key] ?: defaultValue
        }

        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }

        override fun putBoolean(key: String, value: Boolean) {
            bools[key] = value
        }

        override fun flush() = Unit
    }

    @Test
    fun `save codec round-trips valid Arcade and Classic stats and settings`() {
        val store = InMemoryStore()
        val input = PondSaveData(
            arcadeHighScore = 14_250,
            classicHighScore = 8_910,
            bestStageArcade = 6,
            bestStageClassic = 3,
            soundEnabled = false,
            musicEnabled = true,
            hapticsEnabled = false,
            controlScheme = ControlScheme.VIRTUAL_DPAD,
            reducedMotion = true,
        )
        PondSaveCodec.write(store, input)
        val loaded = PondSaveCodec.read(store)
        assertEquals(input, loaded)
    }

    @Test
    fun `save codec clamps corrupt negative and out-of-range values safely`() {
        val store = InMemoryStore().apply {
            ints[PondSaveCodec.KEY_ARCADE_HIGH_SCORE] = -999
            ints[PondSaveCodec.KEY_CLASSIC_HIGH_SCORE] = Int.MAX_VALUE
            ints[PondSaveCodec.KEY_BEST_STAGE_ARCADE] = 0
            ints[PondSaveCodec.KEY_CONTROL_SCHEME] = 42
        }
        val loaded = PondSaveCodec.read(store)
        assertEquals(0, loaded.arcadeHighScore)
        assertEquals(PondSaveCodec.MAX_PLAUSIBLE_SCORE, loaded.classicHighScore)
        assertEquals(1, loaded.bestStageArcade)
        assertEquals(ControlScheme.SWIPE_TAP, loaded.controlScheme)
    }

    @Test
    fun `save codec falls back to defaults when preference reads throw`() {
        val store = InMemoryStore().apply { throwOnRead = true }
        val loaded = PondSaveCodec.read(store)
        assertEquals(PondSaveData(), loaded)
    }

    @Test
    fun `startup splash controller honors dt clamp, tap-to-skip, and reduced motion`() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)

        // Huge cold-start spike clamped to 0.05s
        splash.step(3.0f, reducedMotion = false)
        assertTrue(splash.isActive)
        assertTrue(splash.progress < 0.1f)

        assertTrue(splash.skip())
        assertFalse(splash.isActive)
        assertFalse(splash.skip())

        val rmSplash = StartupSplashController()
        rmSplash.step(0.1f, reducedMotion = true)
        assertEquals(1f, rmSplash.contentAlpha, 0.001f)
        assertEquals(1f, rmSplash.contentScale, 0.001f)
    }

    @Test
    fun `WCAG text contrast meets at least 4_5 to 1 across Option A surfaces`() {
        val primaryOnCard = PondTheme.contrastRatio(PondTheme.TEXT_PRIMARY_HEX, PondTheme.SURFACE_HUD_HEX)
        val primaryOnElevated = PondTheme.contrastRatio(PondTheme.TEXT_PRIMARY_HEX, PondTheme.SURFACE_CARD_ELEVATED_HEX)
        val secondaryOnCard = PondTheme.contrastRatio(PondTheme.TEXT_SECONDARY_HEX, PondTheme.SURFACE_HUD_HEX)
        val darkTextOnPrimaryCta = PondTheme.contrastRatio(PondTheme.BUTTON_TEXT_DARK_HEX, PondTheme.ACCENT_PRIMARY_HEX)
        val darkTextOnSuccessCta = PondTheme.contrastRatio(PondTheme.BUTTON_TEXT_DARK_HEX, PondTheme.ACCENT_SUCCESS_HEX)

        assertTrue("primaryOnCard $primaryOnCard < 4.5", primaryOnCard >= 4.5)
        assertTrue("primaryOnElevated $primaryOnElevated < 4.5", primaryOnElevated >= 4.5)
        assertTrue("secondaryOnCard $secondaryOnCard < 4.5", secondaryOnCard >= 4.5)
        assertTrue("darkTextOnPrimaryCta $darkTextOnPrimaryCta < 4.5", darkTextOnPrimaryCta >= 4.5)
        assertTrue("darkTextOnSuccessCta $darkTextOnSuccessCta < 4.5", darkTextOnSuccessCta >= 4.5)
    }

    @Test
    fun `WCAG UI accent contrast meets at least 3_0 to 1 on dark HUD surfaces`() {
        val cyanOnCard = PondTheme.contrastRatio(PondTheme.ACCENT_PRIMARY_HEX, PondTheme.SURFACE_HUD_HEX)
        val warnOnCard = PondTheme.contrastRatio(PondTheme.ACCENT_WARN_HEX, PondTheme.SURFACE_HUD_HEX)
        val dangerOnCard = PondTheme.contrastRatio(PondTheme.ACCENT_DANGER_HEX, PondTheme.SURFACE_HUD_HEX)
        val successOnCard = PondTheme.contrastRatio(PondTheme.ACCENT_SUCCESS_HEX, PondTheme.SURFACE_HUD_HEX)

        assertTrue("cyanOnCard $cyanOnCard < 3.0", cyanOnCard >= 3.0)
        assertTrue("warnOnCard $warnOnCard < 3.0", warnOnCard >= 3.0)
        assertTrue("dangerOnCard $dangerOnCard < 3.0", dangerOnCard >= 3.0)
        assertTrue("successOnCard $successOnCard < 3.0", successOnCard >= 3.0)
    }

    @Test
    fun `control scheme cycles cleanly through all 3 mobile presets`() {
        assertEquals(ControlScheme.VIRTUAL_DPAD, ControlScheme.SWIPE_TAP.next())
        assertEquals(ControlScheme.TAP_ZONES, ControlScheme.VIRTUAL_DPAD.next())
        assertEquals(ControlScheme.SWIPE_TAP, ControlScheme.TAP_ZONES.next())
    }

    @Test
    fun `resetting high scores preserves user audio and control preferences`() {
        val store = InMemoryStore()
        val original = PondSaveData(
            arcadeHighScore = 25_000,
            classicHighScore = 12_000,
            bestStageArcade = 5,
            bestStageClassic = 4,
            soundEnabled = false,
            musicEnabled = true,
            hapticsEnabled = false,
            controlScheme = ControlScheme.TAP_ZONES,
            reducedMotion = true,
        )
        PondSaveCodec.write(store, original)
        val reset = original.copy(
            arcadeHighScore = 0,
            classicHighScore = 0,
            bestStageArcade = 1,
            bestStageClassic = 1,
        )
        PondSaveCodec.write(store, reset)
        val loaded = PondSaveCodec.read(store)
        assertEquals(0, loaded.arcadeHighScore)
        assertEquals(0, loaded.classicHighScore)
        assertFalse(loaded.soundEnabled)
        assertTrue(loaded.musicEnabled)
        assertFalse(loaded.hapticsEnabled)
        assertEquals(ControlScheme.TAP_ZONES, loaded.controlScheme)
        assertTrue(loaded.reducedMotion)
    }

    @Test
    fun `run best tracker persists mid-run progress and preserves new-best badge without resurrecting reset scores`() {
        val tracker = RunBestTracker()
        tracker.beginRun(existingBestScore = 1_000)

        // READY or zero-progress stage 1 does not trigger pointless writes
        assertFalse(tracker.shouldPersist(GamePhase.READY, score = 1_500, stage = 2))
        assertFalse(tracker.shouldPersist(GamePhase.PLAYING, score = 0, stage = 1))

        // Surpassing high score mid-run on Pause, StageClear, Restart, or Exit must persist
        assertTrue(tracker.shouldPersist(GamePhase.PLAYING, score = 1_400, stage = 1))
        assertTrue(tracker.shouldPersist(GamePhase.PAUSED, score = 1_400, stage = 2))
        assertTrue(tracker.shouldPersist(GamePhase.STAGE_CLEAR, score = 2_200, stage = 2))

        // Even if mid-run pause already persisted 1_400 to storage, Game Over still detects NEW BEST vs pre-run 1_000
        assertTrue(tracker.evaluateGameOverNewBest(score = 1_400))
        assertTrue(tracker.isNewBestRun)

        // Resetting high scores while paused suppresses persisting the stale paused run
        tracker.beginRun(existingBestScore = 500)
        assertTrue(tracker.shouldPersist(GamePhase.PAUSED, score = 3_000, stage = 3))
        tracker.onScoresReset()
        assertFalse("Reset scores must not be resurrected by paused run", tracker.shouldPersist(GamePhase.PAUSED, score = 3_000, stage = 3))
        assertFalse(tracker.evaluateGameOverNewBest(score = 3_000))

        // Starting a fresh run clears suppression and tracks normally again
        tracker.beginRun(existingBestScore = 0)
        assertTrue(tracker.shouldPersist(GamePhase.PLAYING, score = 120, stage = 1))
        assertTrue(tracker.evaluateGameOverNewBest(score = 120))
    }
}
