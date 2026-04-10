package io.github.martinezanthony.qslider.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import io.github.martinezanthony.qslider.R
import io.github.martinezanthony.qslider.hud.FeedbackManager
import io.github.martinezanthony.qslider.ui.MainActivity.Companion.BAR_MODE_BOTH
import io.github.martinezanthony.qslider.ui.MainActivity.Companion.BAR_MODE_BOTH_INVERTED
import io.github.martinezanthony.qslider.ui.MainActivity.Companion.BAR_MODE_BRIGHTNESS
import io.github.martinezanthony.qslider.ui.MainActivity.Companion.BAR_MODE_VOLUME
import io.github.martinezanthony.qslider.utils.PrefsKeys
import io.github.martinezanthony.qslider.utils.dpToPxInt
import io.github.martinezanthony.qslider.utils.getCurrentBrightness
import kotlin.math.max
import kotlin.math.pow

/*
 * foreground service that places transparent touch-sensitive overlay views on
 * the screen edges. Each bar's touch listener reads its own independently
 * configured mode (brightness, volume, both, or both-inverted) and delegates
 * visual feedback rendering to FeedbackManager
 */
class OverlayService : Service() {

    companion object {
        const val ACTION_START = "io.github.martinezanthony.qslider.action.START_OVERLAY"
        const val ACTION_STOP = "io.github.martinezanthony.qslider.action.STOP_OVERLAY"
        const val ACTION_REFRESH = "io.github.martinezanthony.qslider.action.REFRESH_OVERLAY"
        const val ACTION_ENTER_POSITIONING = "io.github.martinezanthony.qslider.action.ENTER_POSITIONING"
        const val ACTION_EXIT_POSITIONING = "io.github.martinezanthony.qslider.action.EXIT_POSITIONING"
        const val ACTION_UPDATE_FEEDBACK_POSITION = "io.github.martinezanthony.qslider.action.UPDATE_FEEDBACK_POSITION"

        private const val CHANNEL_ID = "qslider_overlay_channel"
        private const val NOTIF_ID = 12345
    }

    private var windowManager: WindowManager? = null
    private var leftView: View? = null
    private var rightView: View? = null

    private lateinit var feedbackManager: FeedbackManager

    private val prefs by lazy { getSharedPreferences(PrefsKeys.FILE, MODE_PRIVATE) }

