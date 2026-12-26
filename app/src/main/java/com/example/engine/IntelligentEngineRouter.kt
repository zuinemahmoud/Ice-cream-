package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.local.EngineSource
import com.example.data.local.ProviderEntity
import com.example.data.network.ChatTurn
import com.example.data.network.CloudAiEngine
import com.example.data.network.CloudCallResult
import com.example.data.network.CloudErrorKind

enum class RoutingMode(val label: String, val subtitle: String) {
    AUTO("Automatique", "Cloud prioritaire → Secours → Local"),
    CLOUD_ONLY("Cloud uniquement", "Ne bascule jamais vers le local"),
    LOCAL_ONLY("Local uniquement", "100 % hors ligne, aucune requête réseau")
}

sealed class RouteOutcome {
    data class Success(
        val text: String,
        val engineSource: EngineSource,
        val providerName: String,
        val modelUsed: String,
        val latencyMs: Long,
        val note: String = ""
    ) : RouteOutcome()

    data class NeedsFallbackConsent(
        val failedProvider: ProviderEntity,
        val failureMessage: String,
        val failureKind: CloudErrorKind,
        val nextProvider: ProviderEntity,
        val nextSource: EngineSource
    ) : RouteOutcome()

    data class ProposeLocalFallback(
        val reason: String,
        val errorDetails: String
    ) : RouteOutcome()

    data class ExplicitFailure(
        val message: String,
        val kind: CloudErrorKind = CloudErrorKind.UNKNOWN
    ) : RouteOutcome()
}

class IntelligentEngineRouter(
    private val context: Context,
    private val cloudEngine: CloudAiEngine,
    private val memoryManager: AdaptiveMemoryManager
) {

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    fun sourceForPriority(priority: Int): EngineSource {
        return when (priority) {
            1 -> EngineSource.CLOUD
            2 -> EngineSource.BACKUP_1
            else -> EngineSource.BACKUP_2
        }
    }

    fun route(
        mode: RoutingMode,
        providers: List<ProviderEntity>,
        messages: List<ChatTurn>,
        systemPrompt: String,
        localEngineEnabled: Boolean,
        lowMemoryMode: Boolean,
        requireFallbackConsent: Boolean,
        startFromProviderIndex: Int = 0,
        consentGrantedForCurrentFallback: Boolean = false,
        cancelToken: IceCancelToken? = null
    ): RouteOutcome {
        val activeProviders = providers
            .filter { it.enabled }
            .sortedBy { it.priority }
            .take(3)

        val mem = memoryManager.snapshot()
        if (mem.lowMemoryFlag && lowMemoryMode) {
            memoryManager.requestLightCleanup()
        }

        if (mode == RoutingMode.LOCAL_ONLY) {
            if (!localEngineEnabled) {
                return RouteOutcome.ExplicitFailure(
                    "Le moteur local est désactivé dans les réglages. Activez-le ou passez en mode Automatique.",
                    CloudErrorKind.INVALID_CONFIG
                )
            }
            return RouteOutcome.ProposeLocalFallback(
                reason = "Mode local sélectionné manuellement.",
                errorDetails = ""
            )
        }

        if (activeProviders.isEmpty()) {
            return if (mode == RoutingMode.AUTO && localEngineEnabled) {
                RouteOutcome.ProposeLocalFallback(
                    reason = "Aucun fournisseur Cloud actif configuré.",
                    errorDetails = "Configurez et activez un profil dans « Fournisseurs » pour interroger un modèle distant."
                )
            } else {
                RouteOutcome.ExplicitFailure(
                    "Aucun fournisseur Cloud actif. Configurez au moins un profil dans « Fournisseurs ».",
                    CloudErrorKind.INVALID_CONFIG
                )
            }
        }

        if (!isNetworkAvailable()) {
            return if (mode == RoutingMode.AUTO && localEngineEnabled) {
                RouteOutcome.ProposeLocalFallback(
                    reason = "Aucune connexion Wi-Fi/réseau détectée.",
                    errorDetails = "L'appareil est hors ligne."
                )
            } else {
                RouteOutcome.ExplicitFailure(
                    "Pas de connexion réseau disponible. Vérifiez le Wi-Fi dans Diagnostic.",
                    CloudErrorKind.NETWORK
                )
            }
        }

        var idx = startFromProviderIndex
        var lastErrorMsg = ""
        var lastErrorKind = CloudErrorKind.UNKNOWN

        while (idx < activeProviders.size) {
            if (cancelToken?.isCancelled == true) {
                return RouteOutcome.ExplicitFailure("Génération interrompue par l'utilisateur.", CloudErrorKind.CANCELLED)
            }
            val provider = activeProviders[idx]
            val source = sourceForPriority(provider.priority)
            val trimmedMessages = memoryManager.trimContext(
                turns = messages,
                maxTokens = provider.contextLimitTokens,
                lowMemoryMode = lowMemoryMode,
                availableRamMb = mem.availableRamMb
            )

            val result = cloudEngine.generate(
                provider = provider,
                messages = trimmedMessages,
                systemPrompt = systemPrompt,
                maxTokensOverride = if (lowMemoryMode) provider.maxOutputTokens.coerceAtMost(384) else null,
                cancelToken = cancelToken
            )

            when (result) {
                is CloudCallResult.Success -> {
                    val note = if (idx > 0) "Basculé sur ${source.badge} (${provider.name})" else ""
                    return RouteOutcome.Success(
                        text = result.text,
                        engineSource = source,
                        providerName = result.providerName,
                        modelUsed = result.modelUsed,
                        latencyMs = result.latencyMs,
                        note = note
                    )
                }
                is CloudCallResult.Failure -> {
                    lastErrorMsg = result.message
                    lastErrorKind = result.kind

                    if (result.kind == CloudErrorKind.CANCELLED) {
                        return RouteOutcome.ExplicitFailure(result.message, result.kind)
                    }

                    val hasNext = idx + 1 < activeProviders.size
                    if (hasNext && result.isTemporaryForAutoFallback) {
                        val nextProvider = activeProviders[idx + 1]
                        val nextSource = sourceForPriority(nextProvider.priority)
                        if (requireFallbackConsent && !consentGrantedForCurrentFallback) {
                            return RouteOutcome.NeedsFallbackConsent(
                                failedProvider = provider,
                                failureMessage = result.message,
                                failureKind = result.kind,
                                nextProvider = nextProvider,
                                nextSource = nextSource
                            )
                        }
                        idx++
                        continue
                    } else if (result.kind == CloudErrorKind.AUTH ||
                        result.kind == CloudErrorKind.QUOTA_OR_RATE ||
                        result.kind == CloudErrorKind.TLS_FAILURE ||
                        result.kind == CloudErrorKind.INSECURE_URL
                    ) {
                        return RouteOutcome.ExplicitFailure(result.message, result.kind)
                    } else {
                        break
                    }
                }
            }
        }

        return if (mode == RoutingMode.AUTO && localEngineEnabled) {
            RouteOutcome.ProposeLocalFallback(
                reason = "Les fournisseurs Cloud sont temporairement inaccessibles.",
                errorDetails = lastErrorMsg
            )
        } else {
            RouteOutcome.ExplicitFailure(
                lastErrorMsg.ifBlank { "Aucun moteur disponible pour répondre." },
                lastErrorKind
            )
        }
    }
}
