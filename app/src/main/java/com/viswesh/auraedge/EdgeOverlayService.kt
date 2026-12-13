package com.viswesh.auraedge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.sin

class EdgeOverlayService : Service() {

    companion object {
        var themeColors = intArrayOf(
            Color.parseColor("#00F5D4"),
            Color.parseColor("#9B5DE5"),
            Color.parseColor("#F15BB5"),
            Color.parseColor("#00F5D4")
        )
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

        windowManager.addView(edgeView, params)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)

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
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AuraEdge Active")
            .setContentText("Listening for music beats...")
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
            // Falls back automatically to AudioManager playback detection
        }
    }

    override fun onDestroy() {
        super.onDestroy()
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
        private val matrix = Matrix()
        private val rect = RectF()
        private var rotationAngle = 0f
        private var rawBeat = 0f
        private var smoothBeat = 0f
        private var phase = 0f
        private val audioManager = context.getSystemService(AUDIO_SERVICE) as AudioManager

        fun updateBeatLevel(level: Float) {
            rawBeat = level
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!isScreenOn) return

            val musicPlaying = audioManager.isMusicActive
            phase += 0.14f

            val targetBeat = when {
                rawBeat > 0.03f -> rawBeat
                musicPlaying -> 0.45f + 0.35f * sin(phase).toFloat()
                else -> 0.06f
            }
            smoothBeat += (targetBeat - smoothBeat) * 0.25f

            val w = width.toFloat()
            val h = height.toFloat()
            val baseStroke = 8f + (smoothBeat * 18f)

            val gradient = SweepGradient(w / 2f, h / 2f, themeColors, null)
            rotationAngle = (rotationAngle + 2.5f + smoothBeat * 4f) % 360f
            matrix.setRotate(rotationAngle, w / 2f, h / 2f)
            gradient.setLocalMatrix(matrix)

            // Outer soft neon glow
            glowPaint.shader = gradient
            glowPaint.strokeWidth = baseStroke * 2.4f
            glowPaint.alpha = (90 + smoothBeat * 110).toInt().coerceIn(50, 220)
            val glowInset = glowPaint.strokeWidth / 2f
            rect.set(glowInset, glowInset, w - glowInset, h - glowInset)
            canvas.drawRoundRect(rect, 72f, 72f, glowPaint)

            // Inner bright neon edge line
            corePaint.shader = gradient
            corePaint.strokeWidth = baseStroke * 0.7f
            corePaint.alpha = (160 + smoothBeat * 95).toInt().coerceIn(120, 255)
            val coreInset = corePaint.strokeWidth / 2f
            rect.set(coreInset, coreInset, w - coreInset, h - coreInset)
            canvas.drawRoundRect(rect, 72f, 72f, corePaint)

            postInvalidateOnAnimation()
        }
    }
}
