package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioQuickControlsPopup
import com.example.ui.components.QuickActionsPopup
import com.example.ui.screens.AudioMiniPlayerBar
import com.example.ui.screens.AudioScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DiagnosticScreen
import com.example.ui.screens.DiscoveryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LocalModelsScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ThemeMode

private data class NavEntry(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector
)

private val primaryRailItems = listOf(
    NavEntry(AppDestination.HOME, "Accueil", Icons.Filled.Home),
    NavEntry(AppDestination.LIBRARY, "Livres", Icons.AutoMirrored.Filled.MenuBook),
    NavEntry(AppDestination.AUDIO, "Audio", Icons.Filled.Radio),
    NavEntry(AppDestination.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    NavEntry(AppDestination.HISTORY, "Histo", Icons.Filled.History),
    NavEntry(AppDestination.MODULES, "Modules", Icons.Filled.AutoAwesome),
    NavEntry(AppDestination.PROVIDERS, "Cloud", Icons.Filled.Cloud),
    NavEntry(AppDestination.DISCOVERY, "Modèles", Icons.Filled.Dns),
    NavEntry(AppDestination.LOCAL, "Local", Icons.Filled.Memory),
    NavEntry(AppDestination.DIAGNOSTIC, "Diag", Icons.Filled.Speed),
    NavEntry(AppDestination.SETTINGS, "Réglages", Icons.Filled.Settings)
)

private val compactBottomItems = listOf(
    NavEntry(AppDestination.HOME, "Accueil", Icons.Filled.Home),
    NavEntry(AppDestination.LIBRARY, "Livres", Icons.AutoMirrored.Filled.MenuBook),
    NavEntry(AppDestination.AUDIO, "Audio", Icons.Filled.Radio),
    NavEntry(AppDestination.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    NavEntry(AppDestination.SETTINGS, "Réglages", Icons.Filled.Settings)
)

@Composable
fun IceApp(
    viewModel: IceViewModel,
    libraryViewModel: LibraryViewModel
) {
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

    // Library & Audio states
    val surahs by libraryViewModel.surahs.collectAsStateWithLifecycle()
    val selectedSurah by libraryViewModel.selectedSurah.collectAsStateWithLifecycle()
    val selectedSurahAyahs by libraryViewModel.selectedSurahAyahs.collectAsStateWithLifecycle()
    val selectedHadiths by libraryViewModel.selectedCollectionHadiths.collectAsStateWithLifecycle()
    val hadithSearchResults by libraryViewModel.hadithSearchResults.collectAsStateWithLifecycle()
    val books by libraryViewModel.books.collectAsStateWithLifecycle()
    val downloadedBooks by libraryViewModel.downloadedBooks.collectAsStateWithLifecycle()
    val bookReader by libraryViewModel.bookReader.collectAsStateWithLifecycle()
    val audioItems by libraryViewModel.audioItems.collectAsStateWithLifecycle()
    val playbackState by libraryViewModel.playbackState.collectAsStateWithLifecycle()
    val libraryStatus by libraryViewModel.status.collectAsStateWithLifecycle()
    val libToast by libraryViewModel.toast.collectAsStateWithLifecycle()

    var showQuickActionsPopup by remember { mutableStateOf(false) }
    var showAudioControlsPopup by remember { mutableStateOf(false) }

    LaunchedEffect(toastEvent) {
        toastEvent?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(libToast) {
        libToast?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            libraryViewModel.consumeToast()
        }
    }

    BackHandler(enabled = currentDest != AppDestination.HOME || selectedSurah != null) {
        if (currentDest == AppDestination.LIBRARY && selectedSurah != null) {
            libraryViewModel.closeSurah()
        } else {
            viewModel.navigate(AppDestination.HOME)
        }
    }

    val cycleTheme: () -> Unit = {
        val next = when (settings.themeMode) {
            ThemeMode.DARK -> ThemeMode.BLACK
            ThemeMode.BLACK -> ThemeMode.EMERALD
            ThemeMode.EMERALD -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SEPIA
            ThemeMode.SEPIA -> ThemeMode.SAND
            ThemeMode.SAND -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.BLACK
        }
        viewModel.updateThemeMode(next)
    }

    if (showQuickActionsPopup) {
        QuickActionsPopup(
            currentDest = currentDest,
            memorySnapshot = memorySnapshot,
            isOnline = isOnline,
            themeMode = settings.themeMode,
            routingMode = settings.routingMode,
            readerFontSizeSp = settings.readerFontSizeSp,
            downloadedBooksCount = downloadedBooks.size,
            downloadedAudioCount = audioItems.count { it.isDownloaded },
            lastReadSurahNumber = settings.lastReadSurahNumber,
            onDismiss = { showQuickActionsPopup = false },
            onNavigate = viewModel::navigate,
            onNewChat = { viewModel.startNewChat() },
            onCleanupRam = viewModel::triggerMemoryCleanup,
            onSelectTheme = viewModel::updateThemeMode,
            onSelectRouting = viewModel::updateRoutingMode,
            onFontSizeChange = viewModel::updateReaderFontSize,
            onOpenLastSurah = { surahNum ->
                viewModel.navigate(AppDestination.LIBRARY)
                libraryViewModel.openSurahByNumber(surahNum)
            }
        )
    }

    if (showAudioControlsPopup && playbackState.currentItem != null) {
        AudioQuickControlsPopup(
            playback = playbackState,
            onDismiss = { showAudioControlsPopup = false },
            onTogglePlayPause = libraryViewModel.audioManager::togglePlayPause,
            onSkipBy = libraryViewModel.audioManager::skipBy,
            onSeek = libraryViewModel.audioManager::seekTo,
            onRetry = libraryViewModel.audioManager::retryCurrent,
            onSetSleepTimer = libraryViewModel.audioManager::setSleepTimerMinutes,
            onStop = libraryViewModel.audioManager::stop
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useRail = maxWidth >= 700.dp

        val screenContent: @Composable (Modifier) -> Unit = { mod ->
            Column(modifier = mod) {
                Box(modifier = Modifier.weight(1f)) {
                    when (currentDest) {
                        AppDestination.HOME -> HomeScreen(
                            providers = providers,
                            conversationCount = conversationCount,
                            downloadedBooksCount = downloadedBooks.size,
                            downloadedAudioCount = audioItems.count { it.isDownloaded },
                            memorySnapshot = memorySnapshot,
                            isOnline = isOnline,
                            lastUsedEngine = lastUsedEngine,
                            settings = settings,
                            onNavigate = viewModel::navigate,
                            onNewChat = { viewModel.startNewChat() },
                            onCycleTheme = cycleTheme,
                            onSelectTheme = viewModel::updateThemeMode,
                            onOpenQuickActions = { showQuickActionsPopup = true },
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.LIBRARY -> LibraryScreen(
                            surahs = surahs,
                            selectedSurah = selectedSurah,
                            ayahs = selectedSurahAyahs,
                            hadiths = selectedHadiths,
                            hadithSearchResults = hadithSearchResults,
                            books = books,
                            bookReader = bookReader,
                            status = libraryStatus,
                            themeMode = settings.themeMode,
                            readerFontSizeSp = settings.readerFontSizeSp,
                            showTranslation = settings.showTranslation,
                            favorites = settings.favorites,
                            onSelectTheme = viewModel::updateThemeMode,
                            onFontSizeChange = viewModel::updateReaderFontSize,
                            onToggleTranslation = viewModel::updateShowTranslation,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDismissStatus = libraryViewModel::clearStatus,
                            onSyncSurahs = libraryViewModel::syncAllSurahs,
                            onOpenSurah = { surah ->
                                viewModel.setLastReadSurah(surah.number)
                                libraryViewModel.openSurah(surah)
                            },
                            onCloseSurah = libraryViewModel::closeSurah,
                            onDownloadSurah = libraryViewModel::downloadSurahOffline,
                            onPlayAyah = libraryViewModel::playAyahAudio,
                            onSelectHadithCollection = libraryViewModel::selectHadithCollection,
                            onFetchHadiths = libraryViewModel::fetchHadithsOnline,
                            onSearchHadiths = libraryViewModel::searchHadithsLocal,
                            onSearchBooks = { q -> libraryViewModel.searchFreeBooks(q, includeGutendex = true) },
                            onDownloadBook = libraryViewModel::downloadBookOffline,
                            onOpenBook = libraryViewModel::openBookReader,
                            onCloseBookReader = libraryViewModel::closeBookReader,
                            onDeleteBook = libraryViewModel::deleteBook,
                            onImportBookUrl = libraryViewModel::addAndDownloadBookUrl,
                            onAskAi = viewModel::askAiPrompt,
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.AUDIO -> AudioScreen(
                            audioItems = audioItems,
                            playback = playbackState,
                            status = libraryStatus,
                            onLoadRadios = libraryViewModel::loadIslamicRadios,
                            onLoadQuranAudio = libraryViewModel::loadQuranAudioCatalog,
                            onLoadPodcastRss = libraryViewModel::loadPodcastFeed,
                            onSearchStories = libraryViewModel::searchStoriesAudio,
                            onAddCustomAudio = libraryViewModel::addCustomAudio,
                            onPlayItem = libraryViewModel.audioManager::playItem,
                            onTogglePlayPause = libraryViewModel.audioManager::togglePlayPause,
                            onSeek = libraryViewModel.audioManager::seekTo,
                            onStop = libraryViewModel.audioManager::stop,
                            onRetry = libraryViewModel.audioManager::retryCurrent,
                            onOpenPlayerControls = { showAudioControlsPopup = true },
                            onDismissStatus = libraryViewModel::clearStatus,
                            onDownloadItem = libraryViewModel::downloadAudioOffline,
                            onRemoveOffline = libraryViewModel::removeOfflineAudio,
                            modifier = Modifier.fillMaxSize()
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
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.HISTORY -> HistoryScreen(
                            conversations = conversations,
                            searchQuery = historySearch,
                            onSearchChange = viewModel::updateHistorySearch,
                            onOpenConversation = viewModel::openConversation,
                            onDeleteConversation = viewModel::deleteConversation,
                            onClearAll = viewModel::clearAllHistory,
                            onNewChat = { viewModel.startNewChat() },
                            modifier = Modifier.fillMaxSize()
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
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.DISCOVERY -> DiscoveryScreen(
                            providers = providers,
                            allModels = allModels,
                            state = discoveryState,
                            onSelectProvider = viewModel::selectDiscoveryProvider,
                            onRefreshModels = viewModel::refreshModelsForSelectedProvider,
                            onAddManualModel = viewModel::addManualModel,
                            onTestModel = { pid, mid -> viewModel.testAndSelectModel(pid, mid, true) },
                            modifier = Modifier.fillMaxSize()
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
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.MODULES -> ModulesScreen(
                            translatorState = translatorState,
                            writingState = writingState,
                            offlineSearchResults = offlineSearchResults,
                            localEngine = viewModel.localEngine,
                            onTranslate = viewModel::runTranslation,
                            onWriteAssist = viewModel::runWritingAssistant,
                            onSearchOfflineHistory = viewModel::searchOfflineHistory,
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.DIAGNOSTIC -> DiagnosticScreen(
                            report = diagnosticReport,
                            isRunning = isRunningDiagnostic,
                            onRunDiagnostic = viewModel::runDiagnostics,
                            modifier = Modifier.fillMaxSize()
                        )
                        AppDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onRoutingModeChange = viewModel::updateRoutingMode,
                            onFallbackConsentChange = viewModel::updateRequireFallbackConsent,
                            onLocalEngineToggle = viewModel::updateLocalEngineEnabled,
                            onLowMemoryToggle = viewModel::updateLowMemoryMode,
                            onMaxHistoryChange = viewModel::updateMaxHistoryMessages,
                            onThemeModeChange = viewModel::updateThemeMode,
                            onReaderFontSizeChange = viewModel::updateReaderFontSize,
                            onShowTranslationChange = viewModel::updateShowTranslation,
                            onSaveSystemPrompt = viewModel::updateDefaultSystemPrompt,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Persistent Floating Smart Quick Actions Button (hidden on Chat to keep composer unobstructed)
                    if (currentDest != AppDestination.CHAT) {
                        FloatingActionButton(
                            onClick = { showQuickActionsPopup = true },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .testTag("quick_actions_fab")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "Accès rapides intelligents")
                        }
                    }
                }
                if (playbackState.currentItem != null && currentDest != AppDestination.AUDIO) {
                    AudioMiniPlayerBar(
                        playback = playbackState,
                        onTogglePlayPause = libraryViewModel.audioManager::togglePlayPause,
                        onSeek = libraryViewModel.audioManager::seekTo,
                        onStop = libraryViewModel.audioManager::stop,
                        onRetry = libraryViewModel.audioManager::retryCurrent,
                        onOpenControls = { showAudioControlsPopup = true }
                    )
                }
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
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
