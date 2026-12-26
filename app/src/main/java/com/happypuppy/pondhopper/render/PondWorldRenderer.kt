package com.happypuppy.pondhopper.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.pondhopper.sim.BayCrocState
import com.happypuppy.pondhopper.sim.DeathReason
import com.happypuppy.pondhopper.sim.Direction
import com.happypuppy.pondhopper.sim.DiveState
import com.happypuppy.pondhopper.sim.EntityKind
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.PondEngine
import com.happypuppy.pondhopper.sim.PondLayout
import com.happypuppy.pondhopper.sim.SimEvent
import com.happypuppy.pondhopper.ui.GameUiPalette
import com.happypuppy.pondhopper.ui.GameUiPrimitives
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-GC painter's-order renderer for Pond Hopper playfield, entities, and pooled FX.
 */
class PondWorldRenderer(
    private val sprites: PondSprites,
    private val backdropRenderer: BiomeBackdropRenderer,
) {
    private class Particle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var age = 0f
        var life = 0.5f
        var size = 4f
        var isRing = false
        val color = Color(1f, 1f, 1f, 1f)
    }

    private class FloatingPopup {
        var active = false
        var x = 0f
        var y = 0f
        var age = 0f
        var life = 0.9f
        var text = ""
        val color = Color(1f, 1f, 1f, 1f)
    }

    private val particles = Array(MAX_PARTICLES) { Particle() }
    private val popups = Array(MAX_POPUPS) { FloatingPopup() }
    private val layout = GlyphLayout()
    private val shadowColor = Color(0f, 0f, 0f, 0.35f)
    private val bubbleColor = Color(0.75f, 0.95f, 1f, 0.70f)
    private val superTrailColor = Color(0.13f, 0.83f, 0.93f, 0.45f)
    private val scratchColor = Color(1f, 1f, 1f, 1f)

    private var animTime = 0f
    private var superTrailCooldown = 0f

    fun stepFx(dt: Float, engine: PondEngine, reducedMotion: Boolean) {
        animTime += dt

        if (engine.frog.isHopping && engine.frog.isSuperHop && !reducedMotion) {
            superTrailCooldown -= dt
            if (superTrailCooldown <= 0f) {
                superTrailCooldown = 0.028f
                spawnRing(engine.frog.x, engine.frog.y, GameUiPalette.ACCENT_PRIMARY, 16f, 0.25f)
            }
        }

        for (p in particles) {
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.life) {
                p.active = false
            } else if (!p.isRing) {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy -= 140f * dt
            }
        }

        for (pop in popups) {
            if (!pop.active) continue
            pop.age += dt
            if (pop.age >= pop.life) {
                pop.active = false
            } else {
                pop.y += 28f * dt
            }
        }
    }

    fun onSimEvent(event: SimEvent, reducedMotion: Boolean) {
        when (event) {
            is SimEvent.Death -> {
                val isWater = event.reason == DeathReason.DROWNED || event.reason == DeathReason.OFF_SCREEN
                spawnPopup(event.x, event.y + 18f, event.reason.displayText, GameUiPalette.ACCENT_DANGER)
                if (!reducedMotion) {
                    if (isWater) {
                        spawnRing(event.x, event.y, GameUiPalette.ACCENT_PRIMARY, 28f, 0.55f)
                        spawnBurst(event.x, event.y, Color.CYAN, 10)
                    } else {
                        spawnBurst(event.x, event.y, GameUiPalette.ACCENT_WARN, 12)
                    }
                }
            }
            is SimEvent.BaySafe -> {
                spawnPopup(event.x, event.y + 14f, "+${event.points}", GameUiPalette.ACCENT_SUCCESS)
                if (!reducedMotion) {
                    spawnRing(event.x, event.y, GameUiPalette.ACCENT_SUCCESS, 26f, 0.45f)
                }
            }
            is SimEvent.DragonflyPickup -> {
                spawnPopup(event.x, event.y + 16f, "+300 SUPER!", GameUiPalette.ACCENT_PRIMARY)
                if (!reducedMotion) spawnBurst(event.x, event.y, GameUiPalette.ACCENT_PRIMARY, 10)
            }
            is SimEvent.ClockPickup -> {
                spawnPopup(event.x, event.y + 16f, "+8s +100", GameUiPalette.ACCENT_WARN)
                if (!reducedMotion) spawnBurst(event.x, event.y, GameUiPalette.ACCENT_WARN, 8)
            }
            is SimEvent.LadyPickup -> {
                spawnPopup(event.x, event.y + 16f, "LADY FROG!", GameUiPalette.ACCENT_WARN)
            }
            is SimEvent.ComboUp -> {
                if (event.multiplier >= 2) {
                    spawnPopup(270f, 560f, "COMBO x${event.multiplier}!", GameUiPalette.ACCENT_PRIMARY)
                }
            }
            is SimEvent.StageClear -> {
                if (!reducedMotion) {
                    spawnBurst(140f, 760f, GameUiPalette.ACCENT_SUCCESS, 14)
                    spawnBurst(270f, 790f, GameUiPalette.ACCENT_WARN, 14)
                    spawnBurst(400f, 760f, GameUiPalette.ACCENT_PRIMARY, 14)
                }
            }
            SimEvent.ExtraLife -> {
                spawnPopup(270f, 640f, "1UP EXTRA FROG!", GameUiPalette.ACCENT_SUCCESS)
            }
            else -> Unit
        }
    }

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        engine: PondEngine,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean,
    ) {
        val biome = engine.stageConfig.biome

        // 1. Backdrop pass (SpriteBatch)
        batch.begin()
        backdropRenderer.renderBackdrop(batch, biome, leftX, bottomY, worldW, worldH)
        batch.end()

        // 2. Lane framing, diving bubble telegraphs, & frog drop shadow (ShapeRenderer)
        backdropRenderer.renderLaneFraming(shapes, biome, engine.mode, animTime, leftX, bottomY, worldW, reducedMotion)
        renderTelegraphsAndShadow(shapes, engine, reducedMotion)

        // 3. Entity sprite pass (SpriteBatch)
        val animPhase = ((animTime * 4f).toInt() % 2) == 0
        batch.begin()
        drawHomeBays(batch, engine)
        drawLaneEntities(batch, engine, animPhase)
        drawHazardsAndBonuses(batch, engine, animPhase)
        drawPlayerFrog(batch, engine)
        batch.end()

        // 4. Vector FX pass (ShapeRenderer)
        renderParticles(shapes)

        // 5. Floating score/callout popups (SpriteBatch)
        renderPopups(batch)
    }

    private fun renderTelegraphsAndShadow(shapes: ShapeRenderer, engine: PondEngine, reducedMotion: Boolean) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Diving turtle bubble warning rings
        for (i in 0 until engine.laneEntities.size) {
            val e = engine.laneEntities[i]
            if (e.canDive && (e.diveState == DiveState.WARN_BUBBLES || e.diveState == DiveState.HALF_SUBMERGED || e.diveState == DiveState.UNDERWATER)) {
                val cy = PondLayout.rowCenterY(e.row)
                val pulse = if (reducedMotion) 1f else (0.75f + 0.25f * sin(animTime * 9f + e.id))
                bubbleColor.a = when (e.diveState) {
                    DiveState.WARN_BUBBLES -> 0.55f * pulse
                    DiveState.HALF_SUBMERGED -> 0.70f * pulse
                    DiveState.UNDERWATER -> 0.22f
                    DiveState.SURFACE -> 0f
                }
                shapes.color = bubbleColor
                val count = if (e.kind == EntityKind.TURTLE_POD_3) 3 else 2
                val step = if (count == 3) 36f else 38f
                val startX = e.x - ((count - 1) * step * 0.5f)
                for (k in 0 until count) {
                    val bx = startX + k * step
                    shapes.circle(bx - 8f, cy + 8f, 4f * pulse, 10)
                    shapes.circle(bx + 10f, cy - 6f, 3.2f * pulse, 10)
                }
            }
        }

        // Frog ground shadow when alive
        if (engine.frog.alive) {
            val hopArc = if (engine.frog.isHopping) sin(engine.frog.hopProgress * PI.toFloat()) else 0f
            val r = 14f * (1f - hopArc * 0.22f)
            shapes.color = shadowColor
            shapes.ellipse(engine.frog.x - r, engine.frog.y - r * 0.7f - 4f, r * 2f, r * 1.4f, 16)
        }

        shapes.end()
    }

    private fun drawHomeBays(batch: SpriteBatch, engine: PondEngine) {
        val rowY = PondLayout.rowCenterY(PondLayout.ROW_HOME_BAYS)
        // Shrub dividers at left/right edges and between the 5 bays
        for (i in SHRUB_XS.indices) {
            drawCentered(batch, sprites.bayShrub, SHRUB_XS[i], rowY, 46f, 46f)
        }

        for (i in 0 until engine.bays.size) {
            val bay = engine.bays[i]
            drawCentered(batch, sprites.bayLilypad, bay.centerX, rowY, 52f, 52f)
            if (bay.occupied) {
                drawCentered(batch, sprites.frogHome, bay.centerX, rowY, 36f, 36f)
            } else {
                when (bay.crocState) {
                    BayCrocState.PEEK_SAFE -> drawCentered(batch, sprites.bayCrocPeek, bay.centerX, rowY + 4f, 28f, 40f)
                    BayCrocState.SNAP_OPEN -> drawCentered(batch, sprites.bayCrocOpen, bay.centerX, rowY, 36f, 46f)
                    BayCrocState.HIDDEN -> Unit
                }
                if (bay.hasFly) {
                    val bob = sin(animTime * 10f) * 2f
                    drawCentered(batch, sprites.bonusFly, bay.centerX, rowY + bob, 30f, 30f)
                }
            }
        }
    }

    private fun drawLaneEntities(batch: SpriteBatch, engine: PondEngine, animPhase: Boolean) {
        for (i in 0 until engine.laneEntities.size) {
            val e = engine.laneEntities[i]
            val cy = PondLayout.rowCenterY(e.row)
            val flipX = e.speed < 0f

            if (e.kind == EntityKind.TURTLE_POD_3 || e.kind == EntityKind.TURTLE_POD_2) {
                if (e.diveState == DiveState.UNDERWATER) continue
                val tex = sprites.entityTexture(e.kind, animPhase, e.diveState, false)
                val alpha = if (e.diveState == DiveState.HALF_SUBMERGED) 0.72f else 1f
                batch.setColor(1f, 1f, 1f, alpha)
                val count = if (e.kind == EntityKind.TURTLE_POD_3) 3 else 2
                val step = if (count == 3) 36f else 38f
                val startX = e.x - ((count - 1) * step * 0.5f)
                for (k in 0 until count) {
                    drawSpriteFlipped(batch, tex, startX + k * step, cy, 36f, 34f, flipX)
                }
                batch.setColor(1f, 1f, 1f, 1f)
            } else {
                val tex = sprites.entityTexture(e.kind, animPhase, e.diveState, e.jawOpen)
                val drawH = tex.height.toFloat().coerceAtMost(38f)
                drawSpriteFlipped(batch, tex, e.x, cy, e.width, drawH, flipX)
            }
        }
    }

    private fun drawHazardsAndBonuses(batch: SpriteBatch, engine: PondEngine, animPhase: Boolean) {
        if (engine.medianSnake.active) {
            val tex = if (animPhase) sprites.snake1 else sprites.snake2
            drawSpriteFlipped(batch, tex, engine.medianSnake.x, PondLayout.rowCenterY(engine.medianSnake.row), 52f, 28f, engine.medianSnake.dir < 0f)
        }
        if (engine.logSnake.active) {
            val tex = if (animPhase) sprites.snake1 else sprites.snake2
            drawSpriteFlipped(batch, tex, engine.logSnake.x, PondLayout.rowCenterY(engine.logSnake.row), 48f, 26f, engine.logSnake.dir < 0f)
        }
        if (engine.otter.active) {
            drawSpriteFlipped(batch, sprites.otterSwim, engine.otter.x, PondLayout.rowCenterY(engine.otter.row), 42f, 22f, engine.otter.speed < 0f)
        }
        if (engine.ladyFrog.active) {
            drawCentered(batch, sprites.ladyFrog, engine.ladyFrog.x, PondLayout.rowCenterY(engine.ladyFrog.row) + 2f, 30f, 30f)
        }
        if (engine.clockBeetle.active) {
            val pulse = 1f + 0.08f * sin(animTime * 6f)
            drawCentered(batch, sprites.bonusClockBeetle, engine.clockBeetle.x, PondLayout.rowCenterY(PondLayout.ROW_MEDIAN), 32f * pulse, 32f * pulse)
        }
        if (engine.dragonfly.active) {
            val tex = if (animPhase) sprites.bonusDragonfly1 else sprites.bonusDragonfly2
            val bob = sin(engine.dragonfly.bobTimer * 8f) * 3f
            drawCentered(batch, tex, engine.dragonfly.x, PondLayout.rowCenterY(engine.dragonfly.row) + bob, 36f, 34f)
        }
    }

    private fun drawPlayerFrog(batch: SpriteBatch, engine: PondEngine) {
        val frog = engine.frog
        if (!frog.alive) {
            val isWater = frog.deathReason == DeathReason.DROWNED || frog.deathReason == DeathReason.OFF_SCREEN
            if (isWater) {
                val p = (1f - frog.deathTimer / PondEngine.DEATH_FREEZE_DURATION).coerceIn(0f, 1f)
                val size = 34f + p * 26f
                batch.setColor(1f, 1f, 1f, 1f - p * 0.5f)
                drawCentered(batch, sprites.fxSplashRing, frog.x, frog.y, size, size)
                batch.setColor(1f, 1f, 1f, 1f)
            } else {
                drawCentered(batch, sprites.fxFrogBonk, frog.x, frog.y, 44f, 42f)
            }
            return
        }

        val tex = when {
            frog.isHopping && frog.isSuperHop -> sprites.frogSuperHop
            frog.isHopping -> sprites.frogHop
            else -> sprites.frogIdle
        }
        val arc = if (frog.isHopping) sin(frog.hopProgress * PI.toFloat()) else 0f
        val scale = if (frog.isSuperHop) 1f + 0.48f * arc else 1f + 0.32f * arc
        val rotDeg = when (frog.facing) {
            Direction.UP -> 0f
            Direction.DOWN -> 180f
            Direction.LEFT -> 90f
            Direction.RIGHT -> -90f
        }
        val baseW = tex.width.toFloat().coerceIn(28f, 40f)
        val baseH = tex.height.toFloat().coerceIn(32f, 44f)
        val w = baseW * scale
        val h = baseH * scale
        val drawY = frog.y + arc * (if (frog.isSuperHop) 16f else 8f)

        batch.draw(
            tex,
            frog.x - w * 0.5f,
            drawY - h * 0.5f,
            w * 0.5f,
            h * 0.5f,
            w,
            h,
            1f,
            1f,
            rotDeg,
            0,
            0,
            tex.width,
            tex.height,
            false,
            false,
        )

        if (frog.hasLadyFrog) {
            drawCentered(batch, sprites.ladyFrog, frog.x + 8f * scale, drawY - 4f, 22f * scale, 22f * scale)
        }
    }

    private fun renderParticles(shapes: ShapeRenderer) {
        var any = false
        for (p in particles) {
            if (p.active) {
                any = true
                break
            }
        }
        if (!any) return

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (p in particles) {
            if (!p.active) continue
            val t = (p.age / p.life).coerceIn(0f, 1f)
            scratchColor.set(p.color)
            scratchColor.a = p.color.a * (1f - t)
            shapes.color = scratchColor
            if (p.isRing) {
                val radius = p.size * (0.4f + 0.9f * t)
                shapes.circle(p.x, p.y, radius, 16)
            } else {
                shapes.rect(p.x - p.size * 0.5f, p.y - p.size * 0.5f, p.size, p.size)
            }
        }
        shapes.end()
    }

    private fun renderPopups(batch: SpriteBatch) {
        var any = false
        for (pop in popups) {
            if (pop.active) {
                any = true
                break
            }
        }
        if (!any) return

        batch.begin()
        for (pop in popups) {
            if (!pop.active) continue
            val t = (pop.age / pop.life).coerceIn(0f, 1f)
            scratchColor.set(pop.color)
            scratchColor.a = (1f - t).coerceIn(0f, 1f)
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = sprites.font,
                layout = layout,
                text = pop.text,
                centerX = pop.x,
                centerY = pop.y,
                scale = 0.72f,
                color = scratchColor,
            )
        }
        batch.end()
    }

    private fun drawCentered(batch: SpriteBatch, tex: Texture, cx: Float, cy: Float, w: Float, h: Float) {
        batch.draw(tex, cx - w * 0.5f, cy - h * 0.5f, w, h)
    }

    private fun drawSpriteFlipped(
        batch: SpriteBatch,
        tex: Texture,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        flipX: Boolean,
    ) {
        batch.draw(
            tex,
            cx - w * 0.5f,
            cy - h * 0.5f,
            w,
            h,
            0,
            0,
            tex.width,
            tex.height,
            flipX,
            false,
        )
    }

    private fun spawnRing(x: Float, y: Float, color: Color, size: Float, life: Float) {
        val p = allocParticle() ?: return
        p.active = true
        p.x = x
        p.y = y
        p.vx = 0f
        p.vy = 0f
        p.age = 0f
        p.life = life
        p.size = size
        p.isRing = true
        p.color.set(color)
        p.color.a = 0.55f
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
        for (i in 0 until count) {
            val p = allocParticle() ?: return
            val angle = (i.toFloat() / count.toFloat()) * (2f * PI.toFloat())
            val speed = 65f + (i % 3) * 35f
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed + 40f
            p.age = 0f
            p.life = 0.52f
            p.size = 6f
            p.isRing = false
            p.color.set(color)
            p.color.a = 0.95f
        }
    }

    private fun allocParticle(): Particle? {
        for (p in particles) {
            if (!p.active) return p
        }
        return null
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Color) {
        for (pop in popups) {
            if (!pop.active) {
                pop.active = true
                pop.x = x.coerceIn(72f, PondLayout.WORLD_W - 72f)
                pop.y = y
                pop.age = 0f
                pop.life = 0.95f
                pop.text = text
                pop.color.set(color)
                return
            }
        }
    }

    companion object {
        private const val MAX_PARTICLES = 96
        private const val MAX_POPUPS = 16
        private val SHRUB_XS = floatArrayOf(12f, 114f, 218f, 322f, 426f, 528f)
    }
}
