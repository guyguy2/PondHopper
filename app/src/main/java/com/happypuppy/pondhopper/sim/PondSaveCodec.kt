package com.happypuppy.pondhopper.sim

/**
 * Corruption-safe serialization and validation for Pond Hopper local preferences.
 * Pure Kotlin (zero android.* or com.badlogic.gdx.* imports).
 */
interface KeyValueStore {
    fun getInt(key: String, defaultValue: Int): Int
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putInt(key: String, value: Int)
    fun putBoolean(key: String, value: Boolean)
    fun flush()
}

object PondSaveCodec {
    const val KEY_ARCADE_HIGH_SCORE = "arcade_high_score"
    const val KEY_CLASSIC_HIGH_SCORE = "classic_high_score"
    const val KEY_BEST_STAGE_ARCADE = "best_stage_arcade"
    const val KEY_BEST_STAGE_CLASSIC = "best_stage_classic"
    const val KEY_SOUND_ENABLED = "sound_enabled"
    const val KEY_MUSIC_ENABLED = "music_enabled"
    const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    const val KEY_CONTROL_SCHEME = "control_scheme"
    const val KEY_REDUCED_MOTION = "reduced_motion"

    const val MAX_PLAUSIBLE_SCORE = 99_999_999
    const val MAX_PLAUSIBLE_STAGE = 999

    fun sanitize(data: PondSaveData): PondSaveData = PondSaveData(
        arcadeHighScore = data.arcadeHighScore.coerceIn(0, MAX_PLAUSIBLE_SCORE),
        classicHighScore = data.classicHighScore.coerceIn(0, MAX_PLAUSIBLE_SCORE),
        bestStageArcade = data.bestStageArcade.coerceIn(1, MAX_PLAUSIBLE_STAGE),
        bestStageClassic = data.bestStageClassic.coerceIn(1, MAX_PLAUSIBLE_STAGE),
        soundEnabled = data.soundEnabled,
        musicEnabled = data.musicEnabled,
        hapticsEnabled = data.hapticsEnabled,
        controlScheme = data.controlScheme,
        reducedMotion = data.reducedMotion,
    )

    fun read(store: KeyValueStore): PondSaveData {
        val arcadeHigh = safeInt(store, KEY_ARCADE_HIGH_SCORE, 0).coerceIn(0, MAX_PLAUSIBLE_SCORE)
        val classicHigh = safeInt(store, KEY_CLASSIC_HIGH_SCORE, 0).coerceIn(0, MAX_PLAUSIBLE_SCORE)
        val bestArcade = safeInt(store, KEY_BEST_STAGE_ARCADE, 1).coerceIn(1, MAX_PLAUSIBLE_STAGE)
        val bestClassic = safeInt(store, KEY_BEST_STAGE_CLASSIC, 1).coerceIn(1, MAX_PLAUSIBLE_STAGE)
        val sound = safeBool(store, KEY_SOUND_ENABLED, true)
        val music = safeBool(store, KEY_MUSIC_ENABLED, true)
        val haptics = safeBool(store, KEY_HAPTICS_ENABLED, true)
        val scheme = ControlScheme.fromId(safeInt(store, KEY_CONTROL_SCHEME, ControlScheme.SWIPE_TAP.id))
        val reducedMotion = safeBool(store, KEY_REDUCED_MOTION, false)

        return PondSaveData(
            arcadeHighScore = arcadeHigh,
            classicHighScore = classicHigh,
            bestStageArcade = bestArcade,
            bestStageClassic = bestClassic,
            soundEnabled = sound,
            musicEnabled = music,
            hapticsEnabled = haptics,
            controlScheme = scheme,
            reducedMotion = reducedMotion,
        )
    }

    fun write(store: KeyValueStore, raw: PondSaveData) {
        val data = sanitize(raw)
        try {
            store.putInt(KEY_ARCADE_HIGH_SCORE, data.arcadeHighScore)
            store.putInt(KEY_CLASSIC_HIGH_SCORE, data.classicHighScore)
            store.putInt(KEY_BEST_STAGE_ARCADE, data.bestStageArcade)
            store.putInt(KEY_BEST_STAGE_CLASSIC, data.bestStageClassic)
            store.putBoolean(KEY_SOUND_ENABLED, data.soundEnabled)
            store.putBoolean(KEY_MUSIC_ENABLED, data.musicEnabled)
            store.putBoolean(KEY_HAPTICS_ENABLED, data.hapticsEnabled)
            store.putInt(KEY_CONTROL_SCHEME, data.controlScheme.id)
            store.putBoolean(KEY_REDUCED_MOTION, data.reducedMotion)
            store.flush()
        } catch (_: Throwable) {
            // Keep gameplay resilient if local storage fails.
        }
    }

    private fun safeInt(store: KeyValueStore, key: String, fallback: Int): Int =
        try {
            store.getInt(key, fallback)
        } catch (_: Throwable) {
            fallback
        }

    private fun safeBool(store: KeyValueStore, key: String, fallback: Boolean): Boolean =
        try {
            store.getBoolean(key, fallback)
        } catch (_: Throwable) {
            fallback
        }
}

/**
 * Pure-Kotlin run-best persistence tracker.
 * Captures pre-run high score at run start so mid-run checkpoints (Pause, Stage Clear,
 * Restart, Main Menu, OS process kill) persist new bests safely while preserving accurate
 * "NEW BEST SCORE!" badges on Game Over and preventing Reset High Scores resurrection.
 */
class RunBestTracker {
    var preRunBestScore: Int = 0
        private set
    var isNewBestRun: Boolean = false
        private set
    var suppressedAfterReset: Boolean = false
        private set

    fun beginRun(existingBestScore: Int) {
        preRunBestScore = existingBestScore.coerceAtLeast(0)
        isNewBestRun = false
        suppressedAfterReset = false
    }

    fun onScoresReset() {
        preRunBestScore = 0
        isNewBestRun = false
        suppressedAfterReset = true
    }

    fun shouldPersist(phase: GamePhase, score: Int, stage: Int): Boolean {
        if (suppressedAfterReset) return false
        if (phase == GamePhase.READY) return false
        return score > 0 || stage > 1
    }

    fun evaluateGameOverNewBest(score: Int): Boolean {
        isNewBestRun = !suppressedAfterReset && score > preRunBestScore
        return isNewBestRun
    }
}
