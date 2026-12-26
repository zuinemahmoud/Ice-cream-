package com.example.data.local

import com.example.engine.IceState

object PrefKeys {
    const val ROUTING_MODE = "routing_mode" // AUTO, CLOUD_ONLY, LOCAL_ONLY
    const val REQUIRE_FALLBACK_CONSENT = "require_fallback_consent" // true / false
    const val LOCAL_ENGINE_ENABLED = "local_engine_enabled" // true / false
    const val LOW_MEMORY_MODE = "low_memory_mode" // true / false
    const val MAX_HISTORY_MESSAGES = "max_history_messages" // e.g. 6
    const val DEFAULT_SYSTEM_PROMPT = "default_system_prompt"
    const val THEME_MODE = "theme_mode"
    const val READER_FONT_SIZE = "reader_font_size" // 14..26 sp
    const val SHOW_TRANSLATION = "show_translation" // true / false
    const val FAVORITES_CSV = "favorites_csv"
    const val LAST_READ_SURAH = "last_read_surah"
    const val BOOK_PAGE_PREFIX = "book_page_"
    const val TTS_LANGUAGE = "tts_language" // AUTO, FR, AR, EN
    const val TTS_RATE = "tts_rate" // 0.6..2.0
    const val STT_LANGUAGE = "stt_language" // FR, AR, EN
}

class IceRepository(private val db: IceDbHelper) {

    val providers = IceState<List<ProviderEntity>>(emptyList())
    val allModels = IceState<List<DiscoveredModelEntity>>(emptyList())
    val conversationCount = IceState(0)
    val preferences = IceState<List<AppPreferenceEntity>>(emptyList())

    fun refreshAllObservers() {
        providers.set(db.getAllProviders())
        allModels.set(db.getAllModels())
        conversationCount.set(db.conversationCount())
        preferences.set(db.getAllPreferences())
    }

    fun ensureSeededDefaults() {
        if (db.providerCount() == 0) {
            db.insertProvider(
                ProviderEntity(
                    name = "Principal (OpenAI-Compatible)",
                    type = ProviderType.OPENAI_COMPATIBLE.name,
                    baseUrl = "https://api.openai.com",
                    apiKey = "",
                    modelId = "gpt-4o-mini",
                    apiFormat = "chat/completions",
                    customHeadersJson = "{}",
                    timeoutSeconds = 25,
                    maxOutputTokens = 320,
                    contextLimitTokens = 1024,
                    enabled = false,
                    priority = 1,
                    lastStatus = "Clé API requise"
                )
            )
            db.insertProvider(
                ProviderEntity(
                    name = "Secours 1 (Gemini REST)",
                    type = ProviderType.GEMINI_REST.name,
                    baseUrl = "https://generativelanguage.googleapis.com",
                    apiKey = "",
                    modelId = "gemini-2.0-flash",
                    apiFormat = "generateContent",
                    customHeadersJson = "{}",
                    timeoutSeconds = 25,
                    maxOutputTokens = 320,
                    contextLimitTokens = 1024,
                    enabled = false,
                    priority = 2,
                    lastStatus = "Clé API requise"
                )
            )
            db.insertProvider(
                ProviderEntity(
                    name = "Secours 2 (Passerelle HTTPS)",
                    type = ProviderType.PERSONAL_GATEWAY.name,
                    baseUrl = "https://",
                    apiKey = "",
                    modelId = "",
                    apiFormat = "chat/completions",
                    customHeadersJson = "{}",
                    timeoutSeconds = 30,
                    maxOutputTokens = 256,
                    contextLimitTokens = 768,
                    enabled = false,
                    priority = 3,
                    lastStatus = "URL à configurer"
                )
            )
        }
        if (db.getPreference(PrefKeys.ROUTING_MODE) == null) {
            db.setPreference(PrefKeys.ROUTING_MODE, "AUTO")
            db.setPreference(PrefKeys.REQUIRE_FALLBACK_CONSENT, "true")
            db.setPreference(PrefKeys.LOCAL_ENGINE_ENABLED, "true")
            db.setPreference(PrefKeys.LOW_MEMORY_MODE, "true")
            db.setPreference(PrefKeys.MAX_HISTORY_MESSAGES, "6")
            db.setPreference(PrefKeys.THEME_MODE, "DARK")
            db.setPreference(
                PrefKeys.DEFAULT_SYSTEM_PROMPT,
                "Tu es ICE AI Hybrid, un assistant concis optimisé pour tablette à mémoire limitée (500 Mo RAM). Réponds clairement et brièvement dans la langue de l'utilisateur."
            )
        }
        refreshAllObservers()
    }

