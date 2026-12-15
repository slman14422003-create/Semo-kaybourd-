package com.semo.keyboard.domain.logic

class StrongPairs(
    private val base: Map<String, List<String>>,
    private val strengths: Map<String, DoubleArray>
) : Map<String, List<String>> by base {
    fun strength(key: String, index: Int): Double {
        val arr = strengths[key] ?: return 1.0
        return if (index in arr.indices) arr[index] else 1.0
    }
}
