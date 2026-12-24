package com.slatenote.app.ink

import android.util.Base64
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.storage.decode
import androidx.ink.storage.encode
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInputBatch
import com.slatenote.app.model.DEFAULT_LAYER_ID
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.SerializedStroke
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Maps SlateNote pen presets and colors onto Jetpack Ink's native [StockBrushes] and handles
 * compact gzipped protobuf serialization via `androidx.ink.storage`.
 */
object BrushFactory {

    private const val HIGHLIGHTER_ALPHA = 0x62

    fun brushFamilyFor(penStyle: PenStyle): BrushFamily = when (penStyle) {
        PenStyle.PRESSURE_PEN -> StockBrushes.pressurePen()
        PenStyle.BALLPOINT_PEN -> StockBrushes.marker()
        PenStyle.HIGHLIGHTER -> StockBrushes.highlighter(SelfOverlap.DISCARD)
        PenStyle.DASHED_PEN -> StockBrushes.dashedLine()
    }

    fun effectiveColorInt(penStyle: PenStyle, colorArgb: Long): Int {
        val raw = colorArgb.toInt()
        return if (penStyle == PenStyle.HIGHLIGHTER) {
            val alpha = (raw ushr 24) and 0xFF
            if (alpha >= 0xF0) {
                (HIGHLIGHTER_ALPHA shl 24) or (raw and 0x00FFFFFF)
            } else {
                raw
            }
        } else {
            raw
        }
    }

    fun computeEpsilon(size: Float): Float =
        (size * 0.04f).coerceIn(0.05f, 0.25f).coerceAtMost(size * 0.5f)

    fun createBrush(penStyle: PenStyle, colorArgb: Long, size: Float): Brush {
        val safeSize = size.coerceAtLeast(0.5f)
        val epsilon = computeEpsilon(safeSize)
        return Brush.createWithColorIntArgb(
            family = brushFamilyFor(penStyle),
            colorIntArgb = effectiveColorInt(penStyle, colorArgb),
            size = safeSize,
            epsilon = epsilon
        )
    }

    fun detectPenStyle(brush: Brush): PenStyle = when (brush.family) {
        StockBrushes.pressurePen() -> PenStyle.PRESSURE_PEN
        StockBrushes.marker() -> PenStyle.BALLPOINT_PEN
        StockBrushes.highlighter(SelfOverlap.DISCARD),
        StockBrushes.highlighter(SelfOverlap.ANY),
        StockBrushes.highlighter(SelfOverlap.ACCUMULATE) -> PenStyle.HIGHLIGHTER
        StockBrushes.dashedLine() -> PenStyle.DASHED_PEN
        else -> PenStyle.PRESSURE_PEN
    }

    fun encodeStroke(
        id: String = UUID.randomUUID().toString(),
        stroke: Stroke,
        penStyleOverride: PenStyle? = null,
        rawColorArgbOverride: Long? = null,
        layerId: String = DEFAULT_LAYER_ID
    ): SerializedStroke {
        val style = penStyleOverride ?: detectPenStyle(stroke.brush)
        val baos = ByteArrayOutputStream()
        stroke.inputs.encode(baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        val color = rawColorArgbOverride ?: (stroke.brush.colorIntArgb.toLong() and 0xFFFFFFFFL)
        return SerializedStroke(
            id = id,
            penStyle = style,
            colorArgb = color,
            size = stroke.brush.size,
            epsilon = stroke.brush.epsilon,
            encodedInputBatchBase64 = b64,
            layerId = layerId
        )
    }

    fun decodeStroke(serialized: SerializedStroke): Stroke? {
        return runCatching {
            val bytes = Base64.decode(serialized.encodedInputBatchBase64, Base64.DEFAULT)
            val batch = StrokeInputBatch.decode(ByteArrayInputStream(bytes))
            val safeSize = serialized.size.coerceAtLeast(0.5f)
            val safeEpsilon = serialized.epsilon.coerceIn(0.02f, safeSize * 0.5f)
            val brush = Brush.createWithColorIntArgb(
                family = brushFamilyFor(serialized.penStyle),
                colorIntArgb = effectiveColorInt(serialized.penStyle, serialized.colorArgb),
                size = safeSize,
                epsilon = safeEpsilon
            )
            Stroke(brush, batch)
        }.getOrNull()
    }
}
