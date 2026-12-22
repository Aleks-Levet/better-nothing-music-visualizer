package com.better.nothing.music.vizualizer.service

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.edit
import androidx.palette.graphics.Palette
import com.better.nothing.music.vizualizer.ui.MainActivity
import kotlin.math.abs

/** Keeps the album-art gradient current while notification-listener access is granted. */
class AlbumArtNotificationListenerService : NotificationListenerService() {
    private var requestId = 0

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshAlbumArt()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Media apps publish their artwork and metadata through their media notification.
        refreshAlbumArt()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        refreshAlbumArt()
    }

    private fun refreshAlbumArt() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val controller = manager?.getActiveSessions(ComponentName(this, javaClass))
            ?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: manager?.getActiveSessions(ComponentName(this, javaClass))?.firstOrNull()
        val artwork = controller?.metadata?.albumArt()
        val currentRequest = ++requestId

        if (artwork == null) {
            publishColors(fallbackColors(), hasArtwork = false)
            return
        }

        Palette.from(artwork).maximumColorCount(24).generate { palette ->
            if (currentRequest != requestId) return@generate
            publishColors(palette?.threeColors(fallbackColors()) ?: fallbackColors(), hasArtwork = palette != null)
        }
    }

    private fun MediaMetadata.albumArt(): Bitmap? =
        getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

    private fun Palette.threeColors(fallback: IntArray): IntArray {
        val candidates = buildList {
            vibrantSwatch?.rgb?.let(::add)
            lightVibrantSwatch?.rgb?.let(::add)
            darkVibrantSwatch?.rgb?.let(::add)
            mutedSwatch?.rgb?.let(::add)
            lightMutedSwatch?.rgb?.let(::add)
            darkMutedSwatch?.rgb?.let(::add)
            dominantSwatch?.rgb?.let(::add)
            swatches.sortedByDescending { it.population }.forEach { add(it.rgb) }
        }
        val selected = mutableListOf<Int>()
        candidates.forEach { color ->
            if (selected.size < 3 && selected.none { colorDistance(it, color) < 52 }) {
                selected += color
            }
        }
        while (selected.size < 3) selected += fallback[selected.size]
        return selected.toIntArray()
    }

    private fun colorDistance(a: Int, b: Int): Int =
        abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
            abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))

    private fun fallbackColors(): IntArray {
        val fallback = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getInt("overlay_color", android.graphics.Color.WHITE)
        return intArrayOf(fallback, fallback, fallback)
    }

    private fun publishColors(colors: IntArray, hasArtwork: Boolean) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit {
            putString(GRADIENT_COLORS_KEY, colors.joinToString(","))
            putBoolean(HAS_ARTWORK_KEY, hasArtwork)
        }
        MainActivity.serviceStatic?.let { service ->
            service.setOverlayGradientColors(colors)
            service.setEdgeGradientColors(colors)
            service.setLensGradientColors(colors)
        }
    }

    companion object {
        const val PREFS = "viz_prefs"
        const val GRADIENT_COLORS_KEY = "album_art_gradient_colors"
        const val HAS_ARTWORK_KEY = "album_art_available"
    }
}
