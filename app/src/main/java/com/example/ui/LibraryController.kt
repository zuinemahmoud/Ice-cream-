package com.example.ui

import android.content.Context
import com.example.data.local.AudioItemEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.IceDbHelper
import com.example.data.local.IslamicLibraryRepository
import com.example.data.local.LibraryBookEntity
import com.example.data.local.PrefKeys
import com.example.data.network.LibraryNetworkClient
import com.example.data.network.PodcastSearchHit
import com.example.data.network.SUPPORTED_HADITH_COLLECTIONS
import com.example.engine.IceAudioManager
import com.example.engine.IceExecutor
import com.example.engine.IceState

data class BookReaderState(
    val book: LibraryBookEntity? = null,
    val pageIndex: Int = 0,
    val totalPages: Int = 1,
    val pageContent: String = ""
)

data class LibraryStatusState(
    val isSyncingSurahs: Boolean = false,
    val downloadingSurahNumber: Int? = null,
    val isLoadingHadiths: Boolean = false,
    val selectedHadithCollection: String = SUPPORTED_HADITH_COLLECTIONS.first().id,
    val selectedHadithSection: Int = 1,
    val isSearchingBooks: Boolean = false,
    val downloadingBookId: String? = null,
    val downloadProgressPct: Int = 0,
    val isLoadingAudio: Boolean = false,
    val downloadingAudioId: String? = null,
    val statusMessage: String = "",
    val isError: Boolean = false
)

class LibraryController(context: Context) {

    private val appCtx = context.applicationContext
    private val db = IceDbHelper.getInstance(appCtx)
    private val network = LibraryNetworkClient()
    private val repo = IslamicLibraryRepository(appCtx, db, network)
    val audioManager = IceAudioManager(appCtx)

    val selectedSurah = IceState<CachedSurahEntity?>(null)
    val selectedSurahAyahs = IceState<List<CachedAyahEntity>>(emptyList())
    val selectedCollectionHadiths = IceState<List<CachedHadithEntity>>(emptyList())
    val hadithSearchResults = IceState<List<CachedHadithEntity>>(emptyList())
    val status = IceState(LibraryStatusState())
    val bookReader = IceState(BookReaderState())
    val selectedMediaTab = IceState(0)
    val selectedLibraryTab = IceState(0)
    val podcastSearchResults = IceState<List<PodcastSearchHit>>(emptyList())
    val activeVideoItem = IceState<AudioItemEntity?>(null)
    val toast = IceState<String?>(null)

    val surahs get() = repo.surahs
    val books get() = repo.books
    val downloadedBooks get() = repo.downloadedBooks
    val audioItems get() = repo.audioItems
    val playbackState get() = audioManager.state

    init {
        IceExecutor.runIo {
            repo.ensureSeededOfflineBasics()
            selectedCollectionHadiths.set(repo.getHadiths(status.value.selectedHadithCollection))
        }
    }

    fun release() {
        audioManager.releasePlayer()
    }

    fun consumeToast() { toast.set(null) }
    fun clearStatus() { status.update { it.copy(statusMessage = "", isError = false) } }
    fun selectMediaTab(tabIndex: Int) { selectedMediaTab.set(tabIndex.coerceIn(0, 4)) }
    fun selectLibraryTab(tabIndex: Int) { selectedLibraryTab.set(tabIndex.coerceIn(0, 3)) }

