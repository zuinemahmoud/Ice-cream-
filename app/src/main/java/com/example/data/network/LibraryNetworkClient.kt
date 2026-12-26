package com.example.data.network

import android.util.Xml
import com.example.data.local.AudioItemEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.LibraryBookEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HadithCollectionSpec(
    val id: String,
    val title: String,
    val arabicEdition: String,
    val translatedEdition: String,
    val isSingleFileCollection: Boolean = false
)

val SUPPORTED_HADITH_COLLECTIONS = listOf(
    HadithCollectionSpec("nawawi", "40 Hadiths Al-Nawawi", "ara-nawawi", "fra-nawawi", isSingleFileCollection = true),
    HadithCollectionSpec("bukhari", "Sahih Al-Bukhari", "ara-bukhari", "fra-bukhari", isSingleFileCollection = false),
    HadithCollectionSpec("muslim", "Sahih Muslim", "ara-muslim", "fra-muslim", isSingleFileCollection = false),
    HadithCollectionSpec("abudawud", "Sunan Abi Dawud", "ara-abudawud", "fra-abudawud", isSingleFileCollection = false),
    HadithCollectionSpec("riyadassalihin", "Riyad As-Salihin", "ara-riyadassalihin", "eng-riyadassalihin", isSingleFileCollection = false)
)

class LibraryNetworkClient {

