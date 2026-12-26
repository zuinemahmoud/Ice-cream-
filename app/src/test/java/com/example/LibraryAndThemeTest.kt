package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FREE_LIBRARY_PORTALS
import com.example.data.local.IceDatabase
import com.example.data.local.IslamicLibraryRepository
import com.example.data.network.LibraryNetworkClient
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryAndThemeTest {

    private lateinit var context: Context
    private lateinit var db: IceDatabase
    private lateinit var repo: IslamicLibraryRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = IslamicLibraryRepository(context, db.libraryDao(), LibraryNetworkClient())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `theme modes include all 7 reading and night themes`() {
        val names = ThemeMode.entries.map { it.name }.toSet()
        assertEquals(7, ThemeMode.entries.size)
        assertTrue(names.containsAll(setOf("DARK", "BLACK", "EMERALD", "LIGHT", "SEPIA", "SAND", "SYSTEM")))
        assertEquals("Noir (Nuit)", ThemeMode.BLACK.label)
        assertEquals("Blanc (Clair)", ThemeMode.LIGHT.label)
        assertEquals("Sépia (Papier)", ThemeMode.SEPIA.label)
        assertEquals("Émeraude", ThemeMode.EMERALD.label)
        assertEquals("Sable (Doré)", ThemeMode.SAND.label)
    }

    @Test
    fun `ensureSeededOfflineBasics seeds starter surahs ayahs and nawawi hadiths`() {
        runBlocking {
            repo.ensureSeededOfflineBasics()
            val surahs = repo.surahs.first()
            assertEquals(4, surahs.size)
            assertEquals(listOf(1, 112, 113, 114), surahs.map { it.number })
            assertTrue(surahs.all { it.isDownloaded })

            val downloadedNumbers = db.libraryDao().getDownloadedSurahNumbers().sorted()
            assertEquals(listOf(1, 112, 113, 114), downloadedNumbers)

            val fatihaAyahs = repo.observeAyahs(1).first()
            assertEquals(7, fatihaAyahs.size)

            val nawawi = repo.observeHadiths("nawawi").first()
            assertEquals(3, nawawi.size)

            val offlineMatches = repo.searchHadithsOffline("intentions")
            assertTrue(offlineMatches.isNotEmpty())
        }
    }

    @Test
    fun `readBookPage paginates large text files in 4 KB chunks and handles PDF cleanly`() {
        runBlocking {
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
    }

    @Test
    fun `readBookPage avoids UTF-8 replacement characters across Arabic multi-byte boundaries`() {
        runBlocking {
            val tempArabic = File(context.cacheDir, "sample_arabic_utf8.txt")
            val phrase = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ "
            // Repeat enough times to cross multiple 4096-byte boundaries mid-character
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
    }

    @Test
    fun `free library portals include shamela and waqfeya over https`() {
        assertTrue(FREE_LIBRARY_PORTALS.any { it.url.contains("shamela.ws") })
        assertTrue(FREE_LIBRARY_PORTALS.any { it.url.contains("waqfeya.net") })
        assertTrue(FREE_LIBRARY_PORTALS.all { it.url.startsWith("https://") })
    }
}
