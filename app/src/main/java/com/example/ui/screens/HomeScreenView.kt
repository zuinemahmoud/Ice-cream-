package com.example.ui.screens

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.example.R
import com.example.ui.AppDestination
import com.example.ui.IceController
import com.example.ui.LibraryController
import com.example.ui.components.IceUiKit
import com.example.ui.theme.IcePalette

object HomeScreenView {

    fun build(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController,
        onQuickActions: () -> Unit,
        onOpenLocalPicker: () -> Unit
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val pad = IceUiKit.dp(activity, 14)
            setPadding(pad, pad, pad, pad)
        }

        val settings = ice.settings.value
        val mem = ice.memorySnapshot.value
        val online = ice.isOnline.value
        val providers = ice.providers.value
        val activeProviders = providers.filter { it.enabled }.sortedBy { it.priority }
        val surahs = library.surahs.value
        val downloadedBooks = library.downloadedBooks.value
        val audioItems = library.audioItems.value
        val playback = library.playbackState.value

        // Hero Banner Card with low-RAM RGB_565 image
        val heroCard = IceUiKit.card(activity, palette, elevated = false).apply {
            val heroImgFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    IceUiKit.dp(activity, 132)
                )
                val iv = IceUiKit.loadLowRamImage(
                    activity,
                    R.drawable.img_ice_hero_banner_1798094440986,
                    targetWidthDp = 420,
                    targetHeightDp = 140
                ).apply {
                    contentDescription = "Bannière ICE AI Hybrid"
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                addView(iv)
                val overlay = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.BOTTOM
                    setBackgroundColor(0x99080E1A.toInt())
                    val p = IceUiKit.dp(activity, 12)
                    setPadding(p, p, p, p)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addView(IceUiKit.titleText(activity, "ICE AI Hybrid · GT-P7500", palette.copy(onBackground = 0xFFFFFFFF.toInt()), 18f))
                    addView(
                        IceUiKit.bodyText(
                            activity,
                            "Android 4.0.1–4.0.4 · 500 Mo RAM · Bibliothèque, Médias VLC & IA",
                            palette.copy(onSurfaceVariant = 0xFFE2E8F0.toInt()),
                            muted = true,
                            sp = 12.5f
                        )
                    )
                }
                addView(overlay)
            }
            addView(heroImgFrame)
            addView(IceUiKit.space(activity, 10))

            val quickRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(
                    IceUiKit.primaryButton(activity, "Nouveau Chat", palette, testTag = "home_new_chat_btn") {
                        ice.startNewChat()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
                addView(IceUiKit.hSpace(activity, 8))
                addView(
                    IceUiKit.outlinedButton(activity, "⚡ Accès rapides", palette, testTag = "home_quick_popup_btn") {
                        onQuickActions()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
            }
            addView(quickRow)
        }
        root.addView(heroCard)
        root.addView(IceUiKit.space(activity, 10))

        // 10-Theme Instant Swatches
        val themeCard = IceUiKit.card(activity, palette, elevated = false).apply {
            addView(IceUiKit.titleText(activity, "Thème d'interface (${settings.themeMode.label})", palette, 15f))
            addView(IceUiKit.bodyText(activity, "10 modes : Nuit, Noir OLED, Émeraude, Océan, Minuit, Blanc, Sépia, Sable, Ardoise, Système", palette, muted = true, sp = 12f))
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.themeSwatchesRow(activity, settings.themeMode, palette) { mode ->
                ice.updateThemeMode(mode)
            })
        }
        root.addView(themeCard)
        root.addView(IceUiKit.space(activity, 10))

        // Media Quick Strip
        val radiosCount = audioItems.count { it.category == "RADIO" }
        val podcastsCount = audioItems.count { it.category == "PODCAST" || it.category == "HISTOIRE" }
        val videosCount = audioItems.count { it.category == "VIDEO" || it.category == "VIDEO_LIVE" }
        val offlineAudioCount = audioItems.count { it.isDownloaded }

        val mediaStripCard = IceUiKit.card(activity, palette, elevated = true).apply {
            addView(IceUiKit.titleText(activity, "Médias · Radio, Podcast & Vidéo VLC", palette, 15f))
            addView(
                IceUiKit.bodyText(
                    activity,
                    "$radiosCount radios · $podcastsCount podcasts/récits · $videosCount vidéos · $offlineAudioCount hors ligne",
                    palette,
                    muted = true,
                    sp = 12.5f
                )
            )
            addView(IceUiKit.space(activity, 8))
            val hScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
            val stripRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val mediaShortcuts = listOf(
                "📻 Radios" to { library.selectMediaTab(0); ice.navigate(AppDestination.AUDIO) },
                "🎙 Podcasts" to { library.selectMediaTab(1); ice.navigate(AppDestination.AUDIO) },
                "🎬 Vidéos VLC" to { library.selectMediaTab(2); ice.navigate(AppDestination.AUDIO) },
                "📂 Ouvrir MP4/MP3" to onOpenLocalPicker,
                "🔊 Coran MP3" to { library.selectMediaTab(3); ice.navigate(AppDestination.AUDIO) }
            )
            mediaShortcuts.forEach { (lbl, act) ->
                stripRow.addView(IceUiKit.outlinedButton(activity, lbl, palette) { act() })
                stripRow.addView(IceUiKit.hSpace(activity, 6))
            }
            hScroll.addView(stripRow)
            addView(hScroll)

            if (playback.currentItem != null) {
                addView(IceUiKit.space(activity, 8))
                addView(
                    IceUiKit.bodyText(
                        activity,
                        "Lecture : ${playback.currentItem.title} (${if (playback.isPlaying) "En cours" else "En pause"})",
                        palette,
                        sp = 12.5f
                    )
                )
            }
        }
        root.addView(mediaStripCard)
        root.addView(IceUiKit.space(activity, 10))

        // Status Cards: Library + Cloud/RAM
        val statusCard = IceUiKit.card(activity, palette, elevated = false).apply {
            addView(IceUiKit.titleText(activity, "État système & Bibliothèque", palette, 15f))
            addView(IceUiKit.space(activity, 6))
            val netTxt = if (online) "Réseau connecté" else "Mode hors ligne"
            val cloudTxt = activeProviders.firstOrNull()?.let { "${it.name} (${it.modelId.ifBlank { "auto" }})" }
                ?: "Aucun fournisseur actif — mode hors ligne disponible"
            addView(IceUiKit.bodyText(activity, "• Réseau : $netTxt · Routage : ${settings.routingMode.label}", palette, sp = 13f))
            addView(IceUiKit.bodyText(activity, "• Cloud prioritaire : $cloudTxt", palette, muted = true, sp = 12.5f))
            addView(
                IceUiKit.bodyText(
                    activity,
                    "• Bibliothèque : ${surahs.count { it.isDownloaded }}/${surahs.size} sourates hors ligne · ${downloadedBooks.size} livres téléchargés",
                    palette,
                    muted = true,
                    sp = 12.5f
                )
            )
            addView(IceUiKit.space(activity, 8))
            addView(
                IceUiKit.bodyText(
                    activity,
                    "RAM (${mem.headroomLabel}) : ${mem.availableRamMb} / ${mem.totalRamMb} Mo libres · Heap JVM ${mem.heapUsedMb}/${mem.heapMaxMb} Mo",
                    palette,
                    muted = true,
                    sp = 12.5f
                )
            )
            addView(IceUiKit.space(activity, 4))
            addView(
                IceUiKit.lowRamProgressBar(
                    activity,
                    mem.usedRamRatio,
                    if (mem.availableRamMb < 140) palette.error else palette.localAccent,
                    palette.surfaceHigh
                )
            )
            addView(IceUiKit.space(activity, 8))
            val ramRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(
                    IceUiKit.outlinedButton(activity, "Libérer RAM", palette) { ice.triggerMemoryCleanup() }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
                addView(IceUiKit.hSpace(activity, 8))
                addView(
                    IceUiKit.outlinedButton(activity, "Diagnostic", palette) { ice.navigate(AppDestination.DIAGNOSTIC) }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
            }
            addView(ramRow)
        }
        root.addView(statusCard)
        root.addView(IceUiKit.space(activity, 10))

        // Navigation Grid (2 columns)
        val tiles = listOf(
            Triple("Bibliothèque Coran & Livres", "Coran, Hadith, Chamilia & Archive", AppDestination.LIBRARY),
            Triple("Médias Radio & Vidéo", "Radios, Podcasts, Live TV, VLC", AppDestination.AUDIO),
            Triple("Chat IA Hybride", "Cloud, Passerelle HTTPS & Hors ligne", AppDestination.CHAT),
            Triple("Historique", "${ice.conversationCount.value} conversations SQLite", AppDestination.HISTORY),
            Triple("Fournisseurs Cloud", "${activeProviders.size}/${providers.size} profils actifs", AppDestination.PROVIDERS),
            Triple("Découverte Modèles", "${ice.allModels.value.size} modèles listés", AppDestination.DISCOVERY),
            Triple("Moteur Local", "Compatibilité Tegra 2 & Hors ligne", AppDestination.LOCAL),
            Triple("Modules Utilitaires", "Traducteur, Rédaction, Recherche", AppDestination.MODULES),
            Triple("Diagnostic Complet", "Matériel, RAM, DNS, TLS & API", AppDestination.DIAGNOSTIC),
            Triple("Réglages & Voix", "TTS, STT, Thèmes & Mémoire 500 Mo", AppDestination.SETTINGS)
        )

        tiles.chunked(2).forEach { pair ->
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEachIndexed { idx, (title, sub, dest) ->
                val tileCard = IceUiKit.card(activity, palette, elevated = false).apply {
                    isClickable = true
                    isFocusable = true
                    minimumHeight = IceUiKit.dp(activity, 72)
                    contentDescription = title
                    setOnClickListener { ice.navigate(dest) }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) leftMargin = IceUiKit.dp(activity, 8)
                    }
                    addView(IceUiKit.titleText(activity, title, palette, 14f))
                    addView(IceUiKit.space(activity, 3))
                    addView(IceUiKit.bodyText(activity, sub, palette, muted = true, sp = 12f))
                }
                row.addView(tileCard)
            }
            root.addView(row)
            root.addView(IceUiKit.space(activity, 8))
        }

        return root
    }
}
