package com.zooptype.ztype.physics

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for DivePhysics — the flight simulator engine.
 */
class DivePhysicsTest {

    private lateinit var physics: DivePhysics

    @Before
    fun setUp() {
        physics = DivePhysics()
    }

    @Test
    fun `initial state is centered and still`() {
        assertEquals(0f, physics.cameraTheta)
        assertEquals(Math.PI.toFloat() / 2f, physics.cameraPhi, 0.01f)
        assertEquals(0f, physics.velocityX)
        assertEquals(0f, physics.velocityY)
        assertEquals(0f, physics.zoomProgress)
        assertEquals(0f, physics.magnetism)
        assertEquals(-1, physics.focusedNodeIndex)
        assertFalse(physics.isTouching)
    }

    @Test
    fun `touch down sets touching state`() {
        physics.onTouchDown(100f, 200f)
        assertTrue(physics.isTouching)
    }

    @Test
    fun `touch up clears touching state`() {
        physics.onTouchDown(100f, 200f)
        physics.onTouchUp(150f, 250f)
        assertFalse(physics.isTouching)
    }

    @Test
    fun `touch movement creates velocity`() {
        physics.onTouchDown(100f, 200f)
        physics.onTouchMove(200f, 200f) // Move right 100px

        // Update physics to apply smoothing
        physics.update(0.016f)

        // Should have positive X velocity (moved right)
        assertTrue(physics.velocityX > 0f)
        assertTrue(physics.cameraTheta > 0f)
    }

    @Test
    fun `velocity decays when not touching`() {
        // Inject some velocity via touch
        physics.onTouchDown(100f, 200f)
        physics.onTouchMove(300f, 200f) // Big move right
        physics.update(0.016f)
        physics.onTouchUp(300f, 200f)

        val vel1 = physics.getSpeed()
        assertTrue(vel1 > 0f)

        // Update several frames without touching — velocity should decay
        for (i in 0..20) {
            physics.update(0.016f)
        }

        val vel2 = physics.getSpeed()
        assertTrue(vel2 < vel1)
    }

    @Test
    fun `focus node tracking works`() {
        physics.setFocusedNode(5)
        assertEquals(5, physics.focusedNodeIndex)

        physics.setFocusedNode(3)
        assertEquals(3, physics.focusedNodeIndex)

        // Changing node resets linger time
        assertEquals(0f, physics.lingerTime)
    }

    @Test
    fun `linger builds magnetism when focused and touching`() {
        physics.onTouchDown(100f, 200f)
        physics.setFocusedNode(2)

        // Simulate several frames of lingering
        for (i in 0..10) {
            physics.update(0.016f)
        }

        // After >35ms of linger, magnetism should build
        assertTrue(physics.lingerTime > DivePhysics.LINGER_THRESHOLD)
        assertTrue(physics.magnetism > 0f)
    }

    @Test
    fun `magnetism decays when not focused`() {
        // Build up some magnetism
        physics.onTouchDown(100f, 200f)
        physics.setFocusedNode(2)
        for (i in 0..20) {
            physics.update(0.016f)
        }
        val mag1 = physics.magnetism
        assertTrue(mag1 > 0f)

        // Remove focus
        physics.setFocusedNode(-1)
        for (i in 0..20) {
            physics.update(0.016f)
        }
        val mag2 = physics.magnetism
        assertTrue(mag2 < mag1)
    }

    @Test
    fun `reset preserves camera rotation but clears zoom`() {
        // Set some state
        physics.onTouchDown(100f, 200f)
        physics.onTouchMove(200f, 300f)
        physics.update(0.016f)
        physics.setFocusedNode(5)

        val theta = physics.cameraTheta

        physics.reset()

        // Camera rotation preserved
        assertEquals(theta, physics.cameraTheta)
        // Zoom/magnetism/focus cleared
        assertEquals(0f, physics.zoomProgress)
        assertEquals(0f, physics.magnetism)
        assertEquals(-1, physics.focusedNodeIndex)
    }

    @Test
    fun `full reset clears everything`() {
        physics.onTouchDown(100f, 200f)
        physics.onTouchMove(200f, 300f)
        physics.update(0.016f)

        physics.fullReset()

        assertEquals(0f, physics.cameraTheta)
        assertEquals(Math.PI.toFloat() / 2f, physics.cameraPhi, 0.01f)
        assertEquals(0f, physics.velocityX)
        assertEquals(0f, physics.velocityY)
    }

    @Test
    fun `look direction is unit vector`() {
        val dir = physics.getLookDirection()
        val len = Math.sqrt(
            (dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]).toDouble()
        ).toFloat()
        assertEquals(1f, len, 0.01f)
    }

    @Test
    fun `sphere radius shrinks during zoom`() {
        val baseRadius = physics.getCurrentSphereRadius()

        // Force zoom by focusing and lingering
        physics.onTouchDown(100f, 200f)
        physics.setFocusedNode(1)
        for (i in 0..100) {
            physics.update(0.016f)
        }

        // Radius should be smaller
        assertTrue(physics.getCurrentSphereRadius() < baseRadius)
    }

    @Test
    fun `shouldSelect returns true when zoom exceeds threshold`() {
        // Initially should not select
        assertFalse(physics.shouldSelect())

        // Build up zoom to threshold
        physics.onTouchDown(100f, 200f)
        physics.setFocusedNode(1)
        for (i in 0..500) { // Many frames to build full zoom
            physics.update(0.016f)
        }

        assertTrue(physics.zoomProgress >= DivePhysics.SELECTION_THRESHOLD)
        assertTrue(physics.shouldSelect())
    }

    @Test
    fun `camera phi is clamped to avoid gimbal lock`() {
        // Extreme upward movement
        physics.onTouchDown(100f, 200f)
        for (i in 0..100) {
            physics.onTouchMove(100f, 200f - i * 50f)
            physics.update(0.016f)
        }

        assertTrue(physics.cameraPhi >= 0.1f)
        assertTrue(physics.cameraPhi <= Math.PI.toFloat() - 0.1f)
    }

    @Test
    fun `bad delta times are rejected`() {
        val initialTheta = physics.cameraTheta

        // Negative delta
        physics.update(-1f)
        assertEquals(initialTheta, physics.cameraTheta)

        // Huge delta (lag spike)
        physics.update(1f)
        assertEquals(initialTheta, physics.cameraTheta)
    }

    @Test fun `equivalent drags remain similar across frame rates`() {
        fun run(fps: Int): Float {
            val p = DivePhysics(); p.onTouchDown(0f, 0f)
            repeat(fps) { p.onTouchMove((it + 1) * 100f / fps, 0f); p.update(1f / fps) }
            p.onTouchUp(100f, 0f)
            repeat(fps) { p.update(1f / fps) }
            return p.cameraTheta
        }
        assertEquals(run(30), run(120), 0.015f)
        assertTrue(run(60) > 0.2f)
    }

    @Test fun `multiple touch events accumulate before a frame`() {
        val p = DivePhysics(); p.onTouchDown(0f, 0f)
        p.onTouchMove(10f, 0f); p.onTouchMove(20f, 0f); p.update(0.016f)
        val q = DivePhysics(); q.onTouchDown(0f, 0f); q.onTouchMove(20f, 0f); q.update(0.016f)
        assertEquals(q.cameraTheta, p.cameraTheta, 0.0001f)
    }
}
