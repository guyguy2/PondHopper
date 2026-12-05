package com.happypuppy.pondhopper.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.pondhopper.sim.BiomeId
import com.happypuppy.pondhopper.sim.DiveState
import com.happypuppy.pondhopper.sim.EntityKind

/**
 * Centralized texture and bitmap font loader & disposer for Pond Hopper.
 */
class PondSprites : Disposable {

    private val textures: MutableList<Texture> = ArrayList(40)

    lateinit var bgMeadow: Texture private set
    lateinit var bgTwilight: Texture private set
    lateinit var bgAutumn: Texture private set
    lateinit var bgNeon: Texture private set
    lateinit var bgBayou: Texture private set

    lateinit var frogIdle: Texture private set
    lateinit var frogHop: Texture private set
    lateinit var frogSuperHop: Texture private set
    lateinit var frogHome: Texture private set
    lateinit var ladyFrog: Texture private set
    lateinit var fxFrogBonk: Texture private set

    lateinit var carYellow: Texture private set
    lateinit var carSedan: Texture private set
    lateinit var carRacer: Texture private set
    lateinit var truckBulldozer: Texture private set
    lateinit var truckSemi: Texture private set
    lateinit var carHoverNeon: Texture private set

    lateinit var logShort: Texture private set
    lateinit var logMedium: Texture private set
    lateinit var logLong: Texture private set
    lateinit var turtleSurface1: Texture private set
    lateinit var turtleSurface2: Texture private set
    lateinit var turtleHalf: Texture private set
    lateinit var alligatorClosed: Texture private set
    lateinit var alligatorOpen: Texture private set

    lateinit var bayCrocPeek: Texture private set
    lateinit var bayCrocOpen: Texture private set
    lateinit var snake1: Texture private set
    lateinit var snake2: Texture private set
    lateinit var otterSwim: Texture private set

    lateinit var bayLilypad: Texture private set
    lateinit var bayShrub: Texture private set
    lateinit var bonusFly: Texture private set
    lateinit var bonusDragonfly1: Texture private set
    lateinit var bonusDragonfly2: Texture private set
    lateinit var bonusClockBeetle: Texture private set
    lateinit var fxSplashRing: Texture private set

    lateinit var happyPuppyLogo: Texture private set
    lateinit var font: BitmapFont private set

    fun load() {
        bgMeadow = loadTex("sprites/bg_biome_meadow.png")
        bgTwilight = loadTex("sprites/bg_biome_twilight.png")
        bgAutumn = loadTex("sprites/bg_biome_autumn.png")
        bgNeon = loadTex("sprites/bg_biome_neon.png")
        bgBayou = loadTex("sprites/bg_biome_bayou.png")

        frogIdle = loadTex("sprites/frog_idle.png")
        frogHop = loadTex("sprites/frog_hop.png")
        frogSuperHop = loadTex("sprites/frog_superhop.png")
        frogHome = loadTex("sprites/frog_home.png")
        ladyFrog = loadTex("sprites/lady_frog.png")
        fxFrogBonk = loadTex("sprites/fx_frog_bonk.png")

        carYellow = loadTex("sprites/car_yellow.png")
        carSedan = loadTex("sprites/car_sedan.png")
        carRacer = loadTex("sprites/car_racer.png")
        truckBulldozer = loadTex("sprites/truck_bulldozer.png")
        truckSemi = loadTex("sprites/truck_semi.png")
        carHoverNeon = loadTex("sprites/car_hover_neon.png")

        logShort = loadTex("sprites/log_short.png")
        logMedium = loadTex("sprites/log_medium.png")
        logLong = loadTex("sprites/log_long.png")
        turtleSurface1 = loadTex("sprites/turtle_surface_1.png")
        turtleSurface2 = loadTex("sprites/turtle_surface_2.png")
        turtleHalf = loadTex("sprites/turtle_half.png")
        alligatorClosed = loadTex("sprites/alligator_closed.png")
        alligatorOpen = loadTex("sprites/alligator_open.png")

        bayCrocPeek = loadTex("sprites/bay_croc_peek.png")
        bayCrocOpen = loadTex("sprites/bay_croc_open.png")
        snake1 = loadTex("sprites/snake_1.png")
        snake2 = loadTex("sprites/snake_2.png")
        otterSwim = loadTex("sprites/otter_swim.png")

        bayLilypad = loadTex("sprites/bay_lilypad.png")
        bayShrub = loadTex("sprites/bay_shrub.png")
        bonusFly = loadTex("sprites/bonus_fly.png")
        bonusDragonfly1 = loadTex("sprites/bonus_dragonfly_1.png")
        bonusDragonfly2 = loadTex("sprites/bonus_dragonfly_2.png")
        bonusClockBeetle = loadTex("sprites/bonus_clock_beetle.png")
        fxSplashRing = loadTex("sprites/fx_splash_ring.png")

        happyPuppyLogo = loadTex("images/happy_puppy_logo.png")
        font = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
            region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        }
    }

    private fun loadTex(path: String): Texture {
        val t = Texture(Gdx.files.internal(path))
        t.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        textures.add(t)
        return t
    }

    fun backdropFor(biome: BiomeId): Texture = when (biome) {
        BiomeId.MEADOW -> bgMeadow
        BiomeId.TWILIGHT -> bgTwilight
        BiomeId.AUTUMN -> bgAutumn
        BiomeId.NEON -> bgNeon
        BiomeId.BAYOU -> bgBayou
    }

    fun entityTexture(
        kind: EntityKind,
        animPhase: Boolean,
        diveState: DiveState,
        jawOpen: Boolean,
    ): Texture = when (kind) {
        EntityKind.CAR_YELLOW -> carYellow
        EntityKind.CAR_SEDAN -> carSedan
        EntityKind.CAR_RACER -> carRacer
        EntityKind.TRUCK_BULLDOZER -> truckBulldozer
        EntityKind.TRUCK_SEMI -> truckSemi
        EntityKind.CAR_HOVER_NEON -> carHoverNeon
        EntityKind.LOG_SHORT -> logShort
        EntityKind.LOG_MEDIUM -> logMedium
        EntityKind.LOG_LONG -> logLong
        EntityKind.TURTLE_POD_3, EntityKind.TURTLE_POD_2 -> when (diveState) {
            DiveState.HALF_SUBMERGED -> turtleHalf
            DiveState.SURFACE, DiveState.WARN_BUBBLES, DiveState.UNDERWATER ->
                if (animPhase) turtleSurface1 else turtleSurface2
        }
        EntityKind.ALLIGATOR -> if (jawOpen) alligatorOpen else alligatorClosed
    }

    override fun dispose() {
        for (t in textures) {
            t.dispose()
        }
        textures.clear()
        if (::font.isInitialized) {
            font.dispose()
        }
    }
}
