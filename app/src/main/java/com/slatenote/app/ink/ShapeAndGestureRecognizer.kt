package com.slatenote.app.ink

import android.graphics.PointF
import android.graphics.RectF
import com.slatenote.app.model.ShapeKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class RecognizedShape(
    val kind: ShapeKind,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float
)

/**
 * Pure geometric recognizers for Draw-and-Hold shape snapping,
 * Scribble-to-Erase gesture detection, Circle-to-Lasso detection, and Ruler edge snapping.
 */
object ShapeAndGestureRecognizer {

    fun recognizeDrawAndHoldShape(points: List<PointF>): RecognizedShape? {
        if (points.size < 6) return null
        val bounds = computeBounds(points)
        val w = bounds.width()
        val h = bounds.height()
        val diag = hypot(w, h)
        if (diag < 28f) return null

        val first = points.first()
        val last = points.last()
        val endGap = hypot(last.x - first.x, last.y - first.y)
        val pathLen = computePathLength(points)
        if (pathLen < 24f) return null

        // Check straight line first (open stroke with low perpendicular deviation)
        val chord = endGap.coerceAtLeast(1f)
        if (pathLen / chord <= 1.18f && endGap >= diag * 0.55f) {
            val maxDev = maxPerpendicularDistance(points, first, last)
            if (maxDev <= chord * 0.09f + 10f) {
                return RecognizedShape(ShapeKind.LINE, first.x, first.y, last.x, last.y)
            }
        }

        // Closed / near-closed shapes
        if (endGap <= max(46f, diag * 0.34f) && w >= 20f && h >= 20f) {
            val ellipseErr = computeEllipseNormalizedError(points, bounds)
            val simplified = simplifyClosedPolygon(points, epsilon = diag * 0.075f)
            val vertexCount = simplified.size

            if (ellipseErr < 0.20f && vertexCount >= 5) {
                return RecognizedShape(
                    ShapeKind.CIRCLE,
                    bounds.left,
                    bounds.top,
                    bounds.right,
                    bounds.bottom
                )
            }

            if (vertexCount == 3) {
                return RecognizedShape(
                    ShapeKind.TRIANGLE,
                    bounds.left,
                    bounds.top,
                    bounds.right,
                    bounds.bottom
                )
            }

            if (vertexCount in 4..6 || ellipseErr >= 0.20f) {
                val rectErr = computeRectangleNormalizedError(points, bounds)
                return if (rectErr <= ellipseErr * 1.15f) {
                    RecognizedShape(
                        ShapeKind.RECTANGLE,
                        bounds.left,
                        bounds.top,
                        bounds.right,
                        bounds.bottom
                    )
                } else {
                    RecognizedShape(
                        ShapeKind.CIRCLE,
                        bounds.left,
                        bounds.top,
                        bounds.right,
                        bounds.bottom
                    )
                }
            }
        }
        return null
    }

    fun isScribbleEraseGesture(points: List<PointF>): Boolean {
        if (points.size < 14) return false
        val bounds = computeBounds(points)
        val w = bounds.width()
        val h = bounds.height()
        val maxSide = max(w, h).coerceAtLeast(1f)
        val diag = hypot(w, h).coerceAtLeast(1f)
        val pathLen = computePathLength(points)
        if (pathLen < 160f || pathLen / maxSide < 3.8f || pathLen / diag < 3.0f) return false

        // Resample sparsely to filter micro-jitter and collect sharp direction reversals
        val resampled = resampleByDistance(points, step = 12f)
        if (resampled.size < 6) return false

        var reversals = 0
        val reversalVertexIndices = mutableListOf(0)
        var prevDx = resampled[1].x - resampled[0].x
        var prevDy = resampled[1].y - resampled[0].y
        var prevLen = hypot(prevDx, prevDy)

        for (i in 2 until resampled.size) {
            val dx = resampled[i].x - resampled[i - 1].x
            val dy = resampled[i].y - resampled[i - 1].y
            val len = hypot(dx, dy)
            if (prevLen > 4f && len > 4f) {
                val dot = (prevDx * dx + prevDy * dy) / (prevLen * len)
                if (dot < -0.58f) {
                    reversals++
                    reversalVertexIndices.add(i - 1)
                }
            }
            if (len > 4f) {
                prevDx = dx
                prevDy = dy
                prevLen = len
            }
        }
        reversalVertexIndices.add(resampled.lastIndex)

        if (reversals < 4) return false

        // Distinguish true back-and-forth scribbling over an area from linear left-to-right
        // writing (e.g. cursive "minimum" or "mmmm") along the gesture's primary axis.
        val sweepHoriz = w >= h
        var overlappingFoldSweeps = 0
        var prevSpanMin = Float.NaN
        var prevSpanMax = Float.NaN
        var prevDir = 0f

        for (k in 1 until reversalVertexIndices.size) {
            val a = resampled[reversalVertexIndices[k - 1]]
            val b = resampled[reversalVertexIndices[k]]
            val legMin: Float
            val legMax: Float
            val delta: Float
            if (sweepHoriz) {
                legMin = min(a.x, b.x)
                legMax = max(a.x, b.x)
                delta = b.x - a.x
            } else {
                legMin = min(a.y, b.y)
                legMax = max(a.y, b.y)
                delta = b.y - a.y
            }
            val legSpan = legMax - legMin
            if (legSpan >= maxSide * 0.42f) {
                if (!prevSpanMin.isNaN() && delta * prevDir < 0f) {
                    val overlap = min(legMax, prevSpanMax) - max(legMin, prevSpanMin)
                    if (overlap >= maxSide * 0.35f) {
                        overlappingFoldSweeps++
                    }
                }
                prevSpanMin = legMin
                prevSpanMax = legMax
                prevDir = delta
            }
        }
        if (overlappingFoldSweeps >= 3) return true

        return countNonAdjacentIntersections(resampled) >= 2
    }

