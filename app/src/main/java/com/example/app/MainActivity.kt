package com.example.app
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.example.app.data.CalibrationDataStore
import com.example.app.engine.CalibrationParams
import com.example.app.service.BootReceiver
import com.example.app.shell.PrivilegedShellExecutor
import com.example.app.ui.*
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private lateinit var store: CalibrationDataStore
    private val liveParamsFlow = MutableStateFlow(CalibrationParams())
    private val screenReceiver = BootReceiver()
    private val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, res ->
        if (res == PackageManager.PERMISSION_GRANTED) {
            PrivilegedShellExecutor.refreshPrivilegeStatus()
            PrivilegedShellExecutor.openRealtimeSession()
        }
    }
    @OptIn(FlowPreview::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = CalibrationDataStore(applicationContext)
        Shizuku.addRequestPermissionResultListener(shizukuListener)
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(screenReceiver, filter)

        lifecycleScope.launch {
            val initial = store.activeParams.first()
            store.ensureBaselineSaved(initial)
            liveParamsFlow.value = initial
            PrivilegedShellExecutor.applyCalibration(initial, store.exclusiveMode.first())
            liveParamsFlow.drop(1).distinctUntilChanged().sample(90L).collectLatest { p ->
                PrivilegedShellExecutor.applyCalibration(p, store.exclusiveMode.first())
                store.saveActiveParams(p)
            }
        }
        setContent {
            val pureAmoled by store.pureAmoledTheme.collectAsState(initial = true)
            val currentParams by liveParamsFlow.collectAsState()
            RgbPlusTheme(pureAmoled = pureAmoled) {
                MainScreen(
                    params = currentParams,
                    onParamsChange = { liveParamsFlow.value = it },
                    onCompareHold = { holding ->
                        lifecycleScope.launch {
                            if (holding) PrivilegedShellExecutor.resetCalibration()
                            else PrivilegedShellExecutor.applyCalibration(liveParamsFlow.value, store.exclusiveMode.first())
                        }
                    },
                    store = store
                )
            }
        }
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            liveParamsFlow.value = CalibrationParams()
            lifecycleScope.launch { PrivilegedShellExecutor.resetCalibration(); store.saveActiveParams(CalibrationParams()) }
            Toast.makeText(this, "RgbPlus: Emergencia - Pantalla restaurada", Toast.LENGTH_SHORT).show()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
    override fun onResume() { super.onResume(); PrivilegedShellExecutor.openRealtimeSession() }
    override fun onPause() { super.onPause(); PrivilegedShellExecutor.closeRealtimeSession() }
    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        try { unregisterReceiver(screenReceiver) } catch (_: Throwable) {}
    }
}
