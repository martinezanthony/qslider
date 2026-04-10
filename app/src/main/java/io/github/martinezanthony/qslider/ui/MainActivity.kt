package io.github.martinezanthony.qslider.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.widget.SwitchCompat
import io.github.martinezanthony.qslider.R
import io.github.martinezanthony.qslider.databinding.ActivityMainBinding
import io.github.martinezanthony.qslider.service.OverlayService
import io.github.martinezanthony.qslider.utils.PrefsKeys
import io.github.martinezanthony.qslider.utils.calculateFeedbackPositionY
import io.github.martinezanthony.qslider.utils.dpToPxInt
import io.github.martinezanthony.qslider.utils.showOptionsDialog

/*
 * Main screen. Lets the user enable or disable the overlay service and configure
 * each bar independently: which control it handles (brightness, volume, both, or
 * both-inverted), whether it is active, and shared options such as double-width,
 * brightness range, and feedback style/position.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        const val BAR_MODE_BRIGHTNESS = "brightness"
        const val BAR_MODE_VOLUME = "volume"
        const val BAR_MODE_BOTH = "both"
        const val BAR_MODE_BOTH_INVERTED = "both_inverted"
    }

    private lateinit var binding: ActivityMainBinding

    // top bar
    private lateinit var btnInfo: LinearLayout
    private lateinit var switchSlider: SwitchCompat
    private lateinit var statusText: TextView

    // Left bar controls
    private lateinit var chkLeftBarEnabled: CheckBox
    private lateinit var leftModeBrightnessCard: LinearLayout
    private lateinit var leftModeVolumeCard: LinearLayout
    private lateinit var leftModeBothCard: LinearLayout
    private lateinit var leftModeBothInvertedCard: LinearLayout

    // Right bar controls
    private lateinit var chkRightBarEnabled: CheckBox
    private lateinit var rightModeBrightnessCard: LinearLayout
    private lateinit var rightModeVolumeCard: LinearLayout
    private lateinit var rightModeBothCard: LinearLayout
    private lateinit var rightModeBothInvertedCard: LinearLayout

    // Shared options
    private lateinit var chkDoubleWidth: CheckBox
    private lateinit var chkVolumeHud: CheckBox
    private lateinit var chkBrightnessHud: CheckBox
    private lateinit var chkSystemVolumeUi: CheckBox
    private lateinit var chkExponentialBrightness: CheckBox
    private lateinit var btnBrightnessRangeContainer: LinearLayout
    private lateinit var btnBrightnessRangeText: TextView
    private lateinit var btnFeedbackStyleContainer: LinearLayout
    private lateinit var btnFeedbackStyleText: TextView
    private lateinit var btnFeedbackPositionContainer: LinearLayout
    private lateinit var btnPermissionsContainer: LinearLayout

    // live preview bars and icons
    private lateinit var previewLeftBar: View
    private lateinit var previewRightBar: View
    private lateinit var imgPreviewBrightnessLeft: ImageView
    private lateinit var imgPreviewVolumeLeft: ImageView
    private lateinit var imgPreviewBrightnessRight: ImageView
    private lateinit var imgPreviewVolumeRight: ImageView

    private var isPositioningMode = false
    private var currentStatusBarHeight = 0
    private var currentNavBarHeight = 0

    private val prefs by lazy { getSharedPreferences(PrefsKeys.FILE, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initViews()

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            currentStatusBarHeight = systemBars.top
            currentNavBarHeight = systemBars.bottom
            saveBarHeights()
            v.setPadding(v.paddingLeft, systemBars.top, v.paddingRight, systemBars.bottom)
            insets
        }

        switchSlider.isChecked = prefs.getBoolean(PrefsKeys.SLIDER_ENABLED, false)
        updateSwitchThumbTint()

        initListeners()
        refreshAllUiState()
    }

    override fun onResume() {
        super.onResume()
        refreshAllUiState()
        updateUI()
    }

    override fun onPause() {
        super.onPause()
        if (isPositioningMode) {
            startService(Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_EXIT_POSITIONING
            })
            isPositioningMode = false
        }
    }

    private fun initViews() {
        btnInfo = binding.btnInfo
        switchSlider = binding.switchSlider
        statusText = binding.statusText

        chkLeftBarEnabled = binding.chkLeftBarEnabled
        leftModeBrightnessCard = binding.leftModeBrightnessCard
        leftModeVolumeCard = binding.leftModeVolumeCard
        leftModeBothCard = binding.leftModeBothCard
        leftModeBothInvertedCard = binding.leftModeBothInvertedCard

        chkRightBarEnabled = binding.chkRightBarEnabled
        rightModeBrightnessCard = binding.rightModeBrightnessCard
        rightModeVolumeCard = binding.rightModeVolumeCard
        rightModeBothCard = binding.rightModeBothCard
        rightModeBothInvertedCard = binding.rightModeBothInvertedCard

        chkDoubleWidth = binding.chkDoubleWidth
        chkVolumeHud = binding.chkVolumeHud
        chkBrightnessHud = binding.chkBrightnessHud
        chkSystemVolumeUi = binding.chkSystemVolumeUi
        chkExponentialBrightness = binding.chkExponentialBrightness
        btnBrightnessRangeContainer = binding.btnBrightnessRangeContainer
        btnBrightnessRangeText = binding.btnBrightnessRangeText
        btnFeedbackStyleContainer = binding.btnFeedbackStyleContainer
        btnFeedbackStyleText = binding.btnFeedbackStyleText
        btnFeedbackPositionContainer = binding.btnFeedbackPositionContainer
        btnPermissionsContainer = binding.btnPermissionsContainer

        previewLeftBar = binding.previewLeftBar
        previewRightBar = binding.previewRightBar
        imgPreviewBrightnessLeft = binding.imgPreviewBrightnessLeft
        imgPreviewVolumeLeft = binding.imgPreviewVolumeLeft
        imgPreviewBrightnessRight = binding.imgPreviewBrightnessRight
        imgPreviewVolumeRight = binding.imgPreviewVolumeRight
    }

    // listeners

    private fun initListeners() {

        btnInfo.setOnClickListener { showInfoDialog() }

        switchSlider.setOnCheckedChangeListener { _, isChecked ->
            updateSwitchThumbTint()
            if (isChecked) {
                if (!hasOverlayPermission() || !hasWriteSettingsPermission()) {
                    switchSlider.isChecked = false
                    startActivity(Intent(this, PermissionsActivity::class.java))
                    return@setOnCheckedChangeListener
                }
                startOverlayService()
                statusText.text = getString(R.string.slider_enabled)
            } else {
                stopOverlayService()
                statusText.text = getString(R.string.slider_disabled)
                isPositioningMode = false
            }
            updatePreviewOpacity()
            prefs.edit { putBoolean(PrefsKeys.SLIDER_ENABLED, isChecked) }
        }

        chkLeftBarEnabled.isChecked = prefs.getBoolean(PrefsKeys.LEFT_BAR_ENABLED, true)
        chkLeftBarEnabled.setOnCheckedChangeListener { _, isChecked ->
            // at least one bar must remain active
            if (!isChecked && !chkRightBarEnabled.isChecked) {
                chkRightBarEnabled.isChecked = true
                prefs.edit { putBoolean(PrefsKeys.RIGHT_BAR_ENABLED, true) }
            }
            prefs.edit { putBoolean(PrefsKeys.LEFT_BAR_ENABLED, isChecked) }
            updateLeftBarModeCardsInteractivity()
            updatePreviewOpacity()
            if (switchSlider.isChecked) refreshOverlayService()
        }

        chkRightBarEnabled.isChecked = prefs.getBoolean(PrefsKeys.RIGHT_BAR_ENABLED, true)
        chkRightBarEnabled.setOnCheckedChangeListener { _, isChecked ->
            // at least one bar must remain active
            if (!isChecked && !chkLeftBarEnabled.isChecked) {
                chkLeftBarEnabled.isChecked = true
                prefs.edit { putBoolean(PrefsKeys.LEFT_BAR_ENABLED, true) }
            }
            prefs.edit { putBoolean(PrefsKeys.RIGHT_BAR_ENABLED, isChecked) }
            updateRightBarModeCardsInteractivity()
            updatePreviewOpacity()
            if (switchSlider.isChecked) refreshOverlayService()
        }

        // left config
        leftModeBrightnessCard.setOnClickListener { applyLeftBarMode(BAR_MODE_BRIGHTNESS) }
        leftModeVolumeCard.setOnClickListener { applyLeftBarMode(BAR_MODE_VOLUME) }
        leftModeBothCard.setOnClickListener { applyLeftBarMode(BAR_MODE_BOTH) }
        leftModeBothInvertedCard.setOnClickListener { applyLeftBarMode(BAR_MODE_BOTH_INVERTED) }

        // right config
        rightModeBrightnessCard.setOnClickListener { applyRightBarMode(BAR_MODE_BRIGHTNESS) }
        rightModeVolumeCard.setOnClickListener { applyRightBarMode(BAR_MODE_VOLUME) }
        rightModeBothCard.setOnClickListener { applyRightBarMode(BAR_MODE_BOTH) }
        rightModeBothInvertedCard.setOnClickListener { applyRightBarMode(BAR_MODE_BOTH_INVERTED) }

        chkDoubleWidth.isChecked = prefs.getBoolean(PrefsKeys.DOUBLE_WIDTH, false)
        chkDoubleWidth.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(PrefsKeys.DOUBLE_WIDTH, isChecked) }
            updatePreviewBars()
            if (switchSlider.isChecked) refreshOverlayService()
        }

        chkVolumeHud.isChecked = prefs.getBoolean(PrefsKeys.SHOW_VOLUME_HUD, true)
        chkVolumeHud.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(PrefsKeys.SHOW_VOLUME_HUD, isChecked) }
        }

        chkBrightnessHud.isChecked = prefs.getBoolean(PrefsKeys.SHOW_BRIGHTNESS_HUD, true)
        chkBrightnessHud.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(PrefsKeys.SHOW_BRIGHTNESS_HUD, isChecked) }
        }

        chkSystemVolumeUi.isChecked = prefs.getBoolean(PrefsKeys.SHOW_VOLUME_UI, false)
        chkSystemVolumeUi.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(PrefsKeys.SHOW_VOLUME_UI, isChecked) }
            if (switchSlider.isChecked) refreshOverlayService()
        }

        chkExponentialBrightness.isChecked = prefs.getBoolean(PrefsKeys.EXPONENTIAL_BRIGHTNESS, true)
        chkExponentialBrightness.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(PrefsKeys.EXPONENTIAL_BRIGHTNESS, isChecked) }
        }

        btnBrightnessRangeContainer.setOnClickListener { showBrightnessRangeDialog() }
        btnFeedbackStyleContainer.setOnClickListener { showFeedbackStyleDialog() }
        btnFeedbackPositionContainer.setOnClickListener { showPositioningDialog() }
        btnPermissionsContainer.setOnClickListener {
            startActivity(Intent(this, PermissionsActivity::class.java))
        }
    }

    private fun applyLeftBarMode(mode: String) {
        prefs.edit { putString(PrefsKeys.LEFT_BAR_MODE, mode) }
        updateModeCardSelections()
        updatePreviewIcons()
        if (switchSlider.isChecked) refreshOverlayService()
    }

    private fun applyRightBarMode(mode: String) {
        prefs.edit { putString(PrefsKeys.RIGHT_BAR_MODE, mode) }
        updateModeCardSelections()
        updatePreviewIcons()
        if (switchSlider.isChecked) refreshOverlayService()
    }

    // UI state sync

    /*
     * reads all preferences and updates the complete UI to match.
     * Called on onCreate and onResume to ensure consistency with stored state
     */
    private fun refreshAllUiState() {
        chkLeftBarEnabled.isChecked = prefs.getBoolean(PrefsKeys.LEFT_BAR_ENABLED, true)
        chkRightBarEnabled.isChecked = prefs.getBoolean(PrefsKeys.RIGHT_BAR_ENABLED, true)

        // safety: at least one bar must be enabled
        if (!chkLeftBarEnabled.isChecked && !chkRightBarEnabled.isChecked) {
            chkLeftBarEnabled.isChecked = true
            prefs.edit { putBoolean(PrefsKeys.LEFT_BAR_ENABLED, true) }
        }

        chkDoubleWidth.isChecked = prefs.getBoolean(PrefsKeys.DOUBLE_WIDTH, false)
        chkVolumeHud.isChecked = prefs.getBoolean(PrefsKeys.SHOW_VOLUME_HUD, true)
        chkBrightnessHud.isChecked = prefs.getBoolean(PrefsKeys.SHOW_BRIGHTNESS_HUD, true)
        chkSystemVolumeUi.isChecked = prefs.getBoolean(PrefsKeys.SHOW_VOLUME_UI, false)
        chkExponentialBrightness.isChecked = prefs.getBoolean(PrefsKeys.EXPONENTIAL_BRIGHTNESS, true)

        updateModeCardSelections()
        updateBrightnessButtonText()
        updateFeedbackButtonText()
        updatePreviewBars()
        updatePreviewOpacity()
        updatePreviewIcons()
    }

    private fun updateUI() {
        val savedEnabled = prefs.getBoolean(PrefsKeys.SLIDER_ENABLED, false)
        val hasAllPermissions = hasOverlayPermission() && hasWriteSettingsPermission()

        if (savedEnabled && hasAllPermissions) {
            switchSlider.isChecked = true
            startOverlayService()
            statusText.text = getString(R.string.slider_enabled)
        } else {
            if (!hasAllPermissions) prefs.edit { putBoolean(PrefsKeys.SLIDER_ENABLED, false) }
            switchSlider.isChecked = false
            stopOverlayService()
            statusText.text = getString(R.string.slider_disabled)
        }
        updateSwitchThumbTint()
        updatePreviewOpacity()
    }

    private fun updateModeCardSelections() {
        val leftMode = prefs.getString(PrefsKeys.LEFT_BAR_MODE, BAR_MODE_BOTH) ?: BAR_MODE_BOTH
        leftModeBrightnessCard.isSelected = (leftMode == BAR_MODE_BRIGHTNESS)
        leftModeVolumeCard.isSelected = (leftMode == BAR_MODE_VOLUME)
        leftModeBothCard.isSelected = (leftMode == BAR_MODE_BOTH)
        leftModeBothInvertedCard.isSelected = (leftMode == BAR_MODE_BOTH_INVERTED)

        val rightMode = prefs.getString(PrefsKeys.RIGHT_BAR_MODE, BAR_MODE_BOTH) ?: BAR_MODE_BOTH
        rightModeBrightnessCard.isSelected = (rightMode == BAR_MODE_BRIGHTNESS)
        rightModeVolumeCard.isSelected = (rightMode == BAR_MODE_VOLUME)
        rightModeBothCard.isSelected = (rightMode == BAR_MODE_BOTH)
        rightModeBothInvertedCard.isSelected = (rightMode == BAR_MODE_BOTH_INVERTED)

        updateLeftBarModeCardsInteractivity()
        updateRightBarModeCardsInteractivity()
    }

    private fun updateLeftBarModeCardsInteractivity() {
        setModeCardsInteractivity(
            enabled = chkLeftBarEnabled.isChecked,
            cards = listOf(leftModeBrightnessCard, leftModeVolumeCard, leftModeBothCard, leftModeBothInvertedCard)
        )
    }

    private fun updateRightBarModeCardsInteractivity() {
        setModeCardsInteractivity(
            enabled = chkRightBarEnabled.isChecked,
            cards = listOf(rightModeBrightnessCard, rightModeVolumeCard, rightModeBothCard, rightModeBothInvertedCard)
        )
    }

    private fun setModeCardsInteractivity(enabled: Boolean, cards: List<LinearLayout>) {
        val alpha = if (enabled) 1f else 0.35f
        cards.forEach { card ->
            card.alpha = alpha
            card.isClickable = enabled
            card.isFocusable = enabled
        }
    }

    // preview bar UI

    private fun updatePreviewBars() {
        val barWidth = dpToPxInt(if (prefs.getBoolean(PrefsKeys.DOUBLE_WIDTH, false)) 20f else 10f)
        previewLeftBar.layoutParams = previewLeftBar.layoutParams.apply { width = barWidth }
        previewRightBar.layoutParams = previewRightBar.layoutParams.apply { width = barWidth }
    }

    private fun updatePreviewOpacity() {
        val sliderOn = switchSlider.isChecked
        val leftAlpha = if (sliderOn && chkLeftBarEnabled.isChecked) 1f else 0.3f
        val rightAlpha = if (sliderOn && chkRightBarEnabled.isChecked) 1f else 0.3f

        previewLeftBar.alpha = leftAlpha
        imgPreviewBrightnessLeft.alpha = leftAlpha
        imgPreviewVolumeLeft.alpha = leftAlpha

        previewRightBar.alpha = rightAlpha
        imgPreviewBrightnessRight.alpha = rightAlpha
        imgPreviewVolumeRight.alpha = rightAlpha
    }

    private fun updatePreviewIcons() {
        val leftMode = prefs.getString(PrefsKeys.LEFT_BAR_MODE, BAR_MODE_BOTH) ?: BAR_MODE_BOTH
        val rightMode = prefs.getString(PrefsKeys.RIGHT_BAR_MODE, BAR_MODE_BOTH) ?: BAR_MODE_BOTH
        applyBarPreviewIcons(imgPreviewBrightnessLeft, imgPreviewVolumeLeft, leftMode)
        applyBarPreviewIcons(imgPreviewBrightnessRight, imgPreviewVolumeRight, rightMode)
    }

    private fun applyBarPreviewIcons(brightnessIcon: ImageView, volumeIcon: ImageView, mode: String) {
        when (mode) {
            BAR_MODE_BRIGHTNESS -> {
                applyIconState(brightnessIcon, visible = true, bias = 0.5f)
                applyIconState(volumeIcon, visible = false)
            }
            BAR_MODE_VOLUME -> {
                applyIconState(brightnessIcon, visible = false)
                applyIconState(volumeIcon, visible = true, bias = 0.5f)
            }
            BAR_MODE_BOTH -> {
                applyIconState(brightnessIcon, visible = true, bias = 0.25f)
                applyIconState(volumeIcon, visible = true, bias = 0.75f)
            }
            BAR_MODE_BOTH_INVERTED -> {
                applyIconState(brightnessIcon, visible = true, bias = 0.75f)
                applyIconState(volumeIcon, visible = true, bias = 0.25f)
            }
        }
    }

    private fun applyIconState(icon: ImageView, visible: Boolean, bias: Float = 0.5f) {
        icon.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) {
            (icon.layoutParams as ConstraintLayout.LayoutParams)
                .also { it.verticalBias = bias }
                .let { icon.layoutParams = it }
        }
    }

    // feedback position dialog

    private fun showPositioningDialog() {
        if (!switchSlider.isChecked) {
            Toast.makeText(this, getString(R.string.turn_on_slider_first), Toast.LENGTH_SHORT).show()
            return
        }

        isPositioningMode = true
        startService(Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_ENTER_POSITIONING
        })

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(dpToPxInt(32f), dpToPxInt(16f), dpToPxInt(32f), dpToPxInt(16f))
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.feedback_position)
            textSize = 20f
            gravity = android.view.Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.bottomMargin = dpToPxInt(8f) }
        }

        val percentLabel = TextView(this).apply {
            textSize = 28f
            gravity = android.view.Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            text = getString(
                R.string.position_percent,
                prefs.getFloat(PrefsKeys.FEEDBACK_POSITION_PCT, 50f).toInt()
            )
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dpToPxInt(24f) }
        }

        val btnDown = android.widget.ImageButton(this).apply {
            setImageDrawable(ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_arrow_down))
            setBackgroundResource(R.drawable.btn_custom_background)
            setPadding(dpToPxInt(8f), dpToPxInt(8f), dpToPxInt(8f), dpToPxInt(8f))
        }

        val gap = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPxInt(68f), 1)
        }

        val btnUp = android.widget.ImageButton(this).apply {
            setImageDrawable(ContextCompat.getDrawable(this@MainActivity, R.drawable.ic_arrow_up))
            setBackgroundResource(R.drawable.btn_custom_background)
            setPadding(dpToPxInt(8f), dpToPxInt(8f), dpToPxInt(8f), dpToPxInt(8f))
        }

        root.addView(titleView)
        row.addView(btnDown)
        row.addView(gap)
        row.addView(btnUp)
        root.addView(percentLabel)
        root.addView(row)

        btnUp.setOnClickListener {
            var percent = prefs.getFloat(PrefsKeys.FEEDBACK_POSITION_PCT, 50f)
            percent = (percent - 5f).coerceAtLeast(0f)
            prefs.edit { putFloat(PrefsKeys.FEEDBACK_POSITION_PCT, percent) }
            percentLabel.text = getString(R.string.position_percent, percent.toInt())
            sendFeedbackPositionUpdate(percent)
        }

        btnDown.setOnClickListener {
            var percent = prefs.getFloat(PrefsKeys.FEEDBACK_POSITION_PCT, 50f)
            percent = (percent + 5f).coerceAtMost(100f)
            prefs.edit { putFloat(PrefsKeys.FEEDBACK_POSITION_PCT, percent) }
            percentLabel.text = getString(R.string.position_percent, percent.toInt())
            sendFeedbackPositionUpdate(percent)
        }

        AlertDialog.Builder(this)
            .setView(root)
            .setPositiveButton(getString(android.R.string.ok)) { dialog, _ -> dialog.dismiss() }
            .setOnDismissListener {
                isPositioningMode = false
                startService(Intent(this, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_EXIT_POSITIONING
                })
            }
            .show()
    }

    private fun sendFeedbackPositionUpdate(percent: Float) {
        val newY = calculateFeedbackPositionY(this, prefs, percent)
        startService(Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_UPDATE_FEEDBACK_POSITION
            putExtra("position_y", newY)
        })
    }

    // button text helpers

    private fun updateBrightnessButtonText() {
        btnBrightnessRangeText.text = getString(
            R.string.brightness_range_button,
            prefs.getInt(PrefsKeys.BRIGHTNESS_MAX, 255)
        )
    }

    private fun updateFeedbackButtonText() {
        val style = prefs.getString(PrefsKeys.FEEDBACK_STYLE, "circle") ?: "circle"
        btnFeedbackStyleText.text = when (style) {
            "rect_text" -> getString(R.string.feedback_style_button_rectangle)
            else -> getString(R.string.feedback_style_button_circle)
        }
    }

    // dialogs

    private fun showInfoDialog() {
        val context = this

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPxInt(24f), dpToPxInt(16f), dpToPxInt(24f), dpToPxInt(8f))
        }

        val licenseUrl = getString(R.string.url_license)
        val fullBody = getString(R.string.info_dialog_body)
        val linkPhrase = getString(R.string.info_dialog_license_phrase)
        val spannable = android.text.SpannableString(fullBody)

        val startIndex = fullBody.indexOf(linkPhrase)
        if (startIndex >= 0) {
            spannable.setSpan(
                object : android.text.style.ClickableSpan() {
                    override fun onClick(widget: View) {
                        startActivity(Intent(Intent.ACTION_VIEW, licenseUrl.toUri()))
                    }
                    override fun updateDrawState(ds: android.text.TextPaint) {
                        super.updateDrawState(ds)
                        ds.color = ContextCompat.getColor(context, R.color.link_color)
                        ds.isUnderlineText = true
                    }
                },
                startIndex,
                startIndex + linkPhrase.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        val bodyText = TextView(context).apply {
            text = spannable
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
            highlightColor = android.graphics.Color.TRANSPARENT
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val linkText = TextView(context).apply {
            text = getString(R.string.info_dialog_source_code)
            textSize = 15f
            gravity = android.view.Gravity.CENTER
            setTextColor(ContextCompat.getColor(context, R.color.link_color))
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.topMargin = dpToPxInt(20f) }
            setOnClickListener {
                startActivity(
                    Intent(Intent.ACTION_VIEW, getString(R.string.url_source_code).toUri())
                )
            }
        }

        root.addView(bodyText)
        root.addView(linkText)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.info_dialog_title))
            .setView(root)
            .setPositiveButton(getString(R.string.info_dialog_ok)) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showBrightnessRangeDialog() {
        val options = resources.getStringArray(R.array.brightness_range_options)
        val defaults = arrayOf(255, 1023, 2047, 3999)
        showOptionsDialog(
            title = getString(R.string.brightness_range_title),
            options = options,
            message = getString(R.string.brightness_range_help)
        ) { which ->
            if (which in defaults.indices) {
                prefs.edit { putInt(PrefsKeys.BRIGHTNESS_MAX, defaults[which]) }
                updateBrightnessButtonText()
            }
        }
    }

    private fun showFeedbackStyleDialog() {
        val options = resources.getStringArray(R.array.feedback_style_options)
        val styles = arrayOf("circle", "rect_text")
        showOptionsDialog(getString(R.string.feedback_style_title), options) { which ->
            if (which in styles.indices) {
                prefs.edit { putString(PrefsKeys.FEEDBACK_STYLE, styles[which]) }
                updateFeedbackButtonText()
                if (switchSlider.isChecked) refreshOverlayService()
            }
        }
    }

    // switch tint

    private fun updateSwitchThumbTint() {
        switchSlider.thumbTintList = if (switchSlider.isChecked) {
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.control_accent))
        } else {
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.switch_thumb_inactive))
        }
    }

    // Service control

    private fun startOverlayService() {
        val intent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopOverlayService() {
        try {
            startService(
                Intent(this, OverlayService::class.java).apply { action = OverlayService.ACTION_STOP }
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun refreshOverlayService() {
        startService(
            Intent(this, OverlayService::class.java).apply { action = OverlayService.ACTION_REFRESH }
        )
    }

    // permission helpers

    private fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(this)
    private fun hasWriteSettingsPermission(): Boolean = Settings.System.canWrite(this)

    // prefs persistence
    private fun saveBarHeights() {
        prefs.edit {
            putInt(PrefsKeys.STATUS_BAR_HEIGHT, currentStatusBarHeight)
            putInt(PrefsKeys.NAV_HEIGHT, currentNavBarHeight)
        }
    }
}