package com.slatenote.app.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PointF
import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.ui.canvas.PaperTemplateRenderer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InkGeometryPureTest {

    @Test
    fun pointInPolygon_detectsInsideAndOutsideCorrectly() {
        val square = listOf(
            PointF(10f, 10f),
            PointF(100f, 10f),
            PointF(100f, 100f),
            PointF(10f, 100f)
        )
        assertThat(InkGeometryUtils.isPointInPolygon(50f, 50f, square)).isTrue()
        assertThat(InkGeometryUtils.isPointInPolygon(5f, 50f, square)).isFalse()
        assertThat(InkGeometryUtils.isPointInPolygon(120f, 80f, square)).isFalse()
    }

    @Test
    fun paperTemplateRenderer_rendersAllTemplatesWithoutException() {
        val bmp = Bitmap.createBitmap(310, 440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        for (color in PaperColor.entries) {
            for (tpl in PaperTemplate.entries) {
                PaperTemplateRenderer.drawPageBackground(canvas, 1240f, 1754f, color, tpl)
            }
        }
        bmp.recycle()
    }

    @Test
    fun clipSamplesToRect_clipsCrossingAndExcursionRunsStrictlyInsidePageBorders() {
        val samples = listOf(
            ClippedSample(50f, 50f, 0L, 0.4f, 0.1f, 0f),
            ClippedSample(150f, 50f, 10L, 0.5f, 0.1f, 0f),
            ClippedSample(150f, 80f, 20L, 0.6f, 0.1f, 0f),
            ClippedSample(50f, 80f, 30L, 0.7f, 0.1f, 0f)
        )
        val clipped = InkGeometryUtils.clipSamplesToRect(samples, minX = 0f, minY = 0f, maxX = 100f, maxY = 100f)
        assertThat(clipped).hasSize(2)
        for (run in clipped) {
            for (pt in run) {
                assertThat(pt.x).isAtLeast(0f)
                assertThat(pt.x).isAtMost(100f)
                assertThat(pt.y).isAtLeast(0f)
                assertThat(pt.y).isAtMost(100f)
            }
        }
        assertThat(clipped[0].last().x).isWithin(0.01f).of(100f)
        assertThat(clipped[1].first().x).isWithin(0.01f).of(100f)

        val completelyOutside = InkGeometryUtils.clipSamplesToRect(
            listOf(ClippedSample(-50f, 10f, 0L, 0.5f, 0f, 0f), ClippedSample(-10f, 40f, 10L, 0.5f, 0f, 0f)),
            0f, 0f, 100f, 100f
        )
        assertThat(completelyOutside).isEmpty()
    }

    @Test
    fun normalizeMotionOrientationAndTilt_alwaysStayInValidJetpackInkBounds() {
        val twoPi = (2.0 * Math.PI).toFloat()
        for (raw in listOf(-Math.PI.toFloat(), -1.5f, -0.01f, -0.0f, 0f, 1.2f, Math.PI.toFloat(), 5.9f)) {
            val norm = InkGeometryUtils.normalizeMotionOrientation(raw)
            assertThat(norm).isAtLeast(0f)
            assertThat(norm).isLessThan(twoPi)
        }
        assertThat(InkGeometryUtils.normalizeMotionOrientation(Float.NaN)).isEqualTo(-1f)
        assertThat(InkGeometryUtils.normalizeMotionTilt(-0.5f)).isEqualTo(-1f)
        assertThat(InkGeometryUtils.normalizeMotionTilt(0.4f)).isWithin(0.001f).of(0.4f)
        assertThat(InkGeometryUtils.normalizeMotionTilt(3.0f)).isAtMost((Math.PI * 0.5).toFloat())
    }
}
