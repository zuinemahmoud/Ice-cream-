package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.AudioPlaybackState
import com.example.engine.MemorySnapshot
import com.example.engine.RoutingMode
import com.example.ui.AppDestination
import com.example.ui.theme.LocalIceSemanticColors
import com.example.ui.theme.ThemeMode

data class SmartSuggestion(
    val title: String,
    val subtitle: String,
    val actionLabel: String,
    val accent: Color,
    val icon: ImageVector,
    val onAction: () -> Unit
)

data class IslamicTextPopupData(
    val id: String,
    val header: String,
    val arabicText: String,
    val translatedText: String,
    val isFavorite: Boolean,
    val canPlayAudio: Boolean = false
)

/**
 * Intelligent Quick Actions Popup: context-aware suggestions, live RAM bar,
 * 1-tap theme swatches, routing switcher, and fast navigation across all modules.
 */
@Composable
fun QuickActionsPopup(
    currentDest: AppDestination,
    memorySnapshot: MemorySnapshot,
    isOnline: Boolean,
    themeMode: ThemeMode,
    routingMode: RoutingMode,
    readerFontSizeSp: Int,
    downloadedBooksCount: Int,
    downloadedAudioCount: Int,
    lastReadSurahNumber: Int?,
    onDismiss: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onNewChat: () -> Unit,
    onCleanupRam: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectRouting: (RoutingMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onOpenLastSurah: (Int) -> Unit
) {
    val semantic = LocalIceSemanticColors.current

    // Contextual smart suggestion based on real device & app state
    val smartSuggestion = when {
        memorySnapshot.lowMemoryFlag || memorySnapshot.availableRamMb < 140 -> SmartSuggestion(
            title = "Mémoire vive très basse (${memorySnapshot.availableRamMb} Mo)",
            subtitle = "Libérez le cache avant d'ouvrir un grand livre ou l'IA.",
            actionLabel = "Libérer",
            accent = MaterialTheme.colorScheme.error,
            icon = Icons.Filled.CleaningServices,
            onAction = { onCleanupRam() }
        )
        !isOnline && (downloadedBooksCount > 0 || downloadedAudioCount > 0) -> SmartSuggestion(
            title = "Mode hors ligne détecté",
            subtitle = "$downloadedBooksCount livres et $downloadedAudioCount audios prêts sans Wi-Fi.",
            actionLabel = "Ouvrir",
            accent = semantic.local,
            icon = Icons.AutoMirrored.Filled.MenuBook,
            onAction = {
                onDismiss()
                onNavigate(AppDestination.LIBRARY)
            }
        )
        lastReadSurahNumber != null && currentDest != AppDestination.LIBRARY -> SmartSuggestion(
            title = "Reprendre la lecture du Coran",
            subtitle = "Dernière sourate consultée : n° $lastReadSurahNumber",
            actionLabel = "Lire",
            accent = semantic.local,
            icon = Icons.Filled.Bookmark,
            onAction = {
                onDismiss()
                onOpenLastSurah(lastReadSurahNumber)
            }
        )
        else -> SmartSuggestion(
            title = "Assistant rapide prêt",
            subtitle = "Posez une question, traduisez ou écoutez une radio en direct.",
            actionLabel = "Chat IA",
            accent = semantic.cloud,
            icon = Icons.Filled.AutoAwesome,
            onAction = {
                onDismiss()
                onNewChat()
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 680.dp)
                .testTag("quick_actions_popup")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text("Accès rapides intelligents", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (isOnline) "En ligne · ${memorySnapshot.availableRamMb} Mo libres"
                                else "Hors ligne · ${memorySnapshot.availableRamMb} Mo libres",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("quick_actions_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer")
                    }
                }

                // Smart Contextual Card
                Surface(
                    color = smartSuggestion.accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, smartSuggestion.accent.copy(alpha = 0.38f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = smartSuggestion.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                smartSuggestion.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                smartSuggestion.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = smartSuggestion.onAction,
                            modifier = Modifier.testTag("smart_suggestion_action")
                        ) {
                            Text(smartSuggestion.actionLabel, maxLines = 1, softWrap = false)
                        }
                    }
                }

                // Live Memory Gauge
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Mémoire (${memorySnapshot.headroomLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${memorySnapshot.availableRamMb} / ${memorySnapshot.totalRamMb} Mo libres",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { memorySnapshot.usedRamRatio },
                        color = if (memorySnapshot.availableRamMb < 140) MaterialTheme.colorScheme.error else semantic.local,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                // Quick Launch Grid (3x2 or 2x3 compact actions)
                Text("Actions instantanées", style = MaterialTheme.typography.titleSmall)
                val tiles = listOf(
                    Triple("Coran & Hadith", Icons.AutoMirrored.Filled.MenuBook) {
                        onDismiss(); onNavigate(AppDestination.LIBRARY)
                    },
                    Triple("Radios & Audio", Icons.Filled.Radio) {
                        onDismiss(); onNavigate(AppDestination.AUDIO)
                    },
                    Triple("Nouveau Chat", Icons.AutoMirrored.Filled.Chat) {
                        onDismiss(); onNewChat()
                    },
                    Triple("Libérer RAM", Icons.Filled.CleaningServices) {
                        onCleanupRam()
                    },
                    Triple("Historique", Icons.Filled.History) {
                        onDismiss(); onNavigate(AppDestination.HISTORY)
                    },
                    Triple("Diagnostic", Icons.Filled.Speed) {
                        onDismiss(); onNavigate(AppDestination.DIAGNOSTIC)
                    }
                )
                tiles.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (label, icon, action) ->
                            Surface(
                                onClick = action,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = label,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Instant Theme Swatches (7 themes)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Thème instantané", style = MaterialTheme.typography.titleSmall)
                }
                ThemeSwatchRow(selected = themeMode, onSelect = onSelectTheme)

                // Live Reader Font Size Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Taille de lecture : ${readerFontSizeSp} sp",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "Coran / Hadith / Livres",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = readerFontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 14f..26f,
                    steps = 5
                )

                // Fast Routing Mode Switcher
                Text("Mode moteur IA", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RoutingMode.entries) { mode ->
                        FilterChip(
                            selected = routingMode == mode,
                            onClick = { onSelectRouting(mode) },
                            label = { Text(mode.label, maxLines = 1) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = {
                        onDismiss()
                        onNavigate(AppDestination.SETTINGS)
                    }) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tous les réglages")
                    }
                }
            }
        }
    }
}

