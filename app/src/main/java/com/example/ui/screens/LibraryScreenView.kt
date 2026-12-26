package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Toast
import com.example.data.local.FREE_LIBRARY_PORTALS
import com.example.data.network.SUPPORTED_HADITH_COLLECTIONS
import com.example.engine.VoiceLang
import com.example.ui.IceController
import com.example.ui.LibraryController
import com.example.ui.components.IceUiKit
import com.example.ui.components.IslamicTextPopupData
import com.example.ui.components.SmartPopups
import com.example.ui.theme.IcePalette

object LibraryScreenView {

    private var savedBookQuery = "islam"
    private var savedCustomBookTitle = ""
    private var savedCustomBookUrl = ""
    private var savedHadithSearch = ""
    private var savedSurahFilter = ""

    fun build(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController
    ): View {
        val reader = library.bookReader.value
        if (reader.book != null) {
            return buildBookReader(activity, palette, ice, library)
        }

        val activeSurah = library.selectedSurah.value
        if (activeSurah != null) {
            return buildSurahReader(activity, palette, ice, library)
        }

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val status = library.status.value
        val activeTab = library.selectedLibraryTab.value
        val ttsState = ice.ttsManager.state.value

        // Header + Comfort popup button
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IceUiKit.titleText(activity, "Bibliothèque & Savoir", palette, 18f).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.outlinedButton(activity, "⚙ Confort", palette) {
                val s = ice.settings.value
                SmartPopups.showReaderComfortPopup(
                    activity, palette, s.themeMode, s.readerFontSizeSp, s.showTranslation,
                    onSelectTheme = { ice.updateThemeMode(it) },
                    onFontSizeChange = { ice.updateReaderFontSize(it) },
                    onToggleTranslation = { ice.updateShowTranslation(it) }
                )
            })
        }
        root.addView(header)
        root.addView(IceUiKit.space(activity, 8))

        // 4 Sub-tabs
        val tabsScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val tabsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Coran", "Hadith", "Chamilia & Livres", "Hors ligne").forEachIndexed { idx, lbl ->
            tabsRow.addView(IceUiKit.chipButton(activity, lbl, idx == activeTab, palette) {
                library.selectLibraryTab(idx)
            })
            tabsRow.addView(IceUiKit.hSpace(activity, 6))
        }
        tabsScroll.addView(tabsRow)
        root.addView(tabsScroll)
        root.addView(IceUiKit.space(activity, 8))

        if (status.statusMessage.isNotBlank()) {
            val statusCard = IceUiKit.card(activity, palette, elevated = true).apply {
                addView(
                    IceUiKit.bodyText(
                        activity,
                        status.statusMessage,
                        palette.copy(onBackground = if (status.isError) palette.error else palette.onBackground),
                        sp = 13f
                    )
                )
                if (status.downloadingBookId != null && status.downloadProgressPct > 0) {
                    addView(IceUiKit.space(activity, 6))
                    addView(IceUiKit.lowRamProgressBar(activity, status.downloadProgressPct / 100f, palette.primary, palette.surfaceHigh))
                }
            }
            root.addView(statusCard)
            root.addView(IceUiKit.space(activity, 8))
        }

        if (ttsState.isSpeaking) {
            root.addView(IceUiKit.outlinedButton(activity, "⏹ Arrêter lecture vocale (TTS)", palette, accentColor = palette.error) {
                ice.stopTts()
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        when (activeTab) {
            0 -> buildQuranTab(activity, palette, ice, library, root)
            1 -> buildHadithTab(activity, palette, ice, library, root)
            2 -> buildBooksCatalogTab(activity, palette, library, root)
            else -> buildOfflineBooksTab(activity, palette, library, root)
        }

        return root
    }

    private fun buildQuranTab(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController,
        root: LinearLayout
    ) {
        val status = library.status.value
        val surahs = library.surahs.value
        val lastSurah = ice.settings.value.lastReadSurahNumber

        val controlsCard = IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Le Saint Coran (${surahs.count { it.isDownloaded }}/${surahs.size} hors ligne)", palette, 15f))
            addView(IceUiKit.space(activity, 6))
            val searchEdit = IceUiKit.editText(activity, savedSurahFilter, "Filtrer sourate (ex: Fatiha, Bakara, 36)…", palette)
            addView(searchEdit)
            addView(IceUiKit.space(activity, 6))
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(IceUiKit.outlinedButton(activity, "Filtrer", palette) {
                    savedSurahFilter = searchEdit.text.toString()
                    library.surahs.set(library.surahs.value) // trigger rebuild
                })
                addView(IceUiKit.hSpace(activity, 6))
                addView(IceUiKit.primaryButton(activity, if (status.isSyncingSurahs) "Synchro…" else "Charger les 114", palette) {
                    library.syncAllSurahs()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (lastSurah != null) {
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Reprendre #$lastSurah", palette) {
                        library.openSurahByNumber(lastSurah)
                    })
                }
            }
            addView(btnRow)
        }
        root.addView(controlsCard)
        root.addView(IceUiKit.space(activity, 8))

        val q = savedSurahFilter.trim().lowercase()
        val filtered = if (q.isEmpty()) surahs else surahs.filter {
            it.number.toString() == q ||
                it.transliteration.lowercase().contains(q) ||
                it.frenchName.lowercase().contains(q) ||
                it.arabicName.contains(q)
        }

        filtered.forEach { s ->
            val card = IceUiKit.card(activity, palette).apply {
                val topRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(IceUiKit.titleText(activity, "${s.number}. ${s.transliteration} · ${s.arabicName}", palette, 15f))
                        addView(IceUiKit.bodyText(activity, "${s.frenchName} · ${s.ayahsCount} versets · ${s.revelationType}", palette, muted = true, sp = 12.5f))
                    }
                    addView(col)
                    if (s.isDownloaded) {
                        addView(IceUiKit.badge(activity, "Hors ligne", IceUiKit.blendAlpha(palette.localAccent, 0.16f), palette.localAccent))
                    }
                }
                addView(topRow)
                addView(IceUiKit.space(activity, 6))
                val actions = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(IceUiKit.primaryButton(activity, "Lire", palette) {
                        ice.setLastReadSurah(s.number)
                        library.openSurah(s)
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(IceUiKit.hSpace(activity, 8))
                    val dlLabel = when {
                        status.downloadingSurahNumber == s.number -> "Téléchargement…"
                        s.isDownloaded -> "Actualiser"
                        else -> "Télécharger"
                    }
                    addView(IceUiKit.outlinedButton(activity, dlLabel, palette) {
                        library.downloadSurahOffline(s)
                    })
                }
                addView(actions)
            }
            root.addView(card)
            root.addView(IceUiKit.space(activity, 6))
        }
    }

    private fun buildSurahReader(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController
    ): View {
        val surah = library.selectedSurah.value ?: return LinearLayout(activity)
        val ayahs = library.selectedSurahAyahs.value
        val s = ice.settings.value

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IceUiKit.outlinedButton(activity, "← Sourates", palette) { library.closeSurah() })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.titleText(activity, "${surah.number}. ${surah.transliteration}", palette, 16f).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.outlinedButton(activity, "⚙ Texte", palette) {
                SmartPopups.showReaderComfortPopup(
                    activity, palette, s.themeMode, s.readerFontSizeSp, s.showTranslation,
                    onSelectTheme = { ice.updateThemeMode(it) },
                    onFontSizeChange = { ice.updateReaderFontSize(it) },
                    onToggleTranslation = { ice.updateShowTranslation(it) }
                )
            })
        }
        root.addView(bar)
        root.addView(IceUiKit.space(activity, 8))

        if (ayahs.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.bodyText(activity, "Chargement des versets de ${surah.transliteration}…", palette))
            })
        } else {
            ayahs.forEach { ayah ->
                val favKey = "ayah_${surah.number}_${ayah.numberInSurah}"
                val isFav = favKey in s.favorites
                val card = IceUiKit.card(activity, palette).apply {
                    val top = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(IceUiKit.badge(activity, "Verset ${ayah.numberInSurah}", palette.primaryContainer, palette.onPrimaryContainer))
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "▶ Audio", palette) {
                            library.playAyahAudio(ayah, surah.transliteration)
                        })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "🔊 TTS", palette) {
                            val spoken = if (s.showTranslation && ayah.frenchText.isNotBlank()) ayah.frenchText else ayah.arabicText
                            ice.speakText(spoken, favKey)
                        })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "⋮", palette) {
                            SmartPopups.showIslamicTextActionPopup(
                                activity, palette,
                                IslamicTextPopupData(
                                    id = favKey,
                                    header = "${surah.transliteration} · Verset ${ayah.numberInSurah}",
                                    arabicText = ayah.arabicText,
                                    translatedText = ayah.frenchText,
                                    isFavorite = isFav,
                                    canPlayAudio = ayah.audioUrl.startsWith("https://")
                                ),
                                onExplainAi = {
                                    ice.askAiPrompt("Explique le sens, le contexte (tafsir simplifié) et les enseignements de ce verset (${surah.transliteration} ${surah.number}:${ayah.numberInSurah}) :\n${ayah.arabicText}\n${ayah.frenchText}")
                                },
                                onSummarizeAi = {
                                    ice.askAiPrompt("Résume en 3 points pratiques le message de ${surah.transliteration} ${surah.number}:${ayah.numberInSurah} :\n${ayah.frenchText}")
                                },
                                onTranslateAi = {
                                    ice.askAiPrompt("Donne une traduction française fidèle et explique les mots-clés arabes de :\n${ayah.arabicText}")
                                },
                                onPlayAudio = { library.playAyahAudio(ayah, surah.transliteration) },
                                onSpeakTts = { ice.speakText(ayah.arabicText, "${favKey}_ar", VoiceLang.AR) },
                                onCopy = { copyText(activity, "${ayah.arabicText}\n${ayah.frenchText}") },
                                onShare = { shareText(activity, "${surah.transliteration} ${surah.number}:${ayah.numberInSurah}\n${ayah.arabicText}\n${ayah.frenchText}") },
                                onToggleFavorite = { ice.toggleFavorite(favKey) }
                            )
                        })
                    }
                    addView(top)
                    addView(IceUiKit.space(activity, 8))
                    addView(IceUiKit.bodyText(activity, ayah.arabicText, palette, sp = (s.readerFontSizeSp + 4).toFloat()).apply {
                        gravity = Gravity.RIGHT
                    })
                    if (s.showTranslation && ayah.frenchText.isNotBlank()) {
                        addView(IceUiKit.space(activity, 6))
                        addView(IceUiKit.bodyText(activity, ayah.frenchText, palette, muted = true, sp = s.readerFontSizeSp.toFloat()))
                    }
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 8))
            }
        }
        return root
    }

    private fun buildHadithTab(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController,
        root: LinearLayout
    ) {
        val status = library.status.value
        val s = ice.settings.value

        val colScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val colRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        SUPPORTED_HADITH_COLLECTIONS.forEach { col ->
            colRow.addView(IceUiKit.chipButton(activity, col.title, col.id == status.selectedHadithCollection, palette) {
                library.selectHadithCollection(col.id)
            })
            colRow.addView(IceUiKit.hSpace(activity, 6))
        }
        colScroll.addView(colRow)
        root.addView(colScroll)
        root.addView(IceUiKit.space(activity, 8))

        val toolCard = IceUiKit.card(activity, palette).apply {
            val searchEdit = IceUiKit.editText(activity, savedHadithSearch, "Rechercher hors ligne (ex: intention, prière, miséricorde)…", palette)
            addView(searchEdit)
            addView(IceUiKit.space(activity, 6))
            val btnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(IceUiKit.outlinedButton(activity, "Rechercher", palette) {
                    savedHadithSearch = searchEdit.text.toString()
                    library.searchHadithsLocal(savedHadithSearch)
                })
                addView(IceUiKit.hSpace(activity, 6))
                addView(IceUiKit.primaryButton(activity, if (status.isLoadingHadiths) "Chargement…" else "Télécharger chapitre", palette) {
                    library.fetchHadithsOnline(status.selectedHadithCollection, status.selectedHadithSection)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            addView(btnRow)
        }
        root.addView(toolCard)
        root.addView(IceUiKit.space(activity, 8))

        val list = if (savedHadithSearch.isNotBlank() && library.hadithSearchResults.value.isNotEmpty()) {
            library.hadithSearchResults.value
        } else {
            library.selectedCollectionHadiths.value
        }

        if (list.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.bodyText(activity, "Aucun hadith en cache pour ce filtre. Touchez « Télécharger chapitre » en ligne.", palette, muted = true))
            })
        } else {
            list.forEach { h ->
                val favKey = "hadith_${h.collectionId}_${h.hadithNumber}"
                val isFav = favKey in s.favorites
                val card = IceUiKit.card(activity, palette).apply {
                    val top = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(IceUiKit.titleText(activity, "${h.collectionTitle} #${h.hadithNumber}", palette, 14.5f).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        if (h.grade.isNotBlank()) {
                            addView(IceUiKit.badge(activity, h.grade, palette.secondaryContainer, palette.onSecondaryContainer))
                            addView(IceUiKit.hSpace(activity, 6))
                        }
                        addView(IceUiKit.outlinedButton(activity, "🔊", palette) {
                            ice.speakText(h.translatedText.ifBlank { h.arabicText }, favKey)
                        })
                        addView(IceUiKit.hSpace(activity, 4))
                        addView(IceUiKit.outlinedButton(activity, "⋮", palette) {
                            SmartPopups.showIslamicTextActionPopup(
                                activity, palette,
                                IslamicTextPopupData(favKey, "${h.collectionTitle} #${h.hadithNumber}", h.arabicText, h.translatedText, isFav),
                                onExplainAi = { ice.askAiPrompt("Explique ce hadith (${h.collectionTitle} #${h.hadithNumber}) et son enseignement :\n${h.arabicText}\n${h.translatedText}") },
                                onSummarizeAi = { ice.askAiPrompt("Résume la leçon morale de ce hadith :\n${h.translatedText}") },
                                onTranslateAi = { ice.askAiPrompt("Traduis et clarifie ce hadith en français :\n${h.arabicText}\n${h.translatedText}") },
                                onPlayAudio = null,
                                onSpeakTts = { ice.speakText(h.translatedText.ifBlank { h.arabicText }, favKey) },
                                onCopy = { copyText(activity, "${h.arabicText}\n${h.translatedText}") },
                                onShare = { shareText(activity, "${h.collectionTitle} #${h.hadithNumber}\n${h.arabicText}\n${h.translatedText}") },
                                onToggleFavorite = { ice.toggleFavorite(favKey) }
                            )
                        })
                    }
                    addView(top)
                    if (h.arabicText.isNotBlank()) {
                        addView(IceUiKit.space(activity, 6))
                        addView(IceUiKit.bodyText(activity, h.arabicText, palette, sp = s.readerFontSizeSp.toFloat()).apply {
                            gravity = Gravity.RIGHT
                        })
                    }
                    if (h.translatedText.isNotBlank()) {
                        addView(IceUiKit.space(activity, 6))
                        addView(IceUiKit.bodyText(activity, h.translatedText, palette, muted = true, sp = (s.readerFontSizeSp - 1).toFloat()))
                    }
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 8))
            }
        }
    }

    private fun buildBooksCatalogTab(
        activity: Activity,
        palette: IcePalette,
        library: LibraryController,
        root: LinearLayout
    ) {
        val status = library.status.value

        val searchCard = IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Recherche livres gratuits (Archive.org & Gutendex)", palette, 15f))
            addView(IceUiKit.space(activity, 6))
            val queryEdit = IceUiKit.editText(activity, savedBookQuery, "Mot-clé (ex: tafsīr, seerah, ghazali, ibn kathir)…", palette)
            addView(queryEdit)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.primaryButton(activity, if (status.isSearchingBooks) "Recherche…" else "Rechercher livres gratuits", palette) {
                savedBookQuery = queryEdit.text.toString()
                library.searchFreeBooks(savedBookQuery, includeGutendex = true)
            })
        }
        root.addView(searchCard)
        root.addView(IceUiKit.space(activity, 8))

        val importCard = IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Importer un livre via lien HTTPS (Chamilia / Waqfeya / TXT)", palette, 14.5f))
            addView(IceUiKit.space(activity, 6))
            val titleEdit = IceUiKit.editText(activity, savedCustomBookTitle, "Titre du livre", palette)
            val urlEdit = IceUiKit.editText(activity, savedCustomBookUrl, "https://... (.txt, .epub, .pdf)", palette)
            addView(titleEdit)
            addView(IceUiKit.space(activity, 6))
            addView(urlEdit)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.outlinedButton(activity, "Télécharger ce lien hors ligne", palette) {
                savedCustomBookTitle = titleEdit.text.toString()
                savedCustomBookUrl = urlEdit.text.toString()
                library.addAndDownloadBookUrl(savedCustomBookTitle, savedCustomBookUrl)
            })
        }
        root.addView(importCard)
        root.addView(IceUiKit.space(activity, 8))

        // Found Books
        library.books.value.forEach { b ->
            val card = IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.titleText(activity, b.title, palette, 14.5f))
                addView(IceUiKit.bodyText(activity, "${b.author} · ${b.sourceLibrary} (${b.format})", palette, muted = true, sp = 12.5f))
                addView(IceUiKit.space(activity, 6))
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    if (b.isDownloaded) {
                        addView(IceUiKit.primaryButton(activity, "Lire hors ligne", palette) { library.openBookReader(b) })
                        addView(IceUiKit.hSpace(activity, 8))
                        addView(IceUiKit.outlinedButton(activity, "Supprimer", palette, accentColor = palette.error) { library.deleteBook(b) })
                    } else {
                        val dlLbl = if (status.downloadingBookId == b.id) "Téléchargement ${status.downloadProgressPct}%…" else "Télécharger hors ligne"
                        addView(IceUiKit.primaryButton(activity, dlLbl, palette) { library.downloadBookOffline(b) })
                    }
                }
                addView(row)
            }
            root.addView(card)
            root.addView(IceUiKit.space(activity, 6))
        }

        // External Portals
        root.addView(IceUiKit.space(activity, 6))
        root.addView(IceUiKit.titleText(activity, "Portails Chamilia & Bibliothèques gratuites", palette, 15f))
        root.addView(IceUiKit.space(activity, 6))
        FREE_LIBRARY_PORTALS.forEach { portal ->
            val pCard = IceUiKit.card(activity, palette).apply {
                val top = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(IceUiKit.titleText(activity, portal.name, palette, 14f))
                        addView(IceUiKit.bodyText(activity, portal.subtitle, palette, muted = true, sp = 12f))
                    }
                    addView(col)
                    addView(IceUiKit.outlinedButton(activity, "Ouvrir", palette) {
                        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url))) }
                    })
                }
                addView(top)
            }
            root.addView(pCard)
            root.addView(IceUiKit.space(activity, 6))
        }
    }

    private fun buildOfflineBooksTab(
        activity: Activity,
        palette: IcePalette,
        library: LibraryController,
        root: LinearLayout
    ) {
        val books = library.downloadedBooks.value
        if (books.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.titleText(activity, "Aucun livre téléchargé hors ligne", palette, 15f))
                addView(IceUiKit.bodyText(activity, "Recherchez un livre dans l'onglet « Chamilia & Livres » puis touchez « Télécharger hors ligne ».", palette, muted = true))
            })
        } else {
            books.forEach { b ->
                val card = IceUiKit.card(activity, palette).apply {
                    addView(IceUiKit.titleText(activity, b.title, palette, 15f))
                    addView(IceUiKit.bodyText(activity, "${b.author} · ${b.sizeBytes / 1024} Ko · ${b.format}", palette, muted = true, sp = 12.5f))
                    addView(IceUiKit.space(activity, 8))
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(IceUiKit.primaryButton(activity, "Lire (4 Ko/page)", palette) { library.openBookReader(b) }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(IceUiKit.hSpace(activity, 8))
                        addView(IceUiKit.outlinedButton(activity, "Supprimer", palette, accentColor = palette.error) { library.deleteBook(b) })
                    }
                    addView(row)
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 8))
            }
        }
    }

    private fun buildBookReader(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        library: LibraryController
    ): View {
        val reader = library.bookReader.value
        val book = reader.book ?: return LinearLayout(activity)
        val s = ice.settings.value

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }
        val top = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(IceUiKit.outlinedButton(activity, "← Fermer", palette) { library.closeBookReader() })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.titleText(activity, book.title, palette, 15f).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(IceUiKit.outlinedButton(activity, "🔊 TTS", palette) {
                ice.speakText(reader.pageContent, "book_${book.id}_p${reader.pageIndex}")
            })
        }
        root.addView(top)
        root.addView(IceUiKit.space(activity, 6))
        root.addView(IceUiKit.bodyText(activity, "Page ${reader.pageIndex + 1} / ${reader.totalPages} (lecture UTF-8 par blocs de 4 Ko pour 500 Mo RAM)", palette, muted = true, sp = 12.5f))
        root.addView(IceUiKit.space(activity, 8))

        val pageCard = IceUiKit.card(activity, palette, elevated = true).apply {
            addView(IceUiKit.bodyText(activity, reader.pageContent, palette, sp = s.readerFontSizeSp.toFloat()))
        }
        root.addView(pageCard)
        root.addView(IceUiKit.space(activity, 10))

        val navRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(IceUiKit.outlinedButton(activity, "◀ Précédente", palette) {
                if (reader.pageIndex > 0) library.openBookReader(book, reader.pageIndex - 1)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.outlinedButton(activity, "⚙ Confort", palette) {
                SmartPopups.showReaderComfortPopup(
                    activity, palette, s.themeMode, s.readerFontSizeSp, s.showTranslation,
                    onSelectTheme = { ice.updateThemeMode(it) },
                    onFontSizeChange = { ice.updateReaderFontSize(it) },
                    onToggleTranslation = { ice.updateShowTranslation(it) }
                )
            })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.primaryButton(activity, "Suivante ▶", palette) {
                if (reader.pageIndex + 1 < reader.totalPages) library.openBookReader(book, reader.pageIndex + 1)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        }
        root.addView(navRow)
        return root
    }

    private fun copyText(activity: Activity, txt: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("ICE AI", txt))
        Toast.makeText(activity, "Copié dans le presse-papiers", Toast.LENGTH_SHORT).show()
    }

    private fun shareText(activity: Activity, txt: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, txt)
        }
        runCatching { activity.startActivity(Intent.createChooser(i, "Partager")) }
    }
}
