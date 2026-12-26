package com.viswesh.auraedge

import android.Manifest
import android.annotation.SuppressLint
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
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.audiofx.Visualizer
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.DateFormat
import android.view.Display
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// =================================================================================================
// Settings
// =================================================================================================

object EdgeConfig {
    private const val PREFS = "auraedge_final_prefs"
    private const val DEFAULT_LABEL = "⚡ FAST CHARGING"

    @Volatile var cornerRadius: Float = 105f
    @Volatile var strokeWidth: Float = 12f
    @Volatile var spinSpeed: Float = 4f
    @Volatile var autoHidePaused: Boolean = true
    @Volatile var landscapeAutoHide: Boolean = false
    @Volatile var cameraRingEnabled: Boolean = true
    @Volatile var cameraXPct: Float = 50f
    @Volatile var cameraY: Float = 68f
    @Volatile var cameraRadius: Float = 34f

    @Volatile var animStyle: Int = 0
    @Volatile var bassSensitivity: Float = 1.2f
    @Volatile var glowSpread: Float = 1f
    @Volatile var albumArtColors: Boolean = true

    @Volatile var cameraPillEnabled: Boolean = true
    @Volatile var notifFlashEnabled: Boolean = true
    @Volatile var appMatchedColors: Boolean = true
    @Volatile var notifDurationSec: Int = 6
    @Volatile var wakeSweepEnabled: Boolean = true
    @Volatile var lowBatteryPulseEnabled: Boolean = true

    @Volatile var quietEnabled: Boolean = false
    @Volatile var quietStartHour: Int = 23
    @Volatile var quietStartMin: Int = 30
    @Volatile var quietEndHour: Int = 6
    @Volatile var quietEndMin: Int = 30

    @Volatile var chargingSurgeEnabled: Boolean = true
    @Volatile var chakraLockScreenOnly: Boolean = true
    @Volatile var chakraSpeed: Float = 13f
    @Volatile var chakraRadius: Float = 165f
    @Volatile var chakraVerticalPct: Float = 52f
    @Volatile var chargingLabel: String = DEFAULT_LABEL

    @Volatile var autoStartBoot: Boolean = true
    @Volatile var wasRunning: Boolean = false
    @Volatile var themeIndex: Int = 0
    @Volatile var customHue1: Float = 175f
    @Volatile var customHue2: Float = 285f
    @Volatile var customHue3: Float = 330f
    @Volatile var useThreeColors: Boolean = true

    private fun palette(vararg hex: String): IntArray =
        IntArray(hex.size) { Color.parseColor(hex[it]) }

    private val themes = listOf(
        palette("#00F5D4", "#9B5DE5", "#F15BB5", "#00F5D4"),
        palette("#FF2A5F", "#FF9E00", "#FFEA00", "#FF2A5F"),
        palette("#00E676", "#00B0FF", "#2979FF", "#00E676"),
        palette("#FF1744", "#FFEA00", "#00E676", "#00B0FF", "#D500F9", "#FF1744")
    )

    private val whatsapp = palette("#25D366", "#00E676", "#B9F6CA", "#25D366")
    private val telegram = palette("#24A1DE", "#00E5FF", "#80D8FF", "#24A1DE")
    private val instagram = palette("#F58529", "#DD2A7B", "#8134AF", "#F58529")
    private val crimson = palette("#FF1744", "#FF5252", "#FF8A80", "#FF1744")
    private val calls = palette("#FFD600", "#FFAB00", "#FFFF8D", "#FFD600")
    private val snapchat = palette("#FFFC00", "#FFD600", "#FFFFFF", "#FFFC00")

    private var customCache: IntArray? = null
    private var customKey = ""

    fun appPaletteForPackage(pkg: String?): IntArray? {
        val p = pkg?.lowercase(Locale.ROOT) ?: return null
        return when {
            "whatsapp" in p -> whatsapp
            "telegram" in p || "challegram" in p -> telegram
            "instagram" in p -> instagram
            "snapchat" in p -> snapchat
            "youtube" in p || ".gm" in p || "mail" in p -> crimson
            "dialer" in p || "incallui" in p || "telecom" in p -> calls
            else -> null
        }
    }

    @Synchronized
    fun currentColors(): IntArray {
        if (themeIndex != 4) return themes[themeIndex.coerceIn(0, themes.lastIndex)]
        val key = "$customHue1|$customHue2|$customHue3|$useThreeColors"
        val cached = customCache
        if (cached != null && key == customKey) return cached

        fun hsv(hue: Float) = Color.HSVToColor(floatArrayOf(hue, 0.95f, 1f))
        val c1 = hsv(customHue1)
        val c2 = hsv(customHue2)
        val result = if (useThreeColors) {
            intArrayOf(c1, c2, hsv(customHue3), c1)
        } else {
            intArrayOf(c1, c2, c1)
        }
        customCache = result
        customKey = key
        return result
    }

    fun isQuietNow(): Boolean {
        if (!quietEnabled) return false
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val start = quietStartHour * 60 + quietStartMin
        val end = quietEndHour * 60 + quietEndMin
        return if (start <= end) now >= start && now < end else now >= start || now < end
    }

