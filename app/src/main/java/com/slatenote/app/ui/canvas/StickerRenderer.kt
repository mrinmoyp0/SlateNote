package com.slatenote.app.ui.canvas

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.StickerCategory
import com.slatenote.app.model.StickerKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure vector Canvas renderer for sticky notes, badges, and subject stickers
 * (Biology, Computer Science, Physics, Mathematics, Chemistry).
 * Shared identically by the live canvas, Compose sticker picker previews, and PDF/PNG exporter
 * while adding near-zero APK footprint (no bitmap asset bloat).
 */
object StickerRenderer {

    fun drawSticker(canvas: Canvas, sticker: NoteStickerItem) {
        val kind = sticker.kind
        val rect = RectF(sticker.x, sticker.y, sticker.x + sticker.width, sticker.y + sticker.height)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x1A0F172A
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = kind.fillArgb.toInt()
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = kind.borderArgb.toInt()
            strokeWidth = 2.8f
        }

        val radius = if (kind.name.startsWith("BADGE_")) 20f else 16f
        canvas.drawRoundRect(RectF(rect).apply { offset(3f, 5f) }, radius, radius, shadowPaint)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        if (kind.category == StickerCategory.STUDY) {
            drawStudyStickerText(canvas, sticker, rect)
            return
        }

        // Academic vector diagram area + crisp caption at the bottom
        val diagramRect = RectF(
            rect.left + rect.width() * 0.10f,
            rect.top + rect.height() * 0.08f,
            rect.right - rect.width() * 0.10f,
            rect.bottom - rect.height() * 0.25f
        )
        drawSubjectArtwork(canvas, kind, diagramRect)

        val caption = sticker.label.ifBlank { kind.label }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = kind.textArgb.toInt()
            textSize = (rect.height() * 0.125f).coerceIn(13f, 22f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val labelY = rect.bottom - rect.height() * 0.075f
        canvas.drawText(caption, rect.centerX(), labelY, textPaint)
    }