    private fun countNonAdjacentIntersections(points: List<PointF>): Int {
        if (points.size < 5) return 0
        var hits = 0
        for (i in 0 until points.size - 3) {
            val a1 = points[i]
            val a2 = points[i + 1]
            for (j in i + 2 until points.size - 1) {
                val b1 = points[j]
                val b2 = points[j + 1]
                if (segmentsProperlyIntersect(a1, a2, b1, b2)) {
                    hits++
                    if (hits >= 2) return hits
                }
            }
        }
        return hits
    }

    private fun segmentsProperlyIntersect(a1: PointF, a2: PointF, b1: PointF, b2: PointF): Boolean {
        val d1 = cross(a1, a2, b1)
        val d2 = cross(a1, a2, b2)
        val d3 = cross(b1, b2, a1)
        val d4 = cross(b1, b2, a2)
        return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
            ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
    }

    private fun cross(o: PointF, a: PointF, b: PointF): Float =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    fun isClosedLassoLoop(points: List<PointF>): Boolean {
        if (points.size < 10) return false
        val bounds = computeBounds(points)
        val diag = hypot(bounds.width(), bounds.height())
        if (diag < 42f) return false
        val gap = hypot(points.last().x - points.first().x, points.last().y - points.first().y)
        return gap <= max(54f, diag * 0.35f)
    }

