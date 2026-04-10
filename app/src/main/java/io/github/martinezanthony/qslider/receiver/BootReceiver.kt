package io.github.martinezanthony.qslider.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import io.github.martinezanthony.qslider.service.OverlayService
import io.github.martinezanthony.qslider.utils.PrefsKeys

/*
 * listens for BOOT_COMPLETED and restarts the overlay service if it was active before
 * the device restarted, provided the required permissions are still granted
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences(PrefsKeys.FILE, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(PrefsKeys.SLIDER_ENABLED, false)) return

        val hasOverlay = Settings.canDrawOverlays(context)
        val hasWrite = Settings.System.canWrite(context)
        if (!hasOverlay || !hasWrite) return

        val serviceIntent = Intent(context, OverlayService::class.java).apply {
            action = OverlayService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}