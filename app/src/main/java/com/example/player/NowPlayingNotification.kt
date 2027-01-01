package com.example.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState as PlatformPlaybackState
import android.os.Build
import com.example.MainActivity
import com.example.R
import com.example.data.model.Track

/**
 * BitChord-style rich media notification: source/quality subtitle, title + artist, a live seek
 * bar and five working actions (previous, play/pause, next, favourite star, shuffle).
 *
 * Built only from platform APIs — `android.media.session.MediaSession` + `Notification.MediaStyle`
 * — so it adds no dependency. The shade's progress bar reads the position published here, and the
 * media keys of headsets, watches and Bluetooth cars arrive through the same session callback.
 */
class NowPlayingNotification(private val context: Context) {

    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private var lastTrackId: String? = null
    private var lastIsPlaying: Boolean? = null
    private var lastFavorite: Boolean? = null
    private var lastKnown: PlaybackState? = null

    private val session: MediaSession = MediaSession(context, SESSION_TAG).apply {
        setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = PlaybackRemote.onTogglePlayPause()
            override fun onPause() = PlaybackRemote.onTogglePlayPause()
            override fun onSkipToNext() = PlaybackRemote.onNext()
            override fun onSkipToPrevious() = PlaybackRemote.onPrevious()
            override fun onSeekTo(pos: Long) = PlaybackRemote.onSeek(pos)
            override fun onSetShuffleMode(shuffleMode: Int) = PlaybackRemote.onToggleShuffle()
        })
        isActive = true
    }

    init {
        createChannel()
    }

    /**
     * Re-posts the notification. Call on track / play-state / favourite changes only — position
     * updates go through [updateProgress], which touches the session and never re-posts.
     */
    fun update(playback: PlaybackState, isFavorite: Boolean, positionMs: Long) {
        lastKnown = playback
        val track = playback.currentTrack
        if (track == null) {
            cancel()
            return
        }
        val favorite = isFavorite || track.isLiked
        val unchanged = track.id == lastTrackId &&
            playback.isPlaying == lastIsPlaying &&
            favorite == lastFavorite
        if (unchanged) {
            updateProgress(positionMs)
            return
        }
        lastTrackId = track.id
        lastIsPlaying = playback.isPlaying
        lastFavorite = favorite

        publishMetadata(track, playback.durationMs)
        publishState(playback, positionMs)

        val builder = newBuilder()
            .setSmallIcon(R.drawable.ic_stat_gost)
            .setContentTitle(track.title.ifBlank { "Unknown track" })
            .setContentText(track.artist.ifBlank { track.source.label })
            .setSubText("${track.source.label} · ${track.displayQuality}")
            .setContentIntent(openAppIntent())
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setOngoing(playback.isPlaying)
            .setShowWhen(false)
            .addAction(action(android.R.drawable.ic_media_previous, "Previous", PlaybackActionReceiver.ACTION_PREVIOUS))
            .addAction(
                if (playback.isPlaying) {
                    action(android.R.drawable.ic_media_pause, "Pause", PlaybackActionReceiver.ACTION_TOGGLE)
                } else {
                    action(android.R.drawable.ic_media_play, "Play", PlaybackActionReceiver.ACTION_TOGGLE)
                }
            )
            .addAction(action(android.R.drawable.ic_media_next, "Next", PlaybackActionReceiver.ACTION_NEXT))
            .addAction(
                action(
                    if (favorite) android.R.drawable.btn_star_big_on else android.R.drawable.btn_star_big_off,
                    if (favorite) "Remove from Liked" else "Add to Liked",
                    PlaybackActionReceiver.ACTION_FAVORITE,
                )
            )
            .addAction(action(android.R.drawable.ic_menu_sort_by_size, "Shuffle", PlaybackActionReceiver.ACTION_SHUFFLE))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setColorized(true).setColor(ACCENT)
        }
        builder.style(
            Notification.MediaStyle()
                .setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)
        )
        runCatching { manager.notify(NOTIFICATION_ID, builder.build()) }
    }

    /** Cheap position tick: updates the session only, so the shade seek bar stays live. */
    fun updateProgress(positionMs: Long) {
        val playback = lastKnown ?: return
        if (playback.currentTrack == null) return
        publishState(playback, positionMs)
    }

    /** True while a track is loaded, so the caller knows a notification is on screen. */
    fun isShowing(): Boolean = lastTrackId != null

    fun release() {
        cancel()
        runCatching {
            session.isActive = false
            session.release()
        }
    }

    private fun newBuilder(): Notification.Builder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

    private fun publishState(playback: PlaybackState, positionMs: Long) {
        val state = PlatformPlaybackState.Builder()
            .setActions(
                PlatformPlaybackState.ACTION_PLAY or
                    PlatformPlaybackState.ACTION_PAUSE or
                    PlatformPlaybackState.ACTION_PLAY_PAUSE or
                    PlatformPlaybackState.ACTION_SKIP_TO_NEXT or
                    PlatformPlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlatformPlaybackState.ACTION_SEEK_TO or
                    PlatformPlaybackState.ACTION_SET_SHUFFLE_MODE
            )
            .setState(
                if (playback.isPlaying) PlatformPlaybackState.STATE_PLAYING else PlatformPlaybackState.STATE_PAUSED,
                positionMs.coerceAtLeast(0L),
                playback.speed.takeIf { it > 0f } ?: 1f,
            )
            .setBufferedPosition(playback.durationMs.coerceAtLeast(0L))
            .setShuffleMode(
                if (playback.shuffleEnabled) {
                    PlatformPlaybackState.SHUFFLE_MODE_ALL
                } else {
                    PlatformPlaybackState.SHUFFLE_MODE_NONE
                }
            )
            .build()
        runCatching { session.setPlaybackState(state) }
    }

    private fun publishMetadata(track: Track, durationMs: Long) {
        runCatching {
            session.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album.ifBlank { track.source.label })
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(0L))
                    .build()
            )
        }
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    private fun action(iconRes: Int, title: String, action: String): Notification.Action {
        val intent = Intent(context, PlaybackActionReceiver::class.java).setAction(action)
        val pending = PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(Icon.createWithResource(context, iconRes), title, pending).build()
    }

    @SuppressLint("UnspecifiedImmutableFlag")
    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancel() {
        runCatching { manager.cancel(NOTIFICATION_ID) }
        lastTrackId = null
        lastIsPlaying = null
        lastFavorite = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Now playing", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Playback controls and the current track"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        runCatching { manager.createNotificationChannel(channel) }
    }

    companion object {
        const val CHANNEL_ID = "gost_now_playing"
        const val NOTIFICATION_ID = 4711
        private const val SESSION_TAG = "GostMusicSession"
        private const val ACCENT = 0xFFE5193B.toInt()
    }
}
