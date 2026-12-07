package com.example.app.engine
import android.content.Context
import android.graphics.*
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

object ScreenOverlayManager {
    private var overlayView: View? = null
    private var appCtx: Context? = null

    fun init(context: Context) { appCtx = context.applicationContext }

    fun canDrawOverlays(context: Context? = appCtx): Boolean =
        context != null && Settings.canDrawOverlays(context)

    private fun computeOverlayArgb(p: CalibrationParams): Int {
        if (p.isIdentity()) return Color.TRANSPARENT
        val t = p.kelvin.coerceIn(3500, 9000) / 100.0
        val kr = if (t <= 66.0) 1f else ((329.698727 * (t - 60.0).pow(-0.133205)) / 255.0).toFloat().coerceIn(0f, 1f)
        val kg = if (t <= 66.0) ((99.470803 * ln(t) - 161.119568) / 255.0).toFloat().coerceIn(0f, 1f)
                 else ((288.122170 * (t - 60.0).pow(-0.075515)) / 255.0).toFloat().coerceIn(0f, 1f)
        val kb = when {
            t >= 66.0 -> 1f
            t <= 19.0 -> 0f
            else -> ((138.517731 * ln(t - 10.0) - 305.044793) / 255.0).toFloat().coerceIn(0f, 1f)
        }
        val tr = 1f + (p.tint * 0.25f)
        val tg = 1f - (abs(p.tint) * 0.15f)
        val tb = 1f + (p.tint * 0.25f)

        val rGain = (p.red * kr * tr).coerceIn(0.2f, 1.8f)
        val gGain = (p.green * kg * tg).coerceIn(0.2f, 1.8f)
        val bGain = (p.blue * kb * tb).coerceIn(0.2f, 1.8f)

        val dimAlpha = ((1f - p.extraDim.coerceIn(0.35f, 1f)) * 0.72f).coerceIn(0f, 0.65f)
        val liftAlpha = (p.blackLift.coerceIn(0f, 0.12f) * 1.4f).coerceIn(0f, 0.22f)
        val wpBoost = ((p.whitePoint - 1f).coerceAtLeast(0f) * 0.28f).coerceIn(0f, 0.18f)
        val gammaShift = ((p.gamma - 1f) * 0.14f).coerceIn(-0.12f, 0.12f)

        val colorDelta = maxOf(abs(rGain - 1f), abs(gGain - 1f), abs(bGain - 1f))
        val tintAlpha = (colorDelta * 0.34f).coerceIn(0f, 0.38f)

        val totalAlpha = (dimAlpha + liftAlpha + wpBoost + tintAlpha + abs(gammaShift)).coerceIn(0f, 0.68f)
        if (totalAlpha <= 0.008f) return Color.TRANSPARENT

        var r = ((rGain - 0.5f).coerceIn(0f, 1f) * 255f)
        var g = ((gGain - 0.5f).coerceIn(0f, 1f) * 255f)
        var b = ((bGain - 0.5f).coerceIn(0f, 1f) * 255f)

        if (p.extraDim < 0.98f) {
            val darkFactor = p.extraDim.coerceIn(0.2f, 1f)
            r *= darkFactor; g *= darkFactor; b *= darkFactor
        }
        if (p.blackLift > 0.005f || wpBoost > 0.005f || gammaShift > 0.005f) {
            val liftAdd = (p.blackLift * 420f) + (wpBoost * 500f) + (gammaShift * 260f)
            r = (r + liftAdd).coerceIn(0f, 255f)
            g = (g + liftAdd).coerceIn(0f, 255f)
            b = (b + liftAdd).coerceIn(0f, 255f)
        }
        return Color.argb((totalAlpha * 255f).toInt().coerceIn(0, 175), r.toInt(), g.toInt(), b.toInt())
    }

    fun applyOverlay(p: CalibrationParams): Boolean {
        val ctx = appCtx ?: return false
        if (!canDrawOverlays(ctx)) return false
        val argb = computeOverlayArgb(p)
        if (argb == Color.TRANSPARENT) {
            removeOverlay()
            return true
        }
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = overlayView ?: View(ctx).also { v ->
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
            val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                flags,
                PixelFormat.TRANSLUCENT
            )
            try {
                wm.addView(v, lp)
                overlayView = v
            } catch (_: Throwable) {
                return false
            }
        }
        view.setBackgroundColor(argb)
        return true
    }

    fun removeOverlay() {
        val ctx = appCtx ?: return
        val v = overlayView ?: return
        try {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeViewImmediate(v)
        } catch (_: Throwable) {}
        overlayView = null
    }
}
