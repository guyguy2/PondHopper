package com.happypuppy.pondhopper.sim

import kotlin.math.roundToInt

/**
 * Exact 540 x 960 Y-up portrait playfield geometry for Pond Hopper.
 * Pure Kotlin (zero android.* or com.badlogic.gdx.* imports).
 */
object PondLayout {
    const val WORLD_W = 540f
    const val WORLD_H = 960f

    const val COLS = 13
    const val COL_W = 40f
    const val PLAY_LEFT = 10f
    const val PLAY_RIGHT = 530f

    const val DECK_BOTTOM = 0f
    const val DECK_TOP = 268f

    const val ROW_START = 0
    const val ROW_ROAD_FIRST = 1
    const val ROW_ROAD_LAST = 5
    const val ROW_MEDIAN = 6
    const val ROW_RIVER_FIRST = 7
    const val ROW_RIVER_LAST = 11
    const val ROW_HOME_BAYS = 12
    const val TOTAL_ROWS = 13

    const val ROW_HEIGHT = 44f
    const val BAY_ROW_HEIGHT = 56f

    const val PLAYFIELD_BOTTOM = 272f
    const val START_CURB_TOP = 316f
    const val HIGHWAY_BOTTOM = 316f
    const val HIGHWAY_TOP = 536f
    const val MEDIAN_BOTTOM = 536f
    const val MEDIAN_TOP = 580f
    const val RIVER_BOTTOM = 580f
    const val RIVER_TOP = 800f
    const val HOME_BAYS_BOTTOM = 800f
    const val HOME_BAYS_TOP = 856f

    const val TIMER_STRIP_BOTTOM = 860f
    const val TIMER_STRIP_TOP = 896f
    const val HUD_BOTTOM = 896f
    const val HUD_TOP = 960f

    val BAY_CENTERS_X = floatArrayOf(62f, 166f, 270f, 374f, 478f)
    const val BAY_COUNT = 5
    const val BAY_OPENING_W = 56f
    const val BAY_HALF_W = 28f
    const val ARCADE_BAY_FUNNEL = 8f
    const val BAY_SHRUB_W = 48f

    const val WRAP_MIN = -160f
    const val WRAP_MAX = 700f
    const val WRAP_SPAN = WRAP_MAX - WRAP_MIN // 860f

    const val ARCADE_FROG_HALF_W = 11f
    const val CLASSIC_FROG_HALF_W = 14f
    const val ARCADE_RIVER_GRACE = 6f
    const val CLASSIC_RIVER_GRACE = 0f
    const val ALLIGATOR_HEAD_LEN = 30f

    const val SPAWN_COL = 6
    const val SPAWN_ROW = ROW_START

    const val MIN_SAFE_ROAD_GAP = 64f
    const val MIN_RIVER_COVERAGE_RATIO = 0.36f

    fun colCenterX(col: Int): Float = 30f + col.coerceIn(0, COLS - 1) * COL_W

    fun nearestCol(x: Float): Int =
        ((x - 30f) / COL_W).roundToInt().coerceIn(0, COLS - 1)

    fun rowCenterY(row: Int): Float = when (row) {
        ROW_START -> 294f
        in ROW_ROAD_FIRST..ROW_ROAD_LAST -> 338f + (row - ROW_ROAD_FIRST) * ROW_HEIGHT
        ROW_MEDIAN -> 558f
        in ROW_RIVER_FIRST..ROW_RIVER_LAST -> 602f + (row - ROW_RIVER_FIRST) * ROW_HEIGHT
        ROW_HOME_BAYS -> 828f
        else -> 294f
    }

    fun isRoadRow(row: Int): Boolean = row in ROW_ROAD_FIRST..ROW_ROAD_LAST

    fun isRiverRow(row: Int): Boolean = row in ROW_RIVER_FIRST..ROW_RIVER_LAST
}
