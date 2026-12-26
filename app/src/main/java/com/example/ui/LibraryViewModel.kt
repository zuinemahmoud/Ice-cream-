package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferenceEntity
import com.example.data.local.AudioItemEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.IceDatabase
import com.example.data.local.IslamicLibraryRepository
import com.example.data.local.LibraryBookEntity
import com.example.data.local.PrefKeys
import com.example.data.network.LibraryNetworkClient
import com.example.data.network.SUPPORTED_HADITH_COLLECTIONS
import com.example.engine.AudioPlaybackState
import com.example.engine.IceAudioManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val db = IceDatabase.getInstance(application)
    private val network = LibraryNetworkClient()
    private val repo = IslamicLibraryRepository(application, db.libraryDao(), network)
    val audioManager = IceAudioManager(application)

    private val _selectedSurah = MutableStateFlow<CachedSurahEntity?>(null)
    val selectedSurah: StateFlow<CachedSurahEntity?> = _selectedSurah.asStateFlow()

    private val _status = MutableStateFlow(LibraryStatusState())
    val status: StateFlow<LibraryStatusState> = _status.asStateFlow()

    private val _bookReader = MutableStateFlow(BookReaderState())
    val bookReader: StateFlow<BookReaderState> = _bookReader.asStateFlow()

    private val _hadithSearchResults = MutableStateFlow<List<CachedHadithEntity>>(emptyList())
    val hadithSearchResults: StateFlow<List<CachedHadithEntity>> = _hadithSearchResults.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    val surahs: StateFlow<List<CachedSurahEntity>> = repo.surahs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val books: StateFlow<List<LibraryBookEntity>> = repo.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedBooks: StateFlow<List<LibraryBookEntity>> = repo.downloadedBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioItems: StateFlow<List<AudioItemEntity>> = repo.audioItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<AudioPlaybackState> = audioManager.state

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedSurahAyahs: StateFlow<List<CachedAyahEntity>> = _selectedSurah
        .flatMapLatest { surah ->
            if (surah == null) flowOf(emptyList())
            else repo.observeAyahs(surah.number)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedCollectionHadiths: StateFlow<List<CachedHadithEntity>> = _status
        .flatMapLatest { st ->
            repo.observeHadiths(st.selectedHadithCollection)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repo.ensureSeededOfflineBasics()
        }
    }

    override fun onCleared() {
        audioManager.releasePlayer()
        super.onCleared()
    }

    fun consumeToast() {
        _toast.value = null
    }

    fun clearStatus() {
        _status.update { it.copy(statusMessage = "", isError = false) }
    }

    // --- Quran ---
    fun syncAllSurahs() {
        viewModelScope.launch {
            _status.update { it.copy(isSyncingSurahs = true, statusMessage = "Synchronisation des 114 sourates…", isError = false) }
            repo.syncSurahList()
                .onSuccess { count ->
                    _status.update { it.copy(isSyncingSurahs = false, statusMessage = "$count sourates chargées.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isSyncingSurahs = false, statusMessage = "Erreur Coran : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun openSurah(surah: CachedSurahEntity) {
        _selectedSurah.value = surah
        viewModelScope.launch {
            db.preferenceDao().setValue(AppPreferenceEntity(PrefKeys.LAST_READ_SURAH, surah.number.toString()))
        }
        if (!surah.isDownloaded) {
            downloadSurahOffline(surah)
        }
    }

    fun openSurahByNumber(number: Int) {
        val found = surahs.value.firstOrNull { it.number == number }
        if (found != null) {
            openSurah(found)
        }
    }

    fun closeSurah() {
        _selectedSurah.value = null
    }

    fun downloadSurahOffline(surah: CachedSurahEntity) {
        viewModelScope.launch {
            _status.update { it.copy(downloadingSurahNumber = surah.number, statusMessage = "Téléchargement hors ligne de ${surah.transliteration}…", isError = false) }
            repo.downloadSurahOffline(surah)
                .onSuccess { count ->
                    _status.update { it.copy(downloadingSurahNumber = null, statusMessage = "${surah.transliteration} enregistrée ($count versets hors ligne).", isError = false) }
                    _toast.value = "Sourate ${surah.transliteration} prête hors ligne"
                }
                .onFailure { err ->
                    _status.update { it.copy(downloadingSurahNumber = null, statusMessage = "Échec téléchargement : ${err.localizedMessage}", isError = true) }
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

    // --- Hadith ---
    fun selectHadithCollection(collectionId: String) {
        _status.update { it.copy(selectedHadithCollection = collectionId, selectedHadithSection = 1) }
    }

    fun fetchHadithsOnline(collectionId: String = _status.value.selectedHadithCollection, section: Int = _status.value.selectedHadithSection) {
        viewModelScope.launch {
            _status.update { it.copy(isLoadingHadiths = true, selectedHadithSection = section, statusMessage = "Chargement des hadiths…", isError = false) }
            repo.downloadHadithSection(collectionId, section)
                .onSuccess { count ->
                    _status.update { it.copy(isLoadingHadiths = false, statusMessage = "$count hadiths enregistrés hors ligne.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isLoadingHadiths = false, statusMessage = "Erreur Hadith : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun searchHadithsLocal(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _hadithSearchResults.value = emptyList()
            } else {
                _hadithSearchResults.value = repo.searchHadithsOffline(query.trim())
            }
        }
    }

    // --- Books (Shamela / Archive / Gutendex / Custom) ---
    fun searchFreeBooks(query: String, includeGutendex: Boolean = true) {
        viewModelScope.launch {
            _status.update { it.copy(isSearchingBooks = true, statusMessage = "Recherche sur Archive.org & bibliothèques gratuites…", isError = false) }
            repo.searchAndStoreBooks(query, includeGutendex)
                .onSuccess { list ->
                    _status.update { it.copy(isSearchingBooks = false, statusMessage = "${list.size} livres trouvés.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isSearchingBooks = false, statusMessage = "Recherche échouée : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun addAndDownloadBookUrl(title: String, url: String) {
        if (!url.trim().startsWith("https://")) {
            _toast.value = "Veuillez saisir une URL HTTPS valide."
            return
        }
        viewModelScope.launch {
            val book = repo.addCustomBookUrl(title, url, "IMPORT HTTPS")
            downloadBookOffline(book)
        }
    }

    fun downloadBookOffline(book: LibraryBookEntity) {
        viewModelScope.launch {
            _status.update { it.copy(downloadingBookId = book.id, downloadProgressPct = 0, statusMessage = "Téléchargement de « ${book.title} »…", isError = false) }
            repo.downloadBookOffline(book) { pct ->
                _status.update { it.copy(downloadProgressPct = pct) }
            }.onSuccess { updated ->
                _status.update { it.copy(downloadingBookId = null, downloadProgressPct = 100, statusMessage = "Livre enregistré hors ligne (${updated.sizeBytes / 1024} Ko).", isError = false) }
                _toast.value = "Livre prêt hors ligne"
            }.onFailure { err ->
                _status.update { it.copy(downloadingBookId = null, statusMessage = "Échec téléchargement livre : ${err.localizedMessage}", isError = true) }
            }
        }
    }

    fun deleteBook(book: LibraryBookEntity) {
        viewModelScope.launch {
            repo.deleteBookOffline(book)
            if (_bookReader.value.book?.id == book.id) {
                _bookReader.value = BookReaderState()
            }
            _toast.value = "Livre supprimé"
        }
    }

    fun openBookReader(book: LibraryBookEntity, page: Int? = null) {
        if (!book.isDownloaded || book.localFilePath.isBlank()) {
            _toast.value = "Téléchargez d'abord ce livre pour le lire hors ligne."
            return
        }
        viewModelScope.launch {
            val savedPage = page ?: db.preferenceDao()
                .getValue(PrefKeys.BOOK_PAGE_PREFIX + book.id)
                ?.toIntOrNull()
                ?: 0
            val (content, total) = repo.readBookPage(book.localFilePath, savedPage)
            val safePage = savedPage.coerceIn(0, (total - 1).coerceAtLeast(0))
            db.preferenceDao().setValue(
                AppPreferenceEntity(PrefKeys.BOOK_PAGE_PREFIX + book.id, safePage.toString())
            )
            _bookReader.value = BookReaderState(
                book = book,
                pageIndex = safePage,
                totalPages = total,
                pageContent = content
            )
        }
    }

    fun closeBookReader() {
        _bookReader.value = BookReaderState()
    }

    // --- Radios, Podcasts, Stories & Offline Audio ---
    fun loadIslamicRadios() {
        viewModelScope.launch {
            _status.update { it.copy(isLoadingAudio = true, statusMessage = "Chargement des radios islamiques…", isError = false) }
            repo.refreshRadios()
                .onSuccess { count ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "$count radios disponibles.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur radios : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun loadQuranAudioCatalog() {
        viewModelScope.launch {
            _status.update { it.copy(isLoadingAudio = true, statusMessage = "Chargement des récitations Coran MP3…", isError = false) }
            repo.refreshQuranAudio()
                .onSuccess { count ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "$count récitations chargées.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur récitations : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun loadPodcastFeed(feedUrl: String = "https://media.rss.com/thesoundofseerah/feed.xml", label: String = "The Sound of Seerah") {
        viewModelScope.launch {
            _status.update { it.copy(isLoadingAudio = true, statusMessage = "Lecture du flux RSS podcast…", isError = false) }
            repo.refreshPodcastRss(feedUrl, label)
                .onSuccess { count ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "$count épisodes chargés.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur flux RSS : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun searchStoriesAudio(query: String = "histoires prophetes seerah") {
        viewModelScope.launch {
            _status.update { it.copy(isLoadingAudio = true, statusMessage = "Recherche d'histoires et récits audio…", isError = false) }
            repo.searchArchiveStories(query)
                .onSuccess { count ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "$count récits audio trouvés.", isError = false) }
                }
                .onFailure { err ->
                    _status.update { it.copy(isLoadingAudio = false, statusMessage = "Erreur histoires audio : ${err.localizedMessage}", isError = true) }
                }
        }
    }

    fun addCustomAudio(title: String, url: String, category: String) {
        if (!url.trim().startsWith("https://")) {
            _toast.value = "URL HTTPS requise."
            return
        }
        viewModelScope.launch {
            val item = repo.addCustomAudio(title, url, category)
            _toast.value = "Ajouté : ${item.title}"
        }
    }

    fun downloadAudioOffline(item: AudioItemEntity) {
        viewModelScope.launch {
            _status.update { it.copy(downloadingAudioId = item.id, downloadProgressPct = 0, statusMessage = "Téléchargement audio « ${item.title} »…", isError = false) }
            repo.downloadAudioOffline(item) { pct ->
                _status.update { it.copy(downloadProgressPct = pct) }
            }.onSuccess {
                _status.update { it.copy(downloadingAudioId = null, downloadProgressPct = 100, statusMessage = "Audio prêt hors ligne.", isError = false) }
                _toast.value = "Audio téléchargé hors ligne"
            }.onFailure { err ->
                _status.update { it.copy(downloadingAudioId = null, statusMessage = "Échec téléchargement audio : ${err.localizedMessage}", isError = true) }
            }
        }
    }

    fun removeOfflineAudio(item: AudioItemEntity) {
        viewModelScope.launch {
            repo.deleteAudioOffline(item)
            _toast.value = "Fichier audio hors ligne supprimé"
        }
    }
}
