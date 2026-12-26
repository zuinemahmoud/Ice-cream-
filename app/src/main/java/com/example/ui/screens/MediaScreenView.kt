package com.example.ui.screens

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.example.data.local.AudioItemEntity
import com.example.ui.IceController
import com.example.ui.LibraryController
import com.example.ui.components.IceUiKit
import com.example.ui.components.SmartPopups
import com.example.ui.theme.IcePalette

object MediaScreenView {

    private var podcastQuery = "islam seerah"
    private var rssUrl = ""
    private var storiesQuery = "histoires prophetes"
    private var videoQuery = "quran islam lecture"
    private var customMediaTitle = ""
    private var customMediaUrl = ""

    fun build(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController,
        onOpenLocalPicker: () -> Unit
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val activeTab = library.selectedMediaTab.value
        val status = library.status.value
        val playback = library.playbackState.value
        val allItems = library.audioItems.value

        // Header
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IceUiKit.titleText(activity, "Médias · Radio, Podcast & Vidéo VLC", palette, 17.5f).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.outlinedButton(activity, "📂 Fichier", palette) { onOpenLocalPicker() })
        }
        root.addView(header)
        root.addView(IceUiKit.space(activity, 8))

        // 5 Sub-tabs
        val tabScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val tabRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Radios", "Podcasts", "Vidéos & TV", "Récits & Coran", "Hors ligne").forEachIndexed { idx, lbl ->
            tabRow.addView(IceUiKit.chipButton(activity, lbl, idx == activeTab, palette) {
                library.selectMediaTab(idx)
            })
            tabRow.addView(IceUiKit.hSpace(activity, 6))
        }
        tabScroll.addView(tabRow)
        root.addView(tabScroll)
        root.addView(IceUiKit.space(activity, 8))

        if (status.statusMessage.isNotBlank()) {
            root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
                addView(
                    IceUiKit.bodyText(
                        activity,
                        status.statusMessage,
                        palette.copy(onBackground = if (status.isError) palette.error else palette.onBackground),
                        sp = 13f
                    )
                )
                if (status.downloadingAudioId != null && status.downloadProgressPct > 0) {
                    addView(IceUiKit.space(activity, 6))
                    addView(IceUiKit.lowRamProgressBar(activity, status.downloadProgressPct / 100f, palette.primary, palette.surfaceHigh))
                }
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        // Now Playing Summary Card
        playback.currentItem?.let { cur ->
            val npCard = IceUiKit.card(activity, palette, elevated = true).apply {
                val top = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(IceUiKit.titleText(activity, cur.title, palette, 14.5f))
                        val st = playback.errorMessage ?: if (playback.isPreparing) "Chargement du flux…"
                        else if (playback.isOfflineFile) "Lecture hors ligne · ${cur.sourceName}"
                        else "Streaming · ${cur.sourceName}"
                        addView(IceUiKit.bodyText(activity, st, palette, muted = playback.errorMessage == null, sp = 12f))
                    }
                    addView(col)
                    addView(IceUiKit.primaryButton(activity, if (playback.isPlaying) "Pause" else "Écouter", palette) {
                        library.audioManager.togglePlayPause()
                    })
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Contrôles", palette) {
                        SmartPopups.showAudioQuickControlsPopup(
                            activity, palette, playback,
                            onTogglePlayPause = { library.audioManager.togglePlayPause() },
                            onSkipBy = { library.audioManager.skipBy(it) },
                            onSeek = { library.audioManager.seekTo(it) },
                            onRetry = { library.audioManager.retryCurrent() },
                            onSetSleepTimer = { library.audioManager.setSleepTimerMinutes(it) },
                            onStop = { library.audioManager.stop() }
                        )
                    })
                }
                addView(top)
            }
            root.addView(npCard)
            root.addView(IceUiKit.space(activity, 8))
        }

        val itemsToShow = when (activeTab) {
            0 -> {
                root.addView(IceUiKit.card(activity, palette).apply {
                    addView(IceUiKit.titleText(activity, "Radios islamiques en direct (MP3Quran)", palette, 14.5f))
                    addView(IceUiKit.space(activity, 6))
                    addView(IceUiKit.primaryButton(activity, if (status.isLoadingAudio) "Chargement…" else "Actualiser les radios", palette) {
                        library.loadIslamicRadios()
                    })
                })
                root.addView(IceUiKit.space(activity, 8))
                allItems.filter { it.category == "RADIO" }
            }
            1 -> {
                root.addView(IceUiKit.card(activity, palette).apply {
                    addView(IceUiKit.titleText(activity, "Recherche de Podcasts (iTunes / RSS)", palette, 14.5f))
                    addView(IceUiKit.space(activity, 6))
                    val qEdit = IceUiKit.editText(activity, podcastQuery, "Rechercher podcast…", palette)
                    addView(qEdit)
                    addView(IceUiKit.space(activity, 6))
                    val rEdit = IceUiKit.editText(activity, rssUrl, "Ou URL flux RSS HTTPS directe…", palette)
                    addView(rEdit)
                    addView(IceUiKit.space(activity, 6))
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(IceUiKit.primaryButton(activity, "Chercher", palette) {
                            podcastQuery = qEdit.text.toString()
                            library.searchPodcasts(podcastQuery)
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "Lire RSS", palette) {
                            rssUrl = rEdit.text.toString()
                            if (rssUrl.startsWith("https://")) library.loadPodcastFeed(rssUrl, "Podcast RSS")
                            else library.loadPodcastFeed()
                        })
                    }
                    addView(row)
                })
                root.addView(IceUiKit.space(activity, 8))

                library.podcastSearchResults.value.forEach { hit ->
                    root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
                        addView(IceUiKit.titleText(activity, hit.title, palette, 14f))
                        addView(IceUiKit.bodyText(activity, "${hit.author} · ${hit.episodeCount} épisodes", palette, muted = true, sp = 12f))
                        addView(IceUiKit.space(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "Charger les épisodes RSS", palette) {
                            library.loadPodcastFeed(hit.feedUrl, hit.title)
                        })
                    })
                    root.addView(IceUiKit.space(activity, 6))
                }
                allItems.filter { it.category == "PODCAST" }
            }
            2 -> {
                root.addView(IceUiKit.card(activity, palette).apply {
                    addView(IceUiKit.titleText(activity, "Vidéos MP4, Chaînes TV & Lecteur VLC", palette, 14.5f))
                    addView(IceUiKit.space(activity, 6))
                    val vEdit = IceUiKit.editText(activity, videoQuery, "Rechercher vidéos Archive.org (MP4)…", palette)
                    addView(vEdit)
                    addView(IceUiKit.space(activity, 6))
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(IceUiKit.primaryButton(activity, "TV Direct", palette) { library.loadLiveTvVideos() }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "Archive MP4", palette) {
                            videoQuery = vEdit.text.toString()
                            library.searchVideos(videoQuery)
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "📂 Local", palette) { onOpenLocalPicker() })
                    }
                    addView(row)
                })
                root.addView(IceUiKit.space(activity, 8))
                allItems.filter { it.category == "VIDEO" || it.category == "VIDEO_LIVE" }
            }
            3 -> {
                root.addView(IceUiKit.card(activity, palette).apply {
                    addView(IceUiKit.titleText(activity, "Récits islamiques & Récitations Coran MP3", palette, 14.5f))
                    addView(IceUiKit.space(activity, 6))
                    val sEdit = IceUiKit.editText(activity, storiesQuery, "Rechercher récits (prophetes, seerah)…", palette)
                    addView(sEdit)
                    addView(IceUiKit.space(activity, 6))
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(IceUiKit.primaryButton(activity, "Coran MP3", palette) { library.loadQuranAudioCatalog() }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "Chercher Récits", palette) {
                            storiesQuery = sEdit.text.toString()
                            library.searchStoriesAudio(storiesQuery)
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    }
                    addView(row)
                })
                root.addView(IceUiKit.space(activity, 8))
                allItems.filter { it.category == "HISTOIRE" || it.category == "CORAN_AUDIO" }
            }
            else -> allItems.filter { it.isDownloaded }
        }

        // Custom HTTPS URL quick add on tabs 0..3
        if (activeTab in 0..3) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.titleText(activity, "Ajouter une source HTTPS personnalisée", palette, 14f))
                addView(IceUiKit.space(activity, 4))
                val tEdit = IceUiKit.editText(activity, customMediaTitle, "Titre", palette)
                val uEdit = IceUiKit.editText(activity, customMediaUrl, "https://... (.mp3, .mp4, .m3u8)", palette)
                addView(tEdit)
                addView(IceUiKit.space(activity, 4))
                addView(uEdit)
                addView(IceUiKit.space(activity, 6))
                addView(IceUiKit.outlinedButton(activity, "Ajouter au catalogue", palette) {
                    customMediaTitle = tEdit.text.toString()
                    customMediaUrl = uEdit.text.toString()
                    val cat = when (activeTab) {
                        0 -> "RADIO"
                        1 -> "PODCAST"
                        2 -> "VIDEO"
                        else -> "HISTOIRE"
                    }
                    library.addCustomAudio(customMediaTitle, customMediaUrl, cat)
                })
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        if (itemsToShow.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.bodyText(activity, "Aucun média dans cette catégorie pour le moment.", palette, muted = true))
            })
        } else {
            itemsToShow.forEach { item ->
                root.addView(buildMediaItemCard(activity, palette, ice, library, item, status.downloadingAudioId == item.id, status.downloadProgressPct))
                root.addView(IceUiKit.space(activity, 8))
            }
        }

        return root
    }

    private fun buildMediaItemCard(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController,
        item: AudioItemEntity,
        isDownloadingThis: Boolean,
        pct: Int
    ): View {
        val isVideo = item.category == "VIDEO" || item.category == "VIDEO_LIVE"
        val isLive = item.category == "RADIO" || item.category == "VIDEO_LIVE"
        return IceUiKit.card(activity, palette).apply {
            val top = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(IceUiKit.titleText(activity, item.title, palette, 14.5f))
                    addView(IceUiKit.bodyText(activity, "${item.subtitle} · ${item.sourceName} · ${item.durationLabel}", palette, muted = true, sp = 12f))
                }
                addView(col)
                if (item.isDownloaded) {
                    addView(IceUiKit.badge(activity, "Hors ligne", IceUiKit.blendAlpha(palette.localAccent, 0.16f), palette.localAccent))
                }
            }
            addView(top)
            addView(IceUiKit.space(activity, 8))
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(IceUiKit.primaryButton(activity, if (isVideo) "▶ Lecteur VLC" else "▶ Écouter", palette) {
                    if (isVideo) library.openVideoPlayer(item) else library.audioManager.playItem(item)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (!isLive) {
                    addView(IceUiKit.hSpace(activity, 6))
                    if (item.isDownloaded) {
                        addView(IceUiKit.outlinedButton(activity, "Supprimer", palette, accentColor = palette.error) {
                            library.removeOfflineAudio(item)
                        })
                    } else {
                        val lbl = if (isDownloadingThis) "$pct%" else "Télécharger"
                        addView(IceUiKit.outlinedButton(activity, lbl, palette) {
                            library.downloadAudioOffline(item)
                        })
                    }
                }
                addView(IceUiKit.hSpace(activity, 6))
                addView(IceUiKit.outlinedButton(activity, "IA", palette) {
                    ice.askAiPrompt("Résume ou explique le thème islamique/éducatif lié à ce média : « ${item.title} » (${item.subtitle}, source : ${item.sourceName}).")
                })
            }
            addView(btnRow)
        }
    }
}
