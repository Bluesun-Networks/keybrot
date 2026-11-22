package com.zooptype.ztype.engine

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.zooptype.ztype.gesture.GestureProcessor

/**
 * Custom GLSurfaceView for the Z-Type IME.
 *
 * Handles:
 * - Transparent EGL configuration (RGBA8888 with alpha)
 * - 60fps continuous render mode
 * - Touch event delegation to GestureProcessor
 */
class ZTypeGLSurfaceView(
    context: Context,
    private val renderer: ZTypeRenderer,
    private val gestureProcessor: GestureProcessor
) : GLSurfaceView(context) {

    var inputRevision = 0L // UI-thread token captured before queuing touch events.

    init {
        // Request OpenGL ES 3.0
        setEGLContextClientVersion(3)

        // CRITICAL: Configure for transparency
        // Use RGBA_8888 with 8 alpha bits for true transparency
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)

        // Set the renderer
        setRenderer(renderer)

        // Continuous rendering for 60fps game loop
        renderMode = RENDERMODE_CONTINUOUSLY

        // Make background transparent
        setZOrderOnTop(true)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val x = event.x
        val y = event.y
        val time = event.eventTime
        val revision = inputRevision
        queueEvent { gestureProcessor.touch(action, x, y, time, revision) }
        if (action == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onDetachedFromWindow() {
        // GLSurfaceView releases its EGL context and all GL resources on detach.
        // Calling GL deletion on the UI thread has no owning context.
        super.onDetachedFromWindow()
    }
}
