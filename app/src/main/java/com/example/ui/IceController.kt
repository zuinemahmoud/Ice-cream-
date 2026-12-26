package com.example.ui

import android.content.Context
import com.example.data.local.ConversationEntity
import com.example.data.local.DiscoveredModelEntity
import com.example.data.local.EngineSource
import com.example.data.local.IceDbHelper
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
import com.example.engine.IceCancelToken
import com.example.engine.IceExecutor
import com.example.engine.IceState
import com.example.engine.IceSttManager
import com.example.engine.IceTtsManager
import com.example.engine.IntelligentEngineRouter
import com.example.engine.LocalAiEngine
import com.example.engine.MemorySnapshot
import com.example.engine.RouteOutcome
import com.example.engine.RoutingMode
import com.example.engine.VoiceLang
import com.example.ui.theme.ThemeMode

enum class AppDestination(val label: String) {
    HOME("Accueil"),
    LIBRARY("Bibliothèque"),
    AUDIO("Médias"),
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
    val lastReadSurahNumber: Int? = null,
    val ttsLanguage: VoiceLang = VoiceLang.AUTO,
    val ttsRate: Float = 1.0f,
    val sttLanguage: VoiceLang = VoiceLang.FR
)

class IceController(context: Context) {

    private val appCtx = context.applicationContext
    private val db = IceDbHelper.getInstance(appCtx)
    val repository = IceRepository(db)
    val memoryManager = AdaptiveMemoryManager(appCtx)
    private val cloudEngine = CloudAiEngine()
    val localEngine = LocalAiEngine()
    private val router = IntelligentEngineRouter(appCtx, cloudEngine, memoryManager)
    private val diagnosticRunner = DiagnosticRunner(appCtx, memoryManager, cloudEngine, localEngine)
    val ttsManager = IceTtsManager(appCtx)
    val sttManager = IceSttManager(appCtx)

    val currentDestination = IceState(AppDestination.HOME)
    val activeConversationId = IceState<Long?>(null)
    val conversations = IceState<List<ConversationEntity>>(emptyList())
    val activeMessages = IceState<List<MessageEntity>>(emptyList())
    val historySearch = IceState("")
    val isGenerating = IceState(false)
    val lastUsedEngine = IceState(EngineSource.LOCAL)
    val chatNotice = IceState<String?>(null)
    val pendingFallback = IceState<PendingFallbackPrompt?>(null)
    val pendingLocalOffer = IceState<PendingLocalOffer?>(null)
    val memorySnapshot = IceState(memoryManager.snapshot())
    val isOnline = IceState(router.isNetworkAvailable())
    val discoveryState = IceState(DiscoveryUiState())
    val translatorState = IceState(ModuleTaskState())
    val writingState = IceState(ModuleTaskState())
    val offlineSearchResults = IceState<List<MessageEntity>>(emptyList())
    val diagnosticReport = IceState<DiagnosticReport?>(null)
    val isRunningDiagnostic = IceState(false)
    val settings = IceState(MainSettingsState())
    val toastEvent = IceState<String?>(null)

    val providers get() = repository.providers
    val allModels get() = repository.allModels
    val conversationCount get() = repository.conversationCount

    private var activeCancelToken: IceCancelToken? = null
    private var monitorActive = true

    private val monitorRunnable = object : Runnable {
        override fun run() {
            if (!monitorActive) return
            memorySnapshot.set(memoryManager.snapshot())
            isOnline.set(router.isNetworkAvailable())
            IceExecutor.postDelayed(8000L, this)
        }
    }

    init {
        repository.preferences.subscribe(emitInitial = true) { list ->
            val parsed = parseSettings(list)
            settings.set(parsed)
            ttsManager.setLanguage(parsed.ttsLanguage)
            ttsManager.setRate(parsed.ttsRate)
            sttManager.setLanguage(parsed.sttLanguage)
        }
        IceExecutor.runIo {
            repository.ensureSeededDefaults()
            refreshConversationsList()
        }
        IceExecutor.postDelayed(8000L, monitorRunnable)
    }

