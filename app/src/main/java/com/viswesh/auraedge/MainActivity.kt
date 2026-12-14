package com.viswesh.auraedge

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var previewView: HybridPreviewView
    private lateinit var tabContentHolder: FrameLayout

    private val tabButtons = mutableListOf<TextView>()
    private val previewModeButtons = mutableListOf<TextView>()
    private var activeTabIndex = 0

    private var permOverlayBadge: TextView? = null
    private var permAudioBadge: TextView? = null
    private var permNotifListenerBadge: TextView? = null
    private var permPostNotifBadge: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeConfig.load(this)

        val rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#070A10"))
            setPadding(38, 56, 38, 28)
        }

        // 1. Top Header Bar
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 0, 4, 14)
        }

        val titleText = TextView(this).apply {
            text = "AuraEdge"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }

        val versionPill = TextView(this).apply {
            text = "v4 HYBRID"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00F5D4"))
            setPadding(20, 8, 20, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#11262E"))
                cornerRadius = 999f
                setStroke(2, Color.parseColor("#00F5D4"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(18, 0, 0, 0) }
        }

        headerRow.addView(titleText)
        headerRow.addView(versionPill)

        // Status Pill Row
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(22, 14, 22, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0E131F"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 18) }
        }

        statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(22, 22).apply {
                setMargins(0, 0, 16, 0)
            }
        }

        statusText = TextView(this).apply {
            textSize = 12.5f
            setTextColor(Color.parseColor("#CBD5E1"))
        }

        statusRow.addView(statusDot)
        statusRow.addView(statusText)

        // Start / Stop Action Row
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 18) }
        }

        val btnStart = createActionButton("▶  Start Glow", "#7C3AED", "#A78BFA") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Grant Display Over Other Apps first", Toast.LENGTH_SHORT).show()
                switchToTab(3)
                return@createActionButton
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(this, "Grant Microphone Audio permission first", Toast.LENGTH_SHORT).show()
                switchToTab(3)
                return@createActionButton
            }
            EdgeConfig.wasRunning = true
            EdgeConfig.save(this)
            ContextCompat.startForegroundService(this, Intent(this, EdgeOverlayService::class.java))
            refreshStatusUI()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.35f)
                .apply { setMargins(0, 0, 12, 0) }
        }

        val btnStop = createActionButton("■  Stop", "#161E2E", "#334155") {
            EdgeConfig.wasRunning = false
            EdgeConfig.save(this)
            stopService(Intent(this, EdgeOverlayService::class.java))
            refreshStatusUI()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.85f)
                .apply { setMargins(12, 0, 0, 0) }
        }

        actionRow.addView(btnStart)
        actionRow.addView(btnStop)

        // 2. Pinned Live Interactive Mini-Preview Deck
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0D121D"))
                cornerRadius = 32f
                setStroke(2, Color.parseColor("#232F46"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 18) }
        }

        previewView = HybridPreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(215, 385)
        }

        val previewControlsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }

        val previewTitle = TextView(this).apply {
            text = "LIVE STUDIO PREVIEW"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, 12)
        }
        previewControlsCol.addView(previewTitle)

        val previewModes = listOf(
            "Music Beat" to 0,
            "Alert Flash" to 1,
            "Charging Wheel" to 2
        )
        previewModes.forEach { (label, modeIdx) ->
            val pill = TextView(this).apply {
                text = label
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(22, 14, 22, 14)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 10) }
                setOnClickListener {
                    setPreviewMode(modeIdx)
                }
            }
            previewModeButtons.add(pill)
            previewControlsCol.addView(pill)
        }

        previewCard.addView(previewView)
        previewCard.addView(previewControlsCol)

        // 3. Segmented Hybrid Navigation Tabs
        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
        }

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val tabTitles = listOf(
            "Fit & Edge",
            "Alerts & Wake",
            "Charging Wheel",
            "Colors & Perms"
        )
        tabTitles.forEachIndexed { idx, title ->
            val tabBtn = TextView(this).apply {
                text = title
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(28, 16, 28, 16)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 12, 0) }
                setOnClickListener { switchToTab(idx) }
            }
            tabButtons.add(tabBtn)
            tabRow.addView(tabBtn)
        }
        tabScroll.addView(tabRow)

        // 4. Scrollable Tab Content Area
        val contentScroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        tabContentHolder = FrameLayout(this)
        contentScroll.addView(tabContentHolder)

        rootContainer.addView(headerRow)
        rootContainer.addView(statusRow)
        rootContainer.addView(actionRow)
        rootContainer.addView(previewCard)
        rootContainer.addView(tabScroll)
        rootContainer.addView(contentScroll)

        setContentView(rootContainer)

        setPreviewMode(0)
        switchToTab(0)
        refreshStatusUI()
    }

    override fun onResume() {
        super.onResume()
        refreshStatusUI()
        refreshPermissionBadges()
    }

    private fun refreshStatusUI() {
        val running = EdgeOverlayService.isRunning
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (running) Color.parseColor("#00E676") else Color.parseColor("#64748B"))
        }
        statusText.text = if (running) {
            if (isNotificationAccessEnabled()) {
                "Active — Beat, Notification & Lock Wheel Armed"
            } else {
                "Active — Beat & Wheel Ready (Grant Alert Access in Tab 4)"
            }
        } else {
            "Standby — Tap Start Glow or use Quick Settings Tile"
        }
    }

    private fun setPreviewMode(mode: Int) {
        previewView.previewMode = mode
        previewModeButtons.forEachIndexed { idx, btn ->
            val selected = idx == mode
            btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#94A3B8"))
            btn.background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor("#25324B") else Color.parseColor("#131A29"))
                cornerRadius = 18f
                if (selected) setStroke(2, Color.parseColor("#38BDF8"))
            }
        }
    }

    private fun switchToTab(index: Int) {
        activeTabIndex = index
        tabButtons.forEachIndexed { idx, btn ->
            val selected = idx == index
            btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#94A3B8"))
            btn.background = GradientDrawable().apply {
                setColor(if (selected) Color.parseColor("#7C3AED") else Color.parseColor("#111724"))
                cornerRadius = 999f
                setStroke(2, if (selected) Color.parseColor("#C4B5FD") else Color.parseColor("#1E293B"))
            }
        }

        tabContentHolder.removeAllViews()
        val panel = when (index) {
            0 -> buildFitAndEdgeTab()
            1 -> buildAlertsAndWakeTab()
            2 -> buildChargingWheelTab()
            else -> buildColorsAndPermsTab()
        }
        tabContentHolder.addView(panel)
        if (index == 3) {
            refreshPermissionBadges()
        }
    }

    // TAB 0: Fit & Edge
    private fun buildFitAndEdgeTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val behaviorCard = createCard("Edge & Camera Cutout Behavior")
        behaviorCard.addView(
            createSwitchRow("Auto-Hide Edge Glow When Music Pauses", EdgeConfig.autoHidePaused) { checked ->
                EdgeConfig.autoHidePaused = checked
                EdgeConfig.save(this)
            }
        )
        behaviorCard.addView(
            createSwitchRow("Punch-Hole Camera Cutout Ring", EdgeConfig.cameraRingEnabled) { checked ->
                EdgeConfig.cameraRingEnabled = checked
                EdgeConfig.save(this)
            }
        )

        val fitCard = createCard("Universal Screen & Camera Alignment")
        fitCard.addView(
            createSliderRow("Corner Curve (Screen Fit)", 0, 180, EdgeConfig.cornerRadius.toInt()) { v ->
                EdgeConfig.cornerRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        fitCard.addView(
            createSliderRow("Edge Thickness", 4, 36, EdgeConfig.strokeWidth.toInt()) { v ->
                EdgeConfig.strokeWidth = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        fitCard.addView(
            createSliderRow("Color Flow Speed", 1, 10, EdgeConfig.spinSpeed.toInt()) { v ->
                EdgeConfig.spinSpeed = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        fitCard.addView(
            createSliderRow("Camera Left / Right Position (%)", 10, 90, EdgeConfig.cameraXPct.toInt()) { v ->
                EdgeConfig.cameraXPct = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        fitCard.addView(
            createSliderRow("Camera Top Position", 20, 180, EdgeConfig.cameraY.toInt()) { v ->
                EdgeConfig.cameraY = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        fitCard.addView(
            createSliderRow("Camera Ring Size", 15, 75, EdgeConfig.cameraRadius.toInt()) { v ->
                EdgeConfig.cameraRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )

        col.addView(behaviorCard)
        col.addView(fitCard)
        return col
    }

    // TAB 1: Alerts & Wake (v4 Core)
    private fun buildAlertsAndWakeTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val alertCard = createCard("Notification Edge & Camera Alerts")
        alertCard.addView(
            createSwitchRow("Flash Edge & Camera on Notifications", EdgeConfig.notifFlashEnabled) { checked ->
                EdgeConfig.notifFlashEnabled = checked
                EdgeConfig.save(this)
            }
        )
        alertCard.addView(
            createSwitchRow("App-Matched Signature Glow Colors", EdgeConfig.appMatchedColors) { checked ->
                EdgeConfig.appMatchedColors = checked
                EdgeConfig.save(this)
            }
        )
        alertCard.addView(
            createSliderRow("Notification Flash Duration (sec)", 3, 15, EdgeConfig.notifDurationSec) { v ->
                EdgeConfig.notifDurationSec = v
                EdgeConfig.save(this)
            }
        )

        val appLegend = TextView(this).apply {
            text = "App Signatures: WhatsApp Emerald • Telegram Sky • Instagram Magenta • YouTube/Gmail Crimson • Calls Gold"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 4, 0, 18)
        }
        alertCard.addView(appLegend)

        alertCard.addView(
            createCardButton("Preview Notification Flash (5s)", "#0E7490") {
                setPreviewMode(1)
                EdgeOverlayService.triggerNotificationFlashPreview()
                if (!EdgeOverlayService.isRunning) {
                    Toast.makeText(
                        this,
                        "Previewing in Mini-Deck — tap Start Glow for full screen",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )

        alertCard.addView(
            createCardButton("Allow Notification Access", "#1E293B") {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                Toast.makeText(
                    this,
                    "If grayed out on Android 13+, open App info → ⋮ → Allow restricted settings first",
                    Toast.LENGTH_LONG
                ).show()
            }
        )

        val wakeCard = createCard("Screen Wake & Battery Alerts")
        wakeCard.addView(
            createSwitchRow("Screen-Wake \"Hello Sweep\" Glow", EdgeConfig.wakeSweepEnabled) { checked ->
                EdgeConfig.wakeSweepEnabled = checked
                EdgeConfig.save(this)
            }
        )
        wakeCard.addView(
            createSwitchRow("Low-Battery Red Pulse (< 15%)", EdgeConfig.lowBatteryPulseEnabled) { checked ->
                EdgeConfig.lowBatteryPulseEnabled = checked
                EdgeConfig.save(this)
            }
        )
        wakeCard.addView(
            createCardButton("Preview Screen-Wake Sweep", "#312E81") {
                setPreviewMode(0)
                EdgeOverlayService.triggerWakeSweep()
            }
        )

        col.addView(alertCard)
        col.addView(wakeCard)
        return col
    }

    // TAB 2: Charging Wheel
    private fun buildChargingWheelTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val wheelCard = createCard("Bhoochakram Charging Wheel")
        wheelCard.addView(
            createSwitchRow("Enable Bhoochakram Charging Wheel", EdgeConfig.chargingSurgeEnabled) { checked ->
                EdgeConfig.chargingSurgeEnabled = checked
                EdgeConfig.save(this)
            }
        )
        wheelCard.addView(
            createSwitchRow("Lock Screen Only (Hide Wheel When Unlocked)", EdgeConfig.chakraLockScreenOnly) { checked ->
                EdgeConfig.chakraLockScreenOnly = checked
                EdgeConfig.save(this)
            }
        )

        // Custom Charging Badge Text Input + Brand Presets
        val labelHeader = TextView(this).apply {
            text = "Charging Badge Label (Custom or Brand Preset)"
            textSize = 13f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 10, 0, 8)
        }
        wheelCard.addView(labelHeader)

        val labelInput = EditText(this).apply {
            setText(EdgeConfig.chargingLabel)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            hint = "⚡ SUPERVOOC"
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setPadding(24, 18, 24, 18)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0B0F19"))
                cornerRadius = 18f
                setStroke(2, Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 12) }

            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val clean = s?.toString()?.trim().orEmpty()
                    EdgeConfig.chargingLabel = if (clean.isEmpty()) "⚡ CHARGING" else clean
                    EdgeConfig.save(this@MainActivity)
                }
            })
        }
        wheelCard.addView(labelInput)

        val presetScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 18) }
        }
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val presets = listOf(
            "⚡ SUPERVOOC",
            "⚡ FAST CHARGING",
            "⚡ TURBO CHARGE",
            "⚡ HYPERCHARGE"
        )
        presets.forEach { preset ->
            val chip = TextView(this).apply {
                text = preset
                textSize = 11.5f
                setTextColor(Color.parseColor("#00F5D4"))
                setPadding(20, 10, 20, 10)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#11262E"))
                    cornerRadius = 999f
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 10, 0) }
                setOnClickListener {
                    labelInput.setText(preset)
                    setPreviewMode(2)
                }
            }
            presetRow.addView(chip)
        }
        presetScroll.addView(presetRow)
        wheelCard.addView(presetScroll)

        wheelCard.addView(
            createSliderRow("Bhoochakram Spin Speed", 4, 24, EdgeConfig.chakraSpeed.toInt()) { v ->
                EdgeConfig.chakraSpeed = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        wheelCard.addView(
            createSliderRow("Bhoochakram Circle Size", 90, 280, EdgeConfig.chakraRadius.toInt()) { v ->
                EdgeConfig.chakraRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        wheelCard.addView(
            createSliderRow("Vertical Screen Position (%)", 25, 80, EdgeConfig.chakraVerticalPct.toInt()) { v ->
                EdgeConfig.chakraVerticalPct = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        wheelCard.addView(
            createCardButton("Preview Full-Screen Lock Wheel", "#065F46") {
                setPreviewMode(2)
                startActivity(Intent(this, ChargingLockActivity::class.java))
            }
        )

        col.addView(wheelCard)
        return col
    }

    // TAB 3: Colors & Perms
    private fun buildColorsAndPermsTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Preset Themes Card
        val themeCard = createCard("Preset Neon Edge Themes")
        val themeNames = listOf(
            "Cyan & Purple Neon",
            "Fire Red & Gold",
            "Emerald & Electric Blue",
            "RGB Rainbow Spectrum"
        )
        themeNames.forEachIndexed { index, name ->
            themeCard.addView(
                createCardButton(name, "#1E293B") {
                    EdgeConfig.themeIndex = index
                    EdgeConfig.save(this)
                    Toast.makeText(this, "Applied: $name", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Custom Gradient Builder Card
        val customCard = createCard("Custom 2 / 3-Color Gradient Mixer")
        customCard.addView(
            createSwitchRow("Use 3 Colors (Off = 2-Color Gradient)", EdgeConfig.useThreeColors) { checked ->
                EdgeConfig.useThreeColors = checked
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
            }
        )
        customCard.addView(
            createHueRow("Color 1", EdgeConfig.customHue1) { hue ->
                EdgeConfig.customHue1 = hue
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
            }
        )
        customCard.addView(
            createHueRow("Color 2", EdgeConfig.customHue2) { hue ->
                EdgeConfig.customHue2 = hue
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
            }
        )
        customCard.addView(
            createHueRow("Color 3", EdgeConfig.customHue3) { hue ->
                EdgeConfig.customHue3 = hue
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
            }
        )
        customCard.addView(
            createCardButton("Activate Custom Gradient", "#4C1D95") {
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
                Toast.makeText(this, "Custom Gradient Active!", Toast.LENGTH_SHORT).show()
            }
        )

        // Permissions & System Card
        val permCard = createCard("Permissions & System Startup")

        val overlayRow = createPermissionStatusRow("Display Over Other Apps") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                Toast.makeText(this, "Overlay permission already enabled", Toast.LENGTH_SHORT).show()
            }
        }
        permOverlayBadge = overlayRow.second
        permCard.addView(overlayRow.first)

        val audioRow = createPermissionStatusRow("Microphone Audio Visualizer") {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        }
        permAudioBadge = audioRow.second
        permCard.addView(audioRow.first)

        val notifListenerRow = createPermissionStatusRow("Notification Flash Access") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            Toast.makeText(
                this,
                "If grayed out on Android 13+, open App info → ⋮ → Allow restricted settings first",
                Toast.LENGTH_LONG
            ).show()
        }
        permNotifListenerBadge = notifListenerRow.second
        permCard.addView(notifListenerRow.first)

        val postNotifRow = createPermissionStatusRow("Service Status Notification") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    102
                )
            } else {
                Toast.makeText(this, "Enabled automatically on this Android version", Toast.LENGTH_SHORT).show()
            }
        }
        permPostNotifBadge = postNotifRow.second
        permCard.addView(postNotifRow.first)

        permCard.addView(
            createSwitchRow("Auto-Start After Phone Reboot", EdgeConfig.autoStartBoot) { checked ->
                EdgeConfig.autoStartBoot = checked
                EdgeConfig.save(this)
            }
        )

        col.addView(themeCard)
        col.addView(customCard)
        col.addView(permCard)
        return col
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val cn = ComponentName(this, EdgeNotificationListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return !flat.isNullOrEmpty() && flat.contains(cn.flattenToString())
    }

    private fun refreshPermissionBadges() {
        updateBadge(permOverlayBadge, Settings.canDrawOverlays(this))
        updateBadge(
            permAudioBadge,
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
        updateBadge(permNotifListenerBadge, isNotificationAccessEnabled())
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        updateBadge(permPostNotifBadge, postGranted)
    }

    private fun updateBadge(badge: TextView?, granted: Boolean) {
        badge ?: return
        badge.text = if (granted) "Allowed" else "Enable"
        badge.setTextColor(if (granted) Color.parseColor("#00E676") else Color.parseColor("#FBBF24"))
        badge.background = GradientDrawable().apply {
            setColor(if (granted) Color.parseColor("#0B291E") else Color.parseColor("#2B210B"))
            cornerRadius = 999f
        }
    }

    private fun createPermissionStatusRow(
        title: String,
        onClick: () -> Unit
    ): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 18, 24, 18)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#182132"))
                cornerRadius = 20f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 12) }
            setOnClickListener { onClick() }
        }

        val label = TextView(this).apply {
            text = title
            textSize = 13.5f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val badge = TextView(this).apply {
            text = "Check"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(20, 8, 20, 8)
        }

        row.addView(label)
        row.addView(badge)
        return Pair(row, badge)
    }

    private fun createCard(headerTitle: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 26, 32, 20)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111724"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 20) }

            addView(
                TextView(this@MainActivity).apply {
                    text = headerTitle
                    textSize = 14.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#A78BFA"))
                    setPadding(0, 0, 0, 14)
                }
            )
        }
    }

    private fun createSwitchRow(
        label: String,
        initial: Boolean,
        onToggle: (Boolean) -> Unit
    ): Switch {
        return Switch(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13.5f
            isChecked = initial
            setPadding(0, 10, 0, 14)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnCheckedChangeListener { _, checked -> onToggle(checked) }
        }
    }

    private fun createSliderRow(
        label: String,
        minVal: Int,
        maxVal: Int,
        initial: Int,
        onChange: (Int) -> Unit
    ): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 4, 0, 14)
        }

        val valueLabel = TextView(this).apply {
            text = "$label: $initial"
            textSize = 12.5f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 0, 0, 6)
        }

        val seekBar = SeekBar(this).apply {
            max = maxVal - minVal
            progress = (initial - minVal).coerceIn(0, maxVal - minVal)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val actual = minVal + progress
                    valueLabel.text = "$label: $actual"
                    onChange(actual)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        container.addView(valueLabel)
        container.addView(seekBar)
        return container
    }

    private fun createHueRow(
        label: String,
        initialHue: Float,
        onHueSelected: (Float) -> Unit
    ): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 6, 0, 16)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 8)
        }

        val swatch = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.HSVToColor(floatArrayOf(initialHue, 0.95f, 1.0f)))
            }
            layoutParams = LinearLayout.LayoutParams(40, 40).apply {
                setMargins(0, 0, 14, 0)
            }
        }

        val titleView = TextView(this).apply {
            text = "$label (${initialHue.toInt()}°)"
            textSize = 12.5f
            setTextColor(Color.parseColor("#E2E8F0"))
        }

        headerRow.addView(swatch)
        headerRow.addView(titleView)

        val seekBar = SeekBar(this).apply {
            max = 360
            progress = initialHue.toInt().coerceIn(0, 360)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val h = progress.toFloat()
                    titleView.text = "$label (${progress}°)"
                    (swatch.background as? GradientDrawable)?.setColor(
                        Color.HSVToColor(floatArrayOf(h, 0.95f, 1.0f))
                    )
                    if (fromUser) onHueSelected(h)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 0)
        }

        val quickHues = listOf(0f, 45f, 130f, 180f, 220f, 280f, 330f)
        quickHues.forEach { qHue ->
            val chip = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.HSVToColor(floatArrayOf(qHue, 0.95f, 1.0f)))
                }
                layoutParams = LinearLayout.LayoutParams(44, 44).apply {
                    setMargins(0, 0, 14, 0)
                }
                setOnClickListener {
                    seekBar.progress = qHue.toInt()
                    titleView.text = "$label (${qHue.toInt()}°)"
                    (swatch.background as? GradientDrawable)?.setColor(
                        Color.HSVToColor(floatArrayOf(qHue, 0.95f, 1.0f))
                    )
                    onHueSelected(qHue)
                }
            }
            chipRow.addView(chip)
        }

        container.addView(headerRow)
        container.addView(seekBar)
        container.addView(chipRow)
        return container
    }

    private fun createActionButton(
        label: String,
        bgHex: String,
        strokeHex: String,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 22f
                setStroke(2, Color.parseColor(strokeHex))
            }
            setPadding(24, 20, 24, 20)
            setOnClickListener { onClick() }
        }
    }

    private fun createCardButton(
        label: String,
        bgHex: String,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13.5f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 20f
            }
            setPadding(24, 18, 24, 18)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 12) }
            setOnClickListener { onClick() }
        }
    }

    /**
     * Live Interactive Miniature Phone Preview inside MainActivity
     */
    inner class HybridPreviewView(context: Context) : View(context) {
        @Volatile var previewMode: Int = 0 // 0 = Music Beat, 1 = Alert Flash, 2 = Charging Wheel

        private val phoneBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#06080E")
        }
        private val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#28354D")
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val camHolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#030408")
        }
        private val camRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = Color.parseColor("#94A3B8")
        }

        private val matrix = Matrix()
        private val camMatrix = Matrix()
        private val rect = RectF()
        private var edgeAngle = 0f
        private var chakraAngle = 0f
        private var phase = 0f

        private val demoAppPackages = listOf(
            "com.whatsapp" to "WhatsApp Emerald",
            "org.telegram.messenger" to "Telegram Sky",
            "com.instagram.android" to "Instagram Magenta",
            "com.google.android.youtube" to "YouTube Crimson",
            "com.google.android.dialer" to "Incoming Call Gold"
        )

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            phase += 0.14f
            val beat = 0.55f + 0.45f * sin(phase * 1.3f).toFloat()
            edgeAngle = (edgeAngle + EdgeConfig.spinSpeed + beat * 2.5f) % 360f
            chakraAngle = (chakraAngle + EdgeConfig.chakraSpeed) % 360f

            val scaleFactor = w / 1080f
            val cornerR = (EdgeConfig.cornerRadius * scaleFactor * 1.4f).coerceIn(14f, w * 0.35f)
            val stroke = ((EdgeConfig.strokeWidth + beat * 10f) * scaleFactor * 1.6f).coerceIn(3f, 16f)

            // Phone Body Background
            rect.set(4f, 4f, w - 4f, h - 4f)
            canvas.drawRoundRect(rect, cornerR, cornerR, phoneBgPaint)

            // Select active preview palette
            val demoIdx = ((System.currentTimeMillis() / 1600L) % demoAppPackages.size).toInt()
            val colors = when (previewMode) {
                1 -> {
                    if (EdgeConfig.appMatchedColors) {
                        EdgeConfig.appPaletteForPackage(demoAppPackages[demoIdx].first)
                            ?: EdgeConfig.currentColors()
                    } else {
                        EdgeConfig.currentColors()
                    }
                }
                2 -> BhoochakramRenderer.bhoochakramColors
                else -> EdgeConfig.currentColors()
            }

            // Outer Edge Glow
            val sweep = SweepGradient(w / 2f, h / 2f, colors, null)
            matrix.setRotate(edgeAngle, w / 2f, h / 2f)
            sweep.setLocalMatrix(matrix)

            glowPaint.shader = sweep
            glowPaint.strokeWidth = stroke * 2.1f
            glowPaint.alpha = 155
            val gInset = (glowPaint.strokeWidth / 2f) + 4f
            rect.set(gInset, gInset, w - gInset, h - gInset)
            canvas.drawRoundRect(rect, cornerR, cornerR, glowPaint)

            corePaint.shader = sweep
            corePaint.strokeWidth = stroke * 0.75f
            corePaint.alpha = 250
            val cInset = (corePaint.strokeWidth / 2f) + 4f
            rect.set(cInset, cInset, w - cInset, h - cInset)
            canvas.drawRoundRect(rect, cornerR, cornerR, corePaint)

            // Subtle Phone Frame Outline
            rect.set(3f, 3f, w - 3f, h - 3f)
            canvas.drawRoundRect(rect, cornerR, cornerR, bezelPaint)

            // Punch-Hole Camera Dot + Ring (reflects X%, Y, and Size sliders live)
            val cxCam = w * (EdgeConfig.cameraXPct / 100f)
            val cyCam = (EdgeConfig.cameraY * scaleFactor * 1.45f).coerceIn(18f, h * 0.25f)
            val camR = (EdgeConfig.cameraRadius * scaleFactor * 1.45f).coerceIn(7f, 24f)

            canvas.drawCircle(cxCam, cyCam, camR * 0.62f, camHolePaint)
            if (EdgeConfig.cameraRingEnabled) {
                val camSweep = SweepGradient(cxCam, cyCam, colors, null)
                camMatrix.setRotate((-edgeAngle * 1.5f) % 360f, cxCam, cyCam)
                camSweep.setLocalMatrix(camMatrix)
                camRingPaint.shader = camSweep
                camRingPaint.strokeWidth = 3f + beat * 2f
                camRingPaint.alpha = 245
                canvas.drawCircle(cxCam, cyCam, camR, camRingPaint)
            }

            // Center Mode Content
            if (previewMode == 2) {
                val miniWheelR = (EdgeConfig.chakraRadius * scaleFactor * 1.45f).coerceIn(34f, w * 0.36f)
                BhoochakramRenderer.drawWheel(
                    canvas = canvas,
                    cx = w / 2f,
                    cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                    chakraAngle = chakraAngle,
                    phase = phase,
                    alphaFactor = 1f,
                    batteryPercent = 85,
                    overrideRadius = miniWheelR,
                    labelText = EdgeConfig.chargingLabel
                )
            } else if (previewMode == 1) {
                badgeTextPaint.textSize = 18f
                badgeTextPaint.color = Color.WHITE
                val label = if (EdgeConfig.appMatchedColors) {
                    demoAppPackages[demoIdx].second
                } else {
                    "Custom Alert Glow"
                }
                canvas.drawText(label, w / 2f, h * 0.52f, badgeTextPaint)
            } else {
                badgeTextPaint.textSize = 18f
                badgeTextPaint.color = Color.parseColor("#94A3B8")
                canvas.drawText("Music Beat Sync", w / 2f, h * 0.52f, badgeTextPaint)
            }

            postInvalidateOnAnimation()
        }
    }
}