    // Shared minimal connection pool optimized for 500 MB RAM tablets
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(2, 20, TimeUnit.SECONDS))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private fun fetchString(url: String, maxBytes: Long = 1024L * 1024L): Result<String> {
        if (!url.trim().startsWith("https://")) {
            return Result.failure(SecurityException("HTTPS obligatoire : $url"))
        }
        return try {
            val req = Request.Builder()
                .url(url.trim())
                .header("Accept", "application/json, application/xml, text/xml, text/plain, */*")
                .header("User-Agent", "ICE-AI-Hybrid-Library/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return Result.failure(IllegalStateException("HTTP ${res.code} sur $url"))
                }
                val body = res.body ?: return Result.failure(IllegalStateException("Réponse vide"))
                val source = body.source()
                source.request(maxBytes)
                val buf = source.buffer
                val len = minOf(buf.size, maxBytes)
                Result.success(buf.clone().readString(len, Charsets.UTF_8))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSurahIndex(): Result<List<CachedSurahEntity>> = withContext(Dispatchers.IO) {
        fetchString("https://api.alquran.cloud/v1/surah").mapCatching { raw ->
            val data = JSONObject(raw).getJSONArray("data")
            val list = ArrayList<CachedSurahEntity>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.getJSONObject(i)
                list.add(
                    CachedSurahEntity(
                        number = obj.getInt("number"),
                        arabicName = obj.optString("name", ""),
                        transliteration = obj.optString("englishName", ""),
                        frenchName = obj.optString("englishNameTranslation", ""),
                        revelationType = obj.optString("revelationType", ""),
                        ayahsCount = obj.optInt("numberOfAyahs", 0),
                        isDownloaded = false
                    )
                )
            }
            list
        }
    }

    suspend fun fetchSurahVerses(surahNumber: Int): Result<List<CachedAyahEntity>> = withContext(Dispatchers.IO) {
        val url = "https://api.alquran.cloud/v1/surah/$surahNumber/editions/quran-uthmani,fr.hamidullah,en.sahih"
        fetchString(url, maxBytes = 1536L * 1024L).mapCatching { raw ->
            val editions = JSONObject(raw).getJSONArray("data")
            val arAyahs = editions.getJSONObject(0).getJSONArray("ayahs")
            val frAyahs = if (editions.length() > 1) editions.getJSONObject(1).getJSONArray("ayahs") else null
            val enAyahs = if (editions.length() > 2) editions.getJSONObject(2).getJSONArray("ayahs") else null

            val result = ArrayList<CachedAyahEntity>(arAyahs.length())
            for (i in 0 until arAyahs.length()) {
                val arObj = arAyahs.getJSONObject(i)
                val globalNum = arObj.optInt("number", 0)
                val inSurah = arObj.optInt("numberInSurah", i + 1)
                result.add(
                    CachedAyahEntity(
                        surahNumber = surahNumber,
                        numberInSurah = inSurah,
                        globalNumber = globalNum,
                        arabicText = arObj.optString("text", ""),
                        frenchText = frAyahs?.optJSONObject(i)?.optString("text", "").orEmpty(),
                        englishText = enAyahs?.optJSONObject(i)?.optString("text", "").orEmpty(),
                        audioUrl = "https://cdn.islamic.network/quran/audio/128/ar.alafasy/$globalNum.mp3"
                    )
                )
            }
            result
        }
    }

    suspend fun fetchHadiths(
        spec: HadithCollectionSpec,
        sectionNumber: Int = 1
    ): Result<List<CachedHadithEntity>> = withContext(Dispatchers.IO) {
        val arUrl = if (spec.isSingleFileCollection) {
            "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/${spec.arabicEdition}.min.json"
        } else {
            "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/${spec.arabicEdition}/sections/$sectionNumber.min.json"
        }
        val trUrl = if (spec.isSingleFileCollection) {
            "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/${spec.translatedEdition}.min.json"
        } else {
            "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/${spec.translatedEdition}/sections/$sectionNumber.min.json"
        }

        val trRes = fetchString(trUrl, maxBytes = 1024L * 1024L)
        val arRes = fetchString(arUrl, maxBytes = 1024L * 1024L)

        val trJson = trRes.getOrNull()
        val arJson = arRes.getOrNull()
        if (trJson == null && arJson == null) {
            return@withContext Result.failure(
                trRes.exceptionOrNull() ?: arRes.exceptionOrNull() ?: IllegalStateException("Hadiths indisponibles")
            )
        }

        return@withContext runCatching {
            val arMap = mutableMapOf<Int, String>()
            if (arJson != null) {
                val arArr = JSONObject(arJson).optJSONArray("hadiths")
                if (arArr != null) {
                    for (i in 0 until minOf(arArr.length(), 80)) {
                        val item = arArr.getJSONObject(i)
                        val num = item.optInt("hadithnumber", i + 1)
                        arMap[num] = item.optString("text", "")
                    }
                }
            }
            val out = mutableListOf<CachedHadithEntity>()
            if (trJson != null) {
                val trArr = JSONObject(trJson).optJSONArray("hadiths")
                if (trArr != null) {
                    for (i in 0 until minOf(trArr.length(), 80)) {
                        val item = trArr.getJSONObject(i)
                        val num = item.optInt("hadithnumber", i + 1)
                        val gradesArr = item.optJSONArray("grades")
                        val gradeStr = if (gradesArr != null && gradesArr.length() > 0) {
                            gradesArr.getJSONObject(0).optString("grade", "")
                        } else ""
                        out.add(
                            CachedHadithEntity(
                                collectionId = spec.id,
                                collectionTitle = spec.title,
                                sectionNumber = sectionNumber,
                                hadithNumber = num,
                                arabicText = arMap[num].orEmpty(),
                                translatedText = item.optString("text", ""),
                                grade = gradeStr
                            )
                        )
                    }
                }
            } else if (arMap.isNotEmpty()) {
                arMap.forEach { (num, text) ->
                    out.add(
                        CachedHadithEntity(
                            collectionId = spec.id,
                            collectionTitle = spec.title,
                            sectionNumber = sectionNumber,
                            hadithNumber = num,
                            arabicText = text,
                            translatedText = "",
                            grade = ""
                        )
                    )
                }
            }
            out
        }
    }

    suspend fun searchArchiveBooks(query: String): Result<List<LibraryBookEntity>> = withContext(Dispatchers.IO) {
        val clean = query.trim().ifEmpty { "islam quran hadith shamela" }
        val encoded = URLEncoder.encode("($clean) AND mediatype:texts", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=language&rows=12&page=1&output=json"
        fetchString(url, maxBytes = 512L * 1024L).mapCatching { raw ->
            val docs = JSONObject(raw).getJSONObject("response").getJSONArray("docs")
            val candidates = buildList {
                for (i in 0 until docs.length()) {
                    val doc = docs.getJSONObject(i)
                    val id = doc.optString("identifier", "").trim()
                    if (id.isNotEmpty()) {
                        add(
                            Triple(
                                id,
                                doc.optString("title", id),
                                Pair(doc.optString("creator", "Archive.org"), doc.optString("language", "multi"))
                            )
                        )
                    }
                }
            }
            val limiter = Semaphore(4)
            coroutineScope {
                candidates.map { (id, title, meta) ->
                    async {
                        val (author, lang) = meta
                        val (format, dlUrl) = limiter.withPermit {
                            resolveArchiveDownloadableBook(id)
                        } ?: ("WEB" to "https://archive.org/details/$id")
                        LibraryBookEntity(
                            id = "arch_$id",
                            title = title.take(120),
                            author = author.take(80),
                            sourceLibrary = if (clean.contains("shamela", true) || title.contains("شاملة")) "SHAMELA / ARCHIVE" else "ARCHIVE.ORG",
                            language = lang.take(20),
                            format = format,
                            remoteUrl = dlUrl,
                            summary = "Livre libre Archive.org ($id)"
                        )
                    }
                }.awaitAll()
            }
        }
    }

    private fun resolveArchiveDownloadableBook(identifier: String): Pair<String, String>? {
        val metaRaw = fetchString("https://archive.org/metadata/$identifier/files", maxBytes = 512L * 1024L)
            .getOrNull() ?: return null
        return try {
            val files = JSONObject(metaRaw).optJSONArray("result") ?: return null
            var pdfName: String? = null
            var txtName: String? = null
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name", "")
                val fmt = f.optString("format", "")
                if (txtName == null && (name.endsWith(".txt", true) || fmt.contains("Text", true)) && !name.endsWith("_meta.xml", true)) {
                    txtName = name
                }
                if (pdfName == null && name.endsWith(".pdf", true)) {
                    pdfName = name
                }
            }
            when {
                txtName != null -> "TXT" to "https://archive.org/download/$identifier/${URLEncoder.encode(txtName, "UTF-8").replace("+", "%20")}"
                pdfName != null -> "PDF" to "https://archive.org/download/$identifier/${URLEncoder.encode(pdfName, "UTF-8").replace("+", "%20")}"
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun searchGutendexBooks(query: String): Result<List<LibraryBookEntity>> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://gutendex.com/books?search=$encoded&mime_type=text%2F"
        fetchString(url, maxBytes = 512L * 1024L).mapCatching { raw ->
            val arr = JSONObject(raw).getJSONArray("results")
            val out = mutableListOf<LibraryBookEntity>()
            for (i in 0 until minOf(arr.length(), 15)) {
                val obj = arr.getJSONObject(i)
                val id = obj.getInt("id")
                val title = obj.optString("title", "Livre #$id")
                val authors = obj.optJSONArray("authors")
                val author = if (authors != null && authors.length() > 0) {
                    authors.getJSONObject(0).optString("name", "Auteur inconnu")
                } else "Domaine public"
                val langs = obj.optJSONArray("languages")
                val lang = if (langs != null && langs.length() > 0) langs.getString(0) else "en"
                val formats = obj.optJSONObject("formats") ?: continue
                val txtUrl = formats.optString("text/plain; charset=utf-8").ifBlank {
                    formats.optString("text/plain; charset=us-ascii")
                }.ifBlank { formats.optString("text/plain") }
                if (txtUrl.startsWith("https://")) {
                    out.add(
                        LibraryBookEntity(
                            id = "gutenberg_$id",
                            title = title.take(120),
                            author = author.take(80),
                            sourceLibrary = "GUTENDEX",
                            language = lang,
                            format = "TXT",
                            remoteUrl = txtUrl,
                            summary = "Texte intégral libre (Project Gutenberg #$id)"
                        )
                    )
                }
            }
            out
        }
    }

    suspend fun fetchIslamicRadios(): Result<List<AudioItemEntity>> = withContext(Dispatchers.IO) {
        val combined = mutableListOf<AudioItemEntity>()
        val urls = listOf(
            "FR" to "https://www.mp3quran.net/api/v3/radios?language=fr",
            "AR" to "https://www.mp3quran.net/api/v3/radios?language=ar"
        )
        var lastError: Throwable? = null
        for ((langTag, url) in urls) {
            val res = fetchString(url, maxBytes = 512L * 1024L)
            res.onSuccess { raw ->
                val arr = JSONObject(raw).optJSONArray("radios") ?: return@onSuccess
                for (i in 0 until minOf(arr.length(), 25)) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optInt("id", i)
                    val name = obj.optString("name", "Radio $id").trim()
                    val stream = obj.optString("url", "").trim().replace("http://", "https://")
                    if (stream.startsWith("https://")) {
                        combined.add(
                            AudioItemEntity(
                                id = "radio_${langTag}_$id",
                                title = name,
                                category = "RADIO",
                                subtitle = "Radio en direct · $langTag",
                                sourceName = "MP3Quran Radios",
                                streamUrl = stream,
                                durationLabel = "DIRECT"
                            )
                        )
                    }
                }
            }.onFailure { lastError = it }
        }
        val err = lastError
        if (combined.isEmpty() && err != null) Result.failure(err)
        else Result.success(combined.distinctBy { it.streamUrl })
    }

    suspend fun fetchQuranReciters(): Result<List<AudioItemEntity>> = withContext(Dispatchers.IO) {
        val url = "https://www.mp3quran.net/api/v3/reciters?language=fr"
        fetchString(url, maxBytes = 1024L * 1024L).mapCatching { raw ->
            val arr = JSONObject(raw).getJSONArray("reciters")
            val out = mutableListOf<AudioItemEntity>()
            for (i in 0 until minOf(arr.length(), 15)) {
                val r = arr.getJSONObject(i)
                val name = r.optString("name", "Récitateur")
                val moshafs = r.optJSONArray("moshaf") ?: continue
                if (moshafs.length() == 0) continue
                val m = moshafs.getJSONObject(0)
                val server = m.optString("server", "").trim().replace("http://", "https://")
                val moshafName = m.optString("name", "Hafs")
                if (server.startsWith("https://")) {
                    val base = if (server.endsWith("/")) server else "$server/"
                    // Add Surah Al-Fatiha (001), Al-Kahf (018), Yasin (036), Ar-Rahman (055), Al-Mulk (067)
                    listOf(
                        "001" to "Sourate Al-Fatiha (1)",
                        "018" to "Sourate Al-Kahf (18)",
                        "036" to "Sourate Ya-Sin (36)",
                        "055" to "Sourate Ar-Rahman (55)",
                        "067" to "Sourate Al-Mulk (67)"
                    ).forEach { (code, surahTitle) ->
                        out.add(
                            AudioItemEntity(
                                id = "reciter_${r.optInt("id", i)}_$code",
                                title = "$surahTitle — $name",
                                category = "CORAN_AUDIO",
                                subtitle = moshafName,
                                sourceName = "MP3Quran",
                                streamUrl = "$base$code.mp3",
                                durationLabel = "MP3"
                            )
                        )
                    }
                }
            }
            out
        }
    }

    suspend fun fetchPodcastRss(feedUrl: String, sourceLabel: String = "Podcast RSS"): Result<List<AudioItemEntity>> =
        withContext(Dispatchers.IO) {
            fetchString(feedUrl, maxBytes = 1024L * 1024L).mapCatching { xmlRaw ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(StringReader(xmlRaw))

                val episodes = mutableListOf<AudioItemEntity>()
                var inItem = false
                var inImage = false
                var channelTitle = sourceLabel
                var channelTitleSet = false
                var currentTitle = ""
                var currentEnclosure = ""
                var currentDuration = ""
                var currentTag = ""

                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT && episodes.size < 30) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name.orEmpty().lowercase()
                            when (currentTag) {
                                "image" -> inImage = true
                                "item" -> {
                                    inItem = true
                                    currentTitle = ""
                                    currentEnclosure = ""
                                    currentDuration = ""
                                }
                                "enclosure" -> if (inItem) {
                                    currentEnclosure = parser.getAttributeValue(null, "url").orEmpty().trim()
                                }
                            }
                        }
                        XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                            val txt = parser.text.orEmpty().trim()
                            if (txt.isNotEmpty()) {
                                if (!inItem && !inImage && !channelTitleSet && currentTag == "title") {
                                    channelTitle = txt
                                    channelTitleSet = true
                                } else if (inItem) {
                                    when (currentTag) {
                                        "title" -> currentTitle += txt
                                        "itunes:duration", "duration" -> currentDuration = txt
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val ended = parser.name.orEmpty().lowercase()
                            if (ended == "image") inImage = false
                            if (ended == "item" && inItem) {
                                val httpsAudio = currentEnclosure.replace("http://", "https://")
                                if (currentTitle.isNotBlank() && httpsAudio.startsWith("https://")) {
                                    episodes.add(
                                        AudioItemEntity(
                                            id = "pod_${httpsAudio.hashCode()}",
                                            title = currentTitle.trim().take(120),
                                            category = "PODCAST",
                                            subtitle = channelTitle.take(60),
                                            sourceName = channelTitle.take(40),
                                            streamUrl = httpsAudio,
                                            durationLabel = currentDuration.ifBlank { "Épisode" }
                                        )
                                    )
                                }
                                inItem = false
                            }
                            currentTag = ""
                        }
                    }
                    eventType = parser.next()
                }
                episodes
            }
        }

    suspend fun searchArchiveStoriesAudio(query: String): Result<List<AudioItemEntity>> = withContext(Dispatchers.IO) {
        val clean = query.trim().ifEmpty { "histoires prophetes seerah islam" }
        val encoded = URLEncoder.encode("($clean) AND mediatype:audio", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&rows=10&page=1&output=json"
        fetchString(url, maxBytes = 512L * 1024L).mapCatching { raw ->
            val docs = JSONObject(raw).getJSONObject("response").getJSONArray("docs")
            val candidates = buildList {
                for (i in 0 until docs.length()) {
                    val doc = docs.getJSONObject(i)
                    val id = doc.optString("identifier", "").trim()
                    if (id.isNotEmpty()) {
                        add(Triple(id, doc.optString("title", id), doc.optString("creator", "Archive Audio")))
                    }
                }
            }
            val limiter = Semaphore(4)
            coroutineScope {
                candidates.map { (id, title, creator) ->
                    async {
                        val mp3Url = limiter.withPermit { resolveArchiveFirstMp3(id) } ?: return@async null
                        AudioItemEntity(
                            id = "story_${id.hashCode()}",
                            title = title.take(120),
                            category = "HISTOIRE",
                            subtitle = creator.take(60),
                            sourceName = "Archive.org Audio",
                            streamUrl = mp3Url,
                            durationLabel = "MP3"
                        )
                    }
                }.awaitAll().filterNotNull()
            }
        }
    }

    private fun resolveArchiveFirstMp3(identifier: String): String? {
        val metaRaw = fetchString("https://archive.org/metadata/$identifier/files", maxBytes = 512L * 1024L)
            .getOrNull() ?: return null
        return try {
            val files = JSONObject(metaRaw).optJSONArray("result") ?: return null
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name", "")
                if (name.endsWith(".mp3", ignoreCase = true)) {
                    return "https://archive.org/download/$identifier/${URLEncoder.encode(name, "UTF-8").replace("+", "%20")}"
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Streams any HTTPS file directly to disk using an 8 KB buffer so RAM remains flat (< 1 MB)
     * even when downloading 50 MB audiobooks/podcasts on a 500 MB tablet.
     */
    suspend fun downloadFileToDisk(
        url: String,
        targetFile: File,
        onProgress: (Int) -> Unit = {}
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (!url.trim().startsWith("https://")) {
            return@withContext Result.failure(SecurityException("Téléchargement bloqué : HTTPS obligatoire."))
        }
        val tmp = File(targetFile.parentFile, "${targetFile.name}.part")
        try {
            targetFile.parentFile?.mkdirs()
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "ICE-AI-Hybrid-Downloader/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Échec HTTP ${res.code}"))
                }
                val body = res.body ?: return@withContext Result.failure(IllegalStateException("Corps vide"))
                val total = body.contentLength()
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buffer = ByteArray(8192)
                        var copied = 0L
                        var lastPct = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (total > 0) {
                                val pct = ((copied * 100) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tmp.renameTo(targetFile)) {
                    tmp.copyTo(targetFile, overwrite = true)
                    tmp.delete()
                }
                Result.success(targetFile.length())
            }
        } catch (e: Exception) {
            runCatching { if (tmp.exists()) tmp.delete() }
            Result.failure(e)
        }
    }
}
