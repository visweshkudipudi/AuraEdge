package com.viswesh.auraedge

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D1017"))
            setPadding(56, 96, 56, 56)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "AuraEdge v1"
            textSize = 28f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 12)
        }

        val subtitle = TextView(this).apply {
            text = "Music Beat Screen Edge Visualizer"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, 48)
        }

        statusText = TextView(this).apply {
            text = "Step 1: Grant permissions below"
            textSize = 14f
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 0, 0, 40)
        }

        val btnOverlay = createButton("1. Allow Display Over Other Apps", "#1E293B") {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Overlay permission already granted!", Toast.LENGTH_SHORT).show()
            }
        }

        val btnAudio = createButton("2. Allow Audio & Notifications", "#1E293B") {
            val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 100)
        }

        val btnStart = createButton("Start Edge Lighting", "#7C3AED") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please complete Step 1 first", Toast.LENGTH_SHORT).show()
                return@createButton
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(this, "Please complete Step 2 first", Toast.LENGTH_SHORT).show()
                return@createButton
            }
            val serviceIntent = Intent(this, EdgeOverlayService::class.java)
            ContextCompat.startForegroundService(this, serviceIntent)
            statusText.text = "Status: Active — Play any song!"
        }

        val btnStop = createButton("Stop Edge Lighting", "#334155") {
            stopService(Intent(this, EdgeOverlayService::class.java))
            statusText.text = "Status: Stopped"
        }

        val btnThemeCyber = createButton("Theme: Cyan & Purple Neon", "#0F172A") {
            EdgeOverlayService.themeColors = intArrayOf(
                Color.parseColor("#00F5D4"),
                Color.parseColor("#9B5DE5"),
                Color.parseColor("#F15BB5"),
                Color.parseColor("#00F5D4")
            )
            Toast.makeText(this, "Applied Cyan & Purple theme", Toast.LENGTH_SHORT).show()
        }

        val btnThemeSolar = createButton("Theme: Fire Red & Gold", "#0F172A") {
            EdgeOverlayService.themeColors = intArrayOf(
                Color.parseColor("#FF2A5F"),
                Color.parseColor("#FF9E00"),
                Color.parseColor("#FFEA00"),
                Color.parseColor("#FF2A5F")
            )
            Toast.makeText(this, "Applied Fire Red & Gold theme", Toast.LENGTH_SHORT).show()
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusText)
        root.addView(btnOverlay)
        root.addView(btnAudio)
        root.addView(btnStart)
        root.addView(btnStop)
        root.addView(btnThemeCyber)
        root.addView(btnThemeSolar)

        setContentView(root)
    }

    private fun createButton(label: String, bgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor(bgHex))
            setPadding(36, 28, 36, 28)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 24)
            }
            layoutParams = params
            setOnClickListener { onClick() }
        }
    }
}
