package com.semo.keyboard.util

import android.app.ActivityManager
import android.content.Context

object DeviceTier {

    private const val LOW_RAM_BYTES = 4_600_000_000L
    private const val LOW_HEAP_MB = 128

    @Volatile
    private var cached: Boolean? = null

    @Volatile
    private var totalRam: Long = 0L

    fun isLowEnd(context: Context): Boolean {
        cached?.let { return it }
        val result = runCatching {
            val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            totalRam = info.totalMem
            am.isLowRamDevice || info.totalMem in 1L..LOW_RAM_BYTES || am.memoryClass <= LOW_HEAP_MB
        }.getOrDefault(false)
        cached = result
        return result
    }

    fun totalRamBytes(context: Context): Long {
        isLowEnd(context)
        return totalRam
    }
}