    fun load(context: Context) {
        val finalPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var source = finalPrefs
        var migrating = false
        if (finalPrefs.all.isEmpty()) {
            for (name in arrayOf("auraedge_v4_prefs", "auraedge_v3_prefs")) {
                val old = context.getSharedPreferences(name, Context.MODE_PRIVATE)
                if (old.all.isNotEmpty()) {
                    source = old
                    migrating = true
                    break
                }
            }
        }

        cornerRadius = source.getFloat("cornerRadius", 105f)
        strokeWidth = source.getFloat("strokeWidth", 12f)
        spinSpeed = source.getFloat("spinSpeed", 4f)
        autoHidePaused = source.getBoolean("autoHidePaused", true)
        landscapeAutoHide = source.getBoolean("landscapeAutoHide", false)
        cameraRingEnabled = source.getBoolean("cameraRingEnabled", true)
        cameraXPct = source.getFloat("cameraXPct", 50f)
        cameraY = source.getFloat("cameraY", 68f)
        cameraRadius = source.getFloat("cameraRadius", 34f)
        animStyle = source.getInt("animStyle", 0)
        bassSensitivity = source.getFloat("bassSensitivity", 1.2f)
        glowSpread = source.getFloat("glowSpread", 1f)
        albumArtColors = source.getBoolean("albumArtColors", true)
        cameraPillEnabled = source.getBoolean("cameraPillEnabled", true)
        notifFlashEnabled = source.getBoolean("notifFlashEnabled", true)
        appMatchedColors = source.getBoolean("appMatchedColors", true)
        notifDurationSec = source.getInt("notifDurationSec", 6)
        wakeSweepEnabled = source.getBoolean("wakeSweepEnabled", true)
        lowBatteryPulseEnabled = source.getBoolean("lowBatteryPulseEnabled", true)
        quietEnabled = source.getBoolean("quietEnabled", false)
        quietStartHour = source.getInt("quietStartHour", 23)
        quietStartMin = source.getInt("quietStartMin", 30)
        quietEndHour = source.getInt("quietEndHour", 6)
        quietEndMin = source.getInt("quietEndMin", 30)
        chargingSurgeEnabled = source.getBoolean("chargingSurgeEnabled", true)
        chakraLockScreenOnly = source.getBoolean("chakraLockScreenOnly", true)
        chakraSpeed = source.getFloat("chakraSpeed", 13f)
        chakraRadius = source.getFloat("chakraRadius", 165f)
        chakraVerticalPct = source.getFloat("chakraVerticalPct", 52f)
        chargingLabel = source.getString("chargingLabel", DEFAULT_LABEL) ?: DEFAULT_LABEL
        autoStartBoot = source.getBoolean("autoStartBoot", true)
        wasRunning = source.getBoolean("wasRunning", false)
        themeIndex = source.getInt("themeIndex", 0)
        customHue1 = source.getFloat("customHue1", 175f)
        customHue2 = source.getFloat("customHue2", 285f)
        customHue3 = source.getFloat("customHue3", 330f)
        useThreeColors = source.getBoolean("useThreeColors", true)

        if (migrating) save(context)
    }

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("cornerRadius", cornerRadius)
            .putFloat("strokeWidth", strokeWidth)
            .putFloat("spinSpeed", spinSpeed)
            .putBoolean("autoHidePaused", autoHidePaused)
            .putBoolean("landscapeAutoHide", landscapeAutoHide)
            .putBoolean("cameraRingEnabled", cameraRingEnabled)
            .putFloat("cameraXPct", cameraXPct)
            .putFloat("cameraY", cameraY)
            .putFloat("cameraRadius", cameraRadius)
            .putInt("animStyle", animStyle)
            .putFloat("bassSensitivity", bassSensitivity)
            .putFloat("glowSpread", glowSpread)
            .putBoolean("albumArtColors", albumArtColors)
            .putBoolean("cameraPillEnabled", cameraPillEnabled)
            .putBoolean("notifFlashEnabled", notifFlashEnabled)
            .putBoolean("appMatchedColors", appMatchedColors)
            .putInt("notifDurationSec", notifDurationSec)
            .putBoolean("wakeSweepEnabled", wakeSweepEnabled)
            .putBoolean("lowBatteryPulseEnabled", lowBatteryPulseEnabled)
            .putBoolean("quietEnabled", quietEnabled)
            .putInt("quietStartHour", quietStartHour)
            .putInt("quietStartMin", quietStartMin)
            .putInt("quietEndHour", quietEndHour)
            .putInt("quietEndMin", quietEndMin)
            .putBoolean("chargingSurgeEnabled", chargingSurgeEnabled)
            .putBoolean("chakraLockScreenOnly", chakraLockScreenOnly)
            .putFloat("chakraSpeed", chakraSpeed)
            .putFloat("chakraRadius", chakraRadius)
            .putFloat("chakraVerticalPct", chakraVerticalPct)
            .putString("chargingLabel", chargingLabel)
            .putBoolean("autoStartBoot", autoStartBoot)
            .putBoolean("wasRunning", wasRunning)
            .putInt("themeIndex", themeIndex)
            .putFloat("customHue1", customHue1)
            .putFloat("customHue2", customHue2)
            .putFloat("customHue3", customHue3)
            .putBoolean("useThreeColors", useThreeColors)
            .apply()
    }

    fun resetToDefaults() {
        cornerRadius = 105f
        strokeWidth = 12f
        spinSpeed = 4f
        autoHidePaused = true
        landscapeAutoHide = false
        cameraRingEnabled = true
        cameraXPct = 50f
        cameraY = 68f
        cameraRadius = 34f
        animStyle = 0
        bassSensitivity = 1.2f
        glowSpread = 1f
        albumArtColors = true
        cameraPillEnabled = true
        notifFlashEnabled = true
        appMatchedColors = true
        notifDurationSec = 6
        wakeSweepEnabled = true
        lowBatteryPulseEnabled = true
        quietEnabled = false
        quietStartHour = 23
        quietStartMin = 30
        quietEndHour = 6
        quietEndMin = 30
        chargingSurgeEnabled = true
        chakraLockScreenOnly = true
        chakraSpeed = 13f
        chakraRadius = 165f
        chakraVerticalPct = 52f
        chargingLabel = DEFAULT_LABEL
        autoStartBoot = true
        themeIndex = 0
        customHue1 = 175f
        customHue2 = 285f
        customHue3 = 330f
        useThreeColors = true
    }
}

// =================================================================================================
// Renderers
// =================================================================================================

/** Reuses a SweepGradient until its centre or colours change, so onDraw does not allocate. */
class CachedSweep {
    private var shader: SweepGradient? = null
    private var lastX = 0f
    private var lastY = 0f
    private var lastColors: IntArray? = null
    private val matrix = Matrix()

    fun get(cx: Float, cy: Float, colors: IntArray, angle: Float): SweepGradient {
        var current = shader
        if (current == null || cx != lastX || cy != lastY || colors !== lastColors) {
            current = SweepGradient(cx, cy, colors, null)
            shader = current
            lastX = cx
            lastY = cy
            lastColors = colors
        }
        matrix.setRotate(angle, cx, cy)
        current.setLocalMatrix(matrix)
        return current
    }
}

class AuraRenderer {
    /** Live spectrum (0..1 per band) for the equalizer style. Null means simulate it. */
    var spectrum: FloatArray? = null

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val edgeSweep = CachedSweep()
    private val ringSweep = CachedSweep()
    private val rect = RectF()

    private val border = Path()
    private val segment = Path()
    private val measure = PathMeasure()
    private var borderKey = 0f
    private var borderW = 0f
    private var borderH = 0f

    private val sparkCount = 90
    private val sparkX = FloatArray(sparkCount)
    private val sparkY = FloatArray(sparkCount)
    private val sparkVx = FloatArray(sparkCount)
    private val sparkVy = FloatArray(sparkCount)
    private val sparkLife = FloatArray(sparkCount)
    private var sparkCursor = 0

    private fun alphaOf(value: Float): Int = value.toInt().coerceIn(0, 255)

