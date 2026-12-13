package com.viswesh.auraedge

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.SweepGradient
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.sin

object EdgeConfig {
    @Volatile var cornerRadius: Float = 115f
    @Volatile var strokeWidth: Float = 12f
    @Volatile var spinSpeed: Float = 4f
    @Volatile var autoHidePaused: Boolean = true
    @Volatile var cameraRingEnabled: Boolean = true
    @Volatile var cameraY: Float = 68f
    @Volatile var cameraRadius: Float = 34f
    @Volatile var themeIndex: Int = 0

    val themes = listOf(
        intArrayOf(
            Color.parseColor("#00F5D4"),
            Color.parseColor("#9B5DE5"),
            Color.parseColor("#F15BB5"),
            Color.parseColor("#00F5D4")
        ),
        intArrayOf(
            Color.parseColor("#FF2A5F"),
            Color.parseColor("#FF9E00"),
            Color.parseColor("#FFEA00"),
            Color.parseColor("#FF2A5F")
        ),
        intArrayOf(
            Color.parseColor("#00E676"),
            Color.parseColor("#00B0FF"),
            Color.parseColor("#2979FF"),
            Color.parseColor("#00E676")
        ),
        intArrayOf(
            Color.parseColor("#FF1744"),
            Color.parseColor("#FFEA00"),
            Color.parseColor("#00E676"),
            Color.parseColor("#00B0FF"),
            Color.parseColor("#D500F9"),
            Color.parseColor("#FF1744")
        )
    )

    fun currentColors(): IntArray {
        return themes[themeIndex.coerceIn(0, themes.lastIndex)]
    }

    fun load(context: Context) {
        val prefs = context.getSharedPreferences("auraedge_v2_prefs", Context.MODE_PRIVATE)
        cornerRadius = prefs.getFloat("cornerRadius", 115f)
        strokeWidth = prefs.getFloat("strokeWidth", 12f)
        spinSpeed = prefs.getFloat("spinSpeed", 4f)
        autoHidePaused = prefs.getBoolean("autoHidePaused", true)
        cameraRingEnabled = prefs.getBoolean("cameraRingEnabled", true)
        cameraY = prefs.getFloat("cameraY", 68f)
        cameraRadius = prefs.getFloat("cameraRadius", 34f)
        themeIndex = prefs.getInt("themeIndex", 0)
    }

    fun save(context: Context) {
        context.getSharedPreferences("auraedge_v2_prefs", Context.MODE_PRIVATE).edit()
            .putFloat("cornerRadius", cornerRadius)
            .putFloat("strokeWidth", strokeWidth)
            .putFloat("spinSpeed", spinSpeed)
            .putBoolean("autoHidePaused", autoHidePaused)
            .putBoolean("cameraRingEnabled", cameraRingEnabled)
            .putFloat("cameraY", cameraY)
            .putFloat("cameraRadius", cameraRadius)
            .putInt("themeIndex", themeIndex)
            .apply()
    }
}

class EdgeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (EdgeOverlayService.isRunning) {
            stopService(Intent(this, EdgeOverlayService::class.java))
            qsTile?.state = Tile.STATE_INACTIVE
            qsTile?.updateTile()
        } else {
            val hasOverlay = Settings.canDrawOverlays(this)
            val hasAudio = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (hasOverlay && hasAudio) {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, EdgeOverlayService::class.java)
                )
                qsTile?.state = Tile.STATE_ACTIVE
                qsTile?.updateTile()
            } else {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            }
        }
    }

    private fun syncTile() {
        qsTile?.apply {
            label = "AuraEdge"
            state = if (EdgeOverlayService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
}

class EdgeOverlayService : Service() {

    companion object {
        @Volatile var isRunning: Boolean = false
    }

    private lateinit var windowManager: WindowManager
    private lateinit var edgeView: EdgeVisualizerView
    private var visualizer: Visualizer? = null
    private var isScreenOn = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    edgeView.visibility = View.GONE
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    edgeView.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        EdgeConfig.load(this)
        isRunning = true
        requestTileSync()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        edgeView = EdgeVisualizerView(this)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        windowManager.addView(edgeView, params)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setupAudioVisualizer()
    }

    private fun startForegroundNotification() {
        val channelId = "auraedge_service_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "AuraEdge Edge Lighting",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AuraEdge v2 Active")
            .setContentText("Edge & camera cutout visualizer running")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun setupAudioVisualizer() {
        try {
            visualizer = Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1]
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        v: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (waveform != null && waveform.isNotEmpty()) {
                            var sum = 0f
                            for (b in waveform) {
                                sum += abs((b.toInt() and 0xFF) - 128)
                            }
                            val normalized = (sum / waveform.size) / 64f
                            edgeView.updateBeatLevel(normalized.coerceIn(0f, 1.5f))
                        }
                    }

                    override fun onFftDataCapture(
                        v: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                    }
                }, Visualizer.getMaxCaptureRate() / 2, true, false)
                enabled = true
            }
        } catch (_: Exception) {
        }
    }

    private fun requestTileSync() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, EdgeTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        requestTileSync()
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Exception) {
        }
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        if (::edgeView.isInitialized) {
            windowManager.removeView(edgeView)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    inner class EdgeVisualizerView(context: Context) : View(context) {
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val camGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val camCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val matrix = Matrix()
        private val camMatrix = Matrix()
        private val rect = RectF()
        private var rotationAngle = 0f
        private var rawBeat = 0f
        private var smoothBeat = 0f
        private var visibilityAlpha = 1f
        private var phase = 0f
        private val audioManager = context.getSystemService(AUDIO_SERVICE) as AudioManager

        fun updateBeatLevel(level: Float) {
            rawBeat = level
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!isScreenOn) return

            val musicPlaying = audioManager.isMusicActive
            val isActiveAudio = musicPlaying || rawBeat > 0.03f
            phase += 0.14f

            val targetVis = if (EdgeConfig.autoHidePaused && !isActiveAudio) 0f else 1f
            visibilityAlpha += (targetVis - visibilityAlpha) * 0.12f

            if (visibilityAlpha < 0.01f) {
                postInvalidateDelayed(90L)
                return
            }

            val targetBeat = when {
                rawBeat > 0.03f -> rawBeat
                musicPlaying -> 0.45f + 0.35f * sin(phase).toFloat()
                else -> 0.08f
            }
            smoothBeat += (targetBeat - smoothBeat) * 0.25f

            val w = width.toFloat()
            val h = height.toFloat()
            val colors = EdgeConfig.currentColors()
            val radius = EdgeConfig.cornerRadius
            val baseStroke = EdgeConfig.strokeWidth + (smoothBeat * 14f)

            rotationAngle = (rotationAngle + EdgeConfig.spinSpeed + smoothBeat * 3.5f) % 360f

            // 1. Outer Screen Edge Glow
            val edgeGradient = SweepGradient(w / 2f, h / 2f, colors, null)
            matrix.setRotate(rotationAngle, w / 2f, h / 2f)
            edgeGradient.setLocalMatrix(matrix)

            glowPaint.shader = edgeGradient
            glowPaint.strokeWidth = baseStroke * 2.2f
            glowPaint.alpha = ((85 + smoothBeat * 110) * visibilityAlpha).toInt().coerceIn(0, 220)
            val glowInset = glowPaint.strokeWidth / 2f
            rect.set(glowInset, glowInset, w - glowInset, h - glowInset)
            canvas.drawRoundRect(rect, radius, radius, glowPaint)

            corePaint.shader = edgeGradient
            corePaint.strokeWidth = baseStroke * 0.65f
            corePaint.alpha = ((165 + smoothBeat * 90) * visibilityAlpha).toInt().coerceIn(0, 255)
            val coreInset = corePaint.strokeWidth / 2f
            rect.set(coreInset, coreInset, w - coreInset, h - coreInset)
            canvas.drawRoundRect(rect, radius, radius, corePaint)

            // 2. Punch-Hole Camera Cutout Visualizer Ring
            if (EdgeConfig.cameraRingEnabled) {
                val cx = w / 2f
                val cy = EdgeConfig.cameraY
                val camR = EdgeConfig.cameraRadius + (smoothBeat * 7f)

                val camGradient = SweepGradient(cx, cy, colors, null)
                camMatrix.setRotate((-rotationAngle * 1.5f) % 360f, cx, cy)
                camGradient.setLocalMatrix(camMatrix)

                camGlowPaint.shader = camGradient
                camGlowPaint.strokeWidth = (5f + smoothBeat * 7f) * 2.2f
                camGlowPaint.alpha = ((95 + smoothBeat * 110) * visibilityAlpha).toInt().coerceIn(0, 225)
                canvas.drawCircle(cx, cy, camR, camGlowPaint)

                camCorePaint.shader = camGradient
                camCorePaint.strokeWidth = 3f + smoothBeat * 4f
                camCorePaint.alpha = ((180 + smoothBeat * 75) * visibilityAlpha).toInt().coerceIn(0, 255)
                canvas.drawCircle(cx, cy, camR, camCorePaint)
            }

            postInvalidateOnAnimation()
        }
    }
}
