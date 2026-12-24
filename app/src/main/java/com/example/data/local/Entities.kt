package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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

@Entity(tableName = "providers")
data class ProviderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val priority: Int = 1, // 1 = Primary, 2 = Backup 1, 3 = Backup 2
    val lastVerifiedAt: Long = 0L,
    val lastVerifiedModel: String = "",
    val lastStatus: String = "Non configuré"
)

@Entity(
    tableName = "discovered_models",
    foreignKeys = [
        ForeignKey(
            entity = ProviderEntity::class,
            parentColumns = ["id"],
            childColumns = ["providerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("providerId"), Index(value = ["providerId", "modelId"], unique = true)]
)
data class DiscoveredModelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: Long,
    val modelId: String,
    val displayName: String,
    val source: String = "AUTO", // AUTO, PROVIDER, MANUAL
    val isVerified: Boolean = false,
    val lastLatencyMs: Long = 0L,
    val lastError: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val moduleType: String = "CHAT", // CHAT, TRANSLATOR, WRITING, OFFLINE
    val systemPrompt: String = "",
    val lastEngineUsed: String = EngineSource.LOCAL.name,
    val messageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId"), Index("timestamp")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // user, assistant, system
    val content: String,
    val engineSource: String = EngineSource.LOCAL.name,
    val providerName: String = "",
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_preferences")
data class AppPreferenceEntity(
    @PrimaryKey val key: String,
    val value: String
)
