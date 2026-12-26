package com.example.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.data.AppPreferences
import com.example.data.LogCategory

class WirelessDebugTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = AppPreferences.getInstance(this)
        val nextEnabled = !prefs.config.value.autoEnableOnData
        prefs.updateConfig { it.copy(autoEnableOnData = nextEnabled) }
        if (nextEnabled) {
            MonitorService.start(this)
            prefs.appendLog(
                LogCategory.SYSTEM,
                "Quick Tile: Auto ON",
                "Quick Settings tile se monitoring shuru ki gayi."
            )
        } else {
            MonitorService.stop(this)
            prefs.appendLog(
                LogCategory.SYSTEM,
                "Quick Tile: Auto OFF",
                "Quick Settings tile se monitoring band ki gayi."
            )
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val prefs = AppPreferences.getInstance(this)
        val active = prefs.config.value.autoEnableOnData
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "DataADB ON" else "DataADB OFF"
        tile.updateTile()
    }
}