    fun syncAllSurahs() {
        IceExecutor.runIo {
            status.update { it.copy(isSyncingSurahs = true, statusMessage = "Synchronisation des 114 sourates…", isError = false) }
            repo.syncSurahList()
                .onSuccess { count ->
                    status.update { it.copy(isSyncingSurahs = false, statusMessage = "$count sourates chargées.", isError = false) }
                }
                .onFailure { err ->
                    status.update { it.copy(isSyncingSurahs = false, statusMessage = "Erreur Coran : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun openSurah(surah: CachedSurahEntity) {
        selectedSurah.set(surah)
        IceExecutor.runIo {
            db.setPreference(PrefKeys.LAST_READ_SURAH, surah.number.toString())
            selectedSurahAyahs.set(repo.getAyahs(surah.number))
        }
        if (!surah.isDownloaded) {
            downloadSurahOffline(surah)
        }
    }

    fun openSurahByNumber(number: Int) {
        surahs.value.firstOrNull { it.number == number }?.let { openSurah(it) }
    }

    fun closeSurah() {
        selectedSurah.set(null)
        selectedSurahAyahs.set(emptyList())
    }

    fun downloadSurahOffline(surah: CachedSurahEntity) {
        IceExecutor.runIo {
            status.update { it.copy(downloadingSurahNumber = surah.number, statusMessage = "Téléchargement de ${surah.transliteration}…", isError = false) }
            repo.downloadSurahOffline(surah)
                .onSuccess { count ->
                    if (selectedSurah.value?.number == surah.number) {
                        selectedSurahAyahs.set(repo.getAyahs(surah.number))
                    }
                    status.update { it.copy(downloadingSurahNumber = null, statusMessage = "${surah.transliteration} enregistrée ($count versets).", isError = false) }
                    toast.set("Sourate ${surah.transliteration} prête hors ligne")
                }
                .onFailure { err ->
                    status.update { it.copy(downloadingSurahNumber = null, statusMessage = "Échec téléchargement : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun playAyahAudio(ayah: CachedAyahEntity, surahName: String) {
        audioManager.playItem(
            AudioItemEntity(
                id = "ayah_${ayah.globalNumber}",
                title = "$surahName · Verset ${ayah.numberInSurah}",
                category = "CORAN_AUDIO",
                subtitle = "Mishary Alafasy",
                sourceName = "AlQuran Cloud CDN",
                streamUrl = ayah.audioUrl,
                durationLabel = "Verset"
            )
        )
    }

    fun selectHadithCollection(collectionId: String) {
        status.update { it.copy(selectedHadithCollection = collectionId, selectedHadithSection = 1) }
        IceExecutor.runIo {
            selectedCollectionHadiths.set(repo.getHadiths(collectionId))
        }
    }

    fun fetchHadithsOnline(collectionId: String = status.value.selectedHadithCollection, section: Int = status.value.selectedHadithSection) {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingHadiths = true, selectedHadithSection = section, statusMessage = "Chargement des hadiths…", isError = false) }
            repo.downloadHadithSection(collectionId, section)
                .onSuccess { count ->
                    selectedCollectionHadiths.set(repo.getHadiths(collectionId))
                    status.update { it.copy(isLoadingHadiths = false, statusMessage = "$count hadiths enregistrés hors ligne.", isError = false) }
                }
                .onFailure { err ->
                    status.update { it.copy(isLoadingHadiths = false, statusMessage = "Erreur Hadith : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun searchHadithsLocal(query: String) {
        IceExecutor.runIo {
            hadithSearchResults.set(if (query.isBlank()) emptyList() else repo.searchHadithsOffline(query.trim()))
        }
    }

    fun searchFreeBooks(query: String, includeGutendex: Boolean = true) {
        IceExecutor.runIo {
            status.update { it.copy(isSearchingBooks = true, statusMessage = "Recherche Archive.org & bibliothèques gratuites…", isError = false) }
            repo.searchAndStoreBooks(query, includeGutendex)
                .onSuccess { list ->
                    status.update { it.copy(isSearchingBooks = false, statusMessage = "${list.size} livres trouvés.", isError = false) }
                }
                .onFailure { err ->
                    status.update { it.copy(isSearchingBooks = false, statusMessage = "Recherche échouée : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun addAndDownloadBookUrl(title: String, url: String) {
        if (!url.trim().startsWith("https://")) {
            toast.set("Veuillez saisir une URL HTTPS valide.")
            return
        }
        IceExecutor.runIo {
            val book = repo.addCustomBookUrl(title, url, "IMPORT HTTPS")
            downloadBookOfflineInternal(book)
        }
    }

    fun downloadBookOffline(book: LibraryBookEntity) {
        IceExecutor.runIo { downloadBookOfflineInternal(book) }
    }

    private fun downloadBookOfflineInternal(book: LibraryBookEntity) {
        status.update { it.copy(downloadingBookId = book.id, downloadProgressPct = 0, statusMessage = "Téléchargement de « ${book.title} »…", isError = false) }
        repo.downloadBookOffline(book) { pct ->
            status.update { it.copy(downloadProgressPct = pct) }
        }.onSuccess { updated ->
            status.update { it.copy(downloadingBookId = null, downloadProgressPct = 100, statusMessage = "Livre enregistré hors ligne (${updated.sizeBytes / 1024} Ko).", isError = false) }
            toast.set("Livre prêt hors ligne")
        }.onFailure { err ->
            status.update { it.copy(downloadingBookId = null, statusMessage = "Échec téléchargement livre : ${err.localizedMessage}", isError = true) }
        }
    }

    fun deleteBook(book: LibraryBookEntity) {
        IceExecutor.runIo {
            repo.deleteBookOffline(book)
            if (bookReader.value.book?.id == book.id) {
                bookReader.set(BookReaderState())
            }
            toast.set("Livre supprimé")
        }
    }

    fun openBookReader(book: LibraryBookEntity, page: Int? = null) {
        if (!book.isDownloaded || book.localFilePath.isBlank()) {
            toast.set("Téléchargez d'abord ce livre pour le lire hors ligne.")
            return
        }
        IceExecutor.runIo {
            val savedPage = page ?: db.getPreference(PrefKeys.BOOK_PAGE_PREFIX + book.id)?.toIntOrNull() ?: 0
            val (content, total) = repo.readBookPage(book.localFilePath, savedPage)
            val safePage = savedPage.coerceIn(0, (total - 1).coerceAtLeast(0))
            db.setPreference(PrefKeys.BOOK_PAGE_PREFIX + book.id, safePage.toString())
            bookReader.set(BookReaderState(book, safePage, total, content))
        }
    }

    fun closeBookReader() { bookReader.set(BookReaderState()) }

    fun loadIslamicRadios() {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Chargement des radios islamiques…", isError = false) }
            repo.refreshRadios()
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count radios disponibles.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur radios : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun loadQuranAudioCatalog() {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Chargement des récitations Coran MP3…", isError = false) }
            repo.refreshQuranAudio()
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count récitations chargées.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur récitations : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun loadPodcastFeed(feedUrl: String = "https://media.rss.com/thesoundofseerah/feed.xml", label: String = "The Sound of Seerah") {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Lecture du flux RSS podcast…", isError = false) }
            repo.refreshPodcastRss(feedUrl, label)
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count épisodes chargés.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur flux RSS : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun searchStoriesAudio(query: String = "histoires prophetes seerah") {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Recherche de récits audio…", isError = false) }
            repo.searchArchiveStories(query)
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count récits trouvés.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur récits : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun addCustomAudio(title: String, url: String, category: String) {
        if (!url.trim().startsWith("https://")) {
            toast.set("URL HTTPS requise.")
            return
        }
        IceExecutor.runIo {
            val item = repo.addCustomAudio(title, url, category)
            toast.set("Ajouté : ${item.title}")
        }
    }

    fun searchPodcasts(query: String) {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Recherche de podcasts…", isError = false) }
            repo.searchPodcastCatalog(query)
                .onSuccess { hits ->
                    podcastSearchResults.set(hits)
                    status.update {
                        it.copy(
                            isLoadingAudio = false,
                            statusMessage = if (hits.isEmpty()) "Aucun podcast trouvé pour « $query »." else "${hits.size} podcasts trouvés.",
                            isError = false
                        )
                    }
                }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur podcast : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun loadLiveTvVideos() {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Chargement TV en direct…", isError = false) }
            repo.refreshLiveTvVideos()
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count chaînes TV disponibles.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur TV : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun searchVideos(query: String = "quran seerah islam lecture") {
        IceExecutor.runIo {
            status.update { it.copy(isLoadingAudio = true, statusMessage = "Recherche vidéos Archive.org…", isError = false) }
            repo.searchArchiveVideos(query)
                .onSuccess { count -> status.update { it.copy(isLoadingAudio = false, statusMessage = "$count vidéos MP4 trouvées.", isError = false) } }
                .onFailure { err -> status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur vidéos : ${err.localizedMessage}", isError = true) } }
        }
    }

    fun openVideoPlayer(item: AudioItemEntity) {
        audioManager.stop()
        activeVideoItem.set(item)
    }

    fun openLocalMediaUri(uri: String, displayName: String) {
        if (uri.isBlank()) return
        audioManager.stop()
        activeVideoItem.set(
            AudioItemEntity(
                id = "local_${uri.hashCode()}",
                title = displayName.trim().ifBlank { "Fichier local" },
                category = "VIDEO",
                subtitle = "Fichier local sélectionné",
                sourceName = "Fichier local",
                streamUrl = uri,
                durationLabel = "LOCAL",
                isDownloaded = true,
                localFilePath = uri
            )
        )
    }

    fun playAdjacentVideo(delta: Int) {
        val current = activeVideoItem.value ?: return
        val playlist = audioItems.value.filter { it.category == "VIDEO" || it.category == "VIDEO_LIVE" }
        if (playlist.size < 2) return
        val idx = playlist.indexOfFirst { it.id == current.id }
        if (idx < 0) return
        activeVideoItem.set(playlist[(idx + delta + playlist.size) % playlist.size])
    }

    fun closeVideoPlayer() { activeVideoItem.set(null) }

    fun downloadAudioOffline(item: AudioItemEntity) {
        val isVideo = item.category == "VIDEO"
        IceExecutor.runIo {
            status.update {
                it.copy(
                    downloadingAudioId = item.id, downloadProgressPct = 0,
                    statusMessage = "Téléchargement ${if (isVideo) "vidéo" else "audio"} « ${item.title} »…",
                    isError = false
                )
            }
            repo.downloadAudioOffline(item) { pct ->
                status.update { it.copy(downloadProgressPct = pct) }
            }.onSuccess {
                status.update {
                    it.copy(
                        downloadingAudioId = null, downloadProgressPct = 100,
                        statusMessage = "${if (isVideo) "Vidéo" else "Audio"} prêt hors ligne.", isError = false
                    )
                }
                toast.set(if (isVideo) "Vidéo téléchargée hors ligne" else "Audio téléchargé hors ligne")
            }.onFailure { err ->
                status.update {
                    it.copy(downloadingAudioId = null, statusMessage = "Échec téléchargement : ${err.localizedMessage}", isError = true)
                }
            }
        }
    }

    fun removeOfflineAudio(item: AudioItemEntity) {
        IceExecutor.runIo {
            repo.deleteAudioOffline(item)
            toast.set("Fichier hors ligne supprimé")
        }
    }
}
