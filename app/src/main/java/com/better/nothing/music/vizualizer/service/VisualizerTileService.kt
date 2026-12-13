package com.better.nothing.music.vizualizer.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.TrampolineActivity

class VisualizerTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (AudioCaptureService.isRunning()) {
            val stopIntent = AudioCaptureService.createStopIntent(this)
            startService(stopIntent)
            refresh(false)
        } else {
            refresh(true) // Immediate UI feedback
            IdleBreathingService.requestStop(this)
            unlockAndRun {
                val i = Intent(this, TrampolineActivity::class.java).apply {
                    putExtra(AudioCaptureService.EXTRA_START_SOURCE, "viz_started_qs_tile")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                }
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    3,
                    i,
                    PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startActivityAndCollapse(pendingIntent)
                } else {
                    startActivityAndCollapse(i)
                }
            }
        }
    }

    private fun refresh() {
        refresh(AudioCaptureService.isRunning())
    }

    private fun refresh(on: Boolean) {
        val t = qsTile ?: return
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            t.subtitle = if (on) getString(R.string.tile_running) else getString(R.string.tile_subtitle_default)
        }
        t.icon = Icon.createWithResource(this, R.drawable.ic_qs_tile)
        t.updateTile()
    }
}
