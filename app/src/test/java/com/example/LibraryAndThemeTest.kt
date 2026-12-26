package com.example

import android.content.Context
import com.example.data.local.FREE_LIBRARY_PORTALS
import com.example.data.local.IceDbHelper
import com.example.data.local.IslamicLibraryRepository
import com.example.data.network.LibraryNetworkClient
import com.example.engine.IceTtsManager
import com.example.engine.VoiceLang
import com.example.ui.theme.IceThemePalettes
import com.example.ui.theme.ThemeMode
import java.io.File
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryAndThemeTest {

    private lateinit var context: Context
    private lateinit var db: IceDbHelper
    private lateinit var repo: IslamicLibraryRepository

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        db = IceDbHelper.createInMemoryForTest(context)
        repo = IslamicLibraryRepository(context, db, LibraryNetworkClient())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `theme modes include all 10 reading and night themes and resolve palettes`() {
        val names = ThemeMode.entries.map { it.name }.toSet()
        assertEquals(10, ThemeMode.entries.size)
        assertTrue(
            names.containsAll(
                setOf("DARK", "BLACK", "EMERALD", "OCEAN", "MIDNIGHT", "LIGHT", "SEPIA", "SAND", "SLATE", "SYSTEM")
            )
        )
        assertEquals("Noir (Nuit)", ThemeMode.BLACK.label)
        assertEquals("Blanc (Clair)", ThemeMode.LIGHT.label)
        assertEquals("Sépia (Papier)", ThemeMode.SEPIA.label)
        assertEquals("Émeraude", ThemeMode.EMERALD.label)
        assertEquals("Océan (Nuit)", ThemeMode.OCEAN.label)
        assertEquals("Minuit (Violet)", ThemeMode.MIDNIGHT.label)
        assertEquals("Sable (Doré)", ThemeMode.SAND.label)
        assertEquals("Ardoise (Doux)", ThemeMode.SLATE.label)

        ThemeMode.entries.forEach { mode ->
            val palette = IceThemePalettes.resolve(context, mode)
            assertTrue(palette.primary != 0)
            assertTrue(palette.onBackground != 0)
        }
    }

    @Test
    fun `tts helpers detect arabic script, resolve locale, and split long text safely`() {
        assertTrue(IceTtsManager.containsArabicScript("بِسْمِ اللَّهِ"))
        assertTrue(!IceTtsManager.containsArabicScript("Bonjour le monde"))

        assertEquals("ar", IceTtsManager.resolveLocale("السلام عليكم", VoiceLang.AUTO).language)
        assertEquals(Locale.FRENCH.language, IceTtsManager.resolveLocale("Assalamu alaikum", VoiceLang.AUTO).language)
        assertEquals(Locale.ENGLISH.language, IceTtsManager.resolveLocale("Bonjour", VoiceLang.EN).language)

        val longText = "Première phrase de test. ".repeat(200)
        val chunks = IceTtsManager.chunkTextForTts(longText, maxChunkLen = 300)
        assertTrue(chunks.size > 3)
        assertTrue(chunks.all { it.isNotBlank() && it.length <= 300 })
    }

    @Test
    fun `ensureSeededOfflineBasics seeds starter surahs ayahs and nawawi hadiths`() {
        repo.ensureSeededOfflineBasics()
        val surahs = repo.surahs.value
        assertEquals(4, surahs.size)
        assertEquals(listOf(1, 112, 113, 114), surahs.map { it.number })
        assertTrue(surahs.all { it.isDownloaded })

        val downloadedNumbers = repo.getDownloadedSurahNumbers().sorted()
        assertEquals(listOf(1, 112, 113, 114), downloadedNumbers)

        val fatihaAyahs = repo.getAyahs(1)
        assertEquals(7, fatihaAyahs.size)

        val nawawi = repo.getHadiths("nawawi")
        assertEquals(3, nawawi.size)

        val offlineMatches = repo.searchHadithsOffline("intentions")
        assertTrue(offlineMatches.isNotEmpty())
    }

    @Test
    fun `readBookPage paginates large text files in 4 KB chunks and handles PDF cleanly`() {
        val tempTxt = File(context.cacheDir, "sample_shamela_test.txt")
        val content = buildString {
            repeat(9000) { idx -> append(('a' + (idx % 26))) }
        }
        tempTxt.writeText(content, Charsets.UTF_8)

        val (page0, totalPages) = repo.readBookPage(tempTxt.absolutePath, pageIndex = 0, pageSizeBytes = 4096)
        assertEquals(3, totalPages)
        assertEquals(4096, page0.length)

        val (page2, _) = repo.readBookPage(tempTxt.absolutePath, pageIndex = 2, pageSizeBytes = 4096)
        assertEquals(9000 - 8192, page2.length)
        tempTxt.delete()

        val tempPdf = File(context.cacheDir, "sample.pdf")
        tempPdf.writeBytes(byteArrayOf(0x25, 0x50, 0x44, 0x46))
        val (pdfMsg, pdfPages) = repo.readBookPage(tempPdf.absolutePath, pageIndex = 0)
        assertEquals(1, pdfPages)
        assertTrue(pdfMsg.contains("Document PDF"))
        tempPdf.delete()
    }

    @Test
    fun `readBookPage avoids UTF-8 replacement characters across Arabic multi-byte boundaries`() {
        val tempArabic = File(context.cacheDir, "sample_arabic_utf8.txt")
        val phrase = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ "
        val fullArabic = phrase.repeat(200)
        tempArabic.writeText(fullArabic, Charsets.UTF_8)

        val (_, totalPages) = repo.readBookPage(tempArabic.absolutePath, pageIndex = 0, pageSizeBytes = 4096)
        assertTrue(totalPages >= 3)
        for (p in 0 until totalPages) {
            val (pageText, _) = repo.readBookPage(tempArabic.absolutePath, pageIndex = p, pageSizeBytes = 4096)
            assertTrue("Page $p should not contain U+FFFD replacement char", !pageText.contains('\uFFFD'))
        }
        tempArabic.delete()
    }

    @Test
    fun `free library portals include shamela and waqfeya over https`() {
        assertTrue(FREE_LIBRARY_PORTALS.any { it.url.contains("shamela.ws") })
        assertTrue(FREE_LIBRARY_PORTALS.any { it.url.contains("waqfeya.net") })
        assertTrue(FREE_LIBRARY_PORTALS.all { it.url.startsWith("https://") })
    }

    @Test
    fun `custom radio video and hls streams are classified and live streams skip offline download`() {
        val radio = repo.addCustomAudio("Radio Coran", "https://example.org/radio.mp3", "RADIO")
        assertEquals("RADIO", radio.category)
        assertEquals("DIRECT", radio.durationLabel)

        val mp4 = repo.addCustomAudio("Conférence", "https://example.org/video.mp4", "VIDEO")
        assertEquals("VIDEO", mp4.category)
        assertEquals("MP4", mp4.durationLabel)

        val hls = repo.addCustomAudio("TV Makkah", "https://example.org/live.m3u8", "VIDEO")
        assertEquals("VIDEO_LIVE", hls.category)
        assertEquals("DIRECT", hls.durationLabel)

        val items = repo.audioItems.value
        assertTrue(items.any { it.id == radio.id })
        assertTrue(items.any { it.id == mp4.id })
        assertTrue(items.any { it.id == hls.id })

        val liveDl = repo.downloadAudioOffline(hls) {}
        assertTrue(liveDl.isFailure)
    }
}
