package com.happypuppy.pondhopper.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.pondhopper.render.PondSprites
import com.happypuppy.pondhopper.sim.BiomeId
import com.happypuppy.pondhopper.sim.ControlScheme
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.GamePhase
import com.happypuppy.pondhopper.sim.PondEngine
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.sim.PondSaveData
import kotlin.math.sin

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotionProvider: () -> Boolean,
)

enum class ModalScreen {
    NONE,
    HOW_TO_PLAY,
    SETTINGS,
    RESET_CONFIRM,
    ABOUT,
}

/**
 * Option A dark-first HUD, bottom thumb control deck, studio intro, and modal overlays.
 */
class PondHudAndModals(
    private val sprites: PondSprites,
) {
    private val layout = GlyphLayout()
    private val scratch = Color(1f, 1f, 1f, 1f)
    private var animTime = 0f

    val safeAreaLayout = PondSafeAreaLayout()

    // Cached HUD strings to guarantee zero per-frame StringBuilder/String allocations during gameplay.
    private var cachedScore = Int.MIN_VALUE
    private var cachedScoreText = ""
    private var cachedBest = Int.MIN_VALUE
    private var cachedBestText = ""
    private var cachedStage = Int.MIN_VALUE
    private var cachedStageMode: GameMode? = null
    private var cachedStageBiome: BiomeId? = null
    private var cachedStageText = ""
    private var cachedLives = Int.MIN_VALUE
    private var cachedLivesText = ""
    private var cachedSecInt = Int.MIN_VALUE
    private var cachedSecText = ""
    private var cachedCombo = Int.MIN_VALUE
    private var cachedComboText = ""
    private var cachedSuper = Int.MIN_VALUE
    private var cachedSuperText = ""

    var modalScreen: ModalScreen = ModalScreen.NONE
        private set

    // Shared HUD & bottom control deck hit-rects (reused by PondInputController)
    val pauseHudRect = HitRect(PondUiControls.PAUSE.x, PondUiControls.PAUSE.y, PondUiControls.PAUSE.w, PondUiControls.PAUSE.h)
    val superBtnRect = HitRect(PondUiControls.SUPER_HOP.x, PondUiControls.SUPER_HOP.y, PondUiControls.SUPER_HOP.w, PondUiControls.SUPER_HOP.h)
    val dpadUpRect = HitRect(PondUiControls.DPAD_UP.x, PondUiControls.DPAD_UP.y, PondUiControls.DPAD_UP.w, PondUiControls.DPAD_UP.h)
    val dpadDownRect = HitRect(PondUiControls.DPAD_DOWN.x, PondUiControls.DPAD_DOWN.y, PondUiControls.DPAD_DOWN.w, PondUiControls.DPAD_DOWN.h)
    val dpadLeftRect = HitRect(PondUiControls.DPAD_LEFT.x, PondUiControls.DPAD_LEFT.y, PondUiControls.DPAD_LEFT.w, PondUiControls.DPAD_LEFT.h)
    val dpadRightRect = HitRect(PondUiControls.DPAD_RIGHT.x, PondUiControls.DPAD_RIGHT.y, PondUiControls.DPAD_RIGHT.w, PondUiControls.DPAD_RIGHT.h)

    fun applySafeArea(worldH: Float, screenHeightPx: Int, topInsetPx: Int, bottomInsetPx: Int) {
        safeAreaLayout.update(worldH, screenHeightPx, topInsetPx, bottomInsetPx)
        pauseHudRect.set(PondUiControls.PAUSE.x, safeAreaLayout.pauseY, PondUiControls.PAUSE.w, PondUiControls.PAUSE.h)
        val shift = safeAreaLayout.deckBottomShift
        superBtnRect.set(PondUiControls.SUPER_HOP.x, PondUiControls.SUPER_HOP.y + shift, PondUiControls.SUPER_HOP.w, PondUiControls.SUPER_HOP.h)
        dpadUpRect.set(PondUiControls.DPAD_UP.x, PondUiControls.DPAD_UP.y + shift, PondUiControls.DPAD_UP.w, PondUiControls.DPAD_UP.h)
        dpadDownRect.set(PondUiControls.DPAD_DOWN.x, PondUiControls.DPAD_DOWN.y + shift, PondUiControls.DPAD_DOWN.w, PondUiControls.DPAD_DOWN.h)
        dpadLeftRect.set(PondUiControls.DPAD_LEFT.x, PondUiControls.DPAD_LEFT.y + shift, PondUiControls.DPAD_LEFT.w, PondUiControls.DPAD_LEFT.h)
        dpadRightRect.set(PondUiControls.DPAD_RIGHT.x, PondUiControls.DPAD_RIGHT.y + shift, PondUiControls.DPAD_RIGHT.w, PondUiControls.DPAD_RIGHT.h)
    }

    private fun HitRect.setSpec(spec: PondUiControlSpec): HitRect = set(spec.x, spec.y, spec.w, spec.h)

    // Modal hit-rects
    private val cardRect = HitRect()
    private val btn1 = HitRect()
    private val btn2 = HitRect()
    private val btn3 = HitRect()
    private val btn4 = HitRect()
    private val btn5 = HitRect()
    private val btn6 = HitRect()

    fun isModalOpen(): Boolean = modalScreen != ModalScreen.NONE

    fun openModal(screen: ModalScreen) {
        modalScreen = screen
    }

    fun closeModal() {
        modalScreen = ModalScreen.NONE
    }

    fun step(dt: Float) {
        animTime += dt
    }

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        save: PondSaveData,
        splash: StartupSplashController,
        buildInfo: AppBuildInfo,
        isNewBest: Boolean,
        effectiveReducedMotion: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        if (splash.isActive && !splash.isRevealingUnderlying) {
            renderSplashOverlay(batch, shapes, splash, leftX, bottomY, worldW, worldH)
            return
        }

        renderTopHudAndTimer(batch, shapes, engine, save, leftX, worldW, bottomY + worldH, effectiveReducedMotion)
        if (engine.phase == GamePhase.PLAYING) {
            renderBottomThumbDeck(batch, shapes, engine, save)
        }

        when {
            modalScreen == ModalScreen.HOW_TO_PLAY -> renderHowToPlayModal(batch, shapes, leftX, bottomY, worldW, worldH)
            modalScreen == ModalScreen.SETTINGS -> renderSettingsModal(batch, shapes, save, leftX, bottomY, worldW, worldH)
            modalScreen == ModalScreen.RESET_CONFIRM -> renderResetConfirmModal(batch, shapes, leftX, bottomY, worldW, worldH)
            modalScreen == ModalScreen.ABOUT -> renderAboutModal(batch, shapes, buildInfo, leftX, bottomY, worldW, worldH)
            engine.phase == GamePhase.READY -> renderTitleModal(batch, shapes, save, leftX, bottomY, worldW, worldH)
            engine.phase == GamePhase.PAUSED -> renderPauseModal(batch, shapes, engine, leftX, bottomY, worldW, worldH)
            engine.phase == GamePhase.STAGE_CLEAR -> renderStageClearBanner(batch, shapes, engine, leftX, bottomY, worldW, worldH)
            engine.phase == GamePhase.GAME_OVER -> renderGameOverModal(batch, shapes, engine, save, isNewBest, leftX, bottomY, worldW, worldH)
        }

        if (splash.isActive) {
            renderSplashOverlay(batch, shapes, splash, leftX, bottomY, worldW, worldH)
        }
    }

    fun handleTap(
        wx: Float,
        wy: Float,
        engine: PondEngine,
        onUiClick: () -> Unit,
        onStartMode: (GameMode) -> Unit,
        onResume: () -> Unit,
        onRestart: () -> Unit,
        onMainMenu: () -> Unit,
        onToggleSound: () -> Unit,
        onToggleMusic: () -> Unit,
        onToggleHaptics: () -> Unit,
        onCycleControls: () -> Unit,
        onToggleReducedMotion: () -> Unit,
        onConfirmResetScores: () -> Unit,
        onPrivacyPolicy: () -> Unit,
        onRateApp: () -> Unit,
    ): Boolean {
        when (modalScreen) {
            ModalScreen.HOW_TO_PLAY -> {
                if (btn1.contains(wx, wy) || btnModalCloseRect.contains(wx, wy)) {
                    onUiClick()
                    closeModal()
                }
                return true
            }
            ModalScreen.SETTINGS -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); onToggleSound() }
                    btn2.contains(wx, wy) -> { onUiClick(); onToggleMusic() }
                    btn3.contains(wx, wy) -> { onUiClick(); onToggleHaptics() }
                    btn4.contains(wx, wy) -> { onUiClick(); onCycleControls() }
                    btn5.contains(wx, wy) -> { onUiClick(); onToggleReducedMotion() }
                    btn6.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.RESET_CONFIRM) }
                    pauseHudRect.contains(wx, wy) -> { onUiClick(); closeModal() } // fallback
                    btnCloseSettingsRect.contains(wx, wy) || btnModalCloseRect.contains(wx, wy) -> { onUiClick(); closeModal() }
                    btnAboutFromSettingsRect.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.ABOUT) }
                }
                return true
            }
            ModalScreen.RESET_CONFIRM -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.SETTINGS) } // Safe Cancel
                    btn2.contains(wx, wy) -> { onUiClick(); onConfirmResetScores(); openModal(ModalScreen.SETTINGS) }
                }
                return true
            }
            ModalScreen.ABOUT -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); onPrivacyPolicy() }
                    btn2.contains(wx, wy) -> { onUiClick(); onRateApp() }
                    btn3.contains(wx, wy) || btnModalCloseRect.contains(wx, wy) -> { onUiClick(); closeModal() }
                }
                return true
            }
            ModalScreen.NONE -> Unit
        }

        when (engine.phase) {
            GamePhase.READY -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); onStartMode(GameMode.ARCADE_16BIT) }
                    btn2.contains(wx, wy) -> { onUiClick(); onStartMode(GameMode.CLASSIC_1981) }
                    btn3.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.HOW_TO_PLAY) }
                    btn4.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.SETTINGS) }
                    btn5.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.ABOUT) }
                }
                return true
            }
            GamePhase.PAUSED -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); onResume() }
                    btn2.contains(wx, wy) -> { onUiClick(); onRestart() }
                    btn3.contains(wx, wy) -> { onUiClick(); openModal(ModalScreen.SETTINGS) }
                    btn4.contains(wx, wy) -> { onUiClick(); onMainMenu() }
                }
                return true
            }
            GamePhase.GAME_OVER -> {
                when {
                    btn1.contains(wx, wy) -> { onUiClick(); onRestart() }
                    btn2.contains(wx, wy) -> { onUiClick(); onMainMenu() }
                }
                return true
            }
            GamePhase.STAGE_CLEAR, GamePhase.PLAYING -> return false
        }
    }

    private val btnCloseSettingsRect = HitRect()
    private val btnAboutFromSettingsRect = HitRect()
    private val btnModalCloseRect = HitRect()

    private fun renderTopHudAndTimer(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        save: PondSaveData,
        leftX: Float,
        worldW: Float,
        topY: Float,
        reducedMotion: Boolean,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(leftX, PondLayout.TIMER_STRIP_BOTTOM, worldW, (topY - PondLayout.TIMER_STRIP_BOTTOM).coerceAtLeast(100f))
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, PondLayout.TIMER_STRIP_BOTTOM, worldW, 2f)

        // Pause button background
        if (engine.phase == GamePhase.PLAYING) {
            GameUiPrimitives.drawButtonFilled(shapes, pauseHudRect, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
            PondUiIcons.drawPauseIcon(shapes, pauseHudRect.centerX, pauseHudRect.centerY, GameUiPalette.TEXT_PRIMARY)
        }

        // Timer bar
        val barX = 16f
        val barY = safeAreaLayout.timerBarY
        val barW = if (engine.mode == GameMode.ARCADE_16BIT) 264f else 400f
        val barH = 14f
        GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW, barH, 6f, GameUiPalette.SURFACE_ELEVATED)

        val frac = (engine.timerSeconds / PondEngine.BASE_TIMER_SECONDS).coerceIn(0f, 1f)
        val timerColor = when {
            engine.timerSeconds <= 10f -> GameUiPalette.ACCENT_DANGER
            engine.timerSeconds <= 15f -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.ACCENT_SUCCESS
        }
        val pulseAlpha = if (engine.timerSeconds <= 10f && !reducedMotion) 0.72f + 0.28f * sin(animTime * 12f) else 1f
        scratch.set(timerColor)
        scratch.a = pulseAlpha
        if (frac > 0.02f) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW * frac, barH, 6f, scratch)
        }

        // Super-Hop charge pips in ARCADE 16-BIT
        if (engine.mode == GameMode.ARCADE_16BIT) {
            for (i in 0 until PondEngine.MAX_SUPER_HOP_CHARGES) {
                val px = 382f + i * 24f
                val active = i < engine.superHopCharges
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    px,
                    barY - 1f,
                    18f,
                    16f,
                    5f,
                    if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED,
                )
            }
        }
        shapes.end()

        batch.begin()
        val best = maxOf(engine.score, save.highScoreFor(engine.mode))
        if (engine.score != cachedScore) {
            cachedScore = engine.score
            cachedScoreText = "SCORE $cachedScore"
        }
        if (best != cachedBest) {
            cachedBest = best
            cachedBestText = "BEST $cachedBest"
        }
        val biome = engine.stageConfig.biome
        if (engine.stage != cachedStage || engine.mode != cachedStageMode || biome != cachedStageBiome) {
            cachedStage = engine.stage
            cachedStageMode = engine.mode
            cachedStageBiome = biome
            cachedStageText = PondHudSpecs.formatStageLabel(engine.mode, engine.stage, biome)
        }
        if (engine.lives != cachedLives) {
            cachedLives = engine.lives
            cachedLivesText = "x$cachedLives"
        }

        val scoreY = safeAreaLayout.scoreRowY
        val bestY = safeAreaLayout.bestRowY
        val stageRightX = PondHudSpecs.stageRightX(pauseHudRect.x)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, cachedScoreText, PondHudSpecs.SCORE_X, scoreY, PondHudSpecs.SCORE_SCALE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, cachedBestText, PondHudSpecs.SCORE_X, bestY, PondHudSpecs.BEST_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, cachedStageText, stageRightX, scoreY, PondHudSpecs.STAGE_SCALE, GameUiPalette.ACCENT_PRIMARY)

        // Reserve frog icons + numeric lives
        val shownLives = (engine.lives - 1).coerceIn(0, 4)
        for (i in 0 until shownLives) {
            batch.draw(sprites.frogHome, 240f + i * 22f, bestY - 11f, 18f, 18f)
        }
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, cachedLivesText, 334f, bestY, 0.54f, GameUiPalette.TEXT_PRIMARY)

        // Timer seconds tabular label
        val secInt = engine.timerSeconds.toInt().coerceAtLeast(0)
        if (secInt != cachedSecInt) {
            cachedSecInt = secInt
            cachedSecText = "${cachedSecInt}s"
        }
        val secColor = if (engine.timerSeconds <= 10f) GameUiPalette.ACCENT_DANGER else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, cachedSecText, barX + barW + 10f, safeAreaLayout.timerTextY, 0.55f, secColor)

        if (engine.mode == GameMode.ARCADE_16BIT) {
            GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SPR", 336f, safeAreaLayout.timerTextY, 0.50f, GameUiPalette.ACCENT_PRIMARY)
            if (engine.comboMultiplier >= 2) {
                if (engine.comboMultiplier != cachedCombo) {
                    cachedCombo = engine.comboMultiplier
                    cachedComboText = "x$cachedCombo"
                }
                GameUiPrimitives.drawRightText(batch, sprites.font, layout, cachedComboText, stageRightX, safeAreaLayout.timerTextY, 0.60f, GameUiPalette.ACCENT_WARN)
            }
        }
        batch.end()
    }

    private fun renderBottomThumbDeck(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        save: PondSaveData,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val deckBottom = safeAreaLayout.tapZoneBottomY
        val deckH = safeAreaLayout.tapZoneHeight

        when (save.controlScheme) {
            ControlScheme.SWIPE_TAP -> {
                val padW = if (engine.mode == GameMode.ARCADE_16BIT) 392f else 492f
                GameUiPrimitives.drawRoundedRectFilled(shapes, 24f, deckBottom, padW, deckH, 16f, GameUiPalette.SURFACE_ELEVATED)
                GameUiPrimitives.drawRoundedRectFilled(shapes, 26f, deckBottom + 2f, padW - 4f, deckH - 4f, 14f, GameUiPalette.SURFACE_HUD)
                // Crosshair cue inside swipe pad
                val cx = 24f + padW * 0.5f
                val cy = deckBottom + deckH * 0.5f
                shapes.color = GameUiPalette.BORDER_SUBTLE
                shapes.rect(cx - 28f, cy - 2f, 56f, 4f)
                shapes.rect(cx - 2f, cy - 28f, 4f, 56f)
            }
            ControlScheme.VIRTUAL_DPAD -> {
                drawDirKey(shapes, dpadUpRect)
                PondUiIcons.drawArrowUpIcon(shapes, dpadUpRect.centerX, dpadUpRect.centerY, GameUiPalette.TEXT_PRIMARY)
                drawDirKey(shapes, dpadDownRect)
                PondUiIcons.drawArrowDownIcon(shapes, dpadDownRect.centerX, dpadDownRect.centerY, GameUiPalette.TEXT_PRIMARY)
                drawDirKey(shapes, dpadLeftRect)
                PondUiIcons.drawArrowLeftIcon(shapes, dpadLeftRect.centerX, dpadLeftRect.centerY, GameUiPalette.TEXT_PRIMARY)
                drawDirKey(shapes, dpadRightRect)
                PondUiIcons.drawArrowRightIcon(shapes, dpadRightRect.centerX, dpadRightRect.centerY, GameUiPalette.TEXT_PRIMARY)
            }
            ControlScheme.TAP_ZONES -> {
                val leftX = PondTapZoneLayout.LEFT_X
                val sideW = PondTapZoneLayout.SIDE_W
                val midX = PondTapZoneLayout.midX()
                val midW = PondTapZoneLayout.midWidth(engine.mode)
                val rightX = PondTapZoneLayout.rightX(engine.mode)
                val halfH = PondTapZoneLayout.halfHeight(deckH)
                val upY = deckBottom + halfH + PondTapZoneLayout.GAP
                GameUiPrimitives.drawRoundedRectFilled(shapes, leftX, deckBottom, sideW, deckH, 12f, GameUiPalette.SURFACE_ELEVATED)
                GameUiPrimitives.drawRoundedRectFilled(shapes, midX, upY, midW, halfH, 12f, GameUiPalette.SURFACE_ELEVATED)
                GameUiPrimitives.drawRoundedRectFilled(shapes, midX, deckBottom, midW, halfH, 12f, GameUiPalette.SURFACE_ELEVATED)
                GameUiPrimitives.drawRoundedRectFilled(shapes, rightX, deckBottom, sideW, deckH, 12f, GameUiPalette.SURFACE_ELEVATED)
            }
        }

        if (engine.mode == GameMode.ARCADE_16BIT) {
            val charged = engine.superHopCharges > 0
            val bg = if (charged) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.SURFACE_ELEVATED
            val border = if (charged) GameUiPalette.TEXT_PRIMARY else GameUiPalette.BORDER_SUBTLE
            val iconColor = if (charged) GameUiPalette.BUTTON_TEXT_DARK else GameUiPalette.TEXT_SECONDARY
            GameUiPrimitives.drawButtonFilled(shapes, superBtnRect, bg, 18f, border)
            PondUiIcons.drawLightningIcon(shapes, superBtnRect.centerX, superBtnRect.centerY + 19f, iconColor, 0.85f)
        }
        shapes.end()

        batch.begin()
        when (save.controlScheme) {
            ControlScheme.SWIPE_TAP -> {
                val cx = 24f + (if (engine.mode == GameMode.ARCADE_16BIT) 392f else 492f) * 0.5f
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP = HOP UP", cx, deckBottom + deckH * 0.80f, 0.55f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SWIPE ANY DIRECTION", cx, deckBottom + deckH * 0.20f, 0.50f, GameUiPalette.TEXT_SECONDARY)
            }
            ControlScheme.VIRTUAL_DPAD -> Unit
            ControlScheme.TAP_ZONES -> {
                val leftCx = PondTapZoneLayout.LEFT_X + PondTapZoneLayout.SIDE_W * 0.5f
                val midCx = PondTapZoneLayout.midX() + PondTapZoneLayout.midWidth(engine.mode) * 0.5f
                val rightCx = PondTapZoneLayout.rightX(engine.mode) + PondTapZoneLayout.SIDE_W * 0.5f
                val halfH = PondTapZoneLayout.halfHeight(deckH)
                val upCy = deckBottom + halfH + PondTapZoneLayout.GAP + halfH * 0.5f
                val downCy = deckBottom + halfH * 0.5f
                val midCy = deckBottom + deckH * 0.5f
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "LEFT", leftCx, midCy, 0.58f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "UP", midCx, upCy, 0.62f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DOWN", midCx, downCy, 0.58f, GameUiPalette.TEXT_PRIMARY)
                GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RIGHT", rightCx, midCy, 0.58f, GameUiPalette.TEXT_PRIMARY)
            }
        }

        if (engine.mode == GameMode.ARCADE_16BIT) {
            val charged = engine.superHopCharges > 0
            val textCol = if (charged) GameUiPalette.BUTTON_TEXT_DARK else GameUiPalette.TEXT_SECONDARY
            if (engine.superHopCharges != cachedSuper) {
                cachedSuper = engine.superHopCharges
                cachedSuperText = "x$cachedSuper"
            }
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SUPER", superBtnRect.centerX, superBtnRect.centerY - 4f, 0.48f, textCol)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, cachedSuperText, superBtnRect.centerX, superBtnRect.centerY - 23f, 0.52f, textCol)
        }
        batch.end()
    }

    private fun drawDirKey(shapes: ShapeRenderer, rect: HitRect) {
        GameUiPrimitives.drawButtonFilled(shapes, rect, GameUiPalette.SURFACE_ELEVATED, 14f, GameUiPalette.BORDER_SUBTLE)
    }

    private fun renderTitleModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        save: PondSaveData,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(60f, 150f, 420f, 625f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_SUCCESS)

        btn1.setSpec(PondUiControls.TITLE_ARCADE)
        btn2.setSpec(PondUiControls.TITLE_CLASSIC)
        btn3.setSpec(PondUiControls.TITLE_HOW_TO_PLAY)
        btn4.setSpec(PondUiControls.TITLE_SETTINGS)
        btn5.setSpec(PondUiControls.TITLE_ABOUT)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_SUCCESS, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, btn3, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawHelpIcon(shapes, btn3.centerX - 102f, btn3.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn4, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawSettingsGearIcon(shapes, btn4.x + 28f, btn4.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.78f)
        GameUiPrimitives.drawButtonFilled(shapes, btn5, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawInfoIcon(shapes, btn5.x + 36f, btn5.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.78f)
        shapes.end()

        batch.begin()
        batch.draw(sprites.frogHome, 244f, 696f, 52f, 52f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FROG HOPPER", 270f, 664f, 1.05f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "16-BIT ARCADE CROSSING", 270f, 632f, 0.56f, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HIGH ${save.arcadeHighScore}  |  CLASSIC ${save.classicHighScore}", 270f, 592f, 0.54f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLAY ARCADE 16-BIT", btn1.centerX, btn1.centerY + 8f, 0.72f, GameUiPalette.BUTTON_TEXT_DARK)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "5 BIOMES - SUPER-HOP - BEST STG ${save.bestStageArcade}", btn1.centerX, btn1.centerY - 14f, 0.42f, GameUiPalette.BUTTON_TEXT_DARK)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLASSIC 1981", btn2.centerX, btn2.centerY + 8f, 0.72f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "STRICT COIN-OP RULES - BEST STG ${save.bestStageClassic}", btn2.centerX, btn2.centerY - 14f, 0.42f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO PLAY", btn3.centerX + 12f, btn3.centerY, 0.64f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", btn4.centerX + 14f, btn4.centerY, 0.56f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT", btn5.centerX + 14f, btn5.centerY, 0.56f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRESET: ${save.controlScheme.label}", 270f, 200f, 0.48f, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun renderHowToPlayModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(50f, 180f, 440f, 590f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_PRIMARY)

        btn1.setSpec(PondUiControls.HOW_TO_PLAY_GOT_IT)
        btnModalCloseRect.setSpec(PondUiControls.HOW_TO_PLAY_CLOSE)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnModalCloseRect, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawCloseIcon(shapes, btnModalCloseRect.centerX, btnModalCloseRect.centerY, GameUiPalette.TEXT_PRIMARY, 0.90f)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 80f, 556f, 380f, 108f, 12f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 80f, 432f, 380f, 108f, 12f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 80f, 308f, 380f, 108f, 12f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HOW TO PLAY", 270f, btnModalCloseRect.centerY, 0.78f, GameUiPalette.TEXT_PRIMARY)

        // Card 1
        batch.draw(sprites.carYellow, 96f, 596f, 44f, 28f)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "1. DODGE & RIDE", 154f, 636f, 0.60f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "CROSS 5 TRAFFIC LANES AND", 154f, 610f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "RIDE LOGS & TURTLES!", 154f, 588f, 0.46f, GameUiPalette.TEXT_SECONDARY)

        // Card 2
        batch.draw(sprites.ladyFrog, 102f, 470f, 34f, 34f)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "2. BONUSES & HAZARDS", 154f, 512f, 0.60f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SAVE LADY FROG (+200) &", 154f, 486f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "DODGE CROCS, SNAKES, OTTERS", 154f, 464f, 0.46f, GameUiPalette.TEXT_SECONDARY)

        // Card 3
        batch.draw(sprites.frogSuperHop, 100f, 342f, 36f, 42f)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "3. SUPER-HOP & DECK", 154f, 388f, 0.60f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SWIPE OR TAP BOTTOM DECK.", 154f, 362f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SUPER LEAPS 2 TILES OVER DANGER", 154f, 340f, 0.44f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GOT IT!", btn1.centerX, btn1.centerY, 0.72f, GameUiPalette.BUTTON_TEXT_DARK)
        batch.end()
    }

    private fun renderStageClearBanner(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(70f, 410f, 400f, 160f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_SUCCESS)
        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "STAGE ${engine.stage} CLEAR!", 270f, 526f, 0.92f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "+1,000 STAGE BONUS", 270f, 482f, 0.66f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GET READY FOR NEXT CROSSING...", 270f, 444f, 0.50f, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(60f, 268f, 420f, 444f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_PRIMARY)

        btn1.setSpec(PondUiControls.PAUSE_RESUME)
        btn2.setSpec(PondUiControls.PAUSE_RESTART)
        btn3.setSpec(PondUiControls.PAUSE_SETTINGS)
        btn4.setSpec(PondUiControls.PAUSE_MAIN_MENU)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawRestartIcon(shapes, btn2.x + 34f, btn2.centerY, GameUiPalette.ACCENT_PRIMARY, 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn3, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawSettingsGearIcon(shapes, btn3.x + 34f, btn3.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn4, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawHomeIcon(shapes, btn4.x + 34f, btn4.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.85f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PAUSED", 270f, 664f, 0.96f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "${engine.mode.label} - SCORE ${engine.score}", 270f, 624f, 0.54f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", btn1.centerX, btn1.centerY, 0.72f, GameUiPalette.BUTTON_TEXT_DARK)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESTART", btn2.centerX + 12f, btn2.centerY, 0.66f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", btn3.centerX + 12f, btn3.centerY, 0.66f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", btn4.centerX + 12f, btn4.centerY, 0.66f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderGameOverModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        save: PondSaveData,
        isNewBest: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(60f, 200f, 420f, 512f)
        val border = if (isNewBest) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, border)

        btn1.setSpec(PondUiControls.GAME_OVER_PLAY_AGAIN)
        btn2.setSpec(PondUiControls.GAME_OVER_MAIN_MENU)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 94f, 404f, 352f, 174f, 12f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_SUCCESS, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawHomeIcon(shapes, btn2.x + 34f, btn2.centerY, GameUiPalette.TEXT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.85f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "GAME OVER", 270f, 664f, 0.96f, GameUiPalette.ACCENT_DANGER)
        if (isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEW BEST SCORE!", 270f, 618f, 0.66f, GameUiPalette.ACCENT_SUCCESS)
        } else {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, engine.mode.label, 270f, 618f, 0.56f, GameUiPalette.TEXT_SECONDARY)
        }

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SCORE", 114f, 546f, 0.58f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, "${engine.score}", 426f, 546f, 0.70f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "BEST", 114f, 506f, 0.58f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, "${save.highScoreFor(engine.mode)}", 426f, 506f, 0.66f, GameUiPalette.ACCENT_PRIMARY)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "STAGE / BAYS", 114f, 466f, 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, "${engine.stage} / ${engine.totalBaysFilledThisRun}", 426f, 466f, 0.62f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "BEST COMBO", 114f, 428f, 0.56f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, "x${engine.bestComboThisRun}", 426f, 428f, 0.62f, GameUiPalette.ACCENT_WARN)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PLAY AGAIN", btn1.centerX, btn1.centerY, 0.76f, GameUiPalette.BUTTON_TEXT_DARK)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", btn2.centerX + 12f, btn2.centerY, 0.66f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        save: PondSaveData,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(50f, 98f, 440f, 776f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_PRIMARY)

        btn1.setSpec(PondUiControls.SETTINGS_SOUND)
        btn2.setSpec(PondUiControls.SETTINGS_MUSIC)
        btn3.setSpec(PondUiControls.SETTINGS_HAPTICS)
        btn4.setSpec(PondUiControls.SETTINGS_CONTROLS)
        btn5.setSpec(PondUiControls.SETTINGS_REDUCED_MOTION)
        btn6.setSpec(PondUiControls.SETTINGS_RESET)
        btnAboutFromSettingsRect.setSpec(PondUiControls.SETTINGS_ABOUT)
        btnCloseSettingsRect.setSpec(PondUiControls.SETTINGS_DONE)
        btnModalCloseRect.setSpec(PondUiControls.SETTINGS_CLOSE)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnModalCloseRect, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawCloseIcon(shapes, btnModalCloseRect.centerX, btnModalCloseRect.centerY, GameUiPalette.TEXT_PRIMARY, 0.90f)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawSpeakerIcon(shapes, btn1.x + 26f, btn1.centerY, if (save.soundEnabled) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY, muted = !save.soundEnabled, scale = 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawMusicIcon(shapes, btn2.x + 26f, btn2.centerY, if (save.musicEnabled) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY, muted = !save.musicEnabled, scale = 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn3, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawHapticsIcon(shapes, btn3.x + 26f, btn3.centerY, if (save.hapticsEnabled) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY, GameUiPalette.SURFACE_ELEVATED, muted = !save.hapticsEnabled, scale = 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn4, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawButtonFilled(shapes, btn5, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawMotionIcon(shapes, btn5.x + 26f, btn5.centerY, if (save.reducedMotion) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY, reduced = save.reducedMotion, scale = 0.85f)
        GameUiPrimitives.drawButtonFilled(shapes, btn6, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawButtonFilled(shapes, btnAboutFromSettingsRect, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawInfoIcon(shapes, btnAboutFromSettingsRect.x + 26f, btnAboutFromSettingsRect.centerY, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.SURFACE_ELEVATED, 0.82f)
        GameUiPrimitives.drawButtonFilled(shapes, btnCloseSettingsRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", 270f, btnModalCloseRect.centerY, 0.86f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "AUDIO & FEEDBACK", 82f, 784f, 0.46f, GameUiPalette.ACCENT_PRIMARY)
        drawToggleRow(batch, btn1, "SOUND EFFECTS", save.soundEnabled, leftOffset = 46f)
        drawToggleRow(batch, btn2, "MUSIC", save.musicEnabled, leftOffset = 46f)
        drawToggleRow(batch, btn3, "HAPTICS", save.hapticsEnabled, leftOffset = 46f)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "CONTROLS & ACCESSIBILITY", 82f, 540f, 0.46f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "TOUCH PRESET", btn4.x + 14f, btn4.centerY, 0.56f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, save.controlScheme.label, btn4.x + btn4.w - 14f, btn4.centerY, 0.54f, GameUiPalette.ACCENT_PRIMARY)
        drawToggleRow(batch, btn5, "REDUCED MOTION", save.reducedMotion, leftOffset = 46f)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "DATA & INFO", 82f, 368f, 0.46f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET HIGH SCORES", btn6.centerX, btn6.centerY, 0.58f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "ABOUT FROG HOPPER", btnAboutFromSettingsRect.centerX + 12f, btnAboutFromSettingsRect.centerY, 0.56f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", btnCloseSettingsRect.centerX, btnCloseSettingsRect.centerY, 0.72f, GameUiPalette.BUTTON_TEXT_DARK)
        batch.end()
    }

    private fun drawToggleRow(batch: SpriteBatch, rect: HitRect, label: String, on: Boolean, leftOffset: Float = 14f) {
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, rect.x + leftOffset, rect.centerY, 0.56f, GameUiPalette.TEXT_PRIMARY)
        val valText = if (on) "ON" else "OFF"
        val valColor = if (on) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, valText, rect.x + rect.w - 14f, rect.centerY, 0.58f, valColor)
    }

    private fun renderResetConfirmModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(60f, 326f, 420f, 300f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_DANGER)

        btn1.setSpec(PondUiControls.RESET_CANCEL)
        btn2.setSpec(PondUiControls.RESET_CONFIRM)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.ACCENT_DANGER, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET SCORES?", 270f, 574f, 0.84f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "THIS CLEARS ARCADE & CLASSIC", 270f, 514f, 0.52f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HIGH SCORES AND BEST STAGES.", 270f, 482f, 0.52f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", btn1.centerX, btn1.centerY, 0.68f, GameUiPalette.BUTTON_TEXT_DARK)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", btn2.centerX, btn2.centerY, 0.68f, GameUiPalette.BUTTON_TEXT_DARK)
        batch.end()
    }

    private fun renderAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        buildInfo: AppBuildInfo,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        cardRect.set(50f, 200f, 440f, 608f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_PRIMARY)

        btn1.setSpec(PondUiControls.ABOUT_PRIVACY)
        btn2.setSpec(PondUiControls.ABOUT_RATE)
        btn3.setSpec(PondUiControls.ABOUT_DONE)
        btnModalCloseRect.setSpec(PondUiControls.ABOUT_CLOSE)

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, btnModalCloseRect, GameUiPalette.SURFACE_ELEVATED, 10f, GameUiPalette.BORDER_SUBTLE)
        PondUiIcons.drawCloseIcon(shapes, btnModalCloseRect.centerX, btnModalCloseRect.centerY, GameUiPalette.TEXT_PRIMARY, 0.90f)
        GameUiPrimitives.drawRoundedRectFilled(shapes, 84f, 464f, 372f, 40f, 20f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, btn1, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, btn2, GameUiPalette.SURFACE_ELEVATED, 12f, GameUiPalette.BORDER_SUBTLE)
        GameUiPrimitives.drawButtonFilled(shapes, btn3, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        val logoW = 128f
        val logoH = logoW * (sprites.happyPuppyLogo.height.toFloat() / sprites.happyPuppyLogo.width.toFloat())
        batch.draw(sprites.happyPuppyLogo, 270f - logoW * 0.5f, 652f, logoW, logoH)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FROG HOPPER", 270f, 620f, 0.88f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})", 270f, 584f, 0.58f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "16-BIT RETRO RIVER CROSSING", 270f, 548f, 0.52f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS", 270f, 522f, 0.52f, GameUiPalette.TEXT_SECONDARY)

        val trustText = "OFFLINE - AD-FREE - NO DATA COLLECTED"
        val trustMaxW = 348f
        sprites.font.data.setScale(0.43f)
        layout.setText(sprites.font, trustText)
        val trustScale = if (layout.width > trustMaxW && layout.width > 0f) 0.43f * (trustMaxW / layout.width) else 0.43f
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, trustText, 270f, 484f, trustScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", btn1.centerX, btn1.centerY, 0.62f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON GOOGLE PLAY", btn2.centerX, btn2.centerY, 0.62f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", btn3.centerX, btn3.centerY, 0.72f, GameUiPalette.BUTTON_TEXT_DARK)
        batch.end()
    }

    private fun renderSplashOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        splash: StartupSplashController,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        scratch.set(GameUiPalette.BG_CANVAS)
        scratch.a = splash.backdropAlpha
        shapes.color = scratch
        shapes.rect(leftX, bottomY, worldW, worldH)

        val cAlpha = splash.contentAlpha
        if (cAlpha > 0.01f) {
            val barW = 240f
            val barX = 270f - barW * 0.5f
            val barY = 260f
            scratch.set(GameUiPalette.SURFACE_ELEVATED)
            scratch.a = cAlpha
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW, 8f, 4f, scratch)

            scratch.set(GameUiPalette.ACCENT_SUCCESS)
            scratch.a = cAlpha
            val fillW = (barW * splash.progress).coerceAtLeast(8f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, fillW, 8f, 4f, scratch)
        }
        shapes.end()

        if (cAlpha > 0.01f) {
            batch.begin()
            val scale = splash.contentScale
            val logoW = 190f * scale
            val logoH = logoW * (sprites.happyPuppyLogo.height.toFloat() / sprites.happyPuppyLogo.width.toFloat())
            batch.setColor(1f, 1f, 1f, cAlpha)
            batch.draw(sprites.happyPuppyLogo, 270f - logoW * 0.5f, 550f, logoW, logoH)
            val frogSize = 68f * scale
            batch.draw(sprites.frogIdle, 270f - frogSize * 0.5f, 386f, frogSize, frogSize)
            batch.setColor(1f, 1f, 1f, 1f)

            scratch.set(GameUiPalette.TEXT_SECONDARY); scratch.a = cAlpha
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", 270f, 514f, 0.54f, scratch)

            scratch.set(GameUiPalette.TEXT_PRIMARY); scratch.a = cAlpha
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "FROG HOPPER", 270f, 342f, 1.0f * scale, scratch)

            scratch.set(GameUiPalette.TEXT_SECONDARY); scratch.a = cAlpha * 0.85f
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", 270f, 226f, 0.48f, scratch)
            batch.end()
        }
    }
}