    fun release() {
        monitorActive = false
        IceExecutor.removeCallbacks(monitorRunnable)
        activeCancelToken?.cancel()
        ttsManager.release()
        sttManager.release()
    }

    private fun parseSettings(list: List<com.example.data.local.AppPreferenceEntity>): MainSettingsState {
        val map = list.associate { it.key to it.value }
        val favs = map[PrefKeys.FAVORITES_CSV]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
        return MainSettingsState(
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
            lastReadSurahNumber = map[PrefKeys.LAST_READ_SURAH]?.toIntOrNull(),
            ttsLanguage = runCatching { VoiceLang.valueOf(map[PrefKeys.TTS_LANGUAGE] ?: "AUTO") }
                .getOrDefault(VoiceLang.AUTO),
            ttsRate = (map[PrefKeys.TTS_RATE] ?: "1.0").toFloatOrNull()?.coerceIn(0.6f, 2.0f) ?: 1.0f,
            sttLanguage = runCatching { VoiceLang.valueOf(map[PrefKeys.STT_LANGUAGE] ?: "FR") }
                .getOrDefault(VoiceLang.FR)
        )
    }

    private fun refreshConversationsList() {
        val s = settings.value
        val limit = memoryManager.recommendedConversationPageLimit(s.lowMemoryMode)
        conversations.set(repository.getConversations(historySearch.value, limit))
    }

    private fun refreshActiveMessages() {
        val convId = activeConversationId.value
        val limit = memoryManager.recommendedMessageWindowLimit(settings.value.lowMemoryMode)
        if (convId == null) {
            activeMessages.set(emptyList())
        } else {
            activeMessages.set(repository.getMessages(convId, limit))
        }
    }

    fun navigate(destination: AppDestination) {
        currentDestination.set(destination)
        if (destination == AppDestination.DISCOVERY && discoveryState.value.selectedProviderId == null) {
            providers.value.firstOrNull()?.let { p ->
                discoveryState.update { it.copy(selectedProviderId = p.id) }
            }
        }
    }

    fun consumeToast() {
        toastEvent.set(null)
    }

    private fun showToast(message: String) {
        toastEvent.set(message)
    }

    fun clearChatNotice() {
        chatNotice.set(null)
    }

    fun updateHistorySearch(query: String) {
        historySearch.set(query)
        IceExecutor.runIo { refreshConversationsList() }
    }

    fun startNewChat(systemPrompt: String = settings.value.defaultSystemPrompt) {
        IceExecutor.runIo {
            val id = repository.createConversation("Nouvelle conversation", "CHAT", systemPrompt)
            activeConversationId.set(id)
            chatNotice.set(null)
            refreshActiveMessages()
            refreshConversationsList()
            currentDestination.set(AppDestination.CHAT)
        }
    }

    fun openConversation(conversationId: Long) {
        activeConversationId.set(conversationId)
        chatNotice.set(null)
        currentDestination.set(AppDestination.CHAT)
        IceExecutor.runIo { refreshActiveMessages() }
    }

    fun deleteConversation(id: Long) {
        IceExecutor.runIo {
            repository.deleteConversation(id)
            if (activeConversationId.value == id) {
                activeConversationId.set(null)
                activeMessages.set(emptyList())
            }
            refreshConversationsList()
            showToast("Conversation supprimée")
        }
    }

    fun clearAllHistory() {
        IceExecutor.runIo {
            repository.clearAllConversations()
            activeConversationId.set(null)
            activeMessages.set(emptyList())
            refreshConversationsList()
            showToast("Historique effacé")
        }
    }

