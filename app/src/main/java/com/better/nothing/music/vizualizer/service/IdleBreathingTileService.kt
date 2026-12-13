package com.better.nothing.music.vizualizer.service

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.model.DeviceProfile

class IdleBreathingTileService : TileService() {
    private val mHandler = Handler(Looper.getMainLooper())
    private var mUnavailableRunnable: Runnable? = null

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onStopListening() {
        mHandler.removeCallbacksAndMessages(null)
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (isCaptureRunning()) {
            refresh()
            return
        }

        if (IdleBreathingService.isActive()) {
            IdleBreathingService.requestStop(this)
            refresh(false)
        } else {
            val startIntent = Intent(this, IdleBreathingService::class.java).apply {
                putExtra(IdleBreathingService.EXTRA_START_SOURCE, "idle_breathing_started_qs_tile")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(startIntent)
            } else {
                startService(startIntent)
            }
            refresh(true)
        }
    }

    private fun refresh() {
        val captureRunning = isCaptureRunning()
        val glyphAvailable = DeviceProfile.detectDevice() != DeviceProfile.DEVICE_UNKNOWN &&
                getSharedPreferences("viz_prefs", MODE_PRIVATE).getInt("max_brightness", 4095) > 0
        val active = IdleBreathingService.isActive() && !captureRunning
        refresh(active, captureRunning, glyphAvailable)
    }

    private fun refresh(active: Boolean) {
        val captureRunning = isCaptureRunning()
        val glyphAvailable = DeviceProfile.detectDevice() != DeviceProfile.DEVICE_UNKNOWN &&
                getSharedPreferences("viz_prefs", MODE_PRIVATE).getInt("max_brightness", 4095) > 0
        refresh(active, captureRunning, glyphAvailable)
    }

    private fun refresh(active: Boolean, captureRunning: Boolean, glyphAvailable: Boolean) {
        val tile = qsTile ?: return

        mHandler.removeCallbacksAndMessages(null)

        val activeState = active && !captureRunning && glyphAvailable
        if (!glyphAvailable) {
            tile.state = Tile.STATE_UNAVAILABLE
        } else if (captureRunning) {
            tile.state = Tile.STATE_INACTIVE
            mUnavailableRunnable = Runnable {
                val currentTile = qsTile
                if (currentTile != null && isCaptureRunning()) {
                    currentTile.state = Tile.STATE_UNAVAILABLE
                    currentTile.updateTile()
                }
            }
            mHandler.postDelayed(mUnavailableRunnable!!, 2000L)
        } else if (activeState) {
            tile.state = Tile.STATE_ACTIVE
        } else {
            tile.state = Tile.STATE_INACTIVE
        }

        tile.label = getString(R.string.idle_breathing_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (activeState) getString(R.string.tile_running) else getString(R.string.tile_subtitle_default)
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_tile_idle)
        tile.updateTile()
    }

    private fun isCaptureRunning(): Boolean {
        return AudioCaptureService.isRunning() ||
                getSharedPreferences("viz_prefs", MODE_PRIVATE).getBoolean("should_be_running", false)
    }
}
