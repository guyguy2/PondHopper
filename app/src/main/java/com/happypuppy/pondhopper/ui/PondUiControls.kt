package com.happypuppy.pondhopper.ui

import com.happypuppy.pondhopper.sim.BiomeId
import com.happypuppy.pondhopper.sim.Direction
import com.happypuppy.pondhopper.sim.GameMode
import com.happypuppy.pondhopper.sim.PondLayout

/**
 * Pure-Kotlin registry of interactive UI controls, HUD layout specs, tap-zone hitboxes,
 * and safe-area layout computation for Pond Hopper (zero libGDX/Android imports).
 * Tracks unique ID, screen group, presentation tier, accessible contentDescription, and bounds.
 */
enum class PondControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
    TEXT_CTA,
}

data class PondUiControlSpec(
    val id: String,
    val group: String,
    val tier: PondControlTier,
    val contentDescription: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f
}

/**
 * Thread-safe zero-allocation carrier for Android WindowInsets pixel measurements
 * (display cutout + bottom mandatory system gesture bar).
 */
class SafeAreaInsetsState {
    @Volatile var topPx: Int = 0
    @Volatile var bottomPx: Int = 0
    @Volatile var leftPx: Int = 0
    @Volatile var rightPx: Int = 0

    fun set(top: Int, bottom: Int, left: Int, right: Int) {
        topPx = top.coerceAtLeast(0)
        bottomPx = bottom.coerceAtLeast(0)
        leftPx = left.coerceAtLeast(0)
        rightPx = right.coerceAtLeast(0)
    }
}

/**
 * Pure-Kotlin top HUD typography and placement specifications (540 x 960 Y-up world).
 */
object PondHudSpecs {
    const val SCORE_X = 16f
    const val SCORE_ROW_Y = 940f
    const val BEST_ROW_Y = 914f
    const val TIMER_BAR_Y = 870f
    const val TIMER_TEXT_Y = 877f

    const val SCORE_SCALE = 0.62f
    const val BEST_SCALE = 0.52f
    const val STAGE_SCALE = 0.48f
    const val STAGE_RIGHT_MARGIN = 10f

    fun stageRightX(pauseX: Float = PondUiControls.PAUSE.x): Float = pauseX - STAGE_RIGHT_MARGIN

    fun formatStageLabel(mode: GameMode, stage: Int, biome: BiomeId): String =
        if (mode == GameMode.ARCADE_16BIT) {
            "STG $stage - ${biome.title}"
        } else {
            "CLASSIC STG $stage"
        }
}

/**
 * Pure-Kotlin single source of truth for TAP_ZONES visual boxes and hit testing.
 */
object PondTapZoneLayout {
    const val LEFT_X = 24f
    const val SIDE_W = 112f
    const val GAP = 8f
    const val DEFAULT_BOTTOM_Y = 24f
    const val DEFAULT_TOTAL_H = 218f
    const val ARCADE_MAX_RIGHT = 420f
    const val CLASSIC_MAX_RIGHT = 516f

    fun maxRight(mode: GameMode): Float =
        if (mode == GameMode.ARCADE_16BIT) ARCADE_MAX_RIGHT else CLASSIC_MAX_RIGHT

    fun midX(): Float = LEFT_X + SIDE_W + GAP

    fun midWidth(mode: GameMode): Float = (maxRight(mode) - SIDE_W - GAP) - midX()

    fun rightX(mode: GameMode): Float = maxRight(mode) - SIDE_W

    fun halfHeight(totalHeight: Float): Float = (totalHeight - GAP) * 0.5f

    fun hitDirection(
        mode: GameMode,
        bottomY: Float,
        totalHeight: Float,
        wx: Float,
        wy: Float,
    ): Direction? {
        if (wy > PondLayout.DECK_TOP) {
            return Direction.UP
        }
        val topY = bottomY + totalHeight
        if (wy < bottomY || wy > topY) {
            return null
        }
        val maxR = maxRight(mode)
        val mX = midX()
        val rX = rightX(mode)
        val midRight = rX - GAP
        val halfH = halfHeight(totalHeight)

        return when {
            wx >= LEFT_X && wx <= LEFT_X + SIDE_W -> Direction.LEFT
            wx >= rX && wx <= maxR -> Direction.RIGHT
            wx >= mX && wx <= midRight -> when {
                wy >= bottomY + halfH + GAP -> Direction.UP
                wy <= bottomY + halfH -> Direction.DOWN
                else -> null
            }
            else -> null
        }
    }
}

/**
 * Reusable zero-GC safe-area placement calculator translating pixel insets to world-unit
 * HUD and bottom thumb-deck positions without shrinking or shifting tall 20:9 viewports.
 */
