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
                text = "नमस्ते! मैं Zentro AI Studio का लोकल नॉलेज & हेल्प डेस्क इंजन हूँ। आप मुझसे Zentro, 4K रेंडरिंग, अकाउंट स्टेटस या सिस्टम नेविगेशन के बारे में कोई भी सवाल पूछ सकते हैं।",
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
            text = "✨ प्रीमियम क्लिप देखी गई! आपके अगले 3 सवाल अनलॉक हो चुके हैं (+100 Render Coins जोड़े गए)। आप Zentro Help Desk से कोई भी सवाल पूछ सकते हैं।",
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
                text = "🔒 सवाल पूछने की सीमा (Question Limit Reached):\n\nआपने 3 मुफ्त प्रश्न पूरे कर लिए हैं। अगले 3 सवाल अनलॉक करने के लिए कृपया 1 'Premium Clip' देखें।\n\n(नीचे 'Watch Premium Clip' बटन पर टैप करें)",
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
            // Case 1: "assalamualaikum" / "अस्सलाम वालेकुम"
            lower.contains("assalamualaikum") || lower.contains("assalam") ||
            lower.contains("अस्सलाम वालेकुम") || lower.contains("अस्सलाम") ||
            lower.contains("salam") || lower.contains("salaam") -> {
                "वालेकुम अस्सलाम! Zentro AI Studio में आपका स्वागत है। बताइए आज मैं आपकी क्या सेवा करूँ?"
            }

            // Case 2: "duniya ka malik" / "kaynat ka malik" / "owner of universe"
            lower.contains("duniya ka malik") || lower.contains("kaynat ka malik") ||
            lower.contains("kainat ka malik") || lower.contains("owner of universe") ||
            lower.contains("owner of world") || lower.contains("दुनिया का मालिक") ||
            lower.contains("कायनात का मालिक") || lower.contains("ब्रह्मांड का मालिक") -> {
                "इस पूरी दुनिया, ब्रह्मांड और कायनात का एकमात्र मालिक और रचयिता अल्लाह (Allah / God) है।"
            }

            // Case 3: "owner" / "founder" / "admin" / "malik" / "naushad" / "birth"
            lower.contains("owner") || lower.contains("founder") || lower.contains("admin") ||
            lower.contains("malik") || lower.contains("मालिक") || lower.contains("naushad") ||
            lower.contains("नौशाद") || lower.contains("birth") || lower.contains("जन्म") -> {
                "Zentro का एकमात्र Founder, Global Administrator और मालिक MD Naushad Alam हैं। उनका जन्म 2005 में हुआ था। वह मूल रूप से झारखंड के रहने वाले हैं, लेकिन वर्तमान में वह मुंबई (Mumbai) में रह रहे हैं और यहीं से Zentro 4K Studio को पूरी दुनिया में कंट्रोल करते हैं।"
            }

            // Case 4: "account blocked" / "banned" / "help" / "support"
            lower.contains("account blocked") || lower.contains("blocked") ||
            lower.contains("banned") || lower.contains("ban") ||
            lower.contains("प्रतिबंधित") || lower.contains("ब्लॉक") ||
            lower.contains("बैन") || lower.contains("help") ||
            lower.contains("support") || lower.contains("सहायता") || lower.contains("मदद") -> {
                "आपका अकाउंट कम्युनिटी गाइडलाइंस के उल्लंघन के कारण अभी 3 दिनों के लिए समीक्षा (Review) के अधीन है। कृपया 2-3 दिन प्रतीक्षा करें, मानवीय समीक्षा के बाद आपका अकाउंट स्टेटस सही कर दिया जाएगा।"
            }

            // Case 5: "4k video" / "generate video" / "filter"
            lower.contains("4k video") || lower.contains("generate video") ||
            lower.contains("generate") || lower.contains("filter") ||
            lower.contains("रील") || lower.contains("वीडियो") || lower.contains("फ़िल्टर") -> {
                "4K वीडियो या रील जनरेट करने के लिए कृपया गैलरी से फोटो अटैच करें और नीचे दिए गए 'Generate' बटन पर क्लिक करके एक प्रीमियम वीडियो क्लिप (Ad) देखें।"
            }

            // System navigation commands
            systemNav == "NAV_CAMERA" -> {
                onNavigate?.invoke("camera")
                "Opening 3D Cinematic Story Camera with real-time AR filters..."
            }
            systemNav == "NAV_REELS" -> {
                onNavigate?.invoke("reels")
                "Launching 4K Voice-Controlled Reels Engine at 60FPS..."
            }
            systemNav == "CMD_LOCK_CHAT" -> {
                onNavigate?.invoke("lock_chat")
                "Emergency Intruder Shield Engaged! Camouflaging chat screen now."
            }
            systemNav == "NAV_CHATS" -> {
                onNavigate?.invoke("chats")
                "Accessing encrypted Chat Hub with Parent Privacy protection."
            }
            systemNav == "NAV_PROFILE" -> {
                onNavigate?.invoke("profile")
                "Opening VIP Admin profile for MD Naushad Alam (100M verified ceiling)."
            }
            systemNav == "NAV_SETTINGS" -> {
                onNavigate?.invoke("settings")
                "Navigating to Instagram-Scale Account Settings & Activity."
            }
            systemNav == "CMD_CALL_VIP" -> {
                onNavigate?.invoke("call")
                "Initiating 4K UHD Agora RTC video call with MD Naushad Alam..."
            }

            // 2. FALLBACK RESPONSE
            else -> {
                "Zentro Help Desk ने आपका सवाल रिकॉर्ड कर लिया है। हमारी टीम 24 घंटे के भीतर इसकी समीक्षा करके आपको पूरी रियल जानकारी देगी।"
            }
        }

        var finalAnswer = matchedAnswer
        var action = systemNav

        // Check if question limit reached (3 questions reached)
        if (currentCount >= 3) {
            _isLimitReached.value = true
            finalAnswer += "\n\n🔒 (3 मुफ्त सवाल पूरे हो चुके हैं। अगले सवाल पूछने के लिए कृपया 1 'Premium Clip' देखें।)"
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