    fun snapPointToRulerEdge(
        worldX: Float,
        worldY: Float,
        rulerCenterX: Float,
        rulerCenterY: Float,
        rulerAngleDegrees: Float,
        rulerHalfLength: Float = 380f,
        rulerHalfThickness: Float = 36f,
        snapMargin: Float = 34f
    ): PointF? {
        val rad = Math.toRadians(rulerAngleDegrees.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = worldX - rulerCenterX
        val dy = worldY - rulerCenterY

        // Local coordinates along (u) and perpendicular to (v) ruler
        val u = dx * cosA + dy * sinA
        val v = -dx * sinA + dy * cosA

        if (abs(u) > rulerHalfLength + 20f) return null
        val distTop = abs(v - (-rulerHalfThickness))
        val distBottom = abs(v - rulerHalfThickness)
        val snappedV = when {
            distTop <= snapMargin && distTop <= distBottom -> -rulerHalfThickness - 2f
            distBottom <= snapMargin -> rulerHalfThickness + 2f
            else -> return null
        }

        val clampedU = u.coerceIn(-rulerHalfLength, rulerHalfLength)
        val wx = rulerCenterX + clampedU * cosA - snappedV * sinA
        val wy = rulerCenterY + clampedU * sinA + snappedV * cosA
        return PointF(wx, wy)
    }

    fun computeBounds(points: List<PointF>): RectF {
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        for (p in points) {
            left = min(left, p.x)
            top = min(top, p.y)
            right = max(right, p.x)
            bottom = max(bottom, p.y)
        }
        return RectF(left, top, right, bottom)
    }

    private fun computePathLength(points: List<PointF>): Float {
        var total = 0f
        for (i in 1 until points.size) {
            total += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        return total
    }

    private fun maxPerpendicularDistance(points: List<PointF>, a: PointF, b: PointF): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val len = hypot(abx, aby).coerceAtLeast(1f)
        var maxDist = 0f
        for (p in points) {
            val cross = abs((p.x - a.x) * aby - (p.y - a.y) * abx)
            maxDist = max(maxDist, cross / len)
        }
        return maxDist
    }

    private fun computeEllipseNormalizedError(points: List<PointF>, bounds: RectF): Float {
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val rx = (bounds.width() * 0.5f).coerceAtLeast(1f)
        val ry = (bounds.height() * 0.5f).coerceAtLeast(1f)
        var sumErr = 0f
        for (p in points) {
            val nx = (p.x - cx) / rx
            val ny = (p.y - cy) / ry
            val r = sqrt(nx * nx + ny * ny)
            sumErr += abs(r - 1f)
        }
        return sumErr / points.size
    }

    private fun computeRectangleNormalizedError(points: List<PointF>, bounds: RectF): Float {
        val halfW = (bounds.width() * 0.5f).coerceAtLeast(1f)
        val halfH = (bounds.height() * 0.5f).coerceAtLeast(1f)
        val scale = max(halfW, halfH)
        var sumErr = 0f
        for (p in points) {
            val dLeft = abs(p.x - bounds.left)
            val dRight = abs(p.x - bounds.right)
            val dTop = abs(p.y - bounds.top)
            val dBottom = abs(p.y - bounds.bottom)
            val minDist = min(min(dLeft, dRight), min(dTop, dBottom))
            sumErr += minDist / scale
        }
        return sumErr / points.size
    }

    private fun resampleByDistance(points: List<PointF>, step: Float): List<PointF> {
        if (points.isEmpty()) return emptyList()
        val out = mutableListOf(points.first())
        var last = points.first()
        for (i in 1 until points.size) {
            val p = points[i]
            if (hypot(p.x - last.x, p.y - last.y) >= step) {
                out.add(p)
                last = p
            }
        }
        return out
    }

    private fun simplifyClosedPolygon(points: List<PointF>, epsilon: Float): List<PointF> {
        val loop = if (points.size >= 2 && hypot(points.last().x - points.first().x, points.last().y - points.first().y) < epsilon * 0.8f) {
            points.dropLast(1)
        } else {
            points
        }
        if (loop.size < 4) return loop

        // Find antipodal anchor pair (A farthest from loop[0], B farthest from A)
        var idxA = 0
        var maxD0 = -1f
        for (i in loop.indices) {
            val d = hypot(loop[i].x - loop[0].x, loop[i].y - loop[0].y)
            if (d > maxD0) {
                maxD0 = d
                idxA = i
            }
        }
        var idxB = 0
        var maxDA = -1f
        for (i in loop.indices) {
            val d = hypot(loop[i].x - loop[idxA].x, loop[i].y - loop[idxA].y)
            if (d > maxDA) {
                maxDA = d
                idxB = i
            }
        }
        val lo = min(idxA, idxB)
        val hi = max(idxA, idxB)
        if (lo == hi) return loop

        val half1 = loop.subList(lo, hi + 1)
        val half2 = loop.subList(hi, loop.size) + loop.subList(0, lo + 1)

        val sim1 = douglasPeucker(half1, epsilon)
        val sim2 = douglasPeucker(half2, epsilon)
        val merged = (sim1.dropLast(1) + sim2.dropLast(1)).toMutableList()

        // Remove near-duplicate or nearly-collinear vertices on the closed ring
        val minEdge = epsilon * 1.1f
        var changed = true
        while (changed && merged.size > 3) {
            changed = false
            for (i in merged.indices) {
                val prev = merged[(i - 1 + merged.size) % merged.size]
                val cur = merged[i]
                val next = merged[(i + 1) % merged.size]
                if (hypot(cur.x - prev.x, cur.y - prev.y) < minEdge) {
                    merged.removeAt(i)
                    changed = true
                    break
                }
                val abx = next.x - prev.x
                val aby = next.y - prev.y
                val len = hypot(abx, aby).coerceAtLeast(1e-5f)
                val distToChord = abs((cur.x - prev.x) * aby - (cur.y - prev.y) * abx) / len
                if (distToChord < epsilon * 0.75f) {
                    merged.removeAt(i)
                    changed = true
                    break
                }
            }
        }
        return merged
    }

    private fun douglasPeucker(points: List<PointF>, epsilon: Float): List<PointF> {
        if (points.size <= 2) return points
        val first = points.first()
        val last = points.last()
        var maxDist = 0f
        var idx = 0
        val abx = last.x - first.x
        val aby = last.y - first.y
        val len = hypot(abx, aby).coerceAtLeast(1e-5f)

        for (i in 1 until points.lastIndex) {
            val p = points[i]
            val d = abs((p.x - first.x) * aby - (p.y - first.y) * abx) / len
            if (d > maxDist) {
                maxDist = d
                idx = i
            }
        }
        return if (maxDist > epsilon) {
            val left = douglasPeucker(points.subList(0, idx + 1), epsilon)
            val right = douglasPeucker(points.subList(idx, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }
}
