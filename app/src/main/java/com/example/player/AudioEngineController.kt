package com.example.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.Log
import android.os.Build
import com.example.data.model.AudioOutputRoute
import com.example.data.model.EqPreset
import com.example.data.model.RepeatMode
import com.example.data.model.SleepTimerOption
import com.example.data.model.Track
import com.example.data.remote.UrlSafety
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val speed: Float = 1.0f,
    val crossfadeSeconds: Int = 3,
    val gaplessEnabled: Boolean = true,
    val automixEnabled: Boolean = false,
    val karaokeModeEnabled: Boolean = false,
    val normalizationEnabled: Boolean = false,
    val sleepTimer: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSec: Int = 0,
    val eqPreset: EqPreset = EqPreset.BLOOD_BASS,
    val eqBands: List<Float> = EqPreset.BLOOD_BASS.bandFactors,
    val bassBoostStrength: Int = EqPreset.BLOOD_BASS.bassBoost,
    val outputRoute: AudioOutputRoute = AudioOutputRoute(),
    val errorMessage: String? = null,
)

class AudioEngineController(
    private val context: Context,
    private val onTrackStarted: (Track) -> Unit,
    private val onNeedMoreTracks: (Track) -> Unit,
    private val onPrefetchNext: (Track) -> Unit = {},
) {
    /**
     * Playback housekeeping (fade, progress clock, sleep timer) runs in this scope. A throw in one of
     * those loops used to reach the default uncaught-exception handler and kill the app mid-track.
     */
    private val engineCrashGuard = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        Log.w("AudioEngineController", "Playback task failed", throwable)
        _state.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = "Playback error: ${throwable.message ?: "unexpected error"}",
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + engineCrashGuard)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    // Dedicated high-frequency clock so lists, top bars, and EQ panels never recompose during playback
    private val _positionMs = MutableStateFlow(0L)
    val positionMsFlow: StateFlow<Long> = _positionMs.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var progressJob: Job? = null
    private var sleepJob: Job? = null
    private var fadeJob: Job? = null

    private var focusRequest: AudioFocusRequest? = null
    private var requestedAutoplayForTrackId: String? = null
    private var prefetchedForTrackId: String? = null

    /** True when playback was paused by a transient focus loss and should resume on GAIN. */
    private var resumeOnFocusGain = false

    /** Queue indices already played in the current shuffle pass (RepeatMode.OFF ends at the tail). */
    private val shufflePlayedIndices = mutableSetOf<Int>()

    /** Track ids the shuffle pass was counted over; a queue edit invalidates the pass. */
    private var shuffleQueueKey: List<String> = emptyList()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                pauseInternal()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = _state.value.isPlaying
                pauseInternal()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> mediaPlayer?.setVolume(0.3f, 0.3f)
            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaPlayer?.setVolume(1.0f, 1.0f)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    play()
                }
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                queue = tracks,
                queueIndex = safeIndex,
                errorMessage = null,
            )
        }
        startTrack(tracks[safeIndex])
    }

    fun playSingle(track: Track) {
        val currentQueue = _state.value.queue
        val existingIndex = currentQueue.indexOfFirst { it.id == track.id }
        if (existingIndex >= 0) {
            _state.update { it.copy(queueIndex = existingIndex, errorMessage = null) }
            startTrack(currentQueue[existingIndex])
        } else {
            val updated = currentQueue.toMutableList().apply { add(0, track) }
            _state.update { it.copy(queue = updated, queueIndex = 0, errorMessage = null) }
            startTrack(track)
        }
    }

    fun addToQueueNext(track: Track) {
        _state.update { s ->
            val mutable = s.queue.toMutableList()
            val insertPos = (s.queueIndex + 1).coerceIn(0, mutable.size)
            mutable.add(insertPos, track)
            s.copy(queue = mutable)
        }
    }

    fun appendQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        _state.update { s ->
            val existingIds = s.queue.map { it.id }.toSet()
            val fresh = tracks.filterNot { it.id in existingIds }
            if (fresh.isEmpty()) s else s.copy(queue = s.queue + fresh)
        }
    }

    fun removeFromQueue(index: Int) {
        val before = _state.value
        if (index !in before.queue.indices) return
        // Removing the track that is audibly playing has to move playback too, otherwise the
        // engine keeps streaming a track that is no longer in the queue.
        val removedCurrent = index == before.queueIndex
        val mutable = before.queue.toMutableList().apply { removeAt(index) }
        val newIndex = when {
            mutable.isEmpty() -> -1
            index < before.queueIndex -> before.queueIndex - 1
            index == before.queueIndex -> index.coerceAtMost(mutable.lastIndex)
            else -> before.queueIndex
        }
        _state.update { it.copy(queue = mutable, queueIndex = newIndex) }
        if (removedCurrent) {
            val next = mutable.getOrNull(newIndex)
            // Advance to whatever is now at that slot, keeping a paused player paused.
            if (next != null) startTrack(next, autoPlay = before.isPlaying) else stopPlayback()
        }
    }

    /** Tears the player down and clears the "now playing" slot (queue emptied). */
    private fun stopPlayback() {
        releasePlayer()
        abandonAudioFocus()
        _positionMs.value = 0L
        _state.update {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                isBuffering = false,
                durationMs = 0L,
                errorMessage = null,
            )
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        _state.update { s ->
            if (from !in s.queue.indices || to !in s.queue.indices || from == to) return@update s
            val mutable = s.queue.toMutableList()
            val item = mutable.removeAt(from)
            mutable.add(to, item)
            val currentId = s.currentTrack?.id
            val nextIdx = mutable.indexOfFirst { it.id == currentId }
            s.copy(queue = mutable, queueIndex = if (nextIdx >= 0) nextIdx else s.queueIndex)
        }
    }

    fun updateTrackInQueue(updated: Track) {
        _state.update { s ->
            val newQueue = s.queue.map { if (it.id == updated.id) updated else it }
            val newCurrent = if (s.currentTrack?.id == updated.id) updated else s.currentTrack
            s.copy(queue = newQueue, currentTrack = newCurrent)
        }
    }

    private fun isSafeOfflineFile(path: String): Boolean {
        return runCatching {
            val dir = File(context.filesDir, "offline_audio").canonicalPath + File.separator
            val file = File(path)
            file.exists() && file.canonicalPath.startsWith(dir)
        }.getOrDefault(false)
    }

    private fun startTrack(track: Track, autoPlay: Boolean = true) {
        val localPath = track.localPath.orEmpty().trim()
        val remoteUrl = track.streamUrl.trim()
        val playableTarget = when {
            localPath.isNotBlank() && isSafeOfflineFile(localPath) -> localPath
            localPath.startsWith("content://", ignoreCase = true) -> localPath
            UrlSafety.isValidPublicHttpsSyntax(remoteUrl) -> remoteUrl
            else -> ""
        }

        if (playableTarget.isBlank()) {
            // Stop the previous track so it doesn't keep audibly playing under the error state.
            releasePlayer()
            _state.update {
                it.copy(
                    currentTrack = track,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "No safe playable audio stream found for \"${track.title}\".",
                )
            }
            return
        }

        releasePlayer()
        if (autoPlay) requestAudioFocus()
        requestedAutoplayForTrackId = null
        prefetchedForTrackId = null

        _positionMs.value = 0L
        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                isBuffering = true,
                durationMs = track.durationMs.coerceAtLeast(0L),
                outputRoute = detectOutputRoute(),
                errorMessage = null,
            )
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (playableTarget.startsWith("content://")) {
                    setDataSource(context, Uri.parse(playableTarget))
                } else {
                    setDataSource(playableTarget)
                }

                setOnPreparedListener { player ->
                    if (player !== mediaPlayer) return@setOnPreparedListener
                    attachAudioEffects(player.audioSessionId)
                    applySpeed(player, _state.value.speed)
                    val realDuration = runCatching { player.duration.toLong() }.getOrDefault(0L)
                        .takeIf { it > 0 } ?: track.durationMs
                    if (autoPlay) {
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = true,
                                durationMs = realDuration,
                            )
                        }
                        fadeInAndStart(player)
                        startProgressLoop()
                        // Only a listen that actually began counts: this callback used to fire even on
                        // the deliberately-paused path below, inflating play counts and scrobbles for
                        // queue edits that never played the track.
                        onTrackStarted(track)
                    } else {
                        // Prepared but deliberately left paused: used when the queue edit removed
                        // the playing track while playback was paused.
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                durationMs = realDuration,
                            )
                        }
                        _positionMs.value = 0L
                    }
                }

                setOnCompletionListener { player ->
                    if (player !== mediaPlayer) return@setOnCompletionListener
                    handleTrackCompletion()
                }

                setOnErrorListener { player, _, _ ->
                    if (player !== mediaPlayer) return@setOnErrorListener true
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = "Unable to stream \"${track.title}\". Check connection or try another source.",
                        )
                    }
                    true
                }

                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = e.localizedMessage ?: "Audio engine failed to start track.",
                )
            }
        }
    }

    private fun fadeInAndStart(player: MediaPlayer) {
        fadeJob?.cancel()
        if (mediaPlayer !== player) return
        val fadeSec = _state.value.crossfadeSeconds
        // Gapless off (or no crossfade) means "start at full volume immediately": fading in on every
        // track is what makes the hand-off audible, so the switch now changes behaviour instead of
        // only being stored in state.
        if (!_state.value.gaplessEnabled || fadeSec <= 0) {
            runCatching {
                player.setVolume(1f, 1f)
                player.start()
            }
            return
        }
        runCatching {
            player.setVolume(0.15f, 0.15f)
            player.start()
        }
        fadeJob = scope.launch {
            val steps = 8
            val stepDelay = (minOf(fadeSec, 2) * 1000L) / steps
            for (i in 1..steps) {
                delay(stepDelay)
                if (mediaPlayer !== player || !_state.value.isPlaying) break
                val vol = 0.15f + (0.85f * (i.toFloat() / steps))
                runCatching { player.setVolume(vol, vol) }
            }
        }
    }

    private fun handleTrackCompletion() {
        val s = _state.value
        if (s.sleepTimer == SleepTimerOption.END_OF_TRACK) {
            setSleepTimer(SleepTimerOption.OFF)
            pauseInternal()
            return
        }
        if (s.repeatMode == RepeatMode.ONE && s.currentTrack != null) {
            startTrack(s.currentTrack)
            return
        }
        skipNext(fromCompletion = true)
    }

    /** Explicit play: resumes (or starts) playback without toggling. */
    fun play() {
        val mp = mediaPlayer
        val s = _state.value
        if (mp == null) {
            s.currentTrack?.let { startTrack(it) }
            return
        }
        if (s.isBuffering || s.isPlaying) return
        requestAudioFocus()
        runCatching {
            mp.start()
            _state.update { it.copy(isPlaying = true, errorMessage = null) }
            startProgressLoop()
        }
    }

    /** Explicit pause: pauses without toggling. */
    fun pause() {
        val s = _state.value
        if (mediaPlayer == null || s.isBuffering || !s.isPlaying) return
        pauseInternal()
    }

    fun togglePlayPause() {
        val mp = mediaPlayer
        val s = _state.value
        if (mp == null) {
            s.currentTrack?.let { startTrack(it) }
            return
        }
        if (s.isBuffering) return
        if (s.isPlaying) {
            pauseInternal()
        } else {
            play()
        }
    }

    private fun pauseInternal() {
        fadeJob?.cancel()
        runCatching { mediaPlayer?.pause() }
        progressJob?.cancel()
        _state.update { it.copy(isPlaying = false) }
    }

    fun seekTo(positionMs: Long) {
        val dur = _state.value.durationMs
        if (dur <= 0L) return
        val clamped = positionMs.coerceIn(0L, dur)
        runCatching { mediaPlayer?.seekTo(clamped.toInt()) }
        _positionMs.value = clamped
    }

    fun skipNext(fromCompletion: Boolean = false) {
        val s = _state.value
        val q = s.queue
        if (q.isEmpty()) return

        if (s.shuffleEnabled && q.size > 1) {
            // With RepeatMode.OFF and natural completion, shuffle must eventually stop instead of
            // jumping around the queue forever. The pass is keyed by queue identity so adding,
            // removing or reordering tracks starts a fresh pass instead of ending this one early.
            val queueKey = q.map { it.id }
            if (queueKey != shuffleQueueKey) {
                shuffleQueueKey = queueKey
                shufflePlayedIndices.clear()
            }
            if (fromCompletion && s.repeatMode == RepeatMode.OFF) {
                shufflePlayedIndices.add(s.queueIndex)
                if (shufflePlayedIndices.size >= q.size) {
                    shufflePlayedIndices.clear()
                    pauseInternal()
                    _positionMs.value = 0L
                    s.currentTrack?.let { onNeedMoreTracks(it) }
                    return
                }
            }
            val candidates = q.indices.filter { it != s.queueIndex }
            val nextIdx = candidates.random()
            _state.update { it.copy(queueIndex = nextIdx) }
            startTrack(q[nextIdx])
            return
        }

        val nextIdx = s.queueIndex + 1
        when {
            nextIdx in q.indices -> {
                _state.update { it.copy(queueIndex = nextIdx) }
                startTrack(q[nextIdx])
            }
            s.repeatMode == RepeatMode.ALL || !fromCompletion -> {
                _state.update { it.copy(queueIndex = 0) }
                startTrack(q[0])
            }
            else -> {
                pauseInternal()
                _positionMs.value = 0L
                s.currentTrack?.let { onNeedMoreTracks(it) }
            }
        }
    }

    fun skipPrevious() {
        val s = _state.value
        if (_positionMs.value > 3500L) {
            seekTo(0L)
            return
        }
        val q = s.queue
        if (q.isEmpty()) return
        val prevIdx = if (s.queueIndex - 1 >= 0) s.queueIndex - 1 else q.lastIndex
        _state.update { it.copy(queueIndex = prevIdx) }
        startTrack(q[prevIdx])
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun applySettings(
        speed: Float,
        crossfadeSeconds: Int,
        gaplessEnabled: Boolean,
        automixEnabled: Boolean,
        karaokeModeEnabled: Boolean,
        normalizationEnabled: Boolean,
        eqPreset: EqPreset,
        eqBands: List<Float>,
        bassBoostStrength: Int,
    ) {
        // Automix is "always blend": it guarantees a short crossfade even when the slider is at 0,
        // so the switch is not decorative.
        val effectiveCrossfade = if (automixEnabled) maxOf(crossfadeSeconds, AUTOMIX_MIN_BLEND_SECONDS) else crossfadeSeconds
        _state.update {
            it.copy(
                speed = speed,
                crossfadeSeconds = effectiveCrossfade,
                gaplessEnabled = gaplessEnabled,
                automixEnabled = automixEnabled,
                karaokeModeEnabled = karaokeModeEnabled,
                normalizationEnabled = normalizationEnabled,
                eqPreset = eqPreset,
                eqBands = eqBands,
                bassBoostStrength = bassBoostStrength,
                outputRoute = detectOutputRoute(),
            )
        }
        mediaPlayer?.let { applySpeed(it, speed) }
        applyEqLevels(eqBands, karaokeModeEnabled)
        applyBassBoost(bassBoostStrength)
        applyNormalization(normalizationEnabled)
    }

    fun refreshOutputRoute() {
        _state.update { it.copy(outputRoute = detectOutputRoute()) }
    }

    private fun detectOutputRoute(): AudioOutputRoute {
        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()
        val usb = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usb != null) {
            val rate = usb.sampleRates.maxOrNull()?.let { "${it / 1000}kHz" } ?: "Hi-Res"
            return AudioOutputRoute("USB DAC / Headset", "$rate • Direct", isExternal = true)
        }
        val bt = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        if (bt != null) {
            val rate = bt.sampleRates.maxOrNull()?.let { "${it / 1000}kHz" } ?: "48kHz"
            return AudioOutputRoute("Bluetooth Audio", "$rate • Wireless", isExternal = true)
        }
        val wired = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        if (wired != null) {
            val rate = wired.sampleRates.maxOrNull()?.let { "${it / 1000}kHz" } ?: "48kHz"
            return AudioOutputRoute("Wired Headphones", "$rate • Analog", isExternal = true)
        }
        return AudioOutputRoute("Device Speaker", "48kHz • Internal", isExternal = false)
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        _state.update {
            it.copy(
                sleepTimer = option,
                sleepRemainingSec = if (option.minutes > 0) option.minutes * 60 else 0,
            )
        }
        if (option.minutes > 0) {
            sleepJob = scope.launch {
                var remaining = option.minutes * 60
                while (remaining > 0) {
                    delay(1000L)
                    remaining--
                    _state.update { it.copy(sleepRemainingSec = remaining) }
                }
                pauseInternal()
                _state.update { it.copy(sleepTimer = SleepTimerOption.OFF, sleepRemainingSec = 0) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var lastEmitted = -1L
            while (true) {
                val mp = mediaPlayer ?: break
                val s = _state.value
                if (!s.isPlaying) break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L).coerceAtLeast(0L)
                val dur = s.durationMs
                if (lastEmitted < 0L || kotlin.math.abs(pos - lastEmitted) >= 80L) {
                    lastEmitted = pos
                    _positionMs.value = pos
                }

                // Subtle crossfade fade-out approaching track end
                val fadeWindow = s.crossfadeSeconds * 1000L
                if (fadeWindow > 0 && dur > fadeWindow + 2000L && pos >= dur - fadeWindow) {
                    val remainRatio = ((dur - pos).toFloat() / fadeWindow.toFloat()).coerceIn(0.2f, 1f)
                    runCatching { mp.setVolume(remainRatio, remainRatio) }
                }

                // Nuclear-inspired upcoming stream prefetch ~3s into track
                if (
                    pos > 3000L &&
                    s.currentTrack != null &&
                    prefetchedForTrackId != s.currentTrack.id &&
                    s.queueIndex + 1 in s.queue.indices
                ) {
                    prefetchedForTrackId = s.currentTrack.id
                    onPrefetchNext(s.queue[s.queueIndex + 1])
                }

                // Pause Automix/Radio expansion while singing in Karaoke mode (BitChord-PC style)
                if (
                    !s.karaokeModeEnabled &&
                    s.queueIndex == s.queue.lastIndex &&
                    s.currentTrack != null &&
                    requestedAutoplayForTrackId != s.currentTrack.id &&
                    dur > 4000L &&
                    pos > dur - 8000L
                ) {
                    requestedAutoplayForTrackId = s.currentTrack.id
                    onNeedMoreTracks(s.currentTrack)
                }
                // 200 ms is sub-pixel on the progress bar for typical tracks, but
                // cuts main-thread MediaPlayer binder calls and clock emissions by ~40%.
                delay(200L)
            }
        }
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        if (_state.value.currentTrack?.source == com.example.data.model.AudioSource.RADIO) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params = PlaybackParams().setSpeed(speed.coerceIn(0.5f, 2.0f))
                val wasPlaying = player.isPlaying
                player.playbackParams = params
                if (!wasPlaying) player.pause()
            }
        }
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            applyEqLevels(_state.value.eqBands, _state.value.karaokeModeEnabled)
        }
        runCatching {
            bassBoost?.release()
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
            applyBassBoost(_state.value.bassBoostStrength)
        }
        runCatching {
            loudnessEnhancer?.release()
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            applyNormalization(_state.value.normalizationEnabled)
        }
    }

    private fun applyEqLevels(factors: List<Float>, karaokeMode: Boolean) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            val bands = eq.numberOfBands.toInt()
            for (i in 0 until minOf(bands, factors.size)) {
                var f = factors[i].coerceIn(-1f, 1f)
                // Karaoke vocal reduction: attenuate primary vocal presence bands (mid / upper-mid)
                if (karaokeMode) {
                    f = when (i) {
                        2 -> (f - 0.85f).coerceAtLeast(-1f)
                        3 -> (f - 0.65f).coerceAtLeast(-1f)
                        else -> f
                    }
                }
                val level = if (f >= 0f) (f * maxLevel).toInt() else (f * -minLevel).toInt()
                eq.setBandLevel(i.toShort(), level.coerceIn(minLevel, maxLevel).toShort())
            }
        }
    }

    private fun applyNormalization(enabled: Boolean) {
        runCatching {
            loudnessEnhancer?.let { le ->
                le.setTargetGain(if (enabled) 450 else 0) // +4.5 dB soft loudness leveling
                le.enabled = enabled
            }
        }
    }

    private fun applyBassBoost(strength: Int) {
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(strength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Reuse a single request; creating a new one per track leaked focus grants.
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req)
        } else {
            requestLegacyAudioFocus()
        }
    }

    private fun abandonAudioFocus() {
        resumeOnFocusGain = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            abandonLegacyAudioFocus()
        }
    }

    /** Pre-O audio focus API: still required because minSdk is 24. */
    @Suppress("DEPRECATION")
    private fun requestLegacyAudioFocus() {
        audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
    }

    @Suppress("DEPRECATION")
    private fun abandonLegacyAudioFocus() {
        audioManager.abandonAudioFocus(focusListener)
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        fadeJob?.cancel()
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        val oldPlayer = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (oldPlayer != null && oldPlayer.isPlaying) {
                oldPlayer.stop()
            }
        }
        runCatching {
            oldPlayer?.reset()
            oldPlayer?.release()
        }
    }

    fun release() {
        sleepJob?.cancel()
        releasePlayer()
        abandonAudioFocus()
    }

    private companion object {
        /** Automix keeps at least a two-second blend, even with the crossfade slider at zero. */
        private const val AUTOMIX_MIN_BLEND_SECONDS = 2
    }
}
