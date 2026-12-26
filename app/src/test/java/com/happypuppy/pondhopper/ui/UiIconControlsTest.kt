package com.happypuppy.pondhopper.ui

import com.happypuppy.pondhopper.sim.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

class UiIconControlsTest {
    @Test
    fun allControlsHaveUniqueIdsAndAccessibleDescriptions() {
        val ids = HashSet<String>()
        for (c in PondUiControls.all) {
            assertTrue("Duplicate control id: ${c.id}", ids.add(c.id))
            assertTrue("Blank contentDescription for ${c.id}", c.contentDescription.isNotBlank())
            assertTrue("Control ${c.id} width ${c.w} < ${PondUiControls.MIN_TOUCH_SIZE}", c.w >= PondUiControls.MIN_TOUCH_SIZE)
            assertTrue("Control ${c.id} height ${c.h} < ${PondUiControls.MIN_TOUCH_SIZE}", c.h >= PondUiControls.MIN_TOUCH_SIZE)
        }
    }

    @Test
    fun sameGroupControlsDoNotOverlapAndKeepMinimumGap() {
        val grouped = PondUiControls.all.groupBy { it.group }
        for ((group, controls) in grouped) {
            for (i in controls.indices) {
                for (j in i + 1 until controls.size) {
                    val a = controls[i]
                    val b = controls[j]
                    val overlaps = a.x < b.right && a.right > b.x && a.y < b.top && a.top > b.y
                    assertFalse("Group '$group': ${a.id} overlaps ${b.id}", overlaps)

                    val dx = max(0f, max(a.x - b.right, b.x - a.right))
                    val dy = max(0f, max(a.y - b.top, b.y - a.top))
                    val sep = max(dx, dy)
                    assertTrue(
                        "Group '$group': ${a.id} and ${b.id} gap $sep < ${PondUiControls.MIN_GAP}",
                        sep >= PondUiControls.MIN_GAP,
                    )
                }
            }
        }
    }

    @Test
    fun modalCloseButtonsKeepSymmetricTitleClearance() {
        val cardCenterX = 270f
        val closeButtons = listOf(
            PondUiControls.HOW_TO_PLAY_CLOSE,
            PondUiControls.SETTINGS_CLOSE,
            PondUiControls.ABOUT_CLOSE,
        )
        for (close in closeButtons) {
            val rightClearance = close.x - cardCenterX
            assertTrue("${close.id} must sit right of card center with room for title", rightClearance >= 140f)
        }
    }

    @Test
    fun dpadKeysAreCenteredAroundOriginAndDistinct() {
        val up = PondUiControls.DPAD_UP
        val down = PondUiControls.DPAD_DOWN
        val left = PondUiControls.DPAD_LEFT
        val right = PondUiControls.DPAD_RIGHT
        assertTrue(up.centerY > left.centerY)
        assertTrue(down.centerY < left.centerY)
        assertTrue(left.centerX < up.centerX)
        assertTrue(right.centerX > up.centerX)
    }

    @Test
    fun pureControlRegistryHasZeroFrameworkImports() {
        val candidates = listOf(
            java.io.File("src/main/java/com/happypuppy/pondhopper/ui/PondUiControls.kt"),
            java.io.File("app/src/main/java/com/happypuppy/pondhopper/ui/PondUiControls.kt"),
        )
        val src = (candidates.firstOrNull { it.exists() } ?: error("PondUiControls.kt not found")).readText()
        assertFalse(src.contains("import com.badlogic.gdx."))
        assertFalse(src.contains("import android."))
    }

    @Test
    fun tapZonesAreIconOnlyAndMatchLayoutWithSuperHopClearance() {
        val left = PondUiControls.TAP_ZONE_LEFT
        val up = PondUiControls.TAP_ZONE_UP
        val down = PondUiControls.TAP_ZONE_DOWN
        val right = PondUiControls.TAP_ZONE_RIGHT
        val allTapZones = listOf(left, up, down, right)

        for (zone in allTapZones) {
            assertEquals("${zone.id} must be ICON_ONLY", PondControlTier.ICON_ONLY, zone.tier)
            assertTrue("${zone.id} must be in PondUiControls.all", PondUiControls.all.contains(zone))
        }

        val halfH = PondTapZoneLayout.halfHeight(PondTapZoneLayout.DEFAULT_TOTAL_H)
        assertEquals(PondTapZoneLayout.LEFT_X, left.x, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_BOTTOM_Y, left.y, 0.01f)
        assertEquals(PondTapZoneLayout.SIDE_W, left.w, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_TOTAL_H, left.h, 0.01f)
        assertEquals(PondTapZoneLayout.midX(), up.x, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_BOTTOM_Y + halfH + PondTapZoneLayout.GAP, up.y, 0.01f)
        assertEquals(PondTapZoneLayout.midWidth(GameMode.ARCADE_16BIT), up.w, 0.01f)
        assertEquals(halfH, up.h, 0.01f)
        assertEquals(PondTapZoneLayout.midX(), down.x, 0.01f)
        assertEquals(PondTapZoneLayout.DEFAULT_BOTTOM_Y, down.y, 0.01f)
        assertEquals(PondTapZoneLayout.rightX(GameMode.ARCADE_16BIT), right.x, 0.01f)
        assertEquals(PondTapZoneLayout.SIDE_W, right.w, 0.01f)

        assertTrue(up.centerY > down.centerY)
        assertTrue(left.centerX < up.centerX)
        assertTrue(right.centerX > up.centerX)
        assertTrue(
            "TAP_ZONE_RIGHT (${right.right}) must leave >= ${PondUiControls.MIN_GAP}u gap before SUPER_HOP (${PondUiControls.SUPER_HOP.x})",
            PondUiControls.SUPER_HOP.x - right.right >= PondUiControls.MIN_GAP,
        )
    }

    @Test
    fun superHopAndSettingsControlsAreIconBased() {
        assertEquals(PondControlTier.ICON_AND_LABEL, PondUiControls.SUPER_HOP.tier)
        assertEquals(PondControlTier.ICON_AND_LABEL, PondUiControls.SETTINGS_CONTROLS.tier)
    }

    @Test
    fun hudUsesIconsForTapZonesSuperHopAndSettingsControls() {
        val candidates = listOf(
            java.io.File("src/main/java/com/happypuppy/pondhopper/ui/PondHudAndModals.kt"),
            java.io.File("app/src/main/java/com/happypuppy/pondhopper/ui/PondHudAndModals.kt"),
        )
        val src = (candidates.firstOrNull { it.exists() } ?: error("PondHudAndModals.kt not found")).readText()

        assertTrue(src.contains("PondUiIcons.drawArrowLeftIcon"))
        assertTrue(src.contains("PondUiIcons.drawArrowUpIcon"))
        assertTrue(src.contains("PondUiIcons.drawArrowDownIcon"))
        assertTrue(src.contains("PondUiIcons.drawArrowRightIcon"))
        assertTrue(src.contains("PondUiIcons.drawLightningIcon"))
        assertTrue(src.contains("PondUiIcons.drawGamepadIcon"))

        assertFalse("TAP_ZONES must not render plain-text LEFT label", src.contains("\"LEFT\""))
        assertFalse("TAP_ZONES must not render plain-text UP label", src.contains("\"UP\""))
        assertFalse("TAP_ZONES must not render plain-text DOWN label", src.contains("\"DOWN\""))
        assertFalse("TAP_ZONES must not render plain-text RIGHT label", src.contains("\"RIGHT\""))
        assertFalse("SUPER_HOP must not render plain-text SUPER label", src.contains("\"SUPER\""))
    }
}
