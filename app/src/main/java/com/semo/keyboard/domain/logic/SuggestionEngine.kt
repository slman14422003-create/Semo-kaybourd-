package com.semo.keyboard.domain.logic

import com.semo.keyboard.domain.model.KeyboardLanguage
import com.semo.keyboard.domain.model.Script
import kotlin.math.ln

object SuggestionEngine {

    fun currentWord(before: String): String {
        var i = before.length
        while (i > 0 && isWordChar(before[i - 1])) i--
        return before.substring(i).trimStart('\'', '’')
    }

    private fun isWordChar(c: Char): Boolean = c.isLetter() || c == '\'' || c == '’'

    private fun scriptOf(c: Char): Script? = when {
        c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' -> Script.ARABIC
        c in '\u0400'..'\u04FF' -> Script.CYRILLIC
        c.isLetter() -> Script.LATIN
        else -> null
    }

    fun languageOf(word: String, fallback: KeyboardLanguage): KeyboardLanguage {
        val first = word.firstOrNull { it.isLetter() } ?: return fallback
        val script = scriptOf(first) ?: return fallback
        if (fallback.script == script) return fallback
        return when (script) {
            Script.ARABIC -> KeyboardLanguage.ARABIC
            Script.CYRILLIC -> KeyboardLanguage.RUSSIAN
            Script.LATIN -> KeyboardLanguage.ENGLISH
        }
    }

    fun starters(language: KeyboardLanguage): List<String> = WordLists.startersFor(language)

    private class Cand(val word: String, var score: Double)

    private class LearnedIndex(val source: List<String>) {
        private val keys: Array<String> = Array(source.size) { BigDictionary.key(source[it]) }
        private val order: IntArray = (0 until source.size).sortedWith(compareBy<Int> { keys[it] }.thenBy { it }).toIntArray()