class PondSafeAreaLayout {
    var safeTopY: Float = PondLayout.HUD_TOP
        private set
    var safeBottomY: Float = PondLayout.DECK_BOTTOM
        private set
    var hudTopY: Float = PondLayout.HUD_TOP
        private set
    var pauseY: Float = PondUiControls.PAUSE.y
        private set
    var scoreRowY: Float = PondHudSpecs.SCORE_ROW_Y
        private set
    var bestRowY: Float = PondHudSpecs.BEST_ROW_Y
        private set
    var timerBarY: Float = PondHudSpecs.TIMER_BAR_Y
        private set
    var timerTextY: Float = PondHudSpecs.TIMER_TEXT_Y
        private set
    var deckBottomShift: Float = 0f
        private set
    var tapZoneBottomY: Float = PondTapZoneLayout.DEFAULT_BOTTOM_Y
        private set
    var tapZoneHeight: Float = PondTapZoneLayout.DEFAULT_TOTAL_H
        private set

    fun update(
        worldH: Float,
        screenHeightPx: Int,
        topInsetPx: Int,
        bottomInsetPx: Int,
    ) {
        val topY = PondLayout.WORLD_H * 0.5f + worldH * 0.5f
        val bottomY = PondLayout.WORLD_H * 0.5f - worldH * 0.5f
        val pxToWorld = if (screenHeightPx > 0) worldH / screenHeightPx.toFloat() else 0f
        val topInsetWorld = topInsetPx.coerceAtLeast(0) * pxToWorld
        val bottomInsetWorld = bottomInsetPx.coerceAtLeast(0) * pxToWorld

        safeTopY = topY - topInsetWorld
        safeBottomY = bottomY + bottomInsetWorld

        val minHudTop = PondLayout.HOME_BAYS_TOP + PondUiControls.PAUSE.h
        val effectiveHudTop = safeTopY.coerceIn(minHudTop, PondLayout.HUD_TOP)
        val topDrop = (PondLayout.HUD_TOP - effectiveHudTop).coerceAtLeast(0f)
        hudTopY = effectiveHudTop
        pauseY = (effectiveHudTop - PondUiControls.PAUSE.h - 2f).coerceAtLeast(PondLayout.HOME_BAYS_TOP)
        scoreRowY = PondHudSpecs.SCORE_ROW_Y - topDrop * 0.85f
        bestRowY = PondHudSpecs.BEST_ROW_Y - topDrop * 0.65f
        timerBarY = (PondHudSpecs.TIMER_BAR_Y - topDrop * 0.30f).coerceIn(PondLayout.HOME_BAYS_TOP + 2f, PondHudSpecs.TIMER_BAR_Y)
        timerTextY = timerBarY + 7f

        val targetDeckBottom = safeBottomY.coerceIn(PondTapZoneLayout.DEFAULT_BOTTOM_Y, 52f)
        deckBottomShift = targetDeckBottom - PondTapZoneLayout.DEFAULT_BOTTOM_Y
        tapZoneBottomY = targetDeckBottom
        tapZoneHeight = (PondLayout.DECK_TOP - 8f - targetDeckBottom)
            .coerceIn(136f, PondTapZoneLayout.DEFAULT_TOTAL_H)
    }
}

object PondUiControls {
    // 64u = 48.8dp on 411.4dp portrait phones (Pixel_10), meeting Material >= 48dp floor.
    const val MIN_TOUCH_SIZE = 64f
    const val MIN_GAP = 8f

    // HUD & bottom thumb deck
    val PAUSE = PondUiControlSpec("hud_pause", "hud", PondControlTier.ICON_ONLY, "Pause game", 468f, 894f, 64f, 64f)
    val SUPER_HOP = PondUiControlSpec("deck_super_hop", "deck", PondControlTier.ICON_AND_LABEL, "Super-Hop leap", 434f, 94f, 84f, 84f)
    val DPAD_UP = PondUiControlSpec("dpad_up", "dpad", PondControlTier.ICON_ONLY, "Hop up", 188f, 172f, 64f, 64f)
    val DPAD_DOWN = PondUiControlSpec("dpad_down", "dpad", PondControlTier.ICON_ONLY, "Hop down", 188f, 24f, 64f, 64f)
    val DPAD_LEFT = PondUiControlSpec("dpad_left", "dpad", PondControlTier.ICON_ONLY, "Hop left", 114f, 98f, 64f, 64f)
    val DPAD_RIGHT = PondUiControlSpec("dpad_right", "dpad", PondControlTier.ICON_ONLY, "Hop right", 262f, 98f, 64f, 64f)

