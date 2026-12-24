package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DiagnosticScreen
import com.example.ui.screens.DiscoveryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalModelsScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen

private data class NavEntry(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector
)

private val primaryRailItems = listOf(
    NavEntry(AppDestination.HOME, "Accueil", Icons.Filled.Home),
    NavEntry(AppDestination.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    NavEntry(AppDestination.HISTORY, "Histo", Icons.Filled.History),
    NavEntry(AppDestination.PROVIDERS, "Cloud", Icons.Filled.Cloud),
    NavEntry(AppDestination.DISCOVERY, "Modèles", Icons.Filled.Dns),
    NavEntry(AppDestination.LOCAL, "Local", Icons.Filled.Memory),
    NavEntry(AppDestination.MODULES, "Modules", Icons.Filled.AutoAwesome),
    NavEntry(AppDestination.DIAGNOSTIC, "Diag", Icons.Filled.Speed),
    NavEntry(AppDestination.SETTINGS, "Réglages", Icons.Filled.Settings)
)

private val compactBottomItems = listOf(
    NavEntry(AppDestination.HOME, "Accueil", Icons.Filled.Home),
    NavEntry(AppDestination.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    NavEntry(AppDestination.PROVIDERS, "Cloud", Icons.Filled.Cloud),
    NavEntry(AppDestination.MODULES, "Modules", Icons.Filled.AutoAwesome),
    NavEntry(AppDestination.DIAGNOSTIC, "Diag", Icons.Filled.Speed)
)

@Composable
fun IceApp(viewModel: IceViewModel) {
    val context = LocalContext.current
    val currentDest by viewModel.currentDestination.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val allModels by viewModel.allModels.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val conversationCount by viewModel.conversationCount.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val lastUsedEngine by viewModel.lastUsedEngine.collectAsStateWithLifecycle()
    val chatNotice by viewModel.chatNotice.collectAsStateWithLifecycle()
    val pendingFallback by viewModel.pendingFallback.collectAsStateWithLifecycle()
    val pendingLocalOffer by viewModel.pendingLocalOffer.collectAsStateWithLifecycle()
    val memorySnapshot by viewModel.memorySnapshot.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val translatorState by viewModel.translatorState.collectAsStateWithLifecycle()
    val writingState by viewModel.writingState.collectAsStateWithLifecycle()
    val offlineSearchResults by viewModel.offlineSearchResults.collectAsStateWithLifecycle()
    val diagnosticReport by viewModel.diagnosticReport.collectAsStateWithLifecycle()
    val isRunningDiagnostic by viewModel.isRunningDiagnostic.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val toastEvent by viewModel.toastEvent.collectAsStateWithLifecycle()

    LaunchedEffect(toastEvent) {
        toastEvent?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    // Back handler returns secondary screens cleanly to HOME
    BackHandler(enabled = currentDest != AppDestination.HOME) {
        viewModel.navigate(AppDestination.HOME)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useRail = maxWidth >= 700.dp

        val screenContent: @Composable (Modifier) -> Unit = { mod ->
            when (currentDest) {
                AppDestination.HOME -> HomeScreen(
                    providers = providers,
                    conversationCount = conversationCount,
                    memorySnapshot = memorySnapshot,
                    isOnline = isOnline,
                    lastUsedEngine = lastUsedEngine,
                    settings = settings,
                    onNavigate = viewModel::navigate,
                    onNewChat = { viewModel.startNewChat() },
                    modifier = mod
                )
                AppDestination.CHAT -> ChatScreen(
                    conversations = conversations,
                    activeConversationId = activeConvId,
                    messages = activeMessages,
                    isGenerating = isGenerating,
                    lastUsedEngine = lastUsedEngine,
                    chatNotice = chatNotice,
                    settings = settings,
                    memorySnapshot = memorySnapshot,
                    pendingFallback = pendingFallback,
                    pendingLocalOffer = pendingLocalOffer,
                    onSelectConversation = viewModel::openConversation,
                    onNewChat = { viewModel.startNewChat() },
                    onSendMessage = { txt, sys -> viewModel.sendChatMessage(txt, sys) },
                    onStopGeneration = viewModel::stopGeneration,
                    onDismissNotice = viewModel::clearChatNotice,
                    onApproveFallback = viewModel::approveProviderFallback,
                    onDeclineFallback = viewModel::declineProviderFallback,
                    onAcceptLocal = viewModel::acceptLocalFallback,
                    onDeclineLocal = viewModel::declineLocalFallback,
                    modifier = mod
                )
                AppDestination.HISTORY -> HistoryScreen(
                    conversations = conversations,
                    searchQuery = historySearch,
                    onSearchChange = viewModel::updateHistorySearch,
                    onOpenConversation = viewModel::openConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    onClearAll = viewModel::clearAllHistory,
                    onNewChat = { viewModel.startNewChat() },
                    modifier = mod
                )
                AppDestination.PROVIDERS -> ProvidersScreen(
                    providers = providers,
                    onSaveProvider = viewModel::saveProvider,
                    onToggleEnabled = viewModel::toggleProviderEnabled,
                    onDeleteProvider = viewModel::deleteProvider,
                    onGoToDiscovery = { id ->
                        viewModel.selectDiscoveryProvider(id)
                        viewModel.navigate(AppDestination.DISCOVERY)
                    },
                    modifier = mod
                )
                AppDestination.DISCOVERY -> DiscoveryScreen(
                    providers = providers,
                    allModels = allModels,
                    state = discoveryState,
                    onSelectProvider = viewModel::selectDiscoveryProvider,
                    onRefreshModels = viewModel::refreshModelsForSelectedProvider,
                    onAddManualModel = viewModel::addManualModel,
                    onTestModel = { pid, mid -> viewModel.testAndSelectModel(pid, mid, true) },
                    modifier = mod
                )
                AppDestination.LOCAL -> LocalModelsScreen(
                    catalog = viewModel.localEngine.microLlmCatalog,
                    runtimeStatus = viewModel.localEngine.runtimeStatus,
                    compatibilityNote = viewModel.localEngine.backendCompatibilityNote(memorySnapshot),
                    memorySnapshot = memorySnapshot,
                    settings = settings,
                    onToggleLocalEngine = viewModel::updateLocalEngineEnabled,
                    onToggleLowMemoryMode = viewModel::updateLowMemoryMode,
                    onCleanupMemory = viewModel::triggerMemoryCleanup,
                    modifier = mod
                )
                AppDestination.MODULES -> ModulesScreen(
                    translatorState = translatorState,
                    writingState = writingState,
                    offlineSearchResults = offlineSearchResults,
                    localEngine = viewModel.localEngine,
                    onTranslate = viewModel::runTranslation,
                    onWriteAssist = viewModel::runWritingAssistant,
                    onSearchOfflineHistory = viewModel::searchOfflineHistory,
                    modifier = mod
                )
                AppDestination.DIAGNOSTIC -> DiagnosticScreen(
                    report = diagnosticReport,
                    isRunning = isRunningDiagnostic,
                    onRunDiagnostic = viewModel::runDiagnostics,
                    modifier = mod
                )
                AppDestination.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onRoutingModeChange = viewModel::updateRoutingMode,
                    onFallbackConsentChange = viewModel::updateRequireFallbackConsent,
                    onLocalEngineToggle = viewModel::updateLocalEngineEnabled,
                    onLowMemoryToggle = viewModel::updateLowMemoryMode,
                    onMaxHistoryChange = viewModel::updateMaxHistoryMessages,
                    onThemeModeChange = viewModel::updateThemeMode,
                    onSaveSystemPrompt = viewModel::updateDefaultSystemPrompt,
                    modifier = mod
                )
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    primaryRailItems.forEach { item ->
                        NavigationRailItem(
                            selected = currentDest == item.destination,
                            onClick = { viewModel.navigate(item.destination) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, maxLines = 1) }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                screenContent(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        compactBottomItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentDest == item.destination,
                                onClick = { viewModel.navigate(item.destination) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                screenContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}
