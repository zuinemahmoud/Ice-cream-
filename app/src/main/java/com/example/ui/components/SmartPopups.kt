package com.example.ui.components

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.example.engine.AudioPlaybackState
import com.example.engine.MemorySnapshot
import com.example.engine.RoutingMode
import com.example.ui.AppDestination
import com.example.ui.theme.IcePalette
import com.example.ui.theme.ThemeMode

data class IslamicTextPopupData(
    val id: String,
    val header: String,
    val arabicText: String,
    val translatedText: String,
    val isFavorite: Boolean,
    val canPlayAudio: Boolean = false
)

object SmartPopups {

    private fun createStyledDialog(activity: Activity): Dialog {
        return Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(0))
        }
    }

    private fun attachCardContent(dialog: Dialog, activity: Activity, palette: IcePalette, content: LinearLayout) {
        val scroll = ScrollView(activity).apply {
            val outer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                val p = IceUiKit.dp(activity, 12)
                setPadding(p, p, p, p)
                val card = IceUiKit.card(activity, palette, elevated = false).apply {
                    addView(content)
                }
                addView(card)
            }
            addView(outer)
        }
        dialog.setContentView(scroll)
        val width = (activity.resources.displayMetrics.widthPixels * 0.92f).toInt()
            .coerceAtMost(IceUiKit.dp(activity, 560))
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showQuickActionsPopup(
        activity: Activity,
        palette: IcePalette,
        currentDest: AppDestination,
        memorySnapshot: MemorySnapshot,
        isOnline: Boolean,
        themeMode: ThemeMode,
        routingMode: RoutingMode,
        readerFontSizeSp: Int,
        downloadedBooksCount: Int,
        downloadedAudioCount: Int,
        lastReadSurahNumber: Int?,
        onNavigate: (AppDestination) -> Unit,
        onNewChat: () -> Unit,
        onCleanupRam: () -> Unit,
        onSelectTheme: (ThemeMode) -> Unit,
        onSelectRouting: (RoutingMode) -> Unit,
        onFontSizeChange: (Int) -> Unit,
        onOpenLastSurah: (Int) -> Unit,
        onOpenLocalMediaFile: () -> Unit
    ) {
        val dialog = createStyledDialog(activity)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        // Header
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val titleCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(IceUiKit.titleText(activity, "Accès rapides intelligents", palette, 17f))
                val netTxt = if (isOnline) "En ligne" else "Hors ligne"
                addView(IceUiKit.bodyText(activity, "$netTxt · ${memorySnapshot.availableRamMb} Mo libres", palette, muted = true, sp = 12.5f))
            }
            val closeBtn = IceUiKit.outlinedButton(activity, "Fermer", palette, testTag = "quick_actions_close_button") {
                dialog.dismiss()
            }
            addView(titleCol)
            addView(closeBtn)
        }
        root.addView(header)
        root.addView(IceUiKit.space(activity, 10))

        // Smart Contextual Suggestion
        val (sTitle, sSub, sBtn, sAccent, sAction) = when {
            memorySnapshot.lowMemoryFlag || memorySnapshot.availableRamMb < 140 -> SuggestionQuad(
                "Mémoire vive basse (${memorySnapshot.availableRamMb} Mo)",
                "Libérez la mémoire avant d'ouvrir un grand livre ou l'IA.",
                "Libérer",
                palette.error
            ) { onCleanupRam(); dialog.dismiss() }
            !isOnline && (downloadedBooksCount > 0 || downloadedAudioCount > 0) -> SuggestionQuad(
                "Mode hors ligne prêt",
                "$downloadedBooksCount livres et $downloadedAudioCount audios sans Wi-Fi.",
                "Ouvrir",
                palette.localAccent
            ) { dialog.dismiss(); onNavigate(AppDestination.LIBRARY) }
            lastReadSurahNumber != null && currentDest != AppDestination.LIBRARY -> SuggestionQuad(
                "Reprendre la lecture du Coran",
                "Dernière sourate consultée : n° $lastReadSurahNumber",
                "Lire",
                palette.localAccent
            ) { dialog.dismiss(); onOpenLastSurah(lastReadSurahNumber) }
            else -> SuggestionQuad(
                "Assistant rapide prêt",
                "Posez une question, traduisez ou écoutez une radio en direct.",
                "Chat IA",
                palette.cloudAccent
            ) { dialog.dismiss(); onNewChat() }
        }

        val suggestCard = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = IceUiKit.dp(activity, 12)
            setPadding(pad, pad, pad, pad)
            setBackgroundDrawableCompat(
                IceUiKit.roundedBox(
                    IceUiKit.blendAlpha(sAccent, 0.14f),
                    IceUiKit.dp(activity, 14),
                    IceUiKit.dp(activity, 1),
                    IceUiKit.blendAlpha(sAccent, 0.45f)
                )
            )
            val txtCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = IceUiKit.dp(activity, 8)
                }
                addView(IceUiKit.titleText(activity, sTitle, palette, 14.5f))
                addView(IceUiKit.bodyText(activity, sSub, palette, muted = true, sp = 12.5f))
            }
            addView(txtCol)
            addView(IceUiKit.primaryButton(activity, sBtn, palette, fillColor = sAccent) { sAction() })
        }
        root.addView(suggestCard)
        root.addView(IceUiKit.space(activity, 10))

        // RAM Gauge
        root.addView(
            IceUiKit.bodyText(
                activity,
                "Mémoire (${memorySnapshot.headroomLabel}) : ${memorySnapshot.availableRamMb} / ${memorySnapshot.totalRamMb} Mo libres",
                palette,
                muted = true,
                sp = 12.5f
            )
        )
        root.addView(IceUiKit.space(activity, 4))
        root.addView(
            IceUiKit.lowRamProgressBar(
                activity,
                memorySnapshot.usedRamRatio,
                if (memorySnapshot.availableRamMb < 140) palette.error else palette.localAccent,
                palette.surfaceHigh
            )
        )
        root.addView(IceUiKit.space(activity, 12))

        // Quick Action Grid (2 rows x 3 cols)
        root.addView(IceUiKit.titleText(activity, "Actions instantanées", palette, 14.5f))
        root.addView(IceUiKit.space(activity, 6))
        val tiles = listOf(
            "Coran & Hadith" to { dialog.dismiss(); onNavigate(AppDestination.LIBRARY) },
            "Médias & Vidéo" to { dialog.dismiss(); onNavigate(AppDestination.AUDIO) },
            "Nouveau Chat" to { dialog.dismiss(); onNewChat() },
            "Libérer RAM" to { onCleanupRam() },
            "Historique" to { dialog.dismiss(); onNavigate(AppDestination.HISTORY) },
            "Fichier VLC" to { dialog.dismiss(); onOpenLocalMediaFile() }
        )
        tiles.chunked(3).forEach { rowItems ->
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            rowItems.forEachIndexed { idx, (lbl, act) ->
                val btn = IceUiKit.outlinedButton(activity, lbl, palette) { act() }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) leftMargin = IceUiKit.dp(activity, 6)
                    }
                }
                row.addView(btn)
            }
            root.addView(row)
            root.addView(IceUiKit.space(activity, 6))
        }

        root.addView(IceUiKit.divider(activity, palette))
        root.addView(IceUiKit.titleText(activity, "Thème instantané (10 thèmes)", palette, 14.5f))
        root.addView(IceUiKit.space(activity, 6))
        root.addView(IceUiKit.themeSwatchesRow(activity, themeMode, palette) { m ->
            onSelectTheme(m)
            dialog.dismiss()
        })
        root.addView(IceUiKit.space(activity, 10))

        // Live Reader Font Size SeekBar
        val fontLabel = IceUiKit.bodyText(activity, "Taille de lecture : $readerFontSizeSp sp", palette, sp = 13.5f)
        root.addView(fontLabel)
        val seek = SeekBar(activity).apply {
            max = 12 // 14..26
            progress = (readerFontSizeSp - 14).coerceIn(0, 12)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val spVal = 14 + p
                    fontLabel.text = "Taille de lecture : $spVal sp"
                    if (fromUser) onFontSizeChange(spVal)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seek)
        root.addView(IceUiKit.space(activity, 8))

        // Routing Chips
        root.addView(IceUiKit.titleText(activity, "Mode moteur IA", palette, 14.5f))
        root.addView(IceUiKit.space(activity, 6))
        val routeScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val routeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        RoutingMode.entries.forEach { mode ->
            routeRow.addView(IceUiKit.chipButton(activity, mode.label, mode == routingMode, palette) {
                onSelectRouting(mode)
                dialog.dismiss()
            })
            routeRow.addView(IceUiKit.hSpace(activity, 6))
        }
        routeScroll.addView(routeRow)
        root.addView(routeScroll)
        root.addView(IceUiKit.space(activity, 10))

        root.addView(IceUiKit.outlinedButton(activity, "Tous les réglages", palette) {
            dialog.dismiss()
            onNavigate(AppDestination.SETTINGS)
        })

        attachCardContent(dialog, activity, palette, root)
        dialog.show()
    }

    fun showIslamicTextActionPopup(
        activity: Activity,
        palette: IcePalette,
        data: IslamicTextPopupData,
        onExplainAi: () -> Unit,
        onSummarizeAi: () -> Unit,
        onTranslateAi: () -> Unit,
        onPlayAudio: (() -> Unit)?,
        onSpeakTts: (() -> Unit)?,
        onCopy: () -> Unit,
        onShare: () -> Unit,
        onToggleFavorite: () -> Unit
    ) {
        val dialog = createStyledDialog(activity)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IceUiKit.titleText(activity, data.header, palette, 16f).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.outlinedButton(activity, if (data.isFavorite) "★ Favori" else "☆ Favori", palette) {
                onToggleFavorite()
                dialog.dismiss()
            })
        }
        root.addView(topRow)
        root.addView(IceUiKit.space(activity, 8))

        if (data.arabicText.isNotBlank()) {
            val preview = data.arabicText.take(220) + if (data.arabicText.length > 220) "…" else ""
            root.addView(IceUiKit.bodyText(activity, preview, palette, sp = 15f))
            root.addView(IceUiKit.space(activity, 6))
        }
        root.addView(IceUiKit.divider(activity, palette))

        val actions = mutableListOf(
            "Expliquer (Tafsir / Contexte IA)" to { dialog.dismiss(); onExplainAi() },
            "Résumer la leçon pratique (IA)" to { dialog.dismiss(); onSummarizeAi() },
            "Traduire & clarifier (IA)" to { dialog.dismiss(); onTranslateAi() }
        )
        if (data.canPlayAudio && onPlayAudio != null) {
            actions.add("Écouter la récitation audio" to { dialog.dismiss(); onPlayAudio() })
        }
        if (onSpeakTts != null) {
            actions.add("Lire à voix haute (TTS)" to { dialog.dismiss(); onSpeakTts() })
        }
        actions.forEach { (lbl, act) ->
            root.addView(IceUiKit.outlinedButton(activity, lbl, palette) { act() })
            root.addView(IceUiKit.space(activity, 6))
        }

        val bottom = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(IceUiKit.outlinedButton(activity, "Copier", palette) { onCopy(); dialog.dismiss() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.outlinedButton(activity, "Partager", palette) { onShare(); dialog.dismiss() }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.primaryButton(activity, "Fermer", palette) { dialog.dismiss() })
        }
        root.addView(bottom)

        attachCardContent(dialog, activity, palette, root)
        dialog.show()
    }

    fun showAudioQuickControlsPopup(
        activity: Activity,
        palette: IcePalette,
        playback: AudioPlaybackState,
        onTogglePlayPause: () -> Unit,
        onSkipBy: (Int) -> Unit,
        onSeek: (Int) -> Unit,
        onRetry: () -> Unit,
        onSetSleepTimer: (Int) -> Unit,
        onStop: () -> Unit
    ) {
        val item = playback.currentItem ?: return
        val dialog = createStyledDialog(activity)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        root.addView(IceUiKit.titleText(activity, item.title, palette, 16f))
        val sub = when {
            playback.errorMessage != null -> playback.errorMessage
            playback.isOfflineFile -> "Lecture hors ligne · ${item.sourceName}"
            else -> "Streaming HTTPS · ${item.sourceName}"
        }
        root.addView(IceUiKit.bodyText(activity, sub, palette, muted = playback.errorMessage == null, sp = 12.5f))
        root.addView(IceUiKit.space(activity, 10))

        if (playback.durationMs > 0) {
            val timeLbl = IceUiKit.bodyText(
                activity,
                "${formatTimeMs(playback.positionMs)} / ${formatTimeMs(playback.durationMs)}",
                palette,
                muted = true,
                sp = 12f
            )
            root.addView(timeLbl)
            val sb = SeekBar(activity).apply {
                max = playback.durationMs
                progress = playback.positionMs.coerceIn(0, playback.durationMs)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            onSeek(p)
                            timeLbl.text = "${formatTimeMs(p)} / ${formatTimeMs(playback.durationMs)}"
                        }
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            root.addView(sb)
            root.addView(IceUiKit.space(activity, 8))
        }

        val transport = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(IceUiKit.outlinedButton(activity, "-15s", palette) { onSkipBy(-15_000) })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.primaryButton(activity, if (playback.isPlaying) "Pause" else "Écouter", palette) {
                onTogglePlayPause()
                dialog.dismiss()
            })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.outlinedButton(activity, "+15s", palette) { onSkipBy(15_000) })
        }
        root.addView(transport)
        root.addView(IceUiKit.space(activity, 8))

        if (playback.errorMessage != null) {
            root.addView(IceUiKit.outlinedButton(activity, "Réessayer la connexion", palette) {
                onRetry(); dialog.dismiss()
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        root.addView(IceUiKit.divider(activity, palette))
        val sleepText = if (playback.sleepRemainingSeconds > 0) {
            "Minuteur de nuit : ${playback.sleepRemainingSeconds / 60}:${(playback.sleepRemainingSeconds % 60).toString().padStart(2, '0')}"
        } else {
            "Minuteur d'arrêt nocturne"
        }
        root.addView(IceUiKit.titleText(activity, sleepText, palette, 14.5f))
        root.addView(IceUiKit.space(activity, 6))

        val sleepRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0 to "Off", 10 to "10m", 20 to "20m", 30 to "30m", 60 to "60m").forEach { (m, lbl) ->
            val active = if (m == 0) playback.sleepRemainingSeconds == 0
            else playback.sleepRemainingSeconds in ((m - 10) * 60 + 1)..(m * 60)
            sleepRow.addView(IceUiKit.chipButton(activity, lbl, active, palette) {
                onSetSleepTimer(m)
                dialog.dismiss()
            })
            sleepRow.addView(IceUiKit.hSpace(activity, 4))
        }
        val sleepScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(sleepRow)
        }
        root.addView(sleepScroll)
        root.addView(IceUiKit.space(activity, 10))

        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(IceUiKit.outlinedButton(activity, "Arrêter lecture", palette, accentColor = palette.error) {
                onStop(); dialog.dismiss()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.primaryButton(activity, "Fermer", palette) { dialog.dismiss() })
        }
        root.addView(footer)

        attachCardContent(dialog, activity, palette, root)
        dialog.show()
    }

    fun showReaderComfortPopup(
        activity: Activity,
        palette: IcePalette,
        themeMode: ThemeMode,
        fontSizeSp: Int,
        showTranslation: Boolean,
        onSelectTheme: (ThemeMode) -> Unit,
        onFontSizeChange: (Int) -> Unit,
        onToggleTranslation: (Boolean) -> Unit
    ) {
        val dialog = createStyledDialog(activity)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        root.addView(IceUiKit.titleText(activity, "Confort de lecture & Thèmes", palette, 16f))
        root.addView(IceUiKit.space(activity, 8))
        root.addView(IceUiKit.themeSwatchesRow(activity, themeMode, palette) { m ->
            onSelectTheme(m)
            dialog.dismiss()
        })
        root.addView(IceUiKit.space(activity, 10))

        val sizeLbl = IceUiKit.bodyText(activity, "Taille du texte : $fontSizeSp sp", palette, sp = 14f)
        root.addView(sizeLbl)
        root.addView(SeekBar(activity).apply {
            max = 12
            progress = (fontSizeSp - 14).coerceIn(0, 12)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 14 + p
                    sizeLbl.text = "Taille du texte : $v sp"
                    if (fromUser) onFontSizeChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        root.addView(IceUiKit.switchRow(activity, "Afficher la traduction française", "", showTranslation, palette, onToggleTranslation))
        root.addView(IceUiKit.space(activity, 8))
        root.addView(IceUiKit.primaryButton(activity, "Terminé", palette) { dialog.dismiss() })

        attachCardContent(dialog, activity, palette, root)
        dialog.show()
    }

    private fun formatTimeMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        return "${totalSec / 60}:${(totalSec % 60).toString().padStart(2, '0')}"
    }

    private data class SuggestionQuad(
        val title: String,
        val sub: String,
        val btn: String,
        val accent: Int,
        val action: () -> Unit
    )
}