    private fun colorAt(colors: IntArray, t: Float): Int {
        val scaled = t.coerceIn(0f, 1f) * (colors.size - 1)
        val index = scaled.toInt().coerceAtMost(colors.size - 2)
        val f = scaled - index
        val a = colors[index]
        val b = colors[index + 1]
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt()
        )
    }

    fun drawEdge(
        canvas: Canvas,
        w: Float,
        h: Float,
        colors: IntArray,
        angle: Float,
        phase: Float,
        level: Float,
        alpha: Float,
        style: Int,
        corner: Float,
        stroke: Float,
        spread: Float,
        unit: Float
    ) {
        val sweep = edgeSweep.get(w / 2f, h / 2f, colors, angle)
        glowPaint.shader = sweep
        corePaint.shader = sweep

        when (style) {
            1 -> drawComets(canvas, w, h, angle, level, alpha, corner, stroke, spread, unit)
            2 -> {
                drawRing(canvas, w, h, corner, stroke * 0.35f, spread, 0.35f * alpha)
                drawBars(canvas, w, h, colors, phase, level, alpha, stroke, unit)
            }
            3 -> {
                val breath = 0.5f + 0.5f * sin(phase * 0.22f)
                drawRing(
                    canvas, w, h, corner,
                    stroke * (0.9f + 0.6f * breath),
                    spread,
                    alpha * (0.3f + 0.7f * breath)
                )
            }
            4 -> {
                drawRing(canvas, w, h, corner, stroke * 0.55f, spread, alpha * 0.7f)
                drawSparks(canvas, w, h, colors, level, alpha, unit)
            }
            else -> drawRing(canvas, w, h, corner, stroke + level * 14f * unit, spread, alpha)
        }
    }

    private fun drawRing(
        canvas: Canvas,
        w: Float,
        h: Float,
        corner: Float,
        width: Float,
        spread: Float,
        alpha: Float
    ) {
        glowPaint.strokeWidth = width * 2.2f * spread
        glowPaint.alpha = alphaOf(150f * alpha)
        var inset = glowPaint.strokeWidth / 2f
        rect.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(rect, corner, corner, glowPaint)

        corePaint.strokeWidth = width * 0.65f
        corePaint.alpha = alphaOf(240f * alpha)
        inset = corePaint.strokeWidth / 2f
        rect.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(rect, corner, corner, corePaint)
    }

    /** Builds a clockwise rounded-rectangle path that starts at the top centre. */
    private fun prepareBorder(w: Float, h: Float, corner: Float, inset: Float) {
        val key = corner * 1000f + inset
        if (w == borderW && h == borderH && abs(key - borderKey) < 0.5f) return
        borderW = w
        borderH = h
        borderKey = key

        val l = inset
        val t = inset
        val r = w - inset
        val b = h - inset
        val c = corner.coerceIn(1f, min(r - l, b - t) / 2f)
        border.reset()
        border.moveTo(w / 2f, t)
        border.lineTo(r - c, t)
        rect.set(r - 2 * c, t, r, t + 2 * c)
        border.arcTo(rect, -90f, 90f)
        border.lineTo(r, b - c)
        rect.set(r - 2 * c, b - 2 * c, r, b)
        border.arcTo(rect, 0f, 90f)
        border.lineTo(l + c, b)
        rect.set(l, b - 2 * c, l + 2 * c, b)
        border.arcTo(rect, 90f, 90f)
        border.lineTo(l, t + c)
        rect.set(l, t, l + 2 * c, t + 2 * c)
        border.arcTo(rect, 180f, 90f)
        border.close()
        measure.setPath(border, false)
    }

    private fun drawSegment(canvas: Canvas, from: Float, to: Float, paint: Paint) {
        val length = measure.length
        if (length <= 0f) return
        var start = from % length
        if (start < 0f) start += length
        val end = start + (to - from)
        segment.reset()
        measure.getSegment(start, min(end, length), segment, true)
        canvas.drawPath(segment, paint)
        if (end > length) {
            segment.reset()
            measure.getSegment(0f, end - length, segment, true)
            canvas.drawPath(segment, paint)
        }
    }

    private fun drawComets(
        canvas: Canvas,
        w: Float,
        h: Float,
        angle: Float,
        level: Float,
        alpha: Float,
        corner: Float,
        stroke: Float,
        spread: Float,
        unit: Float
    ) {
        val width = stroke + level * 10f * unit
        prepareBorder(w, h, corner, stroke)
        val length = measure.length
        val tail = length * 0.22f
        val pieces = 12
        val travel = (angle / 360f) * length

        for (comet in 0..1) {
            val direction = if (comet == 0) 1f else -1f
            val head = if (comet == 0) travel else length / 2f - travel
            for (i in 0 until pieces) {
                val near = i.toFloat() / pieces
                val far = (i + 1f) / pieces
                val a = head - direction * tail * near
                val b = head - direction * tail * far
                val strength = 1f - near

                glowPaint.strokeWidth = width * 2.2f * spread * strength
                glowPaint.alpha = alphaOf(70f * strength * alpha)
                drawSegment(canvas, min(a, b), max(a, b), glowPaint)

                corePaint.strokeWidth = width * (0.25f + 0.75f * strength)
                corePaint.alpha = alphaOf(255f * strength * alpha)
                drawSegment(canvas, min(a, b), max(a, b), corePaint)
            }
        }
    }

    private fun drawBars(
        canvas: Canvas,
        w: Float,
        h: Float,
        colors: IntArray,
        phase: Float,
        level: Float,
        alpha: Float,
        stroke: Float,
        unit: Float
    ) {
        val count = 22
        val top = h * 0.14f
        val step = h * 0.72f / count
        fillPaint.shader = null
        for (i in 0 until count) {
            // Low frequencies sit at the bottom.
            val band = count - 1 - i
            val live = spectrum
            val value = if (live != null && live.isNotEmpty()) {
                live[band.coerceAtMost(live.size - 1)]
            } else {
                level * (0.35f + 0.65f * abs(sin(phase * 0.9f + band * 0.55f)))
            }
            val length = stroke + value.coerceIn(0f, 1f) * 90f * unit
            val y = top + i * step
            val radius = step * 0.3f
            fillPaint.color = colorAt(colors, i.toFloat() / (count - 1))
            fillPaint.alpha = alphaOf(225f * alpha)
            rect.set(-radius, y, length, y + step * 0.6f)
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            rect.set(w - length, y, w + radius, y + step * 0.6f)
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
        }
    }

    private fun drawSparks(
        canvas: Canvas,
        w: Float,
        h: Float,
        colors: IntArray,
        level: Float,
        alpha: Float,
        unit: Float
    ) {
        val births = if (level > 0.45f) (level * 5f).toInt() else 0
        for (n in 0 until births) {
            val i = sparkCursor
            sparkCursor = (sparkCursor + 1) % sparkCount
            val speed = (4f + Random.nextFloat() * 9f) * unit
            val drift = (Random.nextFloat() - 0.5f) * 3f * unit
            when (Random.nextInt(4)) {
                0 -> {
                    sparkX[i] = 0f
                    sparkY[i] = Random.nextFloat() * h
                    sparkVx[i] = speed
                    sparkVy[i] = drift
                }
                1 -> {
                    sparkX[i] = w
                    sparkY[i] = Random.nextFloat() * h
                    sparkVx[i] = -speed
                    sparkVy[i] = drift
                }
                2 -> {
                    sparkX[i] = Random.nextFloat() * w
                    sparkY[i] = 0f
                    sparkVx[i] = drift
                    sparkVy[i] = speed
                }
                else -> {
                    sparkX[i] = Random.nextFloat() * w
                    sparkY[i] = h
                    sparkVx[i] = drift
                    sparkVy[i] = -speed
                }
            }
            sparkLife[i] = 1f
        }

        fillPaint.shader = null
        for (i in 0 until sparkCount) {
            if (sparkLife[i] <= 0f) continue
            sparkX[i] += sparkVx[i]
            sparkY[i] += sparkVy[i]
            sparkLife[i] -= 0.045f
            fillPaint.color = colors[i % colors.size]
            fillPaint.alpha = alphaOf(255f * sparkLife[i] * alpha)
            canvas.drawCircle(sparkX[i], sparkY[i], (2f + 6f * sparkLife[i]) * unit, fillPaint)
        }
    }

    fun drawCameraRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        colors: IntArray,
        angle: Float,
        level: Float,
        alpha: Float,
        unit: Float
    ) {
        val sweep = ringSweep.get(cx, cy, colors, (-angle * 1.5f) % 360f)
        val r = radius + level * 7f * unit

        glowPaint.shader = sweep
        glowPaint.strokeWidth = (11f + level * 15f) * unit
        glowPaint.alpha = alphaOf((95f + level * 110f) * alpha)
        canvas.drawCircle(cx, cy, r, glowPaint)

        corePaint.shader = sweep
        corePaint.strokeWidth = ((3f + level * 4f) * unit).coerceAtLeast(1.5f)
        corePaint.alpha = alphaOf((180f + level * 75f) * alpha)
        canvas.drawCircle(cx, cy, r, corePaint)
    }

    fun drawPill(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        camRadius: Float,
        progress: Float,
        colors: IntArray,
        title: String,
        subtitle: String,
        isMusic: Boolean,
        phase: Float,
        level: Float,
        alpha: Float,
        maxWidth: Float,
        unit: Float
    ) {
        val p = progress.coerceIn(0f, 1f)
        val pad = 12f * unit
        val small = camRadius * 2f + pad * 2f
        val fullWidth = max(small, min(maxWidth * 0.78f, 660f * unit))
        val width = small + (fullWidth - small) * p
        val height = small + 96f * unit * p

        val margin = 8f * unit
        val centred = cx.coerceIn(width / 2f + margin, max(width / 2f + margin, maxWidth - width / 2f - margin))
        val top = (cy - camRadius - pad).coerceAtLeast(0f)
        rect.set(centred - width / 2f, top, centred + width / 2f, top + height)
        val round = min(height / 2f, small / 2f + 18f * unit)

        fillPaint.shader = null
        fillPaint.color = Color.rgb(9, 13, 23)
        fillPaint.alpha = alphaOf(240f * alpha)
        canvas.drawRoundRect(rect, round, round, fillPaint)
        corePaint.shader = null
        corePaint.color = colors[0]
        corePaint.strokeWidth = (2f * unit).coerceAtLeast(1f)
        corePaint.alpha = alphaOf(170f * alpha)
        canvas.drawRoundRect(rect, round, round, corePaint)

        if (EdgeConfig.cameraRingEnabled) {
            drawCameraRing(canvas, cx, cy, camRadius, colors, phase * 20f, level * 0.4f, alpha, unit)
        }
        if (p < 0.55f) return

        val fade = ((p - 0.55f) / 0.45f) * alpha
        val left = centred - width / 2f + 30f * unit
        val rowY = top + small + 34f * unit

        fillPaint.color = colors[1 % colors.size]
        fillPaint.alpha = alphaOf(255f * fade)
        if (isMusic) {
            for (i in 0 until 4) {
                val bar = (10f + 36f * level * abs(sin(phase * 1.4f + i * 1.3f))) * unit
                val x = left + i * 12f * unit
                canvas.drawRect(x, rowY + 24f * unit - bar, x + 7f * unit, rowY + 24f * unit, fillPaint)
            }
        } else {
            canvas.drawCircle(left + 20f * unit, rowY, 13f * unit, fillPaint)
        }

        val textLeft = left + 66f * unit
        val textWidth = centred + width / 2f - 26f * unit - textLeft
        titlePaint.textSize = (32f * unit).coerceAtLeast(6f)
        titlePaint.color = Color.WHITE
        titlePaint.alpha = alphaOf(255f * fade)
        subtitlePaint.textSize = (25f * unit).coerceAtLeast(5f)
        subtitlePaint.color = Color.rgb(148, 163, 184)
        subtitlePaint.alpha = alphaOf(255f * fade)

        val titleChars = titlePaint.breakText(title, true, textWidth, null)
        val subtitleChars = subtitlePaint.breakText(subtitle, true, textWidth, null)
        canvas.drawText(title, 0, titleChars, textLeft, rowY - 2f * unit, titlePaint)
        canvas.drawText(subtitle, 0, subtitleChars, textLeft, rowY + 30f * unit, subtitlePaint)
    }

    fun drawWakeSweep(
        canvas: Canvas,
        w: Float,
        h: Float,
        colors: IntArray,
        progress: Float,
        camX: Float,
        camY: Float,
        camRadius: Float,
        corner: Float,
        stroke: Float,
        unit: Float
    ) {
        val t = progress.coerceIn(0f, 1f)
        val ease = 1f - (1f - t) * (1f - t)
        val fade = 1f - t * t

        corePaint.shader = null
        corePaint.color = colors[0]
        corePaint.strokeWidth = (8f * unit * fade).coerceAtLeast(1f)
        corePaint.alpha = alphaOf(230f * (1f - t))
        canvas.drawCircle(camX, camY, camRadius + (8f + ease * 90f) * unit, corePaint)

        val width = stroke + 14f * unit
        prepareBorder(w, h, corner, width / 2f)
        val half = measure.length / 2f
        val origin = camX - w / 2f
        val head = ease * half
        val tail = half * 0.18f

        corePaint.strokeWidth = width
        corePaint.alpha = alphaOf(240f * fade)
        drawSegment(canvas, origin + max(0f, head - tail), origin + head, corePaint)
        drawSegment(canvas, origin - head, origin - max(0f, head - tail), corePaint)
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

    private val sparkPalette = intArrayOf(
        Color.parseColor("#FF1744"),
        Color.parseColor("#FFEA00"),
        Color.parseColor("#00E676"),
        Color.parseColor("#00E5FF"),
        Color.parseColor("#FF4081"),
        Color.parseColor("#FFFFFF")
    )

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(Color.argb(130, 0, 230, 118), Color.argb(80, 213, 0, 249), Color.TRANSPARENT),
            floatArrayOf(0.25f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val percentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val outerSweep = CachedSweep()
    private val innerSweep = CachedSweep()
    private val arc = RectF()

    /** One spiral flame blade on a circle of radius 1. */
    private val blade = Path().apply {
        for (step in 0..10) {
            val t = step / 10f
            val radians = Math.toRadians(t * 24.0)
            val r = 0.76f + 0.19f * t
            val x = (cos(radians) * r).toFloat()
            val y = (sin(radians) * r).toFloat()
            if (step == 0) moveTo(x, y) else lineTo(x, y)
        }
    }

    private var lastPercent = -1
    private var percentText = ""

    private fun alphaOf(value: Float): Int = value.toInt().coerceIn(0, 255)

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
        val pulse = 1f + 0.04f * sin(phase * 1.6f)
        val outer = (overrideRadius ?: EdgeConfig.chakraRadius) * pulse

        haloPaint.alpha = alphaOf(255f * alphaFactor)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(outer * 1.7f, outer * 1.7f)
        canvas.drawCircle(0f, 0f, 1f, haloPaint)
        canvas.restore()

        for (i in 0 until 36) {
            val radians = Math.toRadians(((i * 10f + chakraAngle) % 360f).toDouble())
            val c = cos(radians).toFloat()
            val s = sin(radians).toFloat()
            val life = (phase * 0.65f + i * 0.29f) % 1f
            val travel = life * outer * 0.72f
            val drift = life * outer * 0.18f
            val rimX = cx + outer * c
            val rimY = cy + outer * s
            val tailTravel = (travel - outer * 0.2f).coerceAtLeast(0f)
            val tailDrift = (drift - outer * 0.04f).coerceAtLeast(0f)

            linePaint.color = sparkPalette[i % sparkPalette.size]
            linePaint.strokeWidth = (outer * 0.036f * (1f - life * 0.6f)).coerceAtLeast(1f)
            linePaint.alpha = alphaOf((1f - life) * 250f * alphaFactor)
            canvas.drawLine(
                rimX - s * tailTravel + c * tailDrift,
                rimY + c * tailTravel + s * tailDrift,
                rimX - s * travel + c * drift,
                rimY + c * travel + s * drift,
                linePaint
            )
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate((-chakraAngle * 1.45f) % 360f)
        canvas.scale(outer, outer)
        linePaint.strokeWidth = 0.05f
        for (i in 0 until 12) {
            linePaint.color = sparkPalette[i % sparkPalette.size]
            linePaint.alpha = alphaOf(220f * alphaFactor)
            canvas.drawPath(blade, linePaint)
            canvas.rotate(30f)
        }
        canvas.restore()

        val outerShader = outerSweep.get(cx, cy, bhoochakramColors, (chakraAngle * 1.8f) % 360f)
        ringPaint.shader = outerShader
        ringPaint.strokeWidth = outer * 0.15f
        ringPaint.alpha = alphaOf(175f * alphaFactor)
        canvas.drawCircle(cx, cy, outer, ringPaint)
        ringPaint.strokeWidth = outer * 0.045f
        ringPaint.alpha = alphaOf(255f * alphaFactor)
        canvas.drawCircle(cx, cy, outer, ringPaint)

        val inner = outer * 0.72f
        ringPaint.shader = innerSweep.get(cx, cy, bhoochakramColors, (-chakraAngle * 2.2f) % 360f)
        ringPaint.strokeWidth = outer * 0.035f
        ringPaint.alpha = alphaOf(235f * alphaFactor)
        arc.set(cx - inner, cy - inner, cx + inner, cy + inner)
        for (i in 0 until 6) {
            canvas.drawArc(arc, i * 60f - chakraAngle, 38f, false, ringPaint)
        }

        val core = outer * 0.62f
        corePaint.color = Color.rgb(8, 12, 22)
        corePaint.alpha = alphaOf(232f * alphaFactor)
        canvas.drawCircle(cx, cy, core, corePaint)
        ringPaint.shader = outerShader
        ringPaint.strokeWidth = outer * 0.018f
        ringPaint.alpha = alphaOf(220f * alphaFactor)
        canvas.drawCircle(cx, cy, core, ringPaint)

        if (batteryPercent != lastPercent) {
            lastPercent = batteryPercent
            percentText = "$batteryPercent%"
        }
        percentPaint.textSize = outer * 0.34f
        percentPaint.color = Color.WHITE
        percentPaint.alpha = alphaOf(255f * alphaFactor)
        canvas.drawText(percentText, cx, cy + outer * 0.04f, percentPaint)

        labelPaint.textSize = outer * 0.11f
        val measured = labelPaint.measureText(labelText)
        val available = core * 1.7f
        if (measured > available) {
            labelPaint.textSize *= available / measured
        }
        labelPaint.color = Color.rgb(0, 245, 212)
        labelPaint.alpha = alphaOf(250f * alphaFactor)
        canvas.drawText(labelText, cx, cy + outer * 0.25f, labelPaint)
    }
}

// =================================================================================================
// Media info and album art colours
// =================================================================================================

object MediaState {
    @Volatile var title: String = ""
    @Volatile var artist: String = ""
    @Volatile var artColors: IntArray? = null

    fun clear() {
        title = ""
        artist = ""
        artColors = null
    }

    fun update(metadata: MediaMetadata?) {
        if (metadata == null) {
            clear()
            return
        }
        title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        artColors = try {
            val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            art?.let { extractColors(it) }
        } catch (_: Exception) {
            null
        }
    }

    /** Groups saturated pixels into 12 hue buckets and keeps the strongest ones. */
    private fun extractColors(source: Bitmap): IntArray? {
        val readable = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            source
        }
        val small = Bitmap.createScaledBitmap(readable, 32, 32, true)
        val weight = FloatArray(12)
        val hueSum = FloatArray(12)
        val satSum = FloatArray(12)
        val hsv = FloatArray(3)

        for (y in 0 until small.height) {
            for (x in 0 until small.width) {
                Color.colorToHSV(small.getPixel(x, y), hsv)
                if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue
                val bucket = (hsv[0] / 30f).toInt().coerceIn(0, 11)
                val w = hsv[1] * hsv[2]
                weight[bucket] += w
                hueSum[bucket] += hsv[0] * w
                satSum[bucket] += hsv[1] * w
            }
        }

        val picked = (0 until 12)
            .filter { weight[it] > 4f }
            .sortedByDescending { weight[it] }
            .take(3)
        if (picked.isEmpty()) return null

        val colors = picked.map {
            Color.HSVToColor(
                floatArrayOf(
                    hueSum[it] / weight[it],
                    (satSum[it] / weight[it]).coerceAtLeast(0.65f),
                    1f
                )
            )
        }.toMutableList()
        if (colors.size == 1) {
            val base = FloatArray(3)
            Color.colorToHSV(colors[0], base)
            base[0] = (base[0] + 40f) % 360f
            colors.add(Color.HSVToColor(base))
        }
        colors.add(colors[0])
        return colors.toIntArray()
    }
}

