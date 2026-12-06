package com.example.app
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.app.data.*
import com.example.app.shell.PrivilegedShellExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class ShortcutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val presetId = intent?.getStringExtra("preset_id") ?: "estandar"
        val preset = BuiltInPresets.findById(presetId) ?: BuiltInPresets.ALL.first()
        CoroutineScope(Dispatchers.IO).launch {
            val store = CalibrationDataStore(applicationContext)
            store.saveActiveParams(preset.params)
            store.setFlag("tile_active", true)
            val ok = PrivilegedShellExecutor.applyCalibration(preset.params, store.exclusiveMode.first())
            withContext(Dispatchers.Main) {
                Toast.makeText(applicationContext, if (ok) "RgbPlus: ${preset.name}" else "RgbPlus: Sin Root/Shizuku", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}
