package com.happypuppy.pondhopper

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.pondhopper.audio.PondAudioController
import com.happypuppy.pondhopper.data.GameRepository
import com.happypuppy.pondhopper.input.PondInputController
import com.happypuppy.pondhopper.render.BiomeBackdropRenderer
import com.happypuppy.pondhopper.render.PondSprites
import com.happypuppy.pondhopper.render.PondWorldRenderer
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.GamePhase
import com.happypuppy.pondhopper.sim.PondEngine
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.sim.RunBestTracker
import com.happypuppy.pondhopper.sim.SimEvent
import com.happypuppy.pondhopper.ui.AppBuildInfo
import com.happypuppy.pondhopper.ui.GameUiPalette
import com.happypuppy.pondhopper.ui.ModalScreen
import com.happypuppy.pondhopper.ui.PondHudAndModals
import com.happypuppy.pondhopper.ui.SafeAreaInsetsState
import com.happypuppy.pondhopper.ui.StartupSplashController
import kotlin.math.sin

/**
 * Thin libGDX ApplicationAdapter wiring pure-Kotlin simulation, rendering, input, audio, and Option A UI.
 */
class PondHopperGdxGame(
    private val buildInfo: AppBuildInfo,
    private val safeAreaInsets: SafeAreaInsetsState = SafeAreaInsetsState(),
    private val onRateApp: () -> Unit,
    private val onPrivacyPolicy: () -> Unit,
    private val onFirstFrameRendered: () -> Unit,
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var repository: GameRepository
    private lateinit var engine: PondEngine
    private lateinit var sprites: PondSprites
    private lateinit var worldRenderer: PondWorldRenderer
    private lateinit var audio: PondAudioController
    private lateinit var hud: PondHudAndModals
    private lateinit var inputController: PondInputController
    private lateinit var splash: StartupSplashController

    private val simEvents: MutableList<SimEvent> = ArrayList(16)
    private val runBestTracker = RunBestTracker()
    private var notifiedFirstFrame = false
    private var isNewBestRun = false
    private var shakeElapsed = 0f

    override fun create() {
        camera = OrthographicCamera()
        viewport = ExtendViewport(PondLayout.WORLD_W, PondLayout.WORLD_H, camera)
        batch = SpriteBatch()
        shapes = ShapeRenderer()

        repository = GameRepository()
        engine = PondEngine()
        sprites = PondSprites().apply { load() }
        val backdropRenderer = BiomeBackdropRenderer(sprites)
        worldRenderer = PondWorldRenderer(sprites, backdropRenderer)
        audio = PondAudioController().apply { load() }
        hud = PondHudAndModals(sprites)
        splash = StartupSplashController()

        inputController = PondInputController(
            viewport = viewport,
            engine = engine,
            getControlScheme = { repository.current().controlScheme },
            isSplashActive = { splash.isActive },
            onSkipSplash = { splash.skip() },
            isModalOpen = { hud.isModalOpen() },
            onModalTap = { wx, wy -> handleModalTap(wx, wy) },
            onPausePressed = {
                audio.playUiClick(repository.current())
                engine.pause()
            },
            onBackPressed = { handleBackPress() },
            pauseHudRect = hud.pauseHudRect,
            superBtnRect = hud.superBtnRect,
            dpadUpRect = hud.dpadUpRect,
            dpadDownRect = hud.dpadDownRect,
            dpadLeftRect = hud.dpadLeftRect,
            dpadRightRect = hud.dpadRightRect,
            getSafeAreaLayout = { hud.safeAreaLayout },
        )

        Gdx.input.inputProcessor = inputController
        Gdx.input.setCatchKey(Input.Keys.BACK, true)
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, false)
        camera.position.set(PondLayout.WORLD_W * 0.5f, PondLayout.WORLD_H * 0.5f, 0f)
        camera.update()
        hud.applySafeArea(viewport.worldHeight, height, safeAreaInsets.topPx, safeAreaInsets.bottomPx)
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, 0.05f)
        val save = repository.current()
        val effectiveReducedMotion = save.reducedMotion || buildInfo.systemReducedMotionProvider()
        hud.applySafeArea(viewport.worldHeight, Gdx.graphics.height, safeAreaInsets.topPx, safeAreaInsets.bottomPx)

        if (splash.isActive) {
            splash.step(rawDt, effectiveReducedMotion)
        } else {
            engine.update(rawDt)
        }

        simEvents.clear()
        engine.drainEvents(simEvents)
        for (i in 0 until simEvents.size) {
            val ev = simEvents[i]
            worldRenderer.onSimEvent(ev, effectiveReducedMotion)
            audio.handleEvent(ev, save, effectiveReducedMotion)
            if (ev is SimEvent.StageClear) {
                persistActiveRunIfHigher()
            } else if (ev == SimEvent.GameOver) {
                persistActiveRunIfHigher()
                isNewBestRun = runBestTracker.evaluateGameOverNewBest(engine.score)
            }
        }

        worldRenderer.stepFx(rawDt, engine, effectiveReducedMotion)
        hud.step(rawDt)
        audio.stepShake(rawDt)
        audio.syncMusic(
            splashActive = splash.isActive,
            phase = engine.phase,
            timerLow = engine.isTimerLow,
            musicEnabled = save.musicEnabled,
        )

        // Apply subtle camera trauma shake unless reduced motion is active
        shakeElapsed += rawDt
        if (audio.shakeTrauma > 0f && !effectiveReducedMotion) {
            val mag = 7f * audio.shakeTrauma * audio.shakeTrauma
            val ox = sin(shakeElapsed * 55f) * mag
            val oy = sin(shakeElapsed * 43f) * mag
            camera.position.set(PondLayout.WORLD_W * 0.5f + ox, PondLayout.WORLD_H * 0.5f + oy, 0f)
        } else {
            camera.position.set(PondLayout.WORLD_W * 0.5f, PondLayout.WORLD_H * 0.5f, 0f)
        }
        camera.update()

        Gdx.gl.glClearColor(
            GameUiPalette.BG_CANVAS.r,
            GameUiPalette.BG_CANVAS.g,
            GameUiPalette.BG_CANVAS.b,
            1f,
        )
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        batch.projectionMatrix = camera.combined
        shapes.projectionMatrix = camera.combined

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val leftX = camera.position.x - worldW * 0.5f
        val bottomY = camera.position.y - worldH * 0.5f

        worldRenderer.render(
            batch = batch,
            shapes = shapes,
            engine = engine,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            reducedMotion = effectiveReducedMotion,
        )

        hud.render(
            batch = batch,
            shapes = shapes,
            engine = engine,
            save = save,
            splash = splash,
            buildInfo = buildInfo,
            isNewBest = isNewBestRun,
            effectiveReducedMotion = effectiveReducedMotion,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
        )

        if (!notifiedFirstFrame) {
            notifiedFirstFrame = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        persistActiveRunIfHigher()
        if (engine.phase == GamePhase.PLAYING) {
            engine.pause()
        }
        audio.pauseMusic()
        inputController.resetPointers()
    }

    override fun dispose() {
        persistActiveRunIfHigher()
        batch.dispose()
        shapes.dispose()
        sprites.dispose()
        audio.dispose()
    }

    private fun persistActiveRunIfHigher() {
        if (runBestTracker.shouldPersist(engine.phase, engine.score, engine.stage)) {
            repository.recordRunResult(engine.mode, engine.score, engine.stage)
        }
    }

    private fun handleModalTap(wx: Float, wy: Float): Boolean {
        return hud.handleTap(
            wx = wx,
            wy = wy,
            engine = engine,
            onUiClick = { audio.playUiClick(repository.current()) },
            onStartMode = { mode -> startMode(mode) },
            onResume = {
                inputController.resetPointers()
                engine.resume()
            },
            onRestart = {
                persistActiveRunIfHigher()
                runBestTracker.beginRun(repository.current().highScoreFor(engine.mode))
                isNewBestRun = false
                inputController.resetPointers()
                engine.restart()
            },
            onMainMenu = {
                persistActiveRunIfHigher()
                isNewBestRun = false
                inputController.resetPointers()
                engine.returnToMenu()
            },
            onToggleSound = { repository.toggleSound() },
            onToggleMusic = { repository.toggleMusic() },
            onToggleHaptics = { repository.toggleHaptics() },
            onCycleControls = { repository.cycleControlScheme() },
            onToggleReducedMotion = { repository.toggleReducedMotion() },
            onConfirmResetScores = {
                repository.resetHighScores()
                runBestTracker.onScoresReset()
                isNewBestRun = false
            },
            onPrivacyPolicy = onPrivacyPolicy,
            onRateApp = onRateApp,
        )
    }

    private fun startMode(mode: GameMode) {
        runBestTracker.beginRun(repository.current().highScoreFor(mode))
        isNewBestRun = false
        inputController.resetPointers()
        engine.startGame(mode)
    }

    private fun handleBackPress() {
        if (hud.isModalOpen()) {
            audio.playUiClick(repository.current())
            if (hud.modalScreen == ModalScreen.RESET_CONFIRM) {
                hud.openModal(ModalScreen.SETTINGS)
            } else {
                hud.closeModal()
            }
            return
        }
        when (engine.phase) {
            GamePhase.PLAYING -> {
                audio.playUiClick(repository.current())
                engine.pause()
            }
            GamePhase.PAUSED -> {
                audio.playUiClick(repository.current())
                engine.resume()
            }
            GamePhase.GAME_OVER -> {
                audio.playUiClick(repository.current())
                engine.returnToMenu()
            }
            GamePhase.READY, GamePhase.STAGE_CLEAR -> Unit
        }
    }
}