// =================================================================================================
// Notification listener
// =================================================================================================

class EdgeNotificationListenerService : NotificationListenerService() {

    private val lastAlert = HashMap<String, Long>()
    private val handler = Handler(Looper.getMainLooper())
    private var sessionManager: MediaSessionManager? = null
    private var controller: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            MediaState.update(metadata)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            refreshSessions()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            selectController(controllers)
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        EdgeConfig.load(this)
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            manager.addOnActiveSessionsChangedListener(
                sessionsListener,
                ComponentName(this, EdgeNotificationListenerService::class.java),
                handler
            )
            sessionManager = manager
            refreshSessions()
        } catch (_: Exception) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        stopMediaTracking()
        try {
            requestRebind(ComponentName(this, EdgeNotificationListenerService::class.java))
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        stopMediaTracking()
        super.onDestroy()
    }

    private fun refreshSessions() {
        try {
            selectController(
                sessionManager?.getActiveSessions(
                    ComponentName(this, EdgeNotificationListenerService::class.java)
                )
            )
        } catch (_: Exception) {
        }
    }

    private fun selectController(controllers: List<MediaController>?) {
        val next = controllers?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers?.firstOrNull()

        if (next?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(controllerCallback)
            controller = next
            next?.registerCallback(controllerCallback, handler)
            MediaState.update(next?.metadata)
        }
    }

    private fun stopMediaTracking() {
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
            controller?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
        }
        sessionManager = null
        controller = null
        MediaState.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (!EdgeConfig.notifFlashEnabled || EdgeConfig.isQuietNow()) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Ringing calls are marked ongoing, so they are let through.
        val incomingCall = notification.category == Notification.CATEGORY_CALL &&
            notification.fullScreenIntent != null
        if (sbn.isOngoing && !incomingCall) return

        val now = SystemClock.elapsedRealtime()
        val previous = lastAlert[pkg]
        if (previous != null && now - previous < 1500L) return
        lastAlert[pkg] = now

        EdgeOverlayService.triggerNotificationFlash(pkg, appLabel(pkg), briefTitle(notification))
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        "Notification"
    }

    private fun briefTitle(notification: Notification): String {
        val fallback = "New alert"
        val locked = (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        if (locked || notification.visibility == Notification.VISIBILITY_SECRET) return fallback
        val title = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        if (title.isNullOrEmpty()) return fallback
        if (title.contains("sensitive", true) || title.contains("redacted", true)) return fallback
        return title.take(48)
    }
}

