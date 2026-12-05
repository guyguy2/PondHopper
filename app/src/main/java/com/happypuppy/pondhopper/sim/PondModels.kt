package com.happypuppy.pondhopper.sim

/**
 * Pure-Kotlin simulation models, enums, deterministic PRNG, and event contracts.
 * Zero android.* or com.badlogic.gdx.* imports.
 */
enum class GameMode(val id: Int, val label: String) {
    ARCADE_16BIT(0, "ARCADE 16-BIT"),
    CLASSIC_1981(1, "CLASSIC 1981");

    companion object {
        fun fromId(id: Int): GameMode = entries.firstOrNull { it.id == id } ?: ARCADE_16BIT
    }
}

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER,
}

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, 1),
    DOWN(0, -1),
    LEFT(-1, 0),
    RIGHT(1, 0),
}

enum class BiomeId(val index: Int, val title: String, val backdropKey: String) {
    MEADOW(0, "SUNNY MEADOW", "bg_biome_meadow"),
    TWILIGHT(1, "TWILIGHT SUBURB", "bg_biome_twilight"),
    AUTUMN(2, "AUTUMN TIMBER", "bg_biome_autumn"),
    NEON(3, "CYBER OVERPASS", "bg_biome_neon"),
    BAYOU(4, "STORMY BAYOU", "bg_biome_bayou");

    companion object {
        fun forStage(stage: Int): BiomeId = entries[(stage - 1).coerceAtLeast(0) % entries.size]
    }
}

enum class ControlScheme(val id: Int, val label: String) {
    SWIPE_TAP(0, "SWIPE + TAP"),
    VIRTUAL_DPAD(1, "VIRTUAL D-PAD"),
    TAP_ZONES(2, "TAP ZONES");

    fun next(): ControlScheme = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: Int): ControlScheme = entries.firstOrNull { it.id == id } ?: SWIPE_TAP
    }
}

enum class EntityKind(val width: Float, val isPlatform: Boolean) {
    CAR_YELLOW(44f, false),
    CAR_SEDAN(46f, false),
    CAR_RACER(50f, false),
    TRUCK_BULLDOZER(54f, false),
    TRUCK_SEMI(96f, false),
    CAR_HOVER_NEON(48f, false),
    LOG_SHORT(84f, true),
    LOG_MEDIUM(126f, true),
    LOG_LONG(176f, true),
    TURTLE_POD_3(114f, true),
    TURTLE_POD_2(82f, true),
    ALLIGATOR(116f, true);

    val isTurtle: Boolean
        get() = this == TURTLE_POD_3 || this == TURTLE_POD_2
}

enum class DiveState {
    SURFACE,
    WARN_BUBBLES,
    HALF_SUBMERGED,
    UNDERWATER,
}

enum class BayCrocState {
    HIDDEN,
    PEEK_SAFE,
    SNAP_OPEN,
}

enum class DeathReason(val displayText: String) {
    ROAD_BONK("TRAFFIC BONK!"),
    DROWNED("SPLASH!"),
    OFF_SCREEN("SWEPT AWAY!"),
    CROC_BITE("CROC SNAP!"),
    SNAKE_BITE("SNAKE BITE!"),
    OTTER_BITE("OTTER AMBUSH!"),
    SHRUB_BONK("SHRUB BUMP!"),
    BAY_OCCUPIED("BAY OCCUPIED!"),
    TIMEOUT("TIME UP!"),
}

sealed interface SimEvent {
    data object Hop : SimEvent
    data object SuperHop : SimEvent
    data object HopWood : SimEvent
    data class ComboUp(val multiplier: Int) : SimEvent
    data class Death(val reason: DeathReason, val x: Float, val y: Float) : SimEvent
    data object TurtleBubble : SimEvent
    data class LadyPickup(val x: Float, val y: Float) : SimEvent
    data class FlyEat(val x: Float, val y: Float) : SimEvent
    data class DragonflyPickup(val x: Float, val y: Float) : SimEvent
    data class ClockPickup(val x: Float, val y: Float) : SimEvent
    data class BaySafe(val bayIndex: Int, val points: Int, val x: Float, val y: Float) : SimEvent
    data class StageClear(val stage: Int, val bonus: Int) : SimEvent
    data object ExtraLife : SimEvent
    data object TimerLow : SimEvent
    data object GameOver : SimEvent
}

/**
 * Deterministic 64-bit SplitMix64 PRNG for pure-Kotlin reproducible spawns.
 */
class SplitMix64(seed: Long = 0x504F4E44484F50L) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }

    fun nextFloat(): Float {
        return ((nextLong() ushr 40).toInt() and 0xFFFFFF) / 16777216f
    }

    fun range(min: Float, max: Float): Float = min + (max - min) * nextFloat()
}

