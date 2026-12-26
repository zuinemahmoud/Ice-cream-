package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationEntity
import com.example.data.local.DiscoveredModelEntity
import com.example.data.local.EngineSource
import com.example.data.local.IceDatabase
import com.example.data.local.IceRepository
import com.example.data.local.MessageEntity
import com.example.data.local.PrefKeys
import com.example.data.local.ProviderEntity
import com.example.data.network.ChatTurn
import com.example.data.network.CloudAiEngine
import com.example.data.network.CloudCallResult
import com.example.data.network.DiscoveryResult
import com.example.engine.AdaptiveMemoryManager
import com.example.engine.DiagnosticReport
import com.example.engine.DiagnosticRunner
import com.example.engine.IntelligentEngineRouter
import com.example.engine.LocalAiEngine
import com.example.engine.MemorySnapshot
import com.example.engine.RouteOutcome
import com.example.engine.RoutingMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    HOME("Accueil"),
    LIBRARY("Bibliothèque"),
    AUDIO("Audio"),
    CHAT("Chat"),
    HISTORY("Historique"),
    PROVIDERS("Fournisseurs"),
    DISCOVERY("Modèles"),
    LOCAL("Local"),
    MODULES("Modules"),
    DIAGNOSTIC("Diagnostic"),
    SETTINGS("Réglages")
}

data class PendingFallbackPrompt(
    val conversationId: Long,
    val userText: String,
    val systemPrompt: String,
    val failedProviderName: String,
    val failureReason: String,
    val nextProvider: ProviderEntity,
    val nextProviderIndex: Int,
    val nextSource: EngineSource
)

data class PendingLocalOffer(
    val conversationId: Long,
    val userText: String,
    val reason: String,
    val errorDetails: String
)

data class DiscoveryUiState(
    val selectedProviderId: Long? = null,
    val isDiscovering: Boolean = false,
    val isTestingModel: String? = null,
    val statusMessage: String = "",
    val isError: Boolean = false,
    val lastEndpointUsed: String = ""
)

data class ModuleTaskState(
    val isRunning: Boolean = false,
    val resultText: String = "",
    val engineSource: EngineSource? = null,
    val modelInfo: String = "",
    val errorMessage: String = ""
)

data class MainSettingsState(
    val routingMode: RoutingMode = RoutingMode.AUTO,
    val requireFallbackConsent: Boolean = true,
    val localEngineEnabled: Boolean = true,
    val lowMemoryMode: Boolean = true,
    val maxHistoryMessages: Int = 6,
    val defaultSystemPrompt: String = "Tu es ICE AI Hybrid, un assistant concis optimisé pour tablette à mémoire limitée (500 Mo RAM).",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val readerFontSizeSp: Int = 18,
    val showTranslation: Boolean = true,
    val favorites: Set<String> = emptySet(),
    val lastReadSurahNumber: Int? = null
)

class IceViewModel(application: Application) : AndroidViewModel(application) {

    private val db = IceDatabase.getInstance(application)
    val repository = IceRepository(db)
    val memoryManager = AdaptiveMemoryManager(application)
    private val cloudEngine = CloudAiEngine()
    val localEngine = LocalAiEngine()
    private val router = IntelligentEngineRouter(application, cloudEngine, localEngine, memoryManager)
    private val diagnosticRunner = DiagnosticRunner(application, memoryManager, cloudEngine, localEngine)

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _lastUsedEngine = MutableStateFlow(EngineSource.LOCAL)
    val lastUsedEngine: StateFlow<EngineSource> = _lastUsedEngine.asStateFlow()

    private val _chatNotice = MutableStateFlow<String?>(null)
    val chatNotice: StateFlow<String?> = _chatNotice.asStateFlow()

    private val _pendingFallback = MutableStateFlow<PendingFallbackPrompt?>(null)
    val pendingFallback: StateFlow<PendingFallbackPrompt?> = _pendingFallback.asStateFlow()

    private val _pendingLocalOffer = MutableStateFlow<PendingLocalOffer?>(null)
    val pendingLocalOffer: StateFlow<PendingLocalOffer?> = _pendingLocalOffer.asStateFlow()

