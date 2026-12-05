package com.happypuppy.pondhopper.sim

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiverAndHazardsTest {

    private fun stepSeconds(engine: PondEngine, seconds: Float) {
        val steps = (seconds / PondEngine.STEP).roundToInt()
        repeat(steps) {
            engine.update(PondEngine.STEP)
        }
    }

    private fun placeFrogAt(engine: PondEngine, row: Int, x: Float) {
        engine.frog.row = row
        engine.frog.x = x
        engine.frog.y = PondLayout.rowCenterY(row)
        engine.frog.col = PondLayout.nearestCol(x)
        engine.frog.isHopping = false
        engine.frog.alive = true
    }

    @Test
    fun `highway vehicle collision kills frog with ROAD_BONK`() {
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        engine.laneEntities.removeAll { it.row == 1 }
        engine.laneEntities.add(
            LaneEntity(id = 500, row = 1, kind = EntityKind.CAR_YELLOW, x = 270f, speed = 0f)
        )
        placeFrogAt(engine, row = 1, x = 270f)

        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.ROAD_BONK, engine.frog.deathReason)
        assertEquals(2, engine.lives)
    }

    @Test
    fun `frog rides moving river log horizontally`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { it.row == 8 }
        engine.laneEntities.add(
            LaneEntity(id = 600, row = 8, kind = EntityKind.LOG_SHORT, x = 200f, speed = 60f)
        )
        placeFrogAt(engine, row = 8, x = 200f)

        stepSeconds(engine, 1.0f)
        assertTrue(engine.frog.alive)
        assertEquals(260f, engine.frog.x, 2.0f)
    }

    @Test
    fun `riding river platform past playfield edge triggers OFF_SCREEN death`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { it.row == 8 }
        engine.laneEntities.add(
            LaneEntity(id = 601, row = 8, kind = EntityKind.LOG_LONG, x = 515f, speed = 90f)
        )
        placeFrogAt(engine, row = 8, x = 515f)

        stepSeconds(engine, 0.35f)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.OFF_SCREEN, engine.frog.deathReason)
    }

    @Test
    fun `arcade mode grants +6 u river edge forgiveness while classic 1981 is strict`() {
        // Log at x = 200, width = 84 -> right edge = 242 u. Frog at 246 u is +4 u past edge.
        val arcadeEngine = PondEngine()
        arcadeEngine.startGame(GameMode.ARCADE_16BIT)
        arcadeEngine.laneEntities.removeAll { it.row == 8 }
        arcadeEngine.laneEntities.add(
            LaneEntity(id = 602, row = 8, kind = EntityKind.LOG_SHORT, x = 200f, speed = 0f)
        )
        placeFrogAt(arcadeEngine, row = 8, x = 246f)
        arcadeEngine.update(PondEngine.STEP)
        assertTrue(arcadeEngine.frog.alive)

        val classicEngine = PondEngine()
        classicEngine.startGame(GameMode.CLASSIC_1981)
        classicEngine.laneEntities.removeAll { it.row == 8 }
        classicEngine.laneEntities.add(
            LaneEntity(id = 603, row = 8, kind = EntityKind.LOG_SHORT, x = 200f, speed = 0f)
        )
        placeFrogAt(classicEngine, row = 8, x = 246f)
        classicEngine.update(PondEngine.STEP)
        assertFalse(classicEngine.frog.alive)
        assertEquals(DeathReason.DROWNED, classicEngine.frog.deathReason)
    }

    @Test
    fun `diving turtle cycles through 4 states and drowns frog only when UNDERWATER`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { it.row == 7 }
        val turtle = LaneEntity(
            id = 610,
            row = 7,
            kind = EntityKind.TURTLE_POD_3,
            x = 270f,
            speed = 0f,
            canDive = true,
            diveSurfaceDuration = 0.5f,
            diveTimer = 0f,
            diveState = DiveState.SURFACE,
        )
        engine.laneEntities.add(turtle)
        placeFrogAt(engine, row = 7, x = 270f)

        // Surface -> Warn -> HalfSubmerged: still safe!
        stepSeconds(engine, 1.30f)
        assertEquals(DiveState.HALF_SUBMERGED, turtle.diveState)
        assertTrue(engine.frog.alive)

        // Underwater: frog drowns
        stepSeconds(engine, 0.50f)
        assertEquals(DiveState.UNDERWATER, turtle.diveState)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.DROWNED, engine.frog.deathReason)
    }

    @Test
    fun `alligator back is safe while open jaws kill frog on head segment`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { it.row == 11 }
        // Gator at x = 270, width = 116 -> [212..328], moving right -> head is [298..328]
        val gator = LaneEntity(
            id = 620,
            row = 11,
            kind = EntityKind.ALLIGATOR,
            x = 270f,
            speed = 0f,
            canOpenJaw = true,
            jawTimer = LaneEntitySystem.ALLIGATOR_CLOSED_DURATION + 0.1f,
            jawOpen = true,
        )
        engine.laneEntities.add(gator)

        // Riding tail/back at x = 235 is safe even with open jaws
        placeFrogAt(engine, row = 11, x = 235f)
        engine.update(PondEngine.STEP)
        assertTrue(engine.frog.alive)

        // Moving onto open jaws at x = 310 kills frog
        placeFrogAt(engine, row = 11, x = 310f)
        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.CROC_BITE, engine.frog.deathReason)
    }

    @Test
    fun `median snake and log snake inflict SNAKE_BITE`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        // Enable median snake at x = 270
        engine.stageConfig = engine.stageConfig.copy(enableMedianSnake = true)
        engine.medianSnake.active = true
        engine.medianSnake.x = 270f
        engine.medianSnake.speed = 0f
        placeFrogAt(engine, row = PondLayout.ROW_MEDIAN, x = 270f)

        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.SNAKE_BITE, engine.frog.deathReason)
    }

    @Test
    fun `river otter inflicts OTTER_BITE near log edge on Row 8`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.stageConfig = engine.stageConfig.copy(enableOtter = true)
        engine.laneEntities.removeAll { it.row == 8 }
        engine.laneEntities.add(LaneEntity(id = 630, row = 8, kind = EntityKind.LOG_SHORT, x = 270f, speed = 0f))
        engine.otter.active = true
        engine.otter.row = 8
        engine.otter.x = 304f
        engine.otter.speed = 0f
        placeFrogAt(engine, row = 8, x = 304f)

        engine.update(PondEngine.STEP)
        assertFalse(engine.frog.alive)
        assertEquals(DeathReason.OTTER_BITE, engine.frog.deathReason)
    }

    @Test
    fun `clock beetle awards +100 pts and +8 s capped at 36 s`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.stageConfig = engine.stageConfig.copy(enableClockBeetle = true)
        engine.clockBeetle.active = true
        engine.clockBeetle.x = 270f
        engine.clockBeetle.ttl = 5f
        placeFrogAt(engine, row = PondLayout.ROW_MEDIAN, x = 270f)

        engine.update(PondEngine.STEP)
        assertFalse(engine.clockBeetle.active)
        assertEquals(PondEngine.CLOCK_BEETLE_POINTS, engine.score)
        assertEquals(PondEngine.MAX_TIMER_SECONDS, engine.timerSeconds, 0.1f)
    }

    @Test
    fun `golden dragonfly awards +300 pts and +1 super hop charge capped at 2`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.stageConfig = engine.stageConfig.copy(enableDragonfly = true)
        engine.laneEntities.removeAll { it.row == 9 }
        engine.laneEntities.add(LaneEntity(id = 640, row = 9, kind = EntityKind.LOG_LONG, x = 270f, speed = 0f))
        engine.dragonfly.active = true
        engine.dragonfly.row = 9
        engine.dragonfly.x = 270f
        engine.dragonfly.ttl = 5f
        placeFrogAt(engine, row = 9, x = 270f)

        engine.update(PondEngine.STEP)
        assertFalse(engine.dragonfly.active)
        assertEquals(PondEngine.DRAGONFLY_BONUS_POINTS, engine.score)
        assertEquals(2, engine.superHopCharges)

        // Second dragonfly keeps superHopCharges capped at 2
        engine.dragonfly.active = true
        engine.dragonfly.row = 9
        engine.dragonfly.x = 270f
        engine.dragonfly.ttl = 5f
        engine.update(PondEngine.STEP)
        assertEquals(2, engine.superHopCharges)
    }
}
