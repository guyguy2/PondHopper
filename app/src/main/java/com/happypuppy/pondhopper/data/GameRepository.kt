package com.happypuppy.pondhopper.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.pondhopper.sim.ControlScheme
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.KeyValueStore
import com.happypuppy.pondhopper.sim.PondSaveCodec
import com.happypuppy.pondhopper.sim.PondSaveData

/**
 * Local Preferences repository backed by pure-Kotlin PondSaveCodec.
 */
class GameRepository(
    prefs: Preferences = Gdx.app.getPreferences(PREFS_NAME),
) {
    private val store = object : KeyValueStore {
        override fun getInt(key: String, defaultValue: Int): Int = prefs.getInteger(key, defaultValue)
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
        override fun putInt(key: String, value: Int) {
            prefs.putInteger(key, value)
        }
        override fun putBoolean(key: String, value: Boolean) {
            prefs.putBoolean(key, value)
        }
        override fun flush() {
            prefs.flush()
        }
    }

    private var cached: PondSaveData = PondSaveCodec.read(store)

    fun current(): PondSaveData = cached

    fun update(transform: (PondSaveData) -> PondSaveData): PondSaveData {
        val next = PondSaveCodec.sanitize(transform(cached))
        cached = next
        PondSaveCodec.write(store, next)
        return next
    }

    fun recordRunResult(mode: GameMode, score: Int, stageReached: Int): Boolean {
        val safeScore = score.coerceAtLeast(0)
        val safeStage = stageReached.coerceAtLeast(1)
        val prevHigh = cached.highScoreFor(mode)
        val prevBestStage = cached.bestStageFor(mode)
        val isNewBest = safeScore > prevHigh
        if (safeScore <= prevHigh && safeStage <= prevBestStage) {
            return false
        }
        update { data ->
            if (mode == GameMode.ARCADE_16BIT) {
                data.copy(
                    arcadeHighScore = maxOf(data.arcadeHighScore, safeScore),
                    bestStageArcade = maxOf(data.bestStageArcade, safeStage),
                )
            } else {
                data.copy(
                    classicHighScore = maxOf(data.classicHighScore, safeScore),
                    bestStageClassic = maxOf(data.bestStageClassic, safeStage),
                )
            }
        }
        return isNewBest
    }

    fun resetHighScores(): PondSaveData = update { data ->
        data.copy(
            arcadeHighScore = 0,
            classicHighScore = 0,
            bestStageArcade = 1,
            bestStageClassic = 1,
        )
    }

    fun toggleSound(): PondSaveData = update { it.copy(soundEnabled = !it.soundEnabled) }
    fun toggleMusic(): PondSaveData = update { it.copy(musicEnabled = !it.musicEnabled) }
    fun toggleHaptics(): PondSaveData = update { it.copy(hapticsEnabled = !it.hapticsEnabled) }
    fun cycleControlScheme(): PondSaveData = update { it.copy(controlScheme = it.controlScheme.next()) }
    fun toggleReducedMotion(): PondSaveData = update { it.copy(reducedMotion = !it.reducedMotion) }

    companion object {
        const val PREFS_NAME = "pond_hopper_prefs"
    }
}