    private val _memorySnapshot = MutableStateFlow(memoryManager.snapshot())
    val memorySnapshot: StateFlow<MemorySnapshot> = _memorySnapshot.asStateFlow()

    private val _isOnline = MutableStateFlow(router.isNetworkAvailable())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _discoveryState = MutableStateFlow(DiscoveryUiState())
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    private val _translatorState = MutableStateFlow(ModuleTaskState())
    val translatorState: StateFlow<ModuleTaskState> = _translatorState.asStateFlow()

    private val _writingState = MutableStateFlow(ModuleTaskState())
    val writingState: StateFlow<ModuleTaskState> = _writingState.asStateFlow()

    private val _offlineSearchResults = MutableStateFlow<List<MessageEntity>>(emptyList())
    val offlineSearchResults: StateFlow<List<MessageEntity>> = _offlineSearchResults.asStateFlow()

    private val _diagnosticReport = MutableStateFlow<DiagnosticReport?>(null)
    val diagnosticReport: StateFlow<DiagnosticReport?> = _diagnosticReport.asStateFlow()

    private val _isRunningDiagnostic = MutableStateFlow(false)
    val isRunningDiagnostic: StateFlow<Boolean> = _isRunningDiagnostic.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    private var generationJob: Job? = null

    val providers: StateFlow<List<ProviderEntity>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allModels: StateFlow<List<DiscoveredModelEntity>> = repository.allModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversationCount: StateFlow<Int> = repository.conversationCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings: StateFlow<MainSettingsState> = repository.preferences
        .map { list ->
            val map = list.associate { it.key to it.value }
            val favs = map[PrefKeys.FAVORITES_CSV]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty()
            MainSettingsState(
                routingMode = runCatching { RoutingMode.valueOf(map[PrefKeys.ROUTING_MODE] ?: "AUTO") }
                    .getOrDefault(RoutingMode.AUTO),
                requireFallbackConsent = (map[PrefKeys.REQUIRE_FALLBACK_CONSENT] ?: "true").toBoolean(),
                localEngineEnabled = (map[PrefKeys.LOCAL_ENGINE_ENABLED] ?: "true").toBoolean(),
                lowMemoryMode = (map[PrefKeys.LOW_MEMORY_MODE] ?: "true").toBoolean(),
                maxHistoryMessages = (map[PrefKeys.MAX_HISTORY_MESSAGES] ?: "6").toIntOrNull()?.coerceIn(4, 24) ?: 6,
                defaultSystemPrompt = map[PrefKeys.DEFAULT_SYSTEM_PROMPT]
                    ?: "Tu es ICE AI Hybrid, un assistant concis optimisé pour tablette à mémoire limitée (500 Mo RAM).",
                themeMode = runCatching { ThemeMode.valueOf(map[PrefKeys.THEME_MODE] ?: "DARK") }
                    .getOrDefault(ThemeMode.DARK),
                readerFontSizeSp = (map[PrefKeys.READER_FONT_SIZE] ?: "18").toIntOrNull()?.coerceIn(14, 26) ?: 18,
                showTranslation = (map[PrefKeys.SHOW_TRANSLATION] ?: "true").toBoolean(),
                favorites = favs,
                lastReadSurahNumber = map[PrefKeys.LAST_READ_SURAH]?.toIntOrNull()
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainSettingsState())

    private val lowMemoryFlagFlow = settings.map { it.lowMemoryMode }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val conversations: StateFlow<List<ConversationEntity>> = combine(_historySearch, lowMemoryFlagFlow) { query, lowMem ->
        query to lowMem
    }
        .flatMapLatest { (query, lowMem) ->
            val pageLimit = memoryManager.recommendedConversationPageLimit(lowMem)
            if (query.isBlank()) repository.observeConversations(limit = pageLimit, offset = 0)
            else repository.searchConversations(query.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<MessageEntity>> = combine(_activeConversationId, lowMemoryFlagFlow) { convId, lowMem ->
        convId to lowMem
    }
        .flatMapLatest { (convId, lowMem) ->
            val msgLimit = memoryManager.recommendedMessageWindowLimit(lowMem)
            if (convId == null) flowOf(emptyList())
            else repository.observeMessages(convId, limit = msgLimit)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeededDefaults()
        }
        // Lightweight memory & network ticker (8s interval for low-RAM/Cortex-A9 battery & CPU efficiency)
        viewModelScope.launch {
            while (true) {
                _memorySnapshot.value = memoryManager.snapshot()
                _isOnline.value = router.isNetworkAvailable()
                delay(8000)
            }
        }
    }

    fun navigate(destination: AppDestination) {
        _currentDestination.value = destination
        if (destination == AppDestination.DISCOVERY && _discoveryState.value.selectedProviderId == null) {
            providers.value.firstOrNull()?.let { p ->
                _discoveryState.update { it.copy(selectedProviderId = p.id) }
            }
        }
    }

    fun consumeToast() {
        _toastEvent.value = null
    }

    private fun showToast(message: String) {
        _toastEvent.value = message
    }

    fun clearChatNotice() {
        _chatNotice.value = null
    }

    fun updateHistorySearch(query: String) {
        _historySearch.value = query
    }

    fun startNewChat(systemPrompt: String = settings.value.defaultSystemPrompt) {
        viewModelScope.launch {
            val id = repository.createConversation(
                title = "Nouvelle conversation",
                moduleType = "CHAT",
                systemPrompt = systemPrompt
            )
            _activeConversationId.value = id
            _chatNotice.value = null
            _currentDestination.value = AppDestination.CHAT
        }
    }

    fun openConversation(conversationId: Long) {
        _activeConversationId.value = conversationId
        _chatNotice.value = null
        _currentDestination.value = AppDestination.CHAT
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = null
            }
            showToast("Conversation supprimée")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllConversations()
            _activeConversationId.value = null
            showToast("Historique effacé")
        }
    }

