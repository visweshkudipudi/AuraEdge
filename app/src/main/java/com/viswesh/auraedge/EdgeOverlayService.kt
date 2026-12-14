package com.viswesh.auraedge

import android.Manifest
import android.app.KeyguardManager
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
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object EdgeConfig {
    @Volatile var cornerRadius: Float = 105f
    @Volatile var strokeWidth: Float = 12f
    @Volatile var spinSpeed: Float = 4f
    @Volatile var autoHidePaused: Boolean = true
    @Volatile var cameraRingEnabled: Boolean = true
    @Volatile var cameraXPct: Float = 50f
    @Volatile var cameraY: Float = 68f
    @Volatile var cameraRadius: Float = 34f

    // v4 Notification & Wake Controls
    @Volatile var notifFlashEnabled: Boolean = true
    @Volatile var appMatchedColors: Boolean = true
    @Volatile var notifDurationSec: Int = 6
    @Volatile var wakeSweepEnabled: Boolean = true

    // Charging & Bhoochakram Wheel Controls
    @Volatile var chargingSurgeEnabled: Boolean = true
    @Volatile var chakraLockScreenOnly: Boolean = true
    @Volatile var chakraSpeed: Float = 13f
    @Volatile var chakraRadius: Float = 165f
    @Volatile var chakraVerticalPct: Float = 52f
    @Volatile var chargingLabel: String = "⚡ SUPERVOOC"

    @Volatile var lowBatteryPulseEnabled: Boolean = true
    @Volatile var autoStartBoot: Boolean = true
    @Volatile var wasRunning: Boolean = false
    @Volatile var themeIndex: Int = 0
    @Volatile var customHue1: Float = 175f
    @Volatile var customHue2: Float = 285f
    @Volatile var customHue3: Float = 330f
    @Volatile var useThreeColors: Boolean = true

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

    fun appPaletteForPackage(pkg: String?): IntArray? {
        if (pkg.isNullOrBlank()) return null
        return when {
            pkg.contains("whatsapp", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#25D366"),
                Color.parseColor("#00E676"),
                Color.parseColor("#B9F6CA"),
                Color.parseColor("#25D366")
            )
            pkg.contains("telegram", ignoreCase = true) ||
                pkg.contains("challegram", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#24A1DE"),
                Color.parseColor("#00E5FF"),
                Color.parseColor("#80D8FF"),
                Color.parseColor("#24A1DE")
            )
            pkg.contains("instagram", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#F58529"),
                Color.parseColor("#DD2A7B"),
                Color.parseColor("#8134AF"),
                Color.parseColor("#F58529")
            )
            pkg.contains("youtube", ignoreCase = true) ||
                pkg.contains(".gm", ignoreCase = true) ||
                pkg.contains("mail", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#FF1744"),
                Color.parseColor("#FF5252"),
                Color.parseColor("#FF8A80"),
                Color.parseColor("#FF1744")
            )
            pkg.contains("dialer", ignoreCase = true) ||
                pkg.contains("incallui", ignoreCase = true) ||
                pkg.contains("telecom", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#FFD600"),
                Color.parseColor("#FFAB00"),
                Color.parseColor("#FFFF8D"),
                Color.parseColor("#FFD600")
            )
            pkg.contains("snapchat", ignoreCase = true) -> intArrayOf(
                Color.parseColor("#FFFC00"),
                Color.parseColor("#FFD600"),
                Color.parseColor("#FFFFFF"),
                Color.parseColor("#FFFC00")
            )
            else -> null
        }
    }

    private fun customColors(): IntArray {
        val c1 = Color.HSVToColor(floatArrayOf(customHue1, 0.95f, 1.0f))
        val c2 = Color.HSVToColor(floatArrayOf(customHue2, 0.95f, 1.0f))
        return if (useThreeColors) {
            val c3 = Color.HSVToColor(floatArrayOf(customHue3, 0.95f, 1.0f))
            intArrayOf(c1, c2, c3, c1)
        } else {
            intArrayOf(c1, c2, c1)
        }
    }

    fun currentColors(): IntArray {
        return if (themeIndex == 4) {
            customColors()
        } else {
            themes[themeIndex.coerceIn(0, themes.lastIndex)]
        }
    }

    fun load(context: Context) {
        val v4Prefs = context.getSharedPreferences("auraedge_v4_prefs", Context.MODE_PRIVATE)
        val prefs = if (v4Prefs.contains("cornerRadius")) {
            v4Prefs
        } else {
            context.getSharedPreferences("auraedge_v3_prefs", Context.MODE_PRIVATE)
        }

        cornerRadius = prefs.getFloat("cornerRadius", 105f)
        strokeWidth = prefs.getFloat("strokeWidth", 12f)
        spinSpeed = prefs.getFloat("spinSpeed", 4f)
        autoHidePaused = prefs.getBoolean("autoHidePaused", true)
        cameraRingEnabled = prefs.getBoolean("cameraRingEnabled", true)
        cameraXPct = prefs.getFloat("cameraXPct", 50f)
        cameraY = prefs.getFloat("cameraY", 68f)
        cameraRadius = prefs.getFloat("cameraRadius", 34f)

        notifFlashEnabled = prefs.getBoolean("notifFlashEnabled", true)
        appMatchedColors = prefs.getBoolean("appMatchedColors", true)
        notifDurationSec = prefs.getInt("notifDurationSec", 6)
        wakeSweepEnabled = prefs.getBoolean("wakeSweepEnabled", true)

        chargingSurgeEnabled = prefs.getBoolean("chargingSurgeEnabled", true)
        chakraLockScreenOnly = prefs.getBoolean("chakraLockScreenOnly", true)
        chakraSpeed = prefs.getFloat("chakraSpeed", 13f)
        chakraRadius = prefs.getFloat("chakraRadius", 165f)
        chakraVerticalPct = prefs.getFloat("chakraVerticalPct", 52f)
        chargingLabel = prefs.getString("chargingLabel", "⚡ SUPERVOOC") ?: "⚡ SUPERVOOC"

        lowBatteryPulseEnabled = prefs.getBoolean("lowBatteryPulseEnabled", true)
        autoStartBoot = prefs.getBoolean("autoStartBoot", true)
        wasRunning = prefs.getBoolean("wasRunning", false)
        themeIndex = prefs.getInt("themeIndex", 0)
        customHue1 = prefs.getFloat("customHue1", 175f)
        customHue2 = prefs.getFloat("customHue2", 285f)
        customHue3 = prefs.getFloat("customHue3", 330f)
        useThreeColors = prefs.getBoolean("useThreeColors", true)
    }

    fun save(context: Context) {
        context.getSharedPreferences("auraedge_v4_prefs", Context.MODE_PRIVATE).edit()
            .putFloat("cornerRadius", cornerRadius)
            .putFloat("strokeWidth", strokeWidth)
            .putFloat("spinSpeed", spinSpeed)
            .putBoolean("autoHidePaused", autoHidePaused)
            .putBoolean("cameraRingEnabled", cameraRingEnabled)
            .putFloat("cameraXPct", cameraXPct)
            .putFloat("cameraY", cameraY)
            .putFloat("cameraRadius", cameraRadius)
            .putBoolean("notifFlashEnabled", notifFlashEnabled)
            .putBoolean("appMatchedColors", appMatchedColors)
            .putInt("notifDurationSec", notifDurationSec)
            .putBoolean("wakeSweepEnabled", wakeSweepEnabled)
            .putBoolean("chargingSurgeEnabled", chargingSurgeEnabled)
            .putBoolean("chakraLockScreenOnly", chakraLockScreenOnly)
            .putFloat("chakraSpeed", chakraSpeed)
            .putFloat("chakraRadius", chakraRadius)
            .putFloat("chakraVerticalPct", chakraVerticalPct)
            .putString("chargingLabel", chargingLabel)
            .putBoolean("lowBatteryPulseEnabled", lowBatteryPulseEnabled)
            .putBoolean("autoStartBoot", autoStartBoot)
            .putBoolean("wasRunning", wasRunning)
            .putInt("themeIndex", themeIndex)
            .putFloat("customHue1", customHue1)
            .putFloat("customHue2", customHue2)
            .putFloat("customHue3", customHue3)
            .putBoolean("useThreeColors", useThreeColors)
            .apply()
    }
}

