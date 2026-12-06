package com.example.app.engine
import android.graphics.ColorMatrix
import android.os.Build
import java.util.Locale
import kotlin.math.*

data class CalibrationParams(
    val red: Float = 1f, val green: Float = 1f, val blue: Float = 1f,
    val saturation: Float = 1f, val contrast: Float = 1f,
    val kelvin: Int = 6500, val blackLift: Float = 0f, val extraDim: Float = 1f
) {
    fun isIdentity() = red == 1f && green == 1f && blue == 1f && saturation == 1f && contrast == 1f && kelvin == 6500 && blackLift == 0f && extraDim == 1f
    fun estimatedLuminance() = ((red * 0.299f + green * 0.587f + blue * 0.114f) * extraDim * contrast) + blackLift
}
object DisplayCalibrationEngine {
    private fun kelvinRgb(k: Int): Triple<Float, Float, Float> {
        fun raw(v: Int): Triple<Float, Float, Float> {
            val t = v.coerceIn(3500, 9000) / 100.0
            val r = if (t <= 66.0) 255.0 else (329.698727 * (t - 60.0).pow(-0.133205)).coerceIn(0.0, 255.0)
            val g = if (t <= 66.0) (99.470803 * ln(t) - 161.119568).coerceIn(0.0, 255.0) else (288.122170 * (t - 60.0).pow(-0.075515)).coerceIn(0.0, 255.0)
            val b = when { t >= 66.0 -> 255.0; t <= 19.0 -> 0.0; else -> (138.517731 * ln(t - 10.0) - 305.044793).coerceIn(0.0, 255.0) }
            return Triple(r.toFloat(), g.toFloat(), b.toFloat())
        }
        val (r, g, b) = raw(k); val (r6, g6, b6) = raw(6500)
        return Triple(r / r6, g / g6, b / b6)
    }
    fun buildColorMatrix(p: CalibrationParams): ColorMatrix {
        val dim = if (p.estimatedLuminance() < 0.35f) max(p.extraDim, 0.45f) else p.extraDim
        val (kr, kg, kb) = kelvinRgb(p.kelvin)
        val res = ColorMatrix().apply { postConcat(ColorMatrix().apply { setSaturation(p.saturation) }) }
        val c = p.contrast; val off = ((1f - c) / 2f) + p.blackLift
        res.postConcat(ColorMatrix(floatArrayOf(c*p.red*kr*dim,0f,0f,0f,off, 0f,c*p.green*kg*dim,0f,0f,off, 0f,0f,c*p.blue*kb*dim,0f,off, 0f,0f,0f,1f,0f)))
        return res
    }
    fun buildApplyCommand(p: CalibrationParams): String {
        if (p.isIdentity()) return buildResetCommand()
        val matrix = buildColorMatrix(p).array
        return if (Build.VERSION.SDK_INT >= 31) {
            val cols = floatArrayOf(matrix[0],matrix[5],matrix[10], matrix[1],matrix[6],matrix[11], matrix[2],matrix[7],matrix[12], matrix[4],matrix[9],matrix[14])
            "service call SurfaceFlinger 1015 i32 1 " + cols.joinToString(" ") { String.format(Locale.US, "f %.5f", it) }
        } else {
            val cols = floatArrayOf(matrix[0],matrix[5],matrix[10],matrix[15], matrix[1],matrix[6],matrix[11],matrix[16], matrix[2],matrix[7],matrix[12],matrix[17], matrix[4],matrix[9],matrix[14],matrix[19])
            "service call SurfaceFlinger 1015 " + cols.joinToString(" ") { String.format(Locale.US, "f %.5f", it) }
        }
    }
    fun buildResetCommand() = if (Build.VERSION.SDK_INT >= 31) "service call SurfaceFlinger 1015 i32 0"
        else "service call SurfaceFlinger 1015 " + floatArrayOf(1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f).joinToString(" ") { String.format(Locale.US, "f %.5f", it) }
}
