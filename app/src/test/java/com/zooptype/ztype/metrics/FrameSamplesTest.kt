package com.zooptype.ztype.metrics

import org.junit.Assert.*
import org.junit.Test

class FrameSamplesTest {
    @Test fun `summary includes stalls and uses nearest rank p95`() {
        val samples = FrameSamples(20)
        repeat(19) { assertNull(samples.add((it + 1).toFloat())) }
        val summary = samples.add(200f)!!
        assertTrue(summary.contains("p95_ms=19.0"))
        assertTrue(summary.contains("over_16_7_ms=4"))
        assertNull(samples.add(16f))
    }
    @Test fun `reset discards old session intervals`() {
        val samples = FrameSamples(2)
        samples.add(100f); samples.reset(); samples.add(10f)
        assertTrue(samples.add(12f)!!.contains("p95_ms=12.0"))
    }
}
