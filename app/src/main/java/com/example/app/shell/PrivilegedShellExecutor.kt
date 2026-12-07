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
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError
    private var proc: Process? = null
    private var writer: BufferedWriter? = null

    fun clearError() { _lastError.value = null }
    fun reportError(tag: String, detail: String) { _lastError.value = "[$tag] $detail" }
    fun refreshPrivilegeStatus(): PrivilegeMode {
        val m = try {
            if (Shell.getShell().isRoot) PrivilegeMode.ROOT
            else if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) PrivilegeMode.SHIZUKU
            else PrivilegeMode.NONE
        } catch (t: Throwable) { reportError("PRIV", t.message ?: "Error verificando privilegios"); PrivilegeMode.NONE }
        _privilegeMode.value = m; return m
    }
    fun requestShizukuPermissionIfAvailable(code: Int = 1001) = try {
        if (!Shizuku.pingBinder()) { reportError("SHIZUKU", "Servicio Shizuku no está iniciado en segundo plano"); false }
        else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) { Shizuku.requestPermission(code); false }
        else { clearError(); refreshPrivilegeStatus() != PrivilegeMode.NONE }
    } catch (t: Throwable) { reportError("SHIZUKU", t.stackTraceToString()); false }
    fun openRealtimeSession() {
        if (refreshPrivilegeStatus() == PrivilegeMode.SHIZUKU && proc == null) try {
            val md = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
            proc = md.invoke(null, arrayOf("sh"), null, null) as Process
            writer = BufferedWriter(OutputStreamWriter(proc!!.outputStream))
            clearError()
        } catch (t: Throwable) { reportError("SESSION", t.stackTraceToString()); closeRealtimeSession() }
    }
    fun closeRealtimeSession() {
        try { writer?.apply { write("exit\n"); flush(); close() } } catch (_: Throwable) {}
        writer = null; try { proc?.destroy() } catch (_: Throwable) {}; proc = null
    }
    suspend fun executeCommand(cmd: String): Boolean = withContext(Dispatchers.IO) {
        val m = if (_privilegeMode.value == PrivilegeMode.NONE) refreshPrivilegeStatus() else _privilegeMode.value
        when (m) {
            PrivilegeMode.ROOT -> try {
                val res = Shell.cmd(cmd).exec()
                if (!res.isSuccess) reportError("ROOT_CMD", "Falló ($cmd): ${(res.err + res.out).joinToString(" ")}")
                res.isSuccess
            } catch (t: Throwable) { reportError("ROOT_EX", t.stackTraceToString()); false }
            PrivilegeMode.SHIZUKU -> try {
                writer?.let { it.write(cmd + "\n"); it.flush(); true } ?: run {
                    val md = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
                    val p = md.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
                    val errTxt = p.errorStream.bufferedReader().readText().trim()
                    val code = p.waitFor()
                    if (code != 0) reportError("SHIZUKU_CMD", "Exit $code ($cmd): $errTxt")
                    code == 0
                }
            } catch (t: Throwable) { reportError("SHIZUKU_EX", t.stackTraceToString()); closeRealtimeSession(); false }
            PrivilegeMode.NONE -> { reportError("NO_ACCESS", "Sin permisos Root ni Shizuku activos para ejecutar: $cmd"); false }
        }
    }
    suspend fun applyCalibration(p: CalibrationParams, exclusive: Boolean = false): Boolean {
        if (exclusive) UniversalDeviceAdapter.buildExclusiveModeCommands().forEach { executeCommand(it) }
        return executeCommand(DisplayCalibrationEngine.buildApplyCommand(p))
    }
    suspend fun resetCalibration() = executeCommand(DisplayCalibrationEngine.buildResetCommand())
}
