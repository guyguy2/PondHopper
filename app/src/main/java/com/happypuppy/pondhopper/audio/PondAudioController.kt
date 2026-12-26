package com.happypuppy.pondhopper.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.pondhopper.sim.DeathReason
import com.happypuppy.pondhopper.sim.GamePhase
import com.happypuppy.pondhopper.sim.PondSaveData
import com.happypuppy.pondhopper.sim.SimEvent

/**
 * Cooldown-throttled SFX player, 3-track chiptune music controller, haptics, and screen shake tracker.
 */
class PondAudioController : Disposable {

    enum class Track {
        NONE,
        TITLE,
        CROSSING,
        HURRY,
    }

    private val sounds: MutableMap<String, Sound> = LinkedHashMap(20)
    private val lastPlayedMs: MutableMap<String, Long> = HashMap(20)

    private var titleMusic: Music? = null
    private var crossingMusic: Music? = null
    private var hurryMusic: Music? = null
    private var currentTrack: Track = Track.NONE

    var shakeTrauma: Float = 0f
        private set

    fun load() {
        val sfxNames = listOf(
            "hop", "super_hop", "hop_wood", "combo_up",
            "splash_drown", "road_bonk", "croc_snap", "snake_hiss",
            "otter_chirp", "shrub_bump", "turtle_bubble", "lady_pickup",
            "fly_eat", "dragonfly_get", "clock_get", "bay_safe",
            "stage_clear", "extra_life", "timer_warn", "ui_click",
        )
        for (name in sfxNames) {
            sounds[name] = Gdx.audio.newSound(Gdx.files.internal("sfx/$name.wav"))
        }

        titleMusic = loadMusic("music/title_theme.wav")
        crossingMusic = loadMusic("music/crossing_theme.wav")
        hurryMusic = loadMusic("music/hurry_theme.wav")
    }

    internal fun attachMusicForTest(title: Music?, crossing: Music?, hurry: Music?) {
        titleMusic = title
        crossingMusic = crossing
        hurryMusic = hurry
        currentTrack = Track.NONE
    }

