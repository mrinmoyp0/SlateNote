package com.slatenote.app.ink

import android.graphics.PointF
import android.graphics.RectF
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.ImmutableBox
import androidx.ink.geometry.ImmutableSegment
import androidx.ink.geometry.ImmutableVec
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.ShapeKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class ClippedSample(
    val x: Float,
    val y: Float,
    val elapsedTimeMillis: Long,
    val pressure: Float,
    val tiltRadians: Float,
    val orientationRadians: Float
)

/**
 * Pure geometric helpers built on top of `androidx.ink.geometry` for exact mesh erasing,
 * page-border Liang-Barsky stroke clipping, freeform lasso selection, translation/scaling,
 * and vector-backed shape generation.
 */
object InkGeometryUtils {

    /**
     * Converts Android [android.view.MotionEvent] orientation ([-PI, PI], 0 = up) into Jetpack Ink
     * [StrokeInput.orientationRadians] ([0, 2*PI), 0 = right), matching Jetpack Ink's internal
     * StrokeInputPool conversion while preventing native IllegalArgumentException on negative inputs.
     */
    fun normalizeMotionOrientation(rawOrientation: Float): Float {
        if (!rawOrientation.isFinite()) return StrokeInput.NO_ORIENTATION
        val twoPi = (2.0 * PI).toFloat()
        val maxValid = twoPi - 0.0002f
        val shifted = rawOrientation + (2.5f * PI.toFloat())
        var mod = shifted % twoPi
        if (mod < 0f) mod += twoPi
        return mod.coerceIn(0f, maxValid)
    }

    /**
     * Normalizes Android stylus tilt into [0, PI/2] for Jetpack Ink [StrokeInput.tiltRadians],
     * eliminating negative zeros or out-of-range values that trigger native rejections.
     */
    fun normalizeMotionTilt(rawTilt: Float): Float {
        if (!rawTilt.isFinite() || rawTilt < 0f) return StrokeInput.NO_TILT
        val halfPi = (PI * 0.5).toFloat()
        return if (rawTilt == 0f) 0f else rawTilt.coerceIn(0f, halfPi)
    }

    /**
     * Clips a sequence of stroke samples against `[minX..maxX, minY..maxY]` using Liang-Barsky,
     * splitting any excursion outside the page into contiguous interior segments so writing never
     * extends past page borders.
     */
    fun clipSamplesToRect(
        samples: List<ClippedSample>,
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float
    ): List<List<ClippedSample>> {
        if (samples.isEmpty()) return emptyList()
        if (samples.size == 1) {
            val s = samples[0]
            return if (s.x in minX..maxX && s.y in minY..maxY) listOf(samples) else emptyList()
        }

        val runs = mutableListOf<MutableList<ClippedSample>>()
        var currentRun: MutableList<ClippedSample>? = null

        for (i in 0 until samples.lastIndex) {
            val a = samples[i]
            val b = samples[i + 1]
            val seg = clipSegmentLiangBarsky(a, b, minX, minY, maxX, maxY)
            if (seg == null) {
                if (currentRun != null && currentRun.size >= 2) {
                    runs.add(currentRun)
                }
                currentRun = null
                continue
            }
            val (ca, cb) = seg
            if (currentRun == null) {
                currentRun = mutableListOf(ca, cb)
            } else {
                val last = currentRun.last()
                if (hypot(ca.x - last.x, ca.y - last.y) > 0.5f) {
                    if (currentRun.size >= 2) runs.add(currentRun)
                    currentRun = mutableListOf(ca, cb)
                } else {
                    currentRun.add(cb)
                }
            }
        }
        if (currentRun != null && currentRun.size >= 2) {
            runs.add(currentRun)
        } else if (runs.isEmpty()) {
            // Single-point tap inside page remains valid
            val first = samples.firstOrNull { it.x in minX..maxX && it.y in minY..maxY }
            if (first != null) {
                runs.add(mutableListOf(first))
            }
        }
        return runs
    }

    private fun clipSegmentLiangBarsky(
        a: ClippedSample,
        b: ClippedSample,
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float
    ): Pair<ClippedSample, ClippedSample>? {
        val dx = b.x - a.x
        val dy = b.y - a.y
        var t0 = 0f
        var t1 = 1f

        val p = floatArrayOf(-dx, dx, -dy, dy)
        val q = floatArrayOf(a.x - minX, maxX - a.x, a.y - minY, maxY - a.y)

        for (k in 0 until 4) {
            if (p[k] == 0f) {
                if (q[k] < 0f) return null
            } else {
                val t = q[k] / p[k]
                if (p[k] < 0f) {
                    if (t > t1) return null
                    if (t > t0) t0 = t
                } else {
                    if (t < t0) return null
                    if (t < t1) t1 = t
                }
            }
        }
        return lerpSample(a, b, t0) to lerpSample(a, b, t1)
    }