    // Tap-zone deck (Arcade default geometry derived from PondTapZoneLayout)
    private val tapZoneHalfH = PondTapZoneLayout.halfHeight(PondTapZoneLayout.DEFAULT_TOTAL_H)
    private val tapZoneMidW = PondTapZoneLayout.midWidth(GameMode.ARCADE_16BIT)
    val TAP_ZONE_LEFT = PondUiControlSpec(
        "tap_zone_left",
        "tap_zones",
        PondControlTier.ICON_ONLY,
        "Hop left",
        PondTapZoneLayout.LEFT_X,
        PondTapZoneLayout.DEFAULT_BOTTOM_Y,
        PondTapZoneLayout.SIDE_W,
        PondTapZoneLayout.DEFAULT_TOTAL_H,
    )
    val TAP_ZONE_UP = PondUiControlSpec(
        "tap_zone_up",
        "tap_zones",
        PondControlTier.ICON_ONLY,
        "Hop up",
        PondTapZoneLayout.midX(),
        PondTapZoneLayout.DEFAULT_BOTTOM_Y + tapZoneHalfH + PondTapZoneLayout.GAP,
        tapZoneMidW,
        tapZoneHalfH,
    )
    val TAP_ZONE_DOWN = PondUiControlSpec(
        "tap_zone_down",
        "tap_zones",
        PondControlTier.ICON_ONLY,
        "Hop down",
        PondTapZoneLayout.midX(),
        PondTapZoneLayout.DEFAULT_BOTTOM_Y,
        tapZoneMidW,
        tapZoneHalfH,
    )
    val TAP_ZONE_RIGHT = PondUiControlSpec(
        "tap_zone_right",
        "tap_zones",
        PondControlTier.ICON_ONLY,
        "Hop right",
        PondTapZoneLayout.rightX(GameMode.ARCADE_16BIT),
        PondTapZoneLayout.DEFAULT_BOTTOM_Y,
        PondTapZoneLayout.SIDE_W,
        PondTapZoneLayout.DEFAULT_TOTAL_H,
    )

    // Title modal
    val TITLE_ARCADE = PondUiControlSpec("title_arcade", "title", PondControlTier.TEXT_CTA, "Play Arcade 16-Bit", 84f, 498f, 372f, 68f)
    val TITLE_CLASSIC = PondUiControlSpec("title_classic", "title", PondControlTier.TEXT_CTA, "Play Classic 1981", 84f, 418f, 372f, 68f)
    val TITLE_HOW_TO_PLAY = PondUiControlSpec("title_how_to_play", "title", PondControlTier.ICON_AND_LABEL, "How to play", 84f, 342f, 372f, 64f)
    val TITLE_SETTINGS = PondUiControlSpec("title_settings", "title", PondControlTier.ICON_AND_LABEL, "Settings", 84f, 266f, 180f, 64f)
    val TITLE_ABOUT = PondUiControlSpec("title_about", "title", PondControlTier.ICON_AND_LABEL, "About Frog Hopper", 276f, 266f, 180f, 64f)

    // How To Play modal
    val HOW_TO_PLAY_CLOSE = PondUiControlSpec("how_to_close", "how_to_play", PondControlTier.ICON_ONLY, "Close how to play", 416f, 696f, 64f, 64f)
    val HOW_TO_PLAY_GOT_IT = PondUiControlSpec("how_to_got_it", "how_to_play", PondControlTier.TEXT_CTA, "Got it", 120f, 204f, 300f, 64f)

    // Pause modal
    val PAUSE_RESUME = PondUiControlSpec("pause_resume", "pause", PondControlTier.TEXT_CTA, "Resume crossing", 100f, 528f, 340f, 64f)
    val PAUSE_RESTART = PondUiControlSpec("pause_restart", "pause", PondControlTier.ICON_AND_LABEL, "Restart crossing", 100f, 452f, 340f, 64f)
    val PAUSE_SETTINGS = PondUiControlSpec("pause_settings", "pause", PondControlTier.ICON_AND_LABEL, "Settings", 100f, 376f, 340f, 64f)
    val PAUSE_MAIN_MENU = PondUiControlSpec("pause_main_menu", "pause", PondControlTier.ICON_AND_LABEL, "Main menu", 100f, 300f, 340f, 64f)

    // Game over modal
    val GAME_OVER_PLAY_AGAIN = PondUiControlSpec("game_over_play_again", "game_over", PondControlTier.TEXT_CTA, "Play again", 100f, 316f, 340f, 64f)
    val GAME_OVER_MAIN_MENU = PondUiControlSpec("game_over_main_menu", "game_over", PondControlTier.ICON_AND_LABEL, "Main menu", 100f, 236f, 340f, 64f)

