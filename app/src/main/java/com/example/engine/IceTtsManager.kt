package com.example.engine

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.HashMap
import java.util.Locale

enum class VoiceLang(val label: String, val tag: String) {
    AUTO("Auto", "auto"),
    FR("FR", "fr-FR"),
    AR("AR", "ar-SA"),
    EN("EN", "en-US")
}

data class TtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeId: String? = null,
    val language: VoiceLang = VoiceLang.AUTO,
    val rate: Float = 1.0f,
    val errorMessage: String? = null
)

/**
 * Lightweight on-device Text-to-Speech manager (API 14+) supporting Arabic, French, and English.
 */
class IceTtsManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    val state = IceState(TtsState())
    private var pendingSpeak: Triple<String, String, VoiceLang?>? = null

    private fun ensureInitialized() {
        if (tts != null) return
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    attachUtteranceListener()
                    state.update { it.copy(isReady = true, errorMessage = null) }
                    pendingSpeak?.let { (text, id, langOverride) ->
                        pendingSpeak = null
                        speak(text, id, langOverride)
                    }
                } else {
                    state.update {
                        it.copy(
                            isReady = false,
                            errorMessage = "Moteur TTS non disponible sur cet appareil."
                        )
                    }
                }
            }
        } catch (e: Exception) {
            state.update {
                it.copy(isReady = false, errorMessage = e.localizedMessage ?: "Erreur TTS")
            }
        }
    }

    private fun attachUtteranceListener() {
        val engine = tts ?: return
        if (Build.VERSION.SDK_INT >= 15) {
            Api15TtsListenerCompat.attach(engine, state)
        } else {
            @Suppress("DEPRECATION")
            engine.setOnUtteranceCompletedListener { utteranceId ->
                if (utteranceId?.endsWith("_end") == true || utteranceId == state.value.activeId) {
                    state.update { it.copy(isSpeaking = false, activeId = null) }
                }
            }
        }
    }

    fun setLanguage(lang: VoiceLang) {
        state.update { it.copy(language = lang) }
    }

    fun setRate(rate: Float) {
        val safe = rate.coerceIn(0.6f, 2.0f)
        state.update { it.copy(rate = safe) }
        runCatching { tts?.setSpeechRate(safe) }
    }

    fun speak(rawText: String, id: String, languageOverride: VoiceLang? = null) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        if (state.value.isSpeaking && state.value.activeId == id) {
            stop()
            return
        }

        if (tts == null || !state.value.isReady) {
            pendingSpeak = Triple(text, id, languageOverride)
            ensureInitialized()
            return
        }

        val engine = tts ?: return
        val chosen = resolveLocale(text, languageOverride ?: state.value.language)
        runCatching {
            val res = engine.setLanguage(chosen)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                @Suppress("DEPRECATION")
                engine.language = Locale.getDefault()
            }
            engine.setSpeechRate(state.value.rate)
            engine.stop()

            val chunks = chunkTextForTts(text, maxChunkLen = 3000)
            state.update { it.copy(isSpeaking = true, activeId = id, errorMessage = null) }
            chunks.forEachIndexed { idx, chunk ->
                val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val uttId = if (idx == chunks.lastIndex) "${id}_end" else "${id}_$idx"
                if (Build.VERSION.SDK_INT >= 21) {
                    engine.speak(chunk, queueMode, null, uttId)
                } else {
                    val params = HashMap<String, String>()
                    params[TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID] = uttId
                    @Suppress("DEPRECATION")
                    engine.speak(chunk, queueMode, params)
                }
            }
        }.onFailure { err ->
            state.update {
                it.copy(isSpeaking = false, activeId = null, errorMessage = err.localizedMessage)
            }
        }
    }

    fun stop() {
        pendingSpeak = null
        runCatching { tts?.stop() }
        state.update { it.copy(isSpeaking = false, activeId = null) }
    }

    fun clearError() {
        state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        pendingSpeak = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        state.update { it.copy(isReady = false, isSpeaking = false, activeId = null) }
    }

    companion object {
        fun containsArabicScript(text: String): Boolean {
            return text.any { ch ->
                val code = ch.code
                code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0x08A0..0x08FF
            }
        }

        @Suppress("DEPRECATION")
        fun resolveLocale(text: String, preferred: VoiceLang): Locale {
            return when (preferred) {
                VoiceLang.FR -> Locale.FRENCH
                VoiceLang.AR -> Locale("ar")
                VoiceLang.EN -> Locale.ENGLISH
                VoiceLang.AUTO -> if (containsArabicScript(text)) Locale("ar") else Locale.FRENCH
            }
        }

        fun chunkTextForTts(text: String, maxChunkLen: Int = 3000): List<String> {
            val clean = text.trim()
            if (clean.length <= maxChunkLen) return listOf(clean)
            val result = mutableListOf<String>()
            var start = 0
            while (start < clean.length) {
                val end = (start + maxChunkLen).coerceAtMost(clean.length)
                if (end == clean.length) {
                    result.add(clean.substring(start).trim())
                    break
                }
                val slice = clean.substring(start, end)
                val splitAt = listOf('.', '!', '?', '\n', '؛', '؟')
                    .map { slice.lastIndexOf(it) }
                    .maxOrNull()
                    ?.takeIf { it > maxChunkLen / 3 }
                    ?: slice.lastIndexOf(' ').takeIf { it > 0 }
                    ?: slice.length
                val actualEnd = (start + splitAt + 1).coerceAtMost(clean.length)
                result.add(clean.substring(start, actualEnd).trim())
                start = actualEnd
            }
            return result.filter { it.isNotEmpty() }
        }
    }
}

private object Api15TtsListenerCompat {
    fun attach(engine: TextToSpeech, state: IceState<TtsState>) {
        if (Build.VERSION.SDK_INT >= 15) {
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    state.update { it.copy(isSpeaking = true, errorMessage = null) }
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId?.endsWith("_end") == true || utteranceId == state.value.activeId) {
                        state.update { it.copy(isSpeaking = false, activeId = null) }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    state.update {
                        it.copy(
                            isSpeaking = false,
                            activeId = null,
                            errorMessage = "Erreur de lecture vocale sur cet appareil."
                        )
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    state.update {
                        it.copy(
                            isSpeaking = false,
                            activeId = null,
                            errorMessage = "Synthèse vocale indisponible (code $errorCode)."
                        )
                    }
                }
            })
        }
    }
}
