package io.github.martinezanthony.qslider.utils

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.util.TypedValue

/*
 * general purpose extension functions used across the app.
 *  unit conversion, system brightness reading, and feedback position calculation
 */

fun Context.dpToPx(dp: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)

fun Context.dpToPxInt(dp: Float): Int = dpToPx(dp).toInt()

fun Context.getCurrentBrightness(): Int = try {
    Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
} catch (_: Exception) { 128 }

// Calculates the Y coordinate for the feedback overlay view based on the stored
// percentage and available screen height (excluding status bar and nav bar).
fun calculateFeedbackPositionY(context: Context, prefs: SharedPreferences, percent: Float): Int {
    val style = prefs.getString(PrefsKeys.FEEDBACK_STYLE, "circle") ?: "circle"
    val heightPixels = context.resources.displayMetrics.heightPixels
    val statusBar = prefs.getInt(PrefsKeys.STATUS_BAR_HEIGHT, 0)
    val navBar = prefs.getInt(PrefsKeys.NAV_HEIGHT, 0)
    val usable = heightPixels - statusBar - navBar
    val approxHeight = context.dpToPx(if (style == "circle") 62f else 60f)
    var targetFromTop = statusBar + (usable * (percent / 100f)) - (approxHeight / 2f)
    val minTopY = statusBar.toFloat()
    val maxTopY = heightPixels - navBar - approxHeight
    targetFromTop = targetFromTop.coerceIn(minTopY, maxTopY)
    return targetFromTop.toInt()
}