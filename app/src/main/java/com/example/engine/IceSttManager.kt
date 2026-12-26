package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

data class SttState(
    val isListening: Boolean = false,
    val isAvailable: Boolean = true,
    val partialText: String = "",
    val rmsLevel: Float = 0f,
    val language: VoiceLang = VoiceLang.FR,
    val errorMessage: String? = null
)

/**
 * Lightweight on-device Speech-to-Text manager backed by Android SpeechRecognizer (API 8+).
 */
class IceSttManager(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private var resultCallback: ((String) -> Unit)? = null

    val state = IceState(
        SttState(isAvailable = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false))
    )

    fun setLanguage(lang: VoiceLang) {
        val effective = if (lang == VoiceLang.AUTO) VoiceLang.FR else lang
        state.update { it.copy(language = effective) }
    }

    fun startListening(languageOverride: VoiceLang? = null, onFinalResult: (String) -> Unit) {
        resultCallback = onFinalResult
        IceExecutor.runMain {
            if (!runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
                state.update {
                    it.copy(
                        isAvailable = false,
                        isListening = false,
                        errorMessage = "Reconnaissance vocale (STT) absente sur cet appareil."
                    )
                }
                return@runMain
            }
            try {
                if (recognizer == null) {
                    recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                        setRecognitionListener(listener)
                    }
                }
                val lang = when (val target = languageOverride ?: state.value.language) {
                    VoiceLang.AUTO -> "fr-FR"
                    else -> target.tag
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                state.update {
                    it.copy(isListening = true, partialText = "", rmsLevel = 0f, errorMessage = null)
                }
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        isListening = false,
                        errorMessage = "Impossible de démarrer le micro : ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun stopListening() {
        IceExecutor.runMain {
            runCatching { recognizer?.stopListening() }
            state.update { it.copy(isListening = false, rmsLevel = 0f) }
        }
    }

    fun clearError() {
        state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        IceExecutor.runMain {
            runCatching {
                recognizer?.cancel()
                recognizer?.destroy()
            }
            recognizer = null
            resultCallback = null
            state.update { it.copy(isListening = false, rmsLevel = 0f, partialText = "") }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            state.update { it.copy(isListening = true, errorMessage = null) }
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            state.update { it.copy(rmsLevel = norm) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            state.update { it.copy(isListening = false, rmsLevel = 0f) }
        }

        override fun onError(error: Int) {
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Erreur d'enregistrement audio."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission micro requise pour dicter."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Réseau requis ou indisponible pour la dictée vocale."
                SpeechRecognizer.ERROR_NO_MATCH -> "Aucune parole reconnue. Essayez de parler plus près du micro."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Micro occupé, réessayez dans un instant."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Silence détecté, dictée arrêtée."
                SpeechRecognizer.ERROR_CLIENT -> null
                else -> "Erreur dictée vocale (code $error)."
            }
            state.update { it.copy(isListening = false, rmsLevel = 0f, errorMessage = msg) }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            state.update { it.copy(isListening = false, rmsLevel = 0f, partialText = "") }
            if (text.isNotEmpty()) {
                resultCallback?.invoke(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                state.update { it.copy(partialText = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