// =================================================================================================
// Helpers shared by the overlay and lock screen
// =================================================================================================

private fun displayRotation(context: Context): Int {
    val manager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    return manager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}

/** Writes the on-screen camera position into out[0] and out[1]. */
private fun mapCamera(rotation: Int, w: Float, h: Float, out: FloatArray) {
    val fraction = EdgeConfig.cameraXPct / 100f
    if (w > h && rotation == Surface.ROTATION_90) {
        out[0] = EdgeConfig.cameraY
        out[1] = h * (1f - fraction)
    } else if (w > h && rotation == Surface.ROTATION_270) {
        out[0] = w - EdgeConfig.cameraY
        out[1] = h * fraction
    } else {
        out[0] = w * fraction
        out[1] = EdgeConfig.cameraY
    }
}

// =================================================================================================
// Full-screen charging lock screen
// =================================================================================================

class ChargingLockActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PREVIEW = "preview"
    }

    private var batteryPct = 85
    private var isPreview = false

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> finish()
                Intent.ACTION_POWER_DISCONNECTED -> if (!isPreview) finish()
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
        isPreview = intent?.getBooleanExtra(EXTRA_PREVIEW, false) == true
        if (!isPreview && EdgeConfig.isQuietNow()) {
            finish()
            return
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attributes = window.attributes
            attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attributes
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        setContentView(LockChakraView(this))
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
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(lockReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private inner class LockChakraView(context: Context) : View(context) {
        private val renderer = AuraRenderer()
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
        private val camera = FloatArray(2)
        private var edgeAngle = 0f
        private var chakraAngle = 0f
        private var phase = 0f
        private var lastSecond = 0L
        private var timeText = ""
        private var dateText = ""
        private val date = Date()
        private val timeFormat = SimpleDateFormat(
            if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm",
            Locale.getDefault()
        )
        private val dateFormat = SimpleDateFormat("EEE, dd MMM", Locale.getDefault())

        init {
            setBackgroundColor(Color.parseColor("#05070C"))
            setOnClickListener { finish() }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val short = min(w, h)
            phase += 0.14f
            edgeAngle = (edgeAngle + EdgeConfig.spinSpeed + 2.5f) % 360f
            chakraAngle = (chakraAngle + EdgeConfig.chakraSpeed) % 360f

            renderer.drawEdge(
                canvas, w, h, BhoochakramRenderer.bhoochakramColors, edgeAngle, phase,
                0.4f, 1f, 0, EdgeConfig.cornerRadius, EdgeConfig.strokeWidth + 4f,
                EdgeConfig.glowSpread, 1f
            )

            if (EdgeConfig.cameraRingEnabled) {
                mapCamera(displayRotation(context), w, h, camera)
                renderer.drawCameraRing(
                    canvas, camera[0], camera[1], EdgeConfig.cameraRadius + 4f,
                    BhoochakramRenderer.bhoochakramColors, edgeAngle, 0.4f, 1f, 1f
                )
            }

            val now = System.currentTimeMillis()
            if (now / 1000L != lastSecond) {
                lastSecond = now / 1000L
                date.time = now
                timeText = timeFormat.format(date)
                dateText = dateFormat.format(date)
            }
            clockPaint.textSize = short * 0.16f
            canvas.drawText(timeText, w / 2f, h * 0.20f, clockPaint)
            datePaint.textSize = short * 0.038f
            canvas.drawText(dateText, w / 2f, h * 0.20f + short * 0.08f, datePaint)

            BhoochakramRenderer.drawWheel(
                canvas = canvas,
                cx = w / 2f,
                cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                chakraAngle = chakraAngle,
                phase = phase,
                alphaFactor = 1f,
                batteryPercent = batteryPct,
                overrideRadius = min(EdgeConfig.chakraRadius, short * 0.3f)
            )

            hintPaint.textSize = short * 0.032f
            canvas.drawText("Tap anywhere or unlock to close", w / 2f, h * 0.93f, hintPaint)
            postInvalidateOnAnimation()
        }
    }
}

// =================================================================================================
// Boot receiver and Quick Settings tile
// =================================================================================================

private fun canStartOverlay(context: Context): Boolean =
    Settings.canDrawOverlays(context) &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }
        EdgeConfig.load(context)
        if (EdgeConfig.autoStartBoot && EdgeConfig.wasRunning && canStartOverlay(context)) {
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

class EdgeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        showState(EdgeOverlayService.isRunning)
    }

    override fun onClick() {
        super.onClick()
        EdgeConfig.load(this)
        if (EdgeOverlayService.isRunning) {
            EdgeConfig.wasRunning = false
            EdgeConfig.save(this)
            stopService(Intent(this, EdgeOverlayService::class.java))
            showState(false)
        } else if (canStartOverlay(this)) {
            try {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, EdgeOverlayService::class.java)
                )
                EdgeConfig.wasRunning = true
                EdgeConfig.save(this)
                showState(true)
            } catch (_: Exception) {
                openApp()
            }
        } else {
            openApp()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            } else {
                startActivityAndCollapse(intent)
            }
        } catch (_: Exception) {
        }
    }

    private fun showState(active: Boolean) {
        val tile = qsTile ?: return
        tile.label = "AuraEdge"
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}