    private fun loadMusic(path: String): Music =
        Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
            isLooping = true
            volume = 0.72f
        }

    fun playUiClick(settings: PondSaveData) {
        playSfx("ui_click", settings.soundEnabled, 0.75f)
        vibrate(14, settings.hapticsEnabled)
    }

    fun handleEvent(event: SimEvent, settings: PondSaveData, effectiveReducedMotion: Boolean) {
        when (event) {
            SimEvent.Hop -> playSfx("hop", settings.soundEnabled, 0.75f)
            SimEvent.HopWood -> playSfx("hop_wood", settings.soundEnabled, 0.78f)
            SimEvent.SuperHop -> {
                playSfx("super_hop", settings.soundEnabled, 0.88f)
                vibrate(25, settings.hapticsEnabled)
            }
            is SimEvent.ComboUp -> playSfx("combo_up", settings.soundEnabled, 0.72f)
            SimEvent.TurtleBubble -> playSfx("turtle_bubble", settings.soundEnabled, 0.55f)
            is SimEvent.LadyPickup -> {
                playSfx("lady_pickup", settings.soundEnabled, 0.85f)
                vibrate(22, settings.hapticsEnabled)
            }
            is SimEvent.FlyEat -> {
                playSfx("fly_eat", settings.soundEnabled, 0.85f)
                vibrate(20, settings.hapticsEnabled)
            }
            is SimEvent.DragonflyPickup -> {
                playSfx("dragonfly_get", settings.soundEnabled, 0.90f)
                vibrate(30, settings.hapticsEnabled)
            }
            is SimEvent.ClockPickup -> {
                playSfx("clock_get", settings.soundEnabled, 0.88f)
                vibrate(22, settings.hapticsEnabled)
            }
            is SimEvent.BaySafe -> {
                playSfx("bay_safe", settings.soundEnabled, 0.90f)
                vibrate(35, settings.hapticsEnabled)
            }
            is SimEvent.StageClear -> {
                playSfx("stage_clear", settings.soundEnabled, 0.95f)
                vibrate(55, settings.hapticsEnabled)
            }
            SimEvent.ExtraLife -> {
                playSfx("extra_life", settings.soundEnabled, 0.95f)
                vibrate(45, settings.hapticsEnabled)
            }
            SimEvent.TimerLow -> playSfx("timer_warn", settings.soundEnabled, 0.88f)
            is SimEvent.Death -> {
                val key = when (event.reason) {
                    DeathReason.ROAD_BONK -> "road_bonk"
                    DeathReason.DROWNED, DeathReason.OFF_SCREEN -> "splash_drown"
                    DeathReason.CROC_BITE -> "croc_snap"
                    DeathReason.SNAKE_BITE -> "snake_hiss"
                    DeathReason.OTTER_BITE -> "otter_chirp"
                    DeathReason.SHRUB_BONK, DeathReason.BAY_OCCUPIED -> "shrub_bump"
                    DeathReason.TIMEOUT -> "timer_warn"
                }
                playSfx(key, settings.soundEnabled, 0.95f)
                vibrate(70, settings.hapticsEnabled)
                if (!effectiveReducedMotion) {
                    shakeTrauma = 1.0f
                }
            }
            SimEvent.GameOver -> Unit
        }
    }

    fun stepShake(dt: Float) {
        if (shakeTrauma > 0f) {
            shakeTrauma = (shakeTrauma - dt * 2.6f).coerceAtLeast(0f)
        }
    }

    fun syncMusic(
        splashActive: Boolean,
        phase: GamePhase,
        timerLow: Boolean,
        musicEnabled: Boolean,
    ) {
        val desired = desiredTrack(splashActive, phase, timerLow, musicEnabled)
        if (desired == currentTrack) return
        if (currentTrack != Track.NONE) {
            stopAllMusic()
        }
        currentTrack = desired
        when (desired) {
            Track.TITLE -> titleMusic?.play()
            Track.CROSSING -> crossingMusic?.play()
            Track.HURRY -> hurryMusic?.play()
            Track.NONE -> Unit
        }
    }

    fun pauseMusic() {
        titleMusic?.let { if (it.isPlaying) it.pause() }
        crossingMusic?.let { if (it.isPlaying) it.pause() }
        hurryMusic?.let { if (it.isPlaying) it.pause() }
        currentTrack = Track.NONE
    }

    private fun stopAllMusic() {
        titleMusic?.let { if (it.isPlaying) it.stop() }
        crossingMusic?.let { if (it.isPlaying) it.stop() }
        hurryMusic?.let { if (it.isPlaying) it.stop() }
        currentTrack = Track.NONE
    }

    private fun playSfx(name: String, enabled: Boolean, volume: Float) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[name] ?: 0L
        if (now - prev < COOLDOWN_MS) return
        val sound = sounds[name] ?: return
        lastPlayedMs[name] = now
        sound.play(volume)
    }

    private fun vibrate(ms: Int, enabled: Boolean) {
        if (!enabled) return
        try {
            Gdx.input.vibrate(ms)
        } catch (_: Throwable) {
            // Ignore on devices/emulators without vibrator service
        }
    }

    override fun dispose() {
        stopAllMusic()
        for (s in sounds.values) {
            s.dispose()
        }
        sounds.clear()
        titleMusic?.dispose()
        crossingMusic?.dispose()
        hurryMusic?.dispose()
        titleMusic = null
        crossingMusic = null
        hurryMusic = null
    }

    companion object {
        private const val COOLDOWN_MS = 45L

        fun desiredTrack(
            splashActive: Boolean,
            phase: GamePhase,
            timerLow: Boolean,
            musicEnabled: Boolean,
        ): Track {
            if (splashActive || !musicEnabled || phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER) {
                return Track.NONE
            }
            return when (phase) {
                GamePhase.READY -> Track.TITLE
                GamePhase.PLAYING -> if (timerLow) Track.HURRY else Track.CROSSING
                GamePhase.STAGE_CLEAR -> Track.TITLE
                GamePhase.PAUSED, GamePhase.GAME_OVER -> Track.NONE
            }
        }
    }
}
