package com.happypuppy.pondhopper.audio

import com.badlogic.gdx.audio.Music
import com.happypuppy.pondhopper.sim.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PondAudioControllerTest {

    private class FakeMusic : Music {
        var playing = false
        var playCalls = 0
        var stopCalls = 0
        var pauseCalls = 0
        private var looping = false
        private var vol = 1f

        override fun play() {
            playCalls++
            playing = true
        }

        override fun pause() {
            pauseCalls++
            playing = false
        }

        override fun stop() {
            stopCalls++
            playing = false
        }

        override fun isPlaying(): Boolean = playing
        override fun setLooping(isLooping: Boolean) { looping = isLooping }
        override fun isLooping(): Boolean = looping
        override fun setVolume(volume: Float) { vol = volume }
        override fun getVolume(): Float = vol
        override fun setPan(pan: Float, volume: Float) = Unit
        override fun setPosition(position: Float) = Unit
        override fun getPosition(): Float = 0f
        override fun dispose() = Unit
        override fun setOnCompletionListener(listener: Music.OnCompletionListener?) = Unit
    }

    @Test
    fun `syncMusic issues zero redundant stop calls when muted paused splash or game over`() {
        val title = FakeMusic()
        val crossing = FakeMusic()
        val hurry = FakeMusic()
        val controller = PondAudioController()
        controller.attachMusicForTest(title, crossing, hurry)

        // Repeated frames while muted, during splash, paused, or game over must not spam stop()
        repeat(120) {
            controller.syncMusic(splashActive = true, phase = GamePhase.READY, timerLow = false, musicEnabled = true)
            controller.syncMusic(splashActive = false, phase = GamePhase.PLAYING, timerLow = false, musicEnabled = false)
            controller.syncMusic(splashActive = false, phase = GamePhase.PAUSED, timerLow = false, musicEnabled = true)
            controller.syncMusic(splashActive = false, phase = GamePhase.GAME_OVER, timerLow = false, musicEnabled = true)
        }

        assertEquals(0, title.stopCalls)
        assertEquals(0, crossing.stopCalls)
        assertEquals(0, hurry.stopCalls)
    }

    @Test
    fun `syncMusic transitions cleanly and stops only the active track once`() {
        val title = FakeMusic()
        val crossing = FakeMusic()
        val hurry = FakeMusic()
        val controller = PondAudioController()
        controller.attachMusicForTest(title, crossing, hurry)

        // Start TITLE
        repeat(60) {
            controller.syncMusic(splashActive = false, phase = GamePhase.READY, timerLow = false, musicEnabled = true)
        }
        assertEquals(1, title.playCalls)
        assertTrue(title.isPlaying)
        assertEquals(0, title.stopCalls)
        assertEquals(0, crossing.stopCalls)
        assertEquals(0, hurry.stopCalls)

        // Switch to CROSSING -> only title stops once
        repeat(60) {
            controller.syncMusic(splashActive = false, phase = GamePhase.PLAYING, timerLow = false, musicEnabled = true)
        }
        assertEquals(1, title.stopCalls)
        assertEquals(1, crossing.playCalls)
        assertTrue(crossing.isPlaying)
        assertFalse(title.isPlaying)
        assertEquals(0, hurry.stopCalls)

        // Switch to HURRY -> only crossing stops once
        controller.syncMusic(splashActive = false, phase = GamePhase.PLAYING, timerLow = true, musicEnabled = true)
        assertEquals(1, crossing.stopCalls)
        assertEquals(1, hurry.playCalls)
        assertTrue(hurry.isPlaying)

        // Pause for 180 frames -> hurry stops once, never spammed again
        repeat(180) {
            controller.syncMusic(splashActive = false, phase = GamePhase.PAUSED, timerLow = true, musicEnabled = true)
        }
        assertEquals(1, hurry.stopCalls)
        assertEquals(1, title.stopCalls)
        assertEquals(1, crossing.stopCalls)
    }
}
