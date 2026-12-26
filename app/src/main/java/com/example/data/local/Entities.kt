package com.example.data.local

enum class ProviderType(val label: String) {
    OPENAI_COMPATIBLE("OpenAI Compatible"),
    GEMINI_REST("Gemini REST API"),
    PERSONAL_GATEWAY("Passerelle HTTPS")
}

enum class EngineSource(val badge: String) {
    CLOUD("CLOUD"),
    BACKUP_1("BACKUP 1"),
    BACKUP_2("BACKUP 2"),
    LOCAL("LOCAL"),
    SYSTEM("SYSTÈME")
}

data class ProviderEntity(
    val id: Long = 0,
    val name: String,
    val type: String = ProviderType.OPENAI_COMPATIBLE.name,
    val baseUrl: String,
    val apiKey: String = "",
    val modelId: String = "",
    val apiFormat: String = "chat/completions",
    val customHeadersJson: String = "{}",
    val timeoutSeconds: Int = 30,
    val maxOutputTokens: Int = 512,
    val contextLimitTokens: Int = 2048,
    val enabled: Boolean = false,
    val priority: Int = 1,
    val lastVerifiedAt: Long = 0L,
    val lastVerifiedModel: String = "",
    val lastStatus: String = "Non configuré"
)

data class DiscoveredModelEntity(
    val id: Long = 0,
    val providerId: Long,
    val modelId: String,
    val displayName: String,
    val source: String = "AUTO",
    val isVerified: Boolean = false,
    val lastLatencyMs: Long = 0L,
    val lastError: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class ConversationEntity(
    val id: Long = 0,
    val title: String,
    val moduleType: String = "CHAT",
    val systemPrompt: String = "",
    val lastEngineUsed: String = EngineSource.LOCAL.name,
    val messageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class MessageEntity(
    val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val content: String,
    val engineSource: String = EngineSource.LOCAL.name,
    val providerName: String = "",
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class AppPreferenceEntity(
    val key: String,
    val value: String
)