    private fun drawStudyStickerText(canvas: Canvas, sticker: NoteStickerItem, rect: RectF) {
        val displayText = sticker.label.ifBlank { sticker.kind.label }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sticker.kind.textArgb.toInt()
            textSize = if (sticker.kind.name.startsWith("BADGE_")) 26f else 24f
            typeface = Typeface.DEFAULT_BOLD
        }
        val innerW = (rect.width() - 28f).roundToInt().coerceAtLeast(40)
        val layout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, textPaint, innerW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(rect.left + 14f, rect.top + max(10f, (rect.height() - layout.height) * 0.5f))
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSubjectArtwork(canvas: Canvas, kind: StickerKind, box: RectF) {
        val strokeColor = kind.borderArgb.toInt()
        val accentColor = kind.textArgb.toInt()
        val w = box.width()
        val h = box.height()
        val u = min(w, h)
        val cx = box.centerX()
        val cy = box.centerY()

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = strokeColor
            strokeWidth = (u * 0.045f).coerceIn(2f, 5f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = accentColor
            strokeWidth = (u * 0.028f).coerceIn(1.5f, 3.5f)
            strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = strokeColor
        }
        val softFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = (0x33 shl 24) or (strokeColor and 0x00FFFFFF)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = (u * 0.19f).coerceIn(12f, 24f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        when (kind) {
            StickerKind.BIO_DNA -> {
                val p1 = Path()
                val p2 = Path()
                val left = cx - w * 0.34f
                val span = w * 0.68f
                val amp = h * 0.28f
                for (i in 0..24) {
                    val t = i / 24f
                    val x = left + t * span
                    val phase = t * (PI * 2.2)
                    val y1 = cy + (sin(phase) * amp).toFloat()
                    val y2 = cy - (sin(phase) * amp).toFloat()
                    if (i == 0) {
                        p1.moveTo(x, y1)
                        p2.moveTo(x, y2)
                    } else {
                        p1.lineTo(x, y1)
                        p2.lineTo(x, y2)
                    }
                    if (i % 4 == 2) {
                        canvas.drawLine(x, y1, x, y2, thin)
                    }
                }
                canvas.drawPath(p1, line)
                line.color = accentColor
                canvas.drawPath(p2, line)
            }

            StickerKind.BIO_CELL -> {
                val rx = w * 0.42f
                val ry = h * 0.40f
                val cellOval = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
                canvas.drawOval(cellOval, softFill)
                canvas.drawOval(cellOval, line)
                val nucR = u * 0.17f
                canvas.drawCircle(cx - w * 0.08f, cy, nucR, softFill)
                canvas.drawCircle(cx - w * 0.08f, cy, nucR, thin)
                canvas.drawCircle(cx - w * 0.08f, cy, nucR * 0.35f, fill)
                canvas.drawOval(RectF(cx + w * 0.12f, cy - h * 0.18f, cx + w * 0.28f, cy - h * 0.04f), thin)
                canvas.drawCircle(cx + w * 0.10f, cy + h * 0.18f, u * 0.05f, thin)
            }

            StickerKind.BIO_MITOCHONDRIA -> {
                val outer = RectF(cx - w * 0.42f, cy - h * 0.30f, cx + w * 0.42f, cy + h * 0.30f)
                canvas.drawRoundRect(outer, h * 0.28f, h * 0.28f, softFill)
                canvas.drawRoundRect(outer, h * 0.28f, h * 0.28f, line)
                val cristae = Path().apply {
                    moveTo(outer.left + w * 0.12f, cy)
                    lineTo(outer.left + w * 0.22f, outer.top + h * 0.14f)
                    lineTo(outer.left + w * 0.32f, outer.bottom - h * 0.14f)
                    lineTo(cx, outer.top + h * 0.12f)
                    lineTo(outer.right - w * 0.30f, outer.bottom - h * 0.14f)
                    lineTo(outer.right - w * 0.18f, outer.top + h * 0.16f)
                    lineTo(outer.right - w * 0.10f, cy)
                }
                canvas.drawPath(cristae, thin)
            }

            StickerKind.BIO_NEURON -> {
                val somaX = cx - w * 0.22f
                val somaR = u * 0.15f
                canvas.drawCircle(somaX, cy, somaR, softFill)
                canvas.drawCircle(somaX, cy, somaR, line)
                for (deg in listOf(130.0, 175.0, 225.0)) {
                    val rad = Math.toRadians(deg)
                    canvas.drawLine(
                        somaX + (cos(rad) * somaR).toFloat(),
                        cy + (sin(rad) * somaR).toFloat(),
                        somaX + (cos(rad) * somaR * 2.1f).toFloat(),
                        cy + (sin(rad) * somaR * 2.1f).toFloat(),
                        thin
                    )
                }
                canvas.drawLine(somaX + somaR, cy, cx + w * 0.34f, cy, line)
                for (s in 0..2) {
                    val sx = somaX + somaR + w * 0.08f + s * w * 0.13f
                    canvas.drawRoundRect(RectF(sx, cy - h * 0.09f, sx + w * 0.09f, cy + h * 0.09f), 6f, 6f, softFill)
                }
                canvas.drawLine(cx + w * 0.34f, cy, cx + w * 0.42f, cy - h * 0.16f, thin)
                canvas.drawLine(cx + w * 0.34f, cy, cx + w * 0.42f, cy + h * 0.16f, thin)
            }

            StickerKind.BIO_MICROSCOPE -> {
                canvas.drawLine(cx - w * 0.26f, box.bottom - h * 0.08f, cx + w * 0.26f, box.bottom - h * 0.08f, line)
                val arm = Path().apply {
                    moveTo(cx + w * 0.12f, box.bottom - h * 0.08f)
                    quadTo(cx + w * 0.30f, cy, cx + w * 0.02f, box.top + h * 0.24f)
                }
                canvas.drawPath(arm, line)
                canvas.drawLine(cx - w * 0.16f, box.top + h * 0.12f, cx + w * 0.04f, cy + h * 0.08f, line)
                canvas.drawLine(cx - w * 0.20f, cy + h * 0.18f, cx + w * 0.12f, cy + h * 0.18f, thin)
            }

            StickerKind.BIO_LEAF -> {
                val p = Path().apply {
                    moveTo(cx - w * 0.36f, box.bottom - h * 0.12f)
                    quadTo(cx - w * 0.20f, box.top + h * 0.08f, cx + w * 0.36f, box.top + h * 0.12f)
                    quadTo(cx + w * 0.22f, box.bottom - h * 0.08f, cx - w * 0.36f, box.bottom - h * 0.12f)
                }
                canvas.drawPath(p, softFill)
                canvas.drawPath(p, line)
                canvas.drawLine(cx - w * 0.36f, box.bottom - h * 0.12f, cx + w * 0.28f, box.top + h * 0.16f, thin)
            }

            StickerKind.CS_CPU -> {
                val body = RectF(cx - u * 0.26f, cy - u * 0.26f, cx + u * 0.26f, cy + u * 0.26f)
                canvas.drawRoundRect(body, 8f, 8f, softFill)
                canvas.drawRoundRect(body, 8f, 8f, line)
                for (i in -1..1) {
                    val off = i * u * 0.14f
                    canvas.drawLine(cx + off, body.top - u * 0.12f, cx + off, body.top, thin)
                    canvas.drawLine(cx + off, body.bottom, cx + off, body.bottom + u * 0.12f, thin)
                    canvas.drawLine(body.left - u * 0.12f, cy + off, body.left, cy + off, thin)
                    canvas.drawLine(body.right, cy + off, body.right + u * 0.12f, cy + off, thin)
                }
                canvas.drawText("CPU", cx, cy + labelPaint.textSize * 0.35f, labelPaint)
            }

            StickerKind.CS_BINARY_TREE -> {
                val r = u * 0.09f
                val rootY = box.top + h * 0.20f
                val midY = cy + h * 0.02f
                val leafY = box.bottom - h * 0.16f
                val nodes = listOf(
                    cx to rootY,
                    (cx - w * 0.20f) to midY, (cx + w * 0.20f) to midY,
                    (cx - w * 0.32f) to leafY, (cx - w * 0.08f) to leafY,
                    (cx + w * 0.08f) to leafY, (cx + w * 0.32f) to leafY
                )
                val edges = listOf(0 to 1, 0 to 2, 1 to 3, 1 to 4, 2 to 5, 2 to 6)
                edges.forEach { (a, b) -> canvas.drawLine(nodes[a].first, nodes[a].second, nodes[b].first, nodes[b].second, thin) }
                nodes.forEach { (nx, ny) ->
                    canvas.drawCircle(nx, ny, r, softFill)
                    canvas.drawCircle(nx, ny, r, line)
                }
            }

            StickerKind.CS_LOGIC_GATE -> {
                val gx = cx - w * 0.18f
                val gw = w * 0.36f
                val gh = h * 0.50f
                val gate = Path().apply {
                    moveTo(gx, cy - gh * 0.5f)
                    lineTo(gx + gw * 0.45f, cy - gh * 0.5f)
                    arcTo(RectF(gx, cy - gh * 0.5f, gx + gw, cy + gh * 0.5f), -90f, 180f)
                    lineTo(gx, cy + gh * 0.5f)
                    close()
                }
                canvas.drawPath(gate, softFill)
                canvas.drawPath(gate, line)
                canvas.drawLine(gx - w * 0.18f, cy - gh * 0.24f, gx, cy - gh * 0.24f, thin)
                canvas.drawLine(gx - w * 0.18f, cy + gh * 0.24f, gx, cy + gh * 0.24f, thin)
                canvas.drawLine(gx + gw, cy, gx + gw + w * 0.18f, cy, thin)
            }

            StickerKind.CS_FLOWCHART -> {
                val b1 = RectF(cx - w * 0.24f, box.top + h * 0.08f, cx + w * 0.24f, box.top + h * 0.30f)
                canvas.drawRoundRect(b1, 14f, 14f, softFill)
                canvas.drawRoundRect(b1, 14f, 14f, line)
                val dPath = Path().apply {
                    moveTo(cx, cy - h * 0.06f)
                    lineTo(cx + w * 0.24f, cy + h * 0.14f)
                    lineTo(cx, cy + h * 0.34f)
                    lineTo(cx - w * 0.24f, cy + h * 0.14f)
                    close()
                }
                canvas.drawLine(cx, b1.bottom, cx, cy - h * 0.06f, thin)
                canvas.drawPath(dPath, softFill)
                canvas.drawPath(dPath, line)
            }

            StickerKind.CS_TERMINAL -> {
                labelPaint.textSize = (u * 0.34f).coerceIn(18f, 36f)
                canvas.drawText("</>", cx, cy + labelPaint.textSize * 0.32f, labelPaint)
            }

            StickerKind.CS_NETWORK -> {
                val pts = listOf(
                    (cx - w * 0.28f) to (cy - h * 0.22f),
                    (cx + w * 0.26f) to (cy - h * 0.26f),
                    cx to cy,
                    (cx - w * 0.24f) to (cy + h * 0.26f),
                    (cx + w * 0.28f) to (cy + h * 0.20f)
                )
                for (i in pts.indices) {
                    canvas.drawLine(pts[i].first, pts[i].second, pts[2].first, pts[2].second, thin)
                }
                canvas.drawLine(pts[0].first, pts[0].second, pts[1].first, pts[1].second, thin)
                canvas.drawLine(pts[3].first, pts[3].second, pts[4].first, pts[4].second, thin)
                pts.forEach { (px, py) ->
                    canvas.drawCircle(px, py, u * 0.085f, fill)
                }
            }

            StickerKind.PHYS_ATOM -> {
                val rx = w * 0.38f
                val ry = h * 0.16f
                for (angle in listOf(0f, 60f, -60f)) {
                    canvas.save()
                    canvas.rotate(angle, cx, cy)
                    canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), thin)
                    canvas.restore()
                }
                canvas.drawCircle(cx, cy, u * 0.09f, fill)
            }

            StickerKind.PHYS_WAVE -> {
                canvas.drawLine(box.left + w * 0.06f, cy, box.right - w * 0.06f, cy, thin)
                val wave = Path()
                val left = box.left + w * 0.08f
                val span = w * 0.84f
                for (i in 0..32) {
                    val t = i / 32f
                    val x = left + t * span
                    val y = cy - (sin(t * PI * 3.0) * h * 0.32f).toFloat()
                    if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
                }
                canvas.drawPath(wave, line)
            }

            StickerKind.PHYS_FORCES -> {
                val b = RectF(cx - u * 0.16f, cy - u * 0.14f, cx + u * 0.16f, cy + u * 0.14f)
                canvas.drawRect(b, softFill)
                canvas.drawRect(b, line)
                // Force arrows Up, Right, Down
                canvas.drawLine(cx, b.top, cx, box.top + h * 0.06f, line)
                canvas.drawLine(b.right, cy, box.right - w * 0.06f, cy, line)
                canvas.drawLine(cx, b.bottom, cx, box.bottom - h * 0.06f, thin)
                canvas.drawText("N / mg / F", cx, box.top + h * 0.14f, labelPaint.apply { textSize = (u * 0.15f).coerceIn(10f, 18f) })
            }

            StickerKind.PHYS_PENDULUM -> {
                val topY = box.top + h * 0.10f
                canvas.drawLine(cx - w * 0.24f, topY, cx + w * 0.24f, topY, line)
                val bobX = cx + w * 0.22f
                val bobY = box.bottom - h * 0.22f
                canvas.drawLine(cx, topY, bobX, bobY, thin)
                val dashed = Paint(thin).apply { pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f) }
                canvas.drawLine(cx, topY, cx, box.bottom - h * 0.14f, dashed)
                canvas.drawCircle(bobX, bobY, u * 0.12f, fill)
            }

