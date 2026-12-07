package com.example.app
import android.app.Application
import android.content.Intent
import com.topjohnwu.superuser.Shell

class AppController : Application() {
    override fun onCreate() {
        super.onCreate()
        com.example.app.engine.ScreenOverlayManager.init(this)
        Shell.enableVerboseLogging = BuildConfig.DEBUG
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val intent = Intent(this, CrashActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra("error", throwable.stackTraceToString())
            }
            startActivity(intent)
        }
    }
}
