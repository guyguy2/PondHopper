package com.happypuppy.pondhopper.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.pondhopper.sim.BiomeId
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.ui.GameUiPalette
import com.happypuppy.pondhopper.ui.GameUiPrimitives
import kotlin.math.max

/**
 * Draws the cover-aspect 16-bit biome backdrop and exact row-aligned
 * river/road/curb/bay visual framing with zero per-frame allocations.
 */
class BiomeBackdropRenderer(
    private val sprites: PondSprites,
) {
    private val riverWaterColor = Color(0.05f, 0.22f, 0.42f, 0.62f)
    private val roadSurfaceColor = Color(0.11f, 0.13f, 0.19f, 0.66f)
    private val curbColor = Color(0.19f, 0.27f, 0.34f, 0.72f)
    private val bayBankColor = Color(0.07f, 0.14f, 0.22f, 0.72f)
    private val laneDashColor = Color(0.92f, 0.94f, 0.98f, 0.26f)
    private val chevronColor = Color(0.45f, 0.85f, 0.98f, 0.18f)
    private val funnelGlowColor = Color(0.13f, 0.83f, 0.93f, 0.18f)
    private val deckBgColor = Color(0.043f, 0.063f, 0.125f, 0.94f)

    fun renderBackdrop(
        batch: SpriteBatch,
        biome: BiomeId,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val tex = sprites.backdropFor(biome)
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        val dx = leftX + (worldW - drawW) * 0.5f
        val dy = bottomY + (worldH - drawH) * 0.5f

        batch.setColor(0.90f, 0.90f, 0.94f, 1f)
        batch.draw(tex, dx, dy, drawW, drawH)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    fun renderLaneFraming(
        shapes: ShapeRenderer,
        biome: BiomeId,
        mode: GameMode,
        animTime: Float,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        reducedMotion: Boolean,
    ) {
        tintForBiome(biome)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Bottom thumb deck dark apron
        shapes.color = deckBgColor
        shapes.rect(leftX, bottomY, worldW, PondLayout.DECK_TOP - bottomY)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, PondLayout.DECK_TOP - 2f, worldW, 2f)

        // Start curb (Row 0) & Median curb (Row 6)
        shapes.color = curbColor
        shapes.rect(leftX, PondLayout.PLAYFIELD_BOTTOM, worldW, PondLayout.ROW_HEIGHT)
        shapes.rect(leftX, PondLayout.MEDIAN_BOTTOM, worldW, PondLayout.ROW_HEIGHT)

        // 5-lane highway surface (Rows 1..5)
        shapes.color = roadSurfaceColor
        shapes.rect(leftX, PondLayout.HIGHWAY_BOTTOM, worldW, PondLayout.HIGHWAY_TOP - PondLayout.HIGHWAY_BOTTOM)

        // 4 crisp dashed lane dividers aligned to exact simulation rows
        shapes.color = laneDashColor
        for (row in PondLayout.ROW_ROAD_FIRST until PondLayout.ROW_ROAD_LAST) {
            val y = PondLayout.HIGHWAY_BOTTOM + (row - PondLayout.ROW_ROAD_FIRST + 1) * PondLayout.ROW_HEIGHT - 1f
            var x = 14f
            while (x < 520f) {
                shapes.rect(x, y, 22f, 2.5f)
                x += 42f
            }
        }

        // River channel (Rows 7..11)
        shapes.color = riverWaterColor
        shapes.rect(leftX, PondLayout.RIVER_BOTTOM, worldW, PondLayout.RIVER_TOP - PondLayout.RIVER_BOTTOM)

        // Subtle scrolling river current chevrons/streaks
        val scroll = if (reducedMotion) 0f else (animTime * 28f) % 64f
        shapes.color = chevronColor
        for (row in PondLayout.ROW_RIVER_FIRST..PondLayout.ROW_RIVER_LAST) {
            val dir = if (row % 2 == 1) -1f else 1f
            val cy = PondLayout.rowCenterY(row)
            var x = -32f + dir * scroll
            while (x < 560f) {
                shapes.rect(x, cy - 1.5f, 18f, 3f)
                x += 64f
            }
        }

        // Home Bay bank (Row 12)
        shapes.color = bayBankColor
        shapes.rect(leftX, PondLayout.HOME_BAYS_BOTTOM, worldW, PondLayout.BAY_ROW_HEIGHT)

        // Subtle bay funnel guides in ARCADE 16-BIT mode
        if (mode == GameMode.ARCADE_16BIT) {
            shapes.color = funnelGlowColor
            for (i in 0 until PondLayout.BAY_COUNT) {
                val cx = PondLayout.BAY_CENTERS_X[i]
                shapes.rect(cx - 32f, PondLayout.HOME_BAYS_BOTTOM + 2f, 64f, 6f)
            }
        }

        shapes.end()
    }

    private fun tintForBiome(biome: BiomeId) {
        when (biome) {
            BiomeId.MEADOW -> riverWaterColor.set(0.05f, 0.24f, 0.45f, 0.56f)
            BiomeId.TWILIGHT -> riverWaterColor.set(0.11f, 0.13f, 0.38f, 0.60f)
            BiomeId.AUTUMN -> riverWaterColor.set(0.08f, 0.25f, 0.30f, 0.58f)
            BiomeId.NEON -> riverWaterColor.set(0.03f, 0.20f, 0.28f, 0.64f)
            BiomeId.BAYOU -> riverWaterColor.set(0.06f, 0.24f, 0.20f, 0.62f)
        }
    }
}
