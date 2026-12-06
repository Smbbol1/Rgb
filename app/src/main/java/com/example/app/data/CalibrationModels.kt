package com.example.app.data
import com.example.app.engine.CalibrationParams
import org.json.JSONArray
import org.json.JSONObject

data class ColorPreset(val id: String, val name: String, val params: CalibrationParams, val isCustom: Boolean = false)

object BuiltInPresets {
    val ALL = listOf(
        ColorPreset("estandar", "Estándar (Nativo)", CalibrationParams(1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 6500, 0.00f, 1.00f)),
        ColorPreset("rojo_vivo", "Rojo Vivo / DCI-P3", CalibrationParams(1.16f, 0.95f, 0.93f, 1.22f, 1.06f, 6500, 0.01f, 1.00f)),
        ColorPreset("ultra_nitidez", "Ultra Nitidez (Acutancia)", CalibrationParams(1.03f, 1.02f, 1.04f, 1.10f, 1.16f, 6600, 0.02f, 1.00f)),
        ColorPreset("cine_amoled", "Cine AMOLED", CalibrationParams(1.12f, 0.98f, 0.94f, 1.28f, 1.12f, 6400, 0.02f, 1.00f)),
        ColorPreset("gaming", "Gaming / Competitivo", CalibrationParams(1.08f, 1.05f, 1.05f, 1.35f, 1.14f, 6700, 0.03f, 1.00f)),
        ColorPreset("lectura", "Lectura / Descanso", CalibrationParams(1.05f, 0.94f, 0.80f, 0.90f, 1.02f, 5000, 0.00f, 0.85f))
    )
    fun findById(id: String): ColorPreset? = ALL.find { it.id == id }
}
