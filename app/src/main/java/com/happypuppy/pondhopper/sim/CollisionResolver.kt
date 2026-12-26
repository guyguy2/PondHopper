package com.happypuppy.pondhopper.sim

import kotlin.math.abs

/**
 * Pure-Kotlin stateless collision & home-bay resolution for Pond Hopper.
 */
object CollisionResolver {

    sealed interface Resolution {
        data object Alive : Resolution
        data class Died(val reason: DeathReason) : Resolution
        data class LandedBay(val bayIndex: Int, val ateFly: Boolean) : Resolution
    }

    fun frogHalfWidth(mode: GameMode): Float =
        if (mode == GameMode.ARCADE_16BIT) PondLayout.ARCADE_FROG_HALF_W else PondLayout.CLASSIC_FROG_HALF_W

    fun riverGrace(mode: GameMode): Float =
        if (mode == GameMode.ARCADE_16BIT) PondLayout.ARCADE_RIVER_GRACE else PondLayout.CLASSIC_RIVER_GRACE

    fun bayHalfWidth(mode: GameMode): Float =
        PondLayout.BAY_HALF_W + if (mode == GameMode.ARCADE_16BIT) PondLayout.ARCADE_BAY_FUNNEL else 0f

    fun resolve(
        frog: FrogState,
        mode: GameMode,
        entities: List<LaneEntity>,
        bays: List<HomeBayState>,
        medianSnake: SnakeHazard,
        logSnake: SnakeHazard,
        otter: OtterHazard,
        ladyFrog: LadyFrogRider,
        dragonfly: BonusDragonfly,
        clockBeetle: BonusClockBeetle,
        onLadyPickedUp: () -> Unit,
        onDragonflyPickedUp: () -> Unit,
        onClockBeetlePickedUp: () -> Unit,
    ): Resolution {
        if (frog.isHopping) return Resolution.Alive

        if (frog.x < PondLayout.PLAY_LEFT || frog.x > PondLayout.PLAY_RIGHT) {
            frog.ridingEntityId = -1
            return Resolution.Died(DeathReason.OFF_SCREEN)
        }

        val halfW = frogHalfWidth(mode)
        val row = frog.row

        if (PondLayout.isRoadRow(row)) {
            frog.ridingEntityId = -1
            for (i in 0 until entities.size) {
                val e = entities[i]
                if (e.row == row && overlapsHorizontal(frog.x, halfW, e.left, e.right)) {
                    return Resolution.Died(DeathReason.ROAD_BONK)
                }
            }
            return Resolution.Alive
        }

        if (row == PondLayout.ROW_MEDIAN) {
            frog.ridingEntityId = -1
            if (medianSnake.active &&
                overlapsHorizontal(frog.x, halfW, medianSnake.x - medianSnake.width * 0.5f, medianSnake.x + medianSnake.width * 0.5f)
            ) {
                return Resolution.Died(DeathReason.SNAKE_BITE)
            }
            if (clockBeetle.active && abs(frog.x - clockBeetle.x) <= 22f) {
                onClockBeetlePickedUp()
            }
            return Resolution.Alive
        }

        if (PondLayout.isRiverRow(row)) {
            if (otter.active && otter.row == row &&
                overlapsHorizontal(frog.x, halfW * 0.8f, otter.x - otter.width * 0.5f, otter.x + otter.width * 0.5f)
            ) {
                frog.ridingEntityId = -1
                return Resolution.Died(DeathReason.OTTER_BITE)
            }
            if (logSnake.active && logSnake.row == row &&
                overlapsHorizontal(frog.x, halfW * 0.85f, logSnake.x - logSnake.width * 0.5f, logSnake.x + logSnake.width * 0.5f)
            ) {
                frog.ridingEntityId = -1
                return Resolution.Died(DeathReason.SNAKE_BITE)
            }

            val grace = riverGrace(mode)
            val platform = findSupportingPlatform(frog.x, row, grace, entities)
            if (platform == null) {
                frog.ridingEntityId = -1
                return Resolution.Died(DeathReason.DROWNED)
            }

            if (platform.kind == EntityKind.ALLIGATOR && platform.jawOpen && isInsideAlligatorHead(frog.x, halfW, platform)) {
                frog.ridingEntityId = -1
                return Resolution.Died(DeathReason.CROC_BITE)
            }

            frog.ridingEntityId = platform.id

            if (ladyFrog.active && ladyFrog.row == row && !frog.hasLadyFrog && abs(frog.x - ladyFrog.x) <= 22f) {
                onLadyPickedUp()
            }
            if (dragonfly.active && dragonfly.row == row && abs(frog.x - dragonfly.x) <= 24f) {
                onDragonflyPickedUp()
            }
            return Resolution.Alive
        }

        if (row == PondLayout.ROW_HOME_BAYS) {
            frog.ridingEntityId = -1
            val openHalf = bayHalfWidth(mode)
            for (i in 0 until bays.size) {
                val bay = bays[i]
                if (abs(frog.x - bay.centerX) <= openHalf) {
                    if (bay.occupied) {
                        return Resolution.Died(DeathReason.BAY_OCCUPIED)
                    }
                    if (bay.crocState == BayCrocState.SNAP_OPEN) {
                        return Resolution.Died(DeathReason.CROC_BITE)
                    }
                    return Resolution.LandedBay(bayIndex = bay.index, ateFly = bay.hasFly)
                }
            }
            return Resolution.Died(DeathReason.SHRUB_BONK)
        }

        frog.ridingEntityId = -1
        return Resolution.Alive
    }

    fun findSupportingPlatform(
        frogX: Float,
        row: Int,
        grace: Float,
        entities: List<LaneEntity>,
    ): LaneEntity? {
        for (i in 0 until entities.size) {
            val e = entities[i]
            if (e.row == row && e.isSolidPlatform) {
                if (frogX >= e.left - grace && frogX <= e.right + grace) {
                    return e
                }
            }
        }
        return null
    }

    fun isInsideAlligatorHead(frogX: Float, frogHalfW: Float, gator: LaneEntity): Boolean {
        val headLeft: Float
        val headRight: Float
        if (gator.speed >= 0f) {
            headRight = gator.right
            headLeft = gator.right - PondLayout.ALLIGATOR_HEAD_LEN
        } else {
            headLeft = gator.left
            headRight = gator.left + PondLayout.ALLIGATOR_HEAD_LEN
        }
        return overlapsHorizontal(frogX, frogHalfW, headLeft, headRight)
    }

    private fun overlapsHorizontal(centerX: Float, halfW: Float, left: Float, right: Float): Boolean {
        return (centerX + halfW) > left && (centerX - halfW) < right
    }
}
