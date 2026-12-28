package com.slatenote.app.ink

import android.graphics.PointF
import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.ShapeKind
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class ShapeAndGestureRecognizerTest {

    @Test
    fun recognizeDrawAndHoldShape_recognizesLineCircleRectangleAndTriangle() {
        // Straight line
        val linePts = (0..15).map { PointF(100f + it * 20f, 120f + it * 4f) }
        val lineRes = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(linePts)
        assertThat(lineRes?.kind).isEqualTo(ShapeKind.LINE)

        // Circle
        val circlePts = (0..40).map { i ->
            val a = 2.0 * PI * i / 40.0
            PointF(300f + (100f * cos(a)).toFloat(), 300f + (100f * sin(a)).toFloat())
        }
        val circleRes = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(circlePts)
        assertThat(circleRes?.kind).isEqualTo(ShapeKind.CIRCLE)

        // Rectangle
        val rectPts = mutableListOf<PointF>().apply {
            for (i in 0..8) add(PointF(100f + i * 25f, 100f))
            for (i in 1..8) add(PointF(300f, 100f + i * 20f))
            for (i in 1..8) add(PointF(300f - i * 25f, 260f))
            for (i in 1..8) add(PointF(100f, 260f - i * 20f))
        }
        val rectRes = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(rectPts)
        assertThat(rectRes?.kind).isEqualTo(ShapeKind.RECTANGLE)

        // Triangle
        val triPts = mutableListOf<PointF>().apply {
            for (i in 0..8) add(PointF(200f + i * 12.5f, 100f + i * 20f))
            for (i in 1..8) add(PointF(300f - i * 25f, 260f))
            for (i in 1..8) add(PointF(100f + i * 12.5f, 260f - i * 20f))
        }
        val triRes = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(triPts)
        assertThat(triRes?.kind).isEqualTo(ShapeKind.TRIANGLE)
    }

    @Test
    fun isScribbleEraseGesture_detectsScribblesAndIgnoresNormalHandwriting() {
        // Horizontal back-and-forth zig-zag scribble
        val scribble = mutableListOf<PointF>()
        for (i in 0..10) {
            val x = if (i % 2 == 0) 100f else 220f
            val y = 100f + i * 6f
            scribble.add(PointF(x, y))
            scribble.add(PointF((x + 160f) * 0.5f, y + 3f))
        }
        assertThat(ShapeAndGestureRecognizer.isScribbleEraseGesture(scribble)).isTrue()

        // Vertical compact scribble over a single character/word
        val verticalScribble = mutableListOf<PointF>()
        for (i in 0..8) {
            val x = 200f + i * 4f
            val y = if (i % 2 == 0) 100f else 240f
            verticalScribble.add(PointF(x, y))
            verticalScribble.add(PointF(x + 2f, (y + 170f) * 0.5f))
        }
        assertThat(ShapeAndGestureRecognizer.isScribbleEraseGesture(verticalScribble)).isTrue()

        // Smooth single line
        val smoothLine = (0..15).map { PointF(100f + it * 20f, 100f) }
        assertThat(ShapeAndGestureRecognizer.isScribbleEraseGesture(smoothLine)).isFalse()

        // Connected left-to-right handwriting ("mmmm" / cursive "minimum") must NOT erase
        val cursiveWord = mutableListOf<PointF>()
        for (i in 0..9) {
            val baseX = 100f + i * 22f
            cursiveWord.add(PointF(baseX, 160f))
            cursiveWord.add(PointF(baseX + 7f, 130f))
            cursiveWord.add(PointF(baseX + 14f, 108f))
            cursiveWord.add(PointF(baseX + 19f, 145f))
        }
        assertThat(ShapeAndGestureRecognizer.isScribbleEraseGesture(cursiveWord)).isFalse()

        // Single printed letter 'W' must NOT trigger scribble erase
        val letterW = listOf(
            PointF(100f, 100f), PointF(106f, 135f), PointF(112f, 170f),
            PointF(122f, 142f), PointF(132f, 118f),
            PointF(142f, 145f), PointF(152f, 170f),
            PointF(162f, 135f), PointF(170f, 100f)
        )
        assertThat(ShapeAndGestureRecognizer.isScribbleEraseGesture(letterW)).isFalse()
    }

    @Test
    fun isClosedLassoLoop_and_snapPointToRulerEdge_workAccurately() {
        val loop = (0..24).map { i ->
            val a = 2.0 * PI * i / 24.0
            PointF(400f + (80f * cos(a)).toFloat(), 400f + (80f * sin(a)).toFloat())
        }
        assertThat(ShapeAndGestureRecognizer.isClosedLassoLoop(loop)).isTrue()

        // Horizontal ruler centered at (500, 500), halfThickness = 36 => top edge y = 464
        val snapped = ShapeAndGestureRecognizer.snapPointToRulerEdge(
            worldX = 540f,
            worldY = 472f,
            rulerCenterX = 500f,
            rulerCenterY = 500f,
            rulerAngleDegrees = 0f,
            rulerHalfLength = 300f,
            rulerHalfThickness = 36f,
            snapMargin = 30f
        )
        assertThat(snapped).isNotNull()
        assertThat(snapped!!.x).isWithin(0.1f).of(540f)
        assertThat(snapped.y).isWithin(0.1f).of(462f)

        val farAway = ShapeAndGestureRecognizer.snapPointToRulerEdge(
            worldX = 540f,
            worldY = 200f,
            rulerCenterX = 500f,
            rulerCenterY = 500f,
            rulerAngleDegrees = 0f
        )
        assertThat(farAway).isNull()
    }
}