    private fun lerpSample(a: ClippedSample, b: ClippedSample, t: Float): ClippedSample {
        if (t <= 0f) return a
        if (t >= 1f) return b
        return ClippedSample(
            x = a.x + (b.x - a.x) * t,
            y = a.y + (b.y - a.y) * t,
            elapsedTimeMillis = a.elapsedTimeMillis + ((b.elapsedTimeMillis - a.elapsedTimeMillis) * t).toLong(),
            pressure = if (a.pressure >= 0f && b.pressure >= 0f) a.pressure + (b.pressure - a.pressure) * t else a.pressure,
            tiltRadians = if (a.tiltRadians >= 0f && b.tiltRadians >= 0f) a.tiltRadians + (b.tiltRadians - a.tiltRadians) * t else a.tiltRadians,
            orientationRadians = a.orientationRadians
        )
    }

    /**
     * Clips a native Jetpack Ink [Stroke] to `[inset..width - inset, inset..height - inset]`.
     * Fast path returns `[stroke]` unchanged when its bounding box already sits completely inside.
     */
    fun clipStrokeToPageBounds(
        stroke: Stroke,
        pageWidth: Float,
        pageHeight: Float,
        inset: Float = 2f
    ): List<Stroke> {
        val box = stroke.shape.computeBoundingBox()
        val minX = inset
        val minY = inset
        val maxX = (pageWidth - inset).coerceAtLeast(minX + 4f)
        val maxY = (pageHeight - inset).coerceAtLeast(minY + 4f)

        if (box != null && box.xMin >= minX && box.xMax <= maxX && box.yMin >= minY && box.yMax <= maxY) {
            return listOf(stroke)
        }

        val count = stroke.inputs.size
        if (count == 0) return emptyList()
        val scratch = StrokeInput()
        val hasPressure = stroke.inputs.hasPressure()
        val hasTilt = stroke.inputs.hasTilt()
        val hasOrientation = stroke.inputs.hasOrientation()
        val toolType = stroke.inputs.getToolType()
        val rawUnitCm = stroke.inputs.getStrokeUnitLengthCm()
        val unitCm = if (rawUnitCm.isFinite() && rawUnitCm > 0f) rawUnitCm else StrokeInput.NO_STROKE_UNIT_LENGTH

        val rawSamples = ArrayList<ClippedSample>(count)
        for (i in 0 until count) {
            stroke.inputs.populate(i, scratch)
            rawSamples.add(
                ClippedSample(
                    x = scratch.x,
                    y = scratch.y,
                    elapsedTimeMillis = scratch.elapsedTimeMillis,
                    pressure = if (hasPressure) scratch.pressure.coerceIn(0f, 1f) else StrokeInput.NO_PRESSURE,
                    tiltRadians = if (hasTilt) normalizeMotionTilt(scratch.tiltRadians) else StrokeInput.NO_TILT,
                    orientationRadians = if (hasOrientation) scratch.orientationRadians else StrokeInput.NO_ORIENTATION
                )
            )
        }

        val clippedRuns = clipSamplesToRect(rawSamples, minX, minY, maxX, maxY)
        if (clippedRuns.isEmpty()) return emptyList()

        return clippedRuns.mapNotNull { run ->
            val batch = MutableStrokeInputBatch()
            var lastTime = -1L
            for (pt in run) {
                val t = if (pt.elapsedTimeMillis <= lastTime) lastTime + 1L else pt.elapsedTimeMillis
                lastTime = t
                runCatching {
                    batch.add(
                        type = toolType,
                        x = pt.x,
                        y = pt.y,
                        elapsedTimeMillis = t,
                        strokeUnitLengthCm = unitCm,
                        pressure = pt.pressure,
                        tiltRadians = pt.tiltRadians,
                        orientationRadians = pt.orientationRadians
                    )
                }
            }
            if (batch.size >= 1) Stroke(stroke.brush, batch) else null
        }
    }

