package com.happypuppy.pondhopper.ui

import com.happypuppy.pondhopper.sim.BiomeId
import com.happypuppy.pondhopper.sim.ControlScheme
import com.happypuppy.pondhopper.sim.Direction
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.PondLayout
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PondUiLayoutAndHudGuardTest {

    private fun loadFontXAdvances(): Map<Int, Int> {
        val candidates = listOf(
            File("src/main/assets/fonts/arcade_ui.fnt"),
            File("app/src/main/assets/fonts/arcade_ui.fnt"),
        )
        val fontFile = candidates.firstOrNull { it.exists() }
            ?: error("arcade_ui.fnt not found")
        val regex = Regex("""char id=(\d+)\b.*\bxadvance=(\d+)""")
        val advances = HashMap<Int, Int>()
        for (line in fontFile.readLines()) {
            val m = regex.find(line) ?: continue
            advances[m.groupValues[1].toInt()] = m.groupValues[2].toInt()
        }
        assertTrue("arcade_ui.fnt must define ASCII glyphs", advances.size >= 90)
        return advances
    }

    private fun measureWidth(advances: Map<Int, Int>, text: String, scale: Float): Float {
        var sum = 0
        for (ch in text) {
            sum += advances[ch.code] ?: 20
        }
        return sum * scale
    }

    @Test
    fun `top HUD SCORE 999999 never overlaps any stage biome label or pause button`() {
        val advances = loadFontXAdvances()
        val scoreRight = PondHudSpecs.SCORE_X + measureWidth(advances, "SCORE 999999", PondHudSpecs.SCORE_SCALE)
        val stageRight = PondHudSpecs.stageRightX(PondUiControls.PAUSE.x)

        assertTrue(
            "Stage label right edge ($stageRight) must stay at least 8u left of PAUSE (${PondUiControls.PAUSE.x})",
            PondUiControls.PAUSE.x - stageRight >= 8f,
        )

        val stages = listOf(1, 2, 5, 12, 99)
        for (stage in stages) {
            for (biome in BiomeId.entries) {
                val label = PondHudSpecs.formatStageLabel(GameMode.ARCADE_16BIT, stage, biome)
                val labelWidth = measureWidth(advances, label, PondHudSpecs.STAGE_SCALE)
                val labelLeft = stageRight - labelWidth
                val gap = labelLeft - scoreRight
                assertTrue(
                    "SCORE 999999 (right=$scoreRight) overlaps '$label' (left=$labelLeft, gap=$gap)",
                    gap >= 24f,
                )
            }
            val classicLabel = PondHudSpecs.formatStageLabel(GameMode.CLASSIC_1981, stage, BiomeId.MEADOW)
            val classicLeft = stageRight - measureWidth(advances, classicLabel, PondHudSpecs.STAGE_SCALE)
            assertTrue(
                "SCORE 999999 overlaps '$classicLabel'",
                classicLeft - scoreRight >= 24f,
            )
        }
    }

    @Test
    fun `all interactive controls meet 64u physical 48dp floor on Pixel 10 portrait width`() {
        val pixel10DpPerWorldUnit = 411.4f / PondLayout.WORLD_W
        assertTrue("MIN_TOUCH_SIZE must be >= 64u", PondUiControls.MIN_TOUCH_SIZE >= 64f)

        for (c in PondUiControls.all) {
            assertTrue("${c.id} width ${c.w}u < 64u", c.w >= 64f)
            assertTrue("${c.id} height ${c.h}u < 64u", c.h >= 64f)
            assertTrue("${c.id} physical width < 48dp on Pixel_10", c.w * pixel10DpPerWorldUnit >= 48f)
            assertTrue("${c.id} physical height < 48dp on Pixel_10", c.h * pixel10DpPerWorldUnit >= 48f)
        }

        // Also check TAP_ZONES dimensions in both modes
        for (mode in GameMode.entries) {
            val midW = PondTapZoneLayout.midWidth(mode)
            val halfH = PondTapZoneLayout.halfHeight(PondTapZoneLayout.DEFAULT_TOTAL_H)
            assertTrue("$mode tap left/right width < 64u", PondTapZoneLayout.SIDE_W >= 64f)
            assertTrue("$mode tap mid width ($midW) < 64u", midW >= 64f)
            assertTrue("$mode tap UP/DOWN height ($halfH) < 64u", halfH >= 64f)
        }
    }

    @Test
    fun `tap zone hit testing matches visual centers and inner corners in Arcade and Classic`() {
        val bottomY = PondTapZoneLayout.DEFAULT_BOTTOM_Y
        val totalH = PondTapZoneLayout.DEFAULT_TOTAL_H
        val halfH = PondTapZoneLayout.halfHeight(totalH)
        val inset = 2f

        for (mode in GameMode.entries) {
            val leftX = PondTapZoneLayout.LEFT_X
            val leftR = leftX + PondTapZoneLayout.SIDE_W
            val midX = PondTapZoneLayout.midX()
            val midR = midX + PondTapZoneLayout.midWidth(mode)
            val rightX = PondTapZoneLayout.rightX(mode)
            val rightR = PondTapZoneLayout.maxRight(mode)
            val downTop = bottomY + halfH
            val upBottom = downTop + PondTapZoneLayout.GAP
            val topY = bottomY + totalH

            // Check centers and all 4 inner corners (+/- 2u inside visual bounds)
            val checks = listOf(
                Triple(leftX + inset, bottomY + inset, Direction.LEFT),
                Triple(leftR - inset, topY - inset, Direction.LEFT),
                Triple((leftX + leftR) * 0.5f, (bottomY + topY) * 0.5f, Direction.LEFT),

                Triple(midX + inset, upBottom + inset, Direction.UP),
                Triple(midR - inset, upBottom + inset, Direction.UP),
                Triple(midX + inset, topY - inset, Direction.UP),
                Triple(midR - inset, topY - inset, Direction.UP),

                Triple(midX + inset, bottomY + inset, Direction.DOWN),
                Triple(midR - inset, bottomY + inset, Direction.DOWN),
                Triple(midX + inset, downTop - inset, Direction.DOWN),
                Triple(midR - inset, downTop - inset, Direction.DOWN),

                Triple(rightX + inset, bottomY + inset, Direction.RIGHT),
                Triple(rightR - inset, topY - inset, Direction.RIGHT),
                Triple((rightX + rightR) * 0.5f, (bottomY + topY) * 0.5f, Direction.RIGHT),
            )
            for ((x, y, expected) in checks) {
                assertEquals(
                    "$mode tap at ($x, $y) should resolve to $expected",
                    expected,
                    PondTapZoneLayout.hitDirection(mode, bottomY, totalH, x, y),
                )
            }

            // Playfield above deck still hops UP
            assertEquals(Direction.UP, PondTapZoneLayout.hitDirection(mode, bottomY, totalH, 270f, PondLayout.DECK_TOP + 20f))
        }

        // Arcade dead space above/below super button returns null
        assertNull(PondTapZoneLayout.hitDirection(GameMode.ARCADE_16BIT, bottomY, totalH, 470f, 220f))
        assertNull(PondTapZoneLayout.hitDirection(GameMode.ARCADE_16BIT, bottomY, totalH, 470f, 40f))
    }

    @Test
    fun `safe area shifts HUD and bottom deck inside cutouts on 16by9 while keeping 20by9 unshifted`() {
        val layout = PondSafeAreaLayout()

        // Case 1: 16:9 viewport (540 x 960 world, 1080 x 1920 px) with 72px (36u) top cutout & 64px (32u) bottom gesture bar
        layout.update(worldH = 960f, screenHeightPx = 1920, topInsetPx = 72, bottomInsetPx = 64)
        assertEquals(924f, layout.safeTopY, 0.01f)
        assertEquals(32f, layout.safeBottomY, 0.01f)
        assertTrue("Pause top (${layout.pauseY + PondUiControls.PAUSE.h}) must be <= safeTopY (924)", layout.pauseY + PondUiControls.PAUSE.h <= layout.safeTopY)
        assertTrue("Pause bottom (${layout.pauseY}) must not cover home bays (${PondLayout.HOME_BAYS_TOP})", layout.pauseY >= PondLayout.HOME_BAYS_TOP)
        assertTrue("Score row (${layout.scoreRowY}) must sit safely below cutout", layout.scoreRowY + 10f <= layout.safeTopY)
        assertTrue("Timer bar (${layout.timerBarY}) must stay above home bays", layout.timerBarY >= PondLayout.HOME_BAYS_TOP)
        assertTrue("Bottom deck (${layout.tapZoneBottomY}) must clear bottom gesture inset (32)", layout.tapZoneBottomY >= layout.safeBottomY)
        assertTrue("D-Pad UP top must stay below DECK_TOP", PondUiControls.DPAD_UP.top + layout.deckBottomShift <= PondLayout.DECK_TOP)
        assertTrue("Tap zone top must stay below DECK_TOP", layout.tapZoneBottomY + layout.tapZoneHeight <= PondLayout.DECK_TOP)

        // Case 2: Tall 20:9 Pixel_10 (540 x 1212 world, 1080 x 2424 px) with 120px (60u) cutout & 64px (32u) gesture bar
        layout.update(worldH = 1212f, screenHeightPx = 2424, topInsetPx = 120, bottomInsetPx = 64)
        assertEquals(PondLayout.HUD_TOP, layout.hudTopY, 0.01f)
        assertEquals(PondUiControls.PAUSE.y, layout.pauseY, 0.01f)
        assertEquals(0f, layout.deckBottomShift, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_BOTTOM_Y, layout.tapZoneBottomY, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_TOTAL_H, layout.tapZoneHeight, 0.01f)
    }

    @Test
    fun `appBuildInfo exposes single reduced motion provider`() {
        var flag = false
        val info = AppBuildInfo(
            versionName = "1.0.1",
            versionCode = 2L,
            systemReducedMotionProvider = { flag },
        )
        assertFalse(info.systemReducedMotionProvider())
        flag = true
        assertTrue(info.systemReducedMotionProvider())
    }

    @Test
    fun `settings touch preset label with leading gamepad icon never overlaps scheme value`() {
        val advances = loadFontXAdvances()
        val rowW = PondUiControls.SETTINGS_CONTROLS.w
        val leftOffset = 46f
        val rightMargin = 14f
        val labelWidth = measureWidth(advances, "TOUCH PRESET", 0.56f)
        for (scheme in ControlScheme.entries) {
            val valueWidth = measureWidth(advances, scheme.label, 0.52f)
            val gap = rowW - leftOffset - labelWidth - valueWidth - rightMargin
            assertTrue(
                "TOUCH PRESET overlaps '${scheme.label}' (gap=$gap)",
                gap >= 12f,
            )
        }
    }

    @Test
    fun `super hop count badge fits cleanly inside button pill width`() {
        val advances = loadFontXAdvances()
        val pillW = 42f
        for (charges in 0..9) {
            val textWidth = measureWidth(advances, "x$charges", 0.50f)
            assertTrue(
                "Badge 'x$charges' width ($textWidth) must leave horizontal padding in ${pillW}u pill",
                pillW - textWidth >= 16f,
            )
        }
    }
}
