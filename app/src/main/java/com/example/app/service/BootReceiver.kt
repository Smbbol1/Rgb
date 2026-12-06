package com.example.app.service
import android.content.*
import com.example.app.data.CalibrationDataStore
import com.example.app.shell.PrivilegedShellExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_SCREEN_ON) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val store = CalibrationDataStore(context.applicationContext)
                    if (store.reapplyOnScreenBoot.first() && store.tileActive.first()) {
                        PrivilegedShellExecutor.applyCalibration(store.activeParams.first(), store.exclusiveMode.first())
                    }
                } finally { pending.finish() }
            }
        }
    }
}
