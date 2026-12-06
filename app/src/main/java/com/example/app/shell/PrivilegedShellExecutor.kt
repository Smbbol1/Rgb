package com.example.app.shell
import android.content.pm.PackageManager
import com.example.app.engine.*
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import rikka.shizuku.Shizuku
import java.io.*

enum class PrivilegeMode(val label: String) { ROOT("Root"), SHIZUKU("Shizuku"), NONE("Sin acceso") }

object PrivilegedShellExecutor {
    private val _privilegeMode = MutableStateFlow(PrivilegeMode.NONE)
    val privilegeMode: StateFlow<PrivilegeMode> = _privilegeMode
    private var proc: Process? = null
    private var writer: BufferedWriter? = null
    fun refreshPrivilegeStatus(): PrivilegeMode {
        val m = try {
            if (Shell.getShell().isRoot) PrivilegeMode.ROOT
            else if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) PrivilegeMode.SHIZUKU
            else PrivilegeMode.NONE
        } catch (_: Throwable) { PrivilegeMode.NONE }
        _privilegeMode.value = m; return m
    }
    fun requestShizukuPermissionIfAvailable(code: Int = 1001) = try {
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { Shizuku.requestPermission(code); false }
        else { refreshPrivilegeStatus() != PrivilegeMode.NONE }
    } catch (_: Throwable) { false }
    fun openRealtimeSession() {
        if (refreshPrivilegeStatus() == PrivilegeMode.SHIZUKU && proc == null) try {
            val md = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
            proc = md.invoke(null, arrayOf("sh"), null, null) as Process
            writer = BufferedWriter(OutputStreamWriter(proc!!.outputStream))
        } catch (_: Throwable) { closeRealtimeSession() }
    }
    fun closeRealtimeSession() {
        try { writer?.apply { write("exit\n"); flush(); close() } } catch (_: Throwable) {}
        writer = null; try { proc?.destroy() } catch (_: Throwable) {}; proc = null
    }
    suspend fun executeCommand(cmd: String): Boolean = withContext(Dispatchers.IO) {
        val m = if (_privilegeMode.value == PrivilegeMode.NONE) refreshPrivilegeStatus() else _privilegeMode.value
        when (m) {
            PrivilegeMode.ROOT -> try { Shell.cmd(cmd).exec().isSuccess } catch (_: Throwable) { false }
            PrivilegeMode.SHIZUKU -> try {
                writer?.let { it.write(cmd + "\n"); it.flush(); true } ?: run {
                    val md = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
                    (md.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process).waitFor() == 0
                }
            } catch (_: Throwable) { closeRealtimeSession(); false }
            PrivilegeMode.NONE -> false
        }
    }
    suspend fun applyCalibration(p: CalibrationParams, exclusive: Boolean = false): Boolean {
        if (exclusive) UniversalDeviceAdapter.buildExclusiveModeCommands().forEach { executeCommand(it) }
        return executeCommand(DisplayCalibrationEngine.buildApplyCommand(p))
    }
    suspend fun resetCalibration() = executeCommand(DisplayCalibrationEngine.buildResetCommand())
}
