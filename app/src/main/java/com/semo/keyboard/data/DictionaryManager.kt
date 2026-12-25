package com.semo.keyboard.data

import android.content.Context
import com.semo.keyboard.domain.logic.AsciiWordList
import com.semo.keyboard.domain.logic.BigDictionary
import com.semo.keyboard.domain.logic.NgramModel
import com.semo.keyboard.domain.logic.SpellIndex
import com.semo.keyboard.domain.logic.ValidWords
import com.semo.keyboard.domain.model.KeyboardLanguage
import com.semo.keyboard.domain.model.Script
import com.semo.keyboard.util.DeviceTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class DownloadInfo(val words: Int, val sentences: Int)

object DictionaryManager {

    private val BASE_URLS = listOf(
        "https://cdn.jsdelivr.net/gh/hermitdave/FrequencyWords@master/content/2018",
        "https://fastly.jsdelivr.net/gh/hermitdave/FrequencyWords@master/content/2018",
        "https://gcore.jsdelivr.net/gh/hermitdave/FrequencyWords@master/content/2018",
        "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018"
    )
    private const val TATOEBA_URL = "https://downloads.tatoeba.org/exports/per_language"
    private const val MAX_WORDS = 250_000
    private const val LOAD_WORDS_LOW_END = 150_000
    private const val LOAD_TRI_LOW_END = 120_000
    private const val LOAD_TRI_NORMAL = 400_000

    private const val MIN_WORD_COUNT = 3L

    private const val DATA_VERSION = 3

    private const val MAX_SENTENCES = 300_000

    private const val SEED_REPEAT = 3

    @Volatile private var appContext: Context? = null

    val activeLanguage = kotlinx.coroutines.flow.MutableStateFlow<KeyboardLanguage?>(null)
    val progressText = kotlinx.coroutines.flow.MutableStateFlow("")
    val lastResult = kotlinx.coroutines.flow.MutableStateFlow("")

    fun downloadedBytes(context: Context, language: KeyboardLanguage): Long =
        wordsFile(context, language).let { if (it.exists()) it.length() else 0L } +
            modelFile(context, language).let { if (it.exists()) it.length() else 0L }

    private fun urls(language: KeyboardLanguage): List<String> {
        val code = language.code
        val full = BASE_URLS.map { "$it/$code/${code}_full.txt" }
        val small = BASE_URLS.map { "$it/$code/${code}_50k.txt" }
        return full + small
    }

    private fun coreAsset(language: KeyboardLanguage): String = "dict/${language.code}_core.txt"
    private fun extraAsset(language: KeyboardLanguage): String = "dict/${language.code}_extra.txt"
    private fun seedAsset(language: KeyboardLanguage): String = "corpus/${language.code}.txt"

    private fun readAsset(context: Context, name: String): List<String> =
        runCatching {
            context.assets.open(name).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
        }.getOrNull().orEmpty()

    private fun readCore(context: Context, language: KeyboardLanguage): List<String> =
        readAsset(context, coreAsset(language)) + readAsset(context, extraAsset(language))

    private fun readSeedSentences(context: Context, language: KeyboardLanguage): List<String> =
        runCatching {
            context.assets.open(seedAsset(language)).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
        }.getOrNull().orEmpty()

    private fun readDownloaded(file: File, cap: Int): List<String> = runCatching {
        val out = ArrayList<String>(minOf(cap, 1 shl 16))
        file.useLines(Charsets.UTF_8) { lines ->
            for (line in lines) {
                if (out.size >= cap) break
                if (line.isNotBlank()) out.add(line)
            }
        }
        out
    }.getOrNull().orEmpty()

    private fun merged(context: Context, language: KeyboardLanguage, downloaded: List<String>): List<String> {
        val all = LinkedHashSet<String>()
        all.addAll(readCore(context, language))
        all.addAll(downloaded)
        if (language == KeyboardLanguage.ARABIC) all.addAll(ArabicPacks.rankedWords(context))
        return all.toList()
    }

    private fun loadValidWords(context: Context) {
        if (ValidWords.english != null) return
        runCatching {
            val bytes = context.assets.open("dict/en_valid.txt").use { it.readBytes() }
            ValidWords.english = AsciiWordList(bytes)
        }
    }

    private fun wordsFile(context: Context, language: KeyboardLanguage): File =
        File(File(context.applicationContext.filesDir, "dict"), "${language.code}.txt")

    private fun modelFile(context: Context, language: KeyboardLanguage): File =
        File(File(context.applicationContext.filesDir, "ngram"), "${language.code}.txt")

