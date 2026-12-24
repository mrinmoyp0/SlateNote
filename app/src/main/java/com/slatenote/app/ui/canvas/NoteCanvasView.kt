package com.slatenote.app.ui.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.rendering.android.view.ViewStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.input.motionprediction.MotionEventPredictor
import com.slatenote.app.data.NoteRepository
import com.slatenote.app.ink.ActiveStroke
import com.slatenote.app.ink.BrushFactory
import com.slatenote.app.ink.InkGeometryUtils
import com.slatenote.app.ink.LassoSelectionState
import com.slatenote.app.ink.PageSnapshot
import com.slatenote.app.ink.PageUndoManager
import com.slatenote.app.ink.RecognizedShape
import com.slatenote.app.ink.ShapeAndGestureRecognizer
import com.slatenote.app.model.DEFAULT_LAYER_ID
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StickerKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.model.WHITEBOARD_CANVAS_SIZE
import com.slatenote.app.pdf.PdfDocumentController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class WhiteboardMinimapState(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val viewportNorm: RectF,
    val itemDotsNorm: List<PointF>
)

/**
 * Low-latency, 144Hz tablet canvas powered by Jetpack Ink [InProgressStrokesView] +
 * [MotionEventPredictor], enhanced with Goodnotes-parity features:
 * - Whiteboard infinite canvas + minimap telemetry
 * - Layers (visibility, locking, active layer routing)
 * - Draw & Hold shape snapping, Scribble-to-Erase, Circle-to-Lasso
 * - Interactive Ruler with edge-snapped stroke drawing
 * - Study Tape (draw & tap-to-reveal), Stickers, Image Crop & Object Lock
 * - Alignment snap guides + 2-finger tap Undo / 3-finger tap Redo + Laser pointer
 */
