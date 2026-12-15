package com.semo.keyboard.ui.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal object EmojiBitmapCache {

    private const val GLYPH_DP = 28f
    private val CACHE_BYTES = minOf(64L * 1024L * 1024L, Runtime.getRuntime().maxMemory() / 8L).toInt()
    private const val PREFETCH_MAX = 900

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile private var bitmapPx = 0
    @Volatile private var glyphEmPx = 0f

    val version = mutableIntStateOf(0)

    val emPx: Float get() = glyphEmPx

    fun configure(density: Float) {
        val em = GLYPH_DP * density
        val px = (em * 1.14f).toInt().coerceAtLeast(24)
        if (px != bitmapPx) {
            cache.evictAll()
            glyphEmPx = em
            bitmapPx = px
        }
    }

    fun get(emoji: String): Bitmap? = cache.get(emoji)

    fun clear() {
        cache.evictAll()
    }

    fun sizeBytes(): Long = cache.size().toLong()

    suspend fun prefetch(order: List<String>) {
        var added = 0
        var seen = 0
        for (emoji in order) {
            currentCoroutineContext().ensureActive()
            if (seen++ >= PREFETCH_MAX) break
            if (cache.get(emoji) != null) continue
            val bitmap = render(emoji) ?: continue
            cache.put(emoji, bitmap)
            added++
            if (added % 48 == 0) version.intValue++
        }
        if (added > 0) version.intValue++
    }

    private fun render(emoji: String): Bitmap? {
        val size = bitmapPx
        if (size <= 0) return null
        return runCatching {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            synchronized(paint) {
                paint.textSize = glyphEmPx
                val width = paint.measureText(emoji)
                val limit = size * 0.98f
                if (width > limit) paint.textSize = glyphEmPx * limit / width
                val fm = paint.fontMetrics
                canvas.drawText(emoji, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint)
            }
            bitmap
        }.getOrNull()
    }
}
