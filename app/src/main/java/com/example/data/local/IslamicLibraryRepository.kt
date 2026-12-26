package com.example.data.local

import android.content.Context
import com.example.data.network.HadithCollectionSpec
import com.example.data.network.LibraryNetworkClient
import com.example.data.network.SUPPORTED_HADITH_COLLECTIONS
import com.example.engine.IceState
import java.io.File
import java.io.RandomAccessFile

data class ExternalLibraryPortal(
    val name: String,
    val subtitle: String,
    val url: String,
    val tag: String
)

val FREE_LIBRARY_PORTALS = listOf(
    ExternalLibraryPortal(
        name = "Al-Maktaba Al-Shamela (الشاملة / Chamilia)",
        subtitle = "La plus grande bibliothèque islamique arabe (Tafsir, Hadith, Fiqh, Sira)",
        url = "https://shamela.ws",
        tag = "CHAMILIA"
    ),
    ExternalLibraryPortal(
        name = "Al-Waqfeya (المكتبة الوقفية)",
        subtitle = "Livres PDF classiques gratuits et manuscrits numérisés",
        url = "https://waqfeya.net",
        tag = "PDF GRATUIT"
    ),
    ExternalLibraryPortal(
        name = "IslamHouse (Français / Arabe)",
        subtitle = "Livres, articles et audios islamiques gratuits multilingues",
        url = "https://islamhouse.com/fr",
        tag = "MULTILINGUE"
    ),
    ExternalLibraryPortal(
        name = "Fondation Hindawi (هنداوي)",
        subtitle = "Livres arabes gratuits en littérature, histoire et culture",
        url = "https://www.hindawi.org",
        tag = "ARABE LIBRE"
    ),
    ExternalLibraryPortal(
        name = "Quran.com & Sunnah.com",
        subtitle = "Textes authentiques du Coran et des recueils de Hadiths",
        url = "https://sunnah.com",
        tag = "SOURCES"
    ),
    ExternalLibraryPortal(
        name = "Internet Archive — Textes islamiques",
        subtitle = "Recherche et téléchargement direct intégré dans cette appli",
        url = "https://archive.org/details/texts",
        tag = "INTÉGRÉ"
    )
)