// =================================================================================================
// Overlay service
// =================================================================================================

class EdgeOverlayService : Service() {

    companion object {
        @Volatile var isRunning: Boolean = false
        @Volatile private var flashUntil = 0L
        @Volatile private var flashPackage: String? = null
        @Volatile private var flashApp = ""
        @Volatile private var flashTitle = ""
        @Volatile private var flashIsPreview = false
        @Volatile private var sweepStart = 0L

        fun triggerNotificationFlash(pkg: String, appName: String, title: String) {
            flashIsPreview = false
            flashPackage = pkg
            flashApp = appName
            flashTitle = title
            flashUntil = SystemClock.elapsedRealtime() + EdgeConfig.notifDurationSec * 1000L
        }

        fun triggerNotificationFlashPreview() {
            flashIsPreview = true
            flashPackage = "com.whatsapp"
            flashApp = "WhatsApp"
            flashTitle = "New alert"
            flashUntil = SystemClock.elapsedRealtime() + 5000L
        }

        fun triggerWakeSweep() {
            sweepStart = SystemClock.elapsedRealtime()
        }
    }

    private var windowManager: WindowManager? = null
    private var edgeView: EdgeVisualizerView? = null
    private var visualizer: Visualizer? = null
    private var receiverRegistered = false

    private var screenOn = true
    private var charging = false
    private var batteryPercent = 85
    private var chargeBurstUntil = 0L
    private var lowBatteryUntil = 0L
    private var lastLowBatteryAlert = -180_000L

