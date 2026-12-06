package com.example.app.service
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.app.data.CalibrationDataStore
import com.example.app.shell.PrivilegedShellExecutor
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class RgbTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        CoroutineScope(Dispatchers.Main).launch {
            val active = CalibrationDataStore(applicationContext).tileActive.first()
            qsTile?.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            qsTile?.updateTile()
        }
    }
    override fun onClick() {
        super.onClick()
        CoroutineScope(Dispatchers.IO).launch {
            val store = CalibrationDataStore(applicationContext)
            val next = !store.tileActive.first()
            store.setFlag("tile_active", next)
            if (next) {
                PrivilegedShellExecutor.applyCalibration(store.activeParams.first(), store.exclusiveMode.first())
            } else {
                PrivilegedShellExecutor.resetCalibration()
            }
            withContext(Dispatchers.Main) {
                qsTile?.state = if (next) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                qsTile?.updateTile()
            }
        }
    }
}
