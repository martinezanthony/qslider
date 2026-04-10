package io.github.martinezanthony.qslider.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.github.martinezanthony.qslider.R
import io.github.martinezanthony.qslider.databinding.ActivityPermissionsBinding

/*
 * Guides the user through granting the overlay and write-settings permissions
 * required for the slider service to function. Also surfaces the battery
 * optimization setting as an optional step.
 */
class PermissionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionsBinding

    private lateinit var btnOverlay: LinearLayout
    private lateinit var btnWriteSettings: LinearLayout
    private lateinit var btnBatteryOpt: LinearLayout
    private lateinit var btnContinue: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityPermissionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.permissionsLayout) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )
            insets
        }

        btnOverlay = binding.btnOverlayContainer
        btnWriteSettings = binding.btnWriteSettingsContainer
        btnBatteryOpt = binding.btnBatteryOptContainer
        btnContinue = binding.btnContinueContainer

        btnOverlay.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
        }

        btnWriteSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:$packageName".toUri()))
        }

        btnBatteryOpt.setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        btnContinue.setOnClickListener { finish() }

        checkPermissions()
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun checkPermissions() {
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasWrite = Settings.System.canWrite(this)
        val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
        val isBatteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)

        val disabledTint = ColorStateList.valueOf(
            ContextCompat.getColor(this, R.color.btn_background_disabled)
        )

        // overlay permission button
        btnOverlay.backgroundTintList = if (hasOverlay) disabledTint else null
        btnOverlay.isEnabled = !hasOverlay

        // Write settings permission button
        btnWriteSettings.backgroundTintList = if (hasWrite) disabledTint else null
        btnWriteSettings.isEnabled = !hasWrite

        // battery optimization button (optional, no enabled/disabled state)
        btnBatteryOpt.backgroundTintList = if (isBatteryIgnored) disabledTint else null

        // continue button — only enabled once required permissions are granted
        val allGranted = hasOverlay && hasWrite
        btnContinue.backgroundTintList = if (allGranted) null else disabledTint
        btnContinue.isEnabled = allGranted
    }
}