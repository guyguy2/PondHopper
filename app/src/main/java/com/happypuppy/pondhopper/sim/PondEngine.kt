package com.happypuppy.pondhopper.sim

import kotlin.math.min

/**
 * Deterministic 60 Hz simulation engine for Pond Hopper.
 * Pure Kotlin (zero android.* or com.badlogic.gdx.* imports).
 */
class PondEngine(
    seed: Long = 0x504F4E44484F50L,
) {
    private val rng = SplitMix64(seed)
    private var accumulator: Float = 0f

    var mode: GameMode = GameMode.ARCADE_16BIT
        private set
    var phase: GamePhase = GamePhase.READY
        private set
    var stage: Int = 1
        private set
    var stageConfig: StageConfig = StageCatalog.buildStage(1, GameMode.ARCADE_16BIT)
        internal set

    var score: Int = 0
        private set
    var lives: Int = INITIAL_LIVES
        private set
    var baysFilled: Int = 0
        private set
    var totalBaysFilledThisRun: Int = 0
        private set
    var timerSeconds: Float = BASE_TIMER_SECONDS
        private set
    var superHopCharges: Int = 1
        private set
    var comboMultiplier: Int = 1
        private set
    var bestComboThisRun: Int = 1
        private set

    private var comboWindowTimer: Float = 0f
    private var timerLowEmittedThisLife: Boolean = false
    private var nextExtraLifeScore: Int = FIRST_EXTRA_LIFE_SCORE
    private var classicExtraLifeAwarded: Boolean = false
    private var stageClearTimer: Float = 0f

    val frog: FrogState = FrogState()
    val laneEntities: MutableList<LaneEntity> = ArrayList(40)
    val bays: MutableList<HomeBayState> = ArrayList(PondLayout.BAY_COUNT)

    val medianSnake: SnakeHazard = SnakeHazard()
    val logSnake: SnakeHazard = SnakeHazard()
    val otter: OtterHazard = OtterHazard()
    val ladyFrog: LadyFrogRider = LadyFrogRider()
    val fly: BonusFly = BonusFly()
    val dragonfly: BonusDragonfly = BonusDragonfly()
    val clockBeetle: BonusClockBeetle = BonusClockBeetle()

    private var queuedDirection: Direction? = null
    private var queuedSuperHop: Boolean = false
    private var inputBufferTimer: Float = 0f

    private val pendingEvents: MutableList<SimEvent> = ArrayList(16)

    // Pre-allocated pickup callbacks to avoid per-tick lambda allocations in resolveGroundedCollisions().
    private val onLadyPickedUpCallback: () -> Unit = {
        ladyFrog.active = false
        frog.hasLadyFrog = true
        pendingEvents.add(SimEvent.LadyPickup(frog.x, frog.y))
    }

    private val onDragonflyPickedUpCallback: () -> Unit = {
        dragonfly.active = false
        dragonfly.cooldown = rng.range(7.0f, 11.5f)
        addScore(DRAGONFLY_BONUS_POINTS)
        if (mode == GameMode.ARCADE_16BIT) {
            superHopCharges = min(MAX_SUPER_HOP_CHARGES, superHopCharges + 1)
        }
        pendingEvents.add(SimEvent.DragonflyPickup(frog.x, frog.y))
    }

    private val onClockBeetlePickedUpCallback: () -> Unit = {
        clockBeetle.active = false
        clockBeetle.cooldown = rng.range(8.5f, 13.0f)
        addScore(CLOCK_BEETLE_POINTS)
        timerSeconds = min(MAX_TIMER_SECONDS, timerSeconds + CLOCK_BEETLE_TIME_BONUS)
        if (timerSeconds > LOW_TIMER_THRESHOLD) {
            timerLowEmittedThisLife = false
        }
        pendingEvents.add(SimEvent.ClockPickup(frog.x, frog.y))
    }

    val isTimerLow: Boolean
        get() = phase == GamePhase.PLAYING && timerSeconds <= LOW_TIMER_THRESHOLD

    init {
        initStage(stage = 1, mode = GameMode.ARCADE_16BIT)
        phase = GamePhase.READY
    }

    fun startGame(selectedMode: GameMode) {
        mode = selectedMode
        score = 0
        lives = INITIAL_LIVES
        totalBaysFilledThisRun = 0
        bestComboThisRun = 1
        comboMultiplier = 1
        comboWindowTimer = 0f
        nextExtraLifeScore = FIRST_EXTRA_LIFE_SCORE
        classicExtraLifeAwarded = false
        superHopCharges = if (selectedMode == GameMode.ARCADE_16BIT) 1 else 0
        pendingEvents.clear()
        initStage(stage = 1, mode = selectedMode)
        phase = GamePhase.PLAYING
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun restart() {
        startGame(mode)
    }

    fun returnToMenu() {
        pendingEvents.clear()
        initStage(stage = 1, mode = mode)
        phase = GamePhase.READY
    }

    fun queueHop(direction: Direction) {
        if (phase != GamePhase.PLAYING || !frog.alive) return
        if (!frog.isHopping) {
            beginHop(direction)
        } else {
            queuedDirection = direction
            queuedSuperHop = false
            inputBufferTimer = INPUT_BUFFER_TTL
        }
    }

    fun queueSuperHop(): Boolean {
        if (phase != GamePhase.PLAYING || !frog.alive) return false
        if (mode != GameMode.ARCADE_16BIT || superHopCharges <= 0) return false
        if (!frog.isHopping) {
            return beginSuperHop()
        } else {
            queuedSuperHop = true
            queuedDirection = null
            inputBufferTimer = INPUT_BUFFER_TTL
            return true
        }
    }

    fun update(rawDt: Float) {
        if (phase == GamePhase.READY) {
            // Animate attract-mode background traffic/river gently on title screen
            val attractDt = rawDt.coerceIn(0f, MAX_RAW_DT)
            accumulator += attractDt
            var steps = 0
            while (accumulator >= STEP && steps < MAX_SUBSTEPS) {
                accumulator -= STEP
                LaneEntitySystem.step(
                    dt = STEP,
                    config = stageConfig,
                    entities = laneEntities,
                    bays = bays,
                    medianSnake = medianSnake,
                    logSnake = logSnake,
                    otter = otter,
                    ladyFrog = ladyFrog,
                    fly = fly,
                    dragonfly = dragonfly,
                    clockBeetle = clockBeetle,
                    rng = rng,
                    eventsOut = pendingEvents,
                )
                pendingEvents.clear()
                steps++
            }
            return
        }

        if (phase != GamePhase.PLAYING && phase != GamePhase.STAGE_CLEAR) return

        val clampedDt = rawDt.coerceIn(0f, MAX_RAW_DT)
        accumulator += clampedDt
        var substeps = 0
        while (accumulator >= STEP && substeps < MAX_SUBSTEPS) {
            accumulator -= STEP
            stepFixed(STEP)
            substeps++
        }
    }

    fun drainEvents(out: MutableList<SimEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    private fun stepFixed(dt: Float) {
        if (phase == GamePhase.STAGE_CLEAR) {
            stageClearTimer -= dt
            LaneEntitySystem.step(
                dt = dt,
                config = stageConfig,
                entities = laneEntities,
                bays = bays,
                medianSnake = medianSnake,
                logSnake = logSnake,
                otter = otter,
                ladyFrog = ladyFrog,
                fly = fly,
                dragonfly = dragonfly,
                clockBeetle = clockBeetle,
                rng = rng,
                eventsOut = pendingEvents,
            )
            if (stageClearTimer <= 0f) {
                val nextStage = stage + 1
                if (mode == GameMode.ARCADE_16BIT) {
                    superHopCharges = min(MAX_SUPER_HOP_CHARGES, superHopCharges + 1)
                }
                initStage(nextStage, mode)
                phase = GamePhase.PLAYING
            }
            return
        }

        if (phase != GamePhase.PLAYING) return

        // Decay input buffer TTL
        if (inputBufferTimer > 0f) {
            inputBufferTimer -= dt
            if (inputBufferTimer <= 0f) {
                queuedDirection = null
                queuedSuperHop = false
                inputBufferTimer = 0f
            }
        }

        // Decay chain-hop combo window
        if (comboWindowTimer > 0f) {
            comboWindowTimer -= dt
            if (comboWindowTimer <= 0f) {
                comboMultiplier = 1
                comboWindowTimer = 0f
            }
        }

        // Step lane entities, hazards, and pickups
        LaneEntitySystem.step(
            dt = dt,
            config = stageConfig,
            entities = laneEntities,
            bays = bays,
            medianSnake = medianSnake,
            logSnake = logSnake,
            otter = otter,
            ladyFrog = ladyFrog,
            fly = fly,
            dragonfly = dragonfly,
            clockBeetle = clockBeetle,
            rng = rng,
            eventsOut = pendingEvents,
        )

        // Handle post-death freeze animation before respawn or game over
        if (!frog.alive) {
            frog.deathTimer -= dt
            if (frog.deathTimer <= 0f) {
                if (lives <= 0) {
                    phase = GamePhase.GAME_OVER
                    pendingEvents.add(SimEvent.GameOver)
                } else {
                    respawnFrog()
                }
            }
            return
        }

        // 1. Timer countdown
        timerSeconds -= dt
        if (timerSeconds <= LOW_TIMER_THRESHOLD && !timerLowEmittedThisLife) {
            timerLowEmittedThisLife = true
            pendingEvents.add(SimEvent.TimerLow)
        }
        if (timerSeconds <= 0f) {
            timerSeconds = 0f
            triggerDeath(DeathReason.TIMEOUT)
            return
        }

        // 2. Frog hop interpolation or platform drift
        if (frog.isHopping) {
            frog.hopProgress += dt / frog.hopDuration
            if (frog.hopProgress >= 1f) {
                completeHop()
            } else {
                val p = frog.hopProgress
                frog.x = frog.hopStartX + (frog.hopTargetX - frog.hopStartX) * p
                frog.y = frog.hopStartY + (frog.hopTargetY - frog.hopStartY) * p
            }
        } else if (PondLayout.isRiverRow(frog.row) && frog.ridingEntityId >= 0) {
            val platform = findLaneEntityById(frog.ridingEntityId)
            if (platform != null) {
                frog.x += platform.speed * dt
                frog.col = PondLayout.nearestCol(frog.x)
            }
        }

        // 3. Collision & goal resolution (only when grounded)
        if (!frog.isHopping && frog.alive) {
            resolveGroundedCollisions()
        }

        // 4. Consume buffered input on landing frame 0 if still alive and playing
        if (frog.alive && !frog.isHopping && phase == GamePhase.PLAYING && inputBufferTimer > 0f) {
            val dir = queuedDirection
            val superQueued = queuedSuperHop
            queuedDirection = null
            queuedSuperHop = false
            inputBufferTimer = 0f
            if (superQueued) {
                beginSuperHop()
            } else if (dir != null) {
                beginHop(dir)
            }
        }
    }

    private fun beginHop(direction: Direction) {
        frog.facing = direction
        val targetRow = (frog.row + direction.dy).coerceIn(PondLayout.ROW_START, PondLayout.ROW_HOME_BAYS)
        val targetCol = (frog.col + direction.dx).coerceIn(0, PondLayout.COLS - 1)

        if (direction == Direction.UP && frog.row == PondLayout.ROW_HOME_BAYS) return
        if (direction == Direction.DOWN && frog.row == PondLayout.ROW_START) return
        if (direction == Direction.LEFT && frog.col == 0 && !PondLayout.isRiverRow(frog.row)) return
        if (direction == Direction.RIGHT && frog.col == PondLayout.COLS - 1 && !PondLayout.isRiverRow(frog.row)) return

        val targetX = when {
            direction == Direction.LEFT || direction == Direction.RIGHT -> {
                if (PondLayout.isRiverRow(frog.row)) {
                    (frog.x + direction.dx * PondLayout.COL_W).coerceIn(PondLayout.PLAY_LEFT, PondLayout.PLAY_RIGHT)
                } else {
                    PondLayout.colCenterX(targetCol)
                }
            }
            targetRow <= PondLayout.ROW_MEDIAN && PondLayout.isRiverRow(frog.row) -> {
                PondLayout.colCenterX(PondLayout.nearestCol(frog.x))
            }
            else -> frog.x
        }

        val finalCol = PondLayout.nearestCol(targetX)
        val targetY = PondLayout.rowCenterY(targetRow)
        if (targetRow == frog.row && targetX == frog.x) return

        frog.isHopping = true
        frog.isSuperHop = false
        frog.hopProgress = 0f
        frog.hopDuration = NORMAL_HOP_DURATION
        frog.hopStartX = frog.x
        frog.hopStartY = frog.y
        frog.hopTargetX = targetX
        frog.hopTargetY = targetY
        frog.hopTargetCol = finalCol
        frog.hopTargetRow = targetRow
        frog.ridingEntityId = -1

        pendingEvents.add(if (PondLayout.isRiverRow(targetRow)) SimEvent.HopWood else SimEvent.Hop)
    }

    private fun beginSuperHop(): Boolean {
        if (mode != GameMode.ARCADE_16BIT || superHopCharges <= 0) return false
        val targetRow: Int
        val targetX: Float

        if (frog.row <= PondLayout.ROW_RIVER_LAST - 1) {
            targetRow = frog.row + 2
            targetX = frog.x
            frog.facing = Direction.UP
        } else if (frog.row == PondLayout.ROW_RIVER_LAST && (frog.facing == Direction.UP || frog.facing == Direction.DOWN)) {
            targetRow = PondLayout.ROW_HOME_BAYS
            targetX = frog.x
            frog.facing = Direction.UP
        } else {
            val dir = if (frog.facing == Direction.LEFT) -1 else 1
            targetRow = frog.row
            val minX = PondLayout.colCenterX(0)
            val maxX = PondLayout.colCenterX(PondLayout.COLS - 1)
            targetX = (frog.x + dir * 2f * PondLayout.COL_W).coerceIn(minX, maxX)
        }

        superHopCharges--
        frog.isHopping = true
        frog.isSuperHop = true
        frog.hopProgress = 0f
        frog.hopDuration = SUPER_HOP_DURATION
        frog.hopStartX = frog.x
        frog.hopStartY = frog.y
        frog.hopTargetX = targetX
        frog.hopTargetY = PondLayout.rowCenterY(targetRow)
        frog.hopTargetCol = PondLayout.nearestCol(targetX)
        frog.hopTargetRow = targetRow
        frog.ridingEntityId = -1

        pendingEvents.add(SimEvent.SuperHop)
        return true
    }

    private fun completeHop() {
        frog.isHopping = false
        frog.hopProgress = 1f
        frog.x = frog.hopTargetX
        frog.y = frog.hopTargetY
        frog.col = frog.hopTargetCol
        frog.row = frog.hopTargetRow

        if (frog.row > frog.maxRowReachedThisLife && frog.row < PondLayout.ROW_HOME_BAYS) {
            val gainedRows = frog.row - frog.maxRowReachedThisLife
            frog.maxRowReachedThisLife = frog.row

            if (mode == GameMode.ARCADE_16BIT) {
                if (comboWindowTimer > 0f && comboMultiplier < MAX_COMBO_MULTIPLIER) {
                    comboMultiplier++
                    if (comboMultiplier > bestComboThisRun) bestComboThisRun = comboMultiplier
                    pendingEvents.add(SimEvent.ComboUp(comboMultiplier))
                }
                comboWindowTimer = COMBO_WINDOW_SECONDS
            } else {
                comboMultiplier = 1
            }

            addScore(10 * gainedRows * comboMultiplier)
        } else if (frog.facing == Direction.UP && mode == GameMode.ARCADE_16BIT) {
            comboWindowTimer = COMBO_WINDOW_SECONDS
        }
        frog.isSuperHop = false
    }

    private fun findLaneEntityById(id: Int): LaneEntity? {
        for (i in 0 until laneEntities.size) {
            val e = laneEntities[i]
            if (e.id == id) return e
        }
        return null
    }

    private fun resolveGroundedCollisions() {
        val resolution = CollisionResolver.resolve(
            frog = frog,
            mode = mode,
            entities = laneEntities,
            bays = bays,
            medianSnake = medianSnake,
            logSnake = logSnake,
            otter = otter,
            ladyFrog = ladyFrog,
            dragonfly = dragonfly,
            clockBeetle = clockBeetle,
            onLadyPickedUp = onLadyPickedUpCallback,
            onDragonflyPickedUp = onDragonflyPickedUpCallback,
            onClockBeetlePickedUp = onClockBeetlePickedUpCallback,
        )

        when (resolution) {
            CollisionResolver.Resolution.Alive -> Unit
            is CollisionResolver.Resolution.Died -> triggerDeath(resolution.reason)
            is CollisionResolver.Resolution.LandedBay -> handleBayLanding(resolution.bayIndex, resolution.ateFly)
        }
    }

    private fun handleBayLanding(bayIndex: Int, ateFly: Boolean) {
        val bay = bays[bayIndex]
        bay.occupied = true
        bay.crocState = BayCrocState.HIDDEN
        bay.crocTimer = 0f
        if (ateFly) {
            bay.hasFly = false
            fly.active = false
            fly.bayIndex = -1
            fly.cooldown = rng.range(4.0f, 7.0f)
            pendingEvents.add(SimEvent.FlyEat(bay.centerX, PondLayout.rowCenterY(PondLayout.ROW_HOME_BAYS)))
        }

        val timeBonus = timerSeconds.toInt().coerceAtLeast(0) * 10
        val flyPoints = if (ateFly) FLY_BONUS_POINTS else 0
        val ladyPoints = if (frog.hasLadyFrog) LADY_FROG_BONUS_POINTS else 0
        val totalBayPoints = BAY_BASE_POINTS + timeBonus + flyPoints + ladyPoints

        addScore(totalBayPoints)
        baysFilled++
        totalBaysFilledThisRun++
        pendingEvents.add(
            SimEvent.BaySafe(
                bayIndex = bayIndex,
                points = totalBayPoints,
                x = bay.centerX,
                y = PondLayout.rowCenterY(PondLayout.ROW_HOME_BAYS),
            )
        )

        if (baysFilled >= PondLayout.BAY_COUNT) {
            addScore(STAGE_CLEAR_BONUS_POINTS)
            pendingEvents.add(SimEvent.StageClear(stage, STAGE_CLEAR_BONUS_POINTS))
            phase = GamePhase.STAGE_CLEAR
            stageClearTimer = STAGE_CLEAR_DURATION
        } else {
            respawnFrog()
        }
    }

    private fun triggerDeath(reason: DeathReason) {
        if (!frog.alive) return
        frog.alive = false
        frog.isHopping = false
        frog.isSuperHop = false
        frog.hasLadyFrog = false
        frog.ridingEntityId = -1
        frog.deathReason = reason
        frog.deathTimer = DEATH_FREEZE_DURATION
        lives = (lives - 1).coerceAtLeast(0)
        comboMultiplier = 1
        comboWindowTimer = 0f
        queuedDirection = null
        queuedSuperHop = false
        inputBufferTimer = 0f
        pendingEvents.add(SimEvent.Death(reason, frog.x, frog.y))
    }

    private fun addScore(points: Int) {
        if (points <= 0) return
        score += points
        if (mode == GameMode.CLASSIC_1981) {
            if (!classicExtraLifeAwarded && score >= FIRST_EXTRA_LIFE_SCORE) {
                classicExtraLifeAwarded = true
                if (lives < MAX_RESERVE_LIVES) lives++
                pendingEvents.add(SimEvent.ExtraLife)
            }
        } else {
            while (score >= nextExtraLifeScore) {
                if (lives < MAX_RESERVE_LIVES) {
                    lives++
                    pendingEvents.add(SimEvent.ExtraLife)
                }
                nextExtraLifeScore += ARCADE_REPEAT_EXTRA_LIFE_STEP
            }
        }
    }

    private fun initStage(stage: Int, mode: GameMode) {
        this.stage = stage
        this.stageConfig = StageCatalog.buildStage(stage, mode)
        baysFilled = 0

        laneEntities.clear()
        laneEntities.addAll(StageCatalog.instantiateLaneEntities(stageConfig))

        bays.clear()
        for (i in 0 until PondLayout.BAY_COUNT) {
            bays.add(HomeBayState(index = i, centerX = PondLayout.BAY_CENTERS_X[i]))
        }
        bays[0].crocTimer = 5.0f

        medianSnake.active = stageConfig.enableMedianSnake
        medianSnake.row = PondLayout.ROW_MEDIAN
        medianSnake.x = 120f
        medianSnake.dir = 1f
        medianSnake.speed = 68f + stage * 4f

        val longLog = laneEntities.firstOrNull { it.row == 9 && it.kind == EntityKind.LOG_LONG }
        logSnake.active = stageConfig.enableLogSnake && longLog != null
        logSnake.hostEntityId = longLog?.id ?: -1
        logSnake.localOffset = 0f
        logSnake.dir = 1f
        logSnake.row = 9
        logSnake.x = longLog?.x ?: 270f

        otter.active = stageConfig.enableOtter
        otter.row = 8
        otter.x = -60f
        otter.speed = 82f + stage * 3f

        // Spawn Lady Frog on a Row 9 long log
        val ladyLog = laneEntities.lastOrNull { it.row == 9 && it.kind == EntityKind.LOG_LONG }
        if (ladyLog != null) {
            ladyFrog.active = true
            ladyFrog.hostEntityId = ladyLog.id
            ladyFrog.localOffset = -20f
            ladyFrog.hopDir = 1f
            ladyFrog.hopTimer = 0f
            ladyFrog.row = ladyLog.row
            ladyFrog.x = ladyLog.x + ladyFrog.localOffset
        } else {
            ladyFrog.active = false
        }

        fly.active = false
        fly.bayIndex = -1
        fly.ttl = 0f
        fly.cooldown = 3.5f

        dragonfly.active = false
        dragonfly.ttl = 0f
        dragonfly.cooldown = 6.0f

        clockBeetle.active = false
        clockBeetle.ttl = 0f
        clockBeetle.cooldown = 8.0f

        respawnFrog()
    }

    private fun respawnFrog() {
        val sx = PondLayout.colCenterX(PondLayout.SPAWN_COL)
        val sy = PondLayout.rowCenterY(PondLayout.SPAWN_ROW)
        frog.col = PondLayout.SPAWN_COL
        frog.row = PondLayout.SPAWN_ROW
        frog.x = sx
        frog.y = sy
        frog.facing = Direction.UP
        frog.isHopping = false
        frog.isSuperHop = false
        frog.hopProgress = 0f
        frog.hopDuration = NORMAL_HOP_DURATION
        frog.hopStartX = sx
        frog.hopStartY = sy
        frog.hopTargetX = sx
        frog.hopTargetY = sy
        frog.hopTargetCol = PondLayout.SPAWN_COL
        frog.hopTargetRow = PondLayout.SPAWN_ROW
        frog.maxRowReachedThisLife = PondLayout.SPAWN_ROW
        frog.hasLadyFrog = false
        frog.ridingEntityId = -1
        frog.alive = true
        frog.deathReason = null
        frog.deathTimer = 0f

        timerSeconds = BASE_TIMER_SECONDS
        timerLowEmittedThisLife = false
        comboMultiplier = 1
        comboWindowTimer = 0f
        queuedDirection = null
        queuedSuperHop = false
        inputBufferTimer = 0f
    }

    companion object {
        const val STEP = 1f / 60f
        const val MAX_RAW_DT = 0.05f
        const val MAX_SUBSTEPS = 4

        const val INITIAL_LIVES = 3
        const val MAX_RESERVE_LIVES = 5
        const val BASE_TIMER_SECONDS = 30.0f
        const val MAX_TIMER_SECONDS = 36.0f
        const val LOW_TIMER_THRESHOLD = 10.0f

        const val NORMAL_HOP_DURATION = 0.115f
        const val SUPER_HOP_DURATION = 0.165f
        const val INPUT_BUFFER_TTL = 0.140f
        const val COMBO_WINDOW_SECONDS = 1.20f
        const val MAX_COMBO_MULTIPLIER = 4
        const val MAX_SUPER_HOP_CHARGES = 2

        const val DEATH_FREEZE_DURATION = 0.75f
        const val STAGE_CLEAR_DURATION = 1.60f

        const val BAY_BASE_POINTS = 50
        const val FLY_BONUS_POINTS = 200
        const val LADY_FROG_BONUS_POINTS = 200
        const val DRAGONFLY_BONUS_POINTS = 300
        const val CLOCK_BEETLE_POINTS = 100
        const val CLOCK_BEETLE_TIME_BONUS = 8.0f
        const val STAGE_CLEAR_BONUS_POINTS = 1_000
        const val FIRST_EXTRA_LIFE_SCORE = 20_000
        const val ARCADE_REPEAT_EXTRA_LIFE_STEP = 50_000
    }
}
