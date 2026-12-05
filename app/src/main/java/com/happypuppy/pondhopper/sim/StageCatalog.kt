package com.happypuppy.pondhopper.sim

import kotlin.math.min
import kotlin.math.pow

/**
 * Stage, biome, and lane catalog for ARCADE 16-BIT and CLASSIC 1981 modes.
 * Also exposes mathematical fairness verification helpers for unit tests.
 */
object StageCatalog {

    const val DIVE_WARN_DURATION = 0.75f
    const val DIVE_HALF_DURATION = 0.45f
    const val DIVE_UNDERWATER_DURATION = 1.60f

    fun buildStage(stage: Int, mode: GameMode): StageConfig {
        val safeStage = stage.coerceAtLeast(1)
        return when (mode) {
            GameMode.ARCADE_16BIT -> buildArcadeStage(safeStage)
            GameMode.CLASSIC_1981 -> buildClassicStage(safeStage)
        }
    }

    private fun buildArcadeStage(stage: Int): StageConfig {
        val biome = BiomeId.forStage(stage)
        val loopTier = (stage - 1) / BiomeId.entries.size
        val speedScale = min(1.85f, 1.12f.pow(loopTier) * (1f + 0.04f * ((stage - 1) % 5)))

        val row1Kind = if (biome == BiomeId.NEON) EntityKind.CAR_HOVER_NEON else EntityKind.CAR_YELLOW
        val row3Kind = if (biome == BiomeId.NEON) EntityKind.CAR_HOVER_NEON else EntityKind.CAR_SEDAN

        // All counts satisfy WRAP_SPAN / count - width >= 64 u.
        val lanes = listOf(
            // Highway rows 1..5
            LaneSpec(row = 1, kind = row1Kind, speed = -64f * speedScale, count = 4),
            LaneSpec(row = 2, kind = EntityKind.TRUCK_BULLDOZER, speed = 52f * speedScale, count = 4),
            LaneSpec(row = 3, kind = row3Kind, speed = -78f * speedScale, count = 4),
            LaneSpec(row = 4, kind = EntityKind.CAR_RACER, speed = 112f * speedScale, count = 3),
            LaneSpec(row = 5, kind = EntityKind.TRUCK_SEMI, speed = -66f * speedScale, count = 3),
            // River rows 7..11
            LaneSpec(
                row = 7,
                kind = EntityKind.TURTLE_POD_3,
                speed = -56f * speedScale,
                count = 4,
                divingIndices = if (stage >= 2) setOf(0, 2) else setOf(1),
                diveSurfaceDuration = (3.8f - loopTier * 0.25f).coerceAtLeast(2.6f),
            ),
            LaneSpec(row = 8, kind = EntityKind.LOG_SHORT, speed = 58f * speedScale, count = 5),
            LaneSpec(
                row = 9,
                kind = EntityKind.LOG_LONG,
                speed = if (biome == BiomeId.TWILIGHT) 72f * speedScale else -70f * speedScale,
                count = 3,
            ),
            LaneSpec(
                row = 10,
                kind = EntityKind.TURTLE_POD_2,
                speed = if (biome == BiomeId.NEON) 68f * speedScale else -66f * speedScale,
                count = 5,
                divingIndices = if (stage >= 3) setOf(1, 3) else setOf(2),
                diveSurfaceDuration = (3.4f - loopTier * 0.25f).coerceAtLeast(2.4f),
            ),
            LaneSpec(
                row = 11,
                kind = EntityKind.LOG_MEDIUM,
                speed = 64f * speedScale,
                count = 4,
                alligatorIndices = if (stage >= 3) setOf(1) else emptySet(),
            ),
        )

        return StageConfig(
            stage = stage,
            mode = GameMode.ARCADE_16BIT,
            biome = biome,
            loopTier = loopTier,
            lanes = lanes,
            enableMedianSnake = stage >= 2,
            enableLogSnake = stage >= 5,
            enableOtter = stage >= 4,
            enableBayCroc = stage >= 4,
            enableDragonfly = stage >= 2,
            enableClockBeetle = stage >= 3,
        )
    }

    private fun buildClassicStage(stage: Int): StageConfig {
        val loopTier = (stage - 1) / 5
        val speedScale = min(1.80f, 1f + 0.08f * (stage - 1))
        val lanes = listOf(
            // Faithful 1981 Konami alternating layout
            LaneSpec(row = 1, kind = EntityKind.CAR_YELLOW, speed = -62f * speedScale, count = 4),
            LaneSpec(row = 2, kind = EntityKind.TRUCK_BULLDOZER, speed = 48f * speedScale, count = 4),
            LaneSpec(row = 3, kind = EntityKind.CAR_SEDAN, speed = -74f * speedScale, count = 4),
            LaneSpec(row = 4, kind = EntityKind.CAR_RACER, speed = 108f * speedScale, count = 3),
            LaneSpec(row = 5, kind = EntityKind.TRUCK_SEMI, speed = -62f * speedScale, count = 3),
            LaneSpec(
                row = 7,
                kind = EntityKind.TURTLE_POD_3,
                speed = -54f * speedScale,
                count = 4,
                divingIndices = setOf(0, 2),
                diveSurfaceDuration = (3.4f - loopTier * 0.2f).coerceAtLeast(2.4f),
            ),
            LaneSpec(row = 8, kind = EntityKind.LOG_SHORT, speed = 56f * speedScale, count = 5),
            LaneSpec(row = 9, kind = EntityKind.LOG_LONG, speed = -74f * speedScale, count = 3),
            LaneSpec(
                row = 10,
                kind = EntityKind.TURTLE_POD_2,
                speed = -64f * speedScale,
                count = 5,
                divingIndices = setOf(1, 3),
                diveSurfaceDuration = (3.2f - loopTier * 0.2f).coerceAtLeast(2.4f),
            ),
            LaneSpec(
                row = 11,
                kind = EntityKind.LOG_MEDIUM,
                speed = 62f * speedScale,
                count = 4,
                alligatorIndices = if (stage >= 3) setOf(1) else emptySet(),
            ),
        )

        return StageConfig(
            stage = stage,
            mode = GameMode.CLASSIC_1981,
            biome = BiomeId.MEADOW,
            loopTier = loopTier,
            lanes = lanes,
            enableMedianSnake = stage >= 2,
            enableLogSnake = stage >= 4,
            enableOtter = stage >= 3,
            enableBayCroc = stage >= 3,
            enableDragonfly = false,
            enableClockBeetle = false,
        )
    }