    // Settings modal
    val SETTINGS_CLOSE = PondUiControlSpec("settings_close", "settings", PondControlTier.ICON_ONLY, "Close settings", 416f, 800f, 64f, 64f)
    val SETTINGS_SOUND = PondUiControlSpec("settings_sound", "settings", PondControlTier.ICON_AND_LABEL, "Toggle sound effects", 80f, 702f, 380f, 64f)
    val SETTINGS_MUSIC = PondUiControlSpec("settings_music", "settings", PondControlTier.ICON_AND_LABEL, "Toggle music", 80f, 630f, 380f, 64f)
    val SETTINGS_HAPTICS = PondUiControlSpec("settings_haptics", "settings", PondControlTier.ICON_AND_LABEL, "Toggle haptics", 80f, 558f, 380f, 64f)
    val SETTINGS_CONTROLS = PondUiControlSpec("settings_controls", "settings", PondControlTier.ICON_AND_LABEL, "Cycle touch preset", 80f, 458f, 380f, 64f)
    val SETTINGS_REDUCED_MOTION = PondUiControlSpec("settings_reduced_motion", "settings", PondControlTier.ICON_AND_LABEL, "Toggle reduced motion", 80f, 386f, 380f, 64f)
    val SETTINGS_RESET = PondUiControlSpec("settings_reset", "settings", PondControlTier.TEXT_CTA, "Reset high scores", 80f, 286f, 380f, 64f)
    val SETTINGS_ABOUT = PondUiControlSpec("settings_about", "settings", PondControlTier.ICON_AND_LABEL, "About Frog Hopper", 80f, 214f, 380f, 64f)
    val SETTINGS_DONE = PondUiControlSpec("settings_done", "settings", PondControlTier.TEXT_CTA, "Done", 120f, 122f, 300f, 64f)

    // Reset confirmation modal
    val RESET_CANCEL = PondUiControlSpec("reset_cancel", "reset_confirm", PondControlTier.TEXT_CTA, "Cancel reset", 92f, 354f, 170f, 64f)
    val RESET_CONFIRM = PondUiControlSpec("reset_confirm", "reset_confirm", PondControlTier.TEXT_CTA, "Confirm reset", 278f, 354f, 170f, 64f)

    // About modal
    val ABOUT_CLOSE = PondUiControlSpec("about_close", "about", PondControlTier.ICON_ONLY, "Close about", 416f, 734f, 64f, 64f)
    val ABOUT_PRIVACY = PondUiControlSpec("about_privacy", "about", PondControlTier.TEXT_CTA, "Privacy policy", 90f, 384f, 360f, 64f)
    val ABOUT_RATE = PondUiControlSpec("about_rate", "about", PondControlTier.TEXT_CTA, "Rate on Google Play", 90f, 308f, 360f, 64f)
    val ABOUT_DONE = PondUiControlSpec("about_done", "about", PondControlTier.TEXT_CTA, "Close about dialog", 120f, 224f, 300f, 64f)

    val all: List<PondUiControlSpec> = listOf(
        PAUSE,
        SUPER_HOP,
        DPAD_UP,
        DPAD_DOWN,
        DPAD_LEFT,
        DPAD_RIGHT,
        TAP_ZONE_LEFT,
        TAP_ZONE_UP,
        TAP_ZONE_DOWN,
        TAP_ZONE_RIGHT,
        TITLE_ARCADE,
        TITLE_CLASSIC,
        TITLE_HOW_TO_PLAY,
        TITLE_SETTINGS,
        TITLE_ABOUT,
        HOW_TO_PLAY_CLOSE,
        HOW_TO_PLAY_GOT_IT,
        PAUSE_RESUME,
        PAUSE_RESTART,
        PAUSE_SETTINGS,
        PAUSE_MAIN_MENU,
        GAME_OVER_PLAY_AGAIN,
        GAME_OVER_MAIN_MENU,
        SETTINGS_CLOSE,
        SETTINGS_SOUND,
        SETTINGS_MUSIC,
        SETTINGS_HAPTICS,
        SETTINGS_CONTROLS,
        SETTINGS_REDUCED_MOTION,
        SETTINGS_RESET,
        SETTINGS_ABOUT,
        SETTINGS_DONE,
        RESET_CANCEL,
        RESET_CONFIRM,
        ABOUT_CLOSE,
        ABOUT_PRIVACY,
        ABOUT_RATE,
        ABOUT_DONE,
    )
}
