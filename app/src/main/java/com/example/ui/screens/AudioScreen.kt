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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AudioItemEntity
import com.example.engine.AudioPlaybackState
import com.example.ui.LibraryStatusState
import com.example.ui.components.IceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIceSemanticColors

@Composable
fun AudioScreen(
    audioItems: List<AudioItemEntity>,
    playback: AudioPlaybackState,
    status: LibraryStatusState,
    onLoadRadios: () -> Unit,
    onLoadQuranAudio: () -> Unit,
    onLoadPodcastRss: (String, String) -> Unit,
    onSearchStories: (String) -> Unit,
    onAddCustomAudio: (String, String, String) -> Unit,
    onPlayItem: (AudioItemEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit = {},
    onOpenPlayerControls: () -> Unit = {},
    onDismissStatus: () -> Unit = {},
    onDownloadItem: (AudioItemEntity) -> Unit,
    onRemoveOffline: (AudioItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Radios", "Podcasts", "Histoires & Coran", "Hors ligne")

    var rssUrl by remember { mutableStateOf("https://media.rss.com/thesoundofseerah/feed.xml") }
    var storyQuery by remember { mutableStateOf("histoires prophetes seerah") }
    var customTitle by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }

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
                            contentDescription = "Fermer",
                            modifier = Modifier.size(18.dp),
                            tint = if (status.isError) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val filteredList = when (selectedTab) {
            0 -> audioItems.filter { it.category == "RADIO" }
            1 -> audioItems.filter { it.category == "PODCAST" }
            2 -> audioItems.filter { it.category == "HISTOIRE" || it.category == "CORAN_AUDIO" }
            else -> audioItems.filter { it.isDownloaded }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> item {
                    SectionHeader(
                        title = "Radios Islamiques en direct",
                        subtitle = "Stations Coran & rappels via MP3Quran Radios API (HTTPS)",
                        trailing = {
                            Button(
                                onClick = onLoadRadios,
                                enabled = !status.isLoadingAudio,
                                modifier = Modifier.testTag("load_radios_button")
                            ) {
                                if (status.isLoadingAudio) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Radio, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Charger")
                            }
                        }
                    )
                }
                1 -> item {
                    IceCard(modifier = Modifier.fillMaxWidth()) {
                        SectionHeader(
                            title = "Podcasts Islamiques (Flux RSS XML)",
                            subtitle = "Écoutez en ligne ou téléchargez les épisodes MP3 pour le mode hors ligne"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = rssUrl,
                                onValueChange = { rssUrl = it },
                                label = { Text("URL du flux RSS HTTPS") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onLoadPodcastRss(rssUrl, "Podcast") },
                                enabled = !status.isLoadingAudio,
                                modifier = Modifier.testTag("load_podcast_button")
                            ) {
                                Icon(Icons.Filled.Podcasts, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Charger")
                            }
                        }
                    }
                }
                2 -> item {
                    IceCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Histoires des Prophètes, Sira & Récitations Coran", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = storyQuery,
                                onValueChange = { storyQuery = it },
                                placeholder = { Text("Rechercher des histoires audio…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onSearchStories(storyQuery) },
                                enabled = !status.isLoadingAudio
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Histoires")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onLoadQuranAudio,
                                enabled = !status.isLoadingAudio
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Récitations Coran MP3")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Ajouter un fichier audio HTTPS", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customTitle,
                                onValueChange = { customTitle = it },
                                placeholder = { Text("Titre") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customUrl,
                                onValueChange = { customUrl = it },
                                placeholder = { Text("https://…/audio.mp3") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedButton(onClick = {
                                if (customUrl.isNotBlank()) {
                                    onAddCustomAudio(customTitle, customUrl, "HISTOIRE")
                                    customTitle = ""
                                    customUrl = ""
                                }
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                else -> item {
                    SectionHeader(
                        title = "Audios téléchargés hors ligne",
                        subtitle = "Fonctionnent sans Wi-Fi · Stockés localement dans l'appareil"
                    )
                }
            }

            if (filteredList.isEmpty()) {
                item {
                    IceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (selectedTab) {
                                0 -> "Appuyez sur « Charger » pour récupérer la liste en direct des radios islamiques."
                                1 -> "Appuyez sur « Charger » pour importer les épisodes du flux RSS (ou saisissez votre propre flux RSS HTTPS)."
                                2 -> "Recherchez des histoires audio sur Archive.org ou chargez les récitations Coran MP3."
                                else -> "Aucun fichier audio téléchargé hors ligne pour le moment."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredList, key = { it.id }) { item ->
                    AudioRowCard(
                        item = item,
                        isCurrent = playback.currentItem?.id == item.id,
                        isPlaying = playback.currentItem?.id == item.id && playback.isPlaying,
                        isDownloading = status.downloadingAudioId == item.id,
                        progressPct = status.downloadProgressPct,
                        onPlay = { onPlayItem(item) },
                        onTogglePlayPause = onTogglePlayPause,
                        onDownload = { onDownloadItem(item) },
                        onRemoveOffline = { onRemoveOffline(item) }
                    )
                }
            }
        }

        if (playback.currentItem != null) {
            AudioMiniPlayerBar(
                playback = playback,
                onTogglePlayPause = onTogglePlayPause,
                onSeek = onSeek,
                onStop = onStop,
                onRetry = onRetry,
                onOpenControls = onOpenPlayerControls
            )
        }
    }
}

@Composable
private fun AudioRowCard(
    item: AudioItemEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDownloading: Boolean,
    progressPct: Int,
    onPlay: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDownload: () -> Unit,
    onRemoveOffline: () -> Unit
) {
    val semantic = LocalIceSemanticColors.current
    val isRadio = item.category == "RADIO"

    IceCard(
        borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { if (isCurrent) onTogglePlayPause() else onPlay() }
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Écouter",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.isDownloaded) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Hors ligne",
                            tint = semantic.local,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${item.subtitle} · ${item.sourceName}" +
                        if (item.isDownloaded && item.sizeBytes > 0) " · ${item.sizeBytes / 1024} Ko hors ligne" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isRadio) {
                if (item.isDownloaded) {
                    IconButton(onClick = onRemoveOffline) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Supprimer fichier hors ligne",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    IconButton(onClick = onDownload, enabled = !isDownloading) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = "Télécharger hors ligne")
                        }
                    }
                }
            }
        }
        if (isDownloading) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (progressPct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun AudioMiniPlayerBar(
    playback: AudioPlaybackState,
    onTogglePlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit = {},
    onOpenControls: () -> Unit = {}
) {
    val item = playback.currentItem ?: return
    val semantic = LocalIceSemanticColors.current

    Surface(
        onClick = onOpenControls,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_mini_player_bar")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sleepBadge = if (playback.sleepRemainingSeconds > 0) {
                        val m = playback.sleepRemainingSeconds / 60
                        val s = (playback.sleepRemainingSeconds % 60).toString().padStart(2, '0')
                        " · 🌙 $m:$s"
                    } else ""
                    Text(
                        text = when {
                            playback.errorMessage != null -> playback.errorMessage
                            playback.isPreparing -> "Connexion au flux…"
                            playback.isOfflineFile -> "Hors ligne$sleepBadge"
                            else -> "En ligne (HTTPS)$sleepBadge"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (playback.errorMessage != null) MaterialTheme.colorScheme.error
                        else if (playback.isOfflineFile) semantic.local
                        else MaterialTheme.colorScheme.primary
                    )
                }
                if (playback.errorMessage != null) {
                    IconButton(onClick = onRetry) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Réessayer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onTogglePlayPause, enabled = !playback.isPreparing) {
                    if (playback.isPreparing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Lecture"
                        )
                    }
                }
                IconButton(onClick = onStop) {
                    Icon(Icons.Filled.Stop, contentDescription = "Arrêter")
                }
            }
            if (playback.durationMs > 0) {
                Slider(
                    value = playback.positionMs.toFloat().coerceIn(0f, playback.durationMs.toFloat()),
                    onValueChange = { onSeek(it.toInt()) },
                    valueRange = 0f..playback.durationMs.toFloat()
                )
            }
        }
    }
}
