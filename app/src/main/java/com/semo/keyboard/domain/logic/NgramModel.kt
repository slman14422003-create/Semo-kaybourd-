package com.semo.keyboard.domain.logic

import com.semo.keyboard.domain.model.KeyboardLanguage
import java.util.concurrent.ConcurrentHashMap

object NgramModel {

    const val EOS = "</s>"

    private const val BOS_KEY = "\u0002"

    class Cont(val words: Array<String>, val counts: IntArray, val total: Int)

    class Model(val bi: HashMap<String, Cont>, val tri: HashMap<String, Cont>) {
        val isEmpty: Boolean get() = bi.isEmpty() && tri.isEmpty()
    }

    class Best(val word: String, val confidence: Float, val eos: Boolean)

    private val models = ConcurrentHashMap<KeyboardLanguage, Model>()

    fun isLoaded(language: KeyboardLanguage): Boolean = models[language]?.isEmpty == false

    fun set(language: KeyboardLanguage, model: Model) {
        if (model.isEmpty) models.remove(language) else models[language] = model
        ModelVersion.bump()
    }

    fun clear(language: KeyboardLanguage) {
        models.remove(language)
        ModelVersion.bump()
    }

    // ------------------------------------------------------------------

    // ------------------------------------------------------------------

    private fun display(language: KeyboardLanguage, w: String): String {
        if (language == KeyboardLanguage.ENGLISH) {
            if (w == "i") return "I"
            if (w.startsWith("i'")) return "I" + w.substring(1)
        }
        return w
    }

    private fun contOf(model: Model, prev2: String, prev: String): Cont? {
        val k = BigDictionary.key(prev)
        if (k.isEmpty()) return null
        if (prev2.isNotEmpty()) {
            val k2 = BigDictionary.key(prev2)
            if (k2.isNotEmpty()) {
                val t = model.tri["$k2 $k"]
                if (t != null && t.total >= 2) return t
            }
        }
        return model.bi[k]
    }

    private const val TRI_WEIGHT_STRONG = 0.65f
    private const val TRI_WEIGHT_WEAK = 0.35f

    fun next(language: KeyboardLanguage, prev2: String, prev: String, limit: Int): List<String> {
        val model = models[language] ?: return emptyList()
        val k = BigDictionary.key(prev)
        if (k.isEmpty()) return emptyList()
        val tri = if (prev2.isNotEmpty()) {
            val k2 = BigDictionary.key(prev2)
            if (k2.isNotEmpty()) model.tri["$k2 $k"] else null
        } else null
        val triWeight = when {
            tri == null || tri.total <= 0 -> 0f
            tri.total >= 2 -> TRI_WEIGHT_STRONG
            else -> TRI_WEIGHT_WEAK
        }
        val scores = LinkedHashMap<String, Float>()
        val bi = model.bi[k]
        if (bi != null && bi.total > 0) {
            val w = 1f - triWeight
            for (i in bi.words.indices) {
                val word = bi.words[i]
                if (word != EOS) scores[word] = w * bi.counts[i].toFloat() / bi.total
            }
        }
        if (tri != null && triWeight > 0f) {
            for (i in tri.words.indices) {
                val word = tri.words[i]
                if (word != EOS) scores[word] = (scores[word] ?: 0f) + triWeight * tri.counts[i].toFloat() / tri.total
            }
        }
        return scores.entries.sortedByDescending { it.value }.take(limit).map { display(language, it.key) }
    }

    fun scored(language: KeyboardLanguage, prev2: String, prev: String): List<Pair<String, Float>> {
        val model = models[language] ?: return emptyList()
        val k = BigDictionary.key(prev)
        if (k.isEmpty()) return emptyList()
        val out = ArrayList<Pair<String, Float>>()
        if (prev2.isNotEmpty()) {
            val k2 = BigDictionary.key(prev2)
            val t = model.tri["$k2 $k"]
            if (t != null && t.total > 0) {
                for (i in t.words.indices) if (t.words[i] != EOS) out.add(display(language, t.words[i]) to (t.counts[i].toFloat() / t.total))
            }
        }
        val b = model.bi[k]
        if (b != null && b.total > 0) {
            for (i in b.words.indices) if (b.words[i] != EOS) out.add(display(language, b.words[i]) to (0.7f * b.counts[i].toFloat() / b.total))
        }
        return out
    }

    fun best(language: KeyboardLanguage, prev2: String, prev: String): Best? {
        val model = models[language] ?: return null
        val c = contOf(model, prev2, prev) ?: return null
        if (c.words.isEmpty() || c.total <= 0) return null
        val w = c.words[0]
        val conf = c.counts[0].toFloat() / c.total
        return Best(if (w == EOS) "" else display(language, w), conf, w == EOS)
    }

