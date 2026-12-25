package com.zooptype.ztype.sphere

import com.zooptype.ztype.input.Keyboard
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class GlobeTest {
    @Test fun `globe and predictions share a curved surface with a stable rim`() {
        val g = Globe()
        for (setting in listOf(0, Curvature.DEFAULT, 100)) {
            val curvature = Curvature(setting)
            var previousX = -1f
            for (i in 0..100) {
                val t = i / 100f
                val globe = g.project(Globe.unit(t * PI.toFloat() / 2, 0f), curvature)
                val prediction = curvature.project(t, 0f)
                assertEquals(globe.x, prediction.x, 0.0001f)
                assertEquals(globe.z, prediction.z, 0.0001f)
                assertTrue(globe.x > previousX)
                assertTrue(curvature.radialScale(globe.z) in 0.5f..1f)
                previousX = globe.x
            }
            assertEquals(1f, previousX, 0.0001f)
            assertEquals(1f, curvature.radialScale(1f), 0f)
        }
        val curved = Curvature(Curvature.DEFAULT)
        assertTrue(curved.project(.5f, 0f).x > .5f)
        assertTrue(curved.radialScale(0f) < 1f)
        assertEquals(.5f, Curvature.FLAT.project(.5f, 0f).x, 0f)
        assertEquals(1f, Curvature.FLAT.radialScale(0f), 0f)
    }

    @Test fun `every key can be brought to the front and L starts visible`() {
        Keyboard.entries.filter { it.keys.isNotEmpty() }.forEach { mode ->
            val points = Globe.points(mode.keys.length)
            assertEquals(mode.keys.length, points.distinct().size)
            if (mode.predicts) assertTrue(Globe().project(points[mode.keys.indexOf('l')]).z > .8f)
            points.forEach { p ->
                val g = Globe()
                g.rotate(-atan2(p.x, p.z), -asin(p.y))
                val front = g.project(p)
                assertEquals(1f, front.z, .0001f)
                assertEquals(0f, hypot(front.x, front.y), .0001f)
            }
        }
    }

    @Test fun `faster flicks travel farther and decay independently of frame rate`() {
        fun distance(speed: Float, hz: Int): Float {
            val g = Globe()
            g.fling(speed, 0f)
            repeat(hz * 2) { g.step(1f / hz) }
            assertFalse(g.spinning)
            return g.project(Point(0f, 0f, 1f)).x
        }
        assertTrue(distance(5f, 60) > distance(2f, 60))
        assertEquals(distance(5f, 120), distance(5f, 30), 0.0001f)
    }

    @Test fun `higher weight pulls keys inward and even a full alphabet fits`() {
        fun radius(p: Point) = hypot(p.x, p.y)
        assertTrue(radius(branchPosition(0, 3, 1f)) < radius(branchPosition(0, 3, .1f)))
        for (n in 1..26) {
            val positions = (0 until n).map { branchPosition(it, n, 1f - it.toFloat() / n) }
            positions.forEachIndexed { i, p ->
                assertTrue(radius(p) in .49f..1f)
                for (q in positions.take(i)) assertTrue(hypot(q.x - p.x, q.y - p.y) > .28f)
            }
        }
    }

    @Test fun `direction selects the matching slot only during prediction`() {
        assertEquals(Swipe.LEFT, swipe(-80f, -90f, true, true))
        assertEquals(Swipe.TOP, swipe(5f, -90f, true, true))
        assertEquals(Swipe.RIGHT, swipe(80f, -90f, true, true))
        assertEquals(Swipe.UNDO, swipe(-90f, 5f, true, true))
        assertEquals(Swipe.RESET, swipe(0f, 90f, true, true))
        assertEquals(Swipe.NONE, swipe(0f, 90f, false, false))
        assertEquals(Swipe.NONE, swipe(0f, -90f, false, true))
    }
}