    fun strokeIntersectsEraser(
        stroke: Stroke,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        eraserRadius: Float
    ): Boolean {
        val bounds = stroke.shape.computeBoundingBox() ?: return false
        val minEraseX = min(x1, x2) - eraserRadius
        val maxEraseX = max(x1, x2) + eraserRadius
        val minEraseY = min(y1, y2) - eraserRadius
        val maxEraseY = max(y1, y2) + eraserRadius
        if (bounds.xMax < minEraseX || bounds.xMin > maxEraseX ||
            bounds.yMax < minEraseY || bounds.yMin > maxEraseY
        ) {
            return false
        }

        val segment = ImmutableSegment(ImmutableVec(x1, y1), ImmutableVec(x2, y2))
        if (segment.intersects(stroke.shape, AffineTransform.IDENTITY)) {
            return true
        }

        val dist = hypot(x2 - x1, y2 - y1)
        val steps = max(1, (dist / (eraserRadius * 0.6f).coerceAtLeast(4f)).toInt())
        val boxSide = eraserRadius * 2f
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val px = x1 + (x2 - x1) * t
            val py = y1 + (y2 - y1) * t
            val probe = ImmutableBox.fromCenterAndDimensions(
                ImmutableVec(px, py),
                boxSide,
                boxSide
            )
            if (probe.intersects(stroke.shape, AffineTransform.IDENTITY)) {
                return true
            }
        }
        return false
    }

    fun computeStrokeBounds(stroke: Stroke): RectF? {
        val box = stroke.shape.computeBoundingBox() ?: return null
        return RectF(box.xMin, box.yMin, box.xMax, box.yMax)
    }

    fun computeCombinedBounds(strokes: List<Stroke>): RectF? {
        if (strokes.isEmpty()) return null
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        for (s in strokes) {
            val b = s.shape.computeBoundingBox() ?: continue
            left = min(left, b.xMin)
            top = min(top, b.yMin)
            right = max(right, b.xMax)
            bottom = max(bottom, b.yMax)
        }
        return if (left.isFinite()) RectF(left, top, right, bottom) else null
    }

    fun strokeInsideLasso(stroke: Stroke, polygon: List<PointF>): Boolean {
        if (polygon.size < 3) return false
        val polyBounds = polygonBounds(polygon)
        val strokeBox = stroke.shape.computeBoundingBox() ?: return false
        if (strokeBox.xMax < polyBounds.left || strokeBox.xMin > polyBounds.right ||
            strokeBox.yMax < polyBounds.top || strokeBox.yMin > polyBounds.bottom
        ) {
            return false
        }

        val count = stroke.inputs.size
        if (count == 0) return false
        val scratch = StrokeInput()
        val sampleStride = max(1, count / 24)
        var sampled = 0
        var inside = 0
        var idx = 0
        while (idx < count) {
            stroke.inputs.populate(idx, scratch)
            sampled++
            if (isPointInPolygon(scratch.x, scratch.y, polygon)) {
                inside++
            }
            idx += sampleStride
        }
        if (idx - sampleStride != count - 1) {
            stroke.inputs.populate(count - 1, scratch)
            sampled++
            if (isPointInPolygon(scratch.x, scratch.y, polygon)) {
                inside++
            }
        }
        return inside > 0 && inside * 2 >= sampled
    }

    fun isPointInPolygon(x: Float, y: Float, polygon: List<PointF>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun polygonBounds(polygon: List<PointF>): RectF {
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        for (p in polygon) {
            left = min(left, p.x)
            top = min(top, p.y)
            right = max(right, p.x)
            bottom = max(bottom, p.y)
        }
        return RectF(left, top, right, bottom)
    }

    fun transformStroke(
        stroke: Stroke,
        dx: Float,
        dy: Float,
        scale: Float = 1f,
        pivotX: Float = 0f,
        pivotY: Float = 0f
    ): Stroke {
        val count = stroke.inputs.size
        if (count == 0) return stroke
        val batch = MutableStrokeInputBatch()
        val scratch = StrokeInput()
        val toolType = stroke.inputs.getToolType()
        val unitCm = stroke.inputs.getStrokeUnitLengthCm()
        val hasPressure = stroke.inputs.hasPressure()
        val hasTilt = stroke.inputs.hasTilt()
        val hasOrientation = stroke.inputs.hasOrientation()

        for (i in 0 until count) {
            stroke.inputs.populate(i, scratch)
            val nx = pivotX + (scratch.x - pivotX) * scale + dx
            val ny = pivotY + (scratch.y - pivotY) * scale + dy
            batch.add(
                type = toolType,
                x = nx,
                y = ny,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                strokeUnitLengthCm = unitCm,
                pressure = if (hasPressure) scratch.pressure else StrokeInput.NO_PRESSURE,
                tiltRadians = if (hasTilt) scratch.tiltRadians else StrokeInput.NO_TILT,
                orientationRadians = if (hasOrientation) scratch.orientationRadians else StrokeInput.NO_ORIENTATION
            )
        }

        val targetBrush = if (scale != 1f) {
            val newSize = (stroke.brush.size * scale).coerceAtLeast(0.5f)
            val newEpsilon = BrushFactory.computeEpsilon(newSize)
            stroke.brush.copy(size = newSize, epsilon = newEpsilon)
        } else {
            stroke.brush
        }
        return Stroke(targetBrush, batch)
    }

    fun recolorStroke(
        stroke: Stroke,
        penStyle: PenStyle,
        colorArgb: Long
    ): Stroke {
        val nextBrush = BrushFactory.createBrush(penStyle, colorArgb, stroke.brush.size)
        return stroke.copy(nextBrush)
    }

    fun createShapeStroke(
        kind: ShapeKind,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        brush: Brush
    ): Stroke? {
        val dist = hypot(endX - startX, endY - startY)
        if (dist < 6f) return null

        val points = mutableListOf<PointF>()
        when (kind) {
            ShapeKind.LINE -> {
                appendLinePoints(points, startX, startY, endX, endY, steps = max(8, (dist / 16f).toInt()))
            }

            ShapeKind.ARROW -> {
                appendLinePoints(points, startX, startY, endX, endY, steps = max(8, (dist / 16f).toInt()))
                val angle = atan2((endY - startY).toDouble(), (endX - startX).toDouble())
                val headLen = (dist * 0.22f).coerceIn(18f, 44f)
                val wingAngle = 0.52
                val w1x = endX - (headLen * cos(angle - wingAngle)).toFloat()
                val w1y = endY - (headLen * sin(angle - wingAngle)).toFloat()
                val w2x = endX - (headLen * cos(angle + wingAngle)).toFloat()
                val w2y = endY - (headLen * sin(angle + wingAngle)).toFloat()
                appendLinePoints(points, endX, endY, w1x, w1y, steps = 5, skipFirst = true)
                appendLinePoints(points, w1x, w1y, endX, endY, steps = 4, skipFirst = true)
                appendLinePoints(points, endX, endY, w2x, w2y, steps = 5, skipFirst = true)
            }

            ShapeKind.RECTANGLE -> {
                val left = min(startX, endX)
                val right = max(startX, endX)
                val top = min(startY, endY)
                val bottom = max(startY, endY)
                if (right - left < 4f || bottom - top < 4f) return null
                val hSteps = max(6, ((right - left) / 18f).toInt())
                val vSteps = max(6, ((bottom - top) / 18f).toInt())
                appendLinePoints(points, left, top, right, top, hSteps)
                appendLinePoints(points, right, top, right, bottom, vSteps, skipFirst = true)
                appendLinePoints(points, right, bottom, left, bottom, hSteps, skipFirst = true)
                appendLinePoints(points, left, bottom, left, top, vSteps, skipFirst = true)
            }

            ShapeKind.CIRCLE -> {
                val cx = (startX + endX) / 2f
                val cy = (startY + endY) / 2f
                val rx = kotlin.math.abs(endX - startX) / 2f
                val ry = kotlin.math.abs(endY - startY) / 2f
                if (rx < 3f || ry < 3f) return null
                val segments = 56
                for (i in 0..segments) {
                    val theta = (2.0 * PI * i) / segments
                    points.add(
                        PointF(
                            cx + (rx * cos(theta)).toFloat(),
                            cy + (ry * sin(theta)).toFloat()
                        )
                    )
                }
            }

            ShapeKind.TRIANGLE -> {
                val left = min(startX, endX)
                val right = max(startX, endX)
                val top = min(startY, endY)
                val bottom = max(startY, endY)
                if (right - left < 6f || bottom - top < 6f) return null
                val topX = (left + right) / 2f
                val edgeSteps = max(6, ((right - left) / 16f).toInt())
                appendLinePoints(points, topX, top, right, bottom, edgeSteps)
                appendLinePoints(points, right, bottom, left, bottom, edgeSteps, skipFirst = true)
                appendLinePoints(points, left, bottom, topX, top, edgeSteps, skipFirst = true)
            }
        }

        if (points.size < 2) return null
        val batch = MutableStrokeInputBatch()
        var t = 0L
        var prevX = Float.NaN
        var prevY = Float.NaN
        for (p in points) {
            if (p.x == prevX && p.y == prevY) continue
            batch.add(
                type = InputToolType.STYLUS,
                x = p.x,
                y = p.y,
                elapsedTimeMillis = t,
                pressure = 0.5f
            )
            prevX = p.x
            prevY = p.y
            t += 10L
        }
        return if (batch.size >= 2) Stroke(brush, batch) else null
    }

    private fun appendLinePoints(
        out: MutableList<PointF>,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        steps: Int,
        skipFirst: Boolean = false
    ) {
        val safeSteps = max(1, steps)
        val startIdx = if (skipFirst) 1 else 0
        for (i in startIdx..safeSteps) {
            val f = i.toFloat() / safeSteps.toFloat()
            out.add(PointF(x1 + (x2 - x1) * f, y1 + (y2 - y1) * f))
        }
    }
}
