package com.semo.keyboard.domain.logic

/**
 * Recognises tokens that must never be corrected, capitalised, re-spaced or learned:
 * web links, e-mail addresses, @handles, #tags, file paths, domain names and snake_case names.
 */
object LinkGuard {

    private const val OPEN = '\uE000'
    private const val CLOSE = '\uE001'
    private const val TRAILING = ".,;:!?)]}\"'\u00BB\u201D\u2019\u060C\u061B\u061F"
    private const val LEADING = "([{\"'\u00AB\u201C\u2018"

    private val schemes = listOf("http:", "https:", "ftp:", "ftps:", "mailto:", "tel:", "sms:", "file:", "content:", "ws:", "wss:", "git:", "ssh:", "market:", "intent:")
    private val dotted = Regex("[\\p{L}\\p{N}][.][\\p{L}\\p{N}]")
    private val slashed = Regex("[\\p{L}\\p{N}][/\\\\][\\p{L}\\p{N}]")
    private val glued = Regex("[\\p{L}\\p{N}][_@][\\p{L}\\p{N}]")
    private val placeholder = Regex("\uE000(\\d+)\uE001")

    /** The last whitespace-delimited run of [text]. */
    fun tokenOf(text: String): String {
        var i = text.length
        while (i > 0 && !text[i - 1].isWhitespace()) i--
        return text.substring(i)
    }

    fun isLinkLike(raw: String): Boolean {
        if (raw.length < 2) return false
        var s = 0
        var e = raw.length
        while (s < e && raw[s] in LEADING) s++
        while (e > s && raw[e - 1] in TRAILING) e--
        if (e - s < 2) return false
        val token = raw.substring(s, e)
        if (token.contains("://")) return true
        val lower = token.lowercase()
        if (lower.startsWith("www.") || lower.startsWith("ftp.")) return true
        for (p in schemes) if (lower.startsWith(p)) return true
        if (token[0] == '@' || token[0] == '#') return token.length > 1 && token[1].isLetterOrDigit()
        if (dotted.containsMatchIn(token)) return true
        if (slashed.containsMatchIn(token)) return true
        if (glued.containsMatchIn(token)) return true
        return false
    }

    /** True when the token being typed right before the cursor is a link-like token, or one is about to start. */
    fun endsInLink(before: String): Boolean = isLinkLike(tokenOf(before))

    /**
     * Replaces every link-like token in [text] by an opaque placeholder so that rule based fixes cannot touch it.
     * Trailing and leading punctuation stays outside the placeholder. Undo with [restore].
     */
    fun protect(text: String): Pair<String, List<String>> {
        val items = ArrayList<String>()
        val sb = StringBuilder(text.length)
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (c.isWhitespace()) {
                sb.append(c)
                i++
                continue
            }
            var j = i
            while (j < n && !text[j].isWhitespace()) j++
            val token = text.substring(i, j)
            var s = 0
            var e = token.length
            while (s < e && token[s] in LEADING) s++
            while (e > s && token[e - 1] in TRAILING) e--
            val core = token.substring(s, e)
            if (core.isNotEmpty() && isLinkLike(core)) {
                sb.append(token, 0, s)
                sb.append(OPEN).append(items.size).append(CLOSE)
                items.add(core)
                sb.append(token, e, token.length)
            } else {
                sb.append(token)
            }
            i = j
        }
        return sb.toString() to items
    }

    fun restore(text: String, items: List<String>): String {
        if (items.isEmpty()) return text
        return placeholder.replace(text) { m ->
            val idx = m.groupValues[1].toIntOrNull()
            if (idx != null && idx in items.indices) items[idx] else m.value
        }
    }
}
