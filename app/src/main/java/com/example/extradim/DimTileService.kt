package com.example.extradim

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class DimTileService : TileService() {

    override fun onStartListening() = refresh()

    override fun onClick() {
        if (!DimController.isUsable(this)) {
            openApp()
            return
        }
        DimController.setActive(this, !DimController.isActive(this))
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        val usable = DimController.isUsable(this)
        val active = usable && DimController.isActive(this)
        t.label = getString(R.string.tile_label)
        t.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.subtitle = when {
            !usable -> "Set up needed"
            active -> "On"
            else -> "Off"
        }
        t.updateTile()
    }

    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(i)
        }
    }
}
