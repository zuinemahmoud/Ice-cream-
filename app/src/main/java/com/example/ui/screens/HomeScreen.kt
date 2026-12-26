package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EngineSource
import com.example.data.local.ProviderEntity
import com.example.engine.MemorySnapshot
import com.example.ui.AppDestination
import com.example.ui.MainSettingsState
import com.example.ui.components.EngineBadge
import com.example.ui.components.IceCard
import com.example.ui.components.RamStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThemeSwatchRow
import com.example.ui.theme.LocalIceSemanticColors
import com.example.ui.theme.ThemeMode

@Composable
fun HomeScreen(
    providers: List<ProviderEntity>,
    conversationCount: Int,
    downloadedBooksCount: Int = 0,
    downloadedAudioCount: Int = 0,
    memorySnapshot: MemorySnapshot,
    isOnline: Boolean,
    lastUsedEngine: EngineSource,
    settings: MainSettingsState,
    onNavigate: (AppDestination) -> Unit,
    onNewChat: () -> Unit,
    onCycleTheme: () -> Unit = {},
    onSelectTheme: (ThemeMode) -> Unit = {},
    onOpenQuickActions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semantic = LocalIceSemanticColors.current
    val activeProvidersCount = providers.count { it.enabled }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ice_hero_banner_1798094440986)
    } else null

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isWide) 210.dp else 220.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_ice_hero_banner_1798094440986,
                        contentDescription = "Bannière ICE AI Hybrid",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE80B1220),
                                        Color(0xAA0B1220),
                                        Color(0x440B1220)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EngineBadge(source = lastUsedEngine)
                            RamStatusPill(snapshot = memorySnapshot)
                        }

                        Column {
                            Text(
                                text = "ICE AI HYBRID",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color(0xFFF0F9FF)
                            )
                            Text(
                                text = "Bibliothèque islamique · Coran, Hadith, Chamilia, Radios & IA",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFBAE6FD),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onNavigate(AppDestination.LIBRARY) },
                                    modifier = Modifier.testTag("home_library_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.cloud,
                                        contentColor = Color(0xFF031B2A)
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Bibliothèque", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = onNewChat,
                                    modifier = Modifier.testTag("home_new_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AddComment,
                                        contentDescription = null,
                                        tint = Color(0xFFE0F2FE),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chat IA", color = Color(0xFFE0F2FE), maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = onCycleTheme,
                                    modifier = Modifier.testTag("home_theme_cycle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Brightness6,
                                        contentDescription = "Changer de thème",
                                        tint = Color(0xFFE0F2FE),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(settings.themeMode.shortLabel, color = Color(0xFFE0F2FE), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Quick Theme Swatches & Intelligent Popup Bar
            item {
                IceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Thèmes instantanés (${ThemeMode.entries.size})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Actuel : ${settings.themeMode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenQuickActions,
                            modifier = Modifier.testTag("home_quick_actions_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Actions rapides", maxLines = 1, softWrap = false)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    ThemeSwatchRow(selected = settings.themeMode, onSelect = onSelectTheme)
                }
            }

            // Live 3-Engine Telemetry Row
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusTile(
                            title = "Moteur Cloud",
                            value = "$activeProvidersCount / 3 profils",
                            subtitle = if (isOnline) "Wi-Fi / Réseau actif" else "Hors ligne",
                            accent = semantic.cloud,
                            icon = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.PROVIDERS) }
                        )
                        StatusTile(
                            title = "Routeur IA",
                            value = settings.routingMode.label,
                            subtitle = if (settings.requireFallbackConsent) "Consentement secours ON" else "Bascule auto",
                            accent = semantic.backup,
                            icon = Icons.Filled.Hub,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.SETTINGS) }
                        )
                        StatusTile(
                            title = "Mémoire & Local",
                            value = "${memorySnapshot.availableRamMb} Mo libres",
                            subtitle = "Total ${memorySnapshot.totalRamMb} Mo · ${memorySnapshot.headroomLabel}",
                            accent = semantic.local,
                            icon = Icons.Filled.Memory,
                            progress = memorySnapshot.usedRamRatio,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(AppDestination.LOCAL) }
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusTile(
                                title = "Cloud",
                                value = "$activeProvidersCount / 3",
                                subtitle = if (isOnline) "En ligne" else "Hors ligne",
                                accent = semantic.cloud,
                                icon = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(AppDestination.PROVIDERS) }
                            )
                            StatusTile(
                                title = "Routeur",
                                value = settings.routingMode.label,
                                subtitle = if (settings.requireFallbackConsent) "Secours validé" else "Auto",
                                accent = semantic.backup,
                                icon = Icons.Filled.Hub,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(AppDestination.SETTINGS) }
                            )
                        }
                        StatusTile(
                            title = "Mémoire adaptative & Moteur Local",
                            value = "${memorySnapshot.availableRamMb} Mo libres / ${memorySnapshot.totalRamMb} Mo",
                            subtitle = "Marge ${memorySnapshot.headroomLabel} · Utilitaires hors ligne prêts",
                            accent = semantic.local,
                            icon = Icons.Filled.Memory,
                            progress = memorySnapshot.usedRamRatio,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onNavigate(AppDestination.LOCAL) }
                        )
                    }
                }
            }

            // Quick Navigation Grid
            item {
                SectionHeader(
                    title = "Accès rapide",
                    subtitle = "Architecture modulaire optimisée tablette 1280 × 800"
                )
            }

            item {
                val actions = listOf(
                    QuickActionItem(
                        title = "Coran & Hadith",
                        subtitle = "Chamilia · $downloadedBooksCount livres",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        accent = semantic.local,
                        destination = AppDestination.LIBRARY,
                        testTag = "tile_library"
                    ),
                    QuickActionItem(
                        title = "Radios & Audio",
                        subtitle = "Podcasts · $downloadedAudioCount hors ligne",
                        icon = Icons.Filled.Radio,
                        accent = semantic.cloud,
                        destination = AppDestination.AUDIO,
                        testTag = "tile_audio"
                    ),
                    QuickActionItem(
                        title = "Nouveau Chat",
                        subtitle = "Assistant IA hybride",
                        icon = Icons.AutoMirrored.Filled.Chat,
                        accent = semantic.cloud,
                        destination = AppDestination.CHAT,
                        testTag = "tile_chat"
                    ),
                    QuickActionItem(
                        title = "Historique",
                        subtitle = "$conversationCount enregistrées",
                        icon = Icons.Filled.History,
                        accent = MaterialTheme.colorScheme.primary,
                        destination = AppDestination.HISTORY,
                        testTag = "tile_history"
                    ),
                    QuickActionItem(
                        title = "Modules IA",
                        subtitle = "Traduction & rédaction",
                        icon = Icons.Filled.AutoAwesome,
                        accent = semantic.cloud,
                        destination = AppDestination.MODULES,
                        testTag = "tile_modules"
                    ),
                    QuickActionItem(
                        title = "AI Providers",
                        subtitle = "3 profils max · HTTPS",
                        icon = Icons.Filled.Cloud,
                        accent = semantic.cloud,
                        destination = AppDestination.PROVIDERS,
                        testTag = "tile_providers"
                    ),
                    QuickActionItem(
                        title = "Model Discovery",
                        subtitle = "/v1/models & tests",
                        icon = Icons.Filled.Dns,
                        accent = semantic.backup,
                        destination = AppDestination.DISCOVERY,
                        testTag = "tile_discovery"
                    ),
                    QuickActionItem(
                        title = "Local & RAM",
                        subtitle = "${memorySnapshot.availableRamMb} Mo libres",
                        icon = Icons.Filled.Memory,
                        accent = semantic.local,
                        destination = AppDestination.LOCAL,
                        testTag = "tile_local"
                    ),
                    QuickActionItem(
                        title = "Diagnostic",
                        subtitle = "Wi-Fi, DNS, TLS, CPU",
                        icon = Icons.Filled.Speed,
                        accent = semantic.backup,
                        destination = AppDestination.DIAGNOSTIC,
                        testTag = "tile_diagnostic"
                    ),
                    QuickActionItem(
                        title = "Réglages",
                        subtitle = "Thèmes & mémoire",
                        icon = Icons.Filled.Settings,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        destination = AppDestination.SETTINGS,
                        testTag = "tile_settings"
                    )
                )

                val cols = if (isWide) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    actions.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                IceCard(
                                    onClick = {
                                        if (item.title == "Nouveau Chat") onNewChat()
                                        else onNavigate(item.destination)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(item.testTag)
                                ) {
                                    Surface(
                                        color = item.accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.title,
                                                tint = item.accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class QuickActionItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val destination: AppDestination,
    val testTag: String
)

@Composable
private fun StatusTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    IceCard(onClick = onClick, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (progress != null) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = accent.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}
