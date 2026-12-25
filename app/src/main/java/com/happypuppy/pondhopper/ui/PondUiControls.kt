package com.happypuppy.pondhopper.ui

/**
 * Pure-Kotlin registry of icon-based UI controls for Pond Hopper (zero libGDX/Android imports).
 * Tracks unique ID, screen group, presentation tier, accessible contentDescription, and bounds.
 */
enum class PondControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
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

object PondUiControls {
    const val MIN_TOUCH_SIZE = 48f
    const val MIN_GAP = 8f

    // HUD & bottom thumb deck
    val PAUSE = PondUiControlSpec("hud_pause", "hud", PondControlTier.ICON_ONLY, "Pause game", 476f, 902f, 52f, 52f)
    val SUPER_HOP = PondUiControlSpec("deck_super_hop", "deck", PondControlTier.ICON_AND_LABEL, "Super-Hop leap", 434f, 94f, 84f, 84f)
    val DPAD_UP = PondUiControlSpec("dpad_up", "dpad", PondControlTier.ICON_ONLY, "Hop up", 188f, 172f, 64f, 64f)
    val DPAD_DOWN = PondUiControlSpec("dpad_down", "dpad", PondControlTier.ICON_ONLY, "Hop down", 188f, 24f, 64f, 64f)
    val DPAD_LEFT = PondUiControlSpec("dpad_left", "dpad", PondControlTier.ICON_ONLY, "Hop left", 114f, 98f, 64f, 64f)
    val DPAD_RIGHT = PondUiControlSpec("dpad_right", "dpad", PondControlTier.ICON_ONLY, "Hop right", 262f, 98f, 64f, 64f)

    // Title modal
    val TITLE_HOW_TO_PLAY = PondUiControlSpec("title_how_to_play", "title", PondControlTier.ICON_AND_LABEL, "How to play", 84f, 314f, 372f, 52f)
    val TITLE_SETTINGS = PondUiControlSpec("title_settings", "title", PondControlTier.ICON_AND_LABEL, "Settings", 84f, 246f, 180f, 52f)
    val TITLE_ABOUT = PondUiControlSpec("title_about", "title", PondControlTier.ICON_AND_LABEL, "About Frog Hopper", 276f, 246f, 180f, 52f)

    // Pause modal
    val PAUSE_RESTART = PondUiControlSpec("pause_restart", "pause", PondControlTier.ICON_AND_LABEL, "Restart crossing", 100f, 448f, 340f, 56f)
    val PAUSE_SETTINGS = PondUiControlSpec("pause_settings", "pause", PondControlTier.ICON_AND_LABEL, "Settings", 100f, 376f, 340f, 56f)
    val PAUSE_MAIN_MENU = PondUiControlSpec("pause_main_menu", "pause", PondControlTier.ICON_AND_LABEL, "Main menu", 100f, 304f, 340f, 56f)

    // Game over modal
    val GAME_OVER_MAIN_MENU = PondUiControlSpec("game_over_main_menu", "game_over", PondControlTier.ICON_AND_LABEL, "Main menu", 100f, 246f, 340f, 54f)

    // Dismissible modal close buttons (top-right inside each card)
    val HOW_TO_PLAY_CLOSE = PondUiControlSpec("how_to_close", "how_to_play", PondControlTier.ICON_ONLY, "Close how to play", 420f, 700f, 48f, 48f)
    val SETTINGS_CLOSE = PondUiControlSpec("settings_close", "settings", PondControlTier.ICON_ONLY, "Close settings", 420f, 776f, 48f, 48f)
    val ABOUT_CLOSE = PondUiControlSpec("about_close", "about", PondControlTier.ICON_ONLY, "Close about", 420f, 720f, 48f, 48f)

    // Settings rows
    val SETTINGS_SOUND = PondUiControlSpec("settings_sound", "settings", PondControlTier.ICON_AND_LABEL, "Toggle sound effects", 86f, 698f, 368f, 48f)
    val SETTINGS_MUSIC = PondUiControlSpec("settings_music", "settings", PondControlTier.ICON_AND_LABEL, "Toggle music", 86f, 642f, 368f, 48f)
    val SETTINGS_HAPTICS = PondUiControlSpec("settings_haptics", "settings", PondControlTier.ICON_AND_LABEL, "Toggle haptics", 86f, 586f, 368f, 48f)
    val SETTINGS_REDUCED_MOTION = PondUiControlSpec("settings_reduced_motion", "settings", PondControlTier.ICON_AND_LABEL, "Toggle reduced motion", 86f, 432f, 368f, 48f)
    val SETTINGS_ABOUT = PondUiControlSpec("settings_about", "settings", PondControlTier.ICON_AND_LABEL, "About Frog Hopper", 86f, 278f, 368f, 48f)

    val all: List<PondUiControlSpec> = listOf(
        PAUSE,
        SUPER_HOP,
        DPAD_UP,
        DPAD_DOWN,
        DPAD_LEFT,
        DPAD_RIGHT,
        TITLE_HOW_TO_PLAY,
        TITLE_SETTINGS,
        TITLE_ABOUT,
        PAUSE_RESTART,
        PAUSE_SETTINGS,
        PAUSE_MAIN_MENU,
        GAME_OVER_MAIN_MENU,
        HOW_TO_PLAY_CLOSE,
        SETTINGS_CLOSE,
        ABOUT_CLOSE,
        SETTINGS_SOUND,
        SETTINGS_MUSIC,
        SETTINGS_HAPTICS,
        SETTINGS_REDUCED_MOTION,
        SETTINGS_ABOUT,
    )
}