            StickerKind.PHYS_CIRCUIT -> {
                val rect = RectF(cx - w * 0.34f, cy - h * 0.28f, cx + w * 0.34f, cy + h * 0.28f)
                canvas.drawRect(rect, thin)
                canvas.drawText("V = I·R", cx, cy + labelPaint.textSize * 0.35f, labelPaint)
            }

            StickerKind.PHYS_PRISM -> {
                val tri = Path().apply {
                    moveTo(cx, box.top + h * 0.10f)
                    lineTo(cx + w * 0.26f, box.bottom - h * 0.12f)
                    lineTo(cx - w * 0.26f, box.bottom - h * 0.12f)
                    close()
                }
                canvas.drawPath(tri, softFill)
                canvas.drawPath(tri, line)
                canvas.drawLine(box.left + w * 0.04f, cy + h * 0.06f, cx - w * 0.12f, cy, thin)
                canvas.drawLine(cx + w * 0.11f, cy, box.right - w * 0.04f, cy - h * 0.14f, thin)
                canvas.drawLine(cx + w * 0.13f, cy + h * 0.04f, box.right - w * 0.04f, cy + h * 0.16f, line)
            }

            StickerKind.MATH_AXES -> {
                canvas.drawLine(cx, box.top + h * 0.06f, cx, box.bottom - h * 0.06f, line)
                canvas.drawLine(box.left + w * 0.08f, cy, box.right - w * 0.08f, cy, line)
                val curve = Path()
                for (i in -10..10) {
                    val t = i / 10f
                    val x = cx + t * w * 0.34f
                    val y = box.bottom - h * 0.14f - (t * t) * h * 0.62f
                    if (i == -10) curve.moveTo(x, y) else curve.lineTo(x, y)
                }
                canvas.drawPath(curve, thin)
            }

