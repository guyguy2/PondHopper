package com.happypuppy.pondhopper.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.pondhopper.sim.ControlScheme
import com.happypuppy.pondhopper.sim.Direction
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.GamePhase
import com.happypuppy.pondhopper.sim.PondEngine
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.ui.HitRect
import com.happypuppy.pondhopper.ui.PondSafeAreaLayout
import com.happypuppy.pondhopper.ui.PondTapZoneLayout
import kotlin.math.abs

/**
 * Multi-touch pointer-isolated input controller for Pond Hopper.
 * Routes modal overlays exclusively when visible and supports SWIPE+TAP,
 * VIRTUAL D-PAD, TAP ZONES, Super-Hop, and hardware keyboard controls.
 */
class PondInputController(
    private val viewport: Viewport,
    private val engine: PondEngine,
    private val getControlScheme: () -> ControlScheme,
    private val isSplashActive: () -> Boolean,
    private val onSkipSplash: () -> Unit,
    private val isModalOpen: () -> Boolean,
    private val onModalTap: (Float, Float) -> Boolean,
    private val onPausePressed: () -> Unit,
    private val onBackPressed: () -> Unit,
    private val pauseHudRect: HitRect,
    private val superBtnRect: HitRect,
    private val dpadUpRect: HitRect,
    private val dpadDownRect: HitRect,
    private val dpadLeftRect: HitRect,
    private val dpadRightRect: HitRect,
    private val getSafeAreaLayout: () -> PondSafeAreaLayout = { DEFAULT_SAFE_AREA },
) : InputAdapter() {

    private val scratch = Vector2()

    private var movePointerId = -1
    private var swipeOriginX = 0f
    private var swipeOriginY = 0f
    private var swipeTriggered = false
    private var superPointerId = -1

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        viewport.unproject(scratch.set(screenX.toFloat(), screenY.toFloat()))
        val wx = scratch.x
        val wy = scratch.y

        if (isSplashActive()) {
            onSkipSplash()
            return true
        }

        // Strict modal input isolation: never leak touch to gameplay underneath
        if (engine.phase != GamePhase.PLAYING || isModalOpen()) {
            onModalTap(wx, wy)
            return true
        }

        if (pauseHudRect.contains(wx, wy)) {
            onPausePressed()
            return true
        }

        if (engine.mode == GameMode.ARCADE_16BIT && superBtnRect.contains(wx, wy)) {
            if (superPointerId == -1) {
                superPointerId = pointer
                engine.queueSuperHop()
            }
            return true
        }

        // Edge margin guard so Android system edge gestures don't misfire
        if (wx < EDGE_INSET || wx > PondLayout.WORLD_W - EDGE_INSET) {
            return true
        }

        when (getControlScheme()) {
            ControlScheme.SWIPE_TAP -> {
                if (movePointerId == -1) {
                    movePointerId = pointer
                    swipeOriginX = wx
                    swipeOriginY = wy
                    swipeTriggered = false
                }
            }
            ControlScheme.VIRTUAL_DPAD -> {
                val dir = hitDpad(wx, wy)
                if (dir != null && movePointerId == -1) {
                    movePointerId = pointer
                    engine.queueHop(dir)
                }
            }
            ControlScheme.TAP_ZONES -> {
                val dir = hitTapZone(wx, wy)
                if (dir != null && movePointerId == -1) {
                    movePointerId = pointer
                    engine.queueHop(dir)
                }
            }
        }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (isSplashActive() || engine.phase != GamePhase.PLAYING || isModalOpen()) {
            return true
        }
        if (pointer != movePointerId || getControlScheme() != ControlScheme.SWIPE_TAP || swipeTriggered) {
            return false
        }

        viewport.unproject(scratch.set(screenX.toFloat(), screenY.toFloat()))
        val dx = scratch.x - swipeOriginX
        val dy = scratch.y - swipeOriginY

        if (abs(dx) >= SWIPE_THRESHOLD_U || abs(dy) >= SWIPE_THRESHOLD_U) {
            val dir = if (abs(dx) > abs(dy)) {
                if (dx > 0f) Direction.RIGHT else Direction.LEFT
            } else {
                if (dy > 0f) Direction.UP else Direction.DOWN
            }
            swipeTriggered = true
            engine.queueHop(dir)
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == superPointerId) {
            superPointerId = -1
            return true
        }
        if (pointer == movePointerId) {
            if (getControlScheme() == ControlScheme.SWIPE_TAP &&
                !swipeTriggered &&
                engine.phase == GamePhase.PLAYING &&
                !isModalOpen() &&
                !isSplashActive()
            ) {
                // Single tap anywhere in thumb deck or playfield hops forward (UP)
                engine.queueHop(Direction.UP)
            }
            movePointerId = -1
            swipeTriggered = false
        }
        return true
    }

    override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == superPointerId) {
            superPointerId = -1
        }
        if (pointer == movePointerId) {
            movePointerId = -1
            swipeTriggered = false
        }
        return true
    }

    override fun keyDown(keycode: Int): Boolean {
        if (isSplashActive()) {
            onSkipSplash()
            return true
        }
        if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) {
            onBackPressed()
            return true
        }
        if (engine.phase != GamePhase.PLAYING || isModalOpen()) return false

        when (keycode) {
            Input.Keys.UP, Input.Keys.W -> engine.queueHop(Direction.UP)
            Input.Keys.DOWN, Input.Keys.S -> engine.queueHop(Direction.DOWN)
            Input.Keys.LEFT, Input.Keys.A -> engine.queueHop(Direction.LEFT)
            Input.Keys.RIGHT, Input.Keys.D -> engine.queueHop(Direction.RIGHT)
            Input.Keys.SPACE, Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT -> engine.queueSuperHop()
            else -> return false
        }
        return true
    }

    fun resetPointers() {
        movePointerId = -1
        superPointerId = -1
        swipeTriggered = false
    }

    private fun hitDpad(wx: Float, wy: Float): Direction? = when {
        dpadUpRect.contains(wx, wy) -> Direction.UP
        dpadDownRect.contains(wx, wy) -> Direction.DOWN
        dpadLeftRect.contains(wx, wy) -> Direction.LEFT
        dpadRightRect.contains(wx, wy) -> Direction.RIGHT
        else -> null
    }

    private fun hitTapZone(wx: Float, wy: Float): Direction? {
        val safeArea = getSafeAreaLayout()
        return PondTapZoneLayout.hitDirection(
            mode = engine.mode,
            bottomY = safeArea.tapZoneBottomY,
            totalHeight = safeArea.tapZoneHeight,
            wx = wx,
            wy = wy,
        )
    }

    companion object {
        const val SWIPE_THRESHOLD_U = 18f
        const val EDGE_INSET = 20f
        private val DEFAULT_SAFE_AREA = PondSafeAreaLayout()
    }
}
