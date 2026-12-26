package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.local.LibraryBookEntity
import com.example.ui.BookReaderState
import com.example.ui.LibraryStatusState
import com.example.ui.components.IslamicTextActionPopup
import com.example.ui.components.IslamicTextPopupData
import com.example.ui.components.ReaderComfortPopup
import com.example.ui.components.containsArabic
import com.example.ui.theme.ThemeMode

@Composable
fun LibraryScreen(
    surahs: List<CachedSurahEntity>,
    selectedSurah: CachedSurahEntity?,
    ayahs: List<CachedAyahEntity>,
    hadiths: List<CachedHadithEntity>,
    hadithSearchResults: List<CachedHadithEntity>,
    books: List<LibraryBookEntity>,
    bookReader: BookReaderState,
    status: LibraryStatusState,
    themeMode: ThemeMode = ThemeMode.DARK,
    readerFontSizeSp: Int = 18,
    showTranslation: Boolean = true,
    favorites: Set<String> = emptySet(),
    onSelectTheme: (ThemeMode) -> Unit = {},
    onFontSizeChange: (Int) -> Unit = {},
    onToggleTranslation: (Boolean) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onDismissStatus: () -> Unit = {},
    onSyncSurahs: () -> Unit,
    onOpenSurah: (CachedSurahEntity) -> Unit,
    onCloseSurah: () -> Unit,
    onDownloadSurah: (CachedSurahEntity) -> Unit,
    onPlayAyah: (CachedAyahEntity, String) -> Unit,
    onSelectHadithCollection: (String) -> Unit,
    onFetchHadiths: (String, Int) -> Unit,
    onSearchHadiths: (String) -> Unit,
    onSearchBooks: (String) -> Unit,
    onDownloadBook: (LibraryBookEntity) -> Unit,
    onOpenBook: (LibraryBookEntity, Int?) -> Unit,
    onCloseBookReader: () -> Unit,
    onDeleteBook: (LibraryBookEntity) -> Unit,
    onImportBookUrl: (String, String) -> Unit,
    onAskAi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showComfortPopup by remember { mutableStateOf(false) }
    var activeTextPopup by remember { mutableStateOf<IslamicTextPopupData?>(null) }
    val tabs = listOf("Coran", "Hadith", "Chamilia & Livres", "Hors ligne")

    if (showComfortPopup) {
        ReaderComfortPopup(
            themeMode = themeMode,
            fontSizeSp = readerFontSizeSp,
            showTranslation = showTranslation,
            onSelectTheme = onSelectTheme,
            onFontSizeChange = onFontSizeChange,
            onToggleTranslation = onToggleTranslation,
            onDismiss = { showComfortPopup = false }
        )
    }

    activeTextPopup?.let { popupData ->
        val fullShareText = buildString {
            appendLine(popupData.header)
            if (popupData.arabicText.isNotBlank()) {
                appendLine()
                appendLine(popupData.arabicText)
            }
            if (popupData.translatedText.isNotBlank()) {
                appendLine()
                appendLine(popupData.translatedText)
            }
        }.trim()

        val matchingAyah = remember(popupData.id, ayahs) {
            if (popupData.id.startsWith("ayah_")) {
                val gNum = popupData.id.removePrefix("ayah_").toIntOrNull()
                ayahs.firstOrNull { it.globalNumber == gNum }
            } else null
        }

        IslamicTextActionPopup(
            data = popupData.copy(isFavorite = popupData.id in favorites),
            onDismiss = { activeTextPopup = null },
            onExplainAi = {
                onAskAi("Explique ce texte islamique (${popupData.header}) et son contexte :\n$fullShareText")
            },
            onSummarizeAi = {
                onAskAi("Résume en 3 points pratiques la leçon à retenir de ce texte (${popupData.header}) :\n$fullShareText")
            },
            onTranslateAi = {
                onAskAi("Traduis en français clair et explique les mots clés arabes de ce texte (${popupData.header}) :\n${popupData.arabicText}")
            },
            onPlayAudio = if (matchingAyah != null && selectedSurah != null) {
                { onPlayAyah(matchingAyah, selectedSurah.transliteration) }
            } else null,
            onCopy = {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cb?.setPrimaryClip(ClipData.newPlainText(popupData.header, fullShareText))
                Toast.makeText(context, "Texte copié", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, popupData.header)
                    putExtra(Intent.EXTRA_TEXT, fullShareText)
                }
                context.startActivity(Intent.createChooser(send, "Partager ${popupData.header}"))
            },
            onToggleFavorite = { onToggleFavorite(popupData.id) }
        )
    }

    // Paginated Zero-RAM Book Reader Modal
    if (bookReader.book != null) {
        Dialog(
            onDismissRequest = onCloseBookReader,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bookReader.book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text(
                                    "Page ${bookReader.pageIndex + 1} / ${bookReader.totalPages}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { showComfortPopup = true }) {
                                Icon(Icons.Filled.Tune, contentDescription = "Confort et thèmes")
                            }
                            IconButton(onClick = {
                                onAskAi("Résume et explique cet extrait du livre « ${bookReader.book.title} » :\n\n${bookReader.pageContent.take(1500)}")
                                onCloseBookReader()
                            }) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = "Résumer avec l'IA")
                            }
                            IconButton(onClick = onCloseBookReader) {
                                Icon(Icons.Filled.Close, contentDescription = "Fermer le lecteur")
                            }
                        }
                    }

                    val rtl = containsArabic(bookReader.pageContent)
                    val readerScroll = rememberScrollState()
                    LaunchedEffect(bookReader.book.id, bookReader.pageIndex) {
                        readerScroll.scrollTo(0)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(readerScroll)
                            .padding(20.dp)
                    ) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            Text(
                                text = bookReader.pageContent,
                                fontSize = readerFontSizeSp.sp,
                                lineHeight = (readerFontSizeSp + 10).sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onOpenBook(bookReader.book, bookReader.pageIndex - 1) },
                                enabled = bookReader.pageIndex > 0
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Précédent")
                            }
                            Text(
                                "${bookReader.pageIndex + 1} / ${bookReader.totalPages}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            OutlinedButton(
                                onClick = { onOpenBook(bookReader.book, bookReader.pageIndex + 1) },
                                enabled = bookReader.pageIndex + 1 < bookReader.totalPages
                            ) {
                                Text("Suivant")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        if (status.statusMessage.isNotBlank()) {
            Surface(
                color = if (status.isError) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = status.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status.isError) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissStatus) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Fermer le message",
                            modifier = Modifier.size(18.dp),
                            tint = if (status.isError) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> QuranTab(
                surahs = surahs,
                selectedSurah = selectedSurah,
                ayahs = ayahs,
                status = status,
                readerFontSizeSp = readerFontSizeSp,
                showTranslation = showTranslation,
                favorites = favorites,
                onOpenComfort = { showComfortPopup = true },
                onToggleFavorite = onToggleFavorite,
                onOpenTextActions = { activeTextPopup = it },
                onSyncSurahs = onSyncSurahs,
                onOpenSurah = onOpenSurah,
                onCloseSurah = onCloseSurah,
                onDownloadSurah = onDownloadSurah,
                onPlayAyah = onPlayAyah,
                onAskAi = onAskAi
            )
            1 -> HadithTab(
                hadiths = hadiths,
                searchResults = hadithSearchResults,
                status = status,
                readerFontSizeSp = readerFontSizeSp,
                showTranslation = showTranslation,
                favorites = favorites,
                onOpenComfort = { showComfortPopup = true },
                onToggleFavorite = onToggleFavorite,
                onOpenTextActions = { activeTextPopup = it },
                onSelectCollection = onSelectHadithCollection,
                onFetchSection = onFetchHadiths,
                onSearchLocal = onSearchHadiths,
                onAskAi = onAskAi
            )
            2 -> BooksAndShamelaTab(
                books = books,
                status = status,
                onlyDownloaded = false,
                onSearchBooks = onSearchBooks,
                onDownloadBook = onDownloadBook,
                onOpenBook = { onOpenBook(it, null) },
                onDeleteBook = onDeleteBook,
                onImportBookUrl = onImportBookUrl
            )
            else -> BooksAndShamelaTab(
                books = books,
                status = status,
                onlyDownloaded = true,
                onSearchBooks = onSearchBooks,
                onDownloadBook = onDownloadBook,
                onOpenBook = { onOpenBook(it, null) },
                onDeleteBook = onDeleteBook,
                onImportBookUrl = onImportBookUrl
            )
        }
    }
}
