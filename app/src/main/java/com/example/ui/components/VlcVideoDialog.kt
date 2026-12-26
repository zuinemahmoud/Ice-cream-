package com.example.ui.components

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.example.data.local.AudioItemEntity
import com.example.ui.theme.IcePalette
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class AspectMode(val label: String) {
    FIT("Ajuster"),
    FILL("Remplir"),
    STRETCH("Étirer"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

private const val VLC_ORANGE = 0xFFFF8800.toInt()
private val SPEED_STEPS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/**
 * Fullscreen VLC-inspired native SurfaceView + MediaPlayer dialog (API 14+ compatible).
 * Supports brightness/volume swipes, double-tap ±10s, aspect ratio cycling, rotation toggle,
 * screen lock, loop toggle, playlist prev/next, and speed control (API 23+).
 */
object VlcVideoDialog {

    fun show(
        activity: Activity,
        palette: IcePalette,
        item: AudioItemEntity,
        onDismiss: () -> Unit,
        onPrevItem: (() -> Unit)? = null,
        onNextItem: (() -> Unit)? = null,
        onAskAiAboutVideo: ((AudioItemEntity) -> Unit)? = null
    ) {
        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val audioManager = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val handler = Handler(Looper.getMainLooper())

        val initialOrientation = activity.requestedOrientation
        val initialBrightness = activity.window?.attributes?.screenBrightness ?: -1f
        var brightnessLevel = initialBrightness.takeIf { it in 0f..1f } ?: 0.6f

        val localFile = if (item.localFilePath.isNotBlank() && !item.localFilePath.startsWith("content://")) {
            File(item.localFilePath).takeIf { it.exists() && it.length() > 0L }
        } else null
        val isContentUri = item.streamUrl.startsWith("content://")
        val isOffline = (item.isDownloaded && localFile != null) || isContentUri
        val isLive = item.category == "VIDEO_LIVE" || item.streamUrl.contains(".m3u8", ignoreCase = true)

        var mediaPlayer: MediaPlayer? = null
        var isPlaying = false
        var isLocked = false
        var controlsVisible = true
        var aspectMode = AspectMode.FIT
        var playbackSpeed = 1.0f
        var isLooping = false
        var isLandscape = false
        var videoW = 16
        var videoH = 9
        var durationMs = 0

        val root = FrameLayout(activity).apply { setBackgroundColor(Color.BLACK) }
        val surfaceView = SurfaceView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER)
        }
        root.addView(surfaceView)

        val loadingPill = TextView(activity).apply {
            text = if (isLive) "Connexion au direct…" else "Chargement vidéo…"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(IceUiKit.dp(activity, 16), IceUiKit.dp(activity, 10), IceUiKit.dp(activity, 16), IceUiKit.dp(activity, 10))
            setBackgroundDrawableCompat(IceUiKit.roundedBox(0xCC111827.toInt(), IceUiKit.dp(activity, 16)))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        root.addView(loadingPill)

        val hudPill = TextView(activity).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(IceUiKit.dp(activity, 18), IceUiKit.dp(activity, 12), IceUiKit.dp(activity, 18), IceUiKit.dp(activity, 12))
            setBackgroundDrawableCompat(IceUiKit.roundedBox(0xCC111827.toInt(), IceUiKit.dp(activity, 16)))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        root.addView(hudPill)

        val errorCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(IceUiKit.dp(activity, 18), IceUiKit.dp(activity, 16), IceUiKit.dp(activity, 18), IceUiKit.dp(activity, 16))
            setBackgroundDrawableCompat(IceUiKit.roundedBox(palette.errorContainer, IceUiKit.dp(activity, 16)))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        val errorLabel = TextView(activity).apply {
            setTextColor(palette.onErrorContainer)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
        }
        errorCard.addView(errorLabel)
        root.addView(errorCard)

        val unlockBtn = IceUiKit.primaryButton(activity, "🔒 Écran verrouillé · Déverrouiller", palette, fillColor = 0xCC000000.toInt(), textColor = Color.WHITE) {
            isLocked = false
            controlsVisible = true
        }.apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                topMargin = IceUiKit.dp(activity, 16)
                leftMargin = IceUiKit.dp(activity, 16)
            }
        }
        root.addView(unlockBtn)

        // Overlay HUD (Top + Bottom)
        val hudLayer = FrameLayout(activity).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val topBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xAA000000.toInt())
            val p = IceUiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply {
                text = item.title
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                maxLines = 1
            })
            addView(TextView(activity).apply {
                text = when {
                    isContentUri -> "Fichier local · Lecteur VLC"
                    isOffline -> "Hors ligne · ${item.sourceName}"
                    isLive -> "DIRECT · HTTPS"
                    else -> "HTTPS · ${item.sourceName}"
                }
                setTextColor(if (isOffline) palette.localAccent else VLC_ORANGE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            })
        }
        topBar.addView(titleCol)

        fun showHud(msg: String) {
            hudPill.text = msg
            hudPill.visibility = View.VISIBLE
            handler.removeCallbacksAndMessages("hud")
            handler.postDelayed({ hudPill.visibility = View.GONE }, 1100L)
        }

        fun resizeSurface() {
            val containerW = root.width.takeIf { it > 0 } ?: return
            val containerH = root.height.takeIf { it > 0 } ?: return
            val vRatio = if (videoH > 0) videoW.toFloat() / videoH.toFloat() else 16f / 9f
            val cRatio = containerW.toFloat() / containerH.toFloat()
            var outW = containerW
            var outH = containerH
            when (aspectMode) {
                AspectMode.STRETCH -> { outW = containerW; outH = containerH }
                AspectMode.RATIO_16_9 -> if (cRatio > 16f / 9f) outW = (containerH * 16f / 9f).toInt() else outH = (containerW * 9f / 16f).toInt()
                AspectMode.RATIO_4_3 -> if (cRatio > 4f / 3f) outW = (containerH * 4f / 3f).toInt() else outH = (containerW * 3f / 4f).toInt()
                AspectMode.FILL -> if (vRatio > cRatio) outW = (containerH * vRatio).toInt() else outH = (containerW / vRatio).toInt()
                AspectMode.FIT -> if (vRatio > cRatio) outH = (containerW / vRatio).toInt() else outW = (containerH * vRatio).toInt()
            }
            surfaceView.layoutParams = FrameLayout.LayoutParams(outW, outH, Gravity.CENTER)
        }

        topBar.addView(IceUiKit.outlinedButton(activity, "Format", palette, accentColor = Color.WHITE) {
            aspectMode = AspectMode.entries[(aspectMode.ordinal + 1) % AspectMode.entries.size]
            resizeSurface()
            showHud("Format : ${aspectMode.label}")
        })
        topBar.addView(IceUiKit.hSpace(activity, 4))
        topBar.addView(IceUiKit.outlinedButton(activity, "Rot.", palette, accentColor = Color.WHITE) {
            isLandscape = !isLandscape
            activity.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        })
        topBar.addView(IceUiKit.hSpace(activity, 4))
        topBar.addView(IceUiKit.outlinedButton(activity, "Verr.", palette, accentColor = Color.WHITE) {
            isLocked = true
            hudLayer.visibility = View.GONE
            unlockBtn.visibility = View.VISIBLE
        })
        if (onAskAiAboutVideo != null) {
            topBar.addView(IceUiKit.hSpace(activity, 4))
            topBar.addView(IceUiKit.outlinedButton(activity, "IA", palette, accentColor = 0xFF7DD3FC.toInt()) {
                runCatching { mediaPlayer?.pause() }
                dialog.dismiss()
                onAskAiAboutVideo(item)
            })
        }
        topBar.addView(IceUiKit.hSpace(activity, 4))
        topBar.addView(IceUiKit.primaryButton(activity, "✕", palette, fillColor = 0xFF334155.toInt(), textColor = Color.WHITE) {
            dialog.dismiss()
        })
        hudLayer.addView(topBar)

        // Bottom Controls
        val bottomDock = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xBB000000.toInt())
            val p = IceUiKit.dp(activity, 12)
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        }

        val speedRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val speedBtn = IceUiKit.outlinedButton(activity, "1.0×", palette, accentColor = Color.WHITE) {
            speedRow.visibility = if (speedRow.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        SPEED_STEPS.forEach { spd ->
            speedRow.addView(IceUiKit.chipButton(activity, "${spd}×", spd == 1.0f, palette) {
                playbackSpeed = spd
                speedBtn.text = "${spd}×"
                speedRow.visibility = View.GONE
                if (Build.VERSION.SDK_INT >= 23) {
                    mediaPlayer?.let { mp ->
                        runCatching {
                            val prm = mp.playbackParams
                            prm.speed = spd
                            mp.playbackParams = prm
                            if (!isPlaying) mp.pause()
                        }
                    }
                    showHud("Vitesse : ${spd}×")
                } else {
                    showHud("Vitesse variable requiert Android 6.0+")
                }
            })
            speedRow.addView(IceUiKit.hSpace(activity, 6))
        }
        val speedScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(speedRow)
        }
        bottomDock.addView(speedScroll)

        val seekRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        val posText = TextView(activity).apply { text = "0:00"; setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f) }
        val durText = TextView(activity).apply { text = "0:00"; setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f) }
        val seekBar = SeekBar(activity).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, prog: Int, fromUser: Boolean) {
                    if (fromUser) {
                        runCatching { mediaPlayer?.seekTo(prog) }
                        posText.text = formatDurationMs(prog)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        seekRow.addView(posText)
        seekRow.addView(seekBar)
        seekRow.addView(durText)
        bottomDock.addView(seekRow)
        bottomDock.addView(IceUiKit.space(activity, 6))

        fun seekBy(deltaMs: Int) {
            val mp = mediaPlayer ?: return
            if (durationMs <= 0) return
            val target = (runCatching { mp.currentPosition }.getOrDefault(0) + deltaMs).coerceIn(0, durationMs)
            runCatching { mp.seekTo(target) }
            seekBar.progress = target
            posText.text = formatDurationMs(target)
            showHud(if (deltaMs >= 0) "+${deltaMs / 1000}s" else "${deltaMs / 1000}s")
        }

        val playPauseBtn = IceUiKit.primaryButton(activity, "⏸", palette, fillColor = VLC_ORANGE, textColor = Color.BLACK) {
            val mp = mediaPlayer ?: return@primaryButton
            runCatching {
                if (isPlaying) {
                    mp.pause()
                    isPlaying = false
                } else {
                    mp.start()
                    isPlaying = true
                }
            }
        }
        val loopBtn = IceUiKit.outlinedButton(activity, "Boucle", palette, accentColor = Color.WHITE) {
            isLooping = !isLooping
            mediaPlayer?.isLooping = isLooping
            showHud(if (isLooping) "Boucle activée" else "Boucle désactivée")
        }

        val transport = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(speedBtn)
            addView(IceUiKit.hSpace(activity, 6))
            if (onPrevItem != null) {
                addView(IceUiKit.outlinedButton(activity, "⏮", palette, accentColor = Color.WHITE) {
                    dialog.dismiss(); onPrevItem()
                })
                addView(IceUiKit.hSpace(activity, 4))
            }
            addView(IceUiKit.outlinedButton(activity, "-10s", palette, accentColor = Color.WHITE) { seekBy(-10_000) })
            addView(IceUiKit.hSpace(activity, 6))
            addView(playPauseBtn)
            addView(IceUiKit.hSpace(activity, 6))
            addView(IceUiKit.outlinedButton(activity, "+10s", palette, accentColor = Color.WHITE) { seekBy(10_000) })
            if (onNextItem != null) {
                addView(IceUiKit.hSpace(activity, 4))
                addView(IceUiKit.outlinedButton(activity, "⏭", palette, accentColor = Color.WHITE) {
                    dialog.dismiss(); onNextItem()
                })
            }
            addView(IceUiKit.hSpace(activity, 6))
            addView(loopBtn)
        }
        bottomDock.addView(transport)
        hudLayer.addView(bottomDock)
        root.addView(hudLayer)

        // Ticker
        val ticker = object : Runnable {
            override fun run() {
                val mp = mediaPlayer
                if (mp != null && isPlaying) {
                    val pos = runCatching { mp.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
                    seekBar.progress = pos
                    posText.text = formatDurationMs(pos)
                    playPauseBtn.text = "⏸"
                } else {
                    playPauseBtn.text = "▶"
                }
                handler.postDelayed(this, 500L)
            }
        }
        handler.post(ticker)

        // Touch gestures: tap, double-tap, left brightness drag, right volume drag
        var downX = 0f
        var downY = 0f
        var lastY = 0f
        var isDragging = false
        var lastTapTime = 0L
        var lastTapX = 0f

        root.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x; downY = ev.y; lastY = ev.y; isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = lastY - ev.y
                    if (!isLocked && (abs(ev.y - downY) > 18f || isDragging)) {
                        isDragging = true
                        val h = v.height.coerceAtLeast(1)
                        val delta = dy / h
                        if (downX < v.width / 2f) {
                            brightnessLevel = (brightnessLevel + delta * 1.4f).coerceIn(0.05f, 1.0f)
                            activity.window?.let { win ->
                                val attrs = win.attributes
                                attrs.screenBrightness = brightnessLevel
                                win.attributes = attrs
                            }
                            showHud("Luminosité ${(brightnessLevel * 100).roundToInt()}%")
                        } else {
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val nextF = (curVol.toFloat() / maxVolume + delta * 1.4f).coerceIn(0f, 1f)
                            val nextVol = (nextF * maxVolume).roundToInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                            showHud("Volume ${(nextF * 100).roundToInt()}%")
                        }
                        lastY = ev.y
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        val now = System.currentTimeMillis()
                        if (!isLocked && durationMs > 0 && now - lastTapTime < 280L && abs(ev.x - lastTapX) < 120f) {
                            if (ev.x < v.width / 2f) seekBy(-10_000) else seekBy(10_000)
                            lastTapTime = 0L
                        } else {
                            lastTapTime = now
                            lastTapX = ev.x
                            controlsVisible = !controlsVisible
                            if (isLocked) {
                                unlockBtn.visibility = if (controlsVisible) View.VISIBLE else View.GONE
                            } else {
                                hudLayer.visibility = if (controlsVisible) View.VISIBLE else View.GONE
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }

        fun prepareMedia(holder: SurfaceHolder) {
            runCatching {
                mediaPlayer?.release()
                loadingPill.visibility = View.VISIBLE
                errorCard.visibility = View.GONE
                val mp = MediaPlayer().apply {
                    setDisplay(holder)
                    this.isLooping = isLooping
                    setOnPreparedListener { ready ->
                        loadingPill.visibility = View.GONE
                        errorCard.visibility = View.GONE
                        durationMs = ready.duration.coerceAtLeast(0)
                        if (durationMs > 0) {
                            seekRow.visibility = View.VISIBLE
                            seekBar.max = durationMs
                            durText.text = formatDurationMs(durationMs)
                        }
                        if (ready.videoWidth > 0 && ready.videoHeight > 0) {
                            videoW = ready.videoWidth
                            videoH = ready.videoHeight
                            resizeSurface()
                        }
                        if (playbackSpeed != 1.0f && Build.VERSION.SDK_INT >= 23) {
                            runCatching {
                                val p = ready.playbackParams
                                p.speed = playbackSpeed
                                ready.playbackParams = p
                            }
                        }
                        ready.start()
                        isPlaying = true
                    }
                    setOnVideoSizeChangedListener { _, w, ht ->
                        if (w > 0 && ht > 0) {
                            videoW = w; videoH = ht
                            resizeSurface()
                        }
                    }
                    setOnCompletionListener { if (!it.isLooping) isPlaying = false }
                    setOnInfoListener { _, what, _ ->
                        when (what) {
                            MediaPlayer.MEDIA_INFO_BUFFERING_START -> loadingPill.visibility = View.VISIBLE
                            MediaPlayer.MEDIA_INFO_BUFFERING_END -> loadingPill.visibility = View.GONE
                        }
                        false
                    }
                    setOnErrorListener { _, what, extra ->
                        loadingPill.visibility = View.GONE
                        isPlaying = false
                        errorLabel.text = "Impossible de lire ce média (code $what/$extra).\nEssayez un autre lien ou un fichier MP4/MP3 local."
                        errorCard.visibility = View.VISIBLE
                        true
                    }
                    val uri = localFile?.let { Uri.fromFile(it) } ?: Uri.parse(item.streamUrl.trim())
                    setDataSource(activity, uri)
                    prepareAsync()
                }
                mediaPlayer = mp
            }.onFailure { err ->
                loadingPill.visibility = View.GONE
                errorLabel.text = err.localizedMessage ?: "Source média invalide."
                errorCard.visibility = View.VISIBLE
            }
        }

        val retryBtn = IceUiKit.primaryButton(activity, "Réessayer", palette) {
            prepareMedia(surfaceView.holder)
        }
        errorCard.addView(IceUiKit.space(activity, 8))
        errorCard.addView(retryBtn)

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) = prepareMedia(h)
            override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) = resizeSurface()
            override fun surfaceDestroyed(h: SurfaceHolder) {
                runCatching { mediaPlayer?.release() }
                mediaPlayer = null
                isPlaying = false
            }
        })

        dialog.setOnDismissListener {
            handler.removeCallbacksAndMessages(null)
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            activity.requestedOrientation = initialOrientation
            activity.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = initialBrightness
                win.attributes = attrs
            }
            onDismiss()
        }

        dialog.setContentView(root)
        dialog.show()
    }

    private fun formatDurationMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val hrs = totalSec / 3600
        val min = (totalSec % 3600) / 60
        val sec = totalSec % 60
        return if (hrs > 0) "$hrs:${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
        else "$min:${sec.toString().padStart(2, '0')}"
    }
}
