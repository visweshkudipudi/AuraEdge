package com.viswesh.auraedge

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    companion object {
        private const val MODE_MUSIC = 0
        private const val MODE_ALERT = 1
        private const val MODE_PILL = 2
        private const val MODE_WHEEL = 3

        private const val REQ_AUDIO = 101
        private const val REQ_NOTIF = 102

        private const val DEFAULT_LABEL = "⚡ FAST CHARGING"
    }

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var previewView: HybridPreviewView
    private lateinit var tabContent: FrameLayout
    private lateinit var tabScroller: HorizontalScrollView
    private lateinit var contentScroll: ScrollView

    private val tabButtons = mutableListOf<TextView>()
    private val modeButtons = mutableListOf<TextView>()

    private var activeTab = 0
    private var previewMode = MODE_MUSIC

    private var overlayBadge: TextView? = null
    private var audioBadge: TextView? = null
    private var listenerBadge: TextView? = null
    private var postNotifBadge: TextView? = null

    private val refreshRunnable = Runnable { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeConfig.load(this)
        activeTab = savedInstanceState?.getInt("tab") ?: 0
        previewMode = savedInstanceState?.getInt("mode") ?: MODE_MUSIC

        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = color("#070A10")
        @Suppress("DEPRECATION")
        window.navigationBarColor = color("#070A10")

        buildUi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", activeTab)
        outState.putInt("mode", previewMode)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        refreshBadges()
    }

    override fun onPause() {
        super.onPause()
        statusDot.removeCallbacks(refreshRunnable)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshBadges()
        val denied = grantResults.isNotEmpty() && grantResults[0] != PackageManager.PERMISSION_GRANTED
        val permission = permissions.firstOrNull() ?: return
        if (denied && !ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
            toast("Enable it from App info → Permissions")
            openAppInfo()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Layout
    // ---------------------------------------------------------------------------------------------

    private fun buildUi() {
        tabButtons.clear()
        modeButtons.clear()

        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val root = LinearLayout(this).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setBackgroundColor(color("#070A10"))
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            v.setPadding(
                bars.left + dp(14),
                bars.top + dp(8),
                bars.right + dp(14),
                bars.bottom + dp(6)
            )
            insets
        }

        val topColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        topColumn.addView(buildHeader())
        topColumn.addView(buildActionRow())
        topColumn.addView(buildPreviewCard(landscape))

        val bottomColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bottomColumn.addView(buildTabBar())

        contentScroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
        }
        tabContent = FrameLayout(this)
        contentScroll.addView(tabContent)
        bottomColumn.addView(contentScroll, LinearLayout.LayoutParams(matchParent, 0, 1f))

        if (landscape) {
            val leftScroll = ScrollView(this)
            leftScroll.addView(topColumn)
            root.addView(
                leftScroll,
                LinearLayout.LayoutParams(0, matchParent, 0.9f).apply { rightMargin = dp(12) }
            )
            root.addView(bottomColumn, LinearLayout.LayoutParams(0, matchParent, 1.1f))
        } else {
            root.addView(topColumn, LinearLayout.LayoutParams(matchParent, wrapContent))
            root.addView(bottomColumn, LinearLayout.LayoutParams(matchParent, 0, 1f))
        }

        setContentView(root)
        ViewCompat.requestApplyInsets(root)

        setPreviewMode(previewMode)
        switchTab(activeTab)
        refreshStatus()
    }

    private fun buildHeader(): View {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(makeText("AuraEdge", 24f, "#FFFFFF", true))

        val pill = makeText("v5.0 FINAL", 10f, "#00F5D4", true).apply {
            setPadding(dp(9), dp(3), dp(9), dp(3))
            background = rounded("#11262E", 999, "#00F5D4")
        }
        titleRow.addView(
            pill,
            LinearLayout.LayoutParams(wrapContent, wrapContent).apply { leftMargin = dp(10) }
        )

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(3), 0, 0)
        }
        statusDot = View(this)
        statusRow.addView(
            statusDot,
            LinearLayout.LayoutParams(dp(8), dp(8)).apply { rightMargin = dp(8) }
        )
        statusText = makeText("", 11.5f, "#CBD5E1")
        statusRow.addView(statusText)

        header.addView(titleRow)
        header.addView(statusRow)
        return header
    }

    private fun buildActionRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        val start = makeButton("▶  Start Glow", "#7C3AED", "#A78BFA") { startGlow() }
        val stop = makeButton("■  Stop", "#161E2E", "#334155") { stopGlow() }
        row.addView(
            start,
            LinearLayout.LayoutParams(0, dp(42), 1.4f).apply { rightMargin = dp(8) }
        )
        row.addView(stop, LinearLayout.LayoutParams(0, dp(42), 0.8f))
        return row
    }

    private fun buildPreviewCard(landscape: Boolean): View {
        val screenHeightDp = resources.configuration.screenHeightDp
        val previewHeightDp = if (landscape) {
            (screenHeightDp * 0.45f).toInt().coerceIn(140, 240)
        } else {
            (screenHeightDp * 0.27f).toInt().coerceIn(160, 250)
        }
        val previewWidthDp = previewHeightDp * 0.49f

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = rounded("#0D121D", 18, "#232F46")
        }
        card.layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            bottomMargin = dp(8)
        }

        previewView = HybridPreviewView(this)
        card.addView(
            previewView,
            LinearLayout.LayoutParams(dp(previewWidthDp), dp(previewHeightDp))
        )

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        column.addView(makeText("LIVE PREVIEW", 10.5f, "#94A3B8", true))

        val modes = listOf("Music", "Alert", "Pill", "Wheel")
        var line: LinearLayout? = null
        modes.forEachIndexed { index, name ->
            if (index % 2 == 0) {
                line = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(8), 0, 0)
                }
                column.addView(line)
            }
            val button = makeText(name, 12f, "#94A3B8", true).apply {
                gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { setPreviewMode(index) }
            }
            modeButtons.add(button)
            line?.addView(
                button,
                LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (index % 2 == 0) rightMargin = dp(8)
                }
            )
        }

        card.addView(column, LinearLayout.LayoutParams(0, wrapContent, 1f))
        return card
    }

    private fun buildTabBar(): View {
        tabScroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, 0, 0, dp(8))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val titles = listOf(
            "Fit & Edge",
            "Styles & Audio",
            "Alerts & Pill",
            "Charging Wheel",
            "Colors & Perms"
        )
        titles.forEachIndexed { index, title ->
            val button = makeText(title, 12.5f, "#94A3B8", true).apply {
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    switchTab(index)
                    contentScroll.scrollTo(0, 0)
                }
            }
            tabButtons.add(button)
            row.addView(
                button,
                LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(7) }
            )
        }
        tabScroller.addView(row)
        return tabScroller
    }

    private fun setPreviewMode(mode: Int) {
        previewMode = mode
        previewView.mode = mode
        modeButtons.forEachIndexed { index, button ->
            val selected = index == mode
            button.setTextColor(color(if (selected) "#FFFFFF" else "#94A3B8"))
            button.background = rounded(
                if (selected) "#25324B" else "#131A29",
                11,
                if (selected) "#38BDF8" else "#1E293B"
            )
        }
    }

    private fun switchTab(index: Int) {
        activeTab = index
        tabButtons.forEachIndexed { i, button ->
            val selected = i == index
            button.setTextColor(color(if (selected) "#FFFFFF" else "#94A3B8"))
            button.background = rounded(
                if (selected) "#7C3AED" else "#111724",
                999,
                if (selected) "#C4B5FD" else "#1E293B"
            )
        }
        val selectedButton = tabButtons[index]
        tabScroller.post {
            tabScroller.smoothScrollTo((selectedButton.left - dp(24)).coerceAtLeast(0), 0)
        }

        overlayBadge = null
        audioBadge = null
        listenerBadge = null
        postNotifBadge = null

        tabContent.removeAllViews()
        tabContent.addView(
            when (index) {
                0 -> buildFitTab()
                1 -> buildStylesTab()
                2 -> buildAlertsTab()
                3 -> buildWheelTab()
                else -> buildColorsTab()
            }
        )
        refreshBadges()
    }

    // ---------------------------------------------------------------------------------------------
    // Tabs
    // ---------------------------------------------------------------------------------------------

    private fun buildFitTab(): View {
        val column = makeColumn()

        val behavior = makeCard("Edge Behavior")
        behavior.addView(makeSwitch("Auto-Hide When Music Pauses", EdgeConfig.autoHidePaused) {
            EdgeConfig.autoHidePaused = it
            save()
        })
        behavior.addView(makeSwitch("Auto-Hide Edge Glow in Landscape", EdgeConfig.landscapeAutoHide) {
            EdgeConfig.landscapeAutoHide = it
            save()
        })
        behavior.addView(makeSwitch("Camera Cutout Ring", EdgeConfig.cameraRingEnabled) {
            EdgeConfig.cameraRingEnabled = it
            save()
        })

        val fit = makeCard("Screen & Camera Alignment")
        fit.addView(makeSlider("Corner Curve", 0, 180, EdgeConfig.cornerRadius.roundToInt()) {
            EdgeConfig.cornerRadius = it.toFloat()
            save()
        })
        fit.addView(makeSlider("Edge Thickness", 4, 36, EdgeConfig.strokeWidth.roundToInt()) {
            EdgeConfig.strokeWidth = it.toFloat()
            save()
        })
        fit.addView(makeSlider("Color Flow Speed", 1, 10, EdgeConfig.spinSpeed.roundToInt()) {
            EdgeConfig.spinSpeed = it.toFloat()
            save()
        })
        fit.addView(
            makeSlider("Camera Left / Right Position (X %)", 10, 90, EdgeConfig.cameraXPct.roundToInt()) {
                EdgeConfig.cameraXPct = it.toFloat()
                save()
            }
        )
        fit.addView(makeSlider("Camera Top Position (Y)", 10, 220, EdgeConfig.cameraY.roundToInt()) {
            EdgeConfig.cameraY = it.toFloat()
            save()
        })
        fit.addView(makeSlider("Camera Ring Size", 15, 75, EdgeConfig.cameraRadius.roundToInt()) {
            EdgeConfig.cameraRadius = it.toFloat()
            save()
        })

        column.addView(behavior)
        column.addView(fit)
        return column
    }

    private fun buildStylesTab(): View {
        val column = makeColumn()

        val styleCard = makeCard("Animation Style")
        val styles = listOf(
            "Neon Loop" to "Rotating gradient around the bezel",
            "Dual Chasing Comets" to "Two bright arcs racing in opposite directions",
            "Side Bass Equalizer Bars" to "Spectrum bars on the left and right edges",
            "Smooth Breathing Aura" to "Slow, low-distraction pulse",
            "Spark Edge" to "Particles drifting inward on bass hits"
        )
        val rows = mutableListOf<LinearLayout>()
        fun paintRows() {
            rows.forEachIndexed { index, row ->
                val selected = index == EdgeConfig.animStyle
                row.background = rounded(
                    if (selected) "#2A2152" else "#182132",
                    13,
                    if (selected) "#A78BFA" else "#1E293B"
                )
            }
        }
        styles.forEachIndexed { index, style ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    EdgeConfig.animStyle = index
                    save()
                    paintRows()
                    setPreviewMode(MODE_MUSIC)
                }
            }
            row.addView(makeText(style.first, 13.5f, "#FFFFFF", true))
            row.addView(makeText(style.second, 11.5f, "#94A3B8"))
            rows.add(row)
            styleCard.addView(row, spacedParams())
        }
        paintRows()

        val audioCard = makeCard("Bass & Glow")
        audioCard.addView(
            makeSlider(
                "Bass Sensitivity",
                5,
                30,
                (EdgeConfig.bassSensitivity * 10f).roundToInt(),
                { String.format(Locale.US, "%.1f×", it / 10f) }
            ) {
                EdgeConfig.bassSensitivity = it / 10f
                save()
            }
        )
        audioCard.addView(
            makeSlider(
                "Glow Softness / Spread",
                5,
                20,
                (EdgeConfig.glowSpread * 10f).roundToInt(),
                { String.format(Locale.US, "%.1f×", it / 10f) }
            ) {
                EdgeConfig.glowSpread = it / 10f
                save()
            }
        )

        val artCard = makeCard("Album Art Colors")
        artCard.addView(makeSwitch("Auto-Match Album Art Colors", EdgeConfig.albumArtColors) {
            EdgeConfig.albumArtColors = it
            save()
            if (it && !hasListenerAccess()) {
                toast("Needs Notification Access (Colors & Perms tab)")
            }
        })
        artCard.addView(
            makeNote("Uses the playing track's artwork. When off or unavailable, your theme colors are used.")
        )

        column.addView(styleCard)
        column.addView(audioCard)
        column.addView(artCard)
        return column
    }

    private fun buildAlertsTab(): View {
        val column = makeColumn()

        val pillCard = makeCard("Morphing Camera Pill")
        pillCard.addView(makeSwitch("Expand Camera Ring into a Pill", EdgeConfig.cameraPillEnabled) {
            EdgeConfig.cameraPillEnabled = it
            save()
            setPreviewMode(MODE_PILL)
        })
        pillCard.addView(makeNote("Shows the track while music plays, or the app name when an alert arrives."))

        val alertCard = makeCard("Notification Flash")
        alertCard.addView(makeSwitch("Flash Edge & Camera on Notifications", EdgeConfig.notifFlashEnabled) {
            EdgeConfig.notifFlashEnabled = it
            save()
        })
        alertCard.addView(makeSwitch("App-Matched Signature Colors", EdgeConfig.appMatchedColors) {
            EdgeConfig.appMatchedColors = it
            save()
        })
        alertCard.addView(
            makeSlider("Flash Duration", 3, 15, EdgeConfig.notifDurationSec, { "${it}s" }) {
                EdgeConfig.notifDurationSec = it
                save()
            }
        )
        alertCard.addView(makeCardButton("Preview Notification Flash (5s)", "#0E7490") {
            setPreviewMode(MODE_ALERT)
            if (EdgeOverlayService.isRunning) {
                EdgeOverlayService.triggerNotificationFlashPreview()
            } else {
                toast("Showing in mini preview. Tap Start Glow for full screen")
            }
        })

        val wakeCard = makeCard("Screen Wake & Battery")
        wakeCard.addView(makeSwitch("Screen-Wake \"Hello Sweep\"", EdgeConfig.wakeSweepEnabled) {
            EdgeConfig.wakeSweepEnabled = it
            save()
        })
        wakeCard.addView(makeSwitch("Low-Battery Red Pulse (< 15%)", EdgeConfig.lowBatteryPulseEnabled) {
            EdgeConfig.lowBatteryPulseEnabled = it
            save()
        })
        wakeCard.addView(makeCardButton("Preview Wake Sweep", "#312E81") {
            setPreviewMode(MODE_MUSIC)
            previewView.startSweep()
            if (EdgeOverlayService.isRunning) {
                EdgeOverlayService.triggerWakeSweep()
            }
        })

        val quietCard = makeCard("Night Quiet Hours")
        quietCard.addView(makeSwitch("Enable Quiet Hours", EdgeConfig.quietEnabled) {
            EdgeConfig.quietEnabled = it
            save()
        })
        quietCard.addView(makeTimeRow("Starts", EdgeConfig.quietStartHour, EdgeConfig.quietStartMin) { h, m ->
            EdgeConfig.quietStartHour = h
            EdgeConfig.quietStartMin = m
            save()
        })
        quietCard.addView(makeTimeRow("Ends", EdgeConfig.quietEndHour, EdgeConfig.quietEndMin) { h, m ->
            EdgeConfig.quietEndHour = h
            EdgeConfig.quietEndMin = m
            save()
        })
        quietCard.addView(makeNote("Silences notification flashes, wake sweeps and charging glows."))

        column.addView(pillCard)
        column.addView(alertCard)
        column.addView(wakeCard)
        column.addView(quietCard)
        return column
    }

    private fun buildWheelTab(): View {
        val column = makeColumn()
        val card = makeCard("Bhoochakram Charging Wheel")

        card.addView(makeSwitch("Enable Charging Wheel", EdgeConfig.chargingSurgeEnabled) {
            EdgeConfig.chargingSurgeEnabled = it
            save()
        })
        card.addView(makeSwitch("Lock Screen Only", EdgeConfig.chakraLockScreenOnly) {
            EdgeConfig.chakraLockScreenOnly = it
            save()
        })

        card.addView(makeText("Charging Label", 12.5f, "#E2E8F0").apply {
            setPadding(0, dp(8), 0, dp(6))
        })
        val input = EditText(this).apply {
            setText(EdgeConfig.chargingLabel)
            hint = DEFAULT_LABEL
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(color("#64748B"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(24))
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded("#0B0F19", 11, "#334155")
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val clean = s?.toString()?.trim().orEmpty()
                    EdgeConfig.chargingLabel = clean.ifEmpty { DEFAULT_LABEL }
                    save()
                }
            })
        }
        card.addView(input, spacedParams())

        val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            DEFAULT_LABEL,
            "⚡ SUPERVOOC",
            "⚡ TURBO CHARGE",
            "⚡ HYPERCHARGE",
            "⚡ DASH CHARGE"
        ).forEach { preset ->
            val chip = makeText(preset, 11.5f, "#00F5D4").apply {
                setPadding(dp(12), dp(7), dp(12), dp(7))
                background = rounded("#11262E", 999)
                setOnClickListener {
                    input.setText(preset)
                    input.setSelection(input.text.length)
                    setPreviewMode(MODE_WHEEL)
                }
            }
            chipRow.addView(
                chip,
                LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(7) }
            )
        }
        chipScroll.addView(chipRow)
        card.addView(chipScroll, spacedParams())

        card.addView(makeSlider("Spin Speed", 4, 24, EdgeConfig.chakraSpeed.roundToInt()) {
            EdgeConfig.chakraSpeed = it.toFloat()
            save()
            setPreviewMode(MODE_WHEEL)
        })
        card.addView(makeSlider("Circle Size", 90, 280, EdgeConfig.chakraRadius.roundToInt()) {
            EdgeConfig.chakraRadius = it.toFloat()
            save()
            setPreviewMode(MODE_WHEEL)
        })
        card.addView(
            makeSlider("Vertical Position", 25, 80, EdgeConfig.chakraVerticalPct.roundToInt(), { "$it%" }) {
                EdgeConfig.chakraVerticalPct = it.toFloat()
                save()
                setPreviewMode(MODE_WHEEL)
            }
        )
        card.addView(makeCardButton("Preview Lock Wheel", "#065F46") {
            setPreviewMode(MODE_WHEEL)
            val intent = Intent(this, ChargingLockActivity::class.java)
                .putExtra(ChargingLockActivity.EXTRA_PREVIEW, true)
            startSafely(intent)
        })

        column.addView(card)
        return column
    }

    private fun buildColorsTab(): View {
        val column = makeColumn()

        val themeCard = makeCard("Edge Themes")
        val themeRows = mutableListOf<LinearLayout>()
        fun paintThemes() {
            themeRows.forEachIndexed { index, row ->
                val selected = index == EdgeConfig.themeIndex
                row.background = rounded(
                    if (selected) "#2A2152" else "#182132",
                    13,
                    if (selected) "#A78BFA" else "#1E293B"
                )
            }
        }
        val names = listOf(
            "Cyan & Purple Neon",
            "Fire Red & Gold",
            "Emerald & Electric Blue",
            "RGB Rainbow Spectrum",
            "My Custom Gradient"
        )
        names.forEachIndexed { index, name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                setOnClickListener {
                    EdgeConfig.themeIndex = index
                    save()
                    paintThemes()
                }
            }
            row.addView(
                makeText(name, 13f, "#FFFFFF"),
                LinearLayout.LayoutParams(0, wrapContent, 1f)
            )
            themeRows.add(row)
            themeCard.addView(row, spacedParams())
        }
        paintThemes()

        val mixer = makeCard("Custom 2 / 3-Color Mixer")
        val useCustom = {
            EdgeConfig.themeIndex = 4
            save()
            paintThemes()
        }
        mixer.addView(makeSwitch("Use 3 Colors", EdgeConfig.useThreeColors) {
            EdgeConfig.useThreeColors = it
            useCustom()
        })
        mixer.addView(makeHueRow("Color 1", EdgeConfig.customHue1) {
            EdgeConfig.customHue1 = it
            useCustom()
        })
        mixer.addView(makeHueRow("Color 2", EdgeConfig.customHue2) {
            EdgeConfig.customHue2 = it
            useCustom()
        })
        mixer.addView(makeHueRow("Color 3", EdgeConfig.customHue3) {
            EdgeConfig.customHue3 = it
            useCustom()
        })

        val perms = makeCard("Permissions & Startup")
        val overlay = makePermissionRow("Display Over Other Apps") { openOverlaySettings() }
        overlayBadge = overlay.second
        perms.addView(overlay.first, spacedParams())

        val audio = makePermissionRow("Audio Visualizer (Microphone)") {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQ_AUDIO
            )
        }
        audioBadge = audio.second
        perms.addView(audio.first, spacedParams())

        val listener = makePermissionRow("Notification Access") { openListenerSettings() }
        listenerBadge = listener.second
        perms.addView(listener.first, spacedParams())

        val postNotif = makePermissionRow("Service Notification") { requestPostNotifications() }
        postNotifBadge = postNotif.second
        perms.addView(postNotif.first, spacedParams())

        perms.addView(makeNote("Greyed out on Android 13+? Open App info → ⋮ → Allow restricted settings."))
        perms.addView(makeCardButton("Open App Info", "#1E293B") { openAppInfo() })
        perms.addView(makeSwitch("Auto-Start After Reboot", EdgeConfig.autoStartBoot) {
            EdgeConfig.autoStartBoot = it
            save()
        })

        val system = makeCard("Help & Reset")
        system.addView(makeCardButton("Brand Battery Guide", "#0E7490") { showBatteryGuide() })
        system.addView(makeCardButton("Reset to Defaults", "#7F1D1D") { confirmReset() })

        column.addView(themeCard)
        column.addView(mixer)
        column.addView(perms)
        column.addView(system)
        return column
    }

    // ---------------------------------------------------------------------------------------------
    // Actions
    // ---------------------------------------------------------------------------------------------

    private fun startGlow() {
        if (!Settings.canDrawOverlays(this)) {
            toast("Allow Display Over Other Apps first")
            switchTab(4)
            return
        }
        if (!hasAudioPermission()) {
            toast("Allow the audio permission first")
            switchTab(4)
            return
        }
        EdgeConfig.wasRunning = true
        save()
        try {
            ContextCompat.startForegroundService(this, Intent(this, EdgeOverlayService::class.java))
        } catch (_: Exception) {
            toast("Android blocked the service. Check the battery guide")
        }
        scheduleRefresh()
    }

    private fun stopGlow() {
        EdgeConfig.wasRunning = false
        save()
        stopService(Intent(this, EdgeOverlayService::class.java))
        scheduleRefresh()
    }

    private fun scheduleRefresh() {
        statusDot.removeCallbacks(refreshRunnable)
        statusDot.postDelayed(refreshRunnable, 400L)
    }

    private fun refreshStatus() {
        val running = EdgeOverlayService.isRunning
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color(if (running) "#00E676" else "#64748B"))
        }
        statusDot.clearAnimation()
        if (running) {
            statusDot.startAnimation(AlphaAnimation(1f, 0.25f).apply {
                duration = 900L
                repeatMode = Animation.REVERSE
                repeatCount = Animation.INFINITE
            })
        }
        statusText.text = when {
            !running -> "Standby. Tap Start Glow or use the Quick Settings tile"
            hasListenerAccess() -> "Active. Music, alerts and charging wheel armed"
            else -> "Active. Allow Notification Access for alerts"
        }
    }

    private fun refreshBadges() {
        updateBadge(overlayBadge, Settings.canDrawOverlays(this))
        updateBadge(audioBadge, hasAudioPermission())
        updateBadge(listenerBadge, hasListenerAccess())
        updateBadge(postNotifBadge, NotificationManagerCompat.from(this).areNotificationsEnabled())
    }

    private fun updateBadge(badge: TextView?, granted: Boolean) {
        badge ?: return
        badge.text = if (granted) "Allowed" else "Enable"
        badge.setTextColor(color(if (granted) "#00E676" else "#FBBF24"))
        badge.background = rounded(if (granted) "#0B291E" else "#2B210B", 999)
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasListenerAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun openOverlaySettings() {
        startSafely(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
        )
    }

    private fun openListenerSettings() {
        startSafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openAppInfo() {
        startSafely(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
        )
    }

    private fun requestPostNotifications() {
        val needsPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && needsPrompt) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQ_NOTIF
            )
        } else {
            startSafely(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            toast("This screen isn't available on your phone")
        }
    }

    private fun showBatteryGuide() {
        val guide = """
            Menu names vary by software version.

            REALME / OPPO / ONEPLUS
            App info → Battery usage → allow background activity and auto launch.
            Lock the app in Recents.

            SAMSUNG
            App info → Battery → Unrestricted.
            Keep AuraEdge out of Sleeping apps.

            XIAOMI / REDMI / POCO
            App info → enable Autostart.
            Battery saver → No restrictions.
            Other permissions → Show on Lock screen and pop-up windows in background.

            VIVO / IQOO
            Enable Autostart.
            Battery → allow high background power use.

            MOTOROLA / PIXEL
            App info → App battery usage → Unrestricted.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Brand Battery Guide")
            .setMessage(guide)
            .setPositiveButton("Open App Info") { _, _ -> openAppInfo() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("Reset to defaults?")
            .setMessage("All sliders, colors, styles and labels go back to their original values.")
            .setPositiveButton("Reset") { _, _ ->
                EdgeConfig.resetToDefaults()
                save()
                switchTab(activeTab)
                toast("Settings reset")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun save() {
        EdgeConfig.save(this)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------------------------------------
    // View factories
    // ---------------------------------------------------------------------------------------------

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(value: Number): Int =
        (value.toFloat() * resources.displayMetrics.density).roundToInt()

    private fun color(hex: String): Int = Color.parseColor(hex)

    private fun rounded(fill: String, radiusDp: Int, stroke: String? = null): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.setColor(color(fill))
        drawable.cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) {
            drawable.setStroke(dp(1), color(stroke))
        }
        return drawable
    }

    private fun spacedParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(matchParent, wrapContent).apply { bottomMargin = dp(8) }

    private fun makeText(value: String, sizeSp: Float, hex: String, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = sizeSp
            setTextColor(color(hex))
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun makeNote(value: String): TextView =
        makeText(value, 11.5f, "#94A3B8").apply { setPadding(0, dp(2), 0, dp(8)) }

    private fun makeColumn(): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun makeCard(title: String): LinearLayout {
        val card = makeColumn()
        card.setPadding(dp(16), dp(14), dp(16), dp(10))
        card.background = rounded("#111724", 18, "#25314A")
        card.layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            bottomMargin = dp(10)
        }
        card.addView(makeText(title, 14f, "#A78BFA", true).apply { setPadding(0, 0, 0, dp(8)) })
        return card
    }

    private fun makeButton(label: String, fill: String, stroke: String, onClick: () -> Unit): TextView =
        makeText(label, 13.5f, "#FFFFFF", true).apply {
            gravity = Gravity.CENTER
            background = rounded(fill, 13, stroke)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun makeCardButton(label: String, fill: String, onClick: () -> Unit): TextView =
        makeText(label, 13f, "#FFFFFF", true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded(fill, 12)
            isClickable = true
            isFocusable = true
            layoutParams = spacedParams()
            setOnClickListener { onClick() }
        }

    private fun makeSwitch(label: String, initial: Boolean, onToggle: (Boolean) -> Unit): SwitchCompat {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        return SwitchCompat(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            isChecked = initial
            setPadding(0, dp(7), 0, dp(7))
            thumbTintList = ColorStateList(states, intArrayOf(color("#00F5D4"), color("#94A3B8")))
            trackTintList = ColorStateList(states, intArrayOf(color("#14665C"), color("#334155")))
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent)
            setOnCheckedChangeListener { _, checked -> onToggle(checked) }
        }
    }

    private fun makeSeekBar(maxProgress: Int, initial: Int, onUser: (Int) -> Unit): SeekBar =
        SeekBar(this).apply {
            max = maxProgress
            progress = initial.coerceIn(0, maxProgress)
            progressTintList = ColorStateList.valueOf(color("#8B5CF6"))
            thumbTintList = ColorStateList.valueOf(color("#00F5D4"))
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) onUser(value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

    private fun makeSlider(
        label: String,
        minValue: Int,
        maxValue: Int,
        initial: Int,
        format: (Int) -> String = { it.toString() },
        onChange: (Int) -> Unit
    ): LinearLayout {
        val box = makeColumn()
        box.setPadding(0, dp(4), 0, dp(8))
        val start = initial.coerceIn(minValue, maxValue)
        val valueLabel = makeText("$label: ${format(start)}", 12.5f, "#E2E8F0")
        box.addView(valueLabel)
        box.addView(makeSeekBar(maxValue - minValue, start - minValue) { progress ->
            val actual = minValue + progress
            valueLabel.text = "$label: ${format(actual)}"
            onChange(actual)
        })
        return box
    }

    private fun makeHueRow(label: String, initialHue: Float, onPick: (Float) -> Unit): LinearLayout {
        val box = makeColumn()
        box.setPadding(0, dp(6), 0, dp(10))

        fun hueColor(hue: Float): Int = Color.HSVToColor(floatArrayOf(hue, 0.95f, 1f))

        val swatchShape = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(hueColor(initialHue))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val swatch = View(this).apply { background = swatchShape }
        header.addView(
            swatch,
            LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) }
        )
        header.addView(makeText(label, 12.5f, "#E2E8F0"))

        val seekBar = makeSeekBar(360, initialHue.roundToInt()) {
            swatchShape.setColor(hueColor(it.toFloat()))
            onPick(it.toFloat())
        }

        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0f, 45f, 130f, 180f, 220f, 280f, 330f).forEach { hue ->
            val chip = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(hueColor(hue))
                }
                setOnClickListener {
                    seekBar.progress = hue.toInt()
                    swatchShape.setColor(hueColor(hue))
                    onPick(hue)
                }
            }
            chips.addView(
                chip,
                LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(10) }
            )
        }

        box.addView(header)
        box.addView(seekBar)
        box.addView(chips)
        return box
    }

    private fun makeTimeRow(
        label: String,
        hour: Int,
        minute: Int,
        onPick: (Int, Int) -> Unit
    ): TextView {
        var currentHour = hour
        var currentMinute = minute
        fun caption(): String =
            String.format(Locale.US, "%s at %02d:%02d", label, currentHour, currentMinute)

        val row = makeText(caption(), 13f, "#FFFFFF").apply {
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded("#182132", 12)
            layoutParams = spacedParams()
        }
        row.setOnClickListener {
            TimePickerDialog(
                this,
                { _, h, m ->
                    currentHour = h
                    currentMinute = m
                    row.text = caption()
                    onPick(h, m)
                },
                currentHour,
                currentMinute,
                true
            ).show()
        }
        return row
    }

    private fun makePermissionRow(title: String, onClick: () -> Unit): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded("#182132", 12)
            setOnClickListener { onClick() }
        }
        row.addView(
            makeText(title, 13f, "#FFFFFF"),
            LinearLayout.LayoutParams(0, wrapContent, 1f)
        )
        val badge = makeText("Check", 11f, "#FBBF24", true).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        row.addView(badge)
        return Pair(row, badge)
    }

    // ---------------------------------------------------------------------------------------------
    // Live mini-phone preview
    // ---------------------------------------------------------------------------------------------

    inner class HybridPreviewView(context: Context) : View(context) {
        var mode: Int = MODE_MUSIC
            set(value) {
                field = value
                invalidate()
            }

        private val renderer = AuraRenderer()
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#06080E")
        }
        private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#3A4966")
        }
        private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.BLACK
        }
        private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = Color.parseColor("#94A3B8")
        }
        private val body = RectF()

        private val demoPackages = arrayOf(
            "com.whatsapp",
            "org.telegram.messenger",
            "com.instagram.android",
            "com.google.android.youtube",
            "com.google.android.dialer",
            "com.snapchat.android"
        )
        private val demoNames = arrayOf(
            "WhatsApp",
            "Telegram",
            "Instagram",
            "YouTube",
            "Phone",
            "Snapchat"
        )

        private var angle = 0f
        private var wheelAngle = 0f
        private var phase = 0f
        private var pillProgress = 0f
        private var sweepStart = 0L

        fun startSweep() {
            sweepStart = SystemClock.uptimeMillis()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val metrics = resources.displayMetrics
            val unit = w / min(metrics.widthPixels, metrics.heightPixels).toFloat()
            val now = SystemClock.uptimeMillis()

            phase += 0.14f
            val level = 0.25f + 0.65f * abs(sin(phase * 0.9f))
            angle = (angle + EdgeConfig.spinSpeed + level * 2.5f) % 360f
            wheelAngle = (wheelAngle + EdgeConfig.chakraSpeed) % 360f

            val corner = (EdgeConfig.cornerRadius * unit).coerceIn(0f, w * 0.3f)
            val stroke = (EdgeConfig.strokeWidth * unit * 1.4f).coerceAtLeast(2f)
            val camX = w * (EdgeConfig.cameraXPct / 100f)
            val camY = EdgeConfig.cameraY * unit
            val camR = (EdgeConfig.cameraRadius * unit).coerceAtLeast(4f)

            body.set(1f, 1f, w - 1f, h - 1f)
            canvas.drawRoundRect(body, corner, corner, bodyPaint)

            val demo = ((now / 1800L) % demoPackages.size).toInt()
            val alertColors = if (EdgeConfig.appMatchedColors) {
                EdgeConfig.appPaletteForPackage(demoPackages[demo]) ?: EdgeConfig.currentColors()
            } else {
                EdgeConfig.currentColors()
            }
            val colors = when (mode) {
                MODE_ALERT -> alertColors
                MODE_WHEEL -> BhoochakramRenderer.bhoochakramColors
                else -> EdgeConfig.currentColors()
            }

            renderer.drawEdge(
                canvas, w, h, colors, angle, phase, level, 1f,
                EdgeConfig.animStyle, corner, stroke, EdgeConfig.glowSpread, unit
            )

            canvas.drawCircle(camX, camY, camR * 0.62f, holePaint)

            val wantsPill = EdgeConfig.cameraPillEnabled && (mode == MODE_PILL || mode == MODE_ALERT)
            pillProgress += ((if (wantsPill) 1f else 0f) - pillProgress) * 0.16f

            if (EdgeConfig.cameraRingEnabled && pillProgress < 0.05f) {
                renderer.drawCameraRing(canvas, camX, camY, camR, colors, angle, level, 1f, unit)
            }
            if (pillProgress >= 0.05f) {
                val isMusic = mode != MODE_ALERT
                renderer.drawPill(
                    canvas, camX, camY, camR, pillProgress, colors,
                    if (isMusic) "Midnight Drive" else demoNames[demo],
                    if (isMusic) "Demo Artist" else "New alert",
                    isMusic, phase, level, 1f, w, unit
                )
            }

            if (mode == MODE_WHEEL) {
                BhoochakramRenderer.drawWheel(
                    canvas = canvas,
                    cx = w / 2f,
                    cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                    chakraAngle = wheelAngle,
                    phase = phase,
                    alphaFactor = 1f,
                    batteryPercent = 85,
                    overrideRadius = (EdgeConfig.chakraRadius * unit).coerceIn(16f, w * 0.36f),
                    labelText = EdgeConfig.chargingLabel
                )
            } else {
                captionPaint.textSize = w * 0.085f
                val caption = when (mode) {
                    MODE_ALERT -> "Alert Flash"
                    MODE_PILL -> "Camera Pill"
                    else -> "Music Beat"
                }
                canvas.drawText(caption, w / 2f, h * 0.53f, captionPaint)
            }

            val elapsed = now - sweepStart
            if (sweepStart > 0L && elapsed < 2000L) {
                renderer.drawWakeSweep(
                    canvas, w, h, colors, elapsed / 2000f,
                    camX, camY, camR, corner, stroke, unit
                )
            }

            canvas.drawRoundRect(body, corner, corner, framePaint)
            postInvalidateDelayed(16L)
        }
    }
}
