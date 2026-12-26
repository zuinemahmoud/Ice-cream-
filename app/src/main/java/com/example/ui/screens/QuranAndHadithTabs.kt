package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CachedAyahEntity
import com.example.data.local.CachedHadithEntity
import com.example.data.local.CachedSurahEntity
import com.example.data.network.SUPPORTED_HADITH_COLLECTIONS
import com.example.ui.LibraryStatusState
import com.example.ui.components.IceCard
import com.example.ui.components.IslamicTextPopupData
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun QuranTab(
    surahs: List<CachedSurahEntity>,
    selectedSurah: CachedSurahEntity?,
    ayahs: List<CachedAyahEntity>,
    status: LibraryStatusState,
    readerFontSizeSp: Int = 18,
    showTranslation: Boolean = true,
    favorites: Set<String> = emptySet(),
    onOpenComfort: () -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onOpenTextActions: (IslamicTextPopupData) -> Unit = {},
    onSyncSurahs: () -> Unit,
    onOpenSurah: (CachedSurahEntity) -> Unit,
    onCloseSurah: () -> Unit,
    onDownloadSurah: (CachedSurahEntity) -> Unit,
    onPlayAyah: (CachedAyahEntity, String) -> Unit,
    onAskAi: (String) -> Unit
) {
    val semantic = LocalIceSemanticColors.current
    var filterQuery by remember { mutableStateOf("") }

    if (selectedSurah != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onCloseSurah) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                        Column {
                            Text(
                                "${selectedSurah.number}. ${selectedSurah.transliteration} · ${selectedSurah.arabicName}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${selectedSurah.frenchName} · ${selectedSurah.ayahsCount} versets",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenComfort,
                            modifier = Modifier.testTag("quran_comfort_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = "Confort et thèmes")
                        }
                        OutlinedButton(onClick = { onDownloadSurah(selectedSurah) }) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (selectedSurah.isDownloaded) "Hors ligne" else "Télécharger")
                        }
                    }
                }
            }

            if (ayahs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Chargement des versets…", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ayahs, key = { "${it.surahNumber}_${it.numberInSurah}" }) { ayah ->
                        val favKey = "ayah_${ayah.globalNumber}"
                        val isFav = favKey in favorites
                        IceCard(
                            onClick = {
                                onOpenTextActions(
                                    IslamicTextPopupData(
                                        id = favKey,
                                        header = "${selectedSurah.transliteration} ${selectedSurah.number}:${ayah.numberInSurah}",
                                        arabicText = ayah.arabicText,
                                        translatedText = ayah.frenchText,
                                        isFavorite = isFav,
                                        canPlayAudio = ayah.audioUrl.isNotBlank()
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = semantic.local.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "Verset ${ayah.numberInSurah}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.local,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onToggleFavorite(favKey) }) {
                                        Icon(
                                            if (isFav) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = "Favori",
                                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onPlayAyah(ayah, selectedSurah.transliteration) }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Écouter ce verset")
                                    }
                                    IconButton(onClick = {
                                        onOpenTextActions(
                                            IslamicTextPopupData(
                                                id = favKey,
                                                header = "${selectedSurah.transliteration} ${selectedSurah.number}:${ayah.numberInSurah}",
                                                arabicText = ayah.arabicText,
                                                translatedText = ayah.frenchText,
                                                isFavorite = isFav,
                                                canPlayAudio = ayah.audioUrl.isNotBlank()
                                            )
                                        )
                                    }) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Actions intelligentes")
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = ayah.arabicText,
                                    fontSize = (readerFontSizeSp + 4).sp,
                                    lineHeight = (readerFontSizeSp + 16).sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (showTranslation && ayah.frenchText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = ayah.frenchText,
                                    fontSize = (readerFontSizeSp - 2).coerceAtLeast(12).sp,
                                    lineHeight = (readerFontSizeSp + 6).sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val filtered = remember(surahs, filterQuery) {
        if (filterQuery.isBlank()) surahs
        else surahs.filter {
            it.transliteration.contains(filterQuery, true) ||
                it.frenchName.contains(filterQuery, true) ||
                it.arabicName.contains(filterQuery) ||
                it.number.toString() == filterQuery.trim()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Le Saint Coran",
                subtitle = "Texte arabe Uthmani, traduction française & audio · Lecture hors ligne",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onOpenComfort) {
                            Icon(Icons.Filled.Tune, contentDescription = "Confort et thèmes")
                        }
                        Button(
                            onClick = onSyncSurahs,
                            enabled = !status.isSyncingSurahs,
                            modifier = Modifier.testTag("sync_quran_button")
                        ) {
                            if (status.isSyncingSurahs) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("114 Sourates")
                        }
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Filtrer une sourate (nom ou numéro)…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered, key = { it.number }) { surah ->
            val isDownloading = status.downloadingSurahNumber == surah.number
            IceCard(onClick = { onOpenSurah(surah) }, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "${surah.number}. ${surah.transliteration}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (surah.isDownloaded) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Hors ligne",
                                    tint = semantic.local,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            "${surah.frenchName} · ${surah.ayahsCount} versets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        surah.arabicName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { onDownloadSurah(surah) },
                        enabled = !isDownloading
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Filled.Download,
                                contentDescription = "Télécharger hors ligne",
                                tint = if (surah.isDownloaded) semantic.local else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HadithTab(
    hadiths: List<CachedHadithEntity>,
    searchResults: List<CachedHadithEntity>,
    status: LibraryStatusState,
    readerFontSizeSp: Int = 18,
    showTranslation: Boolean = true,
    favorites: Set<String> = emptySet(),
    onOpenComfort: () -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onOpenTextActions: (IslamicTextPopupData) -> Unit = {},
    onSelectCollection: (String) -> Unit,
    onFetchSection: (String, Int) -> Unit,
    onSearchLocal: (String) -> Unit,
    onAskAi: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var sectionNum by remember(status.selectedHadithSection) { mutableIntStateOf(status.selectedHadithSection) }
    val baseList = if (searchQuery.isNotBlank()) searchResults else hadiths
    val activeList = remember(baseList, onlyFavorites, favorites) {
        if (onlyFavorites) baseList.filter { "hadith_${it.collectionId}_${it.hadithNumber}" in favorites }
        else baseList
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Recueils de Hadiths",
                subtitle = "Bukhari, Muslim, 40 Nawawi, Abu Dawud, Riyad As-Salihin (en ligne & hors ligne)",
                trailing = {
                    IconButton(onClick = onOpenComfort) {
                        Icon(Icons.Filled.Tune, contentDescription = "Confort et thèmes")
                    }
                }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = onlyFavorites,
                        onClick = { onlyFavorites = !onlyFavorites },
                        label = { Text("Favoris", maxLines = 1) }
                    )
                }
                items(SUPPORTED_HADITH_COLLECTIONS, key = { it.id }) { spec ->
                    FilterChip(
                        selected = status.selectedHadithCollection == spec.id,
                        onClick = {
                            onlyFavorites = false
                            onSelectCollection(spec.id)
                        },
                        label = { Text(spec.title, maxLines = 1) }
                    )
                }
            }
        }

        item {
            IceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeSpec = SUPPORTED_HADITH_COLLECTIONS.firstOrNull { it.id == status.selectedHadithCollection }
                    if (activeSpec?.isSingleFileCollection == false) {
                        OutlinedButton(onClick = {
                            if (sectionNum > 1) sectionNum -= 1
                        }) { Text("- Chap.") }
                        Text("Chapitre $sectionNum", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { sectionNum += 1 }) { Text("+ Chap.") }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onFetchSection(status.selectedHadithCollection, sectionNum) },
                        enabled = !status.isLoadingHadiths,
                        modifier = Modifier.testTag("download_hadith_button")
                    ) {
                        if (status.isLoadingHadiths) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Télécharger")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchLocal(it)
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Rechercher dans les hadiths téléchargés…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (activeList.isEmpty()) {
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (onlyFavorites) "Aucun hadith en favori pour ce recueil. Touchez l'icône signet pour en enregistrer."
                        else "Aucun hadith affiché. Téléchargez un chapitre ou essayez un autre mot-clé.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(activeList, key = { "${it.collectionId}_${it.hadithNumber}" }) { hadith ->
            val favKey = "hadith_${hadith.collectionId}_${hadith.hadithNumber}"
            val isFav = favKey in favorites
            IceCard(
                onClick = {
                    onOpenTextActions(
                        IslamicTextPopupData(
                            id = favKey,
                            header = "${hadith.collectionTitle} #${hadith.hadithNumber}",
                            arabicText = hadith.arabicText,
                            translatedText = hadith.translatedText,
                            isFavorite = isFav,
                            canPlayAudio = false
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${hadith.collectionTitle} #${hadith.hadithNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = { onToggleFavorite(favKey) }) {
                            Icon(
                                if (isFav) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Favori",
                                tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            onOpenTextActions(
                                IslamicTextPopupData(
                                    id = favKey,
                                    header = "${hadith.collectionTitle} #${hadith.hadithNumber}",
                                    arabicText = hadith.arabicText,
                                    translatedText = hadith.translatedText,
                                    isFavorite = isFav,
                                    canPlayAudio = false
                                )
                            )
                        }) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "Actions intelligentes")
                        }
                    }
                }
                if (hadith.grade.isNotBlank()) {
                    Text(
                        "Degré : ${hadith.grade}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (hadith.arabicText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            hadith.arabicText,
                            fontSize = (readerFontSizeSp + 2).sp,
                            lineHeight = (readerFontSizeSp + 12).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (showTranslation && hadith.translatedText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        hadith.translatedText,
                        fontSize = (readerFontSizeSp - 2).coerceAtLeast(12).sp,
                        lineHeight = (readerFontSizeSp + 6).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
