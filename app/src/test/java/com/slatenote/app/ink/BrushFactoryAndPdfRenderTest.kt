package com.slatenote.app.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.StickerKind
import com.slatenote.app.model.TextBlockType
import com.slatenote.app.model.TextDocBlock
import com.slatenote.app.pdf.PdfDocumentController
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrushFactoryAndPdfRenderTest {

    @Test
    fun effectiveColorInt_appliesHighlighterAlphaOnlyForHighlighter() {
        val opaqueYellow = 0xFFFACC15L
        val hlColor = BrushFactory.effectiveColorInt(PenStyle.HIGHLIGHTER, opaqueYellow)
        val penColor = BrushFactory.effectiveColorInt(PenStyle.PRESSURE_PEN, opaqueYellow)

        assertThat((hlColor ushr 24) and 0xFF).isEqualTo(0x62)
        assertThat((penColor ushr 24) and 0xFF).isEqualTo(0xFF)
    }

    @Test
    fun computeEpsilon_staysBelowBrushSizeAcrossRanges() {
        for (size in listOf(0.5f, 1.0f, 2.8f, 5.2f, 34f, 64f)) {
            val eps = BrushFactory.computeEpsilon(size)
            assertThat(eps).isGreaterThan(0f)
            assertThat(eps).isAtMost(size * 0.5f)
        }
    }

    @Test
    fun drawTextBox_rendersMultilineStyledTextWithoutException() {
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        PdfDocumentController.drawTextBox(
            canvas,
            NoteTextBox(
                x = 20f,
                y = 20f,
                width = 300f,
                text = "Line 1: Moto Pen Pro\nLine 2: Low Latency",
                colorArgb = 0xFF0F172A,
                fontSizeSp = 18f,
                isBold = true
            )
        )
        bmp.recycle()
    }

    @Test
    fun drawTapeAndStickerAndExportMarkdown_succeed() {
        val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        PdfDocumentController.drawTape(canvas, NoteTapeItem(x = 20f, y = 20f, width = 200f, revealed = false), 1f)
        PdfDocumentController.drawTape(canvas, NoteTapeItem(x = 20f, y = 90f, width = 200f, revealed = true), 1f)
        for (kind in StickerKind.entries) {
            PdfDocumentController.drawSticker(
                canvas,
                NoteStickerItem(kind = kind, x = 40f, y = 180f, width = 240f, height = 180f, label = kind.label)
            )
        }
        bmp.recycle()

        val natCurve = BrushFactory.pressureCurveSpec(PressureSensitivity.NATURAL)
        assertThat(natCurve.minMappedPressure).isAtLeast(0.75f)
        assertThat(natCurve.minMappedPressure).isAtMost(0.85f)
        assertThat(BrushFactory.mapStylusPressure(0.10f, PressureSensitivity.SOFT))
            .isLessThan(BrushFactory.mapStylusPressure(0.85f, PressureSensitivity.SOFT))
        assertThat(BrushFactory.mapStylusPressure(0.95f, PressureSensitivity.NATURAL))
            .isAtLeast(0.97f)

        val summary = NotebookSummary(title = "Spec", documentKind = DocumentKind.TEXT_DOCUMENT)
        val page = NotePageData(
            textBlocks = listOf(
                TextDocBlock(type = TextBlockType.H1, text = "Title"),
                TextDocBlock(type = TextBlockType.CHECKLIST, text = "Task", checked = true),
                TextDocBlock(type = TextBlockType.CALLOUT, text = "Note")
            )
        )
        val md = PdfDocumentController.exportTextDocumentToMarkdown(summary, listOf(page))
        assertThat(md).contains("# Title")
        assertThat(md).contains("- [x] Task")
        assertThat(md).contains("> Note")
    }
}