data class LaneEntity(
    val id: Int,
    val row: Int,
    val kind: EntityKind,
    var x: Float, // center X in world units
    var speed: Float,
    val width: Float = kind.width,
    val canDive: Boolean = false,
    val diveSurfaceDuration: Float = 3.2f,
    var diveTimer: Float = 0f,
    var diveState: DiveState = DiveState.SURFACE,
    val canOpenJaw: Boolean = kind == EntityKind.ALLIGATOR,
    var jawTimer: Float = 0f,
    var jawOpen: Boolean = false,
) {
    val left: Float get() = x - width * 0.5f
    val right: Float get() = x + width * 0.5f

    val isSolidPlatform: Boolean
        get() = kind.isPlatform && (!canDive || diveState != DiveState.UNDERWATER)
}

data class LaneSpec(
    val row: Int,
    val kind: EntityKind,
    val speed: Float, // signed: negative = LEFT, positive = RIGHT
    val count: Int,
    val divingIndices: Set<Int> = emptySet(),
    val diveSurfaceDuration: Float = 3.6f,
    val alligatorIndices: Set<Int> = emptySet(),
)

data class StageConfig(
    val stage: Int,
    val mode: GameMode,
    val biome: BiomeId,
    val loopTier: Int,
    val lanes: List<LaneSpec>,
    val enableMedianSnake: Boolean,
    val enableLogSnake: Boolean,
    val enableOtter: Boolean,
    val enableBayCroc: Boolean,
    val enableDragonfly: Boolean,
    val enableClockBeetle: Boolean,
)

data class HomeBayState(
    val index: Int,
    val centerX: Float,
    var occupied: Boolean = false,
    var crocState: BayCrocState = BayCrocState.HIDDEN,
    var crocTimer: Float = 0f,
    var hasFly: Boolean = false,
)

data class SnakeHazard(
    var active: Boolean = false,
    var row: Int = PondLayout.ROW_MEDIAN,
    var x: Float = 100f,
    var dir: Float = 1f,
    var speed: Float = 68f,
    var hostEntityId: Int = -1, // -1 for median snake, >= 0 for log snake
    var localOffset: Float = 0f,
    var animTimer: Float = 0f,
) {
    val width: Float = 44f
}

data class OtterHazard(
    var active: Boolean = false,
    var row: Int = 8,
    var x: Float = -60f,
    var speed: Float = 84f,
    var animTimer: Float = 0f,
) {
    val width: Float = 36f
}

data class BonusFly(
    var active: Boolean = false,
    var bayIndex: Int = -1,
    var ttl: Float = 0f,
    var cooldown: Float = 4.0f,
)

data class BonusDragonfly(
    var active: Boolean = false,
    var row: Int = 9,
    var x: Float = 270f,
    var ttl: Float = 0f,
    var cooldown: Float = 7.5f,
    var bobTimer: Float = 0f,
)

data class BonusClockBeetle(
    var active: Boolean = false,
    var x: Float = 270f,
    var ttl: Float = 0f,
    var cooldown: Float = 9.0f,
)

data class LadyFrogRider(
    var active: Boolean = false,
    var hostEntityId: Int = -1,
    var localOffset: Float = 0f,
    var hopDir: Float = 1f,
    var hopTimer: Float = 0f,
    var x: Float = 0f,
    var row: Int = 9,
)

data class FrogState(
    var col: Int = PondLayout.SPAWN_COL,
    var row: Int = PondLayout.SPAWN_ROW,
    var x: Float = PondLayout.colCenterX(PondLayout.SPAWN_COL),
    var y: Float = PondLayout.rowCenterY(PondLayout.SPAWN_ROW),
    var facing: Direction = Direction.UP,
    var isHopping: Boolean = false,
    var isSuperHop: Boolean = false,
    var hopProgress: Float = 0f,
    var hopDuration: Float = 0.115f,
    var hopStartX: Float = PondLayout.colCenterX(PondLayout.SPAWN_COL),
    var hopStartY: Float = PondLayout.rowCenterY(PondLayout.SPAWN_ROW),
    var hopTargetX: Float = PondLayout.colCenterX(PondLayout.SPAWN_COL),
    var hopTargetY: Float = PondLayout.rowCenterY(PondLayout.SPAWN_ROW),
    var hopTargetCol: Int = PondLayout.SPAWN_COL,
    var hopTargetRow: Int = PondLayout.SPAWN_ROW,
    var maxRowReachedThisLife: Int = PondLayout.SPAWN_ROW,
    var hasLadyFrog: Boolean = false,
    var ridingEntityId: Int = -1,
    var alive: Boolean = true,
    var deathReason: DeathReason? = null,
    var deathTimer: Float = 0f,
)

data class PondSaveData(
    val arcadeHighScore: Int = 0,
    val classicHighScore: Int = 0,
    val bestStageArcade: Int = 1,
    val bestStageClassic: Int = 1,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val controlScheme: ControlScheme = ControlScheme.SWIPE_TAP,
    val reducedMotion: Boolean = false,
) {
    fun highScoreFor(mode: GameMode): Int =
        if (mode == GameMode.ARCADE_16BIT) arcadeHighScore else classicHighScore

    fun bestStageFor(mode: GameMode): Int =
        if (mode == GameMode.ARCADE_16BIT) bestStageArcade else bestStageClassic
}