    fun starters(language: KeyboardLanguage, limit: Int): List<String> {
        val model = models[language] ?: return emptyList()
        val c = model.bi[BOS_KEY] ?: return emptyList()
        val out = ArrayList<String>()
        for (w in c.words) {
            if (w == EOS) continue
            out.add(display(language, w).replaceFirstChar { it.uppercase() })
            if (out.size >= limit) break
        }
        return out
    }

    // ------------------------------------------------------------------

    // ------------------------------------------------------------------

    fun tokenize(text: String): List<List<String>> {
        val sentences = ArrayList<List<String>>()
        var current = ArrayList<String>()
        val sb = StringBuilder()
        fun flushWord() {
            if (sb.isNotEmpty()) {
                val t = sb.toString().trim('\'')
                if (t.isNotEmpty()) current.add(t)
                sb.setLength(0)
            }
        }
        fun endSentence() {
            flushWord()
            if (current.isNotEmpty()) {
                sentences.add(current)
                current = ArrayList()
            }
        }
        for (ch in text) {
            val c = if (ch == '’' || ch == '‘' || ch == 'ʼ') '\'' else ch
            when {
                c == '\u0640' || c in '\u064B'..'\u0652' -> Unit
                c.isLetter() || c == '\'' -> sb.append(c.lowercaseChar())
                c == '.' || c == '!' || c == '?' || c == '؟' || c == '…' || c == '\n' || c == '؛' -> endSentence()
                else -> flushWord()
            }
        }
        endSentence()
        return sentences
    }

    fun build(
        lines: List<String>,
        minWordFreq: Int,
        minCount: Int,
        vocabSize: Int = 80_000,
        topBi: Int = 8,
        topTri: Int = 5
    ): Model {

        val freq = HashMap<String, Int>()
        for (line in lines) for (sentence in tokenize(line)) for (w in sentence) freq[w] = (freq[w] ?: 0) + 1
        val vocabWords = freq.entries
            .filter { it.value >= minWordFreq }
            .sortedByDescending { it.value }
            .take(vocabSize)
            .map { it.key }
        val ids = HashMap<String, Int>(vocabWords.size * 2)

        val words = ArrayList<String>(vocabWords.size + 2)
        words.add(BOS_KEY)
        words.add(EOS)
        for (w in vocabWords) {
            ids[w] = words.size
            words.add(w)
        }

        val biCounter = LongCounter()
        val triCounter = LongCounter()
        val seq = IntArray(256)
        for (line in lines) {
            for (sentence in tokenize(line)) {
                var n = 0
                seq[n++] = 0
                for (w in sentence) {
                    if (n >= seq.size - 2) break
                    seq[n++] = ids[w] ?: -1
                }
                seq[n++] = 1
                for (i in 0 until n - 1) {
                    val a = seq[i]
                    val b = seq[i + 1]
                    if (a < 0 || b < 0) continue
                    biCounter.add((a.toLong() shl 20) or b.toLong())
                    if (i + 2 < n) {
                        val c = seq[i + 2]

                        if (c >= 0 && a >= 2) {
                            triCounter.add((a.toLong() shl 40) or (b.toLong() shl 20) or c.toLong())
                        }
                    }
                }
            }
        }

        val biGroups = HashMap<Int, ArrayList<Long>>()
        biCounter.forEach { key, count ->
            if (count >= minCount) {
                val a = (key shr 20).toInt()
                val b = (key and 0xFFFFFL).toInt()
                biGroups.getOrPut(a) { ArrayList() }.add((count.toLong() shl 32) or b.toLong())
            }
        }
        val triGroups = HashMap<Long, ArrayList<Long>>()
        triCounter.forEach { key, count ->
            if (count >= minCount) {
                val ctx = key shr 20
                val c = (key and 0xFFFFFL).toInt()
                triGroups.getOrPut(ctx) { ArrayList() }.add((count.toLong() shl 32) or c.toLong())
            }
        }

        fun toCont(list: ArrayList<Long>, top: Int): Cont {
            list.sortDescending()
            var total = 0
            for (v in list) total += (v ushr 32).toInt()
            val size = minOf(top, list.size)
            val w = Array(size) { i -> words[(list[i] and 0xFFFFFFFFL).toInt()] }
            val c = IntArray(size) { i -> (list[i] ushr 32).toInt() }
            return Cont(w, c, total)
        }

        val bi = HashMap<String, Cont>(biGroups.size * 2)
        for ((a, list) in biGroups) {
            val keyStr = if (a == 0) BOS_KEY else BigDictionary.key(words[a])
            val cont = toCont(list, topBi)
            val existing = bi[keyStr]

            val existingTop = if (existing != null && existing.counts.isNotEmpty()) existing.counts[0] else -1
            if (existing == null || (cont.counts.isNotEmpty() && cont.counts[0] > existingTop)) {
                bi[keyStr] = cont
            }
        }
        val tri = HashMap<String, Cont>(triGroups.size * 2)
        for ((ctx, list) in triGroups) {
            val a = (ctx shr 20).toInt()
            val b = (ctx and 0xFFFFFL).toInt()
            tri[BigDictionary.key(words[a]) + " " + BigDictionary.key(words[b])] = toCont(list, topTri)
        }
        return Model(bi, tri)
    }

    // ------------------------------------------------------------------

    // ------------------------------------------------------------------

    fun serialize(model: Model): String {
        val sb = StringBuilder()
        fun write(tag: String, map: HashMap<String, Cont>) {
            for ((ctx, c) in map) {
                sb.append(tag).append('\t').append(ctx).append('\t')
                for (i in c.words.indices) {
                    if (i > 0) sb.append(' ')
                    sb.append(c.words[i]).append(':').append(c.counts[i])
                }
                sb.append('\t').append(c.total).append('\n')
            }
        }
        write("B", model.bi)
        write("T", model.tri)
        return sb.toString()
    }

    private fun readCount(line: String, from: Int, to: Int): Int {
        if (from >= to) return 1
        var v = 0
        for (i in from until to) {
            val d = line[i] - '0'
            if (d < 0 || d > 9) return 1
            v = v * 10 + d
        }
        return v
    }

    fun parse(lines: Sequence<String>, triLimit: Int = Int.MAX_VALUE): Model {
        val bi = HashMap<String, Cont>()
        val tri = HashMap<String, Cont>()
        val pool = HashMap<String, String>(1 shl 16)
        for (line in lines) {
            if (line.length < 8) continue
            val isTri = line[0] == 'T'
            if (!isTri && line[0] != 'B') continue
            if (isTri && tri.size >= triLimit) continue
            val t1 = line.indexOf('\t')
            if (t1 != 1) continue
            val t2 = line.indexOf('\t', t1 + 1)
            if (t2 < 0) continue
            val t3 = line.indexOf('\t', t2 + 1)
            if (t3 < 0) continue
            var cap = 1
            for (i in t2 + 1 until t3) if (line[i] == ' ') cap++
            val ws = arrayOfNulls<String>(cap)
            val cs = IntArray(cap)
            var n = 0
            var sum = 0
            var pos = t2 + 1
            while (pos < t3) {
                var e = line.indexOf(' ', pos)
                if (e < 0 || e > t3) e = t3
                if (e > pos) {
                    val colon = line.lastIndexOf(':', e - 1)
                    if (colon > pos) {
                        val word = line.substring(pos, colon)
                        val shared = pool[word] ?: word.also { pool[it] = it }
                        val count = readCount(line, colon + 1, e)
                        ws[n] = shared
                        cs[n] = count
                        sum += count
                        n++
                    }
                }
                pos = e + 1
            }
            if (n == 0) continue
            val t4 = line.indexOf('\t', t3 + 1)
            val total = if (t4 < 0) readCountOrDefault(line, t3 + 1, line.length, sum) else readCountOrDefault(line, t3 + 1, t4, sum)
            @Suppress("UNCHECKED_CAST")
            val words = (if (n == cap) ws else ws.copyOf(n)) as Array<String>
            val cont = Cont(words, if (n == cap) cs else cs.copyOf(n), total)
            val ctx = line.substring(t1 + 1, t2)
            if (isTri) tri[ctx] = cont else bi[ctx] = cont
        }
        return Model(bi, tri)
    }

    private fun readCountOrDefault(line: String, from: Int, to: Int, fallback: Int): Int {
        if (from >= to) return fallback
        var v = 0
        for (i in from until to) {
            val d = line[i] - '0'
            if (d < 0 || d > 9) return fallback
            v = v * 10 + d
        }
        return v
    }
}

internal class LongCounter(initialCapacity: Int = 1 shl 16) {
    private var keys = LongArray(initialCapacity)
    private var vals = IntArray(initialCapacity)
    private var size = 0
    private var mask = initialCapacity - 1

    private fun slot(k: Long): Int {
        val h = k * -7046029254386353131L
        return ((h ushr 32).toInt() xor h.toInt()) and mask
    }

    private fun put(k: Long, v: Int) {
        var i = slot(k)
        while (true) {
            val cur = keys[i]
            if (cur == 0L) {
                keys[i] = k
                vals[i] = v
                size++
                return
            }
            if (cur == k) {
                vals[i] += v
                return
            }
            i = (i + 1) and mask
        }
    }

    private fun grow() {
        val oldKeys = keys
        val oldVals = vals
        keys = LongArray(oldKeys.size * 2)
        vals = IntArray(oldKeys.size * 2)
        mask = keys.size - 1
        size = 0
        for (j in oldKeys.indices) if (oldKeys[j] != 0L) put(oldKeys[j], oldVals[j])
    }

    fun add(key: Long) {
        if (size * 2 >= keys.size) grow()
        put(key + 1L, 1)
    }

    fun forEach(action: (Long, Int) -> Unit) {
        for (j in keys.indices) if (keys[j] != 0L) action(keys[j] - 1L, vals[j])
    }
}
