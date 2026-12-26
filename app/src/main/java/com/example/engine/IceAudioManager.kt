package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.example.data.local.AudioItemEntity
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
import java.io.File

data class AudioPlaybackState(
    val currentItem: AudioItemEntity? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val isOfflineFile: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val sleepRemainingSeconds: Int = 0,
    val errorMessage: String? = null
)

class IceAudioManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pauseIfPlaying()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.35f, 0.35f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1f, 1f) }
            }
        }
    }

    private fun requestFocus(): Boolean {
        val am = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }

    fun playItem(item: AudioItemEntity) {
        val localFile = item.localFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
        val targetPath = localFile?.takeIf { it.exists() && it.length() > 0 }?.absolutePath
        val useLocal = targetPath != null

        if (!useLocal && !item.streamUrl.startsWith("https://")) {
            _state.update {
                it.copy(
                    currentItem = item,
                    isPlaying = false,
                    isPreparing = false,
                    errorMessage = "Source audio invalide (HTTPS requis en ligne)."
                )
            }
            return
        }

        releasePlayer()
        requestFocus()

        val preservedSleep = _state.value.sleepRemainingSeconds
        _state.value = AudioPlaybackState(
            currentItem = item,
            isPlaying = false,
            isPreparing = true,
            isOfflineFile = useLocal,
            sleepRemainingSeconds = preservedSleep,
            errorMessage = null
        )

        try {
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(
                            if (item.category == "PODCAST" || item.category == "HISTOIRE")
                                AudioAttributes.CONTENT_TYPE_SPEECH
                            else AudioAttributes.CONTENT_TYPE_MUSIC
                        )
                        .build()
                )
                setDataSource(targetPath ?: item.streamUrl)
                setOnPreparedListener { player ->
                    if (mediaPlayer !== player) return@setOnPreparedListener
                    runCatching {
                        player.start()
                        _state.update {
                            it.copy(
                                isPlaying = true,
                                isPreparing = false,
                                durationMs = if (player.duration > 0) player.duration else 0,
                                errorMessage = null
                            )
                        }
                        startTicker()
                    }.onFailure { err ->
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isPreparing = false,
                                errorMessage = err.localizedMessage ?: "Démarrage audio impossible"
                            )
                        }
                    }
                }
                setOnCompletionListener { player ->
                    if (mediaPlayer !== player) return@setOnCompletionListener
                    _state.update { it.copy(isPlaying = false, positionMs = 0) }
                    tickerJob?.cancel()
                }
                setOnErrorListener { player, what, extra ->
                    if (mediaPlayer !== player) return@setOnErrorListener true
                    tickerJob?.cancel()
                    val friendly = when (what) {
                        MediaPlayer.MEDIA_ERROR_SERVER_DIED -> "Service audio interrompu. Réessayez."
                        else -> if (useLocal) "Fichier local illisible (code $what/$extra)."
                        else "Flux indisponible ou bloqué (code $what/$extra)."
                    }
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isPreparing = false,
                            errorMessage = friendly
                        )
                    }
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPreparing = false,
                    errorMessage = e.localizedMessage ?: "Erreur lecteur audio"
                )
            }
        }
    }

    fun retryCurrent() {
        val current = _state.value.currentItem ?: return
        playItem(current)
    }

    private fun pauseIfPlaying() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false) }
            }
        }
    }

    fun togglePlayPause() {
        val current = _state.value.currentItem
        val mp = mediaPlayer
        if (mp == null) {
            if (current != null) playItem(current)
            return
        }
        if (_state.value.errorMessage != null && current != null) {
            playItem(current)
            return
        }
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false) }
            } else {
                requestFocus()
                mp.start()
                _state.update { it.copy(isPlaying = true) }
                startTicker()
            }
        }
    }

    fun seekTo(positionMs: Int) {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.duration > 0) {
                val target = positionMs.coerceIn(0, mp.duration)
                mp.seekTo(target)
                _state.update { it.copy(positionMs = target) }
            }
        }
    }

    fun skipBy(deltaMs: Int) {
        val st = _state.value
        if (st.durationMs <= 0) return
        seekTo((st.positionMs + deltaMs).coerceIn(0, st.durationMs))
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepRemainingSeconds = 0) }
            return
        }
        val totalSeconds = minutes * 60
        _state.update { it.copy(sleepRemainingSeconds = totalSeconds) }
        sleepJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000)
                remaining -= 1
                _state.update { it.copy(sleepRemainingSeconds = remaining) }
            }
            pauseIfPlaying()
            _state.update { it.copy(sleepRemainingSeconds = 0) }
        }
    }

    fun stop() {
        sleepJob?.cancel()
        sleepJob = null
        releasePlayer()
        _state.value = AudioPlaybackState()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (playing) {
                    val pos = runCatching { mp.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
                    val dur = runCatching { mp.duration }.getOrDefault(0)
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0) dur else it.durationMs
                        )
                    }
                }
                delay(1000)
            }
        }
    }

    fun releasePlayer() {
        tickerJob?.cancel()
        tickerJob = null
        val old = mediaPlayer
        mediaPlayer = null
        runCatching { old?.stop() }
        runCatching { old?.reset() }
        runCatching { old?.release() }
        abandonFocus()
    }
}
