package com.example.app
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(screenReceiver, filter)
        }

        lifecycleScope.launch {
            val saved = store.activeParams.first()
            liveParamsFlow.value = saved
            liveParamsFlow.sample(40L).collectLatest { p ->
                val excl = store.exclusiveMode.first()
                PrivilegedShellExecutor.applyCalibration(p, excl)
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

    override fun onResume() {
        super.onResume()
        PrivilegedShellExecutor.openRealtimeSession()
    }

    override fun onPause() {
        super.onPause()
        PrivilegedShellExecutor.closeRealtimeSession()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        try { unregisterReceiver(screenReceiver) } catch (_: Throwable) {}
    }
}
