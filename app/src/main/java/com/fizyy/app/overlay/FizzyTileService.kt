package com.fizyy.app.overlay

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.provider.Settings

class FizzyTileService : TileService() {
    override fun onClick() {
        super.onClick()

        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivityAndCollapse(intent)
            return
        }

        val active = qsTile.state == Tile.STATE_ACTIVE
        val serviceIntent = Intent(this, OverlayService::class.java).apply {
            action = if (active) OverlayService.ACTION_HIDE else OverlayService.ACTION_SHOW
        }

        if (android.os.Build.VERSION.SDK_INT >= 26) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        qsTile.state = if (active) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        qsTile.label = if (active) "FIZYY OFF" else "FIZYY ON"
        qsTile.updateTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile.label = "FIZYY Bubble"
        qsTile.state = Tile.STATE_INACTIVE
        qsTile.updateTile()
    }
}
