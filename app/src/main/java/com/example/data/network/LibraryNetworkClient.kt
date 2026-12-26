package com.example.data.network

import android.util.Xml
import com.example.data.local.AudioItemEntity
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.LibraryBookEntity
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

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

data class PodcastSearchHit(
    val collectionId: Long,
    val title: String,
    val author: String,
    val feedUrl: String,
    val episodeCount: Int
)

/**
 * Pure Android SDK HttpsURLConnection client (API 14+) replacing OkHttp/Coroutines for
 * ultra-light 500 MB RAM operation and direct 8 KB buffered disk downloads.
 */
class LibraryNetworkClient {

    private fun openHttpsFollowingSafeRedirects(url: String, accept: String, userAgent: String): HttpsURLConnection {
        var current = url.trim()
        var hops = 0
        while (hops < 4) {
            if (!current.startsWith("https://")) {
                throw SecurityException("HTTPS obligatoire : $current")
            }
            val conn = (URL(current).openConnection() as? HttpsURLConnection)
                ?: throw SecurityException("HTTPS requis : $current")
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.setRequestProperty("Accept", accept)
            conn.setRequestProperty("User-Agent", userAgent)
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location").orEmpty().trim()
                conn.disconnect()
                if (loc.isEmpty()) throw IllegalStateException("Redirection vide ($code)")
                val resolved = if (loc.startsWith("https://")) loc
                else if (loc.startsWith("/")) URL(URL(current), loc).toString()
                else throw SecurityException("Redirection non-HTTPS bloquée : $loc")
                current = resolved
                hops++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Trop de redirections HTTPS")
    }

    private fun fetchString(url: String, maxBytes: Int = 1024 * 1024): Result<String> {
        if (!url.trim().startsWith("https://")) {
            return Result.failure(SecurityException("HTTPS obligatoire : $url"))
        }
        var conn: HttpsURLConnection? = null
        return try {
            conn = openHttpsFollowingSafeRedirects(
                url = url,
                accept = "application/json, application/xml, text/xml, text/plain, */*",
                userAgent = "ICE-AI-Hybrid-Library/1.0"
            )
            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("HTTP $code sur $url"))
            }
            val baos = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buf = ByteArray(8192)
                var total = 0
                while (total < maxBytes) {
                    val toRead = minOf(buf.size, maxBytes - total)
                    val n = input.read(buf, 0, toRead)
                    if (n <= 0) break
                    baos.write(buf, 0, n)
                    total += n
                }
            }
            Result.success(String(baos.toByteArray(), Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun fetchSurahIndex(): Result<List<CachedSurahEntity>> {
        return fetchString("https://api.alquran.cloud/v1/surah").mapCatching { raw ->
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

    fun fetchSurahVerses(surahNumber: Int): Result<List<CachedAyahEntity>> {
        val url = "https://api.alquran.cloud/v1/surah/$surahNumber/editions/quran-uthmani,fr.hamidullah,en.sahih"
        return fetchString(url, maxBytes = 1536 * 1024).mapCatching { raw ->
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

    fun fetchHadiths(spec: HadithCollectionSpec, sectionNumber: Int = 1): Result<List<CachedHadithEntity>> {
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

        val trRes = fetchString(trUrl, maxBytes = 1024 * 1024)
        val arRes = fetchString(arUrl, maxBytes = 1024 * 1024)

        val trJson = trRes.getOrNull()
        val arJson = arRes.getOrNull()
        if (trJson == null && arJson == null) {
            return Result.failure(
                trRes.exceptionOrNull() ?: arRes.exceptionOrNull() ?: IllegalStateException("Hadiths indisponibles")
            )
        }

        return runCatching {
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

    fun searchArchiveBooks(query: String): Result<List<LibraryBookEntity>> {
        val clean = query.trim().ifEmpty { "islam quran hadith shamela" }
        val encoded = URLEncoder.encode("($clean) AND mediatype:texts", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=language&rows=10&page=1&output=json"
        return fetchString(url, maxBytes = 512 * 1024).mapCatching { raw ->
            val docs = JSONObject(raw).getJSONObject("response").getJSONArray("docs")
            val out = mutableListOf<LibraryBookEntity>()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val id = doc.optString("identifier", "").trim()
                if (id.isNotEmpty()) {
                    val title = doc.optString("title", id)
                    val author = doc.optString("creator", "Archive.org")
                    val lang = doc.optString("language", "multi")
                    val (format, dlUrl) = resolveArchiveDownloadableBook(id)
                        ?: ("WEB" to "https://archive.org/details/$id")
                    out.add(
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
                    )
                }
            }
            out
        }
    }

    private fun resolveArchiveDownloadableBook(identifier: String): Pair<String, String>? {
        val metaRaw = fetchString("https://archive.org/metadata/$identifier/files", maxBytes = 512 * 1024)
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

    fun searchGutendexBooks(query: String): Result<List<LibraryBookEntity>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://gutendex.com/books?search=$encoded&mime_type=text%2F"
        return fetchString(url, maxBytes = 512 * 1024).mapCatching { raw ->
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

    fun fetchIslamicRadios(): Result<List<AudioItemEntity>> {
        val combined = mutableListOf<AudioItemEntity>()
        val urls = listOf(
            "FR" to "https://www.mp3quran.net/api/v3/radios?language=fr",
            "AR" to "https://www.mp3quran.net/api/v3/radios?language=ar",
            "FR" to "https://api.mp3quran.net/v4/radios?locale=fr",
            "AR" to "https://api.mp3quran.net/v4/radios?locale=ar"
        )
        var lastError: Throwable? = null
        for ((langTag, url) in urls) {
            if (url.contains("/v4/") && combined.any { it.subtitle.endsWith(langTag) }) continue
            val res = fetchString(url, maxBytes = 512 * 1024)
            res.onSuccess { raw ->
                val root = JSONObject(raw)
                val arr = root.optJSONArray("radios") ?: root.optJSONArray("data") ?: return@onSuccess
                for (i in 0 until minOf(arr.length(), 30)) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optInt("id", i)
                    val name = obj.optString("name", obj.optString("title", "Radio $id")).trim()
                    val stream = obj.optString("url", obj.optString("stream_url", ""))
                        .trim().replace("http://", "https://")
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
        return if (combined.isEmpty() && err != null) Result.failure(err)
        else Result.success(combined.distinctBy { it.streamUrl })
    }

    fun fetchQuranReciters(): Result<List<AudioItemEntity>> {
        val url = "https://www.mp3quran.net/api/v3/reciters?language=fr"
        return fetchString(url, maxBytes = 1024 * 1024).mapCatching { raw ->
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

    fun fetchPodcastRss(feedUrl: String, sourceLabel: String = "Podcast RSS"): Result<List<AudioItemEntity>> {
        return fetchString(feedUrl, maxBytes = 1024 * 1024).mapCatching { xmlRaw ->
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

    fun searchArchiveStoriesAudio(query: String): Result<List<AudioItemEntity>> {
        val clean = query.trim().ifEmpty { "histoires prophetes seerah islam" }
        val encoded = URLEncoder.encode("($clean) AND mediatype:audio", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&rows=8&page=1&output=json"
        return fetchString(url, maxBytes = 512 * 1024).mapCatching { raw ->
            val docs = JSONObject(raw).getJSONObject("response").getJSONArray("docs")
            val out = mutableListOf<AudioItemEntity>()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val id = doc.optString("identifier", "").trim()
                if (id.isNotEmpty()) {
                    val title = doc.optString("title", id)
                    val creator = doc.optString("creator", "Archive Audio")
                    val mp3Url = resolveArchiveFirstMp3(id) ?: continue
                    out.add(
                        AudioItemEntity(
                            id = "story_${id.hashCode()}",
                            title = title.take(120),
                            category = "HISTOIRE",
                            subtitle = creator.take(60),
                            sourceName = "Archive.org Audio",
                            streamUrl = mp3Url,
                            durationLabel = "MP3"
                        )
                    )
                }
            }
            out
        }
    }

    private fun resolveArchiveFirstMp3(identifier: String): String? {
        val metaRaw = fetchString("https://archive.org/metadata/$identifier/files", maxBytes = 512 * 1024)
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

    fun searchPodcasts(query: String): Result<List<PodcastSearchHit>> {
        val clean = query.trim().ifEmpty { "islam seerah coran" }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&term=$encoded&limit=12"
        return fetchString(url, maxBytes = 512 * 1024).mapCatching { raw ->
            val arr = JSONObject(raw).optJSONArray("results") ?: return@mapCatching emptyList()
            val out = mutableListOf<PodcastSearchHit>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val feed = obj.optString("feedUrl", "").trim().replace("http://", "https://")
                if (!feed.startsWith("https://")) continue
                out.add(
                    PodcastSearchHit(
                        collectionId = obj.optLong("collectionId", i.toLong()),
                        title = obj.optString("collectionName", "Podcast").take(100),
                        author = obj.optString("artistName", "").take(80),
                        feedUrl = feed,
                        episodeCount = obj.optInt("trackCount", 0)
                    )
                )
            }
            out.distinctBy { it.feedUrl }
        }
    }

    fun fetchLiveTvVideos(): Result<List<AudioItemEntity>> {
        val urls = listOf(
            "https://api.mp3quran.net/v4/tv?locale=fr",
            "https://www.mp3quran.net/api/v3/live-tv?language=fr",
            "https://www.mp3quran.net/api/v3/live-tv?language=ar"
        )
        var lastError: Throwable? = null
        val found = mutableListOf<AudioItemEntity>()
        for (url in urls) {
            val res = fetchString(url, maxBytes = 256 * 1024)
            res.onSuccess { raw ->
                val root = JSONObject(raw)
                val arr = root.optJSONArray("livetv")
                    ?: root.optJSONArray("tv")
                    ?: root.optJSONArray("data")
                    ?: return@onSuccess
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", i)
                    val name = obj.optString("name", obj.optString("title", "TV Coran $id")).trim()
                    val stream = obj.optString("url", obj.optString("stream_url", ""))
                        .trim().replace("http://", "https://")
                    if (stream.startsWith("https://")) {
                        found.add(
                            AudioItemEntity(
                                id = "tv_${stream.hashCode()}",
                                title = name.take(100),
                                category = "VIDEO_LIVE",
                                subtitle = "Chaîne TV islamique en direct",
                                sourceName = "MP3Quran Live TV",
                                streamUrl = stream,
                                durationLabel = "DIRECT"
                            )
                        )
                    }
                }
            }.onFailure { lastError = it }
            if (found.isNotEmpty()) break
        }
        val err = lastError
        return if (found.isEmpty() && err != null) Result.failure(err)
        else Result.success(found.distinctBy { it.streamUrl })
    }

    fun searchArchiveVideos(query: String): Result<List<AudioItemEntity>> {
        val clean = query.trim().ifEmpty { "quran islam lecture seerah" }
        val encoded = URLEncoder.encode("($clean) AND mediatype:movies", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&rows=8&page=1&output=json"
        return fetchString(url, maxBytes = 512 * 1024).mapCatching { raw ->
            val docs = JSONObject(raw).getJSONObject("response").getJSONArray("docs")
            val out = mutableListOf<AudioItemEntity>()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val id = doc.optString("identifier", "").trim()
                if (id.isNotEmpty()) {
                    val title = doc.optString("title", id)
                    val creator = doc.optString("creator", "Archive Video")
                    val mp4Info = resolveArchiveBestMp4(id) ?: continue
                    val (mp4Url, sizeMb) = mp4Info
                    out.add(
                        AudioItemEntity(
                            id = "vid_${id.hashCode()}",
                            title = title.take(120),
                            category = "VIDEO",
                            subtitle = creator.take(60),
                            sourceName = "Archive.org Vidéo",
                            streamUrl = mp4Url,
                            durationLabel = if (sizeMb > 0) "${sizeMb} Mo" else "MP4"
                        )
                    )
                }
            }
            out
        }
    }

    private fun resolveArchiveBestMp4(identifier: String): Pair<String, Int>? {
        val metaRaw = fetchString("https://archive.org/metadata/$identifier/files", maxBytes = 512 * 1024)
            .getOrNull() ?: return null
        return try {
            val files = JSONObject(metaRaw).optJSONArray("result") ?: return null
            var bestName: String? = null
            var bestSize = Long.MAX_VALUE
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name", "")
                if (!name.endsWith(".mp4", ignoreCase = true)) continue
                val size = f.optString("size", "0").toLongOrNull() ?: 0L
                if (size in 200_000L until bestSize) {
                    bestSize = size
                    bestName = name
                } else if (bestName == null) {
                    bestName = name
                    bestSize = size
                }
            }
            bestName?.let { name ->
                val url = "https://archive.org/download/$identifier/${URLEncoder.encode(name, "UTF-8").replace("+", "%20")}"
                val mb = if (bestSize in 1L..Long.MAX_VALUE - 1) ((bestSize / (1024L * 1024L)).toInt()).coerceAtLeast(1) else 0
                url to mb
            }
        } catch (_: Exception) {
            null
        }
    }

    fun downloadFileToDisk(
        url: String,
        targetFile: File,
        onProgress: (Int) -> Unit = {}
    ): Result<Long> {
        if (!url.trim().startsWith("https://")) {
            return Result.failure(SecurityException("Téléchargement bloqué : HTTPS obligatoire."))
        }
        val tmp = File(targetFile.parentFile, "${targetFile.name}.part")
        var conn: HttpsURLConnection? = null
        return try {
            targetFile.parentFile?.mkdirs()
            conn = openHttpsFollowingSafeRedirects(
                url = url,
                accept = "*/*",
                userAgent = "ICE-AI-Hybrid-Downloader/1.0"
            )
            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("Échec HTTP $code"))
            }
            val total = conn.contentLength.toLong()
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(8192)
                    var copied = 0L
                    var lastPct = -1
                    while (true) {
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
        } catch (e: Exception) {
            runCatching { if (tmp.exists()) tmp.delete() }
            Result.failure(e)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
