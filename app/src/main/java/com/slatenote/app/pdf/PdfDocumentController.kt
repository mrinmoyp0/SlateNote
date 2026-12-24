package com.slatenote.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.slatenote.app.data.NoteRepository
import com.slatenote.app.ink.BrushFactory
import com.slatenote.app.model.DEFAULT_LAYER_ID
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.TextBlockType
import com.slatenote.app.ui.canvas.PaperTemplateRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles native Android PDF import (`PdfRenderer`), cached high-DPI PDF page rasterization,
 * full-notebook / whiteboard / text-document PDF export (`PdfDocument`), and PNG page export.
 */
object PdfDocumentController {

    private val pdfRenderMutex = Mutex()
    private val bitmapCache = object : LruCache<String, Bitmap>(24) {}

    suspend fun buildPagesFromPdf(
        pdfFile: File,
        pdfFileName: String
    ): List<NotePageData> = withContext(Dispatchers.IO) {
        pdfRenderMutex.withLock {
            val pages = mutableListOf<NotePageData>()
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val targetW = PageSizePreset.A4_PORTRAIT.width
                            val ratio = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                            val targetH = (targetW * ratio).coerceIn(600f, 3600f)
                            pages.add(
                                NotePageData(
                                    pageNumber = i + 1,
                                    width = targetW,
                                    height = targetH,
                                    template = PaperTemplate.BLANK,
                                    paperColor = PaperColor.WHITE,
                                    pdfFileName = pdfFileName,
                                    pdfPageIndex = i
                                )
                            )
                        }
                    }
                }
            }
            pages
        }
    }

    suspend fun renderPdfPageBitmap(
        pdfFile: File,
        pageIndex: Int,
        targetWidthPx: Int,
        targetHeightPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || targetWidthPx <= 0 || targetHeightPx <= 0) return@withContext null
        val key = "${pdfFile.absolutePath}:$pageIndex:${targetWidthPx}x${targetHeightPx}"
        bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        pdfRenderMutex.withLock {
            bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withLock it }
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@use null
                        renderer.openPage(pageIndex).use { page ->
                            val bmp = Bitmap.createBitmap(
                                targetWidthPx,
                                targetHeightPx,
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmapCache.put(key, bmp)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun exportNotebookToPdf(
        repository: NoteRepository,
        notebookId: String,
        summary: NotebookSummary,
        pages: List<NotePageData>,
        outputStream: OutputStream
    ) = withContext(Dispatchers.IO) {
        if (summary.documentKind == DocumentKind.TEXT_DOCUMENT) {
            exportTextDocumentToPdf(summary, pages, outputStream)
            return@withContext
        }

        val strokeRenderer = CanvasStrokeRenderer.create()
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
                if (summary.documentKind == DocumentKind.WHITEBOARD) {
                    val crop = computeWhiteboardContentCrop(page)
                    val pageW = crop.width().roundToInt().coerceIn(600, 3200)
                    val pageH = crop.height().roundToInt().coerceIn(600, 3200)
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                    val pdfPage = document.startPage(pageInfo)
                    val canvas = pdfPage.canvas
                    canvas.save()
                    canvas.translate(-crop.left, -crop.top)
                    renderFullPageContent(
                        canvas = canvas,
                        page = page,
                        notebookId = notebookId,
                        repository = repository,
                        strokeRenderer = strokeRenderer,
                        strokesOverride = null,
                        pdfBgBitmap = null,
                        strokeScale = 1f
                    )
                    canvas.restore()
                    document.finishPage(pdfPage)
                } else {
                    val pageW = page.width.roundToInt().coerceAtLeast(300)
                    val pageH = page.height.roundToInt().coerceAtLeast(300)
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                    val pdfPage = document.startPage(pageInfo)
                    val canvas = pdfPage.canvas

                    val pdfBg = if (page.pdfFileName != null && page.pdfPageIndex != null) {
                        val pdfFile = repository.assetFile(notebookId, page.pdfFileName)
                        renderPdfPageBitmapForPrint(pdfFile, page.pdfPageIndex, pageW * 2, pageH * 2)
                    } else {
                        null
                    }

                    renderFullPageContent(
                        canvas = canvas,
                        page = page,
                        notebookId = notebookId,
                        repository = repository,
                        strokeRenderer = strokeRenderer,
                        strokesOverride = null,
                        pdfBgBitmap = pdfBg,
                        strokeScale = 1f
                    )
                    pdfBg?.recycle()
                    document.finishPage(pdfPage)
                }
            }
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    private fun exportTextDocumentToPdf(
        summary: NotebookSummary,
        pages: List<NotePageData>,
        outputStream: OutputStream
    ) {
        val pageW = PageSizePreset.A4_PORTRAIT.width.roundToInt()
        val pageH = PageSizePreset.A4_PORTRAIT.height.roundToInt()
        val marginX = 96f
        val contentW = (pageW - marginX * 2f).roundToInt()
        val blocks = pages.flatMap { it.textBlocks }
        val document = PdfDocument()

        try {
            var pageIdx = 1
            var pdfPage = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx).create())
            var canvas = pdfPage.canvas
            canvas.drawColor(Color.WHITE)
            var cursorY = 100f
            var numCounter = 1

            for (block in blocks) {
                if (block.type != TextBlockType.NUMBERED) numCounter = 1
                val prefix = when (block.type) {
                    TextBlockType.BULLET -> "•  "
                    TextBlockType.NUMBERED -> "${numCounter++}.  "
                    TextBlockType.CHECKLIST -> if (block.checked) "☑  " else "☐  "
                    else -> ""
                }
                val text = prefix + block.text.ifBlank { " " }
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when (block.type) {
                        TextBlockType.CALLOUT -> 0xFF0C4A6E.toInt()
                        TextBlockType.CODE -> 0xFF1E293B.toInt()
                        else -> 0xFF0F172A.toInt()
                    }
                    textSize = when (block.type) {
                        TextBlockType.H1 -> 44f
                        TextBlockType.H2 -> 34f
                        TextBlockType.H3 -> 28f
                        TextBlockType.CODE -> 22f
                        else -> 25f
                    }
                    typeface = when (block.type) {
                        TextBlockType.H1, TextBlockType.H2, TextBlockType.H3 -> Typeface.DEFAULT_BOLD
                        TextBlockType.CODE -> Typeface.MONOSPACE
                        else -> Typeface.DEFAULT
                    }
                }
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentW)
                    .setLineSpacing(8f, 1.15f)
                    .build()
                val blockH = layout.height.toFloat() + 26f
                if (cursorY + blockH > pageH - 90f) {
                    document.finishPage(pdfPage)
                    pageIdx++
                    pdfPage = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx).create())
                    canvas = pdfPage.canvas
                    canvas.drawColor(Color.WHITE)
                    cursorY = 100f
                }
                if (block.type == TextBlockType.CALLOUT || block.type == TextBlockType.CODE) {
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (block.type == TextBlockType.CALLOUT) 0xFFE0F2FE.toInt() else 0xFFF1F5F9.toInt()
                    }
                    canvas.drawRoundRect(
                        marginX - 16f,
                        cursorY - 10f,
                        pageW - marginX + 16f,
                        cursorY + layout.height + 12f,
                        12f,
                        12f,
                        bgPaint
                    )
                }
                canvas.save()
                canvas.translate(marginX, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += blockH
            }
            document.finishPage(pdfPage)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    fun exportTextDocumentToMarkdown(summary: NotebookSummary, pages: List<NotePageData>): String {
        val sb = StringBuilder()
        var num = 1
        for (block in pages.flatMap { it.textBlocks }) {
            if (block.type != TextBlockType.NUMBERED) num = 1
            when (block.type) {
                TextBlockType.H1 -> sb.append("# ").append(block.text).append("\n\n")
                TextBlockType.H2 -> sb.append("## ").append(block.text).append("\n\n")
                TextBlockType.H3 -> sb.append("### ").append(block.text).append("\n\n")
                TextBlockType.BODY -> sb.append(block.text).append("\n\n")
                TextBlockType.BULLET -> sb.append("- ").append(block.text).append('\n')
                TextBlockType.NUMBERED -> sb.append("${num++}. ").append(block.text).append('\n')
                TextBlockType.CHECKLIST -> sb.append(if (block.checked) "- [x] " else "- [ ] ").append(block.text).append('\n')
                TextBlockType.CALLOUT -> sb.append("> ").append(block.text).append("\n\n")
                TextBlockType.CODE -> sb.append("```\n").append(block.text).append("\n```\n\n")
            }
        }
        return sb.toString().ifBlank { "# ${summary.title}\n" }
    }

    suspend fun exportPageToPng(
        repository: NoteRepository,
        notebookId: String,
        page: NotePageData,
        outputStream: OutputStream,
        scale: Float = 2f
    ) = withContext(Dispatchers.IO) {
        val strokeRenderer = CanvasStrokeRenderer.create()
        val isWhiteboard = page.width >= 8000f
        val crop = if (isWhiteboard) computeWhiteboardContentCrop(page) else RectF(0f, 0f, page.width, page.height)
        val effectiveScale = if (isWhiteboard) 1f else scale
        val bmpW = (crop.width() * effectiveScale).roundToInt().coerceIn(300, 3600)
        val bmpH = (crop.height() * effectiveScale).roundToInt().coerceIn(300, 3600)
        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.scale(effectiveScale, effectiveScale)
            if (isWhiteboard) {
                canvas.translate(-crop.left, -crop.top)
            }
            val pdfBg = if (page.pdfFileName != null && page.pdfPageIndex != null) {
                val pdfFile = repository.assetFile(notebookId, page.pdfFileName)
                renderPdfPageBitmapForPrint(pdfFile, page.pdfPageIndex, bmpW, bmpH)
            } else {
                null
            }
            renderFullPageContent(
                canvas = canvas,
                page = page,
                notebookId = notebookId,
                repository = repository,
                strokeRenderer = strokeRenderer,
                strokesOverride = null,
                pdfBgBitmap = pdfBg,
                strokeScale = effectiveScale
            )
            pdfBg?.recycle()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
        } finally {
            bitmap.recycle()
        }
    }

    private fun computeWhiteboardContentCrop(page: NotePageData): RectF {
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        page.images.forEach {
            left = min(left, it.x); top = min(top, it.y)
            right = max(right, it.x + it.width); bottom = max(bottom, it.y + it.height)
        }
        page.stickers.forEach {
            left = min(left, it.x); top = min(top, it.y)
            right = max(right, it.x + it.width); bottom = max(bottom, it.y + it.height)
        }
        page.textBoxes.forEach {
            left = min(left, it.x); top = min(top, it.y)
            right = max(right, it.x + it.width); bottom = max(bottom, it.y + 160f)
        }
        page.tapes.forEach {
            left = min(left, it.x); top = min(top, it.y)
            right = max(right, it.x + it.width); bottom = max(bottom, it.y + it.height)
        }
        if (!left.isFinite()) {
            val cx = page.width * 0.5f
            val cy = page.height * 0.5f
            return RectF(cx - 800f, cy - 600f, cx + 800f, cy + 600f)
        }
        return RectF(
            (left - 160f).coerceAtLeast(0f),
            (top - 160f).coerceAtLeast(0f),
            (right + 160f).coerceAtMost(page.width),
            (bottom + 160f).coerceAtMost(page.height)
        )
    }

    private suspend fun renderPdfPageBitmapForPrint(
        pdfFile: File,
        pageIndex: Int,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        if (!pdfFile.exists()) return null
        return pdfRenderMutex.withLock {
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@use null
                        renderer.openPage(pageIndex).use { page ->
                            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
    }

    fun renderFullPageContent(
        canvas: Canvas,
        page: NotePageData,
        notebookId: String,
        repository: NoteRepository,
        strokeRenderer: CanvasStrokeRenderer,
        strokesOverride: List<Stroke>?,
        pdfBgBitmap: Bitmap?,
        strokeScale: Float
    ) {
        PaperTemplateRenderer.drawPageBackground(
            canvas = canvas,
            width = page.width,
            height = page.height,
            paperColor = page.paperColor,
            template = page.template,
            pdfPageBitmap = pdfBgBitmap
        )

        val visibleLayers = page.layers.filter { it.visible }.map { it.id }.toSet()
            .ifEmpty { setOf(DEFAULT_LAYER_ID) }

        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (img in page.images) {
            if (img.layerId in visibleLayers || img.layerId !in page.layers.map { it.id }) {
                drawPageImage(canvas, repository.assetFile(notebookId, img.fileName), img, imgPaint)
            }
        }

        val strokes: List<Stroke> = strokesOverride ?: page.strokes
            .filter { it.layerId in visibleLayers || it.layerId !in page.layers.map { l -> l.id } }
            .mapNotNull { BrushFactory.decodeStroke(it) }
        val strokeMatrix = Matrix().apply { setScale(strokeScale, strokeScale) }
        for (stroke in strokes) {
            strokeRenderer.draw(canvas, stroke, strokeMatrix)
        }

        for (sticker in page.stickers) {
            if (sticker.layerId in visibleLayers || sticker.layerId !in page.layers.map { it.id }) {
                drawSticker(canvas, sticker)
            }
        }

        for (tb in page.textBoxes) {
            if (tb.layerId in visibleLayers || tb.layerId !in page.layers.map { it.id }) {
                drawTextBox(canvas, tb)
            }
        }

        for (tape in page.tapes) {
            if (tape.layerId in visibleLayers || tape.layerId !in page.layers.map { it.id }) {
                drawTape(canvas, tape, zoom = 1f)
            }
        }
    }

    fun drawPageImage(canvas: Canvas, file: File, img: NoteImageItem, paint: Paint) {
        if (!file.exists()) return
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return
        try {
            val srcRect = Rect(
                (bmp.width * img.cropLeft).roundToInt().coerceIn(0, bmp.width - 1),
                (bmp.height * img.cropTop).roundToInt().coerceIn(0, bmp.height - 1),
                (bmp.width * img.cropRight).roundToInt().coerceIn(1, bmp.width),
                (bmp.height * img.cropBottom).roundToInt().coerceIn(1, bmp.height)
            )
            val dest = RectF(img.x, img.y, img.x + img.width, img.y + img.height)
            canvas.drawBitmap(bmp, srcRect, dest, paint)
        } finally {
            bmp.recycle()
        }
    }

    fun drawTextBox(canvas: Canvas, tb: NoteTextBox) {
        if (tb.text.isEmpty()) return
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tb.colorArgb.toInt()
            textSize = tb.fontSizeSp * 2.1f
            typeface = if (tb.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val boxWidth = tb.width.roundToInt().coerceAtLeast(80)
        val layout = StaticLayout.Builder.obtain(
            tb.text,
            0,
            tb.text.length,
            textPaint,
            boxWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.08f)
            .build()

        canvas.save()
        canvas.translate(tb.x, tb.y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun drawTape(canvas: Canvas, tape: NoteTapeItem, zoom: Float) {
        val rect = RectF(tape.x, tape.y, tape.x + tape.width, tape.y + tape.height)
        if (!tape.revealed) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = tape.colorArgb.toInt()
            }
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = 0x260F172A
                strokeWidth = 2f
            }
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            var sx = rect.left + 12f
            while (sx < rect.right - 8f) {
                canvas.drawLine(sx, rect.top + 4f, sx + 10f, rect.bottom - 4f, stripePaint)
                sx += 22f
            }
        } else {
            val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = tape.colorArgb.toInt()
                strokeWidth = 2.5f / zoom.coerceAtLeast(0.4f)
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            canvas.drawRoundRect(rect, 8f, 8f, outlinePaint)
        }
    }

    fun drawSticker(canvas: Canvas, sticker: NoteStickerItem) {
        val rect = RectF(sticker.x, sticker.y, sticker.x + sticker.width, sticker.y + sticker.height)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x1F0F172A
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = sticker.kind.fillArgb.toInt()
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = sticker.kind.borderArgb.toInt()
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(rect).apply { offset(4f, 6f) }, 16f, 16f, shadowPaint)
        canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
        canvas.drawRoundRect(rect, 16f, 16f, borderPaint)

        val displayText = sticker.label.ifBlank { sticker.kind.label }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sticker.kind.textArgb.toInt()
            textSize = if (sticker.kind.name.startsWith("BADGE_")) 28f else 26f
            typeface = Typeface.DEFAULT_BOLD
        }
        val innerW = (sticker.width - 28f).roundToInt().coerceAtLeast(40)
        val layout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, textPaint, innerW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(sticker.x + 14f, sticker.y + max(12f, (sticker.height - layout.height) * 0.5f))
        layout.draw(canvas)
        canvas.restore()
    }
}
