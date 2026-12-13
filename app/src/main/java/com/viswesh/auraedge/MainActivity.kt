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
            text = "AuraEdge v2"
            textSize = 28f
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "Edge & Camera Cutout Music Visualizer"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 6, 0, 28)
        }

        statusText = TextView(this).apply {
            text = if (EdgeOverlayService.isRunning) {
                "Status: Active — Tune sliders live below!"
            } else {
                "Status: Ready — Tap Start or use Quick Settings Tile"
            }
            textSize = 13f
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 0, 0, 28)
        }

        // Start / Stop Row
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val p = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 28) }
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
            ContextCompat.startForegroundService(this, Intent(this, EdgeOverlayService::class.java))
            statusText.text = "Status: Active — Tune sliders live below!"
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, 12, 0) }
        }

        val btnStop = createButton("Stop", "#334155", 12, 0) {
            stopService(Intent(this, EdgeOverlayService::class.java))
            statusText.text = "Status: Stopped"
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(12, 0, 0, 0) }
        }

        actionRow.addView(btnStart)
        actionRow.addView(btnStop)

        // Behavior Toggles Card
        val toggleCard = createCard()
        toggleCard.addView(createSectionHeader("Smart Behavior"))

        val switchAutoHide = Switch(this).apply {
            text = "Auto-Hide Glow When Music Pauses"
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = EdgeConfig.autoHidePaused
            setPadding(0, 12, 0, 16)
            setOnCheckedChangeListener { _, checked ->
                EdgeConfig.autoHidePaused = checked
                EdgeConfig.save(this@MainActivity)
            }
        }

        val switchCameraRing = Switch(this).apply {
            text = "Punch-Hole Camera Cutout Ring"
            setTextColor(Color.WHITE)
            textSize = 15f
            isChecked = EdgeConfig.cameraRingEnabled
            setPadding(0, 12, 0, 8)
            setOnCheckedChangeListener { _, checked ->
                EdgeConfig.cameraRingEnabled = checked
                EdgeConfig.save(this@MainActivity)
            }
        }

        toggleCard.addView(switchAutoHide)
        toggleCard.addView(switchCameraRing)

        // Live Sliders Card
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
            createSliderRow("Color Flow Speed", 1, 10, EdgeConfig.spinSpeed.toInt()) { v ->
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

        // Themes Card
        val themeCard = createCard()
        themeCard.addView(createSectionHeader("Neon Color Themes"))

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
                    Toast.makeText(this, "Theme: $name", Toast.LENGTH_SHORT).show()
                }
            )
        }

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
        root.addView(toggleCard)
        root.addView(sliderCard)
        root.addView(themeCard)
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
            ).apply { setMargins(0, 0, 0, 28) }
            layoutParams = params
        }
    }

    private fun createSectionHeader(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.parseColor("#A78BFA"))
            setPadding(0, 0, 0, 16)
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
            setPadding(0, 8, 0, 18)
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
            setPadding(28, 24, 28, 24)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(leftMargin, 0, rightMargin, 16) }
            layoutParams = params
            setOnClickListener { onClick() }
        }
    }
}