class IslamicLibraryRepository(
    private val context: Context,
    private val db: IceDbHelper,
    private val network: LibraryNetworkClient
) {
    val surahs = IceState<List<CachedSurahEntity>>(emptyList())
    val books = IceState<List<LibraryBookEntity>>(emptyList())
    val downloadedBooks = IceState<List<LibraryBookEntity>>(emptyList())
    val audioItems = IceState<List<AudioItemEntity>>(emptyList())

    fun refreshObservers() {
        surahs.set(db.getAllSurahs())
        books.set(db.getAllBooks())
        downloadedBooks.set(db.getDownloadedBooks())
        audioItems.set(db.getAllAudioItems())
    }

    fun getAyahs(surahNumber: Int): List<CachedAyahEntity> = db.getAyahsForSurah(surahNumber)
    fun getHadiths(collectionId: String): List<CachedHadithEntity> = db.getHadiths(collectionId)
    fun getDownloadedSurahNumbers(): List<Int> = db.getDownloadedSurahNumbers()

    fun ensureSeededOfflineBasics() {
        if (db.surahCount() == 0) {
            db.upsertSurahs(
                listOf(
                    CachedSurahEntity(1, "سُورَةُ ٱلْفَاتِحَةِ", "Al-Faatiha", "L'Ouverture", "Meccan", 7, isDownloaded = true),
                    CachedSurahEntity(112, "سُورَةُ الإِخْلَاصِ", "Al-Ikhlaas", "Le Monothéisme pur", "Meccan", 4, isDownloaded = true),
                    CachedSurahEntity(113, "سُورَةُ الفَلَقِ", "Al-Falaq", "L'Aube naissante", "Meccan", 5, isDownloaded = true),
                    CachedSurahEntity(114, "سُورَةُ النَّاسِ", "An-Naas", "Les Hommes", "Meccan", 6, isDownloaded = true)
                )
            )
            db.upsertAyahs(
                listOf(
                    CachedAyahEntity(1, 1, 1, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", "Au nom d'Allah, le Tout Miséricordieux, le Très Miséricordieux.", "In the name of Allah, the Entirely Merciful, the Especially Merciful.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/1.mp3"),
                    CachedAyahEntity(1, 2, 2, "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ", "Louange à Allah, Seigneur de l'univers.", "All praise is due to Allah, Lord of the worlds.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/2.mp3"),
                    CachedAyahEntity(1, 3, 3, "ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", "Le Tout Miséricordieux, le Très Miséricordieux,", "The Entirely Merciful, the Especially Merciful,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/3.mp3"),
                    CachedAyahEntity(1, 4, 4, "مَٰلِكِ يَوْمِ ٱلدِّينِ", "Maître du Jour de la rétribution.", "Sovereign of the Day of Recompense.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/4.mp3"),
                    CachedAyahEntity(1, 5, 5, "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ", "C'est Toi [Seul] que nous adorons, et c'est Toi [Seul] dont nous implorons secours.", "It is You we worship and You we ask for help.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/5.mp3"),
                    CachedAyahEntity(1, 6, 6, "ٱهْدِنَا ٱلصِّرَٰطَ ٱلْمُسْتَقِيمَ", "Guide-nous dans le droit chemin,", "Guide us to the straight path -", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6.mp3"),
                    CachedAyahEntity(1, 7, 7, "صِرَٰطَ ٱلَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ ٱلْمَغْضُوبِ عَلَيْهِمْ وَلَا ٱلضَّآلِّينَ", "le chemin de ceux que Tu as comblés de faveurs, non pas de ceux qui ont encouru Ta colère, ni des égarés.", "The path of those upon whom You have bestowed favor, not of those who have evoked anger or of those who are astray.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/7.mp3"),
                    CachedAyahEntity(112, 1, 6222, "قُلْ هُوَ ٱللَّهُ أَحَدٌ", "Dis : « Il est Allah, Unique.", "Say, He is Allah, [who is] One,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6222.mp3"),
                    CachedAyahEntity(112, 2, 6223, "ٱللَّهُ ٱلصَّمَدُ", "Allah, Le Seul à être imploré pour ce que nous désirons.", "Allah, the Eternal Refuge.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6223.mp3"),
                    CachedAyahEntity(112, 3, 6224, "لَمْ يَلِدْ وَلَمْ يُولَدْ", "Il n'a jamais engendré, n'a pas été engendré non plus.", "He neither begets nor is born,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6224.mp3"),
                    CachedAyahEntity(112, 4, 6225, "وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ", "Et nul n'est égal à Lui ».", "Nor is there to Him any equivalent.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6225.mp3"),
                    CachedAyahEntity(113, 1, 6226, "قُلْ أَعُوذُ بِرَبِّ ٱلْفَلَقِ", "Dis : « Je cherche protection auprès du Seigneur de l'aube naissante,", "Say, I seek refuge in the Lord of daybreak", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6226.mp3"),
                    CachedAyahEntity(113, 2, 6227, "مِن شَرِّ مَا خَلَقَ", "contre le mal des êtres qu'Il a créés,", "From the evil of that which He created", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6227.mp3"),
                    CachedAyahEntity(113, 3, 6228, "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ", "contre le mal de l'obscurité quand elle s'approfondit,", "And from the evil of darkness when it settles", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6228.mp3"),
                    CachedAyahEntity(113, 4, 6229, "وَمِن شَرِّ ٱلنَّفَّٰثَٰتِ فِى ٱلْعُقَدِ", "contre le mal de celles qui soufflent sur les nœuds,", "And from the evil of the blowers in knots", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6229.mp3"),
                    CachedAyahEntity(113, 5, 6230, "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ", "et contre le mal de l'envieux quand il envie ».", "And from the evil of an envier when he envies.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6230.mp3"),
                    CachedAyahEntity(114, 1, 6231, "قُلْ أَعُوذُ بِرَبِّ ٱلنَّاسِ", "Dis : « Je cherche protection auprès du Seigneur des hommes.", "Say, I seek refuge in the Lord of mankind,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6231.mp3"),
                    CachedAyahEntity(114, 2, 6232, "مَلِكِ ٱلنَّاسِ", "Le Souverain des hommes,", "The Sovereign of mankind,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6232.mp3"),
                    CachedAyahEntity(114, 3, 6233, "إِلَٰهِ ٱلنَّاسِ", "Dieu des hommes,", "The God of mankind,", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6233.mp3"),
                    CachedAyahEntity(114, 4, 6234, "مِن شَرِّ ٱلْوَسْوَاسِ ٱلْخَنَّاسِ", "contre le mal du mauvais conseiller, furtif,", "From the evil of the retreating whisperer -", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6234.mp3"),
                    CachedAyahEntity(114, 5, 6235, "ٱلَّذِى يُوَسْوِسُ فِى صُدُورِ ٱلنَّاسِ", "qui souffle le mal dans les poitrines des hommes,", "Who whispers [evil] into the breasts of mankind -", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6235.mp3"),
                    CachedAyahEntity(114, 6, 6236, "مِنَ ٱلْجِنَّةِ وَٱلنَّاسِ", "qu'il soit d'entre les djinns, ou d'entre les hommes ».", "From among the jinn and mankind.", "https://cdn.islamic.network/quran/audio/128/ar.alafasy/6236.mp3")
                )
            )
        }

        if (db.hadithCount() == 0) {
            db.upsertHadiths(
                listOf(
                    CachedHadithEntity(
                        collectionId = "nawawi",
                        collectionTitle = "40 Hadiths Al-Nawawi",
                        sectionNumber = 1,
                        hadithNumber = 1,
                        arabicText = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى...",
                        translatedText = "Les actes ne valent que par les intentions, et chacun n'a pour lui que ce qu'il a eu l'intention de faire.",
                        grade = "Sahih (Al-Bukhari & Muslim)"
                    ),
                    CachedHadithEntity(
                        collectionId = "nawawi",
                        collectionTitle = "40 Hadiths Al-Nawawi",
                        sectionNumber = 1,
                        hadithNumber = 13,
                        arabicText = "لَا يُؤْمِنُ أَحَدُكُمْ حَتَّى يُحِبَّ لِأَخِيهِ مَا يُحِبُّ لِنَفْسِهِ",
                        translatedText = "Aucun de vous ne sera véritablement croyant tant qu'il n'aimera pas pour son frère ce qu'il aime pour lui-même.",
                        grade = "Sahih (Al-Bukhari & Muslim)"
                    ),
                    CachedHadithEntity(
                        collectionId = "nawawi",
                        collectionTitle = "40 Hadiths Al-Nawawi",
                        sectionNumber = 1,
                        hadithNumber = 18,
                        arabicText = "اتَّقِ اللَّهَ حَيْثُمَا كُنْتَ، وَأَتْبِعِ السَّيِّئَةَ الْحَسَنَةَ تَمْحُهَا، وَخَالِقِ النَّاسَ بِخُلُقٍ حَسَنٍ",
                        translatedText = "Crains Allah où que tu sois, fais suivre la mauvaise action d'une bonne qui l'effacera, et comporte-toi avec les gens avec un noble caractère.",
                        grade = "Hasan (At-Tirmidhi)"
                    )
                )
            )
        }
        refreshObservers()
    }

    fun syncSurahList(): Result<Int> {
        val res = network.fetchSurahIndex()
        return res.map { list ->
            val downloaded = db.getDownloadedSurahNumbers().toSet()
            val merged = list.map { surah ->
                surah.copy(isDownloaded = surah.number in downloaded)
            }
            db.upsertSurahs(merged)
            surahs.set(db.getAllSurahs())
            merged.size
        }
    }

    fun downloadSurahOffline(surah: CachedSurahEntity): Result<Int> {
        val res = network.fetchSurahVerses(surah.number)
        return res.map { ayahs ->
            db.upsertAyahs(ayahs)
            db.upsertSurah(surah.copy(isDownloaded = true, updatedAt = System.currentTimeMillis()))
            surahs.set(db.getAllSurahs())
            ayahs.size
        }
    }

    fun downloadHadithSection(collectionId: String, sectionNumber: Int): Result<Int> {
        val spec: HadithCollectionSpec = SUPPORTED_HADITH_COLLECTIONS.firstOrNull { it.id == collectionId }
            ?: return Result.failure(IllegalArgumentException("Collection inconnue"))
        val res = network.fetchHadiths(spec, sectionNumber)
        return res.map { list ->
            db.upsertHadiths(list)
            list.size
        }
    }

    fun searchHadithsOffline(query: String): List<CachedHadithEntity> =
        db.searchHadiths(query)

    fun searchAndStoreBooks(query: String, includeGutendex: Boolean): Result<List<LibraryBookEntity>> {
        val archRes = network.searchArchiveBooks(query)
        val gutenRes = if (includeGutendex) network.searchGutendexBooks(query) else Result.success(emptyList())
        val all = mutableListOf<LibraryBookEntity>()
        archRes.onSuccess { all.addAll(it) }
        gutenRes.onSuccess { all.addAll(it) }

        if (all.isEmpty()) {
            return Result.failure(
                archRes.exceptionOrNull() ?: gutenRes.exceptionOrNull() ?: IllegalStateException("Aucun résultat trouvé")
            )
        }
        all.forEach { book -> db.upsertBook(book) }
        books.set(db.getAllBooks())
        return Result.success(all)
    }

    fun addCustomBookUrl(title: String, url: String, source: String = "CUSTOM"): LibraryBookEntity {
        val cleanUrl = url.trim()
        val fmt = when {
            cleanUrl.endsWith(".pdf", true) -> "PDF"
            cleanUrl.endsWith(".html", true) || cleanUrl.endsWith(".htm", true) -> "HTML"
            else -> "TXT"
        }
        val book = LibraryBookEntity(
            id = "custom_${cleanUrl.hashCode()}",
            title = title.trim().ifBlank { cleanUrl.substringAfterLast('/').ifBlank { "Livre importé" } }.take(100),
            author = source,
            sourceLibrary = source,
            language = "auto",
            format = fmt,
            remoteUrl = cleanUrl,
            summary = "Importé depuis $cleanUrl"
        )
        db.upsertBook(book)
        books.set(db.getAllBooks())
        return book
    }

    fun downloadBookOffline(book: LibraryBookEntity, onProgress: (Int) -> Unit): Result<LibraryBookEntity> {
        val ext = when (book.format.uppercase()) {
            "PDF" -> "pdf"
            "HTML" -> "html"
            else -> "txt"
        }
        val safeName = book.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".$ext"
        val target = File(context.filesDir, "books/$safeName")
        val dl = network.downloadFileToDisk(book.remoteUrl, target, onProgress = onProgress)
        return dl.map { size ->
            val updated = book.copy(
                localFilePath = target.absolutePath,
                isDownloaded = true,
                sizeBytes = size,
                updatedAt = System.currentTimeMillis()
            )
            db.upsertBook(updated)
            books.set(db.getAllBooks())
            downloadedBooks.set(db.getDownloadedBooks())
            updated
        }
    }

    fun deleteBookOffline(book: LibraryBookEntity) {
        if (book.localFilePath.isNotBlank()) {
            runCatching { File(book.localFilePath).delete() }
        }
        db.deleteBook(book.id)
        books.set(db.getAllBooks())
        downloadedBooks.set(db.getDownloadedBooks())
    }

    /**
     * Reads a fixed 4 KB page from a downloaded book file so even huge books consume
     * virtually zero RAM on a 500 MB tablet.
     */
    fun readBookPage(filePath: String, pageIndex: Int, pageSizeBytes: Int = 4096): Pair<String, Int> {
        val file = File(filePath)
        if (!file.exists()) return ("Fichier introuvable sur l'appareil." to 1)
        if (file.extension.equals("pdf", true)) {
            return (
                "Document PDF enregistré hors ligne (${file.length() / 1024} Ko).\n\n" +
                    "Emplacement : ${file.absolutePath}\n\n" +
                    "Note : le lecteur léger intégré (4 Ko/page) affiche directement les livres au format TXT et HTML afin de préserver les 500 Mo de RAM. Recherchez la version TXT sur Archive.org ou Gutendex pour une lecture paginée intégrée." to 1
                )
        }
        val totalLen = file.length()
        val totalPages = ((totalLen + pageSizeBytes - 1) / pageSizeBytes).toInt().coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, totalPages - 1)
        val offset = safePage.toLong() * pageSizeBytes
        val maxRead = (pageSizeBytes + 4).coerceAtMost((totalLen - offset).toInt().coerceAtLeast(0))
        val buf = ByteArray(maxRead)
        var bytesRead = 0
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offset)
            bytesRead = raf.read(buf).coerceAtLeast(0)
        }
        var startIdx = 0
        if (offset > 0) {
            while (startIdx < bytesRead && (buf[startIdx].toInt() and 0xC0) == 0x80) {
                startIdx++
            }
        }
        var endIdx = minOf(bytesRead, pageSizeBytes)
        if (offset + endIdx < totalLen && endIdx < bytesRead) {
            while (endIdx < bytesRead && (buf[endIdx].toInt() and 0xC0) == 0x80) {
                endIdx++
            }
        }
        val safeLen = (endIdx - startIdx).coerceAtLeast(0)
        var text = String(buf, startIdx, safeLen, Charsets.UTF_8)
        if (file.extension.equals("html", true) || file.extension.equals("htm", true)) {
            text = text.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s{2,}"), " ")
        }
        return text to totalPages
    }

    fun refreshRadios(): Result<Int> {
        return network.fetchIslamicRadios().map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun refreshQuranAudio(): Result<Int> {
        return network.fetchQuranReciters().map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun refreshPodcastRss(feedUrl: String, label: String): Result<Int> {
        return network.fetchPodcastRss(feedUrl, label).map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun searchArchiveStories(query: String): Result<Int> {
        return network.searchArchiveStoriesAudio(query).map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun searchPodcastCatalog(query: String) = network.searchPodcasts(query)

    fun refreshLiveTvVideos(): Result<Int> {
        return network.fetchLiveTvVideos().map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun searchArchiveVideos(query: String): Result<Int> {
        return network.searchArchiveVideos(query).map { list ->
            db.upsertAudioItems(list)
            audioItems.set(db.getAllAudioItems())
            list.size
        }
    }

    fun addCustomAudio(title: String, url: String, category: String): AudioItemEntity {
        val cleanUrl = url.trim()
        val isLive = category == "RADIO" || category == "VIDEO_LIVE" || cleanUrl.contains(".m3u8", ignoreCase = true)
        val effectiveCategory = when {
            category == "VIDEO" && isLive -> "VIDEO_LIVE"
            else -> category
        }
        val item = AudioItemEntity(
            id = "media_${cleanUrl.hashCode()}",
            title = title.trim().ifBlank {
                when (effectiveCategory) {
                    "RADIO" -> "Radio personnalisée"
                    "VIDEO", "VIDEO_LIVE" -> "Vidéo personnalisée"
                    else -> "Audio personnalisé"
                }
            }.take(100),
            category = effectiveCategory,
            subtitle = when (effectiveCategory) {
                "VIDEO_LIVE" -> "Flux vidéo direct HTTPS"
                "VIDEO" -> "Vidéo HTTPS"
                "RADIO" -> "Radio en direct HTTPS"
                else -> "Flux / Fichier HTTPS"
            },
            sourceName = "Personnel",
            streamUrl = cleanUrl,
            durationLabel = when {
                isLive -> "DIRECT"
                effectiveCategory == "VIDEO" -> "MP4"
                else -> "MP3"
            }
        )
        db.upsertAudioItem(item)
        audioItems.set(db.getAllAudioItems())
        return item
    }

    fun downloadAudioOffline(item: AudioItemEntity, onProgress: (Int) -> Unit): Result<AudioItemEntity> {
        if (item.category == "RADIO" || item.category == "VIDEO_LIVE" || item.streamUrl.contains(".m3u8", true)) {
            return Result.failure(IllegalArgumentException("Les flux en direct ne peuvent pas être téléchargés hors ligne."))
        }
        val isVideo = item.category == "VIDEO"
        val ext = if (isVideo) "mp4" else "mp3"
        val folder = if (isVideo) "videos" else "audio"
        val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".$ext"
        val target = File(context.filesDir, "$folder/$safeName")
        val dl = network.downloadFileToDisk(item.streamUrl, target, onProgress = onProgress)
        return dl.map { size ->
            val updated = item.copy(
                localFilePath = target.absolutePath,
                isDownloaded = true,
                sizeBytes = size,
                updatedAt = System.currentTimeMillis()
            )
            db.upsertAudioItem(updated)
            audioItems.set(db.getAllAudioItems())
            updated
        }
    }

    fun deleteAudioOffline(item: AudioItemEntity) {
        if (item.localFilePath.isNotBlank()) {
            runCatching { File(item.localFilePath).delete() }
        }
        db.upsertAudioItem(item.copy(localFilePath = "", isDownloaded = false, sizeBytes = 0L))
        audioItems.set(db.getAllAudioItems())
    }
}
