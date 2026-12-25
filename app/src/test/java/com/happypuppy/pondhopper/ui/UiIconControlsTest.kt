package com.happypuppy.pondhopper.ui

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
}