    private fun versionFile(context: Context, language: KeyboardLanguage): File =
        File(File(context.applicationContext.filesDir, "dict"), "${language.code}.ver")

    fun isOutdated(context: Context, language: KeyboardLanguage): Boolean {
        if (!hasWords(context, language)) return false
        val v = runCatching { versionFile(context, language).readText().trim().toInt() }.getOrDefault(1)
        return v < DATA_VERSION
    }

    fun hasWords(context: Context, language: KeyboardLanguage): Boolean = wordsFile(context, language).exists()
    fun hasModel(context: Context, language: KeyboardLanguage): Boolean = modelFile(context, language).exists()

    fun load(context: Context, language: KeyboardLanguage) {
        val app = context.applicationContext
        appContext = app
        loadValidWords(app)
        val unlocked = app.isUserStorageUnlocked()
        if (language == KeyboardLanguage.ARABIC) ArabicPacks.attach(app)

        val lowEnd = DeviceTier.isLowEnd(app)
        val wf = wordsFile(app, language)
        val downloaded = if (unlocked && wf.exists()) {
            readDownloaded(wf, if (lowEnd) LOAD_WORDS_LOW_END else MAX_WORDS)
        } else emptyList()
        val words = merged(app, language, downloaded)
        if (words.isNotEmpty()) {
            BigDictionary.setWords(language, words)
            runCatching { SpellIndex.warm(language) }
        }

        val mf = modelFile(app, language)
        var model: NgramModel.Model? = null
        if (unlocked && mf.exists()) {
            val triLimit = if (lowEnd) LOAD_TRI_LOW_END else LOAD_TRI_NORMAL
            model = runCatching { mf.useLines(Charsets.UTF_8) { NgramModel.parse(it, triLimit) } }.getOrNull()
        }
        if (model == null || model.isEmpty) {
            val seed = readSeedSentences(app, language)
            if (seed.isNotEmpty()) model = NgramModel.build(seed, minWordFreq = 1, minCount = 1)
        }
        if (model != null && !model.isEmpty) NgramModel.set(language, model) else NgramModel.clear(language)
    }

    fun loadAll(context: Context, preferred: KeyboardLanguage? = null) {
        val app = context.applicationContext
        appContext = app
        val enabled = runCatching {
            runBlocking { SettingsRepository(app).settings.first().enabledLanguages }
        }.getOrNull() ?: listOf(KeyboardLanguage.ENGLISH, KeyboardLanguage.ARABIC)
        val ordered = if (preferred != null && preferred in enabled) {
            listOf(preferred) + enabled.filter { it != preferred }
        } else enabled
        for (language in ordered) {
            if (BigDictionary.isLoaded(language) && NgramModel.isLoaded(language)) continue
            runCatching { load(app, language) }
        }
    }

    fun ensureLoaded(language: KeyboardLanguage) {
        val app = appContext ?: return
        if (BigDictionary.isLoaded(language) || NgramModel.isLoaded(language)) return
        runCatching { load(app, language) }
    }

    fun unload(language: KeyboardLanguage) {
        BigDictionary.clear(language)
        NgramModel.clear(language)
    }

    fun delete(context: Context, language: KeyboardLanguage) {
        val app = context.applicationContext
        runCatching { wordsFile(app, language).delete() }
        runCatching { modelFile(app, language).delete() }
        runCatching { versionFile(app, language).delete() }
        if (language.builtIn) load(app, language) else unload(language)
    }

    // ------------------------------------------------------------------

    // ------------------------------------------------------------------

    fun download(
        context: Context,
        language: KeyboardLanguage,
        onProgress: (String) -> Unit
    ): Result<DownloadInfo> {
        synchronized(activeLanguage) {
            if (activeLanguage.value != null) return Result.failure(IllegalStateException("busy"))
            activeLanguage.value = language
        }
        progressText.value = ""
        try {
            return downloadInternal(context, language) { message ->
                progressText.value = message
                onProgress(message)
            }
        } finally {
            activeLanguage.value = null
        }
    }

