package com.happypuppy.pondhopper.input

import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.pondhopper.sim.ControlScheme
import com.happypuppy.pondhopper.sim.Direction
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.PondEngine
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.ui.HitRect
import com.happypuppy.pondhopper.ui.PondUiControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PondInputControllerTest {

    private class IdentityViewport : Viewport() {
        override fun unproject(screenCoords: Vector2): Vector2 = screenCoords
    }

    private fun createController(
        engine: PondEngine,
        scheme: ControlScheme,
    ): PondInputController = PondInputController(
        viewport = IdentityViewport(),
        engine = engine,
        getControlScheme = { scheme },
        isSplashActive = { false },
        onSkipSplash = {},
        isModalOpen = { false },
        onModalTap = { _, _ -> false },
        onPausePressed = {},
        onBackPressed = {},
        pauseHudRect = HitRect(PondUiControls.PAUSE.x, PondUiControls.PAUSE.y, PondUiControls.PAUSE.w, PondUiControls.PAUSE.h),
        superBtnRect = HitRect(PondUiControls.SUPER_HOP.x, PondUiControls.SUPER_HOP.y, PondUiControls.SUPER_HOP.w, PondUiControls.SUPER_HOP.h),
        dpadUpRect = HitRect(PondUiControls.DPAD_UP.x, PondUiControls.DPAD_UP.y, PondUiControls.DPAD_UP.w, PondUiControls.DPAD_UP.h),
        dpadDownRect = HitRect(PondUiControls.DPAD_DOWN.x, PondUiControls.DPAD_DOWN.y, PondUiControls.DPAD_DOWN.w, PondUiControls.DPAD_DOWN.h),
        dpadLeftRect = HitRect(PondUiControls.DPAD_LEFT.x, PondUiControls.DPAD_LEFT.y, PondUiControls.DPAD_LEFT.w, PondUiControls.DPAD_LEFT.h),
        dpadRightRect = HitRect(PondUiControls.DPAD_RIGHT.x, PondUiControls.DPAD_RIGHT.y, PondUiControls.DPAD_RIGHT.w, PondUiControls.DPAD_RIGHT.h),
    )

    @Test
    fun `touchCancelled clears latched movePointerId without firing forward hop or wedging next touch`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }
        val controller = createController(engine, ControlScheme.SWIPE_TAP)

        // Start a touch with pointer 1 (e.g. multi-touch or cancelled gesture), then cancel it
        controller.touchDown(270, 140, pointer = 1, button = 0)
        controller.touchCancelled(270, 140, 1, 0)

        // Cancellation must NOT trigger a forward hop
        assertFalse("touchCancelled must not trigger a forward hop", engine.frog.isHopping)
        assertEquals(PondLayout.SPAWN_ROW, engine.frog.row)

        // Next single-finger tap with pointer 0 must NOT be wedged; releasing pointer 0 should hop UP
        controller.touchDown(270, 140, pointer = 0, button = 0)
        controller.touchUp(270, 140, pointer = 0, button = 0)
        assertTrue("Touch input must not stay wedged after touchCancelled", engine.frog.isHopping)
        assertEquals(Direction.UP, engine.frog.facing)
    }

    @Test
    fun `touchCancelled clears latched superPointerId so subsequent Super-Hop works`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }
        val controller = createController(engine, ControlScheme.SWIPE_TAP)

        val sx = PondUiControls.SUPER_HOP.centerX.toInt()
        val sy = PondUiControls.SUPER_HOP.centerY.toInt()
        controller.touchDown(sx, sy, pointer = 1, button = 0)
        controller.touchCancelled(sx, sy, 1, 0)

        // Wait for first super hop to land and refill a charge
        repeat(15) { engine.update(PondEngine.STEP) }
        // Trigger dragonfly pickup to restore charge
        engine.dragonfly.active = true
        engine.dragonfly.row = 9
        engine.dragonfly.x = 270f
        // Instead, simply restart so we have 1 fresh charge while keeping controller state
        engine.restart()
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }

        controller.touchDown(sx, sy, pointer = 0, button = 0)
        assertTrue("Super-Hop button must not remain wedged after touchCancelled", engine.frog.isSuperHop)
    }

    @Test
    fun `classic TAP_ZONES visual UP and DOWN inner corners match hitboxes`() {
        // In CLASSIC_1981, visual UP is [144..396] x [137..242], visual DOWN is [144..396] x [24..129].
        // Left inner corner of UP at x = 150, y = 190 must trigger UP, NOT LEFT!
        val engine = PondEngine()
        engine.startGame(GameMode.CLASSIC_1981)
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }
        val controller = createController(engine, ControlScheme.TAP_ZONES)

        controller.touchDown(150, 190, pointer = 0, button = 0)
        assertTrue(engine.frog.isHopping)
        assertEquals(
            "Left inner area of Classic UP button (x=150) must hop UP, not LEFT",
            Direction.UP,
            engine.frog.facing,
        )
        controller.touchUp(150, 190, pointer = 0, button = 0)

        // Finish hop to row 1, then test right inner area of DOWN button (x=390, y=75)
        repeat(10) { engine.update(PondEngine.STEP) }
        assertEquals(1, engine.frog.row)

        controller.touchDown(390, 75, pointer = 0, button = 0)
        assertTrue(engine.frog.isHopping)
        assertEquals(
            "Right inner area of Classic DOWN button (x=390) must hop DOWN, not RIGHT",
            Direction.DOWN,
            engine.frog.facing,
        )
    }

    @Test
    fun `arcade TAP_ZONES dead space above super button does not trigger directional hop`() {
        val engine = PondEngine()
        engine.startGame(GameMode.ARCADE_16BIT)
        engine.laneEntities.removeAll { PondLayout.isRoadRow(it.row) }
        val controller = createController(engine, ControlScheme.TAP_ZONES)

        // x = 470, y = 210 is above superBtnRect (434..518 x 94..178) and right of RIGHT zone (maxRight = 420)
        controller.touchDown(470, 210, pointer = 0, button = 0)
        assertFalse("Dead space above SUPER button in TAP_ZONES must not fire a hop", engine.frog.isHopping)
    }
}
