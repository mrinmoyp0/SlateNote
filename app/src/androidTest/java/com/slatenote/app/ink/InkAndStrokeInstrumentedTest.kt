package com.slatenote.app.ink

import android.graphics.PointF
import androidx.ink.brush.InputToolType
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.ShapeKind
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI

/**
 * Instrumented test exercising Jetpack Ink's native JNI library (`androidx.ink`) on an Android
 * runtime (emulator or Moto Pad 70 Pro).
 */
@RunWith(AndroidJUnit4::class)
class InkAndStrokeInstrumentedTest {

    @Test
    fun stylusStrokeInput_withNegativeMotionEventOrientation_succeedsNatively() {
        val brush = BrushFactory.createBrush(PenStyle.PRESSURE_PEN, 0xFF1D4ED8, 6f)
        val batch = MutableStrokeInputBatch()
        val rawOrientations = floatArrayOf(
            -PI.toFloat(),
            -2.4f,
            -1.4f,
            -0.01f,
            0f,
            1.2f,
            PI.toFloat(),
            Float.NaN
        )
        val rawTilts = floatArrayOf(-0.5f, -0.0f, 0.25f, 0.8f, 1.9f, Float.NaN)
        rawOrientations.forEachIndexed { i, rawOrient ->
            val rawTilt = rawTilts[i % rawTilts.size]
            val input = StrokeInput.create(
                x = 24f + i * 16f,
                y = 48f + i * 8f,
                elapsedTimeMillis = i * 8L,
                toolType = InputToolType.STYLUS,
                strokeUnitLengthCm = 0.01f,
                pressure = BrushFactory.mapStylusPressure(0.15f + i * 0.1f, PressureSensitivity.NATURAL),
                tiltRadians = InkGeometryUtils.normalizeMotionTilt(rawTilt),
                orientationRadians = InkGeometryUtils.normalizeMotionOrientation(rawOrient)
            )
            batch.add(input)
        }
        val stroke = Stroke(brush, batch)
        assertThat(stroke.inputs.size).isEqualTo(rawOrientations.size)
        val clipped = InkGeometryUtils.clipStrokeToPageBounds(stroke, 120f, 120f, inset = 2f)
        assertThat(clipped).isNotEmpty()
    }

    @Test
    fun brushFactory_createsShapeEncodeDecodeRoundTripAndIntersects() {
        val brush = BrushFactory.createBrush(PenStyle.PRESSURE_PEN, 0xFF1D4ED8, 6f)
        val stroke = InkGeometryUtils.createShapeStroke(
            kind = ShapeKind.RECTANGLE,
            startX = 100f,
            startY = 100f,
            endX = 300f,
            endY = 260f,
            brush = brush
        )
        assertThat(stroke).isNotNull()
        val s = stroke!!

        val serialized = BrushFactory.encodeStroke(
            id = "s-1",
            stroke = s,
            penStyleOverride = PenStyle.PRESSURE_PEN,
            rawColorArgbOverride = 0xFF1D4ED8
        )
        val restored = BrushFactory.decodeStroke(serialized)
        assertThat(restored).isNotNull()
        assertThat(restored!!.inputs.size).isEqualTo(s.inputs.size)

        assertThat(
            InkGeometryUtils.strokeIntersectsEraser(restored, 90f, 100f, 140f, 100f, 12f)
        ).isTrue()
        assertThat(
            InkGeometryUtils.strokeIntersectsEraser(restored, 500f, 500f, 560f, 560f, 12f)
        ).isFalse()

        val lasso = listOf(
            PointF(50f, 50f),
            PointF(350f, 50f),
            PointF(350f, 320f),
            PointF(50f, 320f)
        )
        assertThat(InkGeometryUtils.strokeInsideLasso(restored, lasso)).isTrue()

        val moved = InkGeometryUtils.transformStroke(restored, dx = 400f, dy = 400f)
        assertThat(InkGeometryUtils.strokeInsideLasso(moved, lasso)).isFalse()

        val softBrush = BrushFactory.createBrush(PenStyle.PRESSURE_PEN, 0xFF0F172A, 6f)
        val crossBorder = InkGeometryUtils.createShapeStroke(ShapeKind.LINE, -40f, 50f, 200f, 50f, softBrush)!!
        val clipped = InkGeometryUtils.clipStrokeToPageBounds(crossBorder, 100f, 100f, inset = 1.5f)
        assertThat(clipped).hasSize(1)
        val clippedBox = clipped.first().shape.computeBoundingBox()!!
        assertThat(clippedBox.xMin).isAtLeast(1.4f)
        assertThat(clippedBox.xMax).isAtMost(98.6f)
    }
}
