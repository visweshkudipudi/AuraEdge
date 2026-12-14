package com.viswesh.auraedge

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeConfig.load(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0E14"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 72, 48, 72)
        }

        val title = TextView(this).apply {
            text = "AuraEdge v3.5"
            textSize = 28f
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "SuperVOOC Bhoochakram Lock Screen & Beat Glow"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 6, 0, 24)
        }

        statusText = TextView(this).apply {
            text = if (EdgeOverlayService.isRunning) {
                "Status: Active — SuperVOOC Bhoochakram & edge ready"
            } else {
                "Status: Ready — Tap Start Glow or use Quick Settings"
            }
            textSize = 13f
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 0, 0, 24)
        }

        // Start / Stop Row
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val p = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
            layoutParams = p
        }

        val btnStart = createButton("Start Glow", "#7C3AED", 0, 12) {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Grant Display Over Other Apps first", Toast.LENGTH_SHORT).show()
                return@createButton
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(this, "Grant Audio permission first", Toast.LENGTH_SHORT).show()
                return@createButton
            }
            EdgeConfig.wasRunning = true
            EdgeConfig.save(this)
            ContextCompat.startForegroundService(this, Intent(this, EdgeOverlayService::class.java))
            statusText.text = "Status: Active — SuperVOOC Bhoochakram & edge ready"
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, 12, 0) }
        }

        val btnStop = createButton("Stop", "#334155", 12, 0) {
            EdgeConfig.wasRunning = false
            EdgeConfig.save(this)
            stopService(Intent(this, EdgeOverlayService::class.java))
            statusText.text = "Status: Stopped"
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(12, 0, 0, 0) }
        }

        actionRow.addView(btnStart)
        actionRow.addView(btnStop)

        // SuperVOOC Bhoochakram Charging Card
        val voocCard = createCard()
        voocCard.addView(createSectionHeader("SuperVOOC Bhoochakram Charging"))

        voocCard.addView(
            createSwitchRow("SuperVOOC Bhoochakram Circle", EdgeConfig.chargingSurgeEnabled) { checked ->
                EdgeConfig.chargingSurgeEnabled = checked
                EdgeConfig.save(this)
            }
        )
        voocCard.addView(
            createSwitchRow("Lock Screen Only (Hide Wheel When Unlocked)", EdgeConfig.chakraLockScreenOnly) { checked ->
                EdgeConfig.chakraLockScreenOnly = checked
                EdgeConfig.save(this)
            }
        )
        voocCard.addView(
            createSliderRow("Bhoochakram Spin Speed", 4, 24, EdgeConfig.chakraSpeed.toInt()) { v ->
                EdgeConfig.chakraSpeed = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        voocCard.addView(
            createSliderRow("Bhoochakram Circle Size", 90, 280, EdgeConfig.chakraRadius.toInt()) { v ->
                EdgeConfig.chakraRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        voocCard.addView(
            createSliderRow("Vertical Screen Position (%)", 25, 80, EdgeConfig.chakraVerticalPct.toInt()) { v ->
                EdgeConfig.chakraVerticalPct = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        voocCard.addView(
            createButton("Preview Bhoochakram Wheel (8s)", "#065F46", 0, 0) {
                if (!EdgeOverlayService.isRunning) {
                    Toast.makeText(this, "Tap Start Glow first to preview", Toast.LENGTH_SHORT).show()
                } else {
                    EdgeOverlayService.triggerChargingPreview()
                }
            }
        )

        // Smart & Power Events Card
        val toggleCard = createCard()
        toggleCard.addView(createSectionHeader("Smart Behavior"))

        toggleCard.addView(
            createSwitchRow("Auto-Hide Edge Glow When Music Pauses", EdgeConfig.autoHidePaused) { checked ->
                EdgeConfig.autoHidePaused = checked
                EdgeConfig.save(this)
            }
        )
        toggleCard.addView(
            createSwitchRow("Punch-Hole Camera Cutout Ring", EdgeConfig.cameraRingEnabled) { checked ->
                EdgeConfig.cameraRingEnabled = checked
                EdgeConfig.save(this)
            }
        )
        toggleCard.addView(
            createSwitchRow("Low-Battery Red Pulse (< 15%)", EdgeConfig.lowBatteryPulseEnabled) { checked ->
                EdgeConfig.lowBatteryPulseEnabled = checked
                EdgeConfig.save(this)
            }
        )
        toggleCard.addView(
            createSwitchRow("Auto-Start After Phone Reboot", EdgeConfig.autoStartBoot) { checked ->
                EdgeConfig.autoStartBoot = checked
                EdgeConfig.save(this)
            }
        )

        // Live Screen & Camera Fit Card
        val sliderCard = createCard()
        sliderCard.addView(createSectionHeader("Live Screen & Camera Fit"))

        sliderCard.addView(
            createSliderRow("Corner Curve (Realme Fit)", 0, 180, EdgeConfig.cornerRadius.toInt()) { v ->
                EdgeConfig.cornerRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        sliderCard.addView(
            createSliderRow("Edge Thickness", 4, 36, EdgeConfig.strokeWidth.toInt()) { v ->
                EdgeConfig.strokeWidth = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        sliderCard.addView(
            createSliderRow("Edge Color Flow Speed", 1, 10, EdgeConfig.spinSpeed.toInt()) { v ->
                EdgeConfig.spinSpeed = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        sliderCard.addView(
            createSliderRow("Camera Ring Position (Top)", 20, 180, EdgeConfig.cameraY.toInt()) { v ->
                EdgeConfig.cameraY = v.toFloat()
                EdgeConfig.save(this)
            }
        )
        sliderCard.addView(
            createSliderRow("Camera Ring Size", 15, 75, EdgeConfig.cameraRadius.toInt()) { v ->
                EdgeConfig.cameraRadius = v.toFloat()
                EdgeConfig.save(this)
            }
        )

        // Built-In Themes Card
        val themeCard = createCard()
        themeCard.addView(createSectionHeader("Preset Music Edge Themes"))

        val themeNames = listOf(
            "Cyan & Purple Neon",
            "Fire Red & Gold",
            "Emerald & Electric Blue",
            "RGB Rainbow Spectrum"
        )
        themeNames.forEachIndexed { index, name ->
            themeCard.addView(
                createButton(name, "#1E293B", 0, 0) {
                    EdgeConfig.themeIndex = index
                    EdgeConfig.save(this)
                    Toast.makeText(this, "Applied: $name", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Custom Gradient Builder Card
        val customCard = createCard()
        customCard.addView(createSectionHeader("Custom Color Gradient Mixer"))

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
            createButton("Activate Custom Gradient", "#4C1D95", 0, 0) {
                EdgeConfig.themeIndex = 4
                EdgeConfig.save(this)
                Toast.makeText(this, "Applied Custom Gradient!", Toast.LENGTH_SHORT).show()
            }
        )

        // Permissions Card
        val permCard = createCard()
        permCard.addView(createSectionHeader("Permissions"))

        permCard.addView(
            createButton("Allow Display Over Other Apps", "#1E293B", 0, 0) {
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
        )

        permCard.addView(
            createButton("Allow Audio & Notifications", "#1E293B", 0, 0) {
                val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                ActivityCompat.requestPermissions(this, perms.toTypedArray(), 100)
            }
        )

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusText)
        root.addView(actionRow)
        root.addView(voocCard)
        root.addView(toggleCard)
        root.addView(sliderCard)
        root.addView(themeCard)
        root.addView(customCard)
        root.addView(permCard)

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun createCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#151A24"))
                cornerRadius = 32f
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
            layoutParams = params
        }
    }

    private fun createSectionHeader(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.parseColor("#A78BFA"))
            setPadding(0, 0, 0, 14)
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
            textSize = 14f
            isChecked = initial
            setPadding(0, 12, 0, 14)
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
            setPadding(0, 6, 0, 16)
        }

        val valueLabel = TextView(this).apply {
            text = "$label: $initial"
            textSize = 13f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 0, 0, 8)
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
            setPadding(0, 8, 0, 18)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 10)
        }

        val swatch = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.HSVToColor(floatArrayOf(initialHue, 0.95f, 1.0f)))
            }
            layoutParams = LinearLayout.LayoutParams(44, 44).apply {
                setMargins(0, 0, 16, 0)
            }
        }

        val titleView = TextView(this).apply {
            text = "$label (${initialHue.toInt()}°)"
            textSize = 13f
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
            setPadding(0, 10, 0, 0)
        }

        val quickHues = listOf(0f, 45f, 130f, 180f, 220f, 280f, 330f)
        quickHues.forEach { qHue ->
            val chip = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.HSVToColor(floatArrayOf(qHue, 0.95f, 1.0f)))
                }
                layoutParams = LinearLayout.LayoutParams(48, 48).apply {
                    setMargins(0, 0, 16, 0)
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

    private fun createButton(
        label: String,
        bgHex: String,
        leftMargin: Int,
        rightMargin: Int,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 24f
            }
            setPadding(28, 22, 28, 22)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(leftMargin, 0, rightMargin, 14) }
            layoutParams = params
            setOnClickListener { onClick() }
        }
    }
}
