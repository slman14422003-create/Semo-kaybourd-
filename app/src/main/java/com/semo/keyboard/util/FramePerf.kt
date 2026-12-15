package com.semo.keyboard.util

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.FrameMetrics
import android.view.Window

object FramePerf {

    data class Snapshot(
        val frames: Long,
        val sampled: Int,
        val avgMs: Float,
        val p95Ms: Float,
        val slowFrames: Long,
        val budgetMs: Float,
        val firstDrawMs: Float
    )

    private const val CAPACITY = 1200
    private const val NS_PER_MS = 1_000_000f
    private const val DEFAULT_BUDGET_NS = 16_666_667L

    private val lock = Any()
    private val ring = LongArray(CAPACITY)
    private var filled = 0
    private var head = 0
    private var frames = 0L
    private var slow = 0L
    private var budgetNs = DEFAULT_BUDGET_NS
    private var firstDrawNs = 0L

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var attachedWindow: Window? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null

    fun attach(window: Window?) {
        if (window == null) return
        synchronized(lock) {
            if (attachedWindow === window) return
            detachLocked()
            val worker = thread ?: HandlerThread("semo-frames", Process.THREAD_PRIORITY_BACKGROUND).also {
                it.start()
                thread = it
            }
            val h = handler ?: Handler(worker.looper).also { handler = it }
            val rate = runCatching { window.decorView.display?.refreshRate }.getOrNull() ?: 60f
            budgetNs = if (rate > 1f) (1_000_000_000f / rate).toLong() else DEFAULT_BUDGET_NS
            val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ -> record(metrics) }
            val added = runCatching { window.addOnFrameMetricsAvailableListener(l, h) }.isSuccess
            if (added) {
                attachedWindow = window
                listener = l
            }
        }
    }

    fun detach() {
        synchronized(lock) { detachLocked() }
    }

    private fun detachLocked() {
        val w = attachedWindow
        val l = listener
        if (w != null && l != null) runCatching { w.removeOnFrameMetricsAvailableListener(l) }
        attachedWindow = null
        listener = null
    }

    private fun record(metrics: FrameMetrics) {
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val first = metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L
        val limit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
            if (deadline > 0L) deadline else budgetNs
        } else budgetNs
        synchronized(lock) {
            if (first) {
                firstDrawNs = total
                return
            }
            ring[head] = total
            head = (head + 1) % CAPACITY
            if (filled < CAPACITY) filled++
            frames++
            if (total > limit) slow++
        }
    }

    fun reset() {
        synchronized(lock) {
            filled = 0
            head = 0
            frames = 0L
            slow = 0L
            firstDrawNs = 0L
        }
    }

    fun snapshot(): Snapshot {
        val copy: LongArray
        val total: Long
        val slowCount: Long
        val budget: Long
        val first: Long
        synchronized(lock) {
            copy = ring.copyOf(filled)
            total = frames
            slowCount = slow
            budget = budgetNs
            first = firstDrawNs
        }
        if (copy.isEmpty()) {
            return Snapshot(total, 0, 0f, 0f, slowCount, budget / NS_PER_MS, first / NS_PER_MS)
        }
        var sum = 0L
        for (v in copy) sum += v
        copy.sort()
        val idx = ((copy.size - 1) * 0.95f).toInt().coerceIn(0, copy.size - 1)
        return Snapshot(
            frames = total,
            sampled = copy.size,
            avgMs = sum.toFloat() / copy.size / NS_PER_MS,
            p95Ms = copy[idx] / NS_PER_MS,
            slowFrames = slowCount,
            budgetMs = budget / NS_PER_MS,
            firstDrawMs = first / NS_PER_MS
        )
    }
}
