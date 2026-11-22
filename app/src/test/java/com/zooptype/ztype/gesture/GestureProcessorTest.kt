package com.zooptype.ztype.gesture

import android.view.MotionEvent
import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.physics.DivePhysics
import org.junit.Assert.*
import org.junit.Test

class GestureProcessorTest {
    @Test fun `quick swipe cannot also claim a dive`() {
        val actions = mutableListOf<Action>()
        val g = GestureProcessor(DivePhysics()) { action, _ -> actions += action }
        g.touch(MotionEvent.ACTION_DOWN, 100f, 200f, 1000, 1)
        assertFalse(g.select("a", 1, 1100))
        g.touch(MotionEvent.ACTION_UP, 100f, 0f, 1200, 1)
        assertEquals(listOf(Action.Accept("")), actions)
        assertFalse(g.select("a", 1, 1800))
    }
    @Test fun `held dive emits once and consumes contact`() {
        val actions = mutableListOf<Action>()
        val g = GestureProcessor(DivePhysics()) { action, _ -> actions += action }
        g.touch(MotionEvent.ACTION_DOWN, 0f, 0f, 1000, 1)
        assertTrue(g.select("a", 1, 1800))
        assertFalse(g.select("a", 1, 1900))
        g.touch(MotionEvent.ACTION_UP, 0f, -200f, 2000, 1)
        assertEquals(listOf(Action.Select("a")), actions)
    }
    @Test fun `cancel and revised snapshots invalidate pending contacts`() {
        val actions = mutableListOf<Action>()
        val physics = DivePhysics()
        val g = GestureProcessor(physics) { action, _ -> actions += action }
        g.touch(MotionEvent.ACTION_DOWN, 0f, 0f, 1000, 1)
        assertFalse(g.select("a", 2, 1800))
        g.touch(MotionEvent.ACTION_CANCEL, 0f, 0f, 1900, 1)
        assertFalse(g.select("a", 1, 2000))
        assertFalse(physics.isTouching)
        assertTrue(actions.isEmpty())
    }
}