    fun sendChatMessage(rawText: String, customSystemPrompt: String? = null) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        if (isGenerating.value) {
            showToast("Une génération est déjà en cours (traitement séquentiel).")
            return
        }
        val token = IceCancelToken().also { activeCancelToken = it }
        IceExecutor.runIo {
            val convId = activeConversationId.value ?: repository.createConversation(
                title = text.take(48),
                moduleType = "CHAT",
                systemPrompt = customSystemPrompt ?: settings.value.defaultSystemPrompt
            ).also { activeConversationId.set(it) }

            repository.appendMessage(convId, "user", text, EngineSource.SYSTEM)
            refreshActiveMessages()
            refreshConversationsList()

            val sysPrompt = customSystemPrompt?.takeIf { it.isNotBlank() } ?: settings.value.defaultSystemPrompt
            executeRoutedGeneration(convId, text, sysPrompt, 0, false, token)
        }
    }

    fun askAiPrompt(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isEmpty()) return
        if (isGenerating.value) {
            showToast("Une génération est déjà en cours (traitement séquentiel).")
            return
        }
        val sysPrompt = settings.value.defaultSystemPrompt
        val token = IceCancelToken().also { activeCancelToken = it }
        IceExecutor.runIo {
            val convId = repository.createConversation(text.take(48), "LIBRARY_AI", sysPrompt)
            activeConversationId.set(convId)
            chatNotice.set(null)
            currentDestination.set(AppDestination.CHAT)
            repository.appendMessage(convId, "user", text, EngineSource.SYSTEM)
            refreshActiveMessages()
            refreshConversationsList()
            executeRoutedGeneration(convId, text, sysPrompt, 0, false, token)
        }
    }

    fun approveProviderFallback() {
        val pending = pendingFallback.value ?: return
        pendingFallback.set(null)
        val token = IceCancelToken().also { activeCancelToken = it }
        IceExecutor.runIo {
            executeRoutedGeneration(
                pending.conversationId,
                pending.userText,
                pending.systemPrompt,
                pending.nextProviderIndex,
                true,
                token
            )
        }
    }

    fun declineProviderFallback() {
        val pending = pendingFallback.value ?: return
        pendingFallback.set(null)
        IceExecutor.runIo {
            repository.appendMessage(
                pending.conversationId,
                "assistant",
                "Basculement annulé par l'utilisateur.\nÉchec initial sur ${pending.failedProviderName} : ${pending.failureReason}",
                EngineSource.SYSTEM,
                isError = true
            )
            refreshActiveMessages()
        }
    }

    fun acceptLocalFallback() {
        val offer = pendingLocalOffer.value ?: return
        pendingLocalOffer.set(null)
        IceExecutor.runIo {
            runLocalResponse(offer.conversationId, offer.userText, offer.reason)
        }
    }

    fun declineLocalFallback() {
        val offer = pendingLocalOffer.value ?: return
        pendingLocalOffer.set(null)
        IceExecutor.runIo {
            repository.appendMessage(
                offer.conversationId,
                "assistant",
                "Réponse locale ignorée. ${offer.reason}\n${offer.errorDetails}".trim(),
                EngineSource.SYSTEM,
                isError = true
            )
            refreshActiveMessages()
        }
    }

    fun stopGeneration() {
        activeCancelToken?.cancel()
        activeCancelToken = null
        isGenerating.set(false)
        chatNotice.set("Génération interrompue.")
    }

    private fun executeRoutedGeneration(
        conversationId: Long,
        userText: String,
        systemPrompt: String,
        startFromIndex: Int,
        consentGranted: Boolean,
        cancelToken: IceCancelToken
    ) {
        if (!memoryManager.tryAcquireGeneration()) {
            showToast("Traitement simultané bloqué pour préserver la RAM.")
            return
        }
        isGenerating.set(true)
        chatNotice.set(null)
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

            when (val outcome = router.route(
                mode = s.routingMode,
                providers = currentProviders,
                messages = recentTurns,
                systemPrompt = systemPrompt,
                localEngineEnabled = s.localEngineEnabled,
                lowMemoryMode = s.lowMemoryMode,
                requireFallbackConsent = s.requireFallbackConsent,
                startFromProviderIndex = startFromIndex,
                consentGrantedForCurrentFallback = consentGranted,
                cancelToken = cancelToken
            )) {
                is RouteOutcome.Success -> {
                    lastUsedEngine.set(outcome.engineSource)
                    if (outcome.note.isNotBlank()) chatNotice.set(outcome.note)
                    repository.appendMessage(
                        conversationId, "assistant", outcome.text, outcome.engineSource,
                        outcome.providerName, outcome.modelUsed, outcome.latencyMs
                    )
                }
                is RouteOutcome.NeedsFallbackConsent -> {
                    val active = currentProviders.filter { it.enabled }.sortedBy { it.priority }
                    val nextIdx = active.indexOfFirst { it.id == outcome.nextProvider.id }
                        .coerceAtLeast(startFromIndex + 1)
                    pendingFallback.set(
                        PendingFallbackPrompt(
                            conversationId, userText, systemPrompt,
                            outcome.failedProvider.name, outcome.failureMessage,
                            outcome.nextProvider, nextIdx, outcome.nextSource
                        )
                    )
                }
                is RouteOutcome.ProposeLocalFallback -> {
                    if (s.routingMode == RoutingMode.LOCAL_ONLY) {
                        runLocalResponse(conversationId, userText, "")
                    } else {
                        pendingLocalOffer.set(
                            PendingLocalOffer(conversationId, userText, outcome.reason, outcome.errorDetails)
                        )
                    }
                }
                is RouteOutcome.ExplicitFailure -> {
                    repository.appendMessage(
                        conversationId, "assistant", outcome.message, EngineSource.SYSTEM, isError = true
                    )
                }
            }
            refreshActiveMessages()
            refreshConversationsList()
        } catch (_: OutOfMemoryError) {
            memoryManager.requestLightCleanup()
            repository.appendMessage(
                conversationId,
                "assistant",
                "Mémoire saturée (OutOfMemory). Libération tentée — réduisez la taille du contexte ou l'historique.",
                EngineSource.SYSTEM,
                isError = true
            )
            refreshActiveMessages()
        } finally {
            isGenerating.set(false)
            memorySnapshot.set(memoryManager.snapshot())
            memoryManager.releaseGeneration()
        }
    }

    private fun runLocalResponse(conversationId: Long, userText: String, reasonPrefix: String) {
        val start = System.currentTimeMillis()
        val matches = repository.searchMessages(userText.take(40)).filter { it.conversationId != conversationId }
        val mem = memoryManager.snapshot()
        val answer = localEngine.answerOfflinePrompt(userText, matches, conversations.value, mem)
        val body = if (reasonPrefix.isNotBlank()) "[$reasonPrefix]\n\n$answer" else answer
        lastUsedEngine.set(EngineSource.LOCAL)
        repository.appendMessage(
            conversationId, "assistant", body, EngineSource.LOCAL,
            "ICE Local Utilities", "Déterministe (sans LLM natif)", System.currentTimeMillis() - start
        )
        refreshActiveMessages()
        refreshConversationsList()
    }

    fun saveProvider(provider: ProviderEntity) {
        IceExecutor.runIo {
            val current = repository.getProviders()
            if (provider.id == 0L && current.size >= 3) {
                showToast("Limite v1 atteinte : 3 profils Cloud maximum.")
                return@runIo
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
        IceExecutor.runIo { repository.saveProvider(provider.copy(enabled = enabled)) }
    }

    fun deleteProvider(provider: ProviderEntity) {
        IceExecutor.runIo {
            repository.deleteProvider(provider)
            showToast("Profil supprimé")
        }
    }

    fun selectDiscoveryProvider(providerId: Long) {
        discoveryState.update { it.copy(selectedProviderId = providerId, statusMessage = "", isError = false) }
    }

    fun refreshModelsForSelectedProvider() {
        val id = discoveryState.value.selectedProviderId ?: providers.value.firstOrNull()?.id ?: return
        IceExecutor.runIo {
            val provider = repository.getProvider(id) ?: return@runIo
            discoveryState.update {
                it.copy(isDiscovering = true, statusMessage = "Interrogation du catalogue...", isError = false)
            }
            when (val res = cloudEngine.discoverModels(provider)) {
                is DiscoveryResult.Success -> {
                    repository.replaceAutoDiscoveredModels(provider.id, res.models)
                    discoveryState.update {
                        it.copy(
                            isDiscovering = false,
                            statusMessage = "${res.models.size} modèles trouvés en ${res.latencyMs} ms.",
                            isError = false,
                            lastEndpointUsed = res.endpointUsed
                        )
                    }
                }
                is DiscoveryResult.Failure -> {
                    discoveryState.update {
                        it.copy(isDiscovering = false, statusMessage = res.message, isError = true)
                    }
                }
            }
        }
    }

    fun addManualModel(providerId: Long, modelId: String) {
        val clean = modelId.trim()
        if (clean.isEmpty()) return
        IceExecutor.runIo {
            repository.upsertModel(
                DiscoveredModelEntity(providerId = providerId, modelId = clean, displayName = clean, source = "MANUAL")
            )
            showToast("Modèle manuel ajouté : $clean")
        }
    }

    fun testAndSelectModel(providerId: Long, modelId: String, selectAsDefault: Boolean = true) {
        IceExecutor.runIo {
            val provider = repository.getProvider(providerId) ?: return@runIo
            discoveryState.update {
                it.copy(isTestingModel = modelId, statusMessage = "Test réel de $modelId...", isError = false)
            }
            when (val res = cloudEngine.testModel(provider, modelId)) {
                is CloudCallResult.Success -> {
                    repository.upsertModel(
                        DiscoveredModelEntity(
                            providerId = providerId, modelId = modelId, displayName = modelId,
                            source = "MANUAL", isVerified = true, lastLatencyMs = res.latencyMs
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
                    discoveryState.update {
                        it.copy(isTestingModel = null, statusMessage = "Modèle $modelId validé (${res.latencyMs} ms) !", isError = false)
                    }
                }
                is CloudCallResult.Failure -> {
                    repository.markModelVerification(providerId, modelId, false, 0L, res.message)
                    discoveryState.update {
                        it.copy(isTestingModel = null, statusMessage = "Échec du test sur $modelId : ${res.message}", isError = true)
                    }
                }
            }
        }
    }

    fun runTranslation(text: String, sourceLang: String, targetLang: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        IceExecutor.runIo {
            translatorState.set(ModuleTaskState(isRunning = true))
            val s = settings.value
            val prompt = "Traduis de $sourceLang vers $targetLang. Donne uniquement la traduction :\n\n$clean"
            val outcome = router.route(
                s.routingMode, repository.getProviders(), listOf(ChatTurn("user", prompt)),
                "Tu es un traducteur expert français, arabe et anglais.",
                s.localEngineEnabled, s.lowMemoryMode, false
            )
            if (outcome is RouteOutcome.Success) {
                translatorState.set(
                    ModuleTaskState(resultText = outcome.text, engineSource = outcome.engineSource, modelInfo = "${outcome.providerName} · ${outcome.latencyMs} ms")
                )
            } else {
                translatorState.set(
                    ModuleTaskState(resultText = localEngine.offlineTranslateLookup(clean, targetLang), engineSource = EngineSource.LOCAL, modelInfo = "Lexique hors ligne")
                )
            }
        }
    }

    fun runWritingAssistant(text: String, action: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        IceExecutor.runIo {
            writingState.set(ModuleTaskState(isRunning = true))
            val s = settings.value
            val instruction = when (action) {
                "Rédaction" -> "Rédige un texte clair, structuré et professionnel à partir de :"
                "Correction" -> "Corrige l'orthographe, la grammaire et le style sans changer le sens :"
                "Reformulation" -> "Reformule ce texte de manière claire et concise :"
                "Résumé" -> "Résume ce texte en points essentiels concis :"
                else -> "Explique clairement et simplement :"
            }
            val outcome = router.route(
                s.routingMode, repository.getProviders(), listOf(ChatTurn("user", "$instruction\n\n$clean")),
                "Tu es un assistant rédactionnel précis en français.",
                s.localEngineEnabled, s.lowMemoryMode, false
            )
            if (outcome is RouteOutcome.Success) {
                writingState.set(
                    ModuleTaskState(resultText = outcome.text, engineSource = outcome.engineSource, modelInfo = "${outcome.providerName} · ${outcome.latencyMs} ms")
                )
            } else {
                val offline = if (action == "Résumé") "Résumé extractif hors ligne :\n${localEngine.extractiveSummary(clean)}"
                else "Mode hors ligne.\n\n${localEngine.analyzeTextStats(clean)}"
                writingState.set(
                    ModuleTaskState(resultText = offline, engineSource = EngineSource.LOCAL, modelInfo = "Analyse locale déterministe")
                )
            }
        }
    }

    fun searchOfflineHistory(query: String) {
        IceExecutor.runIo {
            offlineSearchResults.set(if (query.isBlank()) emptyList() else repository.searchMessages(query.trim()))
        }
    }

    fun runDiagnostics() {
        IceExecutor.runIo {
            isRunningDiagnostic.set(true)
            diagnosticReport.set(diagnosticRunner.runFullDiagnostic(repository.getProviders()))
            memorySnapshot.set(memoryManager.snapshot())
            isRunningDiagnostic.set(false)
        }
    }

    fun updateRoutingMode(mode: RoutingMode) { IceExecutor.runIo { repository.setPref(PrefKeys.ROUTING_MODE, mode.name) } }
    fun updateRequireFallbackConsent(req: Boolean) { IceExecutor.runIo { repository.setPref(PrefKeys.REQUIRE_FALLBACK_CONSENT, req.toString()) } }
    fun updateLocalEngineEnabled(en: Boolean) { IceExecutor.runIo { repository.setPref(PrefKeys.LOCAL_ENGINE_ENABLED, en.toString()) } }
    fun updateLowMemoryMode(en: Boolean) { IceExecutor.runIo { repository.setPref(PrefKeys.LOW_MEMORY_MODE, en.toString()) } }
    fun updateMaxHistoryMessages(count: Int) { IceExecutor.runIo { repository.setPref(PrefKeys.MAX_HISTORY_MESSAGES, count.coerceIn(4, 40).toString()) } }
    fun updateDefaultSystemPrompt(prompt: String) { IceExecutor.runIo { repository.setPref(PrefKeys.DEFAULT_SYSTEM_PROMPT, prompt.trim()) } }
    fun updateThemeMode(mode: ThemeMode) { IceExecutor.runIo { repository.setPref(PrefKeys.THEME_MODE, mode.name) } }
    fun updateReaderFontSize(sizeSp: Int) { IceExecutor.runIo { repository.setPref(PrefKeys.READER_FONT_SIZE, sizeSp.coerceIn(14, 26).toString()) } }
    fun updateShowTranslation(show: Boolean) { IceExecutor.runIo { repository.setPref(PrefKeys.SHOW_TRANSLATION, show.toString()) } }

    fun toggleFavorite(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        IceExecutor.runIo {
            val current = settings.value.favorites.toMutableSet()
            val added = if (clean in current) { current.remove(clean); false } else { current.add(clean); true }
            repository.setPref(PrefKeys.FAVORITES_CSV, current.joinToString(","))
            showToast(if (added) "Ajouté aux favoris" else "Retiré des favoris")
        }
    }

    fun setLastReadSurah(surahNumber: Int) {
        IceExecutor.runIo { repository.setPref(PrefKeys.LAST_READ_SURAH, surahNumber.toString()) }
    }

    fun triggerMemoryCleanup() {
        memoryManager.requestLightCleanup()
        val snap = memoryManager.snapshot()
        memorySnapshot.set(snap)
        showToast("Nettoyage mémoire demandé (${snap.availableRamMb} Mo libres)")
    }

    fun updateTtsLanguage(lang: VoiceLang) {
        ttsManager.setLanguage(lang)
        IceExecutor.runIo { repository.setPref(PrefKeys.TTS_LANGUAGE, lang.name) }
    }

    fun updateTtsRate(rate: Float) {
        val safe = rate.coerceIn(0.6f, 2.0f)
        ttsManager.setRate(safe)
        IceExecutor.runIo { repository.setPref(PrefKeys.TTS_RATE, safe.toString()) }
    }

    fun updateSttLanguage(lang: VoiceLang) {
        val effective = if (lang == VoiceLang.AUTO) VoiceLang.FR else lang
        sttManager.setLanguage(effective)
        IceExecutor.runIo { repository.setPref(PrefKeys.STT_LANGUAGE, effective.name) }
    }

    fun speakText(text: String, id: String, languageOverride: VoiceLang? = null) {
        ttsManager.speak(text, id, languageOverride)
    }

    fun stopTts() {
        ttsManager.stop()
    }
}