object BhoochakramRenderer {
    val bhoochakramColors = intArrayOf(
        Color.parseColor("#FF1744"),
        Color.parseColor("#FF9100"),
        Color.parseColor("#FFEA00"),
        Color.parseColor("#00E676"),
        Color.parseColor("#00E5FF"),
        Color.parseColor("#D500F9"),
        Color.parseColor("#FF1744")
    )

    val sparkPalette = intArrayOf(
        Color.parseColor("#FF1744"),
        Color.parseColor("#FFEA00"),
        Color.parseColor("#00E676"),
        Color.parseColor("#00E5FF"),
        Color.parseColor("#FF4081"),
        Color.parseColor("#FFFFFF")
    )

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val outerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val outerCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val coreFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pctTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        color = Color.WHITE
    }
    private val voocBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val forwardMatrix = Matrix()
    private val reverseMatrix = Matrix()
    private val arcRect = RectF()

    fun drawWheel(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        chakraAngle: Float,
        phase: Float,
        alphaFactor: Float,
        batteryPercent: Int,
        overrideRadius: Float? = null,
        labelText: String = EdgeConfig.chargingLabel
    ) {
        val pulse = 1f + 0.04f * sin(phase * 1.6f).toFloat()
        val baseRadius = overrideRadius ?: EdgeConfig.chakraRadius
        val outerR = baseRadius * pulse

        // Ambient radial backlight
        val haloR = outerR * 1.7f
        haloPaint.shader = RadialGradient(
            cx,
            cy,
            haloR,
            intArrayOf(
                Color.argb((130 * alphaFactor).toInt(), 0, 230, 118),
                Color.argb((80 * alphaFactor).toInt(), 213, 0, 249),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.25f, 0.65f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, haloR, haloPaint)

        // 36 tangential Bhoochakram sparks
        val sparkCount = 36
        for (i in 0 until sparkCount) {
            val deg = (i * (360f / sparkCount) + chakraAngle) % 360f
            val rad = deg * (Math.PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val tanX = -sinA
            val tanY = cosA

            val life = ((phase * 0.65f + i * 0.29f) % 1f)
            val travel = life * (outerR * 0.72f)
            val radialDrift = life * (outerR * 0.18f)

            val rimX = cx + outerR * cosA
            val rimY = cy + outerR * sinA

            val headX = rimX + tanX * travel + cosA * radialDrift
            val headY = rimY + tanY * travel + sinA * radialDrift

            val tailTravel = (travel - outerR * 0.20f).coerceAtLeast(0f)
            val tailRadial = (radialDrift - outerR * 0.04f).coerceAtLeast(0f)
            val tailX = rimX + tanX * tailTravel + cosA * tailRadial
            val tailY = rimY + tanY * tailTravel + sinA * tailRadial

            sparkPaint.color = sparkPalette[i % sparkPalette.size]
            sparkPaint.strokeWidth = ((outerR * 0.036f) * (1f - life * 0.6f)).coerceAtLeast(1.2f)
            sparkPaint.alpha = ((1f - life) * 250f * alphaFactor).toInt().coerceIn(0, 255)
            canvas.drawLine(tailX, tailY, headX, headY, sparkPaint)
        }

        // 12 counter-spinning spiral flame blades
        val petalCount = 12
        val petalR = outerR * 0.90f
        arcRect.set(cx - petalR, cy - petalR, cx + petalR, cy + petalR)
        for (i in 0 until petalCount) {
            val startDeg = (i * 30f - chakraAngle * 1.45f) % 360f
            petalPaint.color = sparkPalette[i % sparkPalette.size]
            petalPaint.strokeWidth = (outerR * 0.055f).coerceAtLeast(2.5f)
            petalPaint.alpha = (220 * alphaFactor).toInt().coerceIn(0, 255)
            canvas.drawArc(arcRect, startDeg, 16f, false, petalPaint)
        }

        // Primary high-speed spinning outer ring
        val outerSweep = SweepGradient(cx, cy, bhoochakramColors, null)
        forwardMatrix.setRotate(chakraAngle * 1.8f, cx, cy)
        outerSweep.setLocalMatrix(forwardMatrix)

        outerGlowPaint.shader = outerSweep
        outerGlowPaint.strokeWidth = (outerR * 0.15f).coerceAtLeast(6f)
        outerGlowPaint.alpha = (175 * alphaFactor).toInt().coerceIn(0, 225)
        canvas.drawCircle(cx, cy, outerR, outerGlowPaint)

        outerCorePaint.shader = outerSweep
        outerCorePaint.strokeWidth = (outerR * 0.045f).coerceAtLeast(2.5f)
        outerCorePaint.alpha = (255 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, outerR, outerCorePaint)

        // Inner counter-rotating turbine ring
        val innerR = outerR * 0.74f
        val innerSweep = SweepGradient(cx, cy, bhoochakramColors, null)
        reverseMatrix.setRotate((-chakraAngle * 2.2f) % 360f, cx, cy)
        innerSweep.setLocalMatrix(reverseMatrix)

        outerCorePaint.shader = innerSweep
        outerCorePaint.strokeWidth = (outerR * 0.03f).coerceAtLeast(2f)
        outerCorePaint.alpha = (235 * alphaFactor).toInt().coerceIn(0, 255)
        arcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
        for (seg in 0 until 6) {
            canvas.drawArc(arcRect, seg * 60f - chakraAngle, 38f, false, outerCorePaint)
        }

        // Center dark glass core + Battery Percentage + Custom Charging Label
        val coreR = outerR * 0.62f
        coreFillPaint.color = Color.argb((230 * alphaFactor).toInt().coerceIn(0, 240), 8, 12, 22)
        canvas.drawCircle(cx, cy, coreR, coreFillPaint)

        outerCorePaint.shader = outerSweep
        outerCorePaint.strokeWidth = (outerR * 0.018f).coerceAtLeast(1.5f)
        outerCorePaint.alpha = (220 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, coreR, outerCorePaint)

        pctTextPaint.textSize = outerR * 0.34f
        pctTextPaint.alpha = (255 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawText("$batteryPercent%", cx, cy + (outerR * 0.04f), pctTextPaint)

        voocBadgePaint.textSize = (outerR * 0.11f).coerceAtLeast(8f)
        voocBadgePaint.color = Color.parseColor("#00F5D4")
        voocBadgePaint.alpha = (250 * alphaFactor).toInt().coerceIn(0, 255)
        canvas.drawText(labelText, cx, cy + (outerR * 0.25f), voocBadgePaint)
    }
}

class EdgeNotificationListenerService : NotificationListenerService() {

    private var lastTriggerTime = 0L
    private var lastPackage = ""

    override fun onListenerConnected() {
        super.onListenerConnected()
        EdgeConfig.load(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(ComponentName(this, EdgeNotificationListenerService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (!EdgeConfig.notifFlashEnabled) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (sbn.isOngoing) return

        val flags = sbn.notification?.flags ?: 0
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val now = System.currentTimeMillis()
        if (pkg == lastPackage && (now - lastTriggerTime) < 850L) return
        lastPackage = pkg
        lastTriggerTime = now

        EdgeOverlayService.triggerNotificationFlash(pkg)
    }
}

class ChargingLockActivity : AppCompatActivity() {

    private var batteryPct = 85
    private lateinit var lockView: LockChakraView

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_POWER_DISCONNECTED -> {
                    finish()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (scale > 0 && level >= 0) {
                        batteryPct = ((level * 100) / scale).coerceIn(1, 100)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeConfig.load(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        val initialLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (initialLevel in 1..100) {
            batteryPct = initialLevel
        }

        lockView = LockChakraView(this)
        setContentView(lockView)
        hideSystemBars()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, lockReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(lockReceiver)
        } catch (_: Exception) {
        }
    }

    inner class LockChakraView(context: Context) : View(context) {
        private val edgeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val edgeCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val camGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val camCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#94A3B8")
        }
        private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#64748B")
        }
        private val edgeMatrix = Matrix()
        private val camMatrix = Matrix()
        private val rect = RectF()
        private var edgeAngle = 0f
        private var chakraAngle = 0f
        private var phase = 0f
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        private val dateFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())

        init {
            setBackgroundColor(Color.parseColor("#05070C"))
            setOnClickListener { finish() }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            phase += 0.14f
            edgeAngle = (edgeAngle + EdgeConfig.spinSpeed + 2.5f) % 360f
            chakraAngle = (chakraAngle + EdgeConfig.chakraSpeed) % 360f

            // Outer Bhoochakram edge border hugging full physical screen
            val sweep = SweepGradient(w / 2f, h / 2f, BhoochakramRenderer.bhoochakramColors, null)
            edgeMatrix.setRotate(edgeAngle, w / 2f, h / 2f)
            sweep.setLocalMatrix(edgeMatrix)

            val radius = EdgeConfig.cornerRadius
            val stroke = EdgeConfig.strokeWidth + 8f

            edgeGlowPaint.shader = sweep
            edgeGlowPaint.strokeWidth = stroke * 2.2f
            edgeGlowPaint.alpha = 185
            val gInset = edgeGlowPaint.strokeWidth / 2f
            rect.set(gInset, gInset, w - gInset, h - gInset)
            canvas.drawRoundRect(rect, radius, radius, edgeGlowPaint)

            edgeCorePaint.shader = sweep
            edgeCorePaint.strokeWidth = stroke * 0.65f
            edgeCorePaint.alpha = 250
            val cInset = edgeCorePaint.strokeWidth / 2f
            rect.set(cInset, cInset, w - cInset, h - cInset)
            canvas.drawRoundRect(rect, radius, radius, edgeCorePaint)

            // Punch-hole camera ring aligned to X% & Y
            if (EdgeConfig.cameraRingEnabled) {
                val cxCam = w * (EdgeConfig.cameraXPct / 100f)
                val cyCam = EdgeConfig.cameraY
                val camR = EdgeConfig.cameraRadius + 4f

                val camSweep = SweepGradient(cxCam, cyCam, BhoochakramRenderer.bhoochakramColors, null)
                camMatrix.setRotate((-edgeAngle * 1.5f) % 360f, cxCam, cyCam)
                camSweep.setLocalMatrix(camMatrix)

                camGlowPaint.shader = camSweep
                camGlowPaint.strokeWidth = 14f
                camGlowPaint.alpha = 175
                canvas.drawCircle(cxCam, cyCam, camR, camGlowPaint)

                camCorePaint.shader = camSweep
                camCorePaint.strokeWidth = 5f
                camCorePaint.alpha = 250
                canvas.drawCircle(cxCam, cyCam, camR, camCorePaint)
            }

            // Top Lock-Screen Clock & Date
            val now = Date()
            clockPaint.textSize = w * 0.16f
            canvas.drawText(timeFormat.format(now), w / 2f, h * 0.21f, clockPaint)
            datePaint.textSize = w * 0.038f
            canvas.drawText(dateFormat.format(now), w / 2f, h * 0.255f, datePaint)

            // Center Bhoochakram Wheel
            BhoochakramRenderer.drawWheel(
                canvas = canvas,
                cx = w / 2f,
                cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                chakraAngle = chakraAngle,
                phase = phase,
                alphaFactor = 1f,
                batteryPercent = batteryPct
            )

            // Bottom dismiss hint
            hintPaint.textSize = w * 0.032f
            canvas.drawText("Tap anywhere or unlock to close", w / 2f, h * 0.93f, hintPaint)

            postInvalidateOnAnimation()
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            EdgeConfig.load(context)
            if (EdgeConfig.autoStartBoot && EdgeConfig.wasRunning) {
                val hasOverlay = Settings.canDrawOverlays(context)
                val hasAudio = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (hasOverlay && hasAudio) {
                    try {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, EdgeOverlayService::class.java)
                        )
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }
}

class EdgeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        EdgeConfig.load(this)
        if (EdgeOverlayService.isRunning) {
            EdgeConfig.wasRunning = false
            EdgeConfig.save(this)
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
                EdgeConfig.wasRunning = true
                EdgeConfig.save(this)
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
        @Volatile private var previewUntil: Long = 0L
        @Volatile private var notifPulseUntil: Long = 0L
        @Volatile private var notifPackage: String? = null
        @Volatile private var isNotifPreviewCycle: Boolean = false
        @Volatile private var wakeSweepStart: Long = 0L

        fun triggerChargingPreview() {
            previewUntil = System.currentTimeMillis() + 8000L
        }

        fun triggerNotificationFlash(pkg: String?) {
            isNotifPreviewCycle = false
            notifPackage = pkg
            notifPulseUntil = System.currentTimeMillis() + (EdgeConfig.notifDurationSec * 1000L)
        }

        fun triggerNotificationFlashPreview() {
            isNotifPreviewCycle = true
            notifPackage = "com.whatsapp"
            notifPulseUntil = System.currentTimeMillis() + 5000L
        }

        fun triggerWakeSweep() {
            wakeSweepStart = System.currentTimeMillis()
        }
    }

    private lateinit var windowManager: WindowManager
    private lateinit var edgeView: EdgeVisualizerView
    private var visualizer: Visualizer? = null
    private var isScreenOn = true
    @Volatile private var isDeviceCharging = false
    @Volatile private var batteryPercent = 85
    @Volatile private var lowBatteryPulseUntil: Long = 0L
    private var lastLowBatAlertTime: Long = 0L

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    edgeView.visibility = View.GONE
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    edgeView.visibility = View.VISIBLE
                    if (EdgeConfig.wakeSweepEnabled) {
                        wakeSweepStart = System.currentTimeMillis()
                    }
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    isDeviceCharging = true
                    isScreenOn = true
                    edgeView.visibility = View.VISIBLE
                    previewUntil = System.currentTimeMillis() + 5000L

                    val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
                    if (EdgeConfig.chargingSurgeEnabled && km.isKeyguardLocked) {
                        try {
                            val lockIntent = Intent(this@EdgeOverlayService, ChargingLockActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                                )
                            }
                            startActivity(lockIntent)
                        } catch (_: Exception) {
                        }
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    isDeviceCharging = false
                    previewUntil = 0L
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    isDeviceCharging = charging
                    val pct = if (scale > 0 && level >= 0) (level * 100) / scale else batteryPercent
                    batteryPercent = pct.coerceIn(1, 100)

                    if (!charging && pct in 1..15 && EdgeConfig.lowBatteryPulseEnabled) {
                        val now = System.currentTimeMillis()
                        if (now - lastLowBatAlertTime > 180_000L) {
                            lastLowBatAlertTime = now
                            lowBatteryPulseUntil = now + 3500L
                        }
                    }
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
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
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
            .setContentTitle("AuraEdge v4 Active")
            .setContentText("Beat, notification alert & lock wheel visualizer running")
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
            unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        if (::edgeView.isInitialized) {
            windowManager.removeView(edgeView)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    inner class EdgeVisualizerView(context: Context) : View(context) {
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val camGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val camCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val wakeEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val wakeRipplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        private val matrix = Matrix()
        private val camMatrix = Matrix()
        private val rect = RectF()

        private var rotationAngle = 0f
        private var chakraAngle = 0f
        private var rawBeat = 0f
        private var smoothBeat = 0f
        private var visibilityAlpha = 1f
        private var chakraAlpha = 0f
        private var phase = 0f

        private val audioManager = context.getSystemService(AUDIO_SERVICE) as AudioManager
        private val keyguardManager = context.getSystemService(KEYGUARD_SERVICE) as KeyguardManager

        private val lowBatColors = intArrayOf(
            Color.parseColor("#FF1744"),
            Color.parseColor("#FF5252"),
            Color.parseColor("#D50000"),
            Color.parseColor("#FF1744")
        )

        private val demoCyclePackages = listOf(
            "com.whatsapp",
            "org.telegram.messenger",
            "com.instagram.android",
            "com.google.android.youtube",
            "com.google.android.dialer"
        )

        fun updateBeatLevel(level: Float) {
            rawBeat = level
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!isScreenOn) return

            val now = System.currentTimeMillis()
            val isPreview = now < previewUntil
            val isNotifFlash = EdgeConfig.notifFlashEnabled && (now < notifPulseUntil)
            val wakeElapsed = now - wakeSweepStart
            val isWakeSweeping = EdgeConfig.wakeSweepEnabled && (wakeSweepStart > 0L) && (wakeElapsed in 0L..2000L)
            val isLocked = keyguardManager.isKeyguardLocked

            val showChakraTarget = EdgeConfig.chargingSurgeEnabled && (
                isPreview || (isDeviceCharging && (!EdgeConfig.chakraLockScreenOnly || isLocked))
            )
            chakraAlpha += ((if (showChakraTarget) 1f else 0f) - chakraAlpha) * 0.14f

            val isChargingEdge = EdgeConfig.chargingSurgeEnabled && (isDeviceCharging || isPreview)
            val isLowBatSurge = !isChargingEdge && !isNotifFlash && (now < lowBatteryPulseUntil)

            val musicPlaying = audioManager.isMusicActive
            val isActiveAudio = musicPlaying || rawBeat > 0.03f
            phase += 0.14f

            val anyVisualActive = isActiveAudio || isChargingEdge || isNotifFlash || isLowBatSurge || isWakeSweeping
            val targetVis = if (EdgeConfig.autoHidePaused && !anyVisualActive) 0f else 1f
            visibilityAlpha += (targetVis - visibilityAlpha) * 0.14f

            if (visibilityAlpha < 0.01f && chakraAlpha < 0.01f) {
                postInvalidateDelayed(90L)
                return
            }

            val targetBeat = when {
                isNotifFlash -> 0.80f + 0.35f * sin(phase * 1.8f).toFloat()
                isChargingEdge || isLowBatSurge -> 0.70f + 0.30f * sin(phase * 1.3f).toFloat()
                rawBeat > 0.03f -> rawBeat
                musicPlaying -> 0.45f + 0.35f * sin(phase).toFloat()
                else -> 0.08f
            }
            smoothBeat += (targetBeat - smoothBeat) * 0.25f

            val colors = when {
                isNotifFlash -> {
                    if (EdgeConfig.appMatchedColors) {
                        val activePkg = if (isNotifPreviewCycle) {
                            val idx = ((now / 1000L) % demoCyclePackages.size).toInt()
                            demoCyclePackages[idx]
                        } else {
                            notifPackage
                        }
                        EdgeConfig.appPaletteForPackage(activePkg) ?: EdgeConfig.currentColors()
                    } else {
                        EdgeConfig.currentColors()
                    }
                }
                isChargingEdge -> BhoochakramRenderer.bhoochakramColors
                isLowBatSurge -> lowBatColors
                else -> EdgeConfig.currentColors()
            }

            val w = width.toFloat()
            val h = height.toFloat()
            val radius = EdgeConfig.cornerRadius
            val baseStroke = EdgeConfig.strokeWidth + (smoothBeat * 14f)

            rotationAngle = (rotationAngle + EdgeConfig.spinSpeed + smoothBeat * 3.5f) % 360f
            chakraAngle = (chakraAngle + EdgeConfig.chakraSpeed) % 360f

            val cxCam = w * (EdgeConfig.cameraXPct / 100f)
            val cyCam = EdgeConfig.cameraY

            // 1. Outer Screen Edge Glow
            if (visibilityAlpha >= 0.01f) {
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
                    val camR = EdgeConfig.cameraRadius + (smoothBeat * 7f)

                    val camGradient = SweepGradient(cxCam, cyCam, colors, null)
                    camMatrix.setRotate((-rotationAngle * 1.5f) % 360f, cxCam, cyCam)
                    camGradient.setLocalMatrix(camMatrix)

                    camGlowPaint.shader = camGradient
                    camGlowPaint.strokeWidth = (5f + smoothBeat * 7f) * 2.2f
                    camGlowPaint.alpha = ((95 + smoothBeat * 110) * visibilityAlpha).toInt().coerceIn(0, 225)
                    canvas.drawCircle(cxCam, cyCam, camR, camGlowPaint)

                    camCorePaint.shader = camGradient
                    camCorePaint.strokeWidth = 3f + smoothBeat * 4f
                    camCorePaint.alpha = ((180 + smoothBeat * 75) * visibilityAlpha).toInt().coerceIn(0, 255)
                    canvas.drawCircle(cxCam, cyCam, camR, camCorePaint)
                }
            }

            // 3. Screen-Wake "Hello Sweep" Light Wave
            if (isWakeSweeping) {
                val t = (wakeElapsed / 2000f).coerceIn(0f, 1f)
                val ease = 1f - (1f - t) * (1f - t)
                val fade = (1f - t).coerceIn(0f, 1f)
                val leadColor = colors[0]

                // Expanding camera ripple
                val rippleR = EdgeConfig.cameraRadius + 8f + (ease * 80f)
                wakeRipplePaint.color = leadColor
                wakeRipplePaint.strokeWidth = (8f * fade).coerceAtLeast(2f)
                wakeRipplePaint.alpha = (235 * fade).toInt().coerceIn(0, 255)
                canvas.drawCircle(cxCam, cyCam, rippleR, wakeRipplePaint)

                // Top-to-bottom cascading edge light band
                val pCenter = ease.coerceIn(0.05f, 0.95f)
                val pStart = (pCenter - 0.18f).coerceAtLeast(0f)
                val pEnd = (pCenter + 0.18f).coerceAtMost(1f)
                val bandAlpha = (240 * fade).toInt().coerceIn(0, 255)
                val bandColor = Color.argb(
                    bandAlpha,
                    Color.red(leadColor),
                    Color.green(leadColor),
                    Color.blue(leadColor)
                )

                wakeEdgePaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, bandColor, Color.TRANSPARENT, Color.TRANSPARENT),
                    floatArrayOf(0f, pStart, pCenter, pEnd, 1f),
                    Shader.TileMode.CLAMP
                )
                wakeEdgePaint.strokeWidth = EdgeConfig.strokeWidth + 14f
                val wInset = wakeEdgePaint.strokeWidth / 2f
                rect.set(wInset, wInset, w - wInset, h - wInset)
                canvas.drawRoundRect(rect, radius, radius, wakeEdgePaint)
            }

            // 4. Bhoochakram Charging Wheel (Unlocked burst or continuous when lock-only is off)
            if (chakraAlpha >= 0.01f) {
                BhoochakramRenderer.drawWheel(
                    canvas = canvas,
                    cx = w / 2f,
                    cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                    chakraAngle = chakraAngle,
                    phase = phase,
                    alphaFactor = chakraAlpha,
                    batteryPercent = batteryPercent
                )
            }

            postInvalidateOnAnimation()
        }
    }
}
