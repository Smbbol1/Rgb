package com.example.app.service
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.example.app.data.*
import com.example.app.shell.PrivilegedShellExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class PerAppAccessibilityService : AccessibilityService() {
    private var lastPkg: String? = null
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == lastPkg || pkg == packageName) return
        lastPkg = pkg
        CoroutineScope(Dispatchers.IO).launch {
            val store = CalibrationDataStore(applicationContext)
            if (!store.perAppEnabled.first()) return@launch
            val assignedId = store.appAssignments.first()[pkg]
            val target = if (assignedId != null) {
                (BuiltInPresets.ALL + store.customPresets.first()).find { it.id == assignedId }?.params ?: store.activeParams.first()
            } else store.activeParams.first()
            PrivilegedShellExecutor.applyCalibration(target, store.exclusiveMode.first())
        }
    }
    override fun onInterrupt() {}
}
