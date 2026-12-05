package com.example.util

/** Basic profanity masker. The built-in list can be extended from Supabase (app_config.bad_words, comma separated). */
object BadWordFilter {
    private val builtIn = listOf(
        "fuck", "shit", "bitch", "bastard", "asshole", "dick head",
        "madarchod", "behenchod", "bhosdike", "chutiya", "gandu", "randi", "harami",
        "मादरचोद", "बहनचोद", "भोसड़ीके", "चूतिया", "रंडी", "गांडू", "हरामी"
    )
    @Volatile private var extra: List<String> = emptyList()
    @Volatile private var regexes: List<Pair<Regex, Int>> = build(builtIn)

    fun setExtra(words: List<String>) {
        extra = words.map { it.trim() }.filter { it.length >= 2 }
        regexes = build(builtIn + extra)
    }

    private fun build(words: List<String>) = words.distinct()
        .map { Regex(Regex.escape(it), RegexOption.IGNORE_CASE) to it.length }

    fun mask(text: String): String {
        var out = text
        for ((re, len) in regexes) out = re.replace(out, "*".repeat(len))
        return out
    }

    fun containsBadWord(text: String): Boolean = mask(text) != text
}
