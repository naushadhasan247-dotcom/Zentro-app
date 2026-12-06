package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AlexaMessage(
    val id: String,
    val text: String,
    val isFromAlexa: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val actionSuggested: String? = null
)

/**
 * 100% Offline Local Knowledge & Support Engine
 * Broad string-matching map for instant real-world responses without any external AI API.
 * Enforces rewarded ad clip logic: after every 3 questions, user watches 1 Premium Clip to unlock more.
 */
class AlexaAiManager {

    private val _messages = MutableStateFlow<List<AlexaMessage>>(
        listOf(
            AlexaMessage(
                id = "init_1",
                text = "Hello! I am the Nestroflox Help Desk. Ask me about app features, account settings, or navigation.",
                isFromAlexa = true,
                actionSuggested = null
            )
        )
    )
    val messages: StateFlow<List<AlexaMessage>> = _messages.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    // 3-Question Limit Tracker before watching a Premium Clip
    private val _questionsAskedCount = MutableStateFlow(0)
    val questionsAskedCount: StateFlow<Int> = _questionsAskedCount.asStateFlow()

    private val _isLimitReached = MutableStateFlow(false)
    val isLimitReached: StateFlow<Boolean> = _isLimitReached.asStateFlow()

    fun unlockQuestionsWithAd() {
        _questionsAskedCount.value = 0
        _isLimitReached.value = false
        val unlockedMsg = AlexaMessage(
            id = "alexa_${System.currentTimeMillis()}",
            text = "Premium clip completed. Your next three questions are unlocked.",
            isFromAlexa = true
        )
        _messages.value = _messages.value + unlockedMsg
    }

    /**
     * Parse system navigation automation
     */
    fun evaluateSystemCommand(input: String): String? {
        val lower = input.lowercase()
        return when {
            lower.contains("camera") || lower.contains("story") -> "NAV_CAMERA"
            lower.contains("reel") -> "NAV_REELS"
            lower.contains("chat") && (lower.contains("lock") || lower.contains("hide")) -> "CMD_LOCK_CHAT"
            lower.contains("chat") -> "NAV_CHATS"
            lower.contains("profile") && lower.contains("open") -> "NAV_PROFILE"
            lower.contains("setting") -> "NAV_SETTINGS"
            lower.contains("call") -> "CMD_CALL_VIP"
            else -> null
        }
    }

    suspend fun sendUserPrompt(prompt: String, onNavigate: ((String) -> Unit)? = null) {
        val userMsg = AlexaMessage(
            id = "user_${System.currentTimeMillis()}",
            text = prompt,
            isFromAlexa = false
        )
        _messages.value = _messages.value + userMsg
        _isGenerating.value = true

        val systemNav = evaluateSystemCommand(prompt)
        kotlinx.coroutines.delay(450)

        // If user already reached 3-question limit, require watching a Premium Clip
        if (_isLimitReached.value) {
            val limitMsg = AlexaMessage(
                id = "alexa_${System.currentTimeMillis()}",
                text = "Question limit reached. Watch one Premium Clip to unlock your next three questions.",
                isFromAlexa = true,
                actionSuggested = "WATCH_PREMIUM_CLIP"
            )
            _messages.value = _messages.value + limitMsg
            _isGenerating.value = false
            return
        }

        // Increment question count
        val currentCount = _questionsAskedCount.value + 1
        _questionsAskedCount.value = currentCount

        val lower = prompt.lowercase().trim()

        // 1. COMPLETE OFFLINE STRING-MATCHING MAP (Real-World Answers)
        val matchedAnswer = when {
            lower.contains("assalamualaikum") || lower.contains("assalam") || lower.contains("salam") || lower.contains("salaam") ->
                "Hello! Welcome to Nestroflox. How can I help you use the app?"
            lower.contains("account blocked") || lower.contains("blocked") || lower.contains("banned") || lower.contains("ban") || lower.contains("help") || lower.contains("support") ->
                "For account access issues, review your account status in Settings or contact the app support team."
            lower.contains("4k video") || lower.contains("generate video") || lower.contains("generate") || lower.contains("filter") ->
                "Open Camera Studio to capture or select media, then choose an available editing option."
            systemNav == "NAV_CAMERA" -> {
                onNavigate?.invoke("camera")
                "Opening Camera Studio."
            }
            systemNav == "NAV_REELS" -> {
                onNavigate?.invoke("reels")
                "Opening Reels."
            }
            systemNav == "CMD_LOCK_CHAT" -> {
                onNavigate?.invoke("lock_chat")
                "Opening chat privacy controls."
            }
            systemNav == "NAV_CHATS" -> {
                onNavigate?.invoke("chats")
                "Opening Chats."
            }
            systemNav == "NAV_PROFILE" -> {
                onNavigate?.invoke("profile")
                "Opening your profile."
            }
            systemNav == "NAV_SETTINGS" -> {
                onNavigate?.invoke("settings")
                "Opening Settings."
            }
            systemNav == "CMD_CALL_VIP" -> {
                onNavigate?.invoke("call")
                "Checking call access."
            }
            else -> "I can help you navigate Camera, Reels, Chats, Profile, and Settings. What would you like to open?"
        }

        var finalAnswer = matchedAnswer
        var action = systemNav

        // Check if question limit reached (3 questions reached)
        if (currentCount >= 3) {
            _isLimitReached.value = true
            finalAnswer += "\n\nQuestion limit reached. Watch one Premium Clip to unlock your next three questions."
            action = "WATCH_PREMIUM_CLIP"
        }

        val aiMsg = AlexaMessage(
            id = "alexa_${System.currentTimeMillis()}",
            text = finalAnswer,
            isFromAlexa = true,
            actionSuggested = action
        )
        _messages.value = _messages.value + aiMsg
        _isGenerating.value = false
    }
}