        fun candidates(pk: String, cap: Int): IntArray {
            var lo = 0
            var hi = order.size
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (keys[order[mid]] < pk) lo = mid + 1 else hi = mid
            }
            val found = ArrayList<Int>()
            var i = lo
            while (i < order.size && keys[order[i]].startsWith(pk)) {
                found.add(order[i])
                i++
            }
            if (found.isEmpty()) return IntArray(0)
            found.sort()
            return IntArray(minOf(cap, found.size)) { found[it] }
        }
    }

    @Volatile
    private var learnedIndex: LearnedIndex? = null

    private fun learnedIndexFor(list: List<String>): LearnedIndex {
        val current = learnedIndex
        if (current != null && current.source === list) return current
        val built = LearnedIndex(list)
        learnedIndex = built
        return built
    }

    private const val LEARNED_CAP = 60

    fun clearCaches() {
        suggestCache.clear()
        correctionCache.clear()
        fixCache.clear()
    }

    private val suggestCache = LruCache<List<String>>(256)
    private val correctionCache = LruCache<List<String>>(128)
    private val fixCache = LruCache<String>(256)

    fun suggest(
        prefix: String,
        language: KeyboardLanguage,
        learned: List<String>,
        limit: Int = 3,
        context: String = "",
        bigrams: Map<String, List<String>> = emptyMap(),
        context2: String = "",
        rank: PersonalRank? = null
    ): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val key = "${language.name}|$prefix|$context|$context2|$limit|${ModelVersion.current()}|" +
            "${System.identityHashCode(learned)}|${learned.size}|${System.identityHashCode(bigrams)}|${bigrams.size}|${rank?.version ?: -1L}"
        suggestCache.get(key)?.let { return it }
        val result = suggestUncached(prefix, language, learned, limit, context, bigrams, context2, rank)
        suggestCache.put(key, result)
        return result
    }

    private fun suggestUncached(
        prefix: String,
        language: KeyboardLanguage,
        learned: List<String>,
        limit: Int,
        context: String,
        bigrams: Map<String, List<String>>,
        context2: String,
        rank: PersonalRank?,
        sink: ((List<Pair<String, Double>>) -> Unit)? = null
    ): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val pk = BigDictionary.key(prefix)
        if (pk.isEmpty()) return listOf(prefix)
        val p = prefix.lowercase()
        val cands = LinkedHashMap<String, Cand>()

        fun matches(w: String): Boolean {
            val k = BigDictionary.key(w)
            return k.startsWith(pk) && (k.length > pk.length || !w.lowercase().equals(p))
        }

        fun add(w: String, score: Double) {
            if (w.isEmpty() || !matches(w)) return
            val k = BigDictionary.key(w)
            val old = cands[k]
            if (old == null) cands[k] = Cand(w, score) else {

                old.score += score * 0.35
            }
        }

        if (context.isNotEmpty()) {
            val ck = BigDictionary.key(context)
            val strong = bigrams as? StrongPairs
            if (context2.isNotEmpty()) {
                val k2 = BigDictionary.key(context2) + " " + ck
                bigrams[k2]?.forEachIndexed { i, w -> add(w, 50.0 + 90.0 * (strong?.strength(k2, i) ?: 1.0) - i * 2) }
            }
            bigrams[ck]?.forEachIndexed { i, w -> add(w, 40.0 + 70.0 * (strong?.strength(ck, i) ?: 1.0) - i * 2) }

            for ((w, prob) in NgramModel.scored(language, context2, context)) add(w, 40.0 + prob * 70.0)
        } else {

            for (w in NgramModel.starters(language, 12)) add(w, 35.0)
        }

        if (learned.isNotEmpty()) {
            for (pos in learnedIndexFor(learned).candidates(pk, LEARNED_CAP)) {
                val w = learned[pos]
                val sameScript = w.firstOrNull { it.isLetter() }?.let { scriptOf(it) == language.script } ?: false
                if (!sameScript) continue
                add(w, (60.0 - pos * 0.6).coerceAtLeast(22.0))
            }
        }

        val builtIn = WordLists.forLanguage(language)
        for ((j, w) in builtIn.withIndex()) add(w, (30.0 - j * 0.05).coerceAtLeast(18.0))

        for (w in BigDictionary.complete(prefix, language, 14)) {
            val rank = BigDictionary.rankOf(w, language)
            add(w, 24.0 - ln(rank.coerceAtLeast(0) + 2.0) * 1.4)
        }

        if (cands.size < limit && language == KeyboardLanguage.ENGLISH) {
            ValidWords.english?.withPrefix(p, limit)?.forEach { w -> add(w, 1.0) }
        }

        if (rank != null) {
            for ((k, c) in cands) c.score += rank.boost(pk, k)
        }

        sink?.invoke(cands.values.sortedByDescending { it.score }.map { it.word to it.score })
        val result = ArrayList(cands.values.sortedByDescending { it.score }.take(limit).map { matchCase(prefix, it.word) })

        if (language.script == Script.ARABIC) {
            if (result.size < limit) {
                val clitic = ArabicText.clitic(prefix)
                if (clitic.isNotEmpty()) {
                    val stem = prefix.substring(clitic.length)
                    for (w in BigDictionary.complete(stem, language, limit)) {
                        if (result.size >= limit) break
                        val joined = clitic + w
                        if (result.none { BigDictionary.key(it) == BigDictionary.key(joined) }) result.add(joined)
                    }
                }
            }
            if (prefix.length >= 3 && prefix.endsWith('ه')) {
                val variant = prefix.dropLast(1) + "ة"
                val r = BigDictionary.rankOf(variant, language)
                if (r in 0 until COMMON_RANK && result.none { it == variant }) {
                    result.add(minOf(1, result.size), variant)
                    if (result.size > limit) result.removeAt(result.size - 1)
                }
            }
        }
        return if (result.isEmpty()) listOf(prefix) else result
    }

    /**
     * Auto-complete on word end: returns the full word when a half-typed, unknown word has one clear
     * completion from learned words / context / dictionary. Conservative: the typed part must cover at
     * least 60% of the target, the target must be at most 4 letters longer, and it must clearly beat
     * the runner-up (1.35x score), otherwise null.
     */
    fun autoComplete(
        word: String,
        language: KeyboardLanguage,
        learned: List<String>,
        learnedKeys: Set<String>,
        context: String = "",
        context2: String = "",
        bigrams: Map<String, List<String>> = emptyMap(),
        rank: PersonalRank? = null
    ): String? {
        if (word.length < 3 || word.length > 14) return null
        if (word.any { !it.isLetter() && it != '\'' }) return null
        if (word.drop(1).any { it.isUpperCase() }) return null
        if (isKnown(word, language, learnedKeys)) return null
        var scored: List<Pair<String, Double>> = emptyList()
        suggestUncached(word, language, learned, 6, context, bigrams, context2, rank) { scored = it }
        val top = scored.firstOrNull() ?: return null
        val second = scored.getOrNull(1)
        val tk = BigDictionary.key(top.first)
        val wk = BigDictionary.key(word)
        if (tk.length <= wk.length || tk.length - wk.length > 4) return null
        if (wk.length < tk.length * 0.6) return null
        if (top.second < 30.0) return null
        if (second != null && top.second < second.second * 1.35) return null
        return matchCase(word, top.first)
    }

    private const val EN_ALPHABET = "abcdefghijklmnopqrstuvwxyz'"
    private val AR_ALPHABET: String = ('\u0621'..'\u064A').joinToString("")
    private val CYR_ALPHABET: String = ('\u0430'..'\u044F').joinToString("")

    private fun alphabetOf(language: KeyboardLanguage): String = when (language.script) {
        Script.ARABIC -> if (language == KeyboardLanguage.PERSIAN) AR_ALPHABET + "پچژگکی" else AR_ALPHABET
        Script.CYRILLIC -> if (language == KeyboardLanguage.UKRAINIAN) CYR_ALPHABET + "іїєґ" else CYR_ALPHABET + "ё"
        Script.LATIN -> EN_ALPHABET + when (language) {
            KeyboardLanguage.TURKISH -> "ışğ"
            KeyboardLanguage.POLISH -> "ąćęłńóśźż"
            KeyboardLanguage.CZECH -> "áčďéěíňóřšťúůýž"
            KeyboardLanguage.ROMANIAN -> "ăâîșț"
            KeyboardLanguage.SWEDISH, KeyboardLanguage.FINNISH -> "åäö"
            KeyboardLanguage.DANISH, KeyboardLanguage.NORWEGIAN -> "æøå"
            KeyboardLanguage.HUNGARIAN -> "áéíóöőúüű"
            KeyboardLanguage.CATALAN -> "àçèéíïòóúü"
            else -> ""
        }
    }

    private const val COMMON_RANK = 15_000
    private const val LARGE_COMMON_RANK = 40_000
    private const val MIN_ARABIC_DICTIONARY = 3_000

    fun isKnown(word: String, language: KeyboardLanguage, learnedKeys: Set<String>): Boolean {
        val k = BigDictionary.key(word)
        if (k.isEmpty() || k in learnedKeys) return true
        if (BigDictionary.rankOf(k, language) >= 0) return true
        if (com.semo.keyboard.data.ExtraWords.contains(k, language)) return true
        if (language == KeyboardLanguage.ENGLISH && ValidWords.english?.contains(k) == true) return true
        if (language.script == Script.ARABIC && k.length >= 4) {
            for (stem in ArabicText.stems(k)) {
                if (stem.length >= 3 && (stem in learnedKeys || BigDictionary.rankOf(stem, language) in 0 until 60_000)) return true
            }
        }
        return false
    }

    fun corrections(
        word: String,
        language: KeyboardLanguage,
        learnedKeys: Set<String>,
        limit: Int = 2,
        context: String = ""
    ): List<String> {
        if (word.length < 3 || word.length > 20) return emptyList()
        val key = "${language.name}|$word|$limit|$context|${ModelVersion.current()}|${System.identityHashCode(learnedKeys)}|${learnedKeys.size}"
        correctionCache.get(key)?.let { return it }
        val result = correctionsUncached(word, language, learnedKeys, limit, context)
        correctionCache.put(key, result)
        return result
    }

    private fun correctionsUncached(
        word: String,
        language: KeyboardLanguage,
        learnedKeys: Set<String>,
        limit: Int,
        context: String
    ): List<String> {
        if (isKnown(word, language, learnedKeys)) return emptyList()
        val alphabet = alphabetOf(language)
        return SpellFix.rank(word, language, learnedKeys, context, alphabet)
            .map { matchCase(word, it.word) }
            .distinct()
            .take(limit)
    }

    fun smartFix(word: String, language: KeyboardLanguage, learnedKeys: Set<String>, context: String = "", strong: Boolean = false): String? {
        if (word.length < 3 || word.length > 14) return null
        val key = "${language.name}|$word|$context|$strong|${ModelVersion.current()}|${System.identityHashCode(learnedKeys)}|${learnedKeys.size}"
        fixCache.get(key)?.let { return it.ifEmpty { null } }
        val result = smartFixUncached(word, language, learnedKeys, context, strong)
        fixCache.put(key, result ?: "")
        return result
    }

    private fun smartFixUncached(word: String, language: KeyboardLanguage, learnedKeys: Set<String>, context: String, strong: Boolean): String? {
        if (language.script == Script.ARABIC) {
            if (BigDictionary.size(language) < MIN_ARABIC_DICTIONARY) return null
            ArabicText.canonicalHamza(word, language)?.let { return it }
            ArabicText.endingFix(word, language)?.let { return it }
            val clitic = ArabicText.clitic(word)
            if (clitic.isNotEmpty() && !isKnown(word, language, learnedKeys)) {
                val stem = word.substring(clitic.length)
                val fixedStem = coreFix(stem, language, learnedKeys, context, strong)
                if (fixedStem != null) return clitic + fixedStem
            }
        }
        return coreFix(word, language, learnedKeys, context, strong)
    }

    private fun commonRankFor(language: KeyboardLanguage): Int =
        if (BigDictionary.size(language) >= 60_000) LARGE_COMMON_RANK else COMMON_RANK

    private fun coreFix(word: String, language: KeyboardLanguage, learnedKeys: Set<String>, context: String, strong: Boolean = false): String? {
        if (word.length < 3 || word.length > 14) return null
        val alphabet = alphabetOf(language)
        val lower = word.lowercase()
        if (!lower.all { it in alphabet }) return null
        if (word.drop(1).any { it.isUpperCase() }) return null
        if (!BigDictionary.isLoaded(language) || isKnown(word, language, learnedKeys)) return null
        val rankLimit = if (strong) commonRankFor(language) * 2 else commonRankFor(language)
        val fixed = SpellFix.autoFix(lower, language, learnedKeys, context, alphabet, rankLimit, strong) ?: return null
        return matchCase(word, fixed)
    }

    private fun matchCase(prefix: String, word: String): String = when {
        prefix.length > 1 && prefix.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
        prefix.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }
}