    // lifecycle

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        feedbackManager = FeedbackManager(this, windowManager!!, prefs)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            null, ACTION_START -> {
                startForeground(NOTIF_ID, buildNotification())
                addOverlayViews()
            }
            ACTION_STOP -> {
                removeOverlayViews()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                stopSelf()
            }
            ACTION_REFRESH -> {
                removeOverlayViews()
                addOverlayViews()
                if (feedbackManager.isPositioningMode) {
                    feedbackManager.show(getCurrentBrightness(), isBrightness = true)
                }
            }
            ACTION_ENTER_POSITIONING -> {
                feedbackManager.isPositioningMode = true
                feedbackManager.show(getCurrentBrightness(), isBrightness = true)
            }
            ACTION_EXIT_POSITIONING -> {
                feedbackManager.isPositioningMode = false
                feedbackManager.remove()
            }
            ACTION_UPDATE_FEEDBACK_POSITION -> {
                val newY = intent.getIntExtra("position_y", -1)
                if (newY > -1) feedbackManager.updatePosition(newY)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removeOverlayViews()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // overlay views

    private fun addOverlayViews() {
        if (windowManager == null || leftView != null || rightView != null) return

        val barWidthPx = dpToPxInt(if (prefs.getBoolean(PrefsKeys.DOUBLE_WIDTH, false)) 20f else 10f)

        if (prefs.getBoolean(PrefsKeys.LEFT_BAR_ENABLED, true)) {
            leftView = createSliderView(isLeftBar = true)
            try {
                windowManager!!.addView(leftView, buildSliderParams(barWidthPx, Gravity.START))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (prefs.getBoolean(PrefsKeys.RIGHT_BAR_ENABLED, true)) {
            rightView = createSliderView(isLeftBar = false)
            try {
                windowManager!!.addView(rightView, buildSliderParams(barWidthPx, Gravity.END))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun removeOverlayViews() {
        feedbackManager.remove()
        try {
            leftView?.let { windowManager?.removeViewImmediate(it) }
            rightView?.let { windowManager?.removeViewImmediate(it) }
        } catch (_: Exception) {}
        leftView = null
        rightView = null
    }

    private fun buildSliderParams(widthPx: Int, gravity: Int): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        @Suppress("DEPRECATION")
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity or Gravity.TOP
            x = 0
            y = 0
        }
    }

    private fun createSliderView(isLeftBar: Boolean): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener(createTouchListener(isLeftBar))
        }
    }

    // touch listener

    @SuppressLint("ClickableViewAccessibility")
    private fun createTouchListener(isLeftBar: Boolean): View.OnTouchListener {
        val barModeKey = if (isLeftBar) PrefsKeys.LEFT_BAR_MODE else PrefsKeys.RIGHT_BAR_MODE
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        var screenHeight = 0
        val brightnessExponent = 3.5
        var startY = 0f
        var controlIsBrightness = false
        var initialValue = 0
        var maxBrightness = 0
        var showHudForThisTouch = false
        var useExponentialBrightness = false

        return View.OnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    screenHeight = resources.displayMetrics.heightPixels
                    startY = event.y
                    maxBrightness = prefs.getInt(PrefsKeys.BRIGHTNESS_MAX, 255)

                    val barMode = prefs.getString(barModeKey, BAR_MODE_BOTH) ?: BAR_MODE_BOTH
                    controlIsBrightness = resolveControlIsBrightness(barMode, startY, v.height)

                    if (controlIsBrightness) {
                        disableAutoBrightness()
                        initialValue = readCurrentBrightness(maxBrightness)
                        useExponentialBrightness = prefs.getBoolean(PrefsKeys.EXPONENTIAL_BRIGHTNESS, true)
                    } else {
                        initialValue = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    }

                    showHudForThisTouch = if (controlIsBrightness) {
                        prefs.getBoolean(PrefsKeys.SHOW_BRIGHTNESS_HUD, true)
                    } else {
                        prefs.getBoolean(PrefsKeys.SHOW_VOLUME_HUD, true)
                    }

                    if (showHudForThisTouch) feedbackManager.show(initialValue, controlIsBrightness)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaY = startY - event.y

                    if (controlIsBrightness) {
                        val newValue: Int

                        if (useExponentialBrightness) {
                            val fraction = (deltaY / (screenHeight / 2.5f)).coerceIn(-1f, 1f)
                            val initialT =
                                (initialValue.toDouble() / maxBrightness).coerceIn(0.0, 1.0)
                                    .pow(1.0 / brightnessExponent)
                            val newT = (initialT + fraction).coerceIn(0.0, 1.0)
                            newValue = (maxBrightness * newT.pow(brightnessExponent))
                                .toInt().coerceIn(1, maxBrightness)
                        } else {
                            val fraction = (deltaY / (screenHeight / 2f)).coerceIn(-1f, 1f)
                            newValue = (initialValue + fraction * maxBrightness)
                                .toInt().coerceIn(1, maxBrightness)
                        }

                        adjustBrightness(newValue)
                        if (showHudForThisTouch) feedbackManager.show(newValue, isBrightness = true)
                    } else {
                        val fraction = (deltaY / (screenHeight / 2.5f)).coerceIn(-1f, 1f)
                        val newValue = (initialValue + fraction * maxVolume)
                            .toInt().coerceIn(0, maxVolume)
                        adjustVolume(newValue)
                        if (showHudForThisTouch) feedbackManager.show(newValue, isBrightness = false)
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    feedbackManager.hideIfNotPositioning()
                    startY = 0f
                    true
                }

                else -> false
            }
        }
    }

    /*
     * Determines whether a touch on a given bar should control brightness or volume,
     * based on the bar's configured mode and the Y position of the touch
     */
    private fun resolveControlIsBrightness(mode: String, touchY: Float, viewHeight: Int): Boolean {
        return when (mode) {
            BAR_MODE_BRIGHTNESS -> true
            BAR_MODE_VOLUME -> false
            BAR_MODE_BOTH -> touchY < (viewHeight / 2f)           // top half = brightness
            BAR_MODE_BOTH_INVERTED -> touchY >= (viewHeight / 2f) // bottom half = brightness
            else -> true
        }
    }

    // system adjustments

    private fun disableAutoBrightness() {
        try {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        } catch (_: Exception) {}
    }

    private fun readCurrentBrightness(maxBrightness: Int): Int = try {
        max(1, Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS))
    } catch (_: Exception) {
        max(1, maxBrightness / 2)
    }

    private fun adjustBrightness(value: Int) {
        try {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun adjustVolume(value: Int) {
        val showUi = prefs.getBoolean(PrefsKeys.SHOW_VOLUME_UI, false)
        (getSystemService(AUDIO_SERVICE) as AudioManager).setStreamVolume(
            AudioManager.STREAM_MUSIC,
            value,
            if (showUi) AudioManager.FLAG_SHOW_UI else 0
        )
    }

    // notification

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(R.drawable.ic_qslider_notification)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }
}