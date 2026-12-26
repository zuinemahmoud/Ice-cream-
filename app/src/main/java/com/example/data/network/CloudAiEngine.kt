package com.example.data.network

import com.example.data.local.DiscoveredModelEntity
import com.example.data.local.ProviderEntity
import com.example.data.local.ProviderType
import com.example.engine.IceCancelToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

data class ChatTurn(val role: String, val content: String)

enum class CloudErrorKind {
    INVALID_CONFIG,
    INSECURE_URL,
    AUTH,
    QUOTA_OR_RATE,
    MODEL_NOT_FOUND,
    TEMPORARY_SERVER,
    NETWORK,
    TLS_FAILURE,
    CANCELLED,
    OUT_OF_MEMORY,
    UNKNOWN
}

sealed class CloudCallResult {
    data class Success(
        val text: String,
        val latencyMs: Long,
        val modelUsed: String,
        val providerName: String
    ) : CloudCallResult()

    data class Failure(
        val kind: CloudErrorKind,
        val message: String,
        val httpCode: Int = 0
    ) : CloudCallResult() {
        val isTemporaryForAutoFallback: Boolean
            get() = kind == CloudErrorKind.TEMPORARY_SERVER ||
                kind == CloudErrorKind.NETWORK
    }
}

sealed class DiscoveryResult {
    data class Success(
        val models: List<DiscoveredModelEntity>,
        val latencyMs: Long,
        val endpointUsed: String
    ) : DiscoveryResult()

    data class Failure(
        val kind: CloudErrorKind,
        val message: String,
        val httpCode: Int = 0
    ) : DiscoveryResult()
}

/**
 * Pure Android SDK HttpsURLConnection client (API 14+) replacing OkHttp to minimize RAM & APK size.
 * Enforces strict HTTPS & default system TLS validation (never bypasses TrustManager/HostnameVerifier).
 */
class CloudAiEngine {

    private fun validateHttpsUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed == "https://") {
            return Result.failure(IllegalArgumentException("URL de base manquante ou incomplète."))
        }
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: ""
            if (scheme != "https") {
                Result.failure(
                    SecurityException("Seul le protocole HTTPS sécurisé est autorisé (reçu : ${scheme.ifEmpty { "aucun" }}).")
                )
            } else if (uri.host.isNullOrBlank()) {
                Result.failure(IllegalArgumentException("Nom d'hôte invalide dans l'URL."))
            } else {
                Result.success(trimmed)
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Format d'URL invalide : ${e.message}"))
        }
    }

    private fun applyCustomHeaders(conn: HttpURLConnection, json: String) {
        val trimmed = json.trim()
        if (trimmed.isEmpty() || trimmed == "{}") return
        try {
            val obj = JSONObject(trimmed)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next().trim()
                val rawValue = obj.optString(rawKey, "")
                val cleanKey = rawKey.replace("\r", "").replace("\n", "")
                val cleanValue = rawValue.replace("\r", "").replace("\n", "")
                val lower = cleanKey.lowercase()
                if (cleanKey.isNotEmpty() && lower != "host" && lower != "content-length") {
                    conn.setRequestProperty(cleanKey, cleanValue)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun resolveChatEndpoint(baseUrl: String, type: ProviderType, modelId: String): String {
        val clean = baseUrl.trimEnd('/')
        return when (type) {
            ProviderType.GEMINI_REST -> {
                val encodedModel = modelId.removePrefix("models/").trim()
                when {
                    clean.endsWith("/v1beta") -> "$clean/models/$encodedModel:generateContent"
                    clean.endsWith("/v1") -> "$clean/models/$encodedModel:generateContent"
                    else -> "$clean/v1beta/models/$encodedModel:generateContent"
                }
            }
            ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY -> {
                when {
                    clean.endsWith("/chat/completions") -> clean
                    clean.endsWith("/v1") -> "$clean/chat/completions"
                    else -> "$clean/v1/chat/completions"
                }
            }
        }
    }

    private fun resolveModelsEndpoint(baseUrl: String, type: ProviderType): String {
        val clean = baseUrl.trimEnd('/')
        return when (type) {
            ProviderType.GEMINI_REST -> {
                when {
                    clean.endsWith("/v1beta") || clean.endsWith("/v1") -> "$clean/models"
                    else -> "$clean/v1beta/models"
                }
            }
            ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY -> {
                when {
                    clean.endsWith("/models") -> clean
                    clean.endsWith("/v1") -> "$clean/models"
                    else -> "$clean/v1/models"
                }
            }
        }
    }

    fun generate(
        provider: ProviderEntity,
        messages: List<ChatTurn>,
        systemPrompt: String,
        maxTokensOverride: Int? = null,
        cancelToken: IceCancelToken? = null
    ): CloudCallResult {
        val type = runCatching { ProviderType.valueOf(provider.type) }
            .getOrDefault(ProviderType.OPENAI_COMPATIBLE)

        val validUrl = validateHttpsUrl(provider.baseUrl).getOrElse { err ->
            val kind = if (err is SecurityException) CloudErrorKind.INSECURE_URL else CloudErrorKind.INVALID_CONFIG
            return CloudCallResult.Failure(kind, err.message ?: "URL invalide")
        }

        if (provider.modelId.isBlank()) {
            return CloudCallResult.Failure(
                CloudErrorKind.INVALID_CONFIG,
                "Aucun Model ID défini pour « ${provider.name} »."
            )
        }

        if (type != ProviderType.PERSONAL_GATEWAY && provider.apiKey.isBlank()) {
            return CloudCallResult.Failure(
                CloudErrorKind.AUTH,
                "Clé API manquante pour « ${provider.name} »."
            )
        }

        val endpoint = resolveChatEndpoint(validUrl, type, provider.modelId)
        val maxTokens = (maxTokensOverride ?: provider.maxOutputTokens).coerceIn(32, 4096)

        val payload = try {
            when (type) {
                ProviderType.GEMINI_REST -> buildGeminiPayload(messages, systemPrompt, maxTokens)
                ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY ->
                    buildOpenAiPayload(provider.modelId, messages, systemPrompt, maxTokens)
            }
        } catch (e: OutOfMemoryError) {
            return CloudCallResult.Failure(
                CloudErrorKind.OUT_OF_MEMORY,
                "Mémoire insuffisante pour préparer la requête (${e.message ?: "OOM"})."
            )
        }

        val start = System.currentTimeMillis()
        return try {
            val (code, body) = executeHttp(
                endpoint = endpoint,
                method = "POST",
                provider = provider,
                type = type,
                jsonPayload = payload.toString(),
                cancelToken = cancelToken
            )
            val latency = System.currentTimeMillis() - start

            if (code in 200..299) {
                val extracted = when (type) {
                    ProviderType.GEMINI_REST -> parseGeminiResponse(body)
                    ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY ->
                        parseOpenAiResponse(body)
                }
                if (extracted.isNullOrBlank()) {
                    CloudCallResult.Failure(
                        CloudErrorKind.UNKNOWN,
                        "Réponse reçue (HTTP $code) mais aucun texte exploitable.",
                        code
                    )
                } else {
                    CloudCallResult.Success(
                        text = extracted.trim(),
                        latencyMs = latency,
                        modelUsed = provider.modelId,
                        providerName = provider.name
                    )
                }
            } else {
                classifyHttpError(code, body, provider.name)
            }
        } catch (e: OutOfMemoryError) {
            CloudCallResult.Failure(
                CloudErrorKind.OUT_OF_MEMORY,
                "Mémoire saturée (OutOfMemory) pendant la réception de la réponse."
            )
        } catch (e: Exception) {
            if (cancelToken?.isCancelled == true) {
                CloudCallResult.Failure(CloudErrorKind.CANCELLED, "Génération interrompue par l'utilisateur.")
            } else {
                classifyException(e)
            }
        }
    }

    fun discoverModels(provider: ProviderEntity, cancelToken: IceCancelToken? = null): DiscoveryResult {
        val type = runCatching { ProviderType.valueOf(provider.type) }
            .getOrDefault(ProviderType.OPENAI_COMPATIBLE)

        val validUrl = validateHttpsUrl(provider.baseUrl).getOrElse { err ->
            val kind = if (err is SecurityException) CloudErrorKind.INSECURE_URL else CloudErrorKind.INVALID_CONFIG
            return DiscoveryResult.Failure(kind, err.message ?: "URL invalide")
        }

        val endpoint = resolveModelsEndpoint(validUrl, type)
        val start = System.currentTimeMillis()
        return try {
            val (code, body) = executeHttp(
                endpoint = endpoint,
                method = "GET",
                provider = provider,
                type = type,
                jsonPayload = null,
                cancelToken = cancelToken
            )
            val latency = System.currentTimeMillis() - start

            if (code !in 200..299) {
                val err = classifyHttpError(code, body, provider.name)
                return DiscoveryResult.Failure(err.kind, err.message, code)
            }

            val models = when (type) {
                ProviderType.GEMINI_REST -> parseGeminiModels(provider.id, body)
                ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY ->
                    parseOpenAiModels(provider.id, body)
            }

            DiscoveryResult.Success(
                models = models,
                latencyMs = latency,
                endpointUsed = endpoint
            )
        } catch (e: Exception) {
            val err = classifyException(e)
            DiscoveryResult.Failure(err.kind, err.message)
        }
    }

    fun testModel(provider: ProviderEntity, modelId: String): CloudCallResult {
        val candidate = provider.copy(modelId = modelId.trim())
        return generate(
            provider = candidate,
            messages = listOf(ChatTurn("user", "Réponds simplement : OK")),
            systemPrompt = "Test de connectivité minimal.",
            maxTokensOverride = 16
        )
    }

    private fun executeHttp(
        endpoint: String,
        method: String,
        provider: ProviderEntity,
        type: ProviderType,
        jsonPayload: String?,
        cancelToken: IceCancelToken?
    ): Pair<Int, String> {
        if (cancelToken?.isCancelled == true) {
            throw IOException("Canceled")
        }
        val safeTimeoutMs = provider.timeoutSeconds.coerceIn(5, 120) * 1000
        val conn = (URL(endpoint).openConnection() as? HttpsURLConnection)
            ?: throw SecurityException("Connexion HTTPS requise.")
        cancelToken?.attachConnection(conn)
        return try {
            conn.requestMethod = method
            conn.connectTimeout = minOf(safeTimeoutMs, 20_000)
            conn.readTimeout = safeTimeoutMs
            conn.useCaches = false
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "ICE-AI-Hybrid/1.0")

            when (type) {
                ProviderType.GEMINI_REST -> {
                    if (provider.apiKey.isNotBlank()) {
                        conn.setRequestProperty("x-goog-api-key", provider.apiKey.trim())
                    }
                }
                ProviderType.OPENAI_COMPATIBLE, ProviderType.PERSONAL_GATEWAY -> {
                    if (provider.apiKey.isNotBlank()) {
                        conn.setRequestProperty("Authorization", "Bearer ${provider.apiKey.trim()}")
                    }
                }
            }
            applyCustomHeaders(conn, provider.customHeadersJson)

            if (jsonPayload != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val bytes = jsonPayload.toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { os ->
                    os.write(bytes)
                    os.flush()
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = readCappedUtf8(stream, maxBytes = 512 * 1024, cancelToken = cancelToken)
            Pair(code, body)
        } finally {
            cancelToken?.attachConnection(null)
            runCatching { conn.disconnect() }
        }
    }

    private fun readCappedUtf8(
        stream: InputStream?,
        maxBytes: Int,
        cancelToken: IceCancelToken?
    ): String {
        if (stream == null) return ""
        return stream.use { input ->
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total < maxBytes) {
                if (cancelToken?.isCancelled == true) throw IOException("Canceled")
                val toRead = minOf(buf.size, maxBytes - total)
                val n = input.read(buf, 0, toRead)
                if (n <= 0) break
                baos.write(buf, 0, n)
                total += n
            }
            String(baos.toByteArray(), Charsets.UTF_8)
        }
    }

    private fun buildOpenAiPayload(
        modelId: String,
        messages: List<ChatTurn>,
        systemPrompt: String,
        maxTokens: Int
    ): JSONObject {
        val arr = JSONArray()
        if (systemPrompt.isNotBlank()) {
            arr.put(JSONObject().put("role", "system").put("content", systemPrompt.trim()))
        }
        messages.forEach { turn ->
            val role = if (turn.role == "assistant") "assistant" else "user"
            arr.put(JSONObject().put("role", role).put("content", turn.content))
        }
        return JSONObject()
            .put("model", modelId.trim())
            .put("messages", arr)
            .put("max_tokens", maxTokens)
            .put("temperature", 0.4)
    }

    private fun buildGeminiPayload(
        messages: List<ChatTurn>,
        systemPrompt: String,
        maxTokens: Int
    ): JSONObject {
        val contents = JSONArray()
        messages.forEach { turn ->
            val role = if (turn.role == "assistant") "model" else "user"
            val parts = JSONArray().put(JSONObject().put("text", turn.content))
            contents.put(JSONObject().put("role", role).put("parts", parts))
        }
        val root = JSONObject().put("contents", contents)
        if (systemPrompt.isNotBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt.trim()))
                )
            )
        }
        root.put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens))
        return root
    }

    private fun parseOpenAiResponse(body: String): String? {
        return try {
            val root = JSONObject(body)
            val choices = root.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val first = choices.getJSONObject(0)
                first.optJSONObject("message")?.optString("content")
                    ?.takeIf { it.isNotBlank() }
                    ?: first.optString("text").takeIf { it.isNotBlank() }
            } else {
                root.optString("reply").takeIf { it.isNotBlank() }
                    ?: root.optString("response").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseGeminiResponse(body: String): String? {
        return try {
            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts") ?: return null
            buildString {
                for (i in 0 until parts.length()) {
                    append(parts.getJSONObject(i).optString("text", ""))
                }
            }.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseOpenAiModels(providerId: Long, body: String): List<DiscoveredModelEntity> {
        val out = mutableListOf<DiscoveredModelEntity>()
        try {
            val root = JSONObject(body)
            val data = root.optJSONArray("data") ?: root.optJSONArray("models") ?: return emptyList()
            for (i in 0 until data.length().coerceAtMost(80)) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id").ifBlank { item.optString("name") }.trim()
                if (id.isNotEmpty()) {
                    out.add(
                        DiscoveredModelEntity(
                            providerId = providerId,
                            modelId = id,
                            displayName = id,
                            source = "AUTO",
                            isVerified = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return out
    }

    private fun parseGeminiModels(providerId: Long, body: String): List<DiscoveredModelEntity> {
        val out = mutableListOf<DiscoveredModelEntity>()
        try {
            val root = JSONObject(body)
            val models = root.optJSONArray("models") ?: return emptyList()
            for (i in 0 until models.length().coerceAtMost(80)) {
                val item = models.optJSONObject(i) ?: continue
                val rawName = item.optString("name", "").trim()
                val id = rawName.removePrefix("models/")
                val display = item.optString("displayName", id).ifBlank { id }
                val methods = item.optJSONArray("supportedGenerationMethods")
                val supportsGenerate = if (methods == null) {
                    true
                } else {
                    (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                }
                if (id.isNotEmpty() && supportsGenerate) {
                    out.add(
                        DiscoveredModelEntity(
                            providerId = providerId,
                            modelId = id,
                            displayName = display,
                            source = "PROVIDER",
                            isVerified = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return out
    }

    private fun extractErrorSnippet(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val obj = JSONObject(body)
            val errObj = obj.optJSONObject("error")
            (errObj?.optString("message") ?: obj.optString("message", ""))
                .replace(Regex("(sk-[A-Za-z0-9_-]{8,}|AIza[A-Za-z0-9_-]{12,})"), "[CLÉ MASQUÉE]")
                .take(180)
        } catch (_: Exception) {
            body.take(120)
                .replace(Regex("(sk-[A-Za-z0-9_-]{8,}|AIza[A-Za-z0-9_-]{12,})"), "[CLÉ MASQUÉE]")
        }
    }

    private fun classifyHttpError(code: Int, body: String, providerName: String): CloudCallResult.Failure {
        val snippet = extractErrorSnippet(body)
        val suffix = if (snippet.isNotBlank()) " — $snippet" else ""
        return when (code) {
            401, 403 -> CloudCallResult.Failure(
                CloudErrorKind.AUTH,
                "Authentification refusée ($code) sur « $providerName »$suffix",
                code
            )
            404 -> CloudCallResult.Failure(
                CloudErrorKind.MODEL_NOT_FOUND,
                "Endpoint ou modèle introuvable (404) sur « $providerName »$suffix",
                code
            )
            429 -> CloudCallResult.Failure(
                CloudErrorKind.QUOTA_OR_RATE,
                "Quota ou limite de requêtes dépassée (429) sur « $providerName »$suffix",
                code
            )
            in 500..599, 408 -> CloudCallResult.Failure(
                CloudErrorKind.TEMPORARY_SERVER,
                "Erreur temporaire du serveur ($code) sur « $providerName »$suffix",
                code
            )
            else -> CloudCallResult.Failure(
                CloudErrorKind.UNKNOWN,
                "Réponse HTTP inattendue ($code) de « $providerName »$suffix",
                code
            )
        }
    }

    private fun classifyException(e: Exception): CloudCallResult.Failure {
        return when (e) {
            is SSLException -> CloudCallResult.Failure(
                CloudErrorKind.TLS_FAILURE,
                "Échec TLS/SSL : certificat ou protocole TLS 1.2+ requis (${e.localizedMessage ?: "TLS"}). Sur Android 4.0.x, passez par votre passerelle HTTPS."
            )
            is SocketTimeoutException -> CloudCallResult.Failure(
                CloudErrorKind.TEMPORARY_SERVER,
                "Délai d'attente dépassé (timeout)."
            )
            is UnknownHostException -> CloudCallResult.Failure(
                CloudErrorKind.NETWORK,
                "Résolution DNS impossible : vérifiez le Wi-Fi et l'adresse du fournisseur."
            )
            is IOException -> {
                if (e.message?.contains("Canceled", ignoreCase = true) == true) {
                    CloudCallResult.Failure(CloudErrorKind.CANCELLED, "Génération interrompue par l'utilisateur.")
                } else {
                    CloudCallResult.Failure(
                        CloudErrorKind.NETWORK,
                        "Erreur réseau : ${e.localizedMessage ?: "connexion interrompue"}."
                    )
                }
            }
            else -> CloudCallResult.Failure(
                CloudErrorKind.UNKNOWN,
                "Erreur inattendue : ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }
}
