package com.tevish.output

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Offline Text-to-Speech Engine for TEVISH (Phase 1).
 *
 * Implements:
 *   - Multilingual offline speech (English, Kannada, Hindi)
 *   - Priority tiers: IMMEDIATE, HIGH, NORMAL, LOW
 *   - Immediate interruption (QUEUE_FLUSH) for critical hazards
 *   - Bounded queue to prevent speech backlog
 *   - Repetition cooldown
 *   - Robust initialization and failure handling without crashes
 */
class TtsEngine(private val context: Context) {

    companion object {
        private const val TAG = "TtsEngine"
        private const val REPEAT_COOLDOWN_MS = 2500L
    }

    enum class TtsState {
        INITIALIZING,
        READY,
        UNAVAILABLE,
        ERROR
    }

    enum class TtsPriority {
        IMMEDIATE, // Must interrupt all ongoing speech immediately
        HIGH,      // Urgent obstacles, vehicle approach
        NORMAL,    // Standard spatial obstacle announcements
        LOW        // Ambient status updates, path clear
    }

    private var tts: TextToSpeech? = null
    private val utteranceCounter = AtomicInteger(0)

    private val _state = MutableStateFlow(TtsState.INITIALIZING)
    val state: StateFlow<TtsState> = _state.asStateFlow()

    private var currentLocale: Locale = Locale.US
    private var isCurrentlySpeaking = false
    private var lastSpokenText: String = ""
    private var lastSpokenTime: Long = 0L
    private var currentPriority: TtsPriority = TtsPriority.LOW

    init {
        initialize()
    }

    private fun initialize() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(currentLocale)

                    if (result == TextToSpeech.LANG_MISSING_DATA ||
                        result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "Language data missing or not supported for: $currentLocale")
                        // Fall back to English
                        val fallbackResult = tts?.setLanguage(Locale.US)
                        if (fallbackResult == TextToSpeech.LANG_MISSING_DATA || fallbackResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            _state.value = TtsState.UNAVAILABLE
                            return@TextToSpeech
                        } else {
                            currentLocale = Locale.US
                        }
                    }

                    // Select highest quality natural voice available offline
                    selectNaturalVoice(currentLocale)

                    // Warm, clear cadence
                    tts?.setSpeechRate(0.96f)
                    tts?.setPitch(1.02f)

                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            isCurrentlySpeaking = true
                            Log.d(TAG, "TTS started: $utteranceId")
                        }

                        override fun onDone(utteranceId: String?) {
                            isCurrentlySpeaking = false
                            currentPriority = TtsPriority.LOW
                            Log.d(TAG, "TTS done: $utteranceId")
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            isCurrentlySpeaking = false
                            currentPriority = TtsPriority.LOW
                            Log.e(TAG, "TTS error: $utteranceId")
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            isCurrentlySpeaking = false
                            currentPriority = TtsPriority.LOW
                            Log.e(TAG, "TTS error: $utteranceId, code=$errorCode")
                        }
                    })

                    _state.value = TtsState.READY
                    Log.i(TAG, "TTS initialized successfully, locale=$currentLocale")

                } else {
                    Log.e(TAG, "TTS initialization failed with status: $status")
                    _state.value = TtsState.ERROR
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Fatal TTS initialization error: ${t.message}", t)
            _state.value = TtsState.UNAVAILABLE
        }
    }

    /**
     * Check if TTS engine is ready to synthesize speech.
     */
    fun isTtsReady(): Boolean = _state.value == TtsState.READY && tts != null

    /**
     * Speak text with priority management.
     *
     * @param text The phrase to speak
     * @param priority Speech priority tier
     */
    @Synchronized
    fun speak(text: String, priority: TtsPriority = TtsPriority.NORMAL) {
        if (!isTtsReady()) {
            Log.w(TAG, "TTS unavailable (state=${_state.value}), dropping: \"$text\"")
            return
        }

        val now = System.currentTimeMillis()

        // Repetition suppression (except for IMMEDIATE alerts)
        if (priority != TtsPriority.IMMEDIATE && text == lastSpokenText && (now - lastSpokenTime) < REPEAT_COOLDOWN_MS) {
            Log.v(TAG, "Suppressing duplicate speech within cooldown: \"$text\"")
            return
        }

        val utteranceId = "tevish_${utteranceCounter.incrementAndGet()}"

        when (priority) {
            TtsPriority.IMMEDIATE -> {
                // Instantly interrupt anything currently playing
                currentPriority = TtsPriority.IMMEDIATE
                tts?.stop()
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                lastSpokenText = text
                lastSpokenTime = now
                Log.d(TAG, "Spoken [IMMEDIATE flush]: \"$text\"")
            }

            TtsPriority.HIGH -> {
                // If currently speaking a lower priority message, flush it
                if (currentPriority <= TtsPriority.NORMAL) {
                    currentPriority = TtsPriority.HIGH
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                } else {
                    // Queue behind ongoing immediate message
                    tts?.speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
                }
                lastSpokenText = text
                lastSpokenTime = now
                Log.d(TAG, "Spoken [HIGH]: \"$text\"")
            }

            TtsPriority.NORMAL -> {
                if (isCurrentlySpeaking && currentPriority >= TtsPriority.HIGH) {
                    // Don't interrupt higher priority warnings
                    return
                }
                currentPriority = TtsPriority.NORMAL
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                lastSpokenText = text
                lastSpokenTime = now
                Log.d(TAG, "Spoken [NORMAL]: \"$text\"")
            }

            TtsPriority.LOW -> {
                if (isCurrentlySpeaking) {
                    // Discard low priority messages if busy
                    return
                }
                currentPriority = TtsPriority.LOW
                tts?.speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
                lastSpokenText = text
                lastSpokenTime = now
                Log.d(TAG, "Spoken [LOW]: \"$text\"")
            }
        }
    }

    /**
     * Stop all speech immediately.
     */
    fun stop() {
        try {
            tts?.stop()
            isCurrentlySpeaking = false
            currentPriority = TtsPriority.LOW
        } catch (t: Throwable) {
            Log.w(TAG, "Error stopping TTS: ${t.message}")
        }
    }

    /**
     * Switch language cleanly (supports English, Kannada, Hindi).
     */
    fun setLanguage(locale: Locale): Boolean {
        if (tts == null) return false
        return try {
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_AVAILABLE || result == TextToSpeech.LANG_COUNTRY_AVAILABLE) {
                currentLocale = locale
                selectNaturalVoice(locale)
                Log.i(TAG, "TTS language set to: $locale")
                true
            } else {
                Log.w(TAG, "TTS language not available: $locale (code: $result)")
                false
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error changing language: ${t.message}")
            false
        }
    }

    private fun selectNaturalVoice(locale: Locale) {
        try {
            val voices = tts?.voices
            if (!voices.isNullOrEmpty()) {
                val matching = voices.filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
                val bestVoice = matching.maxByOrNull { voice ->
                    var score = 0
                    if (voice.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 20
                    if (voice.name.contains("natural", ignoreCase = true) ||
                        voice.name.contains("neural", ignoreCase = true)) score += 15
                    if (voice.name.contains("en-us-x-", ignoreCase = true)) score += 10
                    score
                }
                if (bestVoice != null) {
                    tts?.voice = bestVoice
                    Log.i(TAG, "Applied natural voice: ${bestVoice.name}")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not set custom voice: ${e.message}")
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (t: Throwable) {
            Log.w(TAG, "Error shutting down TTS: ${t.message}")
        } finally {
            tts = null
            _state.value = TtsState.UNAVAILABLE
        }
        Log.i(TAG, "TTS shut down")
    }
}