    private val bands = FloatArray(22)
    private var bassLevel = 0f
    private var lastSignalAt = 0L

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    setCapture(false)
                    edgeView?.visibility = View.GONE
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    setCapture(true)
                    edgeView?.visibility = View.VISIBLE
                    if (EdgeConfig.wakeSweepEnabled && !EdgeConfig.isQuietNow()) {
                        triggerWakeSweep()
                    }
                }
                Intent.ACTION_POWER_CONNECTED -> onPowerConnected()
                Intent.ACTION_POWER_DISCONNECTED -> {
                    charging = false
                    chargeBurstUntil = 0L
                }
                Intent.ACTION_BATTERY_CHANGED -> onBattery(intent)
            }
        }
    }

    private fun onPowerConnected() {
        charging = true
        if (!EdgeConfig.chargingSurgeEnabled || EdgeConfig.isQuietNow()) return
        chargeBurstUntil = SystemClock.elapsedRealtime() + 5000L

        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (keyguard.isKeyguardLocked) {
            try {
                startActivity(
                    Intent(this, ChargingLockActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    private fun onBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (scale <= 0 || level < 0) return
        batteryPercent = (level * 100 / scale).coerceIn(1, 100)

        val now = SystemClock.elapsedRealtime()
        if (!charging && batteryPercent < 15 && EdgeConfig.lowBatteryPulseEnabled &&
            now - lastLowBatteryAlert > 180_000L
        ) {
            lastLowBatteryAlert = now
            lowBatteryUntil = now + 3500L
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        EdgeConfig.load(this)

        if (!startInForeground() || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = EdgeVisualizerView(this)
        try {
            manager.addView(view, overlayParams())
        } catch (_: Exception) {
            stopSelf()
            return
        }
        windowManager = manager
        edgeView = view
        screenOn = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true

        setupVisualizer()
        setCapture(screenOn)
        isRunning = true
        requestTileSync()
    }

    private fun overlayParams(): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
        }
        // Android 12+ blocks touches passing through overlays that are too opaque.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val input = getSystemService(Context.INPUT_SERVICE) as InputManager
            params.alpha = input.maximumObscuringOpacityForTouch
        }
        return params
    }

    private fun startInForeground(): Boolean {
        return try {
            val channelId = "auraedge_service_channel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(
                        channelId,
                        "AuraEdge Edge Lighting",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
            val open = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(this, channelId)
                .setContentTitle("AuraEdge is active")
                .setContentText("Edge lighting is running")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(open)
                .setOngoing(true)
                .build()
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, 101, notification, type)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun setupVisualizer() {
        try {
            val capture = Visualizer(0)
            capture.enabled = false
            capture.captureSize = min(1024, Visualizer.getCaptureSizeRange()[1])
            capture.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        v: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                    }

                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft != null) analyse(fft, samplingRate)
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true
            )
            visualizer = capture
        } catch (_: Exception) {
            visualizer = null
        }
    }

    private fun setCapture(enabled: Boolean) {
        try {
            visualizer?.enabled = enabled
        } catch (_: Exception) {
        }
    }

    /** FFT layout: [DC, Nyquist, re1, im1, re2, im2, ...]. samplingRate is in milliHertz. */
    private fun analyse(fft: ByteArray, samplingRate: Int) {
        val bins = fft.size / 2
        if (bins < 4 || samplingRate <= 0) return
        val binHz = (samplingRate / 1000f) / fft.size
        val bassTop = (200f / binHz).toInt().coerceIn(1, bins - 1)

        var sum = 0f
        for (k in 1..bassTop) {
            sum += hypot(fft[2 * k].toFloat(), fft[2 * k + 1].toFloat())
        }
        val bass = sum / bassTop / 128f
        bassLevel = (bass * 1.6f * EdgeConfig.bassSensitivity).coerceIn(0f, 1.2f)

        var low = 1
        for (band in bands.indices) {
            val edge = (bins - 1).toFloat().pow((band + 1f) / bands.size).toInt()
            val high = edge.coerceIn(low, bins - 1)
            var peak = 0f
            for (k in low..high) {
                peak = max(peak, hypot(fft[2 * k].toFloat(), fft[2 * k + 1].toFloat()))
            }
            val value = (peak / 90f * EdgeConfig.bassSensitivity).coerceIn(0f, 1f)
            bands[band] = max(value, bands[band] * 0.78f)
            low = (high + 1).coerceAtMost(bins - 1)
        }
        if (sum > 0f) lastSignalAt = SystemClock.elapsedRealtime()
    }

    private fun requestTileSync() {
        try {
            TileService.requestListeningState(this, ComponentName(this, EdgeTileService::class.java))
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        isRunning = false
        requestTileSync()
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Exception) {
        }
        visualizer = null
        if (receiverRegistered) {
            try {
                unregisterReceiver(systemReceiver)
            } catch (_: Exception) {
            }
        }
        try {
            edgeView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        edgeView = null
        super.onDestroy()
    }

    private inner class EdgeVisualizerView(context: Context) : View(context) {
        private val renderer = AuraRenderer()
        private val audioManager =
            context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        private val keyguard =
            context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        private val lowBatteryColors = intArrayOf(
            Color.parseColor("#FF1744"),
            Color.parseColor("#FF5252"),
            Color.parseColor("#D50000"),
            Color.parseColor("#FF1744")
        )

        private val camera = FloatArray(2)
        private var angle = 0f
        private var wheelAngle = 0f
        private var phase = 0f
        private var level = 0f
        private var edgeAlpha = 0f
        private var wheelAlpha = 0f
        private var pillProgress = 0f
        private var pillTitle = ""
        private var pillSubtitle = ""
        private var pillIsMusic = true

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!screenOn) return

            val w = width.toFloat()
            val h = height.toFloat()
            val landscape = w > h
            val now = SystemClock.elapsedRealtime()
            val quiet = EdgeConfig.isQuietNow()

            val flashing = now < flashUntil && (flashIsPreview || (!quiet && EdgeConfig.notifFlashEnabled))
            val sweepElapsed = now - sweepStart
            val sweeping = sweepStart > 0L && sweepElapsed in 0L..2000L
            val chargeGlow = EdgeConfig.chargingSurgeEnabled && !quiet &&
                (charging || now < chargeBurstUntil)
            val lowBattery = !chargeGlow && !flashing && !quiet && now < lowBatteryUntil
            val music = audioManager.isMusicActive

            val showWheel = EdgeConfig.chargingSurgeEnabled && !quiet && (
                now < chargeBurstUntil ||
                    (charging && (!EdgeConfig.chakraLockScreenOnly || keyguard.isKeyguardLocked))
                )
            wheelAlpha += ((if (showWheel) 1f else 0f) - wheelAlpha) * 0.14f

            val hidden = landscape && EdgeConfig.landscapeAutoHide
            val active = music || flashing || chargeGlow || lowBattery || sweeping
            val wantsEdge = !hidden && (active || !EdgeConfig.autoHidePaused)
            edgeAlpha += ((if (wantsEdge) 1f else 0f) - edgeAlpha) * 0.14f

            val wantsPill = EdgeConfig.cameraPillEnabled && !landscape && (flashing || music)
            if (wantsPill) {
                pillIsMusic = !flashing
                if (flashing) {
                    pillTitle = flashApp
                    pillSubtitle = flashTitle
                } else {
                    pillTitle = MediaState.title.ifEmpty { "Now playing" }
                    pillSubtitle = MediaState.artist.ifEmpty { "Music" }
                }
            }
            pillProgress += ((if (wantsPill) 1f else 0f) - pillProgress) * 0.16f

            if (edgeAlpha < 0.01f && wheelAlpha < 0.01f) {
                pillProgress = 0f
                postInvalidateDelayed(120L)
                return
            }

            phase += 0.14f
            val signal = music && now - lastSignalAt < 800L
            val target = when {
                flashing -> 0.65f + 0.3f * sin(phase * 1.8f)
                chargeGlow || lowBattery -> 0.55f + 0.3f * sin(phase * 1.3f)
                signal -> bassLevel
                music -> 0.4f + 0.35f * abs(sin(phase))
                else -> 0.08f
            }
            level += (target - level) * 0.35f
            renderer.spectrum = if (signal) bands else null

            val art = MediaState.artColors
            val colors = when {
                flashing -> if (EdgeConfig.appMatchedColors) {
                    EdgeConfig.appPaletteForPackage(flashPackage) ?: EdgeConfig.currentColors()
                } else {
                    EdgeConfig.currentColors()
                }
                chargeGlow -> BhoochakramRenderer.bhoochakramColors
                lowBattery -> lowBatteryColors
                music && EdgeConfig.albumArtColors && art != null -> art
                else -> EdgeConfig.currentColors()
            }

            angle = (angle + EdgeConfig.spinSpeed + level * 3.5f) % 360f
            wheelAngle = (wheelAngle + EdgeConfig.chakraSpeed) % 360f
            mapCamera(displayRotation(context), w, h, camera)

            if (edgeAlpha >= 0.01f) {
                renderer.drawEdge(
                    canvas, w, h, colors, angle, phase, level, edgeAlpha,
                    EdgeConfig.animStyle, EdgeConfig.cornerRadius, EdgeConfig.strokeWidth,
                    EdgeConfig.glowSpread, 1f
                )
                if (pillProgress >= 0.05f && !landscape) {
                    renderer.drawPill(
                        canvas, camera[0], camera[1], EdgeConfig.cameraRadius, pillProgress,
                        colors, pillTitle, pillSubtitle, pillIsMusic, phase, level,
                        edgeAlpha, w, 1f
                    )
                } else if (EdgeConfig.cameraRingEnabled) {
                    renderer.drawCameraRing(
                        canvas, camera[0], camera[1], EdgeConfig.cameraRadius, colors,
                        angle, level, edgeAlpha, 1f
                    )
                }
                if (sweeping) {
                    renderer.drawWakeSweep(
                        canvas, w, h, colors, sweepElapsed / 2000f, camera[0], camera[1],
                        EdgeConfig.cameraRadius, EdgeConfig.cornerRadius,
                        EdgeConfig.strokeWidth, 1f
                    )
                }
            }

            if (wheelAlpha >= 0.01f) {
                BhoochakramRenderer.drawWheel(
                    canvas = canvas,
                    cx = w / 2f,
                    cy = h * (EdgeConfig.chakraVerticalPct / 100f),
                    chakraAngle = wheelAngle,
                    phase = phase,
                    alphaFactor = wheelAlpha,
                    batteryPercent = batteryPercent,
                    overrideRadius = min(EdgeConfig.chakraRadius, min(w, h) * 0.3f)
                )
            }

            // Run at full rate only while something is reacting; otherwise about 30 fps.
            if (active || wheelAlpha >= 0.01f) {
                postInvalidateOnAnimation()
            } else {
                postInvalidateDelayed(33L)
            }
        }
    }
}