    private fun downloadInternal(
        context: Context,
        language: KeyboardLanguage,
        onProgress: (String) -> Unit
    ): Result<DownloadInfo> = runCatching {
        val app = context.applicationContext
        appContext = app

        onProgress("جاري تنزيل قاموس ${language.nativeName}...")
        val words = fetchWords(language)
        if (words.size < 1000) error("القائمة المنزّلة صغيرة جدًا")
        writeAtomically(wordsFile(app, language), words.joinToString("\n"))
        runCatching { versionFile(app, language).writeText(DATA_VERSION.toString()) }
        onProgress("جاري بناء فهرس القاموس...")
        BigDictionary.setWords(language, merged(app, language, words))
        runCatching { SpellIndex.warm(language) }

        var sentenceCount = 0
        onProgress("جاري تنزيل جمل ${language.nativeName} لنموذج التتمة...")
        var corpus = runCatching { fetchSentences(language) }.getOrNull().orEmpty()
        if (corpus.size < 2000) corpus = runCatching { fetchSentences(language) }.getOrNull().orEmpty()
        if (corpus.size >= 2000) {
            onProgress("جاري بناء نموذج الجمل...")
            val seed = readSeedSentences(app, language)
            val all = ArrayList<String>(corpus.size + seed.size * SEED_REPEAT)
            all.addAll(corpus)
            repeat(SEED_REPEAT) { all.addAll(seed) }
            val model = NgramModel.build(all, minWordFreq = 2, minCount = 2, vocabSize = 80_000)
            if (!model.isEmpty) {
                writeAtomically(modelFile(app, language), NgramModel.serialize(model))
                NgramModel.set(language, model)
                sentenceCount = corpus.size
            }
        }
        DownloadInfo(words.size, sentenceCount)
    }

    private fun writeAtomically(target: File, text: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) error("تعذّر حفظ الملف")
    }

    private fun fetchWords(language: KeyboardLanguage): List<String> {
        for ((i, address) in urls(language).withIndex()) {
            val words = runCatching { fetchWordsFrom(address, language, if (i < BASE_URLS.size) MIN_WORD_COUNT else 0L) }.getOrNull()
            if (words != null && words.size >= 1000) return words
        }
        error("تعذّر تنزيل القاموس")
    }

    private fun open(address: String): HttpURLConnection {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 45_000
        connection.requestMethod = "GET"
        return connection
    }

    private fun fetchWordsFrom(address: String, language: KeyboardLanguage, minCount: Long): List<String> {
        val connection = open(address)
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) error("HTTP " + connection.responseCode)
            val seen = LinkedHashSet<String>()
            connection.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    if (seen.size >= MAX_WORDS) break
                    val parts = line.trim().split(' ')
                    val count = parts.getOrNull(1)?.toLongOrNull()
                    if (minCount > 0L && count != null && count < minCount) break
                    val word = clean(parts[0].trim(), language) ?: continue
                    seen.add(word)
                }
            }
            return seen.toList()
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchSentences(language: KeyboardLanguage): List<String> {
        val t = language.tatoeba
        val connection = open("$TATOEBA_URL/$t/${t}_sentences.tsv.bz2")
        connection.readTimeout = 60_000
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) error("HTTP " + connection.responseCode)
            val out = ArrayList<String>()
            BZip2CompressorInputStream(BufferedInputStream(connection.inputStream, 64 * 1024))
                .bufferedReader(Charsets.UTF_8)
                .useLines { lines ->
                    for (line in lines) {
                        if (out.size >= MAX_SENTENCES) break
                        val parts = line.split('\t')
                        if (parts.size < 3) continue
                        val text = parts[2].trim()

                        if (text.length < 8 || text.length > 140) continue
                        out.add(text)
                    }
                }
            return out
        } finally {
            connection.disconnect()
        }
    }

    private fun clean(raw: String, language: KeyboardLanguage): String? {
        if (raw.isEmpty()) return null
        return when {
            language == KeyboardLanguage.ENGLISH -> {
                val w = raw.lowercase()
                val ok = w.length in 2..18 && w.all { it in 'a'..'z' || it == '\'' } &&
                    !w.startsWith("'") && !w.endsWith("'")
                if (ok) w else null
            }
            language.script == Script.ARABIC -> {
                val w = raw.filter { it != '\u0640' && it !in '\u064B'..'\u0652' }
                if (w.length in 2..18 && w.all { it.isLetter() && it in '\u0621'..'\u06D3' }) w else null
            }
            language.script == Script.CYRILLIC -> {
                val w = raw.lowercase()
                val ok = w.length in 2..20 && w.all { (it in '\u0400'..'\u04FF' && it.isLetter()) || it == '\'' } &&
                    !w.startsWith("'") && !w.endsWith("'")
                if (ok) w else null
            }
            else -> {
                val w = raw.lowercase()
                val ok = w.length in 2..22 && w.all { (it.isLetter() && it.code < 0x250) || it == '\'' } &&
                    !w.startsWith("'") && !w.endsWith("'")
                if (ok) w else null
            }
        }
    }
}
