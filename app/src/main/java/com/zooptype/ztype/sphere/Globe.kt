package com.zooptype.ztype.sphere

import kotlin.math.*

data class Point(val x: Float, val y: Float, val z: Float = 0f)

/** Rigid 3D rotation around screen axes. Use an equidistant projection so keys
 * near the horizon don't collapse onto one another as in an orthographic view. */
class Globe {
    private var xAxis = Point(1f, 0f)
    private var yAxis = Point(0f, 1f)
    private var zAxis = Point(0f, 0f, 1f)
    private var vx = 0f
    private var vy = 0f
    val spinning get() = hypot(vx, vy) > 0.045f

    fun rotate(dx: Float, dy: Float) {
        val sx = sin(dx)
        val cx = cos(dx)
        val sy = sin(dy)
        val cy = cos(dy)
        fun turn(p: Point): Point {
            val z = p.z * cx - p.x * sx
            return Point(p.x * cx + p.z * sx, p.y * cy + z * sy, z * cy - p.y * sy)
        }
        xAxis = turn(xAxis)
        yAxis = turn(yAxis)
        zAxis = turn(zAxis)
    }

    fun fling(x: Float, y: Float) {
        val scale = 14f / hypot(x, y).coerceAtLeast(14f)
        vx = x * scale
        vy = y * scale
    }

    fun step(seconds: Float) {
        val decay = exp(-4.8f * seconds)
        val distance = (1f - decay) / 4.8f
        rotate(vx * distance, vy * distance)
        vx *= decay
        vy *= decay
    }

    fun project(p: Point): Point {
        val x = p.x * xAxis.x + p.y * yAxis.x + p.z * zAxis.x
        val y = p.x * xAxis.y + p.y * yAxis.y + p.z * zAxis.y
        val z = (p.x * xAxis.z + p.y * yAxis.z + p.z * zAxis.z).coerceIn(-1f, 1f)
        val radius = hypot(x, y)
        val scale = atan2(radius, z) / (PI.toFloat() / 2) / radius.coerceAtLeast(0.0001f)
        return Point(x * scale, y * scale, z)
    }

    companion object {
        fun unit(longitude: Float, latitude: Float) =
            Point(sin(longitude) * cos(latitude), sin(latitude), cos(longitude) * cos(latitude))

        /** Fixed alphabetical bands. L is on the initial front of both ABC layouts. */
        fun points(count: Int): List<Point> {
            val bands = when (count) {
                36 -> listOf(4, 8, 12, 8, 4)
                26 -> listOf(3, 6, 8, 6, 3)
                16 -> listOf(4, 8, 4)
                10 -> listOf(3, 4, 3)
                else -> error("Unsupported globe size: $count")
            }
            return buildList {
                bands.forEachIndexed { row, size ->
                    val front = when {
                        count == 36 && row == 1 -> 7
                        count == 26 && row == 2 -> 2
                        else -> size / 2
                    }
                    val lat = (row - bands.size / 2) * (if (bands.size == 5) 0.55f else 0.87f)
                    repeat(size) { add(unit(((it - front) * 2 * PI / size).toFloat(), lat)) }
                }
            }
        }
    }
}

/** Put high-probability letters closest to the prefix. Stagger the outer
 * ring to leave paths between the inner keys for the longer links. */
fun branchPosition(index: Int, count: Int, weight: Float): Point {
    val inner = if (count <= 8) count else max(6, count / 3)
    val outer = index >= inner
    val slot = if (outer) index - inner else index
    val slots = if (outer) count - inner else inner
    val angle = (2 * PI * (slot + if (outer) 0.5 else 0.0) / slots - PI / 2).toFloat()
    val distance = when {
        outer -> 0.98f - 0.06f * weight
        count > 8 -> 0.59f - 0.09f * weight
        else -> 0.84f - 0.30f * weight
    }
    return Point(cos(angle) * distance, sin(angle) * distance)
}

enum class Swipe { RESET, UNDO, LEFT, TOP, RIGHT, NONE }

/** Positions correspond to the three word slots above the prefix. */
fun swipe(dx: Float, dy: Float, focused: Boolean, quick: Boolean): Swipe = when {
    dy > 0 && dy > abs(dx) * 1.4f && (focused || quick) -> Swipe.RESET
    !focused -> Swipe.NONE
    dy < -abs(dx) * 1.8f -> Swipe.TOP
    dy < -abs(dx) * 0.35f -> if (dx < 0) Swipe.LEFT else Swipe.RIGHT
    dx < 0 && abs(dy) < -dx * 0.35f -> Swipe.UNDO
    else -> Swipe.NONE
}