            StickerKind.MATH_UNIT_CIRCLE -> {
                val r = u * 0.34f
                canvas.drawLine(cx - r * 1.25f, cy, cx + r * 1.25f, cy, thin)
                canvas.drawLine(cx, cy - r * 1.25f, cx, cy + r * 1.25f, thin)
                canvas.drawCircle(cx, cy, r, line)
                val px = cx + r * 0.707f
                val py = cy - r * 0.707f
                canvas.drawLine(cx, cy, px, py, line)
                canvas.drawCircle(px, py, u * 0.055f, fill)
            }

            StickerKind.MATH_RIGHT_TRIANGLE -> {
                val lx = cx - w * 0.30f
                val rx = cx + w * 0.30f
                val ty = box.top + h * 0.14f
                val by = box.bottom - h * 0.14f
                val tri = Path().apply {
                    moveTo(lx, ty); lineTo(lx, by); lineTo(rx, by); close()
                }
                canvas.drawPath(tri, softFill)
                canvas.drawPath(tri, line)
                val sq = u * 0.12f
                canvas.drawRect(lx, by - sq, lx + sq, by, thin)
            }

            StickerKind.MATH_INTEGRAL -> {
                labelPaint.textSize = (u * 0.42f).coerceIn(20f, 44f)
                canvas.drawText("∫ f(x)dx", cx, cy + labelPaint.textSize * 0.32f, labelPaint)
            }

