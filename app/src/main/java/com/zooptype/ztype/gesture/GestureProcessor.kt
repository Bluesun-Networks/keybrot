package com.zooptype.ztype.gesture

import android.view.MotionEvent
import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.physics.DivePhysics
import kotlin.math.abs

/** Owned by the GL thread. One contact emits at most one action. */
class GestureProcessor(
    private val physics: DivePhysics,
    private val onSelectionLatency: (Long) -> Unit = {},
    private val onAction: (Action, Long) -> Unit
) {
    private var startX = 0f
    private var startY = 0f
    private var startTime = 0L
    private var token = 0L
    private var touching = false
    private var claimed = false

    fun touch(action: Int, x: Float, y: Float, time: Long, revision: Long) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                cancel()
                startX = x; startY = y; startTime = time; token = revision
                touching = true; claimed = false
                physics.onTouchDown(x, y)
            }
            MotionEvent.ACTION_MOVE -> if (touching) physics.onTouchMove(x, y)
            MotionEvent.ACTION_UP -> {
                if (touching && !claimed && time - startTime <= 300 && revision == token) {
                    val dx = abs(x - startX)
                    val dy = y - startY
                    if (abs(dy) >= 100 && abs(dy) > dx * 1.5f) {
                        claimed = true
                        onAction(if (dy < 0) Action.Accept("") else Action.Undo, token)
                    }
                }
                cancel()
            }
            MotionEvent.ACTION_CANCEL -> cancel()
        }
    }

    fun select(key: String, revision: Long, now: Long): Boolean {
        // A quick vertical swipe cannot also claim a dive.
        if (!touching || claimed || revision != token || now - startTime <= 300) return false
        claimed = true
        physics.onTouchUp(0f, 0f)
        onSelectionLatency(now - startTime)
        onAction(Action.Select(key), token)
        return true
    }

    fun cancel() {
        touching = false; claimed = false
        physics.onTouchUp(0f, 0f)
        physics.reset()
    }
}
