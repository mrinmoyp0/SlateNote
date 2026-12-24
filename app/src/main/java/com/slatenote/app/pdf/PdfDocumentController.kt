package com.slatenote.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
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
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.ui.canvas.PaperTemplateRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Handles native Android PDF import (`PdfRenderer`), cached high-DPI PDF page rasterization,
 * full-notebook PDF export (`PdfDocument`), and PNG page export.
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
        val strokeRenderer = CanvasStrokeRenderer.create()
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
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
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    suspend fun exportPageToPng(
        repository: NoteRepository,
        notebookId: String,
        page: NotePageData,
        outputStream: OutputStream,
        scale: Float = 2f
    ) = withContext(Dispatchers.IO) {
        val strokeRenderer = CanvasStrokeRenderer.create()
        val bmpW = (page.width * scale).roundToInt().coerceAtLeast(300)
        val bmpH = (page.height * scale).roundToInt().coerceAtLeast(300)
        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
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
                strokeScale = scale
            )
            pdfBg?.recycle()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
        } finally {
            bitmap.recycle()
        }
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

        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (img in page.images) {
            drawPageImage(canvas, repository.assetFile(notebookId, img.fileName), img, imgPaint)
        }

        val strokes: List<Stroke> = strokesOverride ?: page.strokes.mapNotNull { BrushFactory.decodeStroke(it) }
        val strokeMatrix = Matrix().apply { setScale(strokeScale, strokeScale) }
        for (stroke in strokes) {
            strokeRenderer.draw(canvas, stroke, strokeMatrix)
        }

        for (tb in page.textBoxes) {
            drawTextBox(canvas, tb)
        }
    }

    fun drawPageImage(canvas: Canvas, file: File, img: NoteImageItem, paint: Paint) {
        if (!file.exists()) return
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return
        try {
            val dest = RectF(img.x, img.y, img.x + img.width, img.y + img.height)
            canvas.drawBitmap(bmp, null, dest, paint)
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
}
