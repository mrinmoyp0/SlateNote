package com.slatenote.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VeloLiquidGlassSurfaceTest {

    @Test
    fun drawOuterLiquidGlassShadow_keepsInteriorCleanAndDrawsOuterHaloOnly() {
        val paperArgb = 0xFFFFFDF5.toInt()
        val bmp = Bitmap.createBitmap(440, 120, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(paperArgb)

        val canvas = ComposeCanvas(Canvas(bmp))
        val drawScope = CanvasDrawScope()
        val pillLeft = 40f
        val pillTop = 24f
        val pillSize = Size(360f, 56f)

        canvas.save()
        canvas.translate(pillLeft, pillTop)
        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = pillSize
        ) {
            drawOuterLiquidGlassShadow(
                shape = RoundedCornerShape(22.dp),
                preset = VeloThemes.StudioEmerald,
                shadowElevation = 12.dp
            )
        }
        canvas.restore()

        // Interior of the pill must remain 100% untouched (no muddy grey bleed or horizontal band)
        for (x in listOf(70, 150, 220, 300, 370)) {
            for (y in 26..78) {
                assertThat(bmp.getPixel(x, y)).isEqualTo(paperArgb)
            }
        }

        // Directly below the bottom rim (outside the pill), soft shadow should subtly darken cream paper
        val belowPixel = bmp.getPixel(220, 82)
        assertThat(belowPixel).isNotEqualTo(paperArgb)
        assertThat((belowPixel ushr 24) and 0xFF).isEqualTo(0xFF)
        bmp.recycle()
    }

    @Test
    fun resolveWithContext_handlesSystemDynamicThemeWithoutError() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val lightPreset = VeloThemes.resolveWithContext(context, VeloThemes.SystemDynamicFallback.id, isSystemDark = false)
        val darkPreset = VeloThemes.resolveWithContext(context, VeloThemes.SystemDynamicFallback.id, isSystemDark = true)

        assertThat(lightPreset.id).isEqualTo("system-you")
        assertThat(lightPreset.isDark).isFalse()
        assertThat(darkPreset.id).isEqualTo("system-you")
        assertThat(darkPreset.isDark).isTrue()
    }
}