            StickerKind.MATH_VENN -> {
                val r = u * 0.28f
                val d = w * 0.14f
                canvas.drawCircle(cx - d, cy, r, softFill)
                canvas.drawCircle(cx + d, cy, r, softFill)
                canvas.drawCircle(cx - d, cy, r, line)
                canvas.drawCircle(cx + d, cy, r, line)
            }

            StickerKind.MATH_CUBE -> {
                val s = u * 0.38f
                val dx = s * 0.38f
                val dy = s * 0.28f
                val front = RectF(cx - s * 0.55f, cy - s * 0.35f, cx + s * 0.45f, cy + s * 0.65f)
                val back = RectF(front.left + dx, front.top - dy, front.right + dx, front.bottom - dy)
                canvas.drawRect(back, softFill)
                canvas.drawRect(back, thin)
                canvas.drawRect(front, line)
                canvas.drawLine(front.left, front.top, back.left, back.top, thin)
                canvas.drawLine(front.right, front.top, back.right, back.top, thin)
                canvas.drawLine(front.right, front.bottom, back.right, back.bottom, thin)
            }

            StickerKind.CHEM_BENZENE -> {
                val r = u * 0.35f
                val hex = Path()
                for (i in 0 until 6) {
                    val ang = Math.toRadians((i * 60 - 90).toDouble())
                    val px = cx + (cos(ang) * r).toFloat()
                    val py = cy + (sin(ang) * r).toFloat()
                    if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                }
                hex.close()
                canvas.drawPath(hex, softFill)
                canvas.drawPath(hex, line)
                canvas.drawCircle(cx, cy, r * 0.52f, thin)
            }

