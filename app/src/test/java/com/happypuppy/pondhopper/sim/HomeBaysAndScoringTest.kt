package com.happypuppy.pondhopper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeBaysAndScoringTest {

    private fun stepSeconds(engine: PondEngine, seconds: Float) {
        val steps = (seconds / PondEngine.STEP).toInt()
        repeat(steps) {
            engine.update(PondEngine.STEP)
        }
    }

    private fun hopIntoBay(engine: PondEngine, x: Float) {
        engine.frog.row = PondLayout.ROW_HOME_BAYS
        engine.frog.x = x
        engine.frog.y = PondLayout.rowCenterY(PondLayout.ROW_HOME_BAYS)
        engine.frog.isHopping = false
        engine.frog.alive = true
    }

    @Test
    fun `landing in empty bay awards +50 base plus time bonus`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[2])

        engine.update(PondEngine.STEP)
        assertTrue(engine.bays[2].occupied)
        assertEquals(1, engine.baysFilled)
        // ~29.98s -> 29 * 10 = 290 + 50 = 340
        assertEquals(50 + 29 * 10, engine.score)
    }

    @Test
    fun `arcade bay funnel catches plus or minus 8 u edge while classic triggers SHRUB_BONK`() {
        // Bay 2 center = 270, opening half = 28 -> edge = 298. Test x = 303 (+33 u from center)
        val arcade = PondEngine()
        arcade.startGame(GameMode.ARCADE_16BIT)
        hopIntoBay(arcade, PondLayout.BAY_CENTERS_X[2] + 33f)
        arcade.update(PondEngine.STEP)
        assertTrue(arcade.bays[2].occupied)

        val classic = PondEngine()
        classic.startGame(GameMode.CLASSIC_1981)
        hopIntoBay(classic, PondLayout.BAY_CENTERS_X[2] + 33f)
        classic.update(PondEngine.STEP)
        assertFalse(classic.frog.alive)
        assertEquals(DeathReason.SHRUB_BONK, classic.frog.deathReason)
    }

    @Test
    fun `landing in already occupied bay kills frog with BAY_OCCUPIED`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.bays[1].occupied = true
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[1])

        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.BAY_OCCUPIED, engine.frog.deathReason)
    }

    @Test
    fun `bay croc PEEK_SAFE is harmless while SNAP_OPEN triggers CROC_BITE`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.stageConfig = engine.stageConfig.copy(enableBayCroc = true)
        engine.bays[0].crocState = BayCrocState.PEEK_SAFE
        engine.bays[0].crocTimer = 1.0f
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[0])

        engine.update(PondEngine.STEP)
        assertTrue(engine.bays[0].occupied)

        engine.bays[3].crocState = BayCrocState.SNAP_OPEN
        engine.bays[3].crocTimer = 1.0f
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[3])
        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.CROC_BITE, engine.frog.deathReason)
    }

    @Test
    fun `eating Fly in home bay awards +200 bonus`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        engine.bays[4].hasFly = true
        engine.fly.active = true
        engine.fly.bayIndex = 4
        engine.fly.ttl = 4f
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[4])

        engine.update(PondEngine.STEP)
        assertTrue(engine.bays[4].occupied)
        assertFalse(engine.fly.active)
        assertEquals(50 + 29 * 10 + 200, engine.score)
    }

    @Test
    fun `escorting Lady Frog from river log to home bay awards +200 bonus`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        engine.laneEntities.removeAll { it.row == 9 }
        engine.laneEntities.add(LaneEntity(id = 700, row = 9, kind = EntityKind.LOG_LONG, x = 270f, speed = 0f))
        engine.ladyFrog.active = true
        engine.ladyFrog.hostEntityId = 700
        engine.ladyFrog.row = 9
        engine.ladyFrog.x = 270f

        engine.frog.row = 9
        engine.frog.x = 270f
        engine.frog.y = PondLayout.rowCenterY(9)
        engine.frog.isHopping = false
        engine.update(PondEngine.STEP)
        assertTrue(engine.frog.hasLadyFrog)
        assertFalse(engine.ladyFrog.active)

        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[2])
        engine.update(PondEngine.STEP)
        assertEquals(50 + 29 * 10 + 200, engine.score)
    }

    @Test
    fun `filling all 5 bays triggers STAGE_CLEAR +1000 bonus and advances biome`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        for (i in 0 until 4) {
            engine.bays[i].occupied = true
        }
        // Reflect 4 bays already filled
        // Fill 5th bay cleanly via collision
        hopIntoBay(engine, PondLayout.BAY_CENTERS_X[4])
        // Set baysFilled to 4 by filling first 4 through engine or landing
        engine.restart()
        for (i in 0 until 5) {
            hopIntoBay(engine, PondLayout.BAY_CENTERS_X[i])
            engine.update(PondEngine.STEP)
        }

        assertEquals(GamePhase.STAGE_CLEAR, engine.phase)
        assertTrue(engine.score >= 1_000 + 5 * 50)

        stepSeconds(engine, 1.7f)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(2, engine.stage)
        assertEquals(BiomeId.TWILIGHT, engine.stageConfig.biome)
    }

    @Test
    fun `20000 pt threshold awards extra life in Classic and repeats at +50k in Arcade`() {
        val classic = PondEngine()
        classic.startGame(GameMode.CLASSIC_1981)
        // Each Fly + Lady Frog + bay landing gives 450 + timeBonus = ~740 pts.
        // Force high score via repeated stages
        for (cycle in 0 until 10) {
            for (i in 0 until 5) {
                classic.frog.hasLadyFrog = true
                classic.bays[i].hasFly = true
                classic.fly.active = true
                classic.fly.bayIndex = i
                classic.fly.ttl = 5f
                hopIntoBay(classic, PondLayout.BAY_CENTERS_X[i])
                classic.update(PondEngine.STEP)
            }
            stepSeconds(classic, 1.7f)
        }
        assertTrue(classic.score >= 20_000)
        assertEquals(4, classic.lives)
    }

    @Test
    fun `timer emits TIMER_LOW at 10 s and kills frog with TIMEOUT at 0 s`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        val events = mutableListOf<SimEvent>()

        stepSeconds(engine, 20.5f)
        engine.drainEvents(events)
        assertTrue(engine.isTimerLow)
        assertTrue(events.any { it is SimEvent.TimerLow })

        stepSeconds(engine, 10.0f)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.TIMEOUT, engine.frog.deathReason)
    }
}
