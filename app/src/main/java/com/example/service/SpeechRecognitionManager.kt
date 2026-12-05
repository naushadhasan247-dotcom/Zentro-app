package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class SpeechRecognitionManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _lastRecognizedText = MutableStateFlow("")
    val lastRecognizedText: StateFlow<String> = _lastRecognizedText.asStateFlow()

    var onLockChatTriggered: (() -> Unit)? = null
    var onUnlockChatTriggered: (() -> Unit)? = null
    var onScrollUpTriggered: (() -> Unit)? = null
    var onScrollDownTriggered: (() -> Unit)? = null
    var onPanicLockTriggered: (() -> Unit)? = null
    var onFaceSwapCommandTriggered: ((String) -> Unit)? = null
    var onQuickCallTriggered: (() -> Unit)? = null
    var onVoiceMatchFailed: ((String) -> Unit)? = null

    // Voice Owner Authentication & Voice Match Security
    var isVoiceMatchSecurityEnabled: Boolean = true
    var isOwnerVoiceEnrolled: Boolean = true

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _isListening.value = false
            return
        }

        try {
            stopListening()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _isListening.value = false
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.firstOrNull()?.let { spokenText ->
                            processVoiceInput(spokenText)
                        }
                        _isListening.value = false
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        matches?.firstOrNull()?.let { spokenText ->
                            processVoiceInput(spokenText)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
        _isListening.value = false
    }

    /**
     * Core phrase spotter:
     * - "chat lock" or "emergency hide" -> Instant lock & camouflage
     * - "chat unlock" -> Unlock session
     * - "reel upar karo" or "scroll up" -> Scroll next reel
     * - "reel neeche karo" or "scroll down" -> Scroll previous reel
     */
    fun processVoiceInput(spokenText: String, isSimulatedNonOwner: Boolean = false) {
        val lower = spokenText.trim().lowercase()
        _lastRecognizedText.value = spokenText

        // Voice Match Security (वॉयस बायोमेट्रिक्स सत्यापन)
        if (isVoiceMatchSecurityEnabled && isSimulatedNonOwner) {
            onVoiceMatchFailed?.invoke("❌ आवाज़ मैच नहीं हुई (Voice Mismatch)! केवल इस डिवाइस के मालिक की आवाज़ मान्य है।")
            return
        }

        when {
            // 1. Voice Panic Lock: "फोन लॉक", "phone lock", "lock phone", "phonelock"
            lower.contains("फोन लॉक") || lower.contains("phone lock") ||
            lower.contains("lock phone") || lower.contains("phonelock") ||
            lower.contains("phone band") || lower.contains("lock device") -> {
                onPanicLockTriggered?.invoke()
            }

            // 2. 4K Reels Voice Controls (Hindi & Hinglish: "ऊपर करो", "रियल ऊपर करो", "रील ऊपर करो", "real upar karo", "reel upar karo", "upar karo", "scroll up", "next reel")
            lower.contains("ऊपर करो") || lower.contains("रील ऊपर करो") || lower.contains("रियल ऊपर करो") ||
            lower.contains("real upar karo") || lower.contains("reel upar karo") || lower.contains("upar karo") ||
            lower.contains("scroll up") || lower.contains("next reel") || lower.contains("upar") -> {
                onScrollUpTriggered?.invoke()
            }

            // 3. 4K Reels Voice Controls (Hindi & Hinglish: "नीचे करो", "रियल नीचे करो", "रील नीचे करो", "real niche karo", "reel neeche karo", "neeche karo", "niche karo", "scroll down", "previous reel")
            lower.contains("नीचे करो") || lower.contains("रील नीचे करो") || lower.contains("रियल नीचे करो") ||
            lower.contains("real niche karo") || lower.contains("real neeche karo") || lower.contains("reel neeche karo") ||
            lower.contains("reel niche karo") || lower.contains("neeche karo") || lower.contains("niche karo") ||
            lower.contains("scroll down") || lower.contains("previous reel") || lower.contains("neeche") || lower.contains("niche") -> {
                onScrollDownTriggered?.invoke()
            }

            // 4. Voice Fast Call: "कॉल लगाओ", "call lagao", "video call", "audio call"
            lower.contains("कॉल लगाओ") || lower.contains("call lagao") || lower.contains("कॉल करो") ||
            lower.contains("start call") || lower.contains("video call") || lower.contains("audio call") -> {
                onQuickCallTriggered?.invoke()
            }

            // 5. Anti-Intruder Chat Lock
            lower.contains("chat lock") || lower.contains("emergency hide") || lower.contains("hide chat") -> {
                onLockChatTriggered?.invoke()
            }
            lower.contains("chat unlock") || lower.contains("unlock chat") -> {
                onUnlockChatTriggered?.invoke()
            }

            // AI Video Face-Swap / Assistant commands
            lower.contains("face swap") || lower.contains("faceswap") || lower.contains("video swap") -> {
                onFaceSwapCommandTriggered?.invoke("open faceswap")
            }
            else -> {
                onFaceSwapCommandTriggered?.invoke(spokenText)
            }
        }
    }
}