            StickerKind.CHEM_FLASK -> {
                val neckW = w * 0.14f
                val baseW = w * 0.34f
                val topY = box.top + h * 0.10f
                val neckY = cy - h * 0.08f
                val botY = box.bottom - h * 0.10f
                val flask = Path().apply {
                    moveTo(cx - neckW, topY)
                    lineTo(cx - neckW, neckY)
                    lineTo(cx - baseW, botY)
                    lineTo(cx + baseW, botY)
                    lineTo(cx + neckW, neckY)
                    lineTo(cx + neckW, topY)
                }
                val liquid = Path().apply {
                    moveTo(cx - baseW * 0.68f, cy + h * 0.16f)
                    lineTo(cx + baseW * 0.68f, cy + h * 0.16f)
                    lineTo(cx + baseW, botY)
                    lineTo(cx - baseW, botY)
                    close()
                }
                canvas.drawPath(liquid, softFill)
                canvas.drawPath(flask, line)
            }

            StickerKind.CHEM_MOLECULE -> {
                val ox = cx
                val oy = cy - h * 0.12f
                val h1x = cx - w * 0.25f
                val h2x = cx + w * 0.25f
                val hy = cy + h * 0.20f
                canvas.drawLine(ox, oy, h1x, hy, line)
                canvas.drawLine(ox, oy, h2x, hy, line)
                canvas.drawCircle(ox, oy, u * 0.16f, fill)
                canvas.drawCircle(h1x, hy, u * 0.11f, softFill)
                canvas.drawCircle(h1x, hy, u * 0.11f, line)
                canvas.drawCircle(h2x, hy, u * 0.11f, softFill)
                canvas.drawCircle(h2x, hy, u * 0.11f, line)
            }

            StickerKind.CHEM_PH_SCALE -> {
                val bar = RectF(box.left + w * 0.08f, cy - h * 0.12f, box.right - w * 0.08f, cy + h * 0.12f)
                val segW = bar.width() / 7f
                val colors = listOf(0xFFEF4444L, 0xFFF97316L, 0xFFEAB308L, 0xFF22C55EL, 0xFF06B6D4L, 0xFF3B82F6L, 0xFF7C3AEDL)
                val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                colors.forEachIndexed { idx, c ->
                    segPaint.color = c.toInt()
                    canvas.drawRect(bar.left + idx * segW, bar.top, bar.left + (idx + 1) * segW, bar.bottom, segPaint)
                }
                canvas.drawRect(bar, thin)
                canvas.drawText("0 ← pH → 14", cx, box.top + h * 0.24f, labelPaint.apply { textSize = (u * 0.17f).coerceIn(11f, 18f) })
            }

            StickerKind.CHEM_ORBITAL -> {
                val lobeW = w * 0.18f
                val lobeH = h * 0.36f
                canvas.drawOval(RectF(cx - lobeW, cy - lobeH, cx + lobeW, cy), softFill)
                canvas.drawOval(RectF(cx - lobeW, cy, cx + lobeW, cy + lobeH), softFill)
                canvas.drawOval(RectF(cx - lobeW, cy - lobeH, cx + lobeW, cy), line)
                canvas.drawOval(RectF(cx - lobeW, cy, cx + lobeW, cy + lobeH), line)
                canvas.drawCircle(cx, cy, u * 0.06f, fill)
            }

            else -> Unit
        }
    }
}
