package com.example.data.local

import kotlinx.coroutines.flow.Flow

object PrefKeys {
    const val ROUTING_MODE = "routing_mode" // AUTO, CLOUD_ONLY, LOCAL_ONLY
    const val REQUIRE_FALLBACK_CONSENT = "require_fallback_consent" // true / false
    const val LOCAL_ENGINE_ENABLED = "local_engine_enabled" // true / false
    const val LOW_MEMORY_MODE = "low_memory_mode" // true / false
    const val MAX_HISTORY_MESSAGES = "max_history_messages" // e.g. 6
    const val DEFAULT_SYSTEM_PROMPT = "default_system_prompt"
    const val THEME_MODE = "theme_mode" // DARK, BLACK, EMERALD, LIGHT, SEPIA, SAND, SYSTEM
    const val READER_FONT_SIZE = "reader_font_size" // 14..26 sp
    const val SHOW_TRANSLATION = "show_translation" // true / false
    const val FAVORITES_CSV = "favorites_csv" // comma-separated ids
    const val LAST_READ_SURAH = "last_read_surah" // surah number
    const val BOOK_PAGE_PREFIX = "book_page_" // + bookId -> pageIndex
}

class IceRepository(private val db: IceDatabase) {

    val providers: Flow<List<ProviderEntity>> = db.providerDao().observeAll()
    val allModels: Flow<List<DiscoveredModelEntity>> = db.discoveredModelDao().observeAll()
    val conversationCount: Flow<Int> = db.conversationDao().observeCount()
    val preferences: Flow<List<AppPreferenceEntity>> = db.preferenceDao().observeAll()

    suspend fun ensureSeededDefaults() {
        if (db.providerDao().count() == 0) {
            // Seed 3 unconfigured profiles (no fake API keys!) illustrating Primary + Backup 1 + Backup 2
            db.providerDao().insert(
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
            db.providerDao().insert(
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
            db.providerDao().insert(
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
        if (db.preferenceDao().getValue(PrefKeys.ROUTING_MODE) == null) {
            setPref(PrefKeys.ROUTING_MODE, "AUTO")
            setPref(PrefKeys.REQUIRE_FALLBACK_CONSENT, "true")
            setPref(PrefKeys.LOCAL_ENGINE_ENABLED, "true")
            setPref(PrefKeys.LOW_MEMORY_MODE, "true")
            setPref(PrefKeys.MAX_HISTORY_MESSAGES, "6")
            setPref(PrefKeys.THEME_MODE, "DARK")
            setPref(
                PrefKeys.DEFAULT_SYSTEM_PROMPT,
                "Tu es ICE AI Hybrid, un assistant concis optimisé pour tablette à mémoire limitée (500 Mo RAM). Réponds clairement et brièvement dans la langue de l'utilisateur."
            )
        }
    }

    suspend fun getProviders(): List<ProviderEntity> = db.providerDao().getAll()
    suspend fun getProvider(id: Long): ProviderEntity? = db.providerDao().getById(id)

    suspend fun saveProvider(provider: ProviderEntity): Long {
        return if (provider.id == 0L) {
            db.providerDao().insert(provider)
        } else {
            db.providerDao().update(provider)
            provider.id
        }
    }

    suspend fun deleteProvider(provider: ProviderEntity) = db.providerDao().delete(provider)

    fun observeModelsForProvider(providerId: Long): Flow<List<DiscoveredModelEntity>> =
        db.discoveredModelDao().observeForProvider(providerId)

    suspend fun replaceAutoDiscoveredModels(providerId: Long, models: List<DiscoveredModelEntity>) {
        db.discoveredModelDao().clearUnverifiedAuto(providerId)
        db.discoveredModelDao().upsertAll(models)
    }

    suspend fun upsertModel(model: DiscoveredModelEntity) = db.discoveredModelDao().upsert(model)

    suspend fun markModelVerification(
        providerId: Long,
        modelId: String,
        verified: Boolean,
        latencyMs: Long,
        error: String
    ) {
        val now = System.currentTimeMillis()
        db.discoveredModelDao().updateVerification(
            providerId = providerId,
            modelId = modelId,
            verified = verified,
            latencyMs = latencyMs,
            error = error,
            updatedAt = now
        )
        val provider = db.providerDao().getById(providerId)
        if (provider != null) {
            val status = if (verified) {
                "OK (${latencyMs} ms)"
            } else {
                "Échec: ${error.take(60)}"
            }
            db.providerDao().update(
                provider.copy(
                    lastVerifiedAt = if (verified) now else provider.lastVerifiedAt,
                    lastVerifiedModel = if (verified) modelId else provider.lastVerifiedModel,
                    lastStatus = status
                )
            )
        }
    }

    fun observeConversations(limit: Int = 40, offset: Int = 0): Flow<List<ConversationEntity>> =
        db.conversationDao().observePage(limit, offset)

    fun searchConversations(query: String): Flow<List<ConversationEntity>> =
        db.conversationDao().search(query)

    suspend fun searchMessages(query: String): List<MessageEntity> =
        db.messageDao().searchContent(query)

    suspend fun createConversation(
        title: String,
        moduleType: String = "CHAT",
        systemPrompt: String = ""
    ): Long {
        val now = System.currentTimeMillis()
        return db.conversationDao().insert(
            ConversationEntity(
                title = title.trim().ifEmpty { "Nouvelle conversation" }.take(80),
                moduleType = moduleType,
                systemPrompt = systemPrompt,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun observeMessages(conversationId: Long, limit: Int = 100): Flow<List<MessageEntity>> =
        db.messageDao().observeForConversation(conversationId, limit)

    suspend fun getRecentMessages(conversationId: Long, limit: Int): List<MessageEntity> =
        db.messageDao().getRecentMessages(conversationId, limit).reversed()

    suspend fun appendMessage(
        conversationId: Long,
        role: String,
        content: String,
        engineSource: EngineSource,
        providerName: String = "",
        modelUsed: String = "",
        latencyMs: Long = 0L,
        isError: Boolean = false
    ): Long {
        val msgId = db.messageDao().insert(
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
        val conv = db.conversationDao().getById(conversationId)
        if (conv != null) {
            val newTitle = if (conv.messageCount == 0 && role == "user") {
                content.replace("\n", " ").trim().take(48).ifEmpty { conv.title }
            } else {
                conv.title
            }
            db.conversationDao().update(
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

    suspend fun deleteConversation(id: Long) = db.conversationDao().deleteById(id)
    suspend fun clearAllConversations() = db.conversationDao().deleteAll()

    suspend fun getPref(key: String, default: String = ""): String =
        db.preferenceDao().getValue(key) ?: default

    suspend fun setPref(key: String, value: String) =
        db.preferenceDao().setValue(AppPreferenceEntity(key, value))
}

fun maskApiKey(key: String): String {
    val trimmed = key.trim()
    if (trimmed.isEmpty()) return "Non définie"
    if (trimmed.length <= 8) return "••••••"
    return "${trimmed.take(4)}••••${trimmed.takeLast(3)}"
}
