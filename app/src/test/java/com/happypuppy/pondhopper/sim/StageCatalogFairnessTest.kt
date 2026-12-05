package com.happypuppy.pondhopper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StageCatalogFairnessTest {

    @Test
    fun `all Arcade stages 1 to 15 maintain highway gaps at least 64 u`() {
        for (stage in 1..15) {
            val config = StageCatalog.buildStage(stage, GameMode.ARCADE_16BIT)
            val roadLanes = config.lanes.filter { PondLayout.isRoadRow(it.row) }
            assertEquals(5, roadLanes.size)
            for (lane in roadLanes) {
                val gap = StageCatalog.computeMinRoadGap(lane)
                assertTrue(
                    "Arcade stage $stage row ${lane.row} road gap $gap < ${PondLayout.MIN_SAFE_ROAD_GAP}",
                    gap >= PondLayout.MIN_SAFE_ROAD_GAP,
                )
            }
        }
    }

    @Test
    fun `all Classic stages 1 to 10 maintain highway gaps at least 64 u`() {
        for (stage in 1..10) {
            val config = StageCatalog.buildStage(stage, GameMode.CLASSIC_1981)
            val roadLanes = config.lanes.filter { PondLayout.isRoadRow(it.row) }
            assertEquals(5, roadLanes.size)
            for (lane in roadLanes) {
                val gap = StageCatalog.computeMinRoadGap(lane)
                assertTrue(
                    "Classic stage $stage row ${lane.row} road gap $gap < ${PondLayout.MIN_SAFE_ROAD_GAP}",
                    gap >= PondLayout.MIN_SAFE_ROAD_GAP,
                )
            }
        }
    }

    @Test
    fun `all Arcade stages 1 to 15 maintain at least 36 percent non-submerged river coverage`() {
        for (stage in 1..15) {
            val config = StageCatalog.buildStage(stage, GameMode.ARCADE_16BIT)
            for (row in PondLayout.ROW_RIVER_FIRST..PondLayout.ROW_RIVER_LAST) {
                val coverage = StageCatalog.computeMinRiverCoverageRatio(config, row)
                assertTrue(
                    "Arcade stage $stage row $row coverage $coverage < ${PondLayout.MIN_RIVER_COVERAGE_RATIO}",
                    coverage >= PondLayout.MIN_RIVER_COVERAGE_RATIO,
                )
            }
        }
    }

    @Test
    fun `all Classic stages 1 to 10 maintain at least 36 percent non-submerged river coverage`() {
        for (stage in 1..10) {
            val config = StageCatalog.buildStage(stage, GameMode.CLASSIC_1981)
            for (row in PondLayout.ROW_RIVER_FIRST..PondLayout.ROW_RIVER_LAST) {
                val coverage = StageCatalog.computeMinRiverCoverageRatio(config, row)
                assertTrue(
                    "Classic stage $stage row $row coverage $coverage < ${PondLayout.MIN_RIVER_COVERAGE_RATIO}",
                    coverage >= PondLayout.MIN_RIVER_COVERAGE_RATIO,
                )
            }
        }
    }

    @Test
    fun `arcade stages cycle cleanly across all 5 biomes and increment loop tier`() {
        val expectedBiomes = listOf(
            BiomeId.MEADOW,
            BiomeId.TWILIGHT,
            BiomeId.AUTUMN,
            BiomeId.NEON,
            BiomeId.BAYOU,
        )
        for (i in 0 until 5) {
            val s1 = StageCatalog.buildStage(i + 1, GameMode.ARCADE_16BIT)
            val s2 = StageCatalog.buildStage(i + 6, GameMode.ARCADE_16BIT)
            assertEquals(expectedBiomes[i], s1.biome)
            assertEquals(0, s1.loopTier)
            assertEquals(expectedBiomes[i], s2.biome)
            assertEquals(1, s2.loopTier)
        }
    }

    @Test
    fun `SplitMix64 PRNG and engine simulation are deterministic for identical seeds`() {
        val e1 = PondEngine(seed = 123456789L)
        val e2 = PondEngine(seed = 123456789L)
        e1.startGame(GameMode.ARCADE_16BIT)
        e2.startGame(GameMode.ARCADE_16BIT)

        repeat(240) { tick ->
            if (tick == 10) {
                e1.queueHop(Direction.UP)
                e2.queueHop(Direction.UP)
            }
            e1.update(PondEngine.STEP)
            e2.update(PondEngine.STEP)
        }

        assertEquals(e1.frog.x, e2.frog.x, 0.0001f)
        assertEquals(e1.frog.y, e2.frog.y, 0.0001f)
        assertEquals(e1.score, e2.score)
        assertEquals(e1.fly.bayIndex, e2.fly.bayIndex)
        assertEquals(e1.dragonfly.x, e2.dragonfly.x, 0.0001f)
    }
}
