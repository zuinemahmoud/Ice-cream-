package com.example.engine

import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import java.util.Locale

data class MicroLlmSpec(
    val id: String,
    val name: String,
    val category: String,
    val paramsMillions: Int,
    val quantization: String,
    val diskSizeMb: Int,
    val estimatedRamMb: Int,
    val tegra2Verdict: String,
    val tegra2Compatible: Boolean,
    val modernArmVerdict: String
)

/**
 * Extensible contract for future native C++/JNI (llama.cpp / GGML / ARMv7) integration.
 */
interface NativeInferenceBackend {
    val backendName: String
    val isCompiledInThisApk: Boolean
    fun checkHardwareCompatibility(snapshot: MemorySnapshot): String
}

class PlaceholderNativeBackend : NativeInferenceBackend {
    override val backendName: String = "JNI / C++ (Non compilé)"
    override val isCompiledInThisApk: Boolean = false
    override fun checkHardwareCompatibility(snapshot: MemorySnapshot): String {
        return "Architecture prête pour un futur runtime natif C++/GGUF. " +
            "Aucun binaire natif non vérifié n'est embarqué afin de préserver la stabilité et la taille de l'APK " +
            "(RAM libre détectée : ${snapshot.availableRamMb} Mo)."
    }
}

class LocalAiEngine(
    private val nativeBackend: NativeInferenceBackend = PlaceholderNativeBackend()
) {
    val runtimeStatus: String
        get() = if (nativeBackend.isCompiledInThisApk) {
            "Runtime natif actif : ${nativeBackend.backendName}"
        } else {
            "Utilitaires hors ligne actifs · Runtime micro-LLM natif en attente de compilation NDK"
        }

    fun backendCompatibilityNote(snapshot: MemorySnapshot): String =
        nativeBackend.checkHardwareCompatibility(snapshot)

    /**
     * Realistic engineering evaluation of tiny/micro LLMs for 500 MB RAM tablets
     * (GT-P7500 Tegra 2 T20, Dual Cortex-A9 1 GHz WITHOUT NEON, ~100-180 MB usable app RAM)
     * vs modern Android devices. Never claims compatibility without real testing!
     */
    val microLlmCatalog: List<MicroLlmSpec> = listOf(
        MicroLlmSpec(
            id = "tiny-15m-q4",
            name = "Micro-LLM 15M–20M",
            category = "Ultra-Tiny (< 30M)",
            paramsMillions = 18,
            quantization = "INT4 (Q4_0)",
            diskSizeMb = 14,
            estimatedRamMb = 42,
            tegra2Verdict = "Seul profil théorique envisageable (~42 Mo RAM), mais non validé sans compilation NDK dédiée sans NEON (qualité conversationnelle très limitée).",
            tegra2Compatible = false,
            modernArmVerdict = "Exécutable via C++/GGML (~40 Mo RAM)"
        ),
        MicroLlmSpec(
            id = "tiny-stories-33m-q8",
            name = "TinyStories-33M",
            category = "Tiny (30M–60M)",
            paramsMillions = 33,
            quantization = "INT8 (Q8_0)",
            diskSizeMb = 36,
            estimatedRamMb = 95,
            tegra2Verdict = "Risqué sur 500 Mo de RAM totale (~95 Mo requis + tampon Android ≈ marge critique/LMK) et sans NEON sur Tegra 2.",
            tegra2Compatible = false,
            modernArmVerdict = "Exécutable via C++/GGML (vitesse élevée)"
        ),
        MicroLlmSpec(
            id = "smol-lm-135m-q4",
            name = "SmolLM / Mini 135M",
            category = "Micro (100M–150M)",
            paramsMillions = 135,
            quantization = "INT4 (Q4_0)",
            diskSizeMb = 88,
            estimatedRamMb = 210,
            tegra2Verdict = "Incompatible sur 500 Mo RAM : dépasse la RAM libre après OS Android (OOM / kill processus garanti).",
            tegra2Compatible = false,
            modernArmVerdict = "Faisable sur ≥ 2 Go RAM (64-bit recommandé)"
        ),
        MicroLlmSpec(
            id = "qwen-tiny-250m-q4",
            name = "Micro-LLM 250M–300M",
            category = "Compact (250M–300M)",
            paramsMillions = 270,
            quantization = "INT4 / INT8",
            diskSizeMb = 175,
            estimatedRamMb = 380,
            tegra2Verdict = "Incompatible sur 500 Mo RAM totale (380 Mo nécessaires avec KV-cache).",
            tegra2Compatible = false,
            modernArmVerdict = "Bonne qualité sur appareils ≥ 3 Go RAM"
        ),
        MicroLlmSpec(
            id = "ice-local-utilities",
            name = "ICE Offline Utilities",
            category = "Moteur local déterministe",
            paramsMillions = 0,
            quantization = "Kotlin/SQLite",
            diskSizeMb = 1,
            estimatedRamMb = 4,
            tegra2Verdict = "Compatible et actif (~4 Mo RAM) : recherche d'historique, statistiques, résumé extractif, lexique FR/EN/AR hors ligne.",
            tegra2Compatible = true,
            modernArmVerdict = "Actif instantanément (< 10 ms)"
        )
    )

    private data class PhraseEntry(val fr: String, val en: String, val ar: String)

    private val offlinePhrasebook = listOf(
        PhraseEntry("bonjour", "hello", "مرحبا"),
        PhraseEntry("merci", "thank you", "شكرا"),
        PhraseEntry("oui", "yes", "نعم"),
        PhraseEntry("non", "no", "لا"),
        PhraseEntry("s'il vous plaît", "please", "من فضلك"),
        PhraseEntry("au revoir", "goodbye", "إلى اللقاء"),
        PhraseEntry("comment allez-vous", "how are you", "كيف حالك"),
        PhraseEntry("aide", "help", "مساعدة"),
        PhraseEntry("connexion", "connection", "اتصال"),
        PhraseEntry("hors ligne", "offline", "غير متصل"),
        PhraseEntry("erreur", "error", "خطأ"),
        PhraseEntry("paramètres", "settings", "الإعدادات"),
        PhraseEntry("mémoire", "memory", "الذاكرة"),
        PhraseEntry("sauvegarder", "save", "حفظ"),
        PhraseEntry("résumé", "summary", "ملخص"),
        PhraseEntry("traduire", "translate", "ترجمة"),
        PhraseEntry("fournisseur", "provider", "مزود"),
        PhraseEntry("modèle", "model", "نموذج"),
        PhraseEntry("batterie", "battery", "بطارية"),
        PhraseEntry("wi-fi", "wi-fi", "واي فاي")
    )

    fun detectLanguageHeuristic(text: String): String {
        val sample = text.trim()
        if (sample.isEmpty()) return "Indéterminée"
        val arabicChars = sample.count { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }
        if (arabicChars > sample.length * 0.15) return "Arabe (AR)"

        val lower = sample.lowercase(Locale.ROOT)
        val frHints = listOf(" le ", " la ", " les ", " de ", " des ", " est ", " avec ", " pour ", " dans ", "é", "è", "ê", "ç", "à")
        val enHints = listOf(" the ", " is ", " are ", " with ", " for ", " and ", " this ", " that ", " from ", " have ")

        val padded = " $lower "
        val frScore = frHints.count { padded.contains(it) }
        val enScore = enHints.count { padded.contains(it) }
        return when {
            frScore > enScore -> "Français (FR)"
            enScore > frScore -> "Anglais (EN)"
            else -> "Français / Anglais (heuristique)"
        }
    }

    fun analyzeTextStats(text: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "Aucun texte à analyser."
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        val sentences = clean.split(Regex("[.!?؟]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val approxTokens = (clean.length / 4.0).toInt().coerceAtLeast(1)
        val readSeconds = ((words.size / 200.0) * 60).toInt().coerceAtLeast(1)

        val stopWords = setOf(
            "les", "des", "une", "est", "dans", "pour", "avec", "sur", "plus", "par",
            "que", "qui", "the", "and", "for", "with", "that", "this", "are", "from"
        )
        val topKeywords = words
            .map { it.lowercase(Locale.ROOT).trim { c -> !c.isLetterOrDigit() } }
            .filter { it.length >= 4 && it !in stopWords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .joinToString(", ") { "${it.key} (${it.value})" }
            .ifBlank { "—" }

        return buildString {
            appendLine("Langue détectée : ${detectLanguageHeuristic(clean)}")
            appendLine("Mots : ${words.size}  |  Caractères : ${clean.length}")
            appendLine("Phrases : ${sentences.size}  |  Tokens estimés : ~$approxTokens")
            appendLine("Temps de lecture : ~$readSeconds s")
            append("Mots-clés fréquents : $topKeywords")
        }
    }

    fun extractiveSummary(text: String, maxSentences: Int = 3): String {
        val sentences = text.trim()
            .split(Regex("(?<=[.!?؟])\\s+"))
            .map { it.trim() }
            .filter { it.length > 10 }
        if (sentences.isEmpty()) return text.trim()
        if (sentences.size <= maxSentences) return sentences.joinToString(" ")

        val freq = text.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 4 }
            .groupingBy { it }
            .eachCount()

        return sentences
            .mapIndexed { idx, s ->
                val score = s.lowercase(Locale.ROOT)
                    .split(Regex("[^\\p{L}\\p{N}]+"))
                    .filter { it.length >= 4 }
                    .sumOf { freq[it] ?: 0 } + (if (idx == 0) 2 else 0)
                Triple(idx, s, score)
            }
            .sortedByDescending { it.third }
            .take(maxSentences)
            .sortedBy { it.first }
            .joinToString("\n• ", prefix = "• ") { it.second }
    }

    fun offlineTranslateLookup(text: String, targetLang: String): String {
        val q = text.trim().lowercase(Locale.ROOT)
        val match = offlinePhrasebook.firstOrNull { entry ->
            q == entry.fr || q == entry.en || q == entry.ar ||
                q.contains(entry.fr) || q.contains(entry.en)
        }
        return if (match != null) {
            val result = when {
                targetLang.contains("Arabe", true) || targetLang.equals("AR", true) -> match.ar
                targetLang.contains("Anglais", true) || targetLang.equals("EN", true) -> match.en
                else -> match.fr
            }
            "Lexique hors ligne :\n• FR : ${match.fr}\n• EN : ${match.en}\n• AR : ${match.ar}\n\nCible ($targetLang) : $result"
        } else {
            "Aucune entrée exacte trouvée dans le mini-lexique hors ligne (${offlinePhrasebook.size} expressions essentielles).\n" +
                "Activez un fournisseur Cloud (OpenAI / Gemini / Passerelle HTTPS) pour la traduction complète."
        }
    }

    fun answerOfflinePrompt(
        prompt: String,
        matchingMessages: List<MessageEntity>,
        recentConversations: List<ConversationEntity>,
        memory: MemorySnapshot
    ): String {
        val clean = prompt.trim()
        val lower = clean.lowercase(Locale.ROOT)

        return when {
            lower.contains("ram") || lower.contains("mémoire") || lower.contains("memoire") -> {
                "Diagnostic mémoire locale :\n" +
                    "• RAM disponible : ${memory.availableRamMb} Mo / ${memory.totalRamMb} Mo\n" +
                    "• Marge système : ${memory.headroomLabel}\n" +
                    "• Heap JVM : ${memory.heapUsedMb} Mo / ${memory.heapMaxMb} Mo\n" +
                    "• Moteur natif LLM : non chargé (0 Mo consommés)."
            }
            lower.startsWith("résume") || lower.startsWith("resume") || lower.contains("résumé") -> {
                val payload = clean.substringAfter(":", clean).trim()
                "Résumé extractif hors ligne :\n${extractiveSummary(payload)}"
            }
            lower.startsWith("traduis") || lower.startsWith("traduire") -> {
                val payload = clean.substringAfter(":", clean)
                    .removePrefix("traduis").removePrefix("traduire").trim()
                offlineTranslateLookup(payload, "Anglais")
            }
            lower.startsWith("analyse") || lower.startsWith("stats") -> {
                val payload = clean.substringAfter(":", clean).trim()
                analyzeTextStats(payload)
            }
            matchingMessages.isNotEmpty() -> {
                buildString {
                    appendLine("Résultats locaux trouvés dans votre historique hors ligne :")
                    matchingMessages.take(4).forEach { msg ->
                        appendLine("• [${msg.role}] ${msg.content.replace("\n", " ").take(120)}")
                    }
                    append("\nAstuce : aucun micro-LLM natif n'est compilé dans cet APK. Configurez un fournisseur Cloud dans l'onglet Fournisseurs pour des réponses IA génératives.")
                }
            }
            else -> {
                buildString {
                    appendLine("Mode hors ligne ICE AI (moteur local déterministe)")
                    appendLine("Aucun modèle génératif natif (llama.cpp/GGUF) n'est embarqué dans cette build ; vos ${recentConversations.size} conversations enregistrées restent consultables hors ligne.")
                    appendLine()
                    appendLine("Commandes locales disponibles sans réseau :")
                    appendLine("• « mémoire » → État RAM et Heap en temps réel")
                    appendLine("• « résumé : <votre texte> » → Résumé extractif local")
                    appendLine("• « analyse : <votre texte> » → Langue, mots, tokens, mots-clés")
                    appendLine("• « traduis : bonjour » → Mini-lexique FR / EN / AR")
                    append("Ou tapez un mot-clé présent dans vos conversations enregistrées.")
                }
            }
        }
    }
}
