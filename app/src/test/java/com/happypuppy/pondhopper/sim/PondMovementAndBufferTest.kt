package com.happypuppy.pondhopper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PondMovementAndBufferTest {

    private fun stepSeconds(engine: PondEngine, seconds: Float) {
        val steps = (seconds / PondEngine.STEP).toInt()
        repeat(steps) {
            engine.update(PondEngine.STEP)
        }
    }

    private fun clearRoadTraffic(engine: PondEngine) {
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }
    }

    @Test
    fun `startGame initializes Arcade 16-Bit mode with 3 lives and 1 super hop`() {
        val engine = PondEngine()
        assertEquals(GamePhase.READY, engine.phase)
        engine.startGame(GameMode.ARCADE_16BIT)

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(GameMode.ARCADE_16BIT, engine.mode)
        assertEquals(3, engine.lives)
        assertEquals(1, engine.superHopCharges)
        assertEquals(PondLayout.SPAWN_COL, engine.frog.col)
        assertEquals(PondLayout.SPAWN_ROW, engine.frog.row)
    }

    @Test
    fun `cardinal hops move frog cleanly and respect playfield edges`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        clearRoadTraffic(engine)

        // Down on spawn row 0 is clamped
        engine.queueHop(Direction.DOWN)
        assertFalse(engine.frog.isHopping)
        assertEquals(0, engine.frog.row)

        // Hop left to column 0 and verify clamp at col 0
        for (i in 0 until 8) {
            engine.queueHop(Direction.LEFT)
            stepSeconds(engine, 0.14f)
        }
        assertEquals(0, engine.frog.col)

        // Hop right to column 12 and verify clamp at col 12
        for (i in 0 until 15) {
            engine.queueHop(Direction.RIGHT)
            stepSeconds(engine, 0.14f)
        }
        assertEquals(PondLayout.COLS - 1, engine.frog.col)
    }

    @Test
    fun `115 ms hop arc completes in 7 ticks at 60 Hz`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        clearRoadTraffic(engine)

        engine.queueHop(Direction.UP)
        assertTrue(engine.frog.isHopping)
        repeat(6) { engine.update(PondEngine.STEP) }
        assertTrue(engine.frog.isHopping)
        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.isHopping)
        assertEquals(1, engine.frog.row)
    }

    @Test
    fun `140 ms input buffer fires queued hop immediately upon landing`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        clearRoadTraffic(engine)

        // Start hop to Row 1
        engine.queueHop(Direction.UP)
        // Advance 3 ticks (50 ms into 115 ms hop; ~65 ms left < 140 ms buffer TTL)
        repeat(3) { engine.update(PondEngine.STEP) }
        assertTrue(engine.frog.isHopping)

        // Buffer second hop UP during flight
        engine.queueHop(Direction.UP)
        // Finish first hop (4 more ticks) -> landing frame 0 immediately triggers buffered hop
        repeat(4) { engine.update(PondEngine.STEP) }
        assertTrue(engine.frog.isHopping)
        assertEquals(2, engine.frog.hopTargetRow)

        // Finish second hop
        repeat(8) { engine.update(PondEngine.STEP) }
        assertFalse(engine.frog.isHopping)
        assertEquals(2, engine.frog.row)
    }

    @Test
    fun `input buffer expires if hop lasts longer than 140 ms TTL`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        clearRoadTraffic(engine)

        // Super-hop takes 165 ms; queue a buffered hop on tick 0 so 140 ms TTL expires before landing
        assertTrue(engine.queueSuperHop())
        engine.queueHop(Direction.UP)
        repeat(12) { engine.update(PondEngine.STEP) }

        assertFalse(engine.frog.isHopping)
        assertEquals(2, engine.frog.row) // Did not hop a 3rd row
    }

    @Test
    fun `super hop leaps 2 tiles cleanly over lethal intermediate highway traffic`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        // Pack Row 1 wall-to-wall with vehicles so touching Row 1 would kill the frog,
        // while keeping Row 2 clear.
        engine.laneEntities.removeAll { it.row == 2 }
        engine.laneEntities.add(
            LaneEntity(id = 999, row = 1, kind = EntityKind.TRUCK_SEMI, x = PondLayout.colCenterX(PondLayout.SPAWN_COL), speed = 0f, width = 200f)
        )

        assertTrue(engine.queueSuperHop())
        assertEquals(0, engine.superHopCharges)
        stepSeconds(engine, 0.20f)

        assertTrue(engine.frog.alive)
        assertEquals(2, engine.frog.row)
        assertEquals(3, engine.lives)
    }

    @Test
    fun `super hop is disabled in Classic 1981 mode`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        clearRoadTraffic(engine)

        assertEquals(0, engine.superHopCharges)
        assertFalse(engine.queueSuperHop())
        assertFalse(engine.frog.isHopping)
    }

    @Test
    fun `anti-farming prevents re-awarding forward row points on backtracking`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        clearRoadTraffic(engine)

        // Hop forward to Row 1 -> +10
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(10, engine.score)

        // Hop backward to Row 0 -> +0
        engine.queueHop(Direction.DOWN)
        stepSeconds(engine, 0.14f)
        assertEquals(10, engine.score)

        // Hop back to Row 1 -> still +0 (maxRowReachedThisLife is already 1)
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(10, engine.score)

        // Hop forward to Row 2 -> +10 -> total 20
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(20, engine.score)
    }

    @Test
    fun `arcade chain-hop combo ramps x1 to x4 on rapid hops and decays after window`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        clearRoadTraffic(engine)

        // Row 1: x1 (+10)
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(1, engine.comboMultiplier)
        assertEquals(10, engine.score)

        // Row 2: x2 (+20 = 30)
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(2, engine.comboMultiplier)
        assertEquals(30, engine.score)

        // Row 3: x3 (+30 = 60)
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(3, engine.comboMultiplier)
        assertEquals(60, engine.score)

        // Row 4: x4 (+40 = 100)
        engine.queueHop(Direction.UP)
        stepSeconds(engine, 0.14f)
        assertEquals(4, engine.comboMultiplier)
        assertEquals(100, engine.score)
        assertEquals(4, engine.bestComboThisRun)

        // Wait past 1.2s combo decay window
        stepSeconds(engine, 1.35f)
        assertEquals(1, engine.comboMultiplier)
    }

    @Test
    fun `pause and resume freeze simulation timer and traffic`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        val initialX = engine.laneEntities.first().x
        val initialTimer = engine.timerSeconds

        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        stepSeconds(engine, 1.0f)

        assertEquals(initialX, engine.laneEntities.first().x, 0.001f)
        assertEquals(initialTimer, engine.timerSeconds, 0.001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        stepSeconds(engine, 0.5f)
        assertTrue(engine.timerSeconds < initialTimer)
    }
}
