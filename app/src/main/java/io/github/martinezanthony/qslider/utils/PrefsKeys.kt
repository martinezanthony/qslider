package io.github.martinezanthony.qslider.utils

/**
 * all SharedPreferences keys used across the app
 */
object PrefsKeys {

    /** name of the SharedPreferences file. */
    const val FILE = "qslider_prefs"

    // service state
    const val SLIDER_ENABLED          = "slider_enabled"

    // bar configuration
    const val LEFT_BAR_ENABLED        = "left_bar_enabled"
    const val RIGHT_BAR_ENABLED       = "right_bar_enabled"
    const val LEFT_BAR_MODE           = "left_bar_mode"
    const val RIGHT_BAR_MODE          = "right_bar_mode"
    const val DOUBLE_WIDTH            = "double_width"
    const val EXPONENTIAL_BRIGHTNESS  = "exponential_brightness"

    // HUD / feedback
    const val SHOW_VOLUME_HUD         = "show_volume_hud"
    const val SHOW_BRIGHTNESS_HUD     = "show_brightness_hud"
    const val SHOW_VOLUME_UI          = "show_volume_ui"
    const val FEEDBACK_STYLE          = "feedback_style"
    const val FEEDBACK_POSITION_PCT   = "feedback_position_percent"

    // brightness
    const val BRIGHTNESS_MAX          = "brightness_max"

    // system metrics (written once from WindowInsets)
    const val STATUS_BAR_HEIGHT       = "status_bar_height"
    const val NAV_HEIGHT              = "nav_height"
}