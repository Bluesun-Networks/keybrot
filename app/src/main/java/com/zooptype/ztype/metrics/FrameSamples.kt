package com.zooptype.ztype.metrics

/** Bounded, text-free frame-interval samples. Not a GPU frame-time measurement. */
class FrameSamples(private val capacity: Int = 600) {
    private val samples = FloatArray(capacity)
    private var count = 0
    fun add(milliseconds: Float): String? {
        if (!milliseconds.isFinite() || milliseconds <= 0f) return null
        samples[count++] = milliseconds
        if (count < capacity) return null
        val sorted = samples.sorted()
        val median = sorted[(capacity - 1) / 2]
        val p95 = sorted[(kotlin.math.ceil(capacity * 0.95).toInt() - 1).coerceAtLeast(0)]
        val slow = samples.count { it > 16.7f }
        count = 0
        return "frames=$capacity median_ms=$median p95_ms=$p95 over_16_7_ms=$slow"
    }
    fun reset() { count = 0 }
}
