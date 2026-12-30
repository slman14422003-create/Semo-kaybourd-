package com.semo.keyboard.data

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class ClipTextStore(context: Context) {

    private val app = context.applicationContext
    private val dir: File get() = File(app.filesDir, DIR_NAME)

    private fun file(name: String): File = File(dir, name)

    fun save(text: String): String? {
        if (!app.isUserStorageUnlocked()) return null
        return runCatching {
            dir.mkdirs()
            val digest = MessageDigest.getInstance("SHA-1")
            val tmp = File(dir, "tmp_" + System.nanoTime())
            try {
                java.security.DigestOutputStream(tmp.outputStream().buffered(64 * 1024), digest).use { sink ->
                    GZIPOutputStream(sink, 64 * 1024).bufferedWriter(Charsets.UTF_8).use { w ->
                        var i = 0
                        while (i < text.length) {
                            val n = minOf(CHUNK, text.length - i)
                            w.write(text, i, n)
                            i += n
                        }
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(20)
                val name = "$hash.gz"
                val target = file(name)
                if (target.exists()) {
                    target.setLastModified(System.currentTimeMillis())
                } else if (!tmp.renameTo(target)) {
                    return null
                }
                name
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }.getOrNull()
    }

    fun read(name: String): String? {
        if (name.isEmpty() || name.contains('/') || name.contains('\\')) return null
        return runCatching {
            val f = file(name)
            if (!f.exists()) return@runCatching null
            if (name.endsWith(".gz")) {
                GZIPInputStream(f.inputStream().buffered(64 * 1024), 64 * 1024).use { it.readBytes().toString(Charsets.UTF_8) }
            } else {
                f.readText(Charsets.UTF_8)
            }
        }.getOrNull()
    }

    fun sizeOf(name: String): Long = runCatching { file(name).length() }.getOrDefault(0L)

    fun delete(name: String) {
        if (name.isEmpty() || name.contains('/') || name.contains('\\')) return
        runCatching { file(name).delete() }
    }

    fun deleteAll() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    fun retain(names: Set<String>, minAgeMs: Long) {
        val now = System.currentTimeMillis()
        runCatching {
            dir.listFiles()?.forEach { if (it.name !in names && now - it.lastModified() >= minAgeMs) it.delete() }
        }
    }

    companion object {
        const val DIR_NAME = "clip_texts"
        private const val CHUNK = 64 * 1024
    }
}
