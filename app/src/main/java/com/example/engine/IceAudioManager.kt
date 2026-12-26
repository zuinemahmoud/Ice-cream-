package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.example.data.local.AudioItemEntity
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

class IceAudioManager(context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: Any? = null

    val state = IceState(AudioPlaybackState())

    private var tickerActive = false
    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (!tickerActive) return
            val mp = mediaPlayer ?: return
            val playing = runCatching { mp.isPlaying }.getOrDefault(false)
            if (playing) {
                val pos = runCatching { mp.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(0)
                state.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = if (dur > 0) dur else it.durationMs
                    )
                }
            }
            IceExecutor.postDelayed(1000L, this)
        }
    }

    private var sleepActive = false
    private val sleepRunnable = object : Runnable {
        override fun run() {
            if (!sleepActive) return
            val rem = state.value.sleepRemainingSeconds - 1
            if (rem <= 0) {
                sleepActive = false
                pauseIfPlaying()
                state.update { it.copy(sleepRemainingSeconds = 0) }
            } else {
                state.update { it.copy(sleepRemainingSeconds = rem) }
                IceExecutor.postDelayed(1000L, this)
            }
        }
    }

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
        return if (Build.VERSION.SDK_INT >= 26) {
            val pair = Api26AudioFocusCompat.request(am, focusChangeListener)
            focusRequest = pair.first
            pair.second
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
        if (Build.VERSION.SDK_INT >= 26) {
            focusRequest?.let { Api26AudioFocusCompat.abandon(am, it) }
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
            state.update {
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

        val preservedSleep = state.value.sleepRemainingSeconds
        state.set(
            AudioPlaybackState(
                currentItem = item,
                isPlaying = false,
                isPreparing = true,
                isOfflineFile = useLocal,
                sleepRemainingSeconds = preservedSleep,
                errorMessage = null
            )
        )

        try {
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.apply {
                if (Build.VERSION.SDK_INT >= 21) {
                    val isSpeech = item.category == "PODCAST" || item.category == "HISTOIRE"
                    Api21AudioAttrCompat.apply(this, isSpeech)
                } else {
                    @Suppress("DEPRECATION")
                    setAudioStreamType(AudioManager.STREAM_MUSIC)
                }
                setDataSource(targetPath ?: item.streamUrl)
                setOnPreparedListener { player ->
                    if (mediaPlayer !== player) return@setOnPreparedListener
                    runCatching {
                        player.start()
                        state.update {
                            it.copy(
                                isPlaying = true,
                                isPreparing = false,
                                durationMs = if (player.duration > 0) player.duration else 0,
                                errorMessage = null
                            )
                        }
                        startTicker()
                    }.onFailure { err ->
                        state.update {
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
                    state.update { it.copy(isPlaying = false, positionMs = 0) }
                    stopTicker()
                }
                setOnErrorListener { player, what, extra ->
                    if (mediaPlayer !== player) return@setOnErrorListener true
                    stopTicker()
                    val friendly = when (what) {
                        MediaPlayer.MEDIA_ERROR_SERVER_DIED -> "Service audio interrompu. Réessayez."
                        else -> if (useLocal) "Fichier local illisible (code $what/$extra)."
                        else "Flux indisponible ou bloqué (code $what/$extra)."
                    }
                    state.update {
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
            state.update {
                it.copy(
                    isPlaying = false,
                    isPreparing = false,
                    errorMessage = e.localizedMessage ?: "Erreur lecteur audio"
                )
            }
        }
    }

    fun retryCurrent() {
        val current = state.value.currentItem ?: return
        playItem(current)
    }

    private fun pauseIfPlaying() {
        val mp = mediaPlayer ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                state.update { it.copy(isPlaying = false) }
            }
        }
    }

    fun togglePlayPause() {
        val current = state.value.currentItem
        val mp = mediaPlayer
        if (mp == null) {
            if (current != null) playItem(current)
            return
        }
        if (state.value.errorMessage != null && current != null) {
            playItem(current)
            return
        }
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                state.update { it.copy(isPlaying = false) }
            } else {
                requestFocus()
                mp.start()
                state.update { it.copy(isPlaying = true) }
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
                state.update { it.copy(positionMs = target) }
            }
        }
    }

    fun skipBy(deltaMs: Int) {
        val st = state.value
        if (st.durationMs <= 0) return
        seekTo((st.positionMs + deltaMs).coerceIn(0, st.durationMs))
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepActive = false
        IceExecutor.removeCallbacks(sleepRunnable)
        if (minutes <= 0) {
            state.update { it.copy(sleepRemainingSeconds = 0) }
            return
        }
        state.update { it.copy(sleepRemainingSeconds = minutes * 60) }
        sleepActive = true
        IceExecutor.postDelayed(1000L, sleepRunnable)
    }

    fun stop() {
        sleepActive = false
        IceExecutor.removeCallbacks(sleepRunnable)
        releasePlayer()
        state.set(AudioPlaybackState())
    }

    private fun startTicker() {
        stopTicker()
        tickerActive = true
        IceExecutor.postDelayed(1000L, tickerRunnable)
    }

    private fun stopTicker() {
        tickerActive = false
        IceExecutor.removeCallbacks(tickerRunnable)
    }

    fun releasePlayer() {
        stopTicker()
        val old = mediaPlayer
        mediaPlayer = null
        runCatching { old?.stop() }
        runCatching { old?.reset() }
        runCatching { old?.release() }
        abandonFocus()
    }
}

private object Api21AudioAttrCompat {
    fun apply(player: MediaPlayer, isSpeech: Boolean) {
        if (Build.VERSION.SDK_INT >= 21) {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(
                        if (isSpeech) AudioAttributes.CONTENT_TYPE_SPEECH
                        else AudioAttributes.CONTENT_TYPE_MUSIC
                    )
                    .build()
            )
        }
    }
}

private object Api26AudioFocusCompat {
    fun request(
        am: AudioManager,
        listener: AudioManager.OnAudioFocusChangeListener
    ): Pair<Any, Boolean> {
        if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(listener)
                .build()
            val granted = am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            return req to granted
        }
        return Any() to false
    }

    fun abandon(am: AudioManager, req: Any) {
        if (Build.VERSION.SDK_INT >= 26 && req is AudioFocusRequest) {
            am.abandonAudioFocusRequest(req)
        }
    }
}