/**
 * Reusable 1-tap theme swatch selector showing real background & accent previews for all 7 themes.
 */
@Composable
fun ThemeSwatchRow(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(ThemeMode.entries, key = { it.name }) { mode ->
            val isSelected = mode == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("theme_swatch_${mode.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(mode.previewBg)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else mode.previewAccent.copy(alpha = 0.7f),
                            shape = CircleShape
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(mode.previewAccent)
                    )
                    if (isSelected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Actif",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = mode.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Intelligent Action Popup for Quran Ayahs & Hadiths:
 * AI Tafsir/Explain, AI Lesson Summary, Translate, Listen, Copy, Share, Favorite.
 */
@Composable
fun IslamicTextActionPopup(
    data: IslamicTextPopupData,
    onDismiss: () -> Unit,
    onExplainAi: () -> Unit,
    onSummarizeAi: () -> Unit,
    onTranslateAi: () -> Unit,
    onPlayAudio: (() -> Unit)?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("islamic_text_action_popup")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        data.header,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (data.isFavorite) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Favori",
                            tint = if (data.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer")
                    }
                }

                if (data.arabicText.isNotBlank()) {
                    Text(
                        data.arabicText.take(220) + if (data.arabicText.length > 220) "…" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                PopupActionRow(Icons.Filled.AutoAwesome, "Expliquer (Tafsir / Contexte IA)", MaterialTheme.colorScheme.primary) {
                    onDismiss(); onExplainAi()
                }
                PopupActionRow(Icons.Filled.Lightbulb, "Résumer la leçon pratique (IA)", MaterialTheme.colorScheme.tertiary) {
                    onDismiss(); onSummarizeAi()
                }
                PopupActionRow(Icons.Filled.Translate, "Traduire & clarifier les mots clés", MaterialTheme.colorScheme.secondary) {
                    onDismiss(); onTranslateAi()
                }
                if (data.canPlayAudio && onPlayAudio != null) {
                    PopupActionRow(Icons.Filled.PlayArrow, "Écouter la récitation audio", MaterialTheme.colorScheme.primary) {
                        onDismiss(); onPlayAudio()
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopy(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copier")
                    }
                    OutlinedButton(
                        onClick = { onShare(); onDismiss() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Partager")
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupActionRow(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * Expanded Audio Controls & Sleep Timer Popup opened from the mini-player bar.
 */
@Composable
fun AudioQuickControlsPopup(
    playback: AudioPlaybackState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipBy: (Int) -> Unit,
    onSeek: (Int) -> Unit,
    onRetry: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onStop: () -> Unit
) {
    val item = playback.currentItem ?: return
    val semantic = LocalIceSemanticColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("audio_controls_popup")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                playback.errorMessage != null -> playback.errorMessage
                                playback.isOfflineFile -> "Lecture hors ligne · ${item.sourceName}"
                                else -> "Streaming HTTPS · ${item.sourceName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (playback.errorMessage != null) MaterialTheme.colorScheme.error
                            else if (playback.isOfflineFile) semantic.local
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer")
                    }
                }

                if (playback.durationMs > 0) {
                    Column {
                        Slider(
                            value = playback.positionMs.toFloat().coerceIn(0f, playback.durationMs.toFloat()),
                            onValueChange = { onSeek(it.toInt()) },
                            valueRange = 0f..playback.durationMs.toFloat()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatTimeMs(playback.positionMs), style = MaterialTheme.typography.labelSmall)
                            Text(formatTimeMs(playback.durationMs), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSkipBy(-15_000) },
                        enabled = playback.durationMs > 0
                    ) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Reculer 15s")
                    }
                    Button(
                        onClick = onTogglePlayPause,
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(
                            if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Lecture"
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (playback.isPlaying) "Pause" else "Écouter")
                    }
                    IconButton(
                        onClick = { onSkipBy(15_000) },
                        enabled = playback.durationMs > 0
                    ) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Avancer 15s")
                    }
                }

                if (playback.errorMessage != null) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Réessayer la connexion")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(
                        if (playback.sleepRemainingSeconds > 0) {
                            "Minuteur de nuit : ${playback.sleepRemainingSeconds / 60}:${(playback.sleepRemainingSeconds % 60).toString().padStart(2, '0')}"
                        } else {
                            "Minuteur d'arrêt nocturne"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0 to "Off", 10 to "10 min", 20 to "20 min", 30 to "30 min", 60 to "60 min")) { (mins, label) ->
                        val active = if (mins == 0) playback.sleepRemainingSeconds == 0
                        else playback.sleepRemainingSeconds in ((mins - 10) * 60 + 1)..(mins * 60)
                        FilterChip(
                            selected = active,
                            onClick = { onSetSleepTimer(mins) },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onStop(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Arrêter complètement la lecture")
                }
            }
        }
    }
}

/**
 * Compact Theme & Reading Comfort Popup for Library/Book Reader.
 */
@Composable
fun ReaderComfortPopup(
    themeMode: ThemeMode,
    fontSizeSp: Int,
    showTranslation: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onToggleTranslation: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reader_comfort_popup")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Confort de lecture & Thèmes", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer")
                    }
                }
                ThemeSwatchRow(selected = themeMode, onSelect = onSelectTheme)
                Text("Taille du texte : ${fontSizeSp} sp", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = fontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 14f..26f,
                    steps = 5
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Afficher la traduction française", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showTranslation, onCheckedChange = onToggleTranslation)
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Terminé")
                }
            }
        }
    }
}

private fun formatTimeMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "$min:${sec.toString().padStart(2, '0')}"
}
