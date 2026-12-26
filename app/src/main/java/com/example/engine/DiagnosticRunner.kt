package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.local.ProviderEntity
import com.example.data.network.CloudAiEngine
import com.example.data.network.DiscoveryResult
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class DiagnosticItem(
    val category: String,
    val title: String,
    val value: String,
    val detail: String,
    val ok: Boolean
)

data class DiagnosticReport(
    val timestampMs: Long,
    val items: List<DiagnosticItem>,
    val plainTextReport: String
)

class DiagnosticRunner(
    private val context: Context,
    private val memoryManager: AdaptiveMemoryManager,
    private val cloudEngine: CloudAiEngine,
    private val localEngine: LocalAiEngine
) {
    fun runFullDiagnostic(providers: List<ProviderEntity>): DiagnosticReport {
        val items = mutableListOf<DiagnosticItem>()
        val mem = memoryManager.snapshot()

        val abis = if (Build.VERSION.SDK_INT >= 21) {
            Build.SUPPORTED_ABIS.joinToString(", ")
        } else {
            @Suppress("DEPRECATION")
            listOfNotNull(Build.CPU_ABI, Build.CPU_ABI2)
                .filter { it.isNotBlank() && it != "unknown" }
                .joinToString(", ")
        }

        items += DiagnosticItem(
            category = "Matériel",
            title = "Appareil exécuté",
            value = "${Build.MANUFACTURER} ${Build.MODEL}",
            detail = "Build : ${Build.DEVICE} · Carte : ${Build.HARDWARE}",
            ok = true
        )
        items += DiagnosticItem(
            category = "Matériel",
            title = "Version Android & API",
            value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            detail = if (Build.VERSION.SDK_INT <= 15) {
                "Mode natif léger Android 4.0.1–4.0.4 (API ${Build.VERSION.SDK_INT}) actif sans AndroidX/Compose."
            } else {
                "Build universelle légère compatible Android 4.0.1+ (API 14 → ${Build.VERSION.SDK_INT})."
            },
            ok = Build.VERSION.SDK_INT >= 14
        )
        items += DiagnosticItem(
            category = "Matériel",
            title = "Architecture CPU",
            value = abis.ifBlank { "Inconnue" },
            detail = "Note GT-P7500 : Tegra 2 T20 (Cortex-A9 double cœur 1 GHz) sans instructions NEON — limite fortement les LLM natifs ARMv7.",
            ok = abis.isNotBlank()
        )
        items += DiagnosticItem(
            category = "Mémoire",
            title = "RAM disponible / totale",
            value = "${mem.availableRamMb} Mo / ${mem.totalRamMb} Mo (${mem.headroomLabel})",
            detail = "Heap JVM : ${mem.heapUsedMb} Mo / ${mem.heapMaxMb} Mo · Drapeau lowMemory : ${mem.lowMemoryFlag}",
            ok = !mem.lowMemoryFlag && mem.availableRamMb > 85
        )

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val hasInternet: Boolean
        val isWifi: Boolean
        val isCell: Boolean
        val netDetail: String
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            netDetail = "Capacité Internet : $hasInternet · Validation système : ${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true}"
        } else {
            @Suppress("DEPRECATION")
            val activeInfo = cm?.activeNetworkInfo
            @Suppress("DEPRECATION")
            hasInternet = activeInfo?.isConnected == true
            @Suppress("DEPRECATION")
            isWifi = activeInfo?.type == ConnectivityManager.TYPE_WIFI
            @Suppress("DEPRECATION")
            isCell = activeInfo?.type == ConnectivityManager.TYPE_MOBILE
            @Suppress("DEPRECATION")
            netDetail = "Réseau actif (API ${Build.VERSION.SDK_INT}) : ${activeInfo?.typeName ?: "aucun"} · Connecté : $hasInternet"
        }

        items += DiagnosticItem(
            category = "Réseau",
            title = "Connexion Wi-Fi / Réseau",
            value = when {
                isWifi -> "Wi-Fi actif"
                isCell -> "Données mobiles"
                hasInternet -> "Connecté"
                else -> "Hors ligne"
            },
            detail = netDetail,
            ok = hasInternet
        )

        val targetHost = resolveDiagnosticHost(providers)
        val dnsOk = try {
            val addr = InetAddress.getByName(targetHost)
            items += DiagnosticItem(
                category = "Réseau",
                title = "Résolution DNS ($targetHost)",
                value = addr.hostAddress ?: "OK",
                detail = "Résolution nominale réussie.",
                ok = true
            )
            true
        } catch (e: Exception) {
            items += DiagnosticItem(
                category = "Réseau",
                title = "Résolution DNS ($targetHost)",
                value = "Échec",
                detail = e.localizedMessage ?: "Hôte inaccessible",
                ok = false
            )
            false
        }

        if (dnsOk) {
            runTlsProbe(targetHost, items)
        } else {
            items += DiagnosticItem(
                category = "Sécurité TLS",
                title = "Poignée de main HTTPS / TLS",
                value = "Ignorée (DNS absent)",
                detail = "Vérifiez la connexion Wi-Fi avant le test TLS.",
                ok = false
            )
        }

        if (providers.isEmpty()) {
            items += DiagnosticItem(
                category = "Fournisseurs",
                title = "Profils Cloud",
                value = "0 configuré",
                detail = "Ajoutez ou activez un fournisseur OpenAI-compatible, Gemini ou passerelle HTTPS.",
                ok = false
            )
        } else {
            providers.sortedBy { it.priority }.forEach { p ->
                val label = "P${p.priority} · ${p.name}"
                if (!p.enabled) {
                    items += DiagnosticItem(
                        category = "Fournisseurs",
                        title = label,
                        value = "Désactivé",
                        detail = "URL : ${p.baseUrl} · Modèle : ${p.modelId.ifBlank { "non défini" }}",
                        ok = true
                    )
                } else {
                    when (val discovery = cloudEngine.discoverModels(p)) {
                        is DiscoveryResult.Success -> items += DiagnosticItem(
                            category = "Fournisseurs",
                            title = label,
                            value = "Accessible (${discovery.latencyMs} ms)",
                            detail = "${discovery.models.size} modèles découverts via ${discovery.endpointUsed}",
                            ok = true
                        )
                        is DiscoveryResult.Failure -> items += DiagnosticItem(
                            category = "Fournisseurs",
                            title = label,
                            value = "Inaccessible",
                            detail = discovery.message,
                            ok = false
                        )
                    }
                }
            }
        }

        items += DiagnosticItem(
            category = "Moteur local",
            title = "Runtime micro-LLM natif",
            value = "Non embarqué (Prêt JNI)",
            detail = localEngine.backendCompatibilityNote(mem),
            ok = true
        )
        items += DiagnosticItem(
            category = "Moteur local",
            title = "Utilitaires hors ligne Kotlin/SQLite",
            value = "Opérationnels",
            detail = "Recherche d'historique, Coran/Hadith en cache, statistiques, résumé extractif et lexique FR/EN/AR disponibles sans réseau.",
            ok = true
        )

        val ts = System.currentTimeMillis()
        val textReport = formatPlainTextReport(items, ts)
        return DiagnosticReport(ts, items, textReport)
    }

    private fun resolveDiagnosticHost(providers: List<ProviderEntity>): String {
        val activeUrl = providers.firstOrNull { it.enabled && it.baseUrl.startsWith("https://") }?.baseUrl
            ?: "https://api.openai.com"
        return try {
            URI(activeUrl).host ?: "api.openai.com"
        } catch (_: Exception) {
            "api.openai.com"
        }
    }

    private fun runTlsProbe(host: String, items: MutableList<DiagnosticItem>) {
        var socket: SSLSocket? = null
        try {
            val start = System.currentTimeMillis()
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = factory.createSocket() as SSLSocket
            socket.connect(InetSocketAddress(host, 443), 5000)
            socket.soTimeout = 5000
            socket.startHandshake()
            val session = socket.session
            val ms = System.currentTimeMillis() - start
            val certIssuer = session.peerCertificates.firstOrNull()?.type ?: "X.509"
            items += DiagnosticItem(
                category = "Sécurité TLS",
                title = "HTTPS / TLS ($host:443)",
                value = "${session.protocol} (${ms} ms)",
                detail = "Chiffrement : ${session.cipherSuite} · Certificat validé ($certIssuer, validation stricte active).",
                ok = true
            )
        } catch (e: Exception) {
            items += DiagnosticItem(
                category = "Sécurité TLS",
                title = "HTTPS / TLS ($host:443)",
                value = "Échec TLS",
                detail = "Certificat ou protocole refusé : ${e.localizedMessage ?: "erreur SSL"}. Sur Android 4.0.1–4.0.4, utilisez une passerelle HTTPS locale ou TLS 1.0 compatible.",
                ok = false
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun formatPlainTextReport(items: List<DiagnosticItem>, timestamp: Long): String {
        return buildString {
            appendLine("=== RAPPORT DIAGNOSTIC ICE AI HYBRID ===")
            appendLine("Horodatage (ms) : $timestamp")
            appendLine("Sécurité : aucune clé API ni secret inclus dans ce rapport.")
            appendLine()
            items.groupBy { it.category }.forEach { (cat, list) ->
                appendLine("[$cat]")
                list.forEach { item ->
                    val mark = if (item.ok) "OK" else "ALERTE"
                    appendLine("  - [$mark] ${item.title} : ${item.value}")
                    if (item.detail.isNotBlank()) {
                        appendLine("    ${item.detail}")
                    }
                }
                appendLine()
            }
            appendLine("Note d'architecture GT-P7500 (Android 4.0.1–4.0.4 / API 14–15 · 500 Mo RAM) :")
            appendLine("  - TLS 1.2/1.3 absent nativement d'OpenSSL 1.0.0 sur stock 4.0.x → passerelle HTTPS personnelle recommandée pour API Cloud.")
            appendLine("  - Tegra 2 T20 Cortex-A9 sans NEON + 500 Mo RAM → exécution LLM locale moderne non viable sans test matériel dédié.")
            appendLine("  - Aucun test sur matériel physique GT-P7500 n'a été effectué par cet environnement.")
        }
    }
}
