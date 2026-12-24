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
import android.graphics.RectF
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
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StylusButtonAction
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Low-latency, 144Hz tablet drawing surface combining Jetpack Ink's [InProgressStrokesView]
 * (front-buffered hardware-accelerated wet ink + [MotionEventPredictor] + unbuffered dispatch)
 * with a synchronous zero-flicker [DryPageView] rendered via [ViewStrokeRenderer].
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
            strokes: List<ActiveStroke>,
            textBoxes: List<NoteTextBox>,
            images: List<NoteImageItem>
        )
        fun onRequestEditTextBox(textBox: NoteTextBox, isNew: Boolean)
        fun onSelectedTextBoxChanged(textBox: NoteTextBox?)
        fun onSelectedImageChanged(image: NoteImageItem?)
    }

    var callbacks: Callbacks? = null

    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pdfLoadJob: Job? = null

    private val canvasStrokeRenderer = CanvasStrokeRenderer.create()
    private val dryPageView = DryPageView(context)
    private val inProgressStrokesView = InProgressStrokesView(context)
    private val motionEventPredictor: MotionEventPredictor

    private var currentNotebookId: String = ""
    private var currentPage: NotePageData = NotePageData()
    private val activeStrokes = mutableListOf<ActiveStroke>()
    private val textBoxes = mutableListOf<NoteTextBox>()
    private val images = mutableListOf<NoteImageItem>()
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

    // Gesture tracking state
    private enum class GestureMode {
        NONE,
        PAN_ZOOM,
        INK,
        ERASE,
        LASSO_DRAW,
        LASSO_MOVE,
        LASSO_RESIZE,
        SHAPE_DRAW,
        TEXT_DRAG,
        IMAGE_DRAG,
        IMAGE_RESIZE
    }

    private var gestureMode = GestureMode.NONE
    private var activeInkPointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var activeInProgressStrokeId: InProgressStrokeId? = null
    private var activeInkStyle: PenStyle = PenStyle.PRESSURE_PEN
    private var activeInkColorArgb: Long = 0xFF0F172A

    // Eraser drag state
    private var lastEraseWorldX = 0f
    private var lastEraseWorldY = 0f
    private var eraseUndoPushed = false
    private var currentEraseWorldPoint: PointF? = null

    // Shape drawing state
    private var shapeStartWorld = PointF()
    private var shapeEndWorld = PointF()
    private var shapePreviewBrush: Brush? = null

    // Lasso state
    private val lassoPathWorld = mutableListOf<PointF>()
    private var lassoSelection = LassoSelectionState()
    private var lassoDragAnchorWorld = PointF()
    private var lassoLiveDx = 0f
    private var lassoLiveDy = 0f
    private var lassoLiveScale = 1f
    private var lassoResizePivot = PointF()
    private var lassoStartDistance = 1f

    // Text box / image drag state
    private var selectedTextBoxId: String? = null
    private var selectedImageId: String? = null
    private var itemDragStartWorld = PointF()
    private var itemMovedDuringDrag = false
    private var itemUndoPushed = false
    private var pendingNewTextTapWorld = PointF()

    // Hover state for Moto Pen Pro
    private var hoverWorldPoint: PointF? = null
    private var hoverUsesEraserCursor: Boolean = false

    // Single-finger / multi-finger pan & pinch zoom
    private var lastPanFocusX = 0f
    private var lastPanFocusY = 0f
    private var lastPanPointerCount = 0

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                if (!factor.isFinite() || factor <= 0f) return false
                applyZoomAround(zoom * factor, detector.focusX, detector.focusY)
                return true
            }
        }
    )

    init {
        setBackgroundColor(0xFFE5EAF0.toInt())
        addView(
            dryPageView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        addView(
            inProgressStrokesView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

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
                        stroke = stroke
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
        pdfLoadJob?.cancel()
        viewScope.cancel()
        recycleBitmaps()
        super.onDetachedFromWindow()
    }

    fun setToolAndConfig(tool: EditorTool, config: PenWorkspaceConfig) {
        val toolChanged = activeTool != tool
        activeTool = tool
        workspaceConfig = config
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
            dryPageView.invalidate()
        }
    }

    fun bindPage(notebookId: String, page: NotePageData, resetViewport: Boolean) {
        inProgressStrokesView.cancelUnfinishedStrokes()
        resetGestureState()

        val pageChanged = currentNotebookId != notebookId || currentPage.id != page.id
        currentNotebookId = notebookId
        currentPage = page

        if (pageChanged) {
            undoManager.clear()
            selectedTextBoxId = null
            selectedImageId = null
            lassoSelection = LassoSelectionState()
            callbacks?.onSelectionChanged(lassoSelection, null)
            callbacks?.onSelectedTextBoxChanged(null)
            callbacks?.onSelectedImageChanged(null)
            recycleBitmaps()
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
                        stroke = decoded
                    )
                )
            }
        }
        textBoxes.clear()
        textBoxes.addAll(page.textBoxes)
        images.clear()
        images.addAll(page.images)
        preloadImageAssets()
        loadPdfPageIfNeeded()

        if (resetViewport || pageChanged) {
            hasUserAdjustedViewport = false
            fitPageToViewport()
        }
        dryPageView.invalidate()
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
    }

    fun updatePageAppearance(page: NotePageData) {
        currentPage = currentPage.copy(
            template = page.template,
            paperColor = page.paperColor,
            bookmarked = page.bookmarked
        )
        dryPageView.invalidate()
    }

    fun fitPageToViewport() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val pad = 36f * resources.displayMetrics.density
        val availW = (vw - pad * 2f).coerceAtLeast(100f)
        val availH = (vh - pad * 2f).coerceAtLeast(100f)
        val fitScale = min(availW / currentPage.width, availH / currentPage.height)
            .coerceIn(0.35f, 2.5f)
        zoom = fitScale
        panX = (vw - currentPage.width * zoom) * 0.5f
        panY = max(pad, (vh - currentPage.height * zoom) * 0.5f)
        updateMatrices()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
    }

    fun resetZoom100() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val fitW = ((vw - 48f) / currentPage.width).coerceIn(0.4f, 3.0f)
        zoom = fitW
        panX = (vw - currentPage.width * zoom) * 0.5f
        panY = 24f
        hasUserAdjustedViewport = true
        updateMatrices()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
    }

    fun undo() {
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.undo(captureSnapshot()) ?: return
        applySnapshot(restored)
    }

    fun redo() {
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.redo(captureSnapshot()) ?: return
        applySnapshot(restored)
    }

    fun clearPageContent() {
        if (activeStrokes.isEmpty() && textBoxes.isEmpty() && images.isEmpty()) return
        inProgressStrokesView.cancelUnfinishedStrokes()
        undoManager.recordBeforeMutation(captureSnapshot())
        activeStrokes.clear()
        textBoxes.clear()
        images.clear()
        clearLassoSelection()
        selectedTextBoxId = null
        selectedImageId = null
        callbacks?.onSelectedTextBoxChanged(null)
        callbacks?.onSelectedImageChanged(null)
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
        val updated = textBox.copy(text = cleanText)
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
        val targetWidth = (currentPage.width * 0.42f).coerceIn(220f, 640f)
        val aspect = if (bmpWidth > 0) bmpHeight.toFloat() / bmpWidth.toFloat() else 0.75f
        val targetHeight = (targetWidth * aspect).coerceIn(140f, currentPage.height * 0.7f)
        val item = NoteImageItem(
            fileName = fileName,
            x = (currentPage.width - targetWidth) * 0.5f,
            y = (currentPage.height - targetHeight) * 0.35f,
            width = targetWidth,
            height = targetHeight
        )
        undoManager.recordBeforeMutation(captureSnapshot())
        images.add(item)
        preloadImageAssets()
        selectedImageId = item.id
        callbacks?.onSelectedImageChanged(item)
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

    fun deleteLassoSelection() {
        if (lassoSelection.isEmpty) return
        undoManager.recordBeforeMutation(captureSnapshot())
        activeStrokes.removeAll { it.id in lassoSelection.strokeIds }
        textBoxes.removeAll { it.id in lassoSelection.textBoxIds }
        images.removeAll { it.id in lassoSelection.imageIds }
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

        lassoSelection = LassoSelectionState(newStrokeIds, newTextIds, newImageIds)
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
        callbacks?.onSelectionChanged(lassoSelection, null)
        dryPageView.invalidate()
    }

    fun getCurrentSnapshotStrokes(): List<ActiveStroke> = activeStrokes.toList()
    fun getCurrentTextBoxes(): List<NoteTextBox> = textBoxes.toList()
    fun getCurrentImages(): List<NoteImageItem> = images.toList()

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

        // OS-level palm rejection cancellation
        if (actionMasked == MotionEvent.ACTION_CANCEL || (ev.flags and MotionEvent.FLAG_CANCELED) != 0) {
            cancelActiveInteractions(ev)
            return true
        }

        // Transition seamlessly to 2-finger pan/zoom if a second pointer touches down
        if (actionMasked == MotionEvent.ACTION_POINTER_DOWN && ev.pointerCount >= 2) {
            cancelActiveInteractions(ev)
            gestureMode = GestureMode.PAN_ZOOM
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

        // When Stylus-Only Palm Rejection is ON, fingers strictly pan & zoom (never leave stray ink)
        if (actionMasked == MotionEvent.ACTION_DOWN) {
            hoverWorldPoint = null
            val shouldFingerPan = (primaryToolType == MotionEvent.TOOL_TYPE_FINGER && workspaceConfig.stylusOnlyMode) ||
                activeTool == EditorTool.PAN
            if (shouldFingerPan && activeTool != EditorTool.TEXT && activeTool != EditorTool.IMAGE) {
                gestureMode = GestureMode.PAN_ZOOM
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
            EditorTool.TEXT -> handleTextTouch(ev)
            EditorTool.IMAGE -> handleImageTouch(ev)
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

    private fun handlePanZoomTouch(ev: MotionEvent) {
        scaleGestureDetector.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                lastPanFocusX = averageX(ev)
                lastPanFocusY = averageY(ev)
                lastPanPointerCount = ev.pointerCount
            }

            MotionEvent.ACTION_MOVE -> {
                val count = ev.pointerCount
                val fx = averageX(ev)
                val fy = averageY(ev)
                if (count == lastPanPointerCount) {
                    val dx = fx - lastPanFocusX
                    val dy = fy - lastPanFocusY
                    panX += dx
                    panY += dy
                    clampPan()
                    hasUserAdjustedViewport = true
                    updateMatrices()
                    dryPageView.invalidate()
                    emitSelectionScreenBounds()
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

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                gestureMode = GestureMode.NONE
                lastPanPointerCount = 0
            }
        }
    }

    private fun handleInkTouch(ev: MotionEvent, effectiveTool: EditorTool) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                requestUnbufferedDispatch(ev)
                motionEventPredictor.record(ev)
                updateMatrices()

                val pointerId = ev.getPointerId(0)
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
                activeInkPointerId = pointerId
                activeInProgressStrokeId = inProgressStrokesView.startStroke(
                    event = ev,
                    pointerId = pointerId,
                    brush = brush,
                    motionEventToWorldTransform = viewToWorldMatrix
                )
                gestureMode = GestureMode.INK
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.INK) return
                val strokeId = activeInProgressStrokeId ?: return
                val idx = ev.findPointerIndex(activeInkPointerId)
                if (idx < 0) return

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
                val pointerId = ev.getPointerId(ev.actionIndex)
                if (pointerId == activeInkPointerId) {
                    activeInProgressStrokeId?.let { strokeId ->
                        inProgressStrokesView.finishStroke(ev, pointerId, strokeId)
                    }
                    activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                    activeInProgressStrokeId = null
                    gestureMode = GestureMode.NONE
                }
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
                        lassoLiveDx = worldPt.x - lassoDragAnchorWorld.x
                        lassoLiveDy = worldPt.y - lassoDragAnchorWorld.y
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
                when (gestureMode) {
                    GestureMode.LASSO_DRAW -> {
                        if (lassoPathWorld.size >= 3) {
                            val selectedStrokes = activeStrokes
                                .filter { InkGeometryUtils.strokeInsideLasso(it.stroke, lassoPathWorld) }
                                .map { it.id }
                                .toSet()
                            val selectedTexts = textBoxes
                                .filter { tb ->
                                    InkGeometryUtils.isPointInPolygon(
                                        tb.x + tb.width * 0.5f,
                                        tb.y + 24f,
                                        lassoPathWorld
                                    )
                                }
                                .map { it.id }
                                .toSet()
                            val selectedImgs = images
                                .filter { img ->
                                    InkGeometryUtils.isPointInPolygon(
                                        img.x + img.width * 0.5f,
                                        img.y + img.height * 0.5f,
                                        lassoPathWorld
                                    )
                                }
                                .map { it.id }
                                .toSet()
                            lassoSelection = LassoSelectionState(selectedStrokes, selectedTexts, selectedImgs)
                        }
                        lassoPathWorld.clear()
                        emitSelectionScreenBounds()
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
        notifyContentMutated()
    }

    private fun handleShapeTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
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
                                stroke = shapeStroke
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
                    val idx = textBoxes.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        val tb = textBoxes[idx]
                        val updated = tb.copy(
                            x = (tb.x + dx).coerceIn(0f, currentPage.width - 80f),
                            y = (tb.y + dy).coerceIn(0f, currentPage.height - 40f)
                        )
                        textBoxes[idx] = updated
                        callbacks?.onSelectedTextBoxChanged(updated)
                    }
                    itemDragStartWorld = worldPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val id = selectedTextBoxId
                if (id != null) {
                    if (itemMovedDuringDrag) {
                        notifyContentMutated()
                    } else {
                        val tb = textBoxes.find { it.id == id }
                        if (tb != null) {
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
                        fontSizeSp = 18f
                    )
                    callbacks?.onRequestEditTextBox(newTb, true)
                }
                gestureMode = GestureMode.NONE
            }
        }
    }

    private fun handleImageTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val currentSel = images.find { it.id == selectedImageId }
                if (currentSel != null) {
                    val handleRadius = 36f / zoom
                    val distHandle = hypot(
                        worldPt.x - (currentSel.x + currentSel.width),
                        worldPt.y - (currentSel.y + currentSel.height)
                    )
                    if (distHandle <= handleRadius) {
                        gestureMode = GestureMode.IMAGE_RESIZE
                        itemDragStartWorld = worldPt
                        itemUndoPushed = false
                        return
                    }
                }

                val hit = images.lastOrNull { img ->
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
                if (idx < 0) return
                val img = images[idx]
                val dx = worldPt.x - itemDragStartWorld.x
                val dy = worldPt.y - itemDragStartWorld.y

                if (gestureMode == GestureMode.IMAGE_DRAG) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(captureSnapshot())
                        itemUndoPushed = true
                    }
                    val updated = img.copy(x = img.x + dx, y = img.y + dy)
                    images[idx] = updated
                    callbacks?.onSelectedImageChanged(updated)
                    itemMovedDuringDrag = true
                    itemDragStartWorld = worldPt
                    dryPageView.invalidate()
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
                if (itemMovedDuringDrag) {
                    notifyContentMutated()
                }
                gestureMode = GestureMode.NONE
            }
        }
    }

    private fun cancelActiveInteractions(ev: MotionEvent) {
        activeInProgressStrokeId?.let { inProgressStrokesView.cancelStroke(it, ev) }
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        shapePreviewBrush = null
        lassoPathWorld.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        currentEraseWorldPoint = null
        gestureMode = GestureMode.NONE
        dryPageView.invalidate()
    }

    private fun resetGestureState() {
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        shapePreviewBrush = null
        lassoPathWorld.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        currentEraseWorldPoint = null
        hoverWorldPoint = null
        gestureMode = GestureMode.NONE
    }

    private fun findTextBoxAt(wx: Float, wy: Float): NoteTextBox? {
        return textBoxes.lastOrNull { tb ->
            val estHeight = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.8f)
            wx in tb.x..(tb.x + tb.width) && wy in tb.y..(tb.y + estHeight)
        }
    }

    private fun computeLassoSelectionBoundsWorld(): RectF? {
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
        if (!any) return null

        if (lassoLiveScale != 1f) {
            val left = lassoResizePivot.x + (rect.left - lassoResizePivot.x) * lassoLiveScale
            val top = lassoResizePivot.y + (rect.top - lassoResizePivot.y) * lassoLiveScale
            val right = lassoResizePivot.x + (rect.right - lassoResizePivot.x) * lassoLiveScale
            val bottom = lassoResizePivot.y + (rect.bottom - lassoResizePivot.y) * lassoLiveScale
            rect.set(left, top, right, bottom)
        }
        rect.offset(lassoLiveDx, lassoLiveDy)
        return rect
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

    private fun applyZoomAround(newZoom: Float, focusX: Float, focusY: Float) {
        val clamped = newZoom.coerceIn(0.35f, 5.0f)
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
        strokes = activeStrokes.toList(),
        textBoxes = textBoxes.toList(),
        images = images.toList()
    )

    private fun applySnapshot(snapshot: PageSnapshot) {
        activeStrokes.clear()
        activeStrokes.addAll(snapshot.strokes)
        textBoxes.clear()
        textBoxes.addAll(snapshot.textBoxes)
        images.clear()
        images.addAll(snapshot.images)
        clearLassoSelection()
        preloadImageAssets()
        dryPageView.invalidate()
        notifyContentMutated()
    }

    private fun notifyContentMutated() {
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
        callbacks?.onPageContentMutated(
            currentPage.id,
            activeStrokes.toList(),
            textBoxes.toList(),
            images.toList()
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
        // currentPdfBitmap is owned by PdfDocumentController LRU cache, so don't recycle directly
        currentPdfBitmap = null
        currentPdfWidthBucket = 0
    }

    /**
     * Renders the paper template, PDF backing, inserted images, persisted Jetpack Ink strokes,
     * text boxes, lasso selection, shape previews, and Moto Pen Pro hover cursor.
     */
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
        private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val scratchImageRect = RectF()
        private val scratchLassoBoxRect = RectF()
        private val scratchLassoPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            viewStrokeRenderer.drawWithStrokes(canvas) { scope ->
                canvas.concat(worldToViewMatrix)

                // Drop shadow under paper sheet
                val shadowOffset = 10f / zoom
                canvas.drawRect(
                    shadowOffset,
                    shadowOffset,
                    currentPage.width + shadowOffset,
                    currentPage.height + shadowOffset,
                    shadowPaint
                )

                // Paper background / template / PDF page
                PaperTemplateRenderer.drawPageBackground(
                    canvas = canvas,
                    width = currentPage.width,
                    height = currentPage.height,
                    paperColor = currentPage.paperColor,
                    template = currentPage.template,
                    pdfPageBitmap = currentPdfBitmap
                )
                canvas.drawRect(0f, 0f, currentPage.width, currentPage.height, borderPaint)

                // Inserted images
                for (img in images) {
                    val bmp = imageBitmapCache[img.fileName]
                    if (bmp != null && !bmp.isRecycled) {
                        val isLassoed = img.id in lassoSelection.imageIds
                        canvas.save()
                        if (isLassoed) {
                            applyLiveLassoCanvasTransform(canvas)
                        }
                        scratchImageRect.set(img.x, img.y, img.x + img.width, img.y + img.height)
                        canvas.drawBitmap(
                            bmp,
                            null,
                            scratchImageRect,
                            imgPaint
                        )
                        if (img.id == selectedImageId) {
                            lassoStrokePaint.strokeWidth = 3f / zoom
                            canvas.drawRect(scratchImageRect, lassoStrokePaint)
                            drawCornerHandle(canvas, scratchImageRect.right, scratchImageRect.bottom)
                        }
                        canvas.restore()
                    }
                }

                // Dry Jetpack Ink strokes
                for (active in activeStrokes) {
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

                // Text boxes
                for (tb in textBoxes) {
                    val isLassoed = tb.id in lassoSelection.textBoxIds
                    canvas.save()
                    if (isLassoed) {
                        applyLiveLassoCanvasTransform(canvas)
                    }
                    PdfDocumentController.drawTextBox(canvas, tb)
                    if (tb.id == selectedTextBoxId) {
                        val estH = max(68f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                        lassoStrokePaint.strokeWidth = 2.5f / zoom
                        canvas.drawRect(tb.x - 6f, tb.y - 6f, tb.x + tb.width + 6f, tb.y + estH, lassoStrokePaint)
                    }
                    canvas.restore()
                }

                // Live shape drag preview
                if (gestureMode == GestureMode.SHAPE_DRAW && shapePreviewBrush != null) {
                    drawShapePreview(canvas, shapePreviewBrush!!)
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
                    scratchLassoBoxRect.set(selBounds.left - pad, selBounds.top - pad, selBounds.right + pad, selBounds.bottom + pad)
                    lassoStrokePaint.strokeWidth = 3f / zoom
                    canvas.drawRect(scratchLassoBoxRect, lassoFillPaint)
                    canvas.drawRect(scratchLassoBoxRect, lassoStrokePaint)
                    drawCornerHandle(canvas, scratchLassoBoxRect.right, scratchLassoBoxRect.bottom)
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

        private fun drawShapePreview(canvas: Canvas, brush: Brush) {
            shapePreviewPaint.color = brush.colorIntArgb
            shapePreviewPaint.strokeWidth = brush.size
            val sx = shapeStartWorld.x
            val sy = shapeStartWorld.y
            val ex = shapeEndWorld.x
            val ey = shapeEndWorld.y
            when (workspaceConfig.shapeKind) {
                ShapeKind.LINE -> canvas.drawLine(sx, sy, ex, ey, shapePreviewPaint)
                ShapeKind.ARROW -> {
                    canvas.drawLine(sx, sy, ex, ey, shapePreviewPaint)
                    val dist = hypot(ex - sx, ey - sy)
                    if (dist >= 10f) {
                        val angle = kotlin.math.atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                        val headLen = (dist * 0.22f).coerceIn(18f, 44f)
                        val wing = 0.52
                        canvas.drawLine(
                            ex,
                            ey,
                            ex - (headLen * kotlin.math.cos(angle - wing)).toFloat(),
                            ey - (headLen * kotlin.math.sin(angle - wing)).toFloat(),
                            shapePreviewPaint
                        )
                        canvas.drawLine(
                            ex,
                            ey,
                            ex - (headLen * kotlin.math.cos(angle + wing)).toFloat(),
                            ey - (headLen * kotlin.math.sin(angle + wing)).toFloat(),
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
            }
        }
    }
}
