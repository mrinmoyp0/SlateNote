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
}