@SuppressLint("ViewConstructor")
class NoteCanvasView(
    context: Context,
    private val repository: NoteRepository
) : FrameLayout(context) {

    interface Callbacks {
        fun onUndoRedoChanged(canUndo: Boolean, canRedo: Boolean)
        fun onZoomChanged(zoom: Float)
        fun onSelectionChanged(selection: LassoSelectionState, selectionScreenBounds: RectF?)
        fun onPageContentMutated(
            pageId: String,
            layers: List<NoteLayer>,
            strokes: List<ActiveStroke>,
            textBoxes: List<NoteTextBox>,
            images: List<NoteImageItem>,
            tapes: List<NoteTapeItem>,
            stickers: List<NoteStickerItem>
        )
        fun onRequestEditTextBox(textBox: NoteTextBox, isNew: Boolean)
        fun onRequestEditSticker(sticker: NoteStickerItem)
        fun onSelectedTextBoxChanged(textBox: NoteTextBox?)
        fun onSelectedImageChanged(image: NoteImageItem?)
        fun onSelectedStickerChanged(sticker: NoteStickerItem?)
        fun onSelectedTapeChanged(tape: NoteTapeItem?)
        fun onRulerMoved(centerX: Float, centerY: Float, angleDegrees: Float)
        fun onMinimapUpdated(minimap: WhiteboardMinimapState?)
        fun onNotice(message: String)
    }

    var callbacks: Callbacks? = null

    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pdfLoadJob: Job? = null
    private val uiHandler = Handler(Looper.getMainLooper())

    private val canvasStrokeRenderer = CanvasStrokeRenderer.create()
    private val dryPageView = DryPageView(context)
    private val inProgressStrokesView = InProgressStrokesView(context)
    private val motionEventPredictor: MotionEventPredictor

    private var currentNotebookId: String = ""
    private var currentPage: NotePageData = NotePageData()
    private val layers = mutableListOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1"))
    private var activeLayerId: String = DEFAULT_LAYER_ID

    private val activeStrokes = mutableListOf<ActiveStroke>()
    private val textBoxes = mutableListOf<NoteTextBox>()
    private val images = mutableListOf<NoteImageItem>()
    private val tapes = mutableListOf<NoteTapeItem>()
    private val stickers = mutableListOf<NoteStickerItem>()
    private val undoManager = PageUndoManager<PageSnapshot>()

    private val imageBitmapCache = mutableMapOf<String, Bitmap>()
    private var currentPdfBitmap: Bitmap? = null
    private var currentPdfWidthBucket: Int = 0

    // Viewport camera transforms
    private var zoom: Float = 1f
    private var panX: Float = 0f
    private var panY: Float = 0f
    private var hasUserAdjustedViewport: Boolean = false
    private val worldToViewMatrix = Matrix()
    private val viewToWorldMatrix = Matrix()

    // Tool & Moto Pen Pro configuration
    private var activeTool: EditorTool = EditorTool.PEN
    private var workspaceConfig: PenWorkspaceConfig = PenWorkspaceConfig()

    private enum class GestureMode {
        NONE,
        PAN_ZOOM,
        INK,
        RULER_INK,
        HOLD_SHAPE_ADJUST,
        ERASE,
        LASSO_DRAW,
        LASSO_MOVE,
        LASSO_RESIZE,
        SHAPE_DRAW,
        TAPE_DRAW,
        TAPE_DRAG,
        TEXT_DRAG,
        IMAGE_DRAG,
        IMAGE_RESIZE,
        STICKER_DRAG,
        STICKER_RESIZE,
        RULER_DRAG,
        RULER_ROTATE,
        LASER
    }

    private var gestureMode = GestureMode.NONE
    private var activeInkPointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var activeInProgressStrokeId: InProgressStrokeId? = null
    private var activeInkStyle: PenStyle = PenStyle.PRESSURE_PEN
    private var activeInkColorArgb: Long = 0xFF0F172A
    private val activeInkPoints = mutableListOf<PointF>()
    private var holdAnchorWorld = PointF()
    private var snappedHoldShape: RecognizedShape? = null
    private var holdShapeBrush: Brush? = null

    private val holdToSnapRunnable = Runnable { onDrawHoldTimerFired() }

    // Ruler interaction state
    private val rulerHalfLen = 380f
    private val rulerHalfThick = 36f
    private var rulerLocalX = 620f
    private var rulerLocalY = 680f
    private var rulerLocalAngle = 0f
    private var rulerDragStartWorld = PointF()
    private var rulerDragOriginCenter = PointF()
    private var rulerLineStart = PointF()
    private var rulerLineEnd = PointF()
    private var rulerLineBrush: Brush? = null

    // Eraser drag state
    private var lastEraseWorldX = 0f
    private var lastEraseWorldY = 0f
    private var eraseUndoPushed = false
    private var currentEraseWorldPoint: PointF? = null

    // Shape & Tape creation drag state
    private var shapeStartWorld = PointF()
    private var shapeEndWorld = PointF()
    private var shapePreviewBrush: Brush? = null
    private var tapeStartWorld = PointF()
    private var tapeEndWorld = PointF()

    // Lasso state
    private val lassoPathWorld = mutableListOf<PointF>()
    private var lassoSelection = LassoSelectionState()
    private var lassoDragAnchorWorld = PointF()
    private var lassoLiveDx = 0f
    private var lassoLiveDy = 0f
    private var lassoLiveScale = 1f
    private var lassoResizePivot = PointF()
    private var lassoStartDistance = 1f

    // Selection & item drag state
    private var selectedTextBoxId: String? = null
    private var selectedImageId: String? = null
    private var selectedStickerId: String? = null
    private var selectedTapeId: String? = null
    private var itemDragStartWorld = PointF()
    private var itemMovedDuringDrag = false
    private var itemUndoPushed = false
    private var pendingNewTextTapWorld = PointF()

    // Alignment snap guides (world space)
    private var activeSnapGuideX: Float? = null
    private var activeSnapGuideY: Float? = null

    // Hover state for Moto Pen Pro
    private var hoverWorldPoint: PointF? = null
    private var hoverUsesEraserCursor: Boolean = false

    // Multi-finger pan/zoom & 2/3-finger tap Undo/Redo
    private var lastPanFocusX = 0f
    private var lastPanFocusY = 0f
    private var lastPanPointerCount = 0
    private var panGestureStartTimeMs = 0L
    private var panStartFocusX = 0f
    private var panStartFocusY = 0f
    private var panPeakPointers = 0
    private var panMovedBeyondTap = false

    // Laser trail points
    private data class LaserPoint(val x: Float, val y: Float, val timeMs: Long)
    private val laserPoints = mutableListOf<LaserPoint>()

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                if (!factor.isFinite() || factor <= 0f) return false
                if (abs(factor - 1f) > 0.03f) {
                    panMovedBeyondTap = true
                }
                applyZoomAround(zoom * factor, detector.focusX, detector.focusY)
                return true
            }
        }
    )

    init {
        setBackgroundColor(0xFFE5EAF0.toInt())
        addView(dryPageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(inProgressStrokesView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        inProgressStrokesView.eagerInit()
        motionEventPredictor = MotionEventPredictor.newInstance(inProgressStrokesView)

        inProgressStrokesView.addFinishedStrokesListener(object : InProgressStrokesFinishedListener {
            override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
                if (strokes.isEmpty()) return
                val snapshotBefore = captureSnapshot()
                val added = strokes.values.map { stroke ->
                    ActiveStroke(
                        id = UUID.randomUUID().toString(),
                        penStyle = activeInkStyle,
                        rawColorArgb = activeInkColorArgb,
                        stroke = stroke,
                        layerId = activeLayerId
                    )
                }
                undoManager.recordBeforeMutation(snapshotBefore)
                activeStrokes.addAll(added)
                dryPageView.invalidate()
                inProgressStrokesView.removeFinishedStrokes(strokes.keys)
                notifyContentMutated()
            }
        })
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && !hasUserAdjustedViewport) {
            fitPageToViewport()
        }
    }

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        pdfLoadJob?.cancel()
        viewScope.cancel()
        recycleBitmaps()
        super.onDetachedFromWindow()
    }

    fun setToolAndConfig(tool: EditorTool, config: PenWorkspaceConfig) {
        val toolChanged = activeTool != tool
        val rulerChanged = workspaceConfig.showRuler != config.showRuler
        activeTool = tool
        workspaceConfig = config
        if (gestureMode != GestureMode.RULER_DRAG && gestureMode != GestureMode.RULER_ROTATE) {
            rulerLocalX = config.rulerCenterX
            rulerLocalY = config.rulerCenterY
            rulerLocalAngle = config.rulerAngleDegrees
        }
        if (toolChanged) {
            if (tool != EditorTool.LASSO && !lassoSelection.isEmpty) {
                clearLassoSelection()
            }
            if (tool != EditorTool.TEXT) {
                selectedTextBoxId = null
                callbacks?.onSelectedTextBoxChanged(null)
            }
            if (tool != EditorTool.IMAGE) {
                selectedImageId = null
                callbacks?.onSelectedImageChanged(null)
            }
            if (tool != EditorTool.STICKER) {
                selectedStickerId = null
                callbacks?.onSelectedStickerChanged(null)
            }
            if (tool != EditorTool.TAPE) {
                selectedTapeId = null
                callbacks?.onSelectedTapeChanged(null)
            }
            dryPageView.invalidate()
        } else if (rulerChanged) {
            dryPageView.invalidate()
        }
    }

    fun bindPage(notebookId: String, page: NotePageData, resetViewport: Boolean) {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        inProgressStrokesView.cancelUnfinishedStrokes()
        resetGestureState()

        val pageChanged = currentNotebookId != notebookId || currentPage.id != page.id
        currentNotebookId = notebookId
        currentPage = page

        if (pageChanged) {
            undoManager.clear()
            selectedTextBoxId = null
            selectedImageId = null
            selectedStickerId = null
            selectedTapeId = null
            lassoSelection = LassoSelectionState()
            callbacks?.onSelectionChanged(lassoSelection, null)
            callbacks?.onSelectedTextBoxChanged(null)
            callbacks?.onSelectedImageChanged(null)
            callbacks?.onSelectedStickerChanged(null)
            callbacks?.onSelectedTapeChanged(null)
            recycleBitmaps()
        }

        layers.clear()
        layers.addAll(
            page.layers.ifEmpty { listOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1")) }
        )
        if (layers.none { it.id == activeLayerId }) {
            activeLayerId = layers.first().id
        }

        activeStrokes.clear()
        page.strokes.forEach { ser ->
            val decoded = BrushFactory.decodeStroke(ser)
            if (decoded != null) {
                activeStrokes.add(
                    ActiveStroke(
                        id = ser.id,
                        penStyle = ser.penStyle,
                        rawColorArgb = ser.colorArgb,
                        stroke = decoded,
                        layerId = ser.layerId
                    )
                )
            }
        }
        textBoxes.clear()
        textBoxes.addAll(page.textBoxes)
        images.clear()
        images.addAll(page.images)
        tapes.clear()
        tapes.addAll(page.tapes)
        stickers.clear()
        stickers.addAll(page.stickers)

        preloadImageAssets()
        loadPdfPageIfNeeded()

        if (resetViewport || pageChanged) {
            hasUserAdjustedViewport = false
            fitPageToViewport()
        }
        dryPageView.invalidate()
        emitMinimapState()
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
    }

    fun updatePageAppearance(page: NotePageData) {
        currentPage = currentPage.copy(
            template = page.template,
            paperColor = page.paperColor,
            bookmarked = page.bookmarked
        )
        if (page.layers.isNotEmpty() && page.layers != layers) {
            layers.clear()
            layers.addAll(page.layers)
            if (layers.none { it.id == activeLayerId }) {
                activeLayerId = layers.first().id
            }
        }
        dryPageView.invalidate()
    }

    fun isWhiteboardPage(): Boolean = currentPage.width >= 8000f

    fun fitPageToViewport() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        if (isWhiteboardPage()) {
            zoom = 1.0f
            panX = vw * 0.5f - (currentPage.width * 0.5f) * zoom
            panY = vh * 0.5f - (currentPage.height * 0.5f) * zoom
            if (rulerLocalX < 1000f && rulerLocalY < 1000f) {
                rulerLocalX = currentPage.width * 0.5f
                rulerLocalY = currentPage.height * 0.5f
                callbacks?.onRulerMoved(rulerLocalX, rulerLocalY, rulerLocalAngle)
            }
        } else {
            val pad = 36f * resources.displayMetrics.density
            val availW = (vw - pad * 2f).coerceAtLeast(100f)
            val availH = (vh - pad * 2f).coerceAtLeast(100f)
            val fitScale = min(availW / currentPage.width, availH / currentPage.height)
                .coerceIn(0.35f, 2.5f)
            zoom = fitScale
            panX = (vw - currentPage.width * zoom) * 0.5f
            panY = max(pad, (vh - currentPage.height * zoom) * 0.5f)
        }
        updateMatrices()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        emitMinimapState()
    }

    fun jumpToWhiteboardContent() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val bounds = computeAllContentBounds()
        if (bounds == null) {
            fitPageToViewport()
            return
        }
        val fitScale = min((vw - 120f) / max(400f, bounds.width()), (vh - 120f) / max(400f, bounds.height()))
            .coerceIn(0.35f, 1.5f)
        zoom = fitScale
        panX = vw * 0.5f - bounds.centerX() * zoom
        panY = vh * 0.5f - bounds.centerY() * zoom
        hasUserAdjustedViewport = true
        updateMatrices()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitMinimapState()
    }

    fun resetRulerToViewportCenter() {
        val center = viewToWorld(width * 0.5f, height * 0.5f)
        rulerLocalX = center.x
        rulerLocalY = center.y
        rulerLocalAngle = 0f
        callbacks?.onRulerMoved(rulerLocalX, rulerLocalY, rulerLocalAngle)
        dryPageView.invalidate()
    }

    // Layer operations
    fun getLayers(): List<NoteLayer> = layers.toList()
    fun getActiveLayerId(): String = activeLayerId

    fun setActiveLayer(layerId: String) {
        if (layers.any { it.id == layerId }) {
            activeLayerId = layerId
        }
    }

    fun addLayer(name: String = "Layer ${layers.size + 1}") {
        undoManager.recordBeforeMutation(captureSnapshot())
        val layer = NoteLayer(name = name)
        layers.add(layer)
        activeLayerId = layer.id
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun toggleLayerVisibility(layerId: String) {
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        layers[idx] = layers[idx].copy(visible = !layers[idx].visible)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun toggleLayerLock(layerId: String) {
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        layers[idx] = layers[idx].copy(locked = !layers[idx].locked)
        notifyContentMutated()
    }

    fun renameLayer(layerId: String, newName: String) {
        val clean = newName.trim().ifBlank { return }
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        layers[idx] = layers[idx].copy(name = clean)
        notifyContentMutated()
    }

    fun deleteLayer(layerId: String) {
        if (layers.size <= 1) return
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        layers.removeAt(idx)
        activeStrokes.removeAll { it.layerId == layerId }
        textBoxes.removeAll { it.layerId == layerId }
        images.removeAll { it.layerId == layerId }
        tapes.removeAll { it.layerId == layerId }
        stickers.removeAll { it.layerId == layerId }
        if (activeLayerId == layerId) {
            activeLayerId = layers.first().id
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun undo() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.undo(captureSnapshot()) ?: return
        applySnapshot(restored)
    }

    fun redo() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.redo(captureSnapshot()) ?: return
        applySnapshot(restored)
    }

    fun clearPageContent() {
        if (activeStrokes.isEmpty() && textBoxes.isEmpty() && images.isEmpty() && tapes.isEmpty() && stickers.isEmpty()) {
            return
        }
        inProgressStrokesView.cancelUnfinishedStrokes()
        undoManager.recordBeforeMutation(captureSnapshot())
        activeStrokes.clear()
        textBoxes.clear()
        images.clear()
        tapes.clear()
        stickers.clear()
        clearLassoSelection()
        selectedTextBoxId = null
        selectedImageId = null
        selectedStickerId = null
        selectedTapeId = null
        callbacks?.onSelectedTextBoxChanged(null)
        callbacks?.onSelectedImageChanged(null)
        callbacks?.onSelectedStickerChanged(null)
        callbacks?.onSelectedTapeChanged(null)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun upsertTextBox(textBox: NoteTextBox) {
        val cleanText = textBox.text.trimEnd()
        val existingIdx = textBoxes.indexOfFirst { it.id == textBox.id }
        if (cleanText.isBlank()) {
            if (existingIdx >= 0) {
                undoManager.recordBeforeMutation(captureSnapshot())
                textBoxes.removeAt(existingIdx)
                if (selectedTextBoxId == textBox.id) {
                    selectedTextBoxId = null
                    callbacks?.onSelectedTextBoxChanged(null)
                }
                dryPageView.invalidate()
                notifyContentMutated()
            }
            return
        }
        undoManager.recordBeforeMutation(captureSnapshot())
        val updated = textBox.copy(
            text = cleanText,
            layerId = if (existingIdx >= 0) textBox.layerId else activeLayerId
        )
        if (existingIdx >= 0) {
            textBoxes[existingIdx] = updated
        } else {
            textBoxes.add(updated)
        }
        selectedTextBoxId = updated.id
        callbacks?.onSelectedTextBoxChanged(updated)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun toggleTextBoxLock(textBoxId: String) {
        val idx = textBoxes.indexOfFirst { it.id == textBoxId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        val next = textBoxes[idx].copy(locked = !textBoxes[idx].locked)
        textBoxes[idx] = next
        if (selectedTextBoxId == textBoxId) callbacks?.onSelectedTextBoxChanged(next)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun deleteTextBox(textBoxId: String) {
        val idx = textBoxes.indexOfFirst { it.id == textBoxId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        textBoxes.removeAt(idx)
        if (selectedTextBoxId == textBoxId) {
            selectedTextBoxId = null
            callbacks?.onSelectedTextBoxChanged(null)
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun addImageItem(fileName: String, bmpWidth: Int, bmpHeight: Int) {
        val center = viewToWorld(width * 0.5f, height * 0.45f)
        val targetWidth = min(currentPage.width * 0.42f, 520f).coerceAtLeast(240f)
        val aspect = if (bmpWidth > 0) bmpHeight.toFloat() / bmpWidth.toFloat() else 0.75f
        val targetHeight = (targetWidth * aspect).coerceIn(140f, 700f)
        val item = NoteImageItem(
            fileName = fileName,
            x = (center.x - targetWidth * 0.5f).coerceIn(20f, currentPage.width - targetWidth),
            y = (center.y - targetHeight * 0.5f).coerceIn(20f, currentPage.height - targetHeight),
            width = targetWidth,
            height = targetHeight,
            layerId = activeLayerId
        )
        undoManager.recordBeforeMutation(captureSnapshot())
        images.add(item)
        preloadImageAssets()
        selectedImageId = item.id
        callbacks?.onSelectedImageChanged(item)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun updateImageCrop(imageId: String, left: Float, top: Float, right: Float, bottom: Float) {
        val idx = images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        val img = images[idx]
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn(l + 0.08f, 1f)
        val b = bottom.coerceIn(t + 0.08f, 1f)
        val oldAspect = ((img.cropBottom - img.cropTop) / (img.cropRight - img.cropLeft).coerceAtLeast(0.05f))
        val newAspect = ((b - t) / (r - l).coerceAtLeast(0.05f))
        val updatedHeight = (img.height * (newAspect / oldAspect.coerceAtLeast(0.05f))).coerceIn(60f, 1200f)
        undoManager.recordBeforeMutation(captureSnapshot())
        val updated = img.copy(
            cropLeft = l,
            cropTop = t,
            cropRight = r,
            cropBottom = b,
            height = updatedHeight
        )
        images[idx] = updated
        if (selectedImageId == imageId) callbacks?.onSelectedImageChanged(updated)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun toggleImageLock(imageId: String) {
        val idx = images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        val next = images[idx].copy(locked = !images[idx].locked)
        images[idx] = next
        if (selectedImageId == imageId) callbacks?.onSelectedImageChanged(next)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun deleteImageItem(imageId: String) {
        val idx = images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        images.removeAt(idx)
        if (selectedImageId == imageId) {
            selectedImageId = null
            callbacks?.onSelectedImageChanged(null)
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun addSticker(kind: StickerKind, label: String = kind.label) {
        if (!isActiveLayerEditable()) return
        val center = viewToWorld(width * 0.5f, height * 0.45f)
        val isBadge = kind.name.startsWith("BADGE_")
        val w = if (isBadge) 220f else 280f
        val h = if (isBadge) 74f else 190f
        val item = NoteStickerItem(
            kind = kind,
            x = (center.x - w * 0.5f).coerceIn(16f, currentPage.width - w),
            y = (center.y - h * 0.5f).coerceIn(16f, currentPage.height - h),
            width = w,
            height = h,
            label = label,
            layerId = activeLayerId
        )
        undoManager.recordBeforeMutation(captureSnapshot())
        stickers.add(item)
        selectedStickerId = item.id
        callbacks?.onSelectedStickerChanged(item)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun updateStickerLabel(stickerId: String, label: String) {
        val idx = stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        val next = stickers[idx].copy(label = label)
        stickers[idx] = next
        if (selectedStickerId == stickerId) callbacks?.onSelectedStickerChanged(next)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun toggleStickerLock(stickerId: String) {
        val idx = stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        val next = stickers[idx].copy(locked = !stickers[idx].locked)
        stickers[idx] = next
        if (selectedStickerId == stickerId) callbacks?.onSelectedStickerChanged(next)
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun deleteSticker(stickerId: String) {
        val idx = stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        stickers.removeAt(idx)
        if (selectedStickerId == stickerId) {
            selectedStickerId = null
            callbacks?.onSelectedStickerChanged(null)
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun revealAllTapes(reveal: Boolean) {
        if (tapes.isEmpty()) return
        undoManager.recordBeforeMutation(captureSnapshot())
        for (i in tapes.indices) {
            tapes[i] = tapes[i].copy(revealed = reveal)
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun deleteTape(tapeId: String) {
        val idx = tapes.indexOfFirst { it.id == tapeId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(captureSnapshot())
        tapes.removeAt(idx)
        if (selectedTapeId == tapeId) {
            selectedTapeId = null
            callbacks?.onSelectedTapeChanged(null)
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun deleteLassoSelection() {
        if (lassoSelection.isEmpty) return
        undoManager.recordBeforeMutation(captureSnapshot())
        activeStrokes.removeAll { it.id in lassoSelection.strokeIds }
        textBoxes.removeAll { it.id in lassoSelection.textBoxIds }
        images.removeAll { it.id in lassoSelection.imageIds }
        tapes.removeAll { it.id in lassoSelection.tapeIds }
        stickers.removeAll { it.id in lassoSelection.stickerIds }
        clearLassoSelection()
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun duplicateLassoSelection() {
        if (lassoSelection.isEmpty) return
        undoManager.recordBeforeMutation(captureSnapshot())
        val offset = 36f
        val newStrokeIds = mutableSetOf<String>()
        val newTextIds = mutableSetOf<String>()
        val newImageIds = mutableSetOf<String>()
        val newTapeIds = mutableSetOf<String>()
        val newStickerIds = mutableSetOf<String>()

        activeStrokes.filter { it.id in lassoSelection.strokeIds }.forEach { src ->
            val moved = InkGeometryUtils.transformStroke(src.stroke, offset, offset)
            val id = UUID.randomUUID().toString()
            activeStrokes.add(src.copy(id = id, stroke = moved))
            newStrokeIds.add(id)
        }
        textBoxes.filter { it.id in lassoSelection.textBoxIds }.forEach { tb ->
            val copy = tb.copy(id = UUID.randomUUID().toString(), x = tb.x + offset, y = tb.y + offset)
            textBoxes.add(copy)
            newTextIds.add(copy.id)
        }
        images.filter { it.id in lassoSelection.imageIds }.forEach { img ->
            val copy = img.copy(id = UUID.randomUUID().toString(), x = img.x + offset, y = img.y + offset)
            images.add(copy)
            newImageIds.add(copy.id)
        }
        tapes.filter { it.id in lassoSelection.tapeIds }.forEach { tape ->
            val copy = tape.copy(id = UUID.randomUUID().toString(), x = tape.x + offset, y = tape.y + offset)
            tapes.add(copy)
            newTapeIds.add(copy.id)
        }
        stickers.filter { it.id in lassoSelection.stickerIds }.forEach { st ->
            val copy = st.copy(id = UUID.randomUUID().toString(), x = st.x + offset, y = st.y + offset)
            stickers.add(copy)
            newStickerIds.add(copy.id)
        }

        lassoSelection = LassoSelectionState(newStrokeIds, newTextIds, newImageIds, newTapeIds, newStickerIds)
        dryPageView.invalidate()
        emitSelectionScreenBounds()
        notifyContentMutated()
    }

    fun recolorLassoSelection(newColorArgb: Long) {
        if (lassoSelection.strokeIds.isEmpty() && lassoSelection.textBoxIds.isEmpty()) return
        undoManager.recordBeforeMutation(captureSnapshot())
        for (i in activeStrokes.indices) {
            val s = activeStrokes[i]
            if (s.id in lassoSelection.strokeIds) {
                val recolored = InkGeometryUtils.recolorStroke(s.stroke, s.penStyle, newColorArgb)
                activeStrokes[i] = s.copy(rawColorArgb = newColorArgb, stroke = recolored)
            }
        }
        for (i in textBoxes.indices) {
            val tb = textBoxes[i]
            if (tb.id in lassoSelection.textBoxIds) {
                textBoxes[i] = tb.copy(colorArgb = newColorArgb)
            }
        }
        dryPageView.invalidate()
        notifyContentMutated()
    }

    fun clearLassoSelection() {
        lassoSelection = LassoSelectionState()
        lassoPathWorld.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        callbacks?.onSelectionChanged(lassoSelection, null)
        dryPageView.invalidate()
    }

    fun setOverlayMaskRects(rects: List<RectF>) {
        if (rects.isEmpty()) {
            inProgressStrokesView.maskPath = null
        } else {
            val path = Path()
            rects.forEach { path.addRect(it, Path.Direction.CW) }
            inProgressStrokesView.maskPath = path
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked in listOf(
                MotionEvent.ACTION_HOVER_ENTER,
                MotionEvent.ACTION_HOVER_MOVE,
                MotionEvent.ACTION_HOVER_EXIT
            )
        ) {
            val toolType = event.getToolType(0)
            if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                if (event.actionMasked == MotionEvent.ACTION_HOVER_EXIT) {
                    hoverWorldPoint = null
                    hoverUsesEraserCursor = false
                } else if (workspaceConfig.showHoverCursor) {
                    hoverWorldPoint = viewToWorld(event.x, event.y)
                    hoverUsesEraserCursor =
                        toolType == MotionEvent.TOOL_TYPE_ERASER ||
                        activeTool == EditorTool.ERASER ||
                        ((event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0 &&
                            workspaceConfig.stylusButtonAction == StylusButtonAction.ERASER)
                } else {
                    hoverWorldPoint = null
                }
                dryPageView.invalidate()
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val actionMasked = ev.actionMasked
        val actionIdx = ev.actionIndex
        val primaryToolType = ev.getToolType(0)
        val isStylusOrEraser = primaryToolType == MotionEvent.TOOL_TYPE_STYLUS ||
            primaryToolType == MotionEvent.TOOL_TYPE_ERASER

        if (actionMasked == MotionEvent.ACTION_CANCEL || (ev.flags and MotionEvent.FLAG_CANCELED) != 0) {
            cancelActiveInteractions(ev)
            return true
        }

        // Transition smoothly to multi-finger pan/zoom (and track 2/3-finger taps)
        if (actionMasked == MotionEvent.ACTION_POINTER_DOWN && ev.pointerCount >= 2) {
            cancelActiveInteractions(ev)
            if (gestureMode != GestureMode.PAN_ZOOM) {
                panGestureStartTimeMs = SystemClock.uptimeMillis()
                panStartFocusX = averageX(ev)
                panStartFocusY = averageY(ev)
                panMovedBeyondTap = false
            }
            gestureMode = GestureMode.PAN_ZOOM
            panPeakPointers = max(panPeakPointers, ev.pointerCount)
            lastPanFocusX = averageX(ev)
            lastPanFocusY = averageY(ev)
            lastPanPointerCount = ev.pointerCount
            scaleGestureDetector.onTouchEvent(ev)
            return true
        }

        if (gestureMode == GestureMode.PAN_ZOOM) {
            handlePanZoomTouch(ev)
            return true
        }

        // Interactive Ruler intercept (drag/rotate ruler before canvas tools)
        if (actionMasked == MotionEvent.ACTION_DOWN && workspaceConfig.showRuler) {
            val worldPt = viewToWorld(ev.x, ev.y)
            val hitRuler = hitTestRuler(worldPt.x, worldPt.y)
            if (hitRuler == RulerHit.ROTATE_HANDLE) {
                gestureMode = GestureMode.RULER_ROTATE
                return true
            } else if (hitRuler == RulerHit.BODY) {
                gestureMode = GestureMode.RULER_DRAG
                rulerDragStartWorld = worldPt
                rulerDragOriginCenter = PointF(rulerLocalX, rulerLocalY)
                return true
            }
        }

        if (gestureMode == GestureMode.RULER_DRAG || gestureMode == GestureMode.RULER_ROTATE) {
            handleRulerTouch(ev)
            return true
        }

        // Tapping a study tape in PAN or PEN-finger mode reveals/hides it seamlessly
        if (actionMasked == MotionEvent.ACTION_DOWN && primaryToolType == MotionEvent.TOOL_TYPE_FINGER && workspaceConfig.stylusOnlyMode) {
            val worldPt = viewToWorld(ev.x, ev.y)
            val tappedTape = findVisibleUnlockedTapeAt(worldPt.x, worldPt.y, includeLocked = true)
            if (tappedTape != null && activeTool in listOf(EditorTool.PAN, EditorTool.PEN, EditorTool.HIGHLIGHTER, EditorTool.TAPE)) {
                val idx = tapes.indexOfFirst { it.id == tappedTape.id }
                if (idx >= 0) {
                    undoManager.recordBeforeMutation(captureSnapshot())
                    tapes[idx] = tapes[idx].copy(revealed = !tapes[idx].revealed)
                    dryPageView.invalidate()
                    notifyContentMutated()
                    return true
                }
            }
        }

        // Palm Rejection: Fingers strictly pan/zoom when stylusOnlyMode is ON (except object tools)
        if (actionMasked == MotionEvent.ACTION_DOWN) {
            hoverWorldPoint = null
            val objectTools = activeTool in listOf(EditorTool.TEXT, EditorTool.IMAGE, EditorTool.STICKER, EditorTool.TAPE)
            val shouldFingerPan = (primaryToolType == MotionEvent.TOOL_TYPE_FINGER && workspaceConfig.stylusOnlyMode && !objectTools) ||
                activeTool == EditorTool.PAN
            if (shouldFingerPan) {
                gestureMode = GestureMode.PAN_ZOOM
                panGestureStartTimeMs = SystemClock.uptimeMillis()
                panStartFocusX = ev.x
                panStartFocusY = ev.y
                panPeakPointers = 1
                panMovedBeyondTap = false
                lastPanFocusX = ev.x
                lastPanFocusY = ev.y
                lastPanPointerCount = 1
                scaleGestureDetector.onTouchEvent(ev)
                return true
            }
        }

        val effectiveTool = resolveEffectiveTool(ev, actionIdx)

        when (effectiveTool) {
            EditorTool.PEN, EditorTool.HIGHLIGHTER -> handleInkTouch(ev, effectiveTool)
            EditorTool.ERASER -> handleEraserTouch(ev)
            EditorTool.LASSO -> handleLassoTouch(ev)
            EditorTool.SHAPE -> handleShapeTouch(ev)
            EditorTool.TAPE -> handleTapeTouch(ev)
            EditorTool.TEXT -> handleTextTouch(ev)
            EditorTool.STICKER -> handleStickerTouch(ev)
            EditorTool.IMAGE -> handleImageTouch(ev)
            EditorTool.LASER -> handleLaserTouch(ev)
            EditorTool.PAN -> handlePanZoomTouch(ev)
        }

        if (isStylusOrEraser && (actionMasked == MotionEvent.ACTION_UP || actionMasked == MotionEvent.ACTION_CANCEL)) {
            dryPageView.invalidate()
        }
        return true
    }

    private fun resolveEffectiveTool(ev: MotionEvent, pointerIndex: Int): EditorTool {
        val safeIdx = pointerIndex.coerceIn(0, ev.pointerCount - 1)
        val toolType = ev.getToolType(safeIdx)
        if (toolType == MotionEvent.TOOL_TYPE_ERASER) {
            return EditorTool.ERASER
        }
        val stylusBtnPressed = (ev.buttonState and
            (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0
        if (stylusBtnPressed && (toolType == MotionEvent.TOOL_TYPE_STYLUS || gestureMode == GestureMode.INK)) {
            return when (workspaceConfig.stylusButtonAction) {
                StylusButtonAction.ERASER -> EditorTool.ERASER
                StylusButtonAction.LASSO -> EditorTool.LASSO
                StylusButtonAction.NONE -> activeTool
            }
        }
        return activeTool
    }

    private fun isActiveLayerEditable(): Boolean {
        val layer = layers.find { it.id == activeLayerId } ?: return true
        if (!layer.visible) {
            callbacks?.onNotice("Active layer \"${layer.name}\" is hidden")
            return false
        }
        if (layer.locked) {
            callbacks?.onNotice("Active layer \"${layer.name}\" is locked")
            return false
        }
        return true
    }

    private fun isLayerEditable(layerId: String): Boolean {
        val layer = layers.find { it.id == layerId } ?: return true
        return layer.visible && !layer.locked
    }

    private fun isLayerVisible(layerId: String): Boolean {
        return layers.find { it.id == layerId }?.visible ?: true
    }

    private fun handlePanZoomTouch(ev: MotionEvent) {
        scaleGestureDetector.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                    panGestureStartTimeMs = SystemClock.uptimeMillis()
                    panStartFocusX = ev.x
                    panStartFocusY = ev.y
                    panPeakPointers = 1
                    panMovedBeyondTap = false
                } else {
                    panPeakPointers = max(panPeakPointers, ev.pointerCount)
                }
                lastPanFocusX = averageX(ev)
                lastPanFocusY = averageY(ev)
                lastPanPointerCount = ev.pointerCount
            }

            MotionEvent.ACTION_MOVE -> {
                val count = ev.pointerCount
                val fx = averageX(ev)
                val fy = averageY(ev)
                if (hypot(fx - panStartFocusX, fy - panStartFocusY) > 24f) {
                    panMovedBeyondTap = true
                }
                if (count == lastPanPointerCount && (count >= 2 || panMovedBeyondTap || activeTool == EditorTool.PAN || workspaceConfig.stylusOnlyMode)) {
                    val dx = fx - lastPanFocusX
                    val dy = fy - lastPanFocusY
                    if (abs(dx) > 0.1f || abs(dy) > 0.1f) {
                        panX += dx
                        panY += dy
                        clampPan()
                        hasUserAdjustedViewport = true
                        updateMatrices()
                        dryPageView.invalidate()
                        emitSelectionScreenBounds()
                        emitMinimapState()
                    }
                }
                lastPanFocusX = fx
                lastPanFocusY = fy
                lastPanPointerCount = count
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = ev.actionIndex
                lastPanFocusX = averageX(ev, excludeIndex = upIndex)
                lastPanFocusY = averageY(ev, excludeIndex = upIndex)
                lastPanPointerCount = (ev.pointerCount - 1).coerceAtLeast(0)
            }

            MotionEvent.ACTION_UP -> {
                val elapsed = SystemClock.uptimeMillis() - panGestureStartTimeMs
                if (!panMovedBeyondTap && elapsed <= 320L && workspaceConfig.twoFingerTapUndo) {
                    if (panPeakPointers == 2) {
                        undo()
                    } else if (panPeakPointers >= 3) {
                        redo()
                    }
                }
                gestureMode = GestureMode.NONE
                lastPanPointerCount = 0
                panPeakPointers = 0
            }

            MotionEvent.ACTION_CANCEL -> {
                gestureMode = GestureMode.NONE
                lastPanPointerCount = 0
                panPeakPointers = 0
            }
        }
    }

    private fun handleInkTouch(ev: MotionEvent, effectiveTool: EditorTool) {
        if (gestureMode == GestureMode.RULER_INK) {
            handleRulerInkTouch(ev)
            return
        }
        if (gestureMode == GestureMode.HOLD_SHAPE_ADJUST) {
            handleHoldShapeAdjustTouch(ev)
            return
        }

        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!isActiveLayerEditable()) return

                val style = if (effectiveTool == EditorTool.HIGHLIGHTER) {
                    PenStyle.HIGHLIGHTER
                } else {
                    workspaceConfig.activePenStyle
                }
                val color = if (effectiveTool == EditorTool.HIGHLIGHTER) {
                    workspaceConfig.highlighterColorArgb
                } else {
                    workspaceConfig.activeColorArgb
                }
                val size = if (effectiveTool == EditorTool.HIGHLIGHTER) {
                    workspaceConfig.highlighterSize
                } else {
                    workspaceConfig.thicknessPresets.getOrElse(workspaceConfig.activeThicknessIndex) { 5.2f }
                }
                activeInkStyle = style
                activeInkColorArgb = color
                val brush = BrushFactory.createBrush(style, color, size)

                // Check Ruler Edge Snap first
                if (workspaceConfig.showRuler) {
                    val snapped = ShapeAndGestureRecognizer.snapPointToRulerEdge(
                        worldX = worldPt.x,
                        worldY = worldPt.y,
                        rulerCenterX = rulerLocalX,
                        rulerCenterY = rulerLocalY,
                        rulerAngleDegrees = rulerLocalAngle,
                        rulerHalfLength = rulerHalfLen,
                        rulerHalfThickness = rulerHalfThick
                    )
                    if (snapped != null) {
                        gestureMode = GestureMode.RULER_INK
                        rulerLineStart = snapped
                        rulerLineEnd = snapped
                        rulerLineBrush = brush
                        dryPageView.invalidate()
                        return
                    }
                }

                requestUnbufferedDispatch(ev)
                motionEventPredictor.record(ev)
                updateMatrices()

                val pointerId = ev.getPointerId(0)
                activeInkPointerId = pointerId
                activeInProgressStrokeId = inProgressStrokesView.startStroke(
                    event = ev,
                    pointerId = pointerId,
                    brush = brush,
                    motionEventToWorldTransform = viewToWorldMatrix
                )
                activeInkPoints.clear()
                activeInkPoints.add(worldPt)
                holdAnchorWorld = worldPt
                holdShapeBrush = brush
                snappedHoldShape = null
                gestureMode = GestureMode.INK
                rescheduleHoldTimer()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.INK) return
                val strokeId = activeInProgressStrokeId ?: return
                val idx = ev.findPointerIndex(activeInkPointerId)
                if (idx < 0) return

                activeInkPoints.add(worldPt)
                if (hypot(worldPt.x - holdAnchorWorld.x, worldPt.y - holdAnchorWorld.y) > 14f / zoom) {
                    holdAnchorWorld = worldPt
                    rescheduleHoldTimer()
                }

                motionEventPredictor.record(ev)
                val predicted = motionEventPredictor.predict()
                try {
                    inProgressStrokesView.addToStroke(ev, activeInkPointerId, strokeId, predicted)
                } finally {
                    predicted?.recycle()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                if (gestureMode != GestureMode.INK) return
                uiHandler.removeCallbacks(holdToSnapRunnable)
                val pointerId = ev.getPointerId(ev.actionIndex)
                if (pointerId == activeInkPointerId) {
                    // Instant Scribble-to-Erase check on lift
                    if (workspaceConfig.scribbleToErase &&
                        ShapeAndGestureRecognizer.isScribbleEraseGesture(activeInkPoints)
                    ) {
                        inProgressStrokesView.cancelStroke(activeInProgressStrokeId!!, ev)
                        eraseStrokesUnderScribble(activeInkPoints)
                    } else {
                        activeInProgressStrokeId?.let { strokeId ->
                            inProgressStrokesView.finishStroke(ev, pointerId, strokeId)
                        }
                    }
                    activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                    activeInProgressStrokeId = null
                    activeInkPoints.clear()
                    holdShapeBrush = null
                    gestureMode = GestureMode.NONE
                }
            }
        }
    }

    private fun rescheduleHoldTimer() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        if (workspaceConfig.drawAndHoldShapes || workspaceConfig.scribbleToErase || workspaceConfig.circleToLasso) {
            uiHandler.postDelayed(holdToSnapRunnable, 460L)
        }
    }

    private fun onDrawHoldTimerFired() {
        if (gestureMode != GestureMode.INK || activeInkPoints.size < 6) return
        val strokeId = activeInProgressStrokeId ?: return

        if (workspaceConfig.scribbleToErase && ShapeAndGestureRecognizer.isScribbleEraseGesture(activeInkPoints)) {
            inProgressStrokesView.cancelStroke(strokeId, null)
            eraseStrokesUnderScribble(activeInkPoints)
            activeInkPointerId = MotionEvent.INVALID_POINTER_ID
            activeInProgressStrokeId = null
            activeInkPoints.clear()
            gestureMode = GestureMode.NONE
            dryPageView.invalidate()
            return
        }

        if (workspaceConfig.circleToLasso && ShapeAndGestureRecognizer.isClosedLassoLoop(activeInkPoints)) {
            val hitAny = activeStrokes.any {
                isLayerEditable(it.layerId) && InkGeometryUtils.strokeInsideLasso(it.stroke, activeInkPoints)
            } || textBoxes.any {
                !it.locked && isLayerEditable(it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + 24f, activeInkPoints)
            }
            if (hitAny) {
                inProgressStrokesView.cancelStroke(strokeId, null)
                selectLassoFromPolygon(activeInkPoints)
                activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                activeInProgressStrokeId = null
                activeInkPoints.clear()
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
                return
            }
        }

        if (workspaceConfig.drawAndHoldShapes) {
            val recognized = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(activeInkPoints)
            if (recognized != null) {
                inProgressStrokesView.cancelStroke(strokeId, null)
                activeInProgressStrokeId = null
                snappedHoldShape = recognized
                gestureMode = GestureMode.HOLD_SHAPE_ADJUST
                dryPageView.invalidate()
            }
        }
    }

    private fun handleHoldShapeAdjustTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        val shape = snappedHoldShape ?: return
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (shape.kind == ShapeKind.LINE) {
                    snappedHoldShape = shape.copy(endX = worldPt.x, endY = worldPt.y)
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                val brush = holdShapeBrush
                if (ev.actionMasked == MotionEvent.ACTION_UP && brush != null) {
                    val created = InkGeometryUtils.createShapeStroke(
                        kind = shape.kind,
                        startX = shape.startX,
                        startY = shape.startY,
                        endX = shape.endX,
                        endY = shape.endY,
                        brush = brush
                    )
                    if (created != null) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = activeInkStyle,
                                rawColorArgb = activeInkColorArgb,
                                stroke = created,
                                layerId = activeLayerId
                            )
                        )
                        notifyContentMutated()
                    }
                }
                snappedHoldShape = null
                holdShapeBrush = null
                activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                activeInkPoints.clear()
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun eraseStrokesUnderScribble(scribblePts: List<PointF>) {
        if (scribblePts.size < 2) return
        val bounds = ShapeAndGestureRecognizer.computeBounds(scribblePts)
        val pad = 16f
        val toRemove = activeStrokes.filter { active ->
            if (!isLayerEditable(active.layerId)) return@filter false
            val b = active.stroke.shape.computeBoundingBox() ?: return@filter false
            val overlapsBox = b.xMax >= bounds.left - pad && b.xMin <= bounds.right + pad &&
                b.yMax >= bounds.top - pad && b.yMin <= bounds.bottom + pad
            if (!overlapsBox) return@filter false
            var hit = false
            for (i in 1 until scribblePts.size step 2) {
                if (InkGeometryUtils.strokeIntersectsEraser(
                        active.stroke,
                        scribblePts[i - 1].x,
                        scribblePts[i - 1].y,
                        scribblePts[i].x,
                        scribblePts[i].y,
                        pad
                    )
                ) {
                    hit = true
                    break
                }
            }
            hit
        }
        if (toRemove.isNotEmpty()) {
            undoManager.recordBeforeMutation(captureSnapshot())
            val ids = toRemove.map { it.id }.toSet()
            activeStrokes.removeAll { it.id in ids }
            notifyContentMutated()
            callbacks?.onNotice("Scribble erased ${toRemove.size} stroke(s)")
        }
    }

    private fun handleRulerInkTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        val snapped = ShapeAndGestureRecognizer.snapPointToRulerEdge(
            worldX = worldPt.x,
            worldY = worldPt.y,
            rulerCenterX = rulerLocalX,
            rulerCenterY = rulerLocalY,
            rulerAngleDegrees = rulerLocalAngle,
            rulerHalfLength = rulerHalfLen,
            rulerHalfThickness = rulerHalfThick,
            snapMargin = 140f
        ) ?: worldPt

        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                rulerLineEnd = snapped
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                rulerLineEnd = snapped
                val brush = rulerLineBrush
                if (brush != null) {
                    val stroke = InkGeometryUtils.createShapeStroke(
                        kind = ShapeKind.LINE,
                        startX = rulerLineStart.x,
                        startY = rulerLineStart.y,
                        endX = rulerLineEnd.x,
                        endY = rulerLineEnd.y,
                        brush = brush
                    )
                    if (stroke != null) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = activeInkStyle,
                                rawColorArgb = activeInkColorArgb,
                                stroke = stroke,
                                layerId = activeLayerId
                            )
                        )
                        notifyContentMutated()
                    }
                }
                rulerLineBrush = null
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private enum class RulerHit { NONE, BODY, ROTATE_HANDLE }

    private fun hitTestRuler(wx: Float, wy: Float): RulerHit {
        val rad = Math.toRadians(rulerLocalAngle.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = wx - rulerLocalX
        val dy = wy - rulerLocalY
        val u = dx * cosA + dy * sinA
        val v = -dx * sinA + dy * cosA
        val handleDist = hypot(u - (rulerHalfLen - 34f), v)
        if (handleDist <= 30f / zoom.coerceAtLeast(0.5f)) {
            return RulerHit.ROTATE_HANDLE
        }
        if (abs(u) <= rulerHalfLen && abs(v) <= rulerHalfThick) {
            return RulerHit.BODY
        }
        return RulerHit.NONE
    }

    private fun handleRulerTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (gestureMode == GestureMode.RULER_DRAG) {
                    rulerLocalX = rulerDragOriginCenter.x + (worldPt.x - rulerDragStartWorld.x)
                    rulerLocalY = rulerDragOriginCenter.y + (worldPt.y - rulerDragStartWorld.y)
                } else if (gestureMode == GestureMode.RULER_ROTATE) {
                    var deg = Math.toDegrees(atan2((worldPt.y - rulerLocalY).toDouble(), (worldPt.x - rulerLocalX).toDouble())).toFloat()
                    for (snapDeg in listOf(0f, 45f, 90f, 135f, 180f, -45f, -90f, -135f, -180f)) {
                        if (abs(deg - snapDeg) <= 2.5f) {
                            deg = snapDeg
                            break
                        }
                    }
                    rulerLocalAngle = deg
                }
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                callbacks?.onRulerMoved(rulerLocalX, rulerLocalY, rulerLocalAngle)
                gestureMode = GestureMode.NONE
            }
        }
    }

    private fun handleEraserTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureMode = GestureMode.ERASE
                eraseUndoPushed = false
                lastEraseWorldX = worldPt.x
                lastEraseWorldY = worldPt.y
                currentEraseWorldPoint = worldPt
                eraseAtSegment(worldPt.x, worldPt.y, worldPt.x, worldPt.y)
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.ERASE) return
                currentEraseWorldPoint = worldPt
                eraseAtSegment(lastEraseWorldX, lastEraseWorldY, worldPt.x, worldPt.y)
                lastEraseWorldX = worldPt.x
                lastEraseWorldY = worldPt.y
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                currentEraseWorldPoint = null
                gestureMode = GestureMode.NONE
                if (eraseUndoPushed) {
                    notifyContentMutated()
                }
                dryPageView.invalidate()
            }
        }
    }

    private fun eraseAtSegment(x1: Float, y1: Float, x2: Float, y2: Float) {
        val radius = workspaceConfig.eraserRadius
        val highlighterOnly = workspaceConfig.eraserMode == EraserMode.HIGHLIGHTER_ONLY
        val toRemove = activeStrokes.filter { active ->
            isLayerEditable(active.layerId) &&
                (!highlighterOnly || active.penStyle == PenStyle.HIGHLIGHTER) &&
                InkGeometryUtils.strokeIntersectsEraser(active.stroke, x1, y1, x2, y2, radius)
        }
        if (toRemove.isNotEmpty()) {
            if (!eraseUndoPushed) {
                undoManager.recordBeforeMutation(captureSnapshot())
                eraseUndoPushed = true
            }
            val ids = toRemove.map { it.id }.toSet()
            activeStrokes.removeAll { it.id in ids }
        }
    }

    private fun handleLassoTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val selBounds = computeLassoSelectionBoundsWorld()
                if (selBounds != null && !lassoSelection.isEmpty) {
                    val resizeHandleRadius = 38f / zoom
                    val handleDist = hypot(worldPt.x - selBounds.right, worldPt.y - selBounds.bottom)
                    if (handleDist <= resizeHandleRadius) {
                        gestureMode = GestureMode.LASSO_RESIZE
                        lassoResizePivot = PointF(selBounds.centerX(), selBounds.centerY())
                        lassoStartDistance = hypot(
                            worldPt.x - lassoResizePivot.x,
                            worldPt.y - lassoResizePivot.y
                        ).coerceAtLeast(16f)
                        lassoLiveScale = 1f
                        return
                    }
                    val expanded = RectF(selBounds).apply { inset(-20f / zoom, -20f / zoom) }
                    if (expanded.contains(worldPt.x, worldPt.y)) {
                        gestureMode = GestureMode.LASSO_MOVE
                        lassoDragAnchorWorld = worldPt
                        lassoLiveDx = 0f
                        lassoLiveDy = 0f
                        return
                    }
                }
                clearLassoSelection()
                gestureMode = GestureMode.LASSO_DRAW
                lassoPathWorld.clear()
                lassoPathWorld.add(worldPt)
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                when (gestureMode) {
                    GestureMode.LASSO_DRAW -> {
                        val last = lassoPathWorld.lastOrNull()
                        if (last == null || hypot(worldPt.x - last.x, worldPt.y - last.y) >= 8f / zoom) {
                            lassoPathWorld.add(worldPt)
                            dryPageView.invalidate()
                        }
                    }

                    GestureMode.LASSO_MOVE -> {
                        var rawDx = worldPt.x - lassoDragAnchorWorld.x
                        var rawDy = worldPt.y - lassoDragAnchorWorld.y
                        if (workspaceConfig.snapAlignmentGuides) {
                            val baseBounds = computeLassoSelectionBoundsWorld(applyLiveTransform = false)
                            if (baseBounds != null) {
                                val snapped = computeSnappedDelta(
                                    RectF(baseBounds).apply { offset(rawDx, rawDy) },
                                    excludeIds = lassoSelection.textBoxIds + lassoSelection.imageIds + lassoSelection.stickerIds
                                )
                                rawDx += snapped.first
                                rawDy += snapped.second
                            }
                        }
                        lassoLiveDx = rawDx
                        lassoLiveDy = rawDy
                        dryPageView.invalidate()
                        emitSelectionScreenBounds()
                    }

                    GestureMode.LASSO_RESIZE -> {
                        val curDist = hypot(
                            worldPt.x - lassoResizePivot.x,
                            worldPt.y - lassoResizePivot.y
                        ).coerceAtLeast(10f)
                        lassoLiveScale = (curDist / lassoStartDistance).coerceIn(0.3f, 3.5f)
                        dryPageView.invalidate()
                        emitSelectionScreenBounds()
                    }

                    else -> Unit
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                activeSnapGuideX = null
                activeSnapGuideY = null
                when (gestureMode) {
                    GestureMode.LASSO_DRAW -> {
                        if (lassoPathWorld.size >= 3) {
                            selectLassoFromPolygon(lassoPathWorld)
                        }
                        lassoPathWorld.clear()
                        dryPageView.invalidate()
                    }

                    GestureMode.LASSO_MOVE -> {
                        if (abs(lassoLiveDx) > 1f || abs(lassoLiveDy) > 1f) {
                            commitLassoTransform(dx = lassoLiveDx, dy = lassoLiveDy, scale = 1f, pivot = PointF())
                        }
                        lassoLiveDx = 0f
                        lassoLiveDy = 0f
                        emitSelectionScreenBounds()
                        dryPageView.invalidate()
                    }

                    GestureMode.LASSO_RESIZE -> {
                        if (abs(lassoLiveScale - 1f) > 0.02f) {
                            commitLassoTransform(
                                dx = 0f,
                                dy = 0f,
                                scale = lassoLiveScale,
                                pivot = lassoResizePivot
                            )
                        }
                        lassoLiveScale = 1f
                        emitSelectionScreenBounds()
                        dryPageView.invalidate()
                    }

                    else -> Unit
                }
                gestureMode = GestureMode.NONE
            }
        }
    }

    private fun selectLassoFromPolygon(polygon: List<PointF>) {
        val selectedStrokes = activeStrokes
            .filter { isLayerEditable(it.layerId) && InkGeometryUtils.strokeInsideLasso(it.stroke, polygon) }
            .map { it.id }
            .toSet()
        val selectedTexts = textBoxes
            .filter {
                !it.locked && isLayerEditable(it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + 24f, polygon)
            }
            .map { it.id }
            .toSet()
        val selectedImgs = images
            .filter {
                !it.locked && isLayerEditable(it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon)
            }
            .map { it.id }
            .toSet()
        val selectedTapes = tapes
            .filter {
                !it.locked && isLayerEditable(it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon)
            }
            .map { it.id }
            .toSet()
        val selectedStickers = stickers
            .filter {
                !it.locked && isLayerEditable(it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon)
            }
            .map { it.id }
            .toSet()

        lassoSelection = LassoSelectionState(
            strokeIds = selectedStrokes,
            textBoxIds = selectedTexts,
            imageIds = selectedImgs,
            tapeIds = selectedTapes,
            stickerIds = selectedStickers
        )
        emitSelectionScreenBounds()
    }

    private fun commitLassoTransform(dx: Float, dy: Float, scale: Float, pivot: PointF) {
        undoManager.recordBeforeMutation(captureSnapshot())
        for (i in activeStrokes.indices) {
            val s = activeStrokes[i]
            if (s.id in lassoSelection.strokeIds) {
                val moved = InkGeometryUtils.transformStroke(s.stroke, dx, dy, scale, pivot.x, pivot.y)
                activeStrokes[i] = s.copy(stroke = moved)
            }
        }
        for (i in textBoxes.indices) {
            val tb = textBoxes[i]
            if (tb.id in lassoSelection.textBoxIds) {
                textBoxes[i] = tb.copy(
                    x = pivot.x + (tb.x - pivot.x) * scale + dx,
                    y = pivot.y + (tb.y - pivot.y) * scale + dy,
                    width = (tb.width * scale).coerceAtLeast(120f),
                    fontSizeSp = (tb.fontSizeSp * scale).coerceIn(10f, 64f)
                )
            }
        }
        for (i in images.indices) {
            val img = images[i]
            if (img.id in lassoSelection.imageIds) {
                images[i] = img.copy(
                    x = pivot.x + (img.x - pivot.x) * scale + dx,
                    y = pivot.y + (img.y - pivot.y) * scale + dy,
                    width = (img.width * scale).coerceAtLeast(60f),
                    height = (img.height * scale).coerceAtLeast(60f)
                )
            }
        }
        for (i in tapes.indices) {
            val tp = tapes[i]
            if (tp.id in lassoSelection.tapeIds) {
                tapes[i] = tp.copy(
                    x = pivot.x + (tp.x - pivot.x) * scale + dx,
                    y = pivot.y + (tp.y - pivot.y) * scale + dy,
                    width = (tp.width * scale).coerceAtLeast(48f),
                    height = (tp.height * scale).coerceAtLeast(18f)
                )
            }
        }
        for (i in stickers.indices) {
            val st = stickers[i]
            if (st.id in lassoSelection.stickerIds) {
                stickers[i] = st.copy(
                    x = pivot.x + (st.x - pivot.x) * scale + dx,
                    y = pivot.y + (st.y - pivot.y) * scale + dy,
                    width = (st.width * scale).coerceAtLeast(80f),
                    height = (st.height * scale).coerceAtLeast(48f)
                )
            }
        }
        notifyContentMutated()
    }

    private fun handleShapeTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!isActiveLayerEditable()) return
                gestureMode = GestureMode.SHAPE_DRAW
                shapeStartWorld = worldPt
                shapeEndWorld = worldPt
                val size = workspaceConfig.thicknessPresets.getOrElse(workspaceConfig.activeThicknessIndex) { 5.2f }
                shapePreviewBrush = BrushFactory.createBrush(
                    workspaceConfig.activePenStyle.takeIf { it != PenStyle.HIGHLIGHTER } ?: PenStyle.BALLPOINT_PEN,
                    workspaceConfig.activeColorArgb,
                    size
                )
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.SHAPE_DRAW) return
                shapeEndWorld = worldPt
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                if (gestureMode != GestureMode.SHAPE_DRAW) return
                shapeEndWorld = worldPt
                val brush = shapePreviewBrush
                if (brush != null) {
                    val style = workspaceConfig.activePenStyle.takeIf { it != PenStyle.HIGHLIGHTER }
                        ?: PenStyle.BALLPOINT_PEN
                    val shapeStroke = InkGeometryUtils.createShapeStroke(
                        kind = workspaceConfig.shapeKind,
                        startX = shapeStartWorld.x,
                        startY = shapeStartWorld.y,
                        endX = shapeEndWorld.x,
                        endY = shapeEndWorld.y,
                        brush = brush
                    )
                    if (shapeStroke != null) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = style,
                                rawColorArgb = workspaceConfig.activeColorArgb,
                                stroke = shapeStroke,
                                layerId = activeLayerId
                            )
                        )
                        notifyContentMutated()
                    }
                }
                shapePreviewBrush = null
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun handleTapeTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findVisibleUnlockedTapeAt(worldPt.x, worldPt.y, includeLocked = true)
                if (hit != null) {
                    selectedTapeId = hit.id
                    callbacks?.onSelectedTapeChanged(hit)
                    gestureMode = GestureMode.TAPE_DRAG
                    itemDragStartWorld = worldPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                    dryPageView.invalidate()
                    return
                }
                if (!isActiveLayerEditable()) return
                selectedTapeId = null
                callbacks?.onSelectedTapeChanged(null)
                gestureMode = GestureMode.TAPE_DRAW
                tapeStartWorld = worldPt
                tapeEndWorld = worldPt
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode == GestureMode.TAPE_DRAW) {
                    tapeEndWorld = worldPt
                    dryPageView.invalidate()
                } else if (gestureMode == GestureMode.TAPE_DRAG) {
                    val id = selectedTapeId ?: return
                    val idx = tapes.indexOfFirst { it.id == id }
                    if (idx < 0 || tapes[idx].locked || !isLayerEditable(tapes[idx].layerId)) return
                    val dx = worldPt.x - itemDragStartWorld.x
                    val dy = worldPt.y - itemDragStartWorld.y
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) {
                        itemMovedDuringDrag = true
                    }
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(captureSnapshot())
                            itemUndoPushed = true
                        }
                        val tp = tapes[idx]
                        val updated = tp.copy(
                            x = (tp.x + dx).coerceIn(0f, currentPage.width - tp.width),
                            y = (tp.y + dy).coerceIn(0f, currentPage.height - tp.height)
                        )
                        tapes[idx] = updated
                        callbacks?.onSelectedTapeChanged(updated)
                        itemDragStartWorld = worldPt
                        dryPageView.invalidate()
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                if (gestureMode == GestureMode.TAPE_DRAW) {
                    val left = min(tapeStartWorld.x, tapeEndWorld.x)
                    val right = max(tapeStartWorld.x, tapeEndWorld.x)
                    val cy = (tapeStartWorld.y + tapeEndWorld.y) * 0.5f
                    val w = (right - left).coerceAtLeast(110f)
                    val h = max(34f, abs(tapeEndWorld.y - tapeStartWorld.y).coerceAtMost(90f))
                    val newTape = NoteTapeItem(
                        x = left.coerceIn(0f, currentPage.width - w),
                        y = (cy - h * 0.5f).coerceIn(0f, currentPage.height - h),
                        width = w,
                        height = h,
                        colorArgb = workspaceConfig.tapeColorArgb,
                        layerId = activeLayerId
                    )
                    undoManager.recordBeforeMutation(captureSnapshot())
                    tapes.add(newTape)
                    selectedTapeId = newTape.id
                    callbacks?.onSelectedTapeChanged(newTape)
                    notifyContentMutated()
                } else if (gestureMode == GestureMode.TAPE_DRAG) {
                    val id = selectedTapeId
                    if (itemMovedDuringDrag) {
                        notifyContentMutated()
                    } else if (id != null) {
                        val idx = tapes.indexOfFirst { it.id == id }
                        if (idx >= 0) {
                            undoManager.recordBeforeMutation(captureSnapshot())
                            val toggled = tapes[idx].copy(revealed = !tapes[idx].revealed)
                            tapes[idx] = toggled
                            callbacks?.onSelectedTapeChanged(toggled)
                            notifyContentMutated()
                        }
                    }
                }
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun handleTextTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findTextBoxAt(worldPt.x, worldPt.y)
                if (hit != null) {
                    selectedTextBoxId = hit.id
                    callbacks?.onSelectedTextBoxChanged(hit)
                    gestureMode = GestureMode.TEXT_DRAG
                    itemDragStartWorld = worldPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                } else {
                    if (!isActiveLayerEditable()) return
                    selectedTextBoxId = null
                    callbacks?.onSelectedTextBoxChanged(null)
                    pendingNewTextTapWorld = worldPt
                    gestureMode = GestureMode.TEXT_DRAG
                    itemDragStartWorld = worldPt
                    itemMovedDuringDrag = false
                }
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.TEXT_DRAG) return
                val id = selectedTextBoxId ?: return
                val idx = textBoxes.indexOfFirst { it.id == id }
                if (idx < 0 || textBoxes[idx].locked || !isLayerEditable(textBoxes[idx].layerId)) return

                var dx = worldPt.x - itemDragStartWorld.x
                var dy = worldPt.y - itemDragStartWorld.y
                if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) {
                    itemMovedDuringDrag = true
                }
                if (itemMovedDuringDrag) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        itemUndoPushed = true
                    }
                    val tb = textBoxes[idx]
                    val estH = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                    if (workspaceConfig.snapAlignmentGuides) {
                        val candidate = RectF(tb.x + dx, tb.y + dy, tb.x + dx + tb.width, tb.y + dy + estH)
                        val snap = computeSnappedDelta(candidate, excludeIds = setOf(tb.id))
                        dx += snap.first
                        dy += snap.second
                    }
                    val updated = tb.copy(
                        x = (tb.x + dx).coerceIn(0f, currentPage.width - 80f),
                        y = (tb.y + dy).coerceIn(0f, currentPage.height - 40f)
                    )
                    textBoxes[idx] = updated
                    callbacks?.onSelectedTextBoxChanged(updated)
                    itemDragStartWorld = worldPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                activeSnapGuideX = null
                activeSnapGuideY = null
                val id = selectedTextBoxId
                if (id != null) {
                    if (itemMovedDuringDrag) {
                        notifyContentMutated()
                    } else {
                        val tb = textBoxes.find { it.id == id }
                        if (tb != null && isLayerEditable(tb.layerId)) {
                            callbacks?.onRequestEditTextBox(tb, false)
                        }
                    }
                } else if (hypot(worldPt.x - pendingNewTextTapWorld.x, worldPt.y - pendingNewTextTapWorld.y) < 18f / zoom) {
                    val newTb = NoteTextBox(
                        x = worldPt.x.coerceIn(24f, currentPage.width - 360f),
                        y = worldPt.y.coerceIn(24f, currentPage.height - 120f),
                        width = 460f,
                        text = "",
                        colorArgb = if (currentPage.paperColor.isDark) 0xFFF8FAFC else workspaceConfig.activeColorArgb,
                        fontSizeSp = 18f,
                        layerId = activeLayerId
                    )
                    callbacks?.onRequestEditTextBox(newTb, true)
                }
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun handleStickerTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val cur = stickers.find { it.id == selectedStickerId }
                if (cur != null && !cur.locked && isLayerEditable(cur.layerId)) {
                    val handleDist = hypot(worldPt.x - (cur.x + cur.width), worldPt.y - (cur.y + cur.height))
                    if (handleDist <= 36f / zoom) {
                        gestureMode = GestureMode.STICKER_RESIZE
                        itemDragStartWorld = worldPt
                        itemUndoPushed = false
                        itemMovedDuringDrag = false
                        return
                    }
                }
                val hit = stickers.lastOrNull { st ->
                    isLayerVisible(st.layerId) &&
                        worldPt.x in st.x..(st.x + st.width) &&
                        worldPt.y in st.y..(st.y + st.height)
                }
                if (hit != null) {
                    selectedStickerId = hit.id
                    callbacks?.onSelectedStickerChanged(hit)
                    gestureMode = GestureMode.STICKER_DRAG
                    itemDragStartWorld = worldPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                } else {
                    selectedStickerId = null
                    callbacks?.onSelectedStickerChanged(null)
                    gestureMode = GestureMode.NONE
                }
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val id = selectedStickerId ?: return
                val idx = stickers.indexOfFirst { it.id == id }
                if (idx < 0 || stickers[idx].locked || !isLayerEditable(stickers[idx].layerId)) return
                val st = stickers[idx]
                var dx = worldPt.x - itemDragStartWorld.x
                var dy = worldPt.y - itemDragStartWorld.y

                if (gestureMode == GestureMode.STICKER_DRAG) {
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(captureSnapshot())
                            itemUndoPushed = true
                        }
                        if (workspaceConfig.snapAlignmentGuides) {
                            val candidate = RectF(st.x + dx, st.y + dy, st.x + dx + st.width, st.y + dy + st.height)
                            val snap = computeSnappedDelta(candidate, excludeIds = setOf(st.id))
                            dx += snap.first
                            dy += snap.second
                        }
                        val updated = st.copy(x = st.x + dx, y = st.y + dy)
                        stickers[idx] = updated
                        callbacks?.onSelectedStickerChanged(updated)
                        itemDragStartWorld = worldPt
                        dryPageView.invalidate()
                    }
                } else if (gestureMode == GestureMode.STICKER_RESIZE) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        itemUndoPushed = true
                    }
                    val updated = st.copy(
                        width = (st.width + dx).coerceIn(100f, 900f),
                        height = (st.height + dy).coerceIn(56f, 700f)
                    )
                    stickers[idx] = updated
                    callbacks?.onSelectedStickerChanged(updated)
                    itemMovedDuringDrag = true
                    itemDragStartWorld = worldPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                activeSnapGuideX = null
                activeSnapGuideY = null
                val id = selectedStickerId
                if (gestureMode == GestureMode.STICKER_DRAG && !itemMovedDuringDrag && id != null) {
                    val st = stickers.find { it.id == id }
                    if (st != null && !st.locked && isLayerEditable(st.layerId)) {
                        callbacks?.onRequestEditSticker(st)
                    }
                } else if (itemMovedDuringDrag) {
                    notifyContentMutated()
                }
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun handleImageTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val currentSel = images.find { it.id == selectedImageId }
                if (currentSel != null && !currentSel.locked && isLayerEditable(currentSel.layerId)) {
                    val handleRadius = 36f / zoom
                    val distHandle = hypot(
                        worldPt.x - (currentSel.x + currentSel.width),
                        worldPt.y - (currentSel.y + currentSel.height)
                    )
                    if (distHandle <= handleRadius) {
                        gestureMode = GestureMode.IMAGE_RESIZE
                        itemDragStartWorld = worldPt
                        itemUndoPushed = false
                        itemMovedDuringDrag = false
                        return
                    }
                }

                val hit = images.lastOrNull { img ->
                    isLayerVisible(img.layerId) &&
                        worldPt.x in img.x..(img.x + img.width) &&
                        worldPt.y in img.y..(img.y + img.height)
                }
                if (hit != null) {
                    selectedImageId = hit.id
                    callbacks?.onSelectedImageChanged(hit)
                    gestureMode = GestureMode.IMAGE_DRAG
                    itemDragStartWorld = worldPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                } else {
                    selectedImageId = null
                    callbacks?.onSelectedImageChanged(null)
                    gestureMode = GestureMode.NONE
                }
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val id = selectedImageId ?: return
                val idx = images.indexOfFirst { it.id == id }
                if (idx < 0 || images[idx].locked || !isLayerEditable(images[idx].layerId)) return
                val img = images[idx]
                var dx = worldPt.x - itemDragStartWorld.x
                var dy = worldPt.y - itemDragStartWorld.y

                if (gestureMode == GestureMode.IMAGE_DRAG) {
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(captureSnapshot())
                            itemUndoPushed = true
                        }
                        if (workspaceConfig.snapAlignmentGuides) {
                            val candidate = RectF(img.x + dx, img.y + dy, img.x + dx + img.width, img.y + dy + img.height)
                            val snap = computeSnappedDelta(candidate, excludeIds = setOf(img.id))
                            dx += snap.first
                            dy += snap.second
                        }
                        val updated = img.copy(x = img.x + dx, y = img.y + dy)
                        images[idx] = updated
                        callbacks?.onSelectedImageChanged(updated)
                        itemDragStartWorld = worldPt
                        dryPageView.invalidate()
                    }
                } else if (gestureMode == GestureMode.IMAGE_RESIZE) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        itemUndoPushed = true
                    }
                    val ratio = if (img.width > 0f) img.height / img.width else 1f
                    val newW = (img.width + dx).coerceIn(80f, currentPage.width)
                    val newH = (newW * ratio).coerceIn(80f, currentPage.height)
                    val updated = img.copy(width = newW, height = newH)
                    images[idx] = updated
                    callbacks?.onSelectedImageChanged(updated)
                    itemMovedDuringDrag = true
                    itemDragStartWorld = worldPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                activeSnapGuideX = null
                activeSnapGuideY = null
                if (itemMovedDuringDrag) {
                    notifyContentMutated()
                }
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun handleLaserTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        val now = SystemClock.uptimeMillis()
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureMode = GestureMode.LASER
                laserPoints.add(LaserPoint(worldPt.x, worldPt.y, now))
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.LASER) return
                laserPoints.add(LaserPoint(worldPt.x, worldPt.y, now))
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun computeSnappedDelta(movingRect: RectF, excludeIds: Set<String>): Pair<Float, Float> {
        val snapThreshold = 14f / zoom
        var snapDx = 0f
        var snapDy = 0f
        var guideX: Float? = null
        var guideY: Float? = null

        val targetXs = mutableListOf(currentPage.width * 0.5f)
        val targetYs = mutableListOf(currentPage.height * 0.5f)

        textBoxes.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y)
            }
        }
        images.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y); targetYs.add(it.y + it.height * 0.5f); targetYs.add(it.y + it.height)
            }
        }
        stickers.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y); targetYs.add(it.y + it.height * 0.5f); targetYs.add(it.y + it.height)
            }
        }

        val cx = movingRect.centerX()
        var bestDistX = snapThreshold
        for (tx in targetXs) {
            val dCenter = tx - cx
            if (abs(dCenter) < bestDistX) {
                bestDistX = abs(dCenter)
                snapDx = dCenter
                guideX = tx
            }
            val dLeft = tx - movingRect.left
            if (abs(dLeft) < bestDistX) {
                bestDistX = abs(dLeft)
                snapDx = dLeft
                guideX = tx
            }
        }

        val cy = movingRect.centerY()
        var bestDistY = snapThreshold
        for (ty in targetYs) {
            val dCenter = ty - cy
            if (abs(dCenter) < bestDistY) {
                bestDistY = abs(dCenter)
                snapDy = dCenter
                guideY = ty
            }
            val dTop = ty - movingRect.top
            if (abs(dTop) < bestDistY) {
                bestDistY = abs(dTop)
                snapDy = dTop
                guideY = ty
            }
        }

        activeSnapGuideX = guideX
        activeSnapGuideY = guideY
        return Pair(snapDx, snapDy)
    }

    private fun cancelActiveInteractions(ev: MotionEvent) {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        activeInProgressStrokeId?.let { inProgressStrokesView.cancelStroke(it, ev) }
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        activeInkPoints.clear()
        snappedHoldShape = null
        holdShapeBrush = null
        rulerLineBrush = null
        shapePreviewBrush = null
        lassoPathWorld.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        currentEraseWorldPoint = null
        gestureMode = GestureMode.NONE
        dryPageView.invalidate()
    }

    private fun resetGestureState() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        activeInkPoints.clear()
        snappedHoldShape = null
        holdShapeBrush = null
        rulerLineBrush = null
        shapePreviewBrush = null
        lassoPathWorld.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        currentEraseWorldPoint = null
        hoverWorldPoint = null
        gestureMode = GestureMode.NONE
    }

    private fun findTextBoxAt(wx: Float, wy: Float): NoteTextBox? {
        return textBoxes.lastOrNull { tb ->
            if (!isLayerVisible(tb.layerId)) return@lastOrNull false
            val estHeight = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.8f)
            wx in tb.x..(tb.x + tb.width) && wy in tb.y..(tb.y + estHeight)
        }
    }

    private fun findVisibleUnlockedTapeAt(wx: Float, wy: Float, includeLocked: Boolean): NoteTapeItem? {
        return tapes.lastOrNull { tp ->
            isLayerVisible(tp.layerId) && (includeLocked || !tp.locked) &&
                wx in tp.x..(tp.x + tp.width) && wy in tp.y..(tp.y + tp.height)
        }
    }

    private fun computeLassoSelectionBoundsWorld(applyLiveTransform: Boolean = true): RectF? {
        if (lassoSelection.isEmpty) return null
        val rect = RectF(
            Float.POSITIVE_INFINITY,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            Float.NEGATIVE_INFINITY
        )
        var any = false
        for (s in activeStrokes) {
            if (s.id in lassoSelection.strokeIds) {
                val b = s.stroke.shape.computeBoundingBox() ?: continue
                rect.left = min(rect.left, b.xMin)
                rect.top = min(rect.top, b.yMin)
                rect.right = max(rect.right, b.xMax)
                rect.bottom = max(rect.bottom, b.yMax)
                any = true
            }
        }
        for (tb in textBoxes) {
            if (tb.id in lassoSelection.textBoxIds) {
                val h = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                rect.left = min(rect.left, tb.x)
                rect.top = min(rect.top, tb.y)
                rect.right = max(rect.right, tb.x + tb.width)
                rect.bottom = max(rect.bottom, tb.y + h)
                any = true
            }
        }
        for (img in images) {
            if (img.id in lassoSelection.imageIds) {
                rect.left = min(rect.left, img.x)
                rect.top = min(rect.top, img.y)
                rect.right = max(rect.right, img.x + img.width)
                rect.bottom = max(rect.bottom, img.y + img.height)
                any = true
            }
        }
        for (tp in tapes) {
            if (tp.id in lassoSelection.tapeIds) {
                rect.left = min(rect.left, tp.x)
                rect.top = min(rect.top, tp.y)
                rect.right = max(rect.right, tp.x + tp.width)
                rect.bottom = max(rect.bottom, tp.y + tp.height)
                any = true
            }
        }
        for (st in stickers) {
            if (st.id in lassoSelection.stickerIds) {
                rect.left = min(rect.left, st.x)
                rect.top = min(rect.top, st.y)
                rect.right = max(rect.right, st.x + st.width)
                rect.bottom = max(rect.bottom, st.y + st.height)
                any = true
            }
        }
        if (!any) return null

        if (applyLiveTransform) {
            if (lassoLiveScale != 1f) {
                val left = lassoResizePivot.x + (rect.left - lassoResizePivot.x) * lassoLiveScale
                val top = lassoResizePivot.y + (rect.top - lassoResizePivot.y) * lassoLiveScale
                val right = lassoResizePivot.x + (rect.right - lassoResizePivot.x) * lassoLiveScale
                val bottom = lassoResizePivot.y + (rect.bottom - lassoResizePivot.y) * lassoLiveScale
                rect.set(left, top, right, bottom)
            }
            rect.offset(lassoLiveDx, lassoLiveDy)
        }
        return rect
    }

    private fun computeAllContentBounds(): RectF? {
        val rect = RectF(
            Float.POSITIVE_INFINITY,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            Float.NEGATIVE_INFINITY
        )
        var any = false
        for (s in activeStrokes) {
            val b = s.stroke.shape.computeBoundingBox() ?: continue
            rect.left = min(rect.left, b.xMin)
            rect.top = min(rect.top, b.yMin)
            rect.right = max(rect.right, b.xMax)
            rect.bottom = max(rect.bottom, b.yMax)
            any = true
        }
        for (tb in textBoxes) {
            rect.left = min(rect.left, tb.x)
            rect.top = min(rect.top, tb.y)
            rect.right = max(rect.right, tb.x + tb.width)
            rect.bottom = max(rect.bottom, tb.y + 120f)
            any = true
        }
        for (img in images) {
            rect.left = min(rect.left, img.x)
            rect.top = min(rect.top, img.y)
            rect.right = max(rect.right, img.x + img.width)
            rect.bottom = max(rect.bottom, img.y + img.height)
            any = true
        }
        for (st in stickers) {
            rect.left = min(rect.left, st.x)
            rect.top = min(rect.top, st.y)
            rect.right = max(rect.right, st.x + st.width)
            rect.bottom = max(rect.bottom, st.y + st.height)
            any = true
        }
        return if (any) rect else null
    }

    private fun emitSelectionScreenBounds() {
        val worldBounds = computeLassoSelectionBoundsWorld()
        if (worldBounds == null) {
            callbacks?.onSelectionChanged(lassoSelection, null)
            return
        }
        val screenBounds = RectF(worldBounds)
        worldToViewMatrix.mapRect(screenBounds)
        callbacks?.onSelectionChanged(lassoSelection, screenBounds)
    }

    private fun emitMinimapState() {
        if (!isWhiteboardPage() || width <= 0 || height <= 0) {
            callbacks?.onMinimapUpdated(null)
            return
        }
        val topLeft = viewToWorld(0f, 0f)
        val bottomRight = viewToWorld(width.toFloat(), height.toFloat())
        val cw = currentPage.width
        val ch = currentPage.height
        val vpNorm = RectF(
            (topLeft.x / cw).coerceIn(0f, 1f),
            (topLeft.y / ch).coerceIn(0f, 1f),
            (bottomRight.x / cw).coerceIn(0f, 1f),
            (bottomRight.y / ch).coerceIn(0f, 1f)
        )
        val dots = mutableListOf<PointF>()
        activeStrokes.takeLast(120).forEach { s ->
            s.stroke.shape.computeBoundingBox()?.let { b ->
                dots.add(PointF(((b.xMin + b.xMax) * 0.5f / cw).coerceIn(0f, 1f), ((b.yMin + b.yMax) * 0.5f / ch).coerceIn(0f, 1f)))
            }
        }
        stickers.forEach {
            dots.add(PointF(((it.x + it.width * 0.5f) / cw).coerceIn(0f, 1f), ((it.y + it.height * 0.5f) / ch).coerceIn(0f, 1f)))
        }
        images.forEach {
            dots.add(PointF(((it.x + it.width * 0.5f) / cw).coerceIn(0f, 1f), ((it.y + it.height * 0.5f) / ch).coerceIn(0f, 1f)))
        }
        callbacks?.onMinimapUpdated(WhiteboardMinimapState(cw, ch, vpNorm, dots))
    }

    private fun applyZoomAround(newZoom: Float, focusX: Float, focusY: Float) {
        val minZoom = if (isWhiteboardPage()) 0.2f else 0.35f
        val clamped = newZoom.coerceIn(minZoom, 5.0f)
        val factor = clamped / zoom
        panX = focusX - (focusX - panX) * factor
        panY = focusY - (focusY - panY) * factor
        zoom = clamped
        clampPan()
        hasUserAdjustedViewport = true
        updateMatrices()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        emitMinimapState()
        loadPdfPageIfNeeded()
    }

    private fun clampPan() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val scaledW = currentPage.width * zoom
        val scaledH = currentPage.height * zoom
        val margin = 140f
        panX = panX.coerceIn(-scaledW + margin, vw - margin)
        panY = panY.coerceIn(-scaledH + margin, vh - margin)
    }

    private fun updateMatrices() {
        worldToViewMatrix.reset()
        worldToViewMatrix.postScale(zoom, zoom)
        worldToViewMatrix.postTranslate(panX, panY)
        worldToViewMatrix.invert(viewToWorldMatrix)
    }

    private fun viewToWorld(vx: Float, vy: Float): PointF {
        val pts = floatArrayOf(vx, vy)
        viewToWorldMatrix.mapPoints(pts)
        return PointF(pts[0], pts[1])
    }

    private fun averageX(ev: MotionEvent, excludeIndex: Int = -1): Float {
        var sum = 0f
        var count = 0
        for (i in 0 until ev.pointerCount) {
            if (i == excludeIndex) continue
            sum += ev.getX(i)
            count++
        }
        return if (count > 0) sum / count else 0f
    }

    private fun averageY(ev: MotionEvent, excludeIndex: Int = -1): Float {
        var sum = 0f
        var count = 0
        for (i in 0 until ev.pointerCount) {
            if (i == excludeIndex) continue
            sum += ev.getY(i)
            count++
        }
        return if (count > 0) sum / count else 0f
    }

    private fun captureSnapshot(): PageSnapshot = PageSnapshot(
        layers = layers.toList(),
        strokes = activeStrokes.toList(),
        textBoxes = textBoxes.toList(),
        images = images.toList(),
        tapes = tapes.toList(),
        stickers = stickers.toList()
    )

    private fun applySnapshot(snapshot: PageSnapshot) {
        layers.clear()
        layers.addAll(snapshot.layers.ifEmpty { listOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1")) })
        if (layers.none { it.id == activeLayerId }) activeLayerId = layers.first().id
        activeStrokes.clear()
        activeStrokes.addAll(snapshot.strokes)
        textBoxes.clear()
        textBoxes.addAll(snapshot.textBoxes)
        images.clear()
        images.addAll(snapshot.images)
        tapes.clear()
        tapes.addAll(snapshot.tapes)
        stickers.clear()
        stickers.addAll(snapshot.stickers)
        clearLassoSelection()
        preloadImageAssets()
        dryPageView.invalidate()
        notifyContentMutated()
    }

    private fun notifyContentMutated() {
        emitMinimapState()
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
        callbacks?.onPageContentMutated(
            currentPage.id,
            layers.toList(),
            activeStrokes.toList(),
            textBoxes.toList(),
            images.toList(),
            tapes.toList(),
            stickers.toList()
        )
    }

    private fun preloadImageAssets() {
        val nbId = currentNotebookId
        if (nbId.isEmpty()) return
        val needed = images.map { it.fileName }.toSet()
        val toLoad = needed.filter { it !in imageBitmapCache }
        if (toLoad.isEmpty()) return
        viewScope.launch {
            toLoad.forEach { fileName ->
                val bmp = withContext(Dispatchers.IO) {
                    val f = repository.assetFile(nbId, fileName)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }
                if (bmp != null) {
                    imageBitmapCache[fileName] = bmp
                    dryPageView.invalidate()
                }
            }
        }
    }

    private fun loadPdfPageIfNeeded() {
        val pdfFileName = currentPage.pdfFileName ?: return
        val pdfPageIdx = currentPage.pdfPageIndex ?: return
        val nbId = currentNotebookId
        if (nbId.isEmpty()) return

        val desiredWidthBucket = when {
            zoom > 2.2f -> (currentPage.width * 2.5f).roundToInt()
            zoom > 1.3f -> (currentPage.width * 1.75f).roundToInt()
            else -> (currentPage.width * 1.25f).roundToInt()
        }.coerceIn(900, 3200)

        if (currentPdfBitmap != null && currentPdfWidthBucket == desiredWidthBucket) return

        pdfLoadJob?.cancel()
        pdfLoadJob = viewScope.launch {
            val file = repository.assetFile(nbId, pdfFileName)
            val ratio = currentPage.height / currentPage.width
            val targetH = (desiredWidthBucket * ratio).roundToInt()
            val bmp = PdfDocumentController.renderPdfPageBitmap(file, pdfPageIdx, desiredWidthBucket, targetH)
            if (bmp != null) {
                currentPdfBitmap = bmp
                currentPdfWidthBucket = desiredWidthBucket
                dryPageView.invalidate()
            }
        }
    }

    private fun recycleBitmaps() {
        imageBitmapCache.values.forEach { if (!it.isRecycled) it.recycle() }
        imageBitmapCache.clear()
        currentPdfBitmap = null
        currentPdfWidthBucket = 0
    }

    private inner class DryPageView(context: Context) : View(context) {
        private val viewStrokeRenderer = ViewStrokeRenderer(canvasStrokeRenderer, this)
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x220F172A
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x330F172A
            strokeWidth = 1.5f
        }
        private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val lassoStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF0284C7.toInt()
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        private val lassoFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x160284C7
        }
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF0284C7.toInt()
        }
        private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFFFFFFF.toInt()
            strokeWidth = 2.5f
        }
        private val shapePreviewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val snapGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF06B6D4.toInt()
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val rulerBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xDDF8FAFC.toInt()
        }
        private val rulerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF64748B.toInt()
            strokeWidth = 2.2f
        }
        private val rulerTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF334155.toInt()
            strokeWidth = 1.6f
        }
        private val rulerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        private val laserOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        private val scratchImageSrcRect = Rect()
        private val scratchImageDstRect = RectF()
        private val scratchLassoBoxRect = RectF()
        private val scratchLassoPath = Path()
        private val scratchRulerRect = RectF()
        private val scratchTapeRect = RectF()
        private val scratchStickerRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            viewStrokeRenderer.drawWithStrokes(canvas) { scope ->
                canvas.concat(worldToViewMatrix)

                if (!isWhiteboardPage()) {
                    val shadowOffset = 10f / zoom
                    canvas.drawRect(
                        shadowOffset,
                        shadowOffset,
                        currentPage.width + shadowOffset,
                        currentPage.height + shadowOffset,
                        shadowPaint
                    )
                }

                PaperTemplateRenderer.drawPageBackground(
                    canvas = canvas,
                    width = currentPage.width,
                    height = currentPage.height,
                    paperColor = currentPage.paperColor,
                    template = currentPage.template,
                    pdfPageBitmap = currentPdfBitmap
                )
                canvas.drawRect(0f, 0f, currentPage.width, currentPage.height, borderPaint)

                val visibleIds = layers.filter { it.visible }.map { it.id }.toSet()
                val knownIds = layers.map { it.id }.toSet()

                // Images
                for (img in images) {
                    if (img.layerId !in visibleIds && img.layerId in knownIds) continue
                    val bmp = imageBitmapCache[img.fileName]
                    if (bmp != null && !bmp.isRecycled) {
                        val isLassoed = img.id in lassoSelection.imageIds
                        canvas.save()
                        if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                        scratchImageSrcRect.set(
                            (bmp.width * img.cropLeft).roundToInt().coerceIn(0, bmp.width - 1),
                            (bmp.height * img.cropTop).roundToInt().coerceIn(0, bmp.height - 1),
                            (bmp.width * img.cropRight).roundToInt().coerceIn(1, bmp.width),
                            (bmp.height * img.cropBottom).roundToInt().coerceIn(1, bmp.height)
                        )
                        scratchImageDstRect.set(img.x, img.y, img.x + img.width, img.y + img.height)
                        canvas.drawBitmap(bmp, scratchImageSrcRect, scratchImageDstRect, imgPaint)
                        if (img.id == selectedImageId) {
                            lassoStrokePaint.strokeWidth = 3f / zoom
                            canvas.drawRect(scratchImageDstRect, lassoStrokePaint)
                            if (!img.locked) drawCornerHandle(canvas, scratchImageDstRect.right, scratchImageDstRect.bottom)
                        }
                        canvas.restore()
                    }
                }

                // Dry Jetpack Ink strokes
                for (active in activeStrokes) {
                    if (active.layerId !in visibleIds && active.layerId in knownIds) continue
                    val isLassoed = active.id in lassoSelection.strokeIds
                    if (isLassoed && (lassoLiveDx != 0f || lassoLiveDy != 0f || lassoLiveScale != 1f)) {
                        canvas.save()
                        applyLiveLassoCanvasTransform(canvas)
                        scope.drawStroke(active.stroke)
                        canvas.restore()
                    } else {
                        scope.drawStroke(active.stroke)
                    }
                }

                // Stickers & Sticky Notes
                for (st in stickers) {
                    if (st.layerId !in visibleIds && st.layerId in knownIds) continue
                    val isLassoed = st.id in lassoSelection.stickerIds
                    canvas.save()
                    if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                    PdfDocumentController.drawSticker(canvas, st)
                    if (st.id == selectedStickerId) {
                        scratchStickerRect.set(st.x, st.y, st.x + st.width, st.y + st.height)
                        lassoStrokePaint.strokeWidth = 3f / zoom
                        canvas.drawRect(scratchStickerRect, lassoStrokePaint)
                        if (!st.locked) drawCornerHandle(canvas, scratchStickerRect.right, scratchStickerRect.bottom)
                    }
                    canvas.restore()
                }

                // Text Boxes
                for (tb in textBoxes) {
                    if (tb.layerId !in visibleIds && tb.layerId in knownIds) continue
                    val isLassoed = tb.id in lassoSelection.textBoxIds
                    canvas.save()
                    if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                    PdfDocumentController.drawTextBox(canvas, tb)
                    if (tb.id == selectedTextBoxId) {
                        val estH = max(68f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                        lassoStrokePaint.strokeWidth = 2.5f / zoom
                        canvas.drawRect(tb.x - 6f, tb.y - 6f, tb.x + tb.width + 6f, tb.y + estH, lassoStrokePaint)
                    }
                    canvas.restore()
                }

                // Study Tapes
                for (tp in tapes) {
                    if (tp.layerId !in visibleIds && tp.layerId in knownIds) continue
                    val isLassoed = tp.id in lassoSelection.tapeIds
                    canvas.save()
                    if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                    PdfDocumentController.drawTape(canvas, tp, zoom)
                    if (tp.id == selectedTapeId) {
                        scratchTapeRect.set(tp.x, tp.y, tp.x + tp.width, tp.y + tp.height)
                        lassoStrokePaint.strokeWidth = 2.5f / zoom
                        canvas.drawRect(scratchTapeRect, lassoStrokePaint)
                    }
                    canvas.restore()
                }

                // Live Tape draw preview
                if (gestureMode == GestureMode.TAPE_DRAW) {
                    val left = min(tapeStartWorld.x, tapeEndWorld.x)
                    val right = max(tapeStartWorld.x, tapeEndWorld.x)
                    val cy = (tapeStartWorld.y + tapeEndWorld.y) * 0.5f
                    val h = max(34f, abs(tapeEndWorld.y - tapeStartWorld.y).coerceAtMost(90f))
                    scratchTapeRect.set(left, cy - h * 0.5f, max(left + 40f, right), cy + h * 0.5f)
                    shapePreviewPaint.color = workspaceConfig.tapeColorArgb.toInt()
                    shapePreviewPaint.strokeWidth = h
                    canvas.drawLine(scratchTapeRect.left, cy, scratchTapeRect.right, cy, shapePreviewPaint)
                }

                // Live Shape draw preview
                if (gestureMode == GestureMode.SHAPE_DRAW && shapePreviewBrush != null) {
                    drawShapePreview(
                        canvas,
                        workspaceConfig.shapeKind,
                        shapeStartWorld.x,
                        shapeStartWorld.y,
                        shapeEndWorld.x,
                        shapeEndWorld.y,
                        shapePreviewBrush!!
                    )
                }

                // Draw & Hold snapped shape preview
                if (gestureMode == GestureMode.HOLD_SHAPE_ADJUST && snappedHoldShape != null && holdShapeBrush != null) {
                    val s = snappedHoldShape!!
                    drawShapePreview(canvas, s.kind, s.startX, s.startY, s.endX, s.endY, holdShapeBrush!!)
                }

                // Ruler-guided straight line preview
                if (gestureMode == GestureMode.RULER_INK && rulerLineBrush != null) {
                    shapePreviewPaint.color = rulerLineBrush!!.colorIntArgb
                    shapePreviewPaint.strokeWidth = rulerLineBrush!!.size
                    canvas.drawLine(rulerLineStart.x, rulerLineStart.y, rulerLineEnd.x, rulerLineEnd.y, shapePreviewPaint)
                }

                // Alignment snap guide lines
                activeSnapGuideX?.let { gx ->
                    snapGuidePaint.strokeWidth = 2f / zoom
                    canvas.drawLine(gx, 0f, gx, currentPage.height, snapGuidePaint)
                }
                activeSnapGuideY?.let { gy ->
                    snapGuidePaint.strokeWidth = 2f / zoom
                    canvas.drawLine(0f, gy, currentPage.width, gy, snapGuidePaint)
                }

                // Freeform lasso polygon trace
                if (gestureMode == GestureMode.LASSO_DRAW && lassoPathWorld.size >= 2) {
                    scratchLassoPath.reset()
                    scratchLassoPath.moveTo(lassoPathWorld[0].x, lassoPathWorld[0].y)
                    for (i in 1 until lassoPathWorld.size) {
                        scratchLassoPath.lineTo(lassoPathWorld[i].x, lassoPathWorld[i].y)
                    }
                    scratchLassoPath.close()
                    lassoStrokePaint.strokeWidth = 3f / zoom
                    canvas.drawPath(scratchLassoPath, lassoFillPaint)
                    canvas.drawPath(scratchLassoPath, lassoStrokePaint)
                }

                // Selected lasso bounding box + resize handle
                val selBounds = computeLassoSelectionBoundsWorld()
                if (selBounds != null && !lassoSelection.isEmpty) {
                    val pad = 12f / zoom
                    scratchLassoBoxRect.set(
                        selBounds.left - pad,
                        selBounds.top - pad,
                        selBounds.right + pad,
                        selBounds.bottom + pad
                    )
                    lassoStrokePaint.strokeWidth = 3f / zoom
                    canvas.drawRect(scratchLassoBoxRect, lassoFillPaint)
                    canvas.drawRect(scratchLassoBoxRect, lassoStrokePaint)
                    drawCornerHandle(canvas, scratchLassoBoxRect.right, scratchLassoBoxRect.bottom)
                }

                // Interactive Ruler Overlay
                if (workspaceConfig.showRuler) {
                    drawRulerOverlay(canvas)
                }

                // Fading Laser Pointer Trail
                if (laserPoints.isNotEmpty()) {
                    val now = SystemClock.uptimeMillis()
                    laserPoints.removeAll { now - it.timeMs > 1100L }
                    if (laserPoints.size >= 2) {
                        for (i in 1 until laserPoints.size) {
                            val prev = laserPoints[i - 1]
                            val cur = laserPoints[i]
                            val age = (now - cur.timeMs).toFloat() / 1100f
                            val alpha = ((1f - age).coerceIn(0f, 1f) * 255).toInt()
                            laserOuterPaint.color = (alpha shl 24) or 0x00EF4444
                            laserOuterPaint.strokeWidth = 14f / zoom
                            laserCorePaint.color = (alpha shl 24) or 0x00FFFFFF
                            laserCorePaint.strokeWidth = 5f / zoom
                            canvas.drawLine(prev.x, prev.y, cur.x, cur.y, laserOuterPaint)
                            canvas.drawLine(prev.x, prev.y, cur.x, cur.y, laserCorePaint)
                        }
                        postInvalidateOnAnimation()
                    }
                }

                // Active eraser ring
                currentEraseWorldPoint?.let { pt ->
                    cursorPaint.color = 0xFFDC2626.toInt()
                    cursorPaint.strokeWidth = 2.5f / zoom
                    canvas.drawCircle(pt.x, pt.y, workspaceConfig.eraserRadius, cursorPaint)
                }

                // Moto Pen Pro hover cursor
                hoverWorldPoint?.let { pt ->
                    if (hoverUsesEraserCursor) {
                        cursorPaint.color = 0xAAEF4444.toInt()
                        cursorPaint.strokeWidth = 2f / zoom
                        canvas.drawCircle(pt.x, pt.y, workspaceConfig.eraserRadius, cursorPaint)
                    } else {
                        val size = if (activeTool == EditorTool.HIGHLIGHTER) {
                            workspaceConfig.highlighterSize
                        } else {
                            workspaceConfig.thicknessPresets.getOrElse(workspaceConfig.activeThicknessIndex) { 5.2f }
                        }
                        cursorPaint.color = if (currentPage.paperColor.isDark) 0xCCFFFFFF.toInt() else 0xAA0F172A.toInt()
                        cursorPaint.strokeWidth = 1.8f / zoom
                        canvas.drawCircle(pt.x, pt.y, max(4f / zoom, size * 0.55f), cursorPaint)
                    }
                }
            }
        }

        private fun drawRulerOverlay(canvas: Canvas) {
            canvas.save()
            canvas.translate(rulerLocalX, rulerLocalY)
            canvas.rotate(rulerLocalAngle)

            scratchRulerRect.set(-rulerHalfLen, -rulerHalfThick, rulerHalfLen, rulerHalfThick)
            canvas.drawRoundRect(scratchRulerRect, 10f, 10f, rulerBodyPaint)
            canvas.drawRoundRect(scratchRulerRect, 10f, 10f, rulerBorderPaint)

            // Tick marks along top & bottom straightedges
            var x = -rulerHalfLen + 20f
            var tickIdx = 0
            while (x <= rulerHalfLen - 20f) {
                val len = if (tickIdx % 5 == 0) 14f else 8f
                canvas.drawLine(x, -rulerHalfThick, x, -rulerHalfThick + len, rulerTickPaint)
                canvas.drawLine(x, rulerHalfThick, x, rulerHalfThick - len, rulerTickPaint)
                x += 16f
                tickIdx++
            }

            // Angle readout in center
            canvas.drawText("${rulerLocalAngle.roundToInt()}°", 0f, 8f, rulerTextPaint)

            // Rotate handle near right end
            val hx = rulerHalfLen - 34f
            canvas.drawCircle(hx, 0f, 14f, handlePaint)
            canvas.drawCircle(hx, 0f, 14f, handleBorderPaint)

            canvas.restore()
        }

        private fun applyLiveLassoCanvasTransform(canvas: Canvas) {
            canvas.translate(lassoLiveDx, lassoLiveDy)
            if (lassoLiveScale != 1f) {
                canvas.scale(lassoLiveScale, lassoLiveScale, lassoResizePivot.x, lassoResizePivot.y)
            }
        }

        private fun drawCornerHandle(canvas: Canvas, cx: Float, cy: Float) {
            val r = 11f / zoom
            handleBorderPaint.strokeWidth = 2.5f / zoom
            canvas.drawCircle(cx, cy, r, handlePaint)
            canvas.drawCircle(cx, cy, r, handleBorderPaint)
        }

        private fun drawShapePreview(
            canvas: Canvas,
            kind: ShapeKind,
            sx: Float,
            sy: Float,
            ex: Float,
            ey: Float,
            brush: Brush
        ) {
            shapePreviewPaint.color = brush.colorIntArgb
            shapePreviewPaint.strokeWidth = brush.size
            when (kind) {
                ShapeKind.LINE -> canvas.drawLine(sx, sy, ex, ey, shapePreviewPaint)
                ShapeKind.ARROW -> {
                    canvas.drawLine(sx, sy, ex, ey, shapePreviewPaint)
                    val dist = hypot(ex - sx, ey - sy)
                    if (dist >= 10f) {
                        val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                        val headLen = (dist * 0.22f).coerceIn(18f, 44f)
                        val wing = 0.52
                        canvas.drawLine(
                            ex,
                            ey,
                            ex - (headLen * cos(angle - wing)).toFloat(),
                            ey - (headLen * sin(angle - wing)).toFloat(),
                            shapePreviewPaint
                        )
                        canvas.drawLine(
                            ex,
                            ey,
                            ex - (headLen * cos(angle + wing)).toFloat(),
                            ey - (headLen * sin(angle + wing)).toFloat(),
                            shapePreviewPaint
                        )
                    }
                }

                ShapeKind.RECTANGLE -> canvas.drawRect(
                    min(sx, ex),
                    min(sy, ey),
                    max(sx, ex),
                    max(sy, ey),
                    shapePreviewPaint
                )

                ShapeKind.CIRCLE -> canvas.drawOval(
                    min(sx, ex),
                    min(sy, ey),
                    max(sx, ex),
                    max(sy, ey),
                    shapePreviewPaint
                )

                ShapeKind.TRIANGLE -> {
                    val left = min(sx, ex)
                    val right = max(sx, ex)
                    val top = min(sy, ey)
                    val bottom = max(sy, ey)
                    val topX = (left + right) * 0.5f
                    canvas.drawLine(topX, top, right, bottom, shapePreviewPaint)
                    canvas.drawLine(right, bottom, left, bottom, shapePreviewPaint)
                    canvas.drawLine(left, bottom, topX, top, shapePreviewPaint)
                }
            }
        }
    }
}