    fun getProviders(): List<ProviderEntity> = db.getAllProviders()
    fun getProvider(id: Long): ProviderEntity? = db.getProviderById(id)

    fun saveProvider(provider: ProviderEntity): Long {
        val id = if (provider.id == 0L) {
            db.insertProvider(provider)
        } else {
            db.updateProvider(provider)
            provider.id
        }
        providers.set(db.getAllProviders())
        return id
    }

    fun deleteProvider(provider: ProviderEntity) {
        db.deleteProvider(provider.id)
        providers.set(db.getAllProviders())
        allModels.set(db.getAllModels())
    }

    fun replaceAutoDiscoveredModels(providerId: Long, models: List<DiscoveredModelEntity>) {
        db.clearUnverifiedAutoModels(providerId)
        db.upsertModels(models)
        allModels.set(db.getAllModels())
    }

    fun upsertModel(model: DiscoveredModelEntity) {
        db.upsertModel(model)
        allModels.set(db.getAllModels())
    }

    fun markModelVerification(
        providerId: Long,
        modelId: String,
        verified: Boolean,
        latencyMs: Long,
        error: String
    ) {
        val now = System.currentTimeMillis()
        db.updateModelVerification(providerId, modelId, verified, latencyMs, error, now)
        val provider = db.getProviderById(providerId)
        if (provider != null) {
            val status = if (verified) "OK (${latencyMs} ms)" else "Échec: ${error.take(60)}"
            db.updateProvider(
                provider.copy(
                    lastVerifiedAt = if (verified) now else provider.lastVerifiedAt,
                    lastVerifiedModel = if (verified) modelId else provider.lastVerifiedModel,
                    lastStatus = status
                )
            )
            providers.set(db.getAllProviders())
        }
        allModels.set(db.getAllModels())
    }

    fun getConversations(query: String, limit: Int): List<ConversationEntity> {
        return if (query.isBlank()) db.getConversationsPage(limit, 0)
        else db.searchConversations(query.trim())
    }

    fun searchMessages(query: String): List<MessageEntity> = db.searchMessageContent(query)

    fun createConversation(
        title: String,
        moduleType: String = "CHAT",
        systemPrompt: String = ""
    ): Long {
        val now = System.currentTimeMillis()
        val id = db.insertConversation(
            ConversationEntity(
                title = title.trim().ifEmpty { "Nouvelle conversation" }.take(80),
                moduleType = moduleType,
                systemPrompt = systemPrompt,
                createdAt = now,
                updatedAt = now
            )
        )
        conversationCount.set(db.conversationCount())
        return id
    }

    fun getMessages(conversationId: Long, limit: Int = 100): List<MessageEntity> =
        db.getMessagesForConversation(conversationId, limit)

    fun getRecentMessages(conversationId: Long, limit: Int): List<MessageEntity> =
        db.getRecentMessagesDesc(conversationId, limit).reversed()

    fun appendMessage(
        conversationId: Long,
        role: String,
        content: String,
        engineSource: EngineSource,
        providerName: String = "",
        modelUsed: String = "",
        latencyMs: Long = 0L,
        isError: Boolean = false
    ): Long {
        val msgId = db.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                engineSource = engineSource.name,
                providerName = providerName,
                modelUsed = modelUsed,
                latencyMs = latencyMs,
                isError = isError,
                timestamp = System.currentTimeMillis()
            )
        )
        val conv = db.getConversationById(conversationId)
        if (conv != null) {
            val newTitle = if (conv.messageCount == 0 && role == "user") {
                content.replace("\n", " ").trim().take(48).ifEmpty { conv.title }
            } else {
                conv.title
            }
            db.updateConversation(
                conv.copy(
                    title = newTitle,
                    lastEngineUsed = if (role == "assistant") engineSource.name else conv.lastEngineUsed,
                    messageCount = conv.messageCount + 1,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return msgId
    }

    fun deleteConversation(id: Long) {
        db.deleteConversationById(id)
        conversationCount.set(db.conversationCount())
    }

    fun clearAllConversations() {
        db.deleteAllConversations()
        conversationCount.set(db.conversationCount())
    }

    fun getPref(key: String, default: String = ""): String =
        db.getPreference(key) ?: default

    fun setPref(key: String, value: String) {
        db.setPreference(key, value)
        preferences.set(db.getAllPreferences())
    }
}

fun maskApiKey(key: String): String {
    val trimmed = key.trim()
    if (trimmed.isEmpty()) return "Non définie"
    if (trimmed.length <= 8) return "••••••"
    return "${trimmed.take(4)}••••${trimmed.takeLast(3)}"
}
