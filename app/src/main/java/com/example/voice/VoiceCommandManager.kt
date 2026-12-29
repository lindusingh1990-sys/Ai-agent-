package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.data.local.AppLanguage
import java.util.Locale

sealed interface VoiceAction {
    data class Navigate(val destination: String) : VoiceAction
    data class Search(val query: String) : VoiceAction
    data object OpenCreateAgent : VoiceAction
    data class DraftEmail(val instruction: String) : VoiceAction
    data object SyncTelegram : VoiceAction
    data class SetDarkMode(val dark: Boolean) : VoiceAction
    data class SetLanguage(val language: AppLanguage) : VoiceAction
    data class RunTask(val prompt: String) : VoiceAction
}

object VoiceCommandParser {
    fun parse(rawSpoken: String): VoiceAction {
        val text = rawSpoken.trim()
        val lower = text.lowercase()
        return when {
            lower.contains("open dashboard") || lower.contains("go home") || lower.contains("show dashboard") ->
                VoiceAction.Navigate("dashboard")
            lower.contains("open agent") || lower.contains("show agent") ->
                VoiceAction.Navigate("agents")
            lower.contains("open email") || lower.contains("show email") || lower.contains("mail vault") ->
                VoiceAction.Navigate("emails")
            lower.contains("open telegram") || lower.contains("open whatsapp") || lower.contains("open bridge") || lower.contains("messaging") ->
                VoiceAction.Navigate("bridge")
            lower.contains("open settings") || lower.contains("show settings") ->
                VoiceAction.Navigate("settings")
            lower.contains("create agent") || lower.contains("new agent") ->
                VoiceAction.OpenCreateAgent
            lower.contains("sync telegram") || lower.contains("check telegram") || lower.contains("pull telegram") ->
                VoiceAction.SyncTelegram
            lower.startsWith("search ") || lower.startsWith("find ") ->
                VoiceAction.Search(text.substringAfter(" ").trim())
            lower.startsWith("draft email ") || lower.startsWith("write email ") ->
                VoiceAction.DraftEmail(text.substringAfter("email ").trim())
            lower.contains("dark mode") ->
                VoiceAction.SetDarkMode(true)
            lower.contains("light mode") ->
                VoiceAction.SetDarkMode(false)
            lower.contains("switch to hindi") || lower.contains("hindi language") ->
                VoiceAction.SetLanguage(AppLanguage.HINDI)
            lower.contains("switch to spanish") || lower.contains("spanish language") ->
                VoiceAction.SetLanguage(AppLanguage.SPANISH)
            lower.contains("switch to english") || lower.contains("english language") ->
                VoiceAction.SetLanguage(AppLanguage.ENGLISH)
            else -> VoiceAction.RunTask(text)
        }
    }
}

class AmkhVoiceController(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }

    fun isSpeechAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        language: AppLanguage,
        onPartial: (String) -> Unit,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isSpeechAvailable()) {
            onError("Speech recognition isn't available on this device.")
            return
        }
        stopListening()
        val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    else -> "Voice input error ($error)."
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) onResult(text)
                else onError("No speech recognized.")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) onPartial(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val localeTag = when (language) {
            AppLanguage.ENGLISH -> "en-US"
            AppLanguage.HINDI -> "hi-IN"
            AppLanguage.SPANISH -> "es-ES"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.startListening(intent)
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    fun speak(text: String, language: AppLanguage) {
        if (!ttsReady) return
        val locale = when (language) {
            AppLanguage.ENGLISH -> Locale.US
            AppLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
            AppLanguage.SPANISH -> Locale.forLanguageTag("es-ES")
        }
        tts?.language = locale
        tts?.speak(text.take(600), TextToSpeech.QUEUE_FLUSH, null, "amkh_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopListening()
        stopSpeaking()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
