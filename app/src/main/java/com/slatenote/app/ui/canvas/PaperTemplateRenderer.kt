package com.slatenote.app.ui.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate

/**
 * Shared WYSIWYG renderer for page backgrounds and templates used identically by the live
 * canvas, thumbnail generator, PNG exporter, and PDF exporter.
 */
object PaperTemplateRenderer {

    fun drawPageBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        paperColor: PaperColor,
        template: PaperTemplate,
        pdfPageBitmap: Bitmap? = null
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = paperColor.argb.toInt()
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        if (pdfPageBitmap != null && !pdfPageBitmap.isRecycled) {
            val dest = RectF(0f, 0f, width, height)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(pdfPageBitmap, null, dest, bmpPaint)
            return
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = paperColor.lineArgb.toInt()
            strokeWidth = 1.6f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = paperColor.accentArgb.toInt()
            strokeWidth = 2.2f
        }

        when (template) {
            PaperTemplate.BLANK -> Unit

            PaperTemplate.RULED -> {
                drawRuledLines(canvas, width, height, linePaint, accentPaint, spacing = 54f, topMargin = 140f, leftMargin = 128f)
            }

            PaperTemplate.NARROW_RULED -> {
                drawRuledLines(canvas, width, height, linePaint, accentPaint, spacing = 38f, topMargin = 120f, leftMargin = 112f)
            }

            PaperTemplate.GRID -> {
                val step = 44f
                var x = step
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, linePaint)
                    x += step
                }
                var y = step
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += step
                }
            }

            PaperTemplate.DOTTED -> {
                drawDotGrid(canvas, width, height, paperColor, step = 44f, radius = 2.4f)
            }

            PaperTemplate.WHITEBOARD_DOTS -> {
                drawDotGrid(canvas, width, height, paperColor, step = 72f, radius = 2.8f)
            }

            PaperTemplate.CORNELL -> {
                val topHeader = 160f
                val bottomSummary = height - 260f
                val cueLineX = (width * 0.27f).coerceAtMost(360f)
                val spacing = 46f

                var y = topHeader + spacing
                while (y < bottomSummary) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += spacing
                }
                // Summary horizontal lines
                y = bottomSummary + spacing
                while (y < height - 30f) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += spacing
                }

                // Header, Cue, and Summary section dividers
                canvas.drawLine(0f, topHeader, width, topHeader, accentPaint)
                canvas.drawLine(0f, bottomSummary, width, bottomSummary, accentPaint)
                canvas.drawLine(cueLineX, topHeader, cueLineX, bottomSummary, accentPaint)
            }

            PaperTemplate.MUSIC_STAFF -> {
                val staffGap = 16f
                val groupGap = 94f
                var topY = 120f
                while (topY + staffGap * 4 < height - 90f) {
                    for (line in 0 until 5) {
                        val y = topY + line * staffGap
                        canvas.drawLine(68f, y, width - 68f, y, linePaint)
                    }
                    topY += staffGap * 4 + groupGap
                }
            }

            PaperTemplate.CHECKLIST -> {
                val topMargin = 140f
                val spacing = 58f
                val boxSize = 24f
                val boxX = 76f
                var y = topMargin
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = paperColor.accentArgb.toInt()
                    strokeWidth = 2.4f
                }
                while (y < height - 70f) {
                    canvas.drawLine(boxX + boxSize + 24f, y, width - 64f, y, linePaint)
                    val boxTop = y - boxSize - 4f
                    canvas.drawRoundRect(
                        boxX,
                        boxTop,
                        boxX + boxSize,
                        boxTop + boxSize,
                        5f,
                        5f,
                        boxPaint
                    )
                    y += spacing
                }
            }
        }
    }

    private fun drawDotGrid(
        canvas: Canvas,
        width: Float,
        height: Float,
        paperColor: PaperColor,
        step: Float,
        radius: Float
    ) {
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = paperColor.lineArgb.toInt()
        }
        var y = step
        while (y < height - step * 0.5f) {
            var x = step
            while (x < width - step * 0.5f) {
                canvas.drawCircle(x, y, radius, dotPaint)
                x += step
            }
            y += step
        }
    }

    private fun drawRuledLines(
        canvas: Canvas,
        width: Float,
        height: Float,
        linePaint: Paint,
        accentPaint: Paint,
        spacing: Float,
        topMargin: Float,
        leftMargin: Float
    ) {
        var y = topMargin
        while (y < height - 48f) {
            canvas.drawLine(0f, y, width, y, linePaint)
            y += spacing
        }
        canvas.drawLine(leftMargin, 0f, leftMargin, height, accentPaint)
    }
}
