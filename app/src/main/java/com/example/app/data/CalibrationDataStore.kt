package com.example.app.data
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.app.engine.CalibrationParams
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject

val Context.rgbDataStore by preferencesDataStore(name = "rgbplus_prefs")

class CalibrationDataStore(private val context: Context) {
    private object Keys {
        val ACTIVE_JSON = stringPreferencesKey("active_params_json")
        val BASELINE_JSON = stringPreferencesKey("baseline_params_json")
        val CUSTOM_PRESETS = stringPreferencesKey("custom_presets_json")
        val APP_PROFILES = stringPreferencesKey("app_profiles_json")
        val EXCLUSIVE_MODE = booleanPreferencesKey("exclusive_mode")
        val REAPPLY_SCREEN_BOOT = booleanPreferencesKey("reapply_screen_boot")
        val PER_APP_ENABLED = booleanPreferencesKey("per_app_enabled")
        val PURE_AMOLED_THEME = booleanPreferencesKey("pure_amoled_theme")
        val TILE_ACTIVE = booleanPreferencesKey("tile_active")
    }
    val activeParams: Flow<CalibrationParams> = context.rgbDataStore.data.map { parseParams(it[Keys.ACTIVE_JSON]) }
    val baselineParams: Flow<CalibrationParams> = context.rgbDataStore.data.map { parseParams(it[Keys.BASELINE_JSON] ?: it[Keys.ACTIVE_JSON]) }
    val customPresets: Flow<List<ColorPreset>> = context.rgbDataStore.data.map { parsePresets(it[Keys.CUSTOM_PRESETS]) }
    val appAssignments: Flow<Map<String, String>> = context.rgbDataStore.data.map { parseMap(it[Keys.APP_PROFILES]) }
    val exclusiveMode: Flow<Boolean> = context.rgbDataStore.data.map { it[Keys.EXCLUSIVE_MODE] ?: false }
    val reapplyOnScreenBoot: Flow<Boolean> = context.rgbDataStore.data.map { it[Keys.REAPPLY_SCREEN_BOOT] ?: false }
    val perAppEnabled: Flow<Boolean> = context.rgbDataStore.data.map { it[Keys.PER_APP_ENABLED] ?: false }
    val pureAmoledTheme: Flow<Boolean> = context.rgbDataStore.data.map { it[Keys.PURE_AMOLED_THEME] ?: true }
    val tileActive: Flow<Boolean> = context.rgbDataStore.data.map { it[Keys.TILE_ACTIVE] ?: true }
    suspend fun saveActiveParams(p: CalibrationParams) { context.rgbDataStore.edit { it[Keys.ACTIVE_JSON] = paramsToJson(p).toString() } }
    suspend fun ensureBaselineSaved(p: CalibrationParams) {
        context.rgbDataStore.edit { prefs ->
            if (prefs[Keys.BASELINE_JSON] == null) prefs[Keys.BASELINE_JSON] = paramsToJson(p).toString()
        }
    }
    suspend fun saveBaselineParams(p: CalibrationParams) {
        context.rgbDataStore.edit { it[Keys.BASELINE_JSON] = paramsToJson(p).toString() }
    }
    suspend fun setFlag(keyName: String, value: Boolean) { context.rgbDataStore.edit { it[booleanPreferencesKey(keyName)] = value } }
    suspend fun addCustomPreset(name: String, p: CalibrationParams) {
        context.rgbDataStore.edit { prefs ->
            val list = parsePresets(prefs[Keys.CUSTOM_PRESETS]).toMutableList()
            list.add(ColorPreset("custom_${System.currentTimeMillis()}", name, p, true))
            prefs[Keys.CUSTOM_PRESETS] = presetsToJson(list).toString()
        }
    }
    suspend fun assignAppPreset(pkg: String, presetId: String?) {
        context.rgbDataStore.edit { prefs ->
            val map = parseMap(prefs[Keys.APP_PROFILES]).toMutableMap()
            if (presetId == null) map.remove(pkg) else map[pkg] = presetId
            prefs[Keys.APP_PROFILES] = JSONObject(map as Map<*, *>).toString()
        }
    }
    suspend fun exportAllJson(): String {
        val prefs = context.rgbDataStore.data.first()
        return JSONObject().apply {
            put("active", parseParams(prefs[Keys.ACTIVE_JSON]).let(::paramsToJson))
            put("customPresets", presetsToJson(parsePresets(prefs[Keys.CUSTOM_PRESETS])))
            put("appAssignments", JSONObject(parseMap(prefs[Keys.APP_PROFILES]) as Map<*, *>))
        }.toString(2)
    }
    suspend fun importAllJson(raw: String): Boolean = try {
        val root = JSONObject(raw)
        context.rgbDataStore.edit { prefs ->
            root.optJSONObject("active")?.let { prefs[Keys.ACTIVE_JSON] = it.toString() }
            root.optJSONArray("customPresets")?.let { prefs[Keys.CUSTOM_PRESETS] = it.toString() }
            root.optJSONObject("appAssignments")?.let { prefs[Keys.APP_PROFILES] = it.toString() }
        }; true
    } catch (_: Throwable) { false }
    fun getReferencePhotoFile() = java.io.File(context.filesDir, "reference_photo.jpg")
    private fun paramsToJson(p: CalibrationParams) = JSONObject().apply {
        put("r", p.red); put("g", p.green); put("b", p.blue); put("sat", p.saturation)
        put("cont", p.contrast); put("k", p.kelvin); put("lift", p.blackLift); put("dim", p.extraDim)
        put("wp", p.whitePoint); put("gam", p.gamma); put("tint", p.tint); put("sharp", p.sharpness)
    }
    private fun parseParams(raw: String?): CalibrationParams = try {
        val o = JSONObject(raw ?: "{}")
        CalibrationParams(o.optDouble("r", 1.0).toFloat(), o.optDouble("g", 1.0).toFloat(), o.optDouble("b", 1.0).toFloat(),
            o.optDouble("sat", 1.0).toFloat(), o.optDouble("cont", 1.0).toFloat(), o.optInt("k", 6500),
            o.optDouble("lift", 0.0).toFloat(), o.optDouble("dim", 1.0).toFloat(),
            o.optDouble("wp", 1.0).toFloat(), o.optDouble("gam", 1.0).toFloat(),
            o.optDouble("tint", 0.0).toFloat(), o.optDouble("sharp", 0.0).toFloat())
    } catch (_: Throwable) { CalibrationParams() }
    private fun presetsToJson(list: List<ColorPreset>) = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("params", paramsToJson(it.params)) }) }
    }
    private fun parsePresets(raw: String?): List<ColorPreset> = try {
        val arr = JSONArray(raw ?: "[]")
        (0 until arr.length()).map { i -> val o = arr.getJSONObject(i); ColorPreset(o.getString("id"), o.getString("name"), parseParams(o.getJSONObject("params").toString()), true) }
    } catch (_: Throwable) { emptyList() }
    private fun parseMap(raw: String?): Map<String, String> = try {
        val o = JSONObject(raw ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    } catch (_: Throwable) { emptyMap() }
}