    fun sendChatMessage(rawText: String, customSystemPrompt: String? = null) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        if (_isGenerating.value) {
            showToast("Une génération est déjà en cours (traitement séquentiel).")
            return
        }

        generationJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: repository.createConversation(
                title = text.take(48),
                moduleType = "CHAT",
                systemPrompt = customSystemPrompt ?: settings.value.defaultSystemPrompt
            ).also { _activeConversationId.value = it }

            repository.appendMessage(
                conversationId = convId,
                role = "user",
                content = text,
                engineSource = EngineSource.SYSTEM
            )
            val sysPrompt = customSystemPrompt?.takeIf { it.isNotBlank() }
                ?: settings.value.defaultSystemPrompt

            executeRoutedGeneration(
                conversationId = convId,
                userText = text,
                systemPrompt = sysPrompt,
                startFromIndex = 0,
                consentGranted = false
            )
        }
    }

    fun askAiPrompt(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isEmpty()) return
        if (_isGenerating.value) {
            showToast("Une génération est déjà en cours (traitement séquentiel).")
            return
        }
        val sysPrompt = settings.value.defaultSystemPrompt
        generationJob = viewModelScope.launch {
            val convId = repository.createConversation(
                title = text.take(48),
                moduleType = "LIBRARY_AI",
                systemPrompt = sysPrompt
            )
            _activeConversationId.value = convId
            _chatNotice.value = null
            _currentDestination.value = AppDestination.CHAT

            repository.appendMessage(
                conversationId = convId,
                role = "user",
                content = text,
                engineSource = EngineSource.SYSTEM
            )
            executeRoutedGeneration(
                conversationId = convId,
                userText = text,
                systemPrompt = sysPrompt,
                startFromIndex = 0,
                consentGranted = false
            )
        }
    }

    fun approveProviderFallback() {
        val pending = _pendingFallback.value ?: return
        _pendingFallback.value = null
        generationJob = viewModelScope.launch {
            executeRoutedGeneration(
                conversationId = pending.conversationId,
                userText = pending.userText,
                systemPrompt = pending.systemPrompt,
                startFromIndex = pending.nextProviderIndex,
                consentGranted = true
            )
        }
    }

    fun declineProviderFallback() {
        val pending = _pendingFallback.value ?: return
        _pendingFallback.value = null
        viewModelScope.launch {
            repository.appendMessage(
                conversationId = pending.conversationId,
                role = "assistant",
                content = "Basculement annulé par l'utilisateur.\nÉchec initial sur ${pending.failedProviderName} : ${pending.failureReason}",
                engineSource = EngineSource.SYSTEM,
                isError = true
            )
        }
    }

    fun acceptLocalFallback() {
        val offer = _pendingLocalOffer.value ?: return
        _pendingLocalOffer.value = null
        generationJob = viewModelScope.launch {
            runLocalResponse(offer.conversationId, offer.userText, offer.reason)
        }
    }

    fun declineLocalFallback() {
        val offer = _pendingLocalOffer.value ?: return
        _pendingLocalOffer.value = null
        viewModelScope.launch {
            repository.appendMessage(
                conversationId = offer.conversationId,
                role = "assistant",
                content = "Réponse locale ignorée. ${offer.reason}\n${offer.errorDetails}".trim(),
                engineSource = EngineSource.SYSTEM,
                isError = true
            )
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _isGenerating.value = false
        _chatNotice.value = "Génération interrompue."
    }

    private suspend fun executeRoutedGeneration(
        conversationId: Long,
        userText: String,
        systemPrompt: String,
        startFromIndex: Int,
        consentGranted: Boolean
    ) {
        if (!memoryManager.generationMutex.tryLock()) {
            showToast("Traitement simultané bloqué pour préserver la RAM.")
            return
        }
        _isGenerating.value = true
        _chatNotice.value = null
        try {
            val s = settings.value
            val currentSnap = memoryManager.snapshot()
            if (memoryManager.shouldPreClean(currentSnap)) {
                memoryManager.requestLightCleanup()
            }
            val currentProviders = repository.getProviders()
            val recentTurns = repository.getRecentMessages(conversationId, s.maxHistoryMessages)
                .filter { it.role == "user" || (it.role == "assistant" && !it.isError) }
                .map { ChatTurn(it.role, it.content) }

            val outcome = router.route(
                mode = s.routingMode,
                providers = currentProviders,
                messages = recentTurns,
                systemPrompt = systemPrompt,
                localEngineEnabled = s.localEngineEnabled,
                lowMemoryMode = s.lowMemoryMode,
                requireFallbackConsent = s.requireFallbackConsent,
                startFromProviderIndex = startFromIndex,
                consentGrantedForCurrentFallback = consentGranted
            )

            when (outcome) {
                is RouteOutcome.Success -> {
                    _lastUsedEngine.value = outcome.engineSource
                    if (outcome.note.isNotBlank()) {
                        _chatNotice.value = outcome.note
                    }
                    repository.appendMessage(
                        conversationId = conversationId,
                        role = "assistant",
                        content = outcome.text,
                        engineSource = outcome.engineSource,
                        providerName = outcome.providerName,
                        modelUsed = outcome.modelUsed,
                        latencyMs = outcome.latencyMs
                    )
                }
                is RouteOutcome.NeedsFallbackConsent -> {
                    val active = currentProviders.filter { it.enabled }.sortedBy { it.priority }
                    val nextIdx = active.indexOfFirst { it.id == outcome.nextProvider.id }.coerceAtLeast(startFromIndex + 1)
                    _pendingFallback.value = PendingFallbackPrompt(
                        conversationId = conversationId,
                        userText = userText,
                        systemPrompt = systemPrompt,
                        failedProviderName = outcome.failedProvider.name,
                        failureReason = outcome.failureMessage,
                        nextProvider = outcome.nextProvider,
                        nextProviderIndex = nextIdx,
                        nextSource = outcome.nextSource
                    )
                }
                is RouteOutcome.ProposeLocalFallback -> {
                    if (s.routingMode == RoutingMode.LOCAL_ONLY) {
                        runLocalResponse(conversationId, userText, "")
                    } else {
                        _pendingLocalOffer.value = PendingLocalOffer(
                            conversationId = conversationId,
                            userText = userText,
                            reason = outcome.reason,
                            errorDetails = outcome.errorDetails
                        )
                    }
                }
                is RouteOutcome.ExplicitFailure -> {
                    repository.appendMessage(
                        conversationId = conversationId,
                        role = "assistant",
                        content = outcome.message,
                        engineSource = EngineSource.SYSTEM,
                        isError = true
                    )
                }
            }
        } catch (oom: OutOfMemoryError) {
            memoryManager.requestLightCleanup()
            repository.appendMessage(
                conversationId = conversationId,
                role = "assistant",
                content = "Mémoire saturée (OutOfMemory). Libération tentée — réduisez la taille du contexte ou l'historique.",
                engineSource = EngineSource.SYSTEM,
                isError = true
            )
        } finally {
            _isGenerating.value = false
            _memorySnapshot.value = memoryManager.snapshot()
            memoryManager.generationMutex.unlock()
        }
    }

    private suspend fun runLocalResponse(conversationId: Long, userText: String, reasonPrefix: String) {
        val start = System.currentTimeMillis()
        val matches = repository.searchMessages(userText.take(40))
            .filter { it.conversationId != conversationId }
        val mem = memoryManager.snapshot()
        val answer = localEngine.answerOfflinePrompt(userText, matches, conversations.value, mem)
        val body = if (reasonPrefix.isNotBlank()) "[$reasonPrefix]\n\n$answer" else answer
        _lastUsedEngine.value = EngineSource.LOCAL
        repository.appendMessage(
            conversationId = conversationId,
            role = "assistant",
            content = body,
            engineSource = EngineSource.LOCAL,
            providerName = "ICE Local Utilities",
            modelUsed = "Déterministe (sans LLM natif)",
            latencyMs = System.currentTimeMillis() - start
        )
    }

    // Provider CRUD (capped at 3 profiles in v1 per spec)
    fun saveProvider(provider: ProviderEntity) {
        viewModelScope.launch {
            val current = repository.getProviders()
            if (provider.id == 0L && current.size >= 3) {
                showToast("Limite v1 atteinte : 3 profils Cloud maximum (Principal, Secours 1, Secours 2).")
                return@launch
            }
            val savedId = repository.saveProvider(provider)
            if (provider.modelId.isNotBlank()) {
                repository.upsertModel(
                    DiscoveredModelEntity(
                        providerId = savedId,
                        modelId = provider.modelId.trim(),
                        displayName = provider.modelId.trim(),
                        source = "MANUAL"
                    )
                )
            }
            showToast("Fournisseur « ${provider.name} » enregistré")
        }
    }

    fun toggleProviderEnabled(provider: ProviderEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.saveProvider(provider.copy(enabled = enabled))
        }
    }

    fun deleteProvider(provider: ProviderEntity) {
        viewModelScope.launch {
            repository.deleteProvider(provider)
            showToast("Profil supprimé")
        }
    }

    // Auto Model Discovery
    fun selectDiscoveryProvider(providerId: Long) {
        _discoveryState.update {
            it.copy(selectedProviderId = providerId, statusMessage = "", isError = false)
        }
    }

    fun refreshModelsForSelectedProvider() {
        val id = _discoveryState.value.selectedProviderId ?: providers.value.firstOrNull()?.id ?: return
        viewModelScope.launch {
            val provider = repository.getProvider(id) ?: return@launch
            _discoveryState.update {
                it.copy(isDiscovering = true, statusMessage = "Interrogation du catalogue...", isError = false)
            }
            when (val res = cloudEngine.discoverModels(provider)) {
                is DiscoveryResult.Success -> {
                    repository.replaceAutoDiscoveredModels(provider.id, res.models)
                    _discoveryState.update {
                        it.copy(
                            isDiscovering = false,
                            statusMessage = "${res.models.size} modèles trouvés en ${res.latencyMs} ms. Testez un modèle avant usage.",
                            isError = false,
                            lastEndpointUsed = res.endpointUsed
                        )
                    }
                }
                is DiscoveryResult.Failure -> {
                    _discoveryState.update {
                        it.copy(
                            isDiscovering = false,
                            statusMessage = res.message,
                            isError = true
                        )
                    }
                }
            }
        }
    }

    fun addManualModel(providerId: Long, modelId: String) {
        val clean = modelId.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.upsertModel(
                DiscoveredModelEntity(
                    providerId = providerId,
                    modelId = clean,
                    displayName = clean,
                    source = "MANUAL",
                    isVerified = false
                )
            )
            showToast("Modèle manuel ajouté : $clean")
        }
    }

    fun testAndSelectModel(providerId: Long, modelId: String, selectAsDefault: Boolean = true) {
        viewModelScope.launch {
            val provider = repository.getProvider(providerId) ?: return@launch
            _discoveryState.update {
                it.copy(isTestingModel = modelId, statusMessage = "Test réel de $modelId...", isError = false)
            }
            when (val res = cloudEngine.testModel(provider, modelId)) {
                is CloudCallResult.Success -> {
                    repository.upsertModel(
                        DiscoveredModelEntity(
                            providerId = providerId,
                            modelId = modelId,
                            displayName = modelId,
                            source = "MANUAL",
                            isVerified = true,
                            lastLatencyMs = res.latencyMs,
                            lastError = ""
                        )
                    )
                    repository.markModelVerification(providerId, modelId, true, res.latencyMs, "")
                    if (selectAsDefault) {
                        repository.saveProvider(
                            provider.copy(
                                modelId = modelId,
                                lastVerifiedModel = modelId,
                                lastVerifiedAt = System.currentTimeMillis(),
                                lastStatus = "OK (${res.latencyMs} ms)"
                            )
                        )
                    }
                    _discoveryState.update {
                        it.copy(
                            isTestingModel = null,
                            statusMessage = "Modèle $modelId validé (${res.latencyMs} ms) !",
                            isError = false
                        )
                    }
                }
                is CloudCallResult.Failure -> {
                    repository.markModelVerification(providerId, modelId, false, 0L, res.message)
                    _discoveryState.update {
                        it.copy(
                            isTestingModel = null,
                            statusMessage = "Échec du test sur $modelId : ${res.message}",
                            isError = true
                        )
                    }
                }
            }
        }
    }

    // Intelligent Modules
    fun runTranslation(text: String, sourceLang: String, targetLang: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _translatorState.value = ModuleTaskState(isRunning = true)
            val s = settings.value
            val currentProviders = repository.getProviders()
            val prompt = "Traduis le texte suivant de $sourceLang vers $targetLang. Donne uniquement la traduction fidèle et naturelle :\n\n$clean"
            val outcome = router.route(
                mode = s.routingMode,
                providers = currentProviders,
                messages = listOf(ChatTurn("user", prompt)),
                systemPrompt = "Tu es un traducteur expert français, arabe et anglais.",
                localEngineEnabled = s.localEngineEnabled,
                lowMemoryMode = s.lowMemoryMode,
                requireFallbackConsent = false
            )
            when (outcome) {
                is RouteOutcome.Success -> {
                    _translatorState.value = ModuleTaskState(
                        resultText = outcome.text,
                        engineSource = outcome.engineSource,
                        modelInfo = "${outcome.providerName} · ${outcome.latencyMs} ms"
                    )
                }
                else -> {
                    val offline = localEngine.offlineTranslateLookup(clean, targetLang)
                    _translatorState.value = ModuleTaskState(
                        resultText = offline,
                        engineSource = EngineSource.LOCAL,
                        modelInfo = "Lexique hors ligne"
                    )
                }
            }
        }
    }

    fun runWritingAssistant(text: String, action: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _writingState.value = ModuleTaskState(isRunning = true)
            val s = settings.value
            val currentProviders = repository.getProviders()
            val instruction = when (action) {
                "Rédaction" -> "Rédige un texte clair, structuré et professionnel à partir de cette consigne :"
                "Correction" -> "Corrige l'orthographe, la grammaire et le style sans changer le sens :"
                "Reformulation" -> "Reformule ce texte de manière plus claire, concise et élégante :"
                "Résumé" -> "Résume ce texte en points essentiels concis :"
                else -> "Explique clairement et simplement le texte ou concept suivant :"
            }
            val outcome = router.route(
                mode = s.routingMode,
                providers = currentProviders,
                messages = listOf(ChatTurn("user", "$instruction\n\n$clean")),
                systemPrompt = "Tu es un assistant rédactionnel précis en français.",
                localEngineEnabled = s.localEngineEnabled,
                lowMemoryMode = s.lowMemoryMode,
                requireFallbackConsent = false
            )
            when (outcome) {
                is RouteOutcome.Success -> {
                    _writingState.value = ModuleTaskState(
                        resultText = outcome.text,
                        engineSource = outcome.engineSource,
                        modelInfo = "${outcome.providerName} · ${outcome.latencyMs} ms"
                    )
                }
                else -> {
                    val offline = when (action) {
                        "Résumé" -> "Résumé extractif hors ligne :\n${localEngine.extractiveSummary(clean)}"
                        else -> "Mode hors ligne (aucun LLM natif actif).\n\nAnalyse locale du texte :\n${localEngine.analyzeTextStats(clean)}"
                    }
                    _writingState.value = ModuleTaskState(
                        resultText = offline,
                        engineSource = EngineSource.LOCAL,
                        modelInfo = "Analyse locale déterministe"
                    )
                }
            }
        }
    }

    fun searchOfflineHistory(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _offlineSearchResults.value = emptyList()
            } else {
                _offlineSearchResults.value = repository.searchMessages(query.trim())
            }
        }
    }

    // Diagnostics
    fun runDiagnostics() {
        viewModelScope.launch {
            _isRunningDiagnostic.value = true
            val currentProviders = repository.getProviders()
            val report = diagnosticRunner.runFullDiagnostic(currentProviders)
            _diagnosticReport.value = report
            _memorySnapshot.value = memoryManager.snapshot()
            _isRunningDiagnostic.value = false
        }
    }

    // Settings
    fun updateRoutingMode(mode: RoutingMode) {
        viewModelScope.launch { repository.setPref(PrefKeys.ROUTING_MODE, mode.name) }
    }

    fun updateRequireFallbackConsent(required: Boolean) {
        viewModelScope.launch { repository.setPref(PrefKeys.REQUIRE_FALLBACK_CONSENT, required.toString()) }
    }

    fun updateLocalEngineEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setPref(PrefKeys.LOCAL_ENGINE_ENABLED, enabled.toString()) }
    }

    fun updateLowMemoryMode(enabled: Boolean) {
        viewModelScope.launch { repository.setPref(PrefKeys.LOW_MEMORY_MODE, enabled.toString()) }
    }

    fun updateMaxHistoryMessages(count: Int) {
        viewModelScope.launch { repository.setPref(PrefKeys.MAX_HISTORY_MESSAGES, count.coerceIn(4, 40).toString()) }
    }

    fun updateDefaultSystemPrompt(prompt: String) {
        viewModelScope.launch { repository.setPref(PrefKeys.DEFAULT_SYSTEM_PROMPT, prompt.trim()) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setPref(PrefKeys.THEME_MODE, mode.name) }
    }

    fun updateReaderFontSize(sizeSp: Int) {
        viewModelScope.launch {
            repository.setPref(PrefKeys.READER_FONT_SIZE, sizeSp.coerceIn(14, 26).toString())
        }
    }

    fun updateShowTranslation(show: Boolean) {
        viewModelScope.launch {
            repository.setPref(PrefKeys.SHOW_TRANSLATION, show.toString())
        }
    }

    fun toggleFavorite(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = settings.value.favorites.toMutableSet()
            val added = if (clean in current) {
                current.remove(clean)
                false
            } else {
                current.add(clean)
                true
            }
            repository.setPref(PrefKeys.FAVORITES_CSV, current.joinToString(","))
            showToast(if (added) "Ajouté aux favoris" else "Retiré des favoris")
        }
    }

    fun setLastReadSurah(surahNumber: Int) {
        viewModelScope.launch {
            repository.setPref(PrefKeys.LAST_READ_SURAH, surahNumber.toString())
        }
    }

    fun triggerMemoryCleanup() {
        memoryManager.requestLightCleanup()
        _memorySnapshot.value = memoryManager.snapshot()
        showToast("Nettoyage mémoire léger demandé (${_memorySnapshot.value.availableRamMb} Mo libres)")
    }
}
