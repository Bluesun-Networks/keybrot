package com.zooptype.ztype.sphere

import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.input.InputSnapshot
import com.zooptype.ztype.input.Keyboard
import kotlin.math.*

/** Drawing, hit testing and accessibility all consume the same projected targets. */
class SphereView(
    context: Context,
    private val send: (Action, Long) -> Unit,
    private val dismiss: () -> Unit,
    private val literal: () -> Unit
) : View(context) {
    private val dp = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val grid = (-2..5).map { line ->
        (0..64).map { i ->
            val a = (i * PI / 32).toFloat()
            if (line <= 2) Globe.unit(a, line * 0.55f)
            else Globe.unit((line - 3) * PI.toFloat() / 3, a)
        }
    }
    private val gradients = mutableMapOf<Int, RadialGradient>()
    private val transform = Matrix()
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private var globe = Globe()
    private var positions = emptyList<Point>()
    private var state: InputSnapshot? = null
    private lateinit var style: Appearance
    private val accent get() = style.palette.accent
    private val panel get() = style.palette.panel
    private val baseColor get() = style.palette.background
    private var shifted = false
    private var wheel = false
    private var frameTime = 0L
    private var targetsChanged = false
    private var transition = 0L
    private var fadingKeys = emptyList<Target>()
    private val cx get() = width / 2f
    private val cy get() = height / 2f
    private val size get() = min(cx, cy)
    private val radius get() = size * 0.85f

    private class Target(val label: String, val bounds: RectF, val word: Boolean = false, val activate: () -> Unit)
    private val targets = mutableListOf<Target>()
    private fun hit(x: Float, y: Float) = targets.indices.filter { targets[it].bounds.contains(x, y) }
        .minByOrNull { val b = targets[it].bounds; hypot(x - b.centerX(), y - b.centerY()) }

    private val accessibility = object : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float) = hit(x, y) ?: INVALID_ID
        override fun getVisibleVirtualViews(ids: MutableList<Int>) { ids.addAll(targets.indices) }
        override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
            val target = targets.getOrNull(id)
            node.contentDescription = target?.label ?: ""
            node.className = "android.widget.Button"
            node.isClickable = true
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
            node.setBoundsInParent(Rect().also { target?.bounds?.roundOut(it) })
        }
        override fun onPerformActionForVirtualView(id: Int, action: Int, args: Bundle?): Boolean {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            val target = targets.getOrNull(id) ?: return false
            sendEventForVirtualView(id, AccessibilityEvent.TYPE_VIEW_CLICKED)
            target.activate()
            return true
        }
    }

    init {
        contentDescription = "Sphere"
        ViewCompat.setAccessibilityDelegate(this, accessibility)
    }

    override fun dispatchHoverEvent(event: MotionEvent) =
        accessibility.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    fun show(snapshot: InputSnapshot, appearance: Appearance, uppercase: Boolean) {
        cancelContact()
        style = appearance
        shifted = uppercase
        fadingKeys = if (!style.reduced && snapshot.focused && !wheel && state?.sensitive == false) {
            val next = snapshot.nodes.map { it.letter }
            targets.filter { it.label.length == 1 && it.label.first().lowercaseChar() !in next }
        } else emptyList()
        wheel = false
        if (snapshot.focused || state?.focused == true || state?.keyboard != snapshot.keyboard ||
            !snapshot.active || (snapshot.prefix.isEmpty() && snapshot.revision != state?.revision)) globe = Globe()
        state = snapshot
        positions = if (snapshot.focused || snapshot.nodes.isEmpty()) emptyList() else Globe.points(snapshot.nodes.size)
        transition = SystemClock.uptimeMillis()
        refresh()
    }

    fun toggleWheel() {
        cancelContact()
        wheel = !wheel
        refresh()
    }

    private fun refresh() {
        targets.clear()
        targetsChanged = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val s = state ?: return
        if (!s.active) return
        val now = SystemClock.uptimeMillis()
        targets.clear()
        when {
            wheel -> drawWheel(canvas, s)
            s.keyboard.keys.isEmpty() -> drawPhrases(canvas, s)
            s.focused -> drawBranches(canvas, s, if (style.reduced) 1f else ((now - transition) / 160f).coerceIn(0f, 1f))
            else -> {
                if (globe.spinning) {
                    globe.step((now - frameTime).coerceIn(0, 50) / 1000f)
                    frameTime = now
                    postInvalidateOnAnimation()
                }
                drawGlobe(canvas, s)
            }
        }
        // Publish only after rebuilding the targets, including the final frame of a flick.
        if (targetsChanged && (wheel || !globe.spinning) && tracking == null) {
            targetsChanged = false
            accessibility.invalidateRoot()
        }
    }

    private fun ink(color: Int, opacity: Float = 1f, stroke: Float = 0f) {
        paint.color = color
        paint.alpha = (opacity.coerceIn(0f, 1f) * 255).roundToInt()
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke * dp
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, px: Float, color: Int, maxWidth: Float) {
        ink(color)
        paint.typeface = medium
        paint.textSize = px
        val w = paint.measureText(text)
        if (w > maxWidth) paint.textSize *= max(0.73f, maxWidth / w)
        val visible = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END)
        c.drawText(visible, 0, visible.length, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun aura(c: Canvas, x: Float, y: Float, r: Float, color: Int, opacity: Float) {
        if (style.glow == 0f) return
        ink(color, opacity * style.glow)
        val gradient = gradients.getOrPut(color) {
            RadialGradient(0f, 0f, 1f, color, ColorUtils.setAlphaComponent(color, 0), Shader.TileMode.CLAMP)
        }
        transform.setScale(r, r)
        transform.postTranslate(x, y)
        gradient.setLocalMatrix(transform)
        paint.shader = gradient
        c.drawCircle(x, y, r, paint)
        paint.shader = null
    }

    private fun drawGlobe(c: Canvas, s: InputSnapshot) {
        val r = radius
        aura(c, cx, cy, size, accent, 0.22f)
        ink(accent, 0.05f)
        c.drawCircle(cx, cy, r, paint)
        ink(accent, 0.35f, 1f)
        c.drawCircle(cx, cy, r, paint)
        if (style.grid) {
            ink(accent, 0.16f, 0.8f)
            path.rewind()
            for (line in grid) {
                var previous = false
                for (point in line) {
                    val p = globe.project(point, style.curvature)
                    if (p.z >= 0f) {
                        if (previous) path.lineTo(cx + r * p.x, cy + r * p.y)
                        else path.moveTo(cx + r * p.x, cy + r * p.y)
                    }
                    previous = p.z >= 0f
                }
            }
            c.drawPath(path, paint)
        }
        val projected = positions.map { globe.project(it, style.curvature) }
        for (i in projected.indices.sortedBy { projected[it].z }) {
            val p = projected[i]
            if (p.z < -0.025f) continue
            val letter = s.nodes[i].letter
            val color = if (letter.isDigit()) 0xffffcf8f.toInt() else accent
            val cap = when (positions.size) {
                36 -> 0.162f
                26 -> 0.18f
                else -> 0.22f
            }
            val keySize = min(r * cap, 31 * dp) * (0.7f + 0.3f * p.z) * style.keyScale
            drawKey(c, s, letter, p, cy, r, keySize, color, p.z.coerceAtLeast(0f))
        }
    }

    private fun drawKey(
        c: Canvas, s: InputSnapshot, letter: Char, point: Point, centerY: Float, surfaceRadius: Float,
        r: Float, color: Int, power: Float
    ) {
        val x = cx + surfaceRadius * point.x
        val y = centerY + surfaceRadius * point.y
        val name = if (letter == '\'') "Apostrophe" else letter.uppercase()
        val highlighted = pressed?.label == name
        val reach = max(r, 22 * dp)
        targets += Target(name, RectF(x - reach, y - reach, x + reach, y + reach)) {
            send(Action.Select(letter.toString(), shifted), s.revision)
        }
        // Compress the key and its glyph towards the horizon, without rotating
        // the baseline or shrinking the finger target.
        val angle = Math.toDegrees(atan2(point.y, point.x).toDouble()).toFloat()
        c.save()
        c.rotate(angle, x, y)
        c.scale(style.curvature.radialScale(point.z), 1f, x, y)
        c.rotate(-angle, x, y)
        aura(c, x, y, r * 1.7f, color, power * 0.46f)
        ink(if (highlighted) color else ColorUtils.blendARGB(baseColor, color, 0.07f + power * 0.16f))
        c.drawCircle(x, y, r, paint)
        ink(color, 0.38f + 0.62f * power, 1f + power * 0.5f)
        c.drawCircle(x, y, r, paint)
        label(c, if (letter == '\'') "’" else name, x, y, min(25 * dp, r * 1.04f),
            if (highlighted) baseColor else ColorUtils.blendARGB(color, Color.WHITE, power), r * 1.65f)
        c.restore()
    }

    private fun drawBranches(c: Canvas, s: InputSnapshot, progress: Float) {
        val y = height * 0.57f
        val r = min(cx * 0.94f, height * 0.405f)
        val count = s.nodes.size
        val appear = 1 - (1 - progress).pow(3)
        if (progress < 1) {
            val tint = ColorUtils.blendARGB(accent, baseColor, appear)
            fadingKeys.forEach { key ->
                label(c, key.label, key.bounds.centerX(), key.bounds.centerY(), dp * 18, tint, key.bounds.width())
            }
            postInvalidateOnAnimation()
        } else fadingKeys = emptyList()
        aura(c, cx, y, r, accent, 0.18f)
        val branches = s.nodes.mapIndexed { i, node -> branchPosition(i, count, node.weight) }
        val points = branches.map { style.curvature.project(it.x, it.y) }
        val length = r * 0.85f
        if (style.links) branches.forEachIndexed { i, p ->
            val node = s.nodes[i]
            val color = style.color(node.category)
            // Project the whole arc, including its endpoint, onto the prediction surface.
            path.rewind()
            path.moveTo(cx, y)
            for (step in 1..12) {
                val t = step / 12f
                val bend = 0.26f * t * (1f - t)
                val q = style.curvature.project(p.x * t - p.y * bend, p.y * t + p.x * bend)
                path.lineTo(cx + q.x * length, y + q.y * length)
            }
            ink(color, 0.18f * style.glow * node.weight, 9f)
            c.drawPath(path, paint)
            ink(color, 0.33f + 0.67f * node.weight, 0.9f + 2.3f * node.weight)
            c.drawPath(path, paint)
        }
        val cap = when {
            count <= 6 -> 0.205f
            count <= 8 -> 0.163f
            count <= 18 -> 0.139f
            else -> 0.112f
        }
        points.forEachIndexed { i, p ->
            val node = s.nodes[i]
            val keySize = cap * r * (0.83f + 0.17f * node.weight) * style.keyScale * (0.72f + 0.28f * appear)
            drawKey(c, s, node.letter, p, y, length, keySize, style.color(node.category), node.weight)
        }
        val center = r * 0.21f
        ink(accent)
        c.drawCircle(cx, y, center, paint)
        label(c, s.prefix, cx, y, center * 0.79f, baseColor, center * 1.72f)
        targets += Target("Keep ${s.prefix}", RectF(cx - center, y - center, cx + center, y + center)) {
            send(Action.Commit, s.revision)
        }
        if (count == 0) {
            val b = rect(cx, y + r * 0.62f, min(width * 0.8f, 204 * dp), min(46 * dp, r * 0.45f))
            pill(c, b, "Spell with keys", accent)
            targets += Target("Spell with keys", b, activate = literal)
        }
        val slots = listOf(0.50f, 0.17f, 0.83f)
        val arrows = listOf("↑", "↖", "↗")
        s.predictions.forEachIndexed { i, word ->
            val b = rect(width * slots[i], height * 0.084f, width * 0.31f, min(48 * dp, height * 0.15f))
            pill(c, b, "${arrows[i]}  $word", if (i == 0) accent else Color.WHITE)
            targets += Target("Accept $word", b, word = true) { send(Action.Accept(word), s.revision) }
        }
    }

    private fun rect(x: Float, y: Float, w: Float, h: Float) = RectF(x - w/2, y - h/2, x + w/2, y + h/2)

    private fun pill(c: Canvas, b: RectF, text: String, color: Int, selected: Boolean = false) {
        ink(if (selected) accent else panel)
        c.drawRoundRect(b, b.height()/2, b.height()/2, paint)
        ink(color, 0.32f, 1f)
        c.drawRoundRect(b, b.height()/2, b.height()/2, paint)
        label(c, text, b.centerX(), b.centerY(), min(16 * dp, b.height() * 0.43f),
            if (selected) baseColor else color, b.width() * 0.88f)
    }

    private fun drawWheel(c: Canvas, s: InputSnapshot) {
        val modes = Keyboard.entries.filter { !s.sensitive || it.keys.isNotEmpty() }
        val w = min(width * 0.30f, 128 * dp)
        val h = min(height * 0.155f, 54 * dp)
        val rx = min(cx - w / 2 - 3 * dp, 1.2f * w)
        val ry = cy - h * 0.69f
        aura(c, cx, cy, size, accent, 0.25f)
        ink(accent, 0.35f, 1f)
        c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
        modes.forEachIndexed { i, mode ->
            val a = (i * 2 * PI / modes.size - PI / 2).toFloat()
            val b = rect(cx + rx * cos(a), cy + ry * sin(a), w, h)
            pill(c, b, mode.label, accent, mode == s.keyboard)
            targets += Target("Use ${mode.label}", b) { send(Action.Switch(mode), s.revision) }
        }
        val close = rect(cx, cy, w, h)
        pill(c, close, "Cancel", Color.WHITE)
        targets += Target("Cancel", close, activate = ::toggleWheel)
    }

    private fun drawPhrases(c: Canvas, s: InputSnapshot) {
        if (s.phrases.isEmpty()) {
            label(c, "Add phrases in Keybrot settings", cx, cy, 16 * dp, accent, width * 0.9f)
        }
        val rows = max(1, (s.phrases.size + 1) / 2)
        val row = min(92 * dp, height.toFloat() / rows)
        s.phrases.forEachIndexed { i, phrase ->
            val b = rect(cx * (0.5f + i % 2), cy + (i / 2 + 0.5f - rows / 2f) * row, cx - 12 * dp, row - 8 * dp)
            ink(if (pressed?.label == phrase) accent else panel)
            c.drawRoundRect(b, 16 * dp, 16 * dp, paint)
            ink(if (pressed?.label == phrase) baseColor else Color.WHITE)
            paint.textAlign = Paint.Align.LEFT
            paint.textSize = min(18 * dp * style.keyScale, b.height() * 0.35f)
            val layout = StaticLayout.Builder.obtain(phrase, 0, phrase.length, paint, (b.width() - 12 * dp).toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
                .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build()
            c.save()
            c.translate(b.left + 6 * dp, b.centerY() - layout.height / 2)
            layout.draw(c)
            c.restore()
            paint.textAlign = Paint.Align.CENTER
            targets += Target(phrase, b) { send(Action.Phrase(phrase), s.revision) }
        }
    }

    private var pressed: Target? = null
    private var tracking: VelocityTracker? = null
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var holdAnchor: PointF? = null
    private val openWheel = Runnable { if (tracking != null && !wheel) toggleWheel() }

    private fun cancelContact() {
        removeCallbacks(openWheel)
        holdAnchor = null
        tracking?.recycle()
        tracking = null
        pressed = null
        invalidate()
    }

    override fun onDetachedFromWindow() {
        cancelContact()
        super.onDetachedFromWindow()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val s = state ?: return false
        if (!s.active) return false
        val x = event.x
        val y = event.y
        val dx = x - startX
        val dy = y - startY
        val rotate = !wheel && !s.focused && s.keyboard.keys.isNotEmpty()
        val sensitivity = 1.45f * style.spin / radius
        val threshold = min(48 * dp, size * 0.36f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelContact()
                globe.fling(0f, 0f)
                tracking = VelocityTracker.obtain().apply { addMovement(event) }
                startX = x
                startY = y
                lastX = x
                lastY = y
                moved = false
                pressed = hit(x, y)?.let { targets[it] }
            }
            MotionEvent.ACTION_MOVE -> {
                val tracker = tracking ?: return true
                tracker.addMovement(event)
                if (!moved && hypot(dx, dy) <= slop) return true
                moved = true
                pressed = null
                if (rotate) {
                    globe.rotate((x - lastX) * sensitivity, (y - lastY) * sensitivity)
                    targetsChanged = true
                }
                lastX = x
                lastY = y
                if (dy < -threshold && -dy > abs(dx)) {
                    val anchor = holdAnchor
                    if (anchor == null || hypot(x - anchor.x, y - anchor.y) > slop) {
                        removeCallbacks(openWheel)
                        holdAnchor = PointF(x, y)
                        postDelayed(openWheel, 350L)
                    }
                } else {
                    removeCallbacks(openWheel)
                    holdAnchor = null
                }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val tracker = tracking ?: return true
                tracker.addMovement(event)
                tracker.computeCurrentVelocity(1000)
                val vx = tracker.xVelocity
                val vy = tracker.yVelocity
                val target = pressed
                cancelContact()
                val distance = hypot(dx, dy)
                val quick = event.eventTime - event.downTime < 320L
                if (!moved && distance <= slop) {
                    if (target != null) {
                        performClick()
                        target.activate()
                    } else if (wheel) toggleWheel()
                    else if (rotate && hypot(x - cx, y - cy) > radius) dismiss()
                } else if (wheel) {
                    hit(x, y)?.let { targets[it].activate() }
                } else if (distance >= threshold && swipe(dx, dy, s.focused, quick) == Swipe.RESET) {
                    globe = Globe()
                    send(Action.Clear, s.revision)
                } else if (rotate) {
                    if (!style.reduced) {
                        globe.fling(vx * sensitivity, vy * sensitivity)
                        frameTime = SystemClock.uptimeMillis()
                    }
                } else if (s.focused && distance >= threshold) {
                    // A stroke reaching the chip itself wins over an approximate angle,
                    // especially on a wide screen or when starting away from the center.
                    val end = targets.firstOrNull { it.word && it.bounds.contains(x, y) }
                    if (end != null) {
                        end.activate()
                        return true
                    }
                    val slot = when (swipe(dx, dy, true, quick)) {
                        Swipe.TOP -> 0
                        Swipe.LEFT -> 1
                        Swipe.RIGHT -> 2
                        Swipe.UNDO -> { send(Action.Undo, s.revision); return true }
                        else -> return true
                    }
                    s.predictions.getOrNull(slot)?.let { send(Action.Accept(it), s.revision) }
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancelContact()
        }
        return true
    }
}
