package com.semo.keyboard.domain.logic

object SensitiveClip {
    private val otp = Regex("""^\D{0,24}\b\d{4,8}\b\D{0,40}$""")
    private val keywords = Regex("(?i)(otp|verification|verify|code|password|passcode|pin|\\u0631\\u0645\\u0632|\\u0643\\u0648\\u062F|\\u0627\\u0644\\u062A\\u062D\\u0642\\u0642|\\u0643\\u0644\\u0645\\u0629|\\u0627\\u0644\\u0633\\u0631)")
    private val card = Regex("""\b(?:\d[ -]?){13,19}\b""")

    const val TTL_MS = 60_000L

    fun looksSensitive(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.length > 120) return false
        if (card.containsMatchIn(t)) return true
        return otp.matches(t) && keywords.containsMatchIn(t)
    }
}