    fun instantiateLaneEntities(config: StageConfig): MutableList<LaneEntity> {
        val result = ArrayList<LaneEntity>(40)
        var nextId = 1
        for (spec in config.lanes) {
            val spacing = PondLayout.WRAP_SPAN / spec.count.toFloat()
            val totalCycle = spec.diveSurfaceDuration +
                DIVE_WARN_DURATION +
                DIVE_HALF_DURATION +
                DIVE_UNDERWATER_DURATION
            val diveList = spec.divingIndices.sorted()
            val diveSlotCount = maxOf(1, diveList.size)

            for (i in 0 until spec.count) {
                val x = PondLayout.WRAP_MIN + spacing * (i + 0.5f)
                val isAlligator = i in spec.alligatorIndices
                val kind = if (isAlligator) EntityKind.ALLIGATOR else spec.kind
                val canDive = kind.isTurtle && (i in spec.divingIndices)
                val diveRank = diveList.indexOf(i)
                // Phase-stagger diving groups evenly across the full dive cycle so
                // underwater windows remain disjoint and coverage never drops below 36%.
                val initialDiveTimer = if (canDive && diveRank >= 0) {
                    (diveRank.toFloat() / diveSlotCount.toFloat()) * totalCycle
                } else {
                    0f
                }
                val initialDiveState = if (canDive) {
                    computeDiveState(initialDiveTimer, spec.diveSurfaceDuration)
                } else {
                    DiveState.SURFACE
                }
                result.add(
                    LaneEntity(
                        id = nextId++,
                        row = spec.row,
                        kind = kind,
                        x = x,
                        speed = spec.speed,
                        width = kind.width,
                        canDive = canDive,
                        diveSurfaceDuration = spec.diveSurfaceDuration,
                        diveTimer = initialDiveTimer,
                        diveState = initialDiveState,
                        canOpenJaw = isAlligator,
                        jawTimer = i * 1.1f,
                    )
                )
            }
        }
        return result
    }

    fun computeDiveState(timer: Float, surfaceDuration: Float): DiveState {
        val warnEnd = surfaceDuration + DIVE_WARN_DURATION
        val halfEnd = warnEnd + DIVE_HALF_DURATION
        return when {
            timer < surfaceDuration -> DiveState.SURFACE
            timer < warnEnd -> DiveState.WARN_BUBBLES
            timer < halfEnd -> DiveState.HALF_SUBMERGED
            else -> DiveState.UNDERWATER
        }
    }

    fun diveCycleDuration(surfaceDuration: Float): Float =
        surfaceDuration + DIVE_WARN_DURATION + DIVE_HALF_DURATION + DIVE_UNDERWATER_DURATION

    /**
     * Mathematical gap invariant for highway lanes:
     * clear space between adjacent vehicles over WRAP_SPAN = 860 u.
     */
    fun computeMinRoadGap(spec: LaneSpec): Float {
        if (spec.count <= 0) return PondLayout.WRAP_SPAN
        return (PondLayout.WRAP_SPAN / spec.count.toFloat()) - spec.kind.width
    }

    /**
     * Evaluates non-submerged river platform coverage across a full dive cycle at 0.05 s steps.
     */
    fun computeMinRiverCoverageRatio(config: StageConfig, row: Int): Float {
        val entities = instantiateLaneEntities(config).filter { it.row == row }
        if (entities.isEmpty()) return 0f
        val spec = config.lanes.first { it.row == row }
        val cycle = diveCycleDuration(spec.diveSurfaceDuration)
        var minRatio = 1f
        var t = 0f
        while (t <= cycle) {
            var activeWidth = 0f
            for (e in entities) {
                if (!e.canDive) {
                    activeWidth += e.width
                } else {
                    val phase = (e.diveTimer + t) % cycle
                    if (computeDiveState(phase, e.diveSurfaceDuration) != DiveState.UNDERWATER) {
                        activeWidth += e.width
                    }
                }
            }
            val ratio = activeWidth / PondLayout.WRAP_SPAN
            if (ratio < minRatio) minRatio = ratio
            t += 0.05f
        }
        return minRatio
    }
}
