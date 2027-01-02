package com.example.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Single place the notification / lock screen / headset buttons talk to the player through.
 *
 * The [com.example.player.NowPlayingNotification] and its [PlaybackActionReceiver] live outside
 * the ViewModel, so instead of holding a ViewModel reference they call these lambdas, which the
 * ViewModel installs once it is created and clears in `onCleared()`.
 */
object PlaybackRemote {
    @Volatile
    var onTogglePlayPause: () -> Unit = {}

    /**
     * Explicit play / pause. The media session distinguishes these from a toggle, and a headset's
     * "play" key must not pause an already-playing track (the toggle path used to do exactly that).
     */
    @Volatile
    var onPlay: () -> Unit = {}

    @Volatile
    var onPause: () -> Unit = {}

    @Volatile
    var onNext: () -> Unit = {}

    @Volatile
    var onPrevious: () -> Unit = {}

    @Volatile
    var onSeek: (Long) -> Unit = { _ -> }

    @Volatile
    var onToggleShuffle: () -> Unit = {}

    @Volatile
    var onToggleFavorite: () -> Unit = {}

    fun clear() {
        onTogglePlayPause = {}
        onPlay = {}
        onPause = {}
        onNext = {}
        onPrevious = {}
        onSeek = { _ -> }
        onToggleShuffle = {}
        onToggleFavorite = {}
    }
}

/**
 * Receives the notification action taps (prev / play-pause / next / star / shuffle) and forwards
 * them to [PlaybackRemote]. Not exported: only our own PendingIntents can reach it.
 */
class PlaybackActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val incoming = intent ?: return
        when (incoming.action) {
            ACTION_TOGGLE -> PlaybackRemote.onTogglePlayPause()
            ACTION_NEXT -> PlaybackRemote.onNext()
            ACTION_PREVIOUS -> PlaybackRemote.onPrevious()
            ACTION_SHUFFLE -> PlaybackRemote.onToggleShuffle()
            ACTION_FAVORITE -> PlaybackRemote.onToggleFavorite()
            ACTION_SEEK -> PlaybackRemote.onSeek(incoming.getLongExtra(EXTRA_POSITION_MS, 0L))
            else -> Unit
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.player.action.TOGGLE"
        const val ACTION_NEXT = "com.example.player.action.NEXT"
        const val ACTION_PREVIOUS = "com.example.player.action.PREVIOUS"
        const val ACTION_SHUFFLE = "com.example.player.action.SHUFFLE"
        const val ACTION_FAVORITE = "com.example.player.action.FAVORITE"
        const val ACTION_SEEK = "com.example.player.action.SEEK"
        const val EXTRA_POSITION_MS = "com.example.player.extra.POSITION_MS"
    }
}
