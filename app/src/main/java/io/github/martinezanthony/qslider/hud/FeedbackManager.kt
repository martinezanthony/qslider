package io.github.martinezanthony.qslider.hud

import android.content.Context
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import io.github.martinezanthony.qslider.R
import io.github.martinezanthony.qslider.utils.PrefsKeys
import io.github.martinezanthony.qslider.utils.calculateFeedbackPositionY
import io.github.martinezanthony.qslider.utils.dpToPx
import io.github.martinezanthony.qslider.utils.dpToPxInt

/*
 * Manages the overlay feedback view displayed when the user adjusts brightness or volume.
 * Handles creation, updates, repositioning, and removal of the view from the window.
 */
class FeedbackManager(
    private val context: Context,
    private val windowManager: WindowManager,
    private val prefs: SharedPreferences
) {

    // when true, the feedback view persists on screen. Used during position adjustment mode
    var isPositioningMode: Boolean = false

    private var feedbackView: View? = null

    fun show(value: Int, isBrightness: Boolean) {
        try {
            val view = feedbackView ?: createFeedbackView()
            val style = prefs.getString(PrefsKeys.FEEDBACK_STYLE, "circle") ?: "circle"
            when (style) {
                "circle" -> {
                    val max = getMaxValue(isBrightness)
                    (view as CircleFeedbackView).updateProgress(value, max)
                }
                else -> {
                    val label = if (isBrightness)
                        context.getString(R.string.feedback_brightness)
                    else
                        context.getString(R.string.feedback_volume)
                    (view as TextView).text = "$label: $value"
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // removes the feedback view only if not in positioning mode
    fun hideIfNotPositioning() {
        if (!isPositioningMode) remove()
    }

    fun remove() {
        try {
            feedbackView?.let { windowManager.removeViewImmediate(it) }
        } catch (_: Exception) {}
        feedbackView = null
    }

    fun updatePosition(y: Int) {
        val view = feedbackView ?: return
        try {
            val params = view.layoutParams as WindowManager.LayoutParams
            params.y = y
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createFeedbackView(): View {
        val style = prefs.getString(PrefsKeys.FEEDBACK_STYLE, "circle") ?: "circle"
        val params = buildWindowParams()

        val view = when (style) {
            "circle" -> {
                params.width = context.dpToPxInt(62f)
                params.height = context.dpToPxInt(62f)
                CircleFeedbackView(context)
            }
            else -> {
                params.width = WindowManager.LayoutParams.WRAP_CONTENT
                params.height = WindowManager.LayoutParams.WRAP_CONTENT
                buildRectView()
            }
        }

        windowManager.addView(view, params)
        feedbackView = view
        return view
    }

    private fun buildWindowParams(): WindowManager.LayoutParams {
        val percent = prefs.getFloat(PrefsKeys.FEEDBACK_POSITION_PCT, 50f)
        val y = calculateFeedbackPositionY(context, prefs, percent)
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        @Suppress("DEPRECATION")
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            0, 0,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            x = 0
            this.y = y
        }
    }

    private fun buildRectView(): TextView {
        val bg = GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.hud_background))
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpToPx(8f)
        }
        return TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.white))
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(
                context.dpToPxInt(8f), context.dpToPxInt(4f),
                context.dpToPxInt(8f), context.dpToPxInt(4f)
            )
            isSingleLine = true
            background = bg
        }
    }

    private fun getMaxValue(isBrightness: Boolean): Int {
        return if (isBrightness) {
            prefs.getInt(PrefsKeys.BRIGHTNESS_MAX, 255)
        } else {
            (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        }
    }
}