package com.slatenote.app.ui.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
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
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.FrameLayout
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.rendering.android.view.ViewStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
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
import com.slatenote.app.ink.StylusButtonGestureTracker
import com.slatenote.app.ink.TaggedPageSnapshot
import com.slatenote.app.model.DEFAULT_LAYER_ID
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StickerKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.pdf.PdfDocumentController
import com.slatenote.app.ui.theme.VeloThemes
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
 * [MotionEventPredictor], supporting:
 * - Continuous vertical scrolling & Book-style single-page modes
 * - Strict page-border wet & dry ink clipping (Liang-Barsky + SurfaceView maskPath + Canvas clipRect)
 * - Calibrated Moto Pen Pro analog pressure curves + hover tilt/pressure telemetry
 * - Moto Pen side-button Activity/View interception with Single Click, Double Click, and Hold gestures
 * - Strict palm rejection & Zoom Aspect Lock
 * - Draw & Hold shape snapping, Scribble-to-Erase, Circle-to-Lasso, Layers, Ruler, Tape, Stickers, Laser
 */
@SuppressLint("ViewConstructor")
class NoteCanvasView(
    context: Context,
    private val repository: NoteRepository
) : FrameLayout(context) {

    interface Callbacks {
        fun onUndoRedoChanged(canUndo: Boolean, canRedo: Boolean)
        fun onZoomChanged(zoom: Float)
        fun onScrolledPageChanged(pageIndex: Int)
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
        fun onStylusButtonTriggered(action: StylusButtonAction, gestureLabel: String)
        fun onStylusTelemetry(pressure: Float, tiltDegrees: Float)
        fun onNotice(message: String)
    }

    var callbacks: Callbacks? = null

    private data class PageSlot(
        var index: Int,
        var page: NotePageData,
        var offsetX: Float,
        var topY: Float,
        val layers: MutableList<NoteLayer>,
        var activeLayerId: String,
        val activeStrokes: MutableList<ActiveStroke>,
        val textBoxes: MutableList<NoteTextBox>,
        val images: MutableList<NoteImageItem>,
        val tapes: MutableList<NoteTapeItem>,
        val stickers: MutableList<NoteStickerItem>,
        var pdfBitmap: Bitmap? = null,
        var pdfWidthBucket: Int = 0
    ) {
        val width: Float get() = page.width
        val height: Float get() = page.height
        val bottomY: Float get() = topY + page.height

        fun toPageLocal(worldX: Float, worldY: Float): PointF =
            PointF(worldX - offsetX, worldY - topY)

        fun toPageLocal(worldPt: PointF): PointF =
            PointF(worldPt.x - offsetX, worldPt.y - topY)

        fun containsWorldPoint(worldX: Float, worldY: Float): Boolean =
            worldX in offsetX..(offsetX + width) && worldY in topY..(topY + height)
    }

    private val pageGapWorld = 44f

    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val pdfLoadJobs = mutableMapOf<String, Job>()
    private val uiHandler = Handler(Looper.getMainLooper())

    private val canvasStrokeRenderer = CanvasStrokeRenderer.create()
    private val dryPageView = DryPageView(context)
    private val inProgressStrokesView = InProgressStrokesView(context)
    private val motionEventPredictor: MotionEventPredictor

    private var currentNotebookId: String = ""
    private var flowMode: PageFlowMode = PageFlowMode.CONTINUOUS
    private var isWhiteboardDoc: Boolean = false
    private val pageSlots = mutableListOf<PageSlot>()
    private var focusedSlotIndex: Int = 0
    private var docWorldWidth: Float = PageSizePreset.A4_PORTRAIT.width
    private var docWorldHeight: Float = PageSizePreset.A4_PORTRAIT.height

    private val undoManager = PageUndoManager<TaggedPageSnapshot>()
    private val imageBitmapCache = mutableMapOf<String, Bitmap>()
    private val uiOverlayMaskRects = mutableListOf<RectF>()

    // Camera transforms (DocWorld <-> ViewScreen)
    private var zoom: Float = 1f
    private var panX: Float = 0f
    private var panY: Float = 0f
    private var hasUserAdjustedViewport: Boolean = false
    private val worldToViewMatrix = Matrix()
    private val viewToWorldMatrix = Matrix()

    // Tool & workspace configuration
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
    private var interactionSlot: PageSlot? = null

    // Ink authoring state
    private var activeInkPointerId: Int = MotionEvent.INVALID_POINTER_ID
    private val inProgressStrokeSlots = mutableMapOf<InProgressStrokeId, PageSlot>()
    private var activeInProgressStrokeId: InProgressStrokeId? = null
    private var activeInkStyle: PenStyle = PenStyle.PRESSURE_PEN
    private var activeInkColorArgb: Long = 0xFF0F172A
    private var activeInkToolType: InputToolType = InputToolType.STYLUS
    private var activeInkStartTimeMs: Long = 0L
    private var lastInkElapsedTimeMs: Long = 0L
    private var activeInkUnitCm: Float = 0.01f
    private val activeInkPointsPage = mutableListOf<PointF>()
    private var holdAnchorPage = PointF()
    private var snappedHoldShape: RecognizedShape? = null
    private var holdShapeBrush: Brush? = null
    private val holdToSnapRunnable = Runnable { onDrawHoldTimerFired() }

    // Ruler state (Page-local inside focused slot)
    private val rulerHalfLen = 380f
    private val rulerHalfThick = 36f
    private var rulerLocalX = 620f
    private var rulerLocalY = 680f
    private var rulerLocalAngle = 0f
    private var rulerDragStartPage = PointF()
    private var rulerDragOriginCenter = PointF()
    private var rulerLineStart = PointF()
    private var rulerLineEnd = PointF()
    private var rulerLineBrush: Brush? = null

    // Eraser state (Page-local)
    private var lastErasePageX = 0f
    private var lastErasePageY = 0f
    private var eraseUndoPushed = false
    private var currentErasePagePoint: PointF? = null

    // Shape & Tape state (Page-local)
    private var shapeStartPage = PointF()
    private var shapeEndPage = PointF()
    private var shapePreviewBrush: Brush? = null
    private var tapeStartPage = PointF()
    private var tapeEndPage = PointF()

    // Lasso state (scoped to lassoOwnerPageId, in Page-local coords)
    private var lassoOwnerPageId: String? = null
    private val lassoPathPage = mutableListOf<PointF>()
    private var lassoSelection = LassoSelectionState()
    private var lassoDragAnchorPage = PointF()
    private var lassoLiveDx = 0f
    private var lassoLiveDy = 0f
    private var lassoLiveScale = 1f
    private var lassoResizePivot = PointF()
    private var lassoStartDistance = 1f

    // Item selection (paired with owner pageId)
    private var selectedOwnerPageId: String? = null
    private var selectedTextBoxId: String? = null
    private var selectedImageId: String? = null
    private var selectedStickerId: String? = null
    private var selectedTapeId: String? = null
    private var itemDragStartPage = PointF()
    private var itemMovedDuringDrag = false
    private var itemUndoPushed = false
    private var pendingNewTextTapPage = PointF()

    // Alignment snap guides (Page-local inside interactionSlot)
    private var activeSnapGuideX: Float? = null
    private var activeSnapGuideY: Float? = null
    private var activeSnapGuidePageId: String? = null

    // Hover & Palm rejection timestamps
    private var hoverWorldPoint: PointF? = null
    private var hoverUsesEraserCursor: Boolean = false
    private var lastStylusHoverTimeMs: Long = 0L
    private var lastStylusTouchTimeMs: Long = 0L
    private var lastTelemetryDispatchMs: Long = 0L

    // Multi-finger pan/zoom & 2/3-finger tap Undo/Redo
    private var lastPanFocusX = 0f
    private var lastPanFocusY = 0f
    private var lastPanPointerCount = 0
    private var panGestureStartTimeMs = 0L
    private var panStartFocusX = 0f
    private var panStartFocusY = 0f
    private var panPeakPointers = 0
    private var panMovedBeyondTap = false

    // Stylus Side Button Gesture Tracker (Click / Double-Click / Hold)
    private var stylusHoldOverrideTool: EditorTool? = null
    private var lastButtonSignalLabel = "Stylus Button"
    private val buttonHoldRunnable = Runnable {
        if (stylusButtonTracker.onHoldTimerCheck(SystemClock.uptimeMillis())) {
            dryPageView.invalidate()
        }
    }
    private val buttonSingleClickRunnable = Runnable {
        stylusButtonTracker.onSingleClickTimeout(SystemClock.uptimeMillis())
    }
    private val stylusButtonTracker = StylusButtonGestureTracker(
        onSingleClick = {
            val action = workspaceConfig.stylusButtonClickAction
            callbacks?.onStylusButtonTriggered(action, "Single Click · $lastButtonSignalLabel")
        },
        onDoubleClick = {
            val action = workspaceConfig.stylusButtonDoubleClickAction
            callbacks?.onStylusButtonTriggered(action, "Double Click · $lastButtonSignalLabel")
        },
        onHoldStart = {
            val holdAction = workspaceConfig.stylusButtonAction
            stylusHoldOverrideTool = when (holdAction) {
                StylusButtonAction.ERASER -> EditorTool.ERASER
                StylusButtonAction.LASSO -> EditorTool.LASSO
                StylusButtonAction.HOLD_PAN -> EditorTool.PAN
                else -> null
            }
            if (stylusHoldOverrideTool != null && gestureMode == GestureMode.INK) {
                // Upgrade accidental starting stroke cleanly if user holds button right at touchdown
                activeInProgressStrokeId?.let { runCatching { inProgressStrokesView.cancelStroke(it) } }
                activeInProgressStrokeId = null
                gestureMode = GestureMode.NONE
            }
            callbacks?.onStylusButtonTriggered(holdAction, "Hold · $lastButtonSignalLabel")
            dryPageView.invalidate()
        },
        onHoldEnd = {
            val hadOverride = stylusHoldOverrideTool != null
            stylusHoldOverrideTool = null
            if (hadOverride && gestureMode == GestureMode.ERASE) {
                gestureMode = GestureMode.NONE
                currentErasePagePoint = null
                if (eraseUndoPushed) notifySlotMutated(interactionSlot)
            }
            dryPageView.invalidate()
        }
    )

    // Laser trail points (in DocWorld space)
    private data class LaserPoint(val x: Float, val y: Float, val timeMs: Long)
    private val laserPoints = mutableListOf<LaserPoint>()

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (workspaceConfig.zoomLocked) return false
                val factor = detector.scaleFactor
                if (!factor.isFinite() || factor <= 0f) return false
                if (abs(factor - 1f) > 0.025f) {
                    panMovedBeyondTap = true
                }
                applyZoomAround(zoom * factor, detector.focusX, detector.focusY)
                return true
            }
        }
    )

    init {
        setBackgroundColor(VeloThemes.StudioBone.canvasDeskArgb)
        isFocusable = true
        isFocusableInTouchMode = true
        isContextClickable = true
        setOnContextClickListener { true }

        addView(dryPageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(inProgressStrokesView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        inProgressStrokesView.eagerInit()
        motionEventPredictor = MotionEventPredictor.newInstance(inProgressStrokesView)

        inProgressStrokesView.addFinishedStrokesListener(object : InProgressStrokesFinishedListener {
            override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
                if (strokes.isEmpty()) return
                val groupedBySlot = mutableMapOf<PageSlot, MutableList<Stroke>>()
                for ((strokeId, rawStroke) in strokes) {
                    val slot = inProgressStrokeSlots.remove(strokeId) ?: currentSlot() ?: continue
                    val clipped = if (isWhiteboardDoc) {
                        listOf(rawStroke)
                    } else {
                        InkGeometryUtils.clipStrokeToPageBounds(rawStroke, slot.width, slot.height, inset = 1.5f)
                    }
                    if (clipped.isNotEmpty()) {
                        groupedBySlot.getOrPut(slot) { mutableListOf() }.addAll(clipped)
                    }
                }
                for ((slot, slotStrokes) in groupedBySlot) {
                    val snapshotBefore = captureSlotSnapshot(slot)
                    val added = slotStrokes.map { st ->
                        ActiveStroke(
                            id = UUID.randomUUID().toString(),
                            penStyle = activeInkStyle,
                            rawColorArgb = activeInkColorArgb,
                            stroke = st,
                            layerId = slot.activeLayerId
                        )
                    }
                    undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, snapshotBefore))
                    slot.activeStrokes.addAll(added)
                    notifySlotMutated(slot)
                }
                dryPageView.invalidate()
                inProgressStrokesView.removeFinishedStrokes(strokes.keys)
                updateLiveInkMaskPath()
            }
        })
    }

    override fun performContextClick(): Boolean {
        // Prevent Android/OEM secondary context-click popup when Moto Pen side button is pressed
        return true
    }

    override fun performContextClick(x: Float, y: Float): Boolean {
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && !hasUserAdjustedViewport) {
            fitPreferredViewport()
        } else {
            updateLiveInkMaskPath()
        }
    }

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        uiHandler.removeCallbacks(buttonHoldRunnable)
        uiHandler.removeCallbacks(buttonSingleClickRunnable)
        stylusButtonTracker.reset()
        pdfLoadJobs.values.forEach { it.cancel() }
        pdfLoadJobs.clear()
        viewScope.cancel()
        recycleBitmaps()
        super.onDetachedFromWindow()
    }

    fun setToolAndConfig(tool: EditorTool, config: PenWorkspaceConfig) {
        val toolChanged = activeTool != tool
        val rulerChanged = workspaceConfig.showRuler != config.showRuler
        val doubleClickChanged = workspaceConfig.stylusButtonDoubleClickAction != config.stylusButtonDoubleClickAction
        val themeChanged = workspaceConfig.studioThemeId != config.studioThemeId

        activeTool = tool
        workspaceConfig = config
        if (themeChanged) {
            val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val preset = VeloThemes.resolveWithContext(context, config.studioThemeId, isNight)
            setBackgroundColor(preset.canvasDeskArgb)
            dryPageView.applyThemePreset(preset.isDark)
        }
        if (doubleClickChanged) {
            stylusButtonTracker.setDoubleClickEnabled(config.stylusButtonDoubleClickAction != StylusButtonAction.NONE)
        }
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

    fun bindNotebookPages(
        notebookId: String,
        pages: List<NotePageData>,
        activePageIndex: Int,
        flowMode: PageFlowMode,
        isWhiteboard: Boolean,
        resetViewport: Boolean
    ) {
        if (pages.isEmpty()) return

        val notebookChanged = currentNotebookId != notebookId
        val modeChanged = this.flowMode != flowMode || this.isWhiteboardDoc != isWhiteboard
        val prevSlotsById = pageSlots.associateBy { it.page.id }

        val targetDisplayedIds = if (isWhiteboard || flowMode == PageFlowMode.BOOK) {
            listOf(pages[activePageIndex.coerceIn(0, pages.lastIndex)].id)
        } else {
            pages.map { it.id }
        }
        val currentDisplayedIds = pageSlots.map { it.page.id }
        val structuralChange = notebookChanged || modeChanged || currentDisplayedIds != targetDisplayedIds

        if (!structuralChange) {
            // Fast update in place (page template, paper tone, bookmarks, layers, or background autosave sync)
            val sourceMap = pages.associateBy { it.id }
            var layoutChanged = false
            for (slot in pageSlots) {
                val latest = sourceMap[slot.page.id] ?: continue
                if (slot.page.width != latest.width || slot.page.height != latest.height) {
                    layoutChanged = true
                }
                slot.page = latest
                if (latest.layers.isNotEmpty() && latest.layers != slot.layers) {
                    slot.layers.clear()
                    slot.layers.addAll(latest.layers)
                    if (slot.layers.none { it.id == slot.activeLayerId }) {
                        slot.activeLayerId = slot.layers.first().id
                    }
                }
            }
            if (layoutChanged) recomputeDocDimensions()
            if (resetViewport) {
                hasUserAdjustedViewport = false
                fitPreferredViewport()
            }
            dryPageView.invalidate()
            return
        }

        uiHandler.removeCallbacks(holdToSnapRunnable)
        inProgressStrokesView.cancelUnfinishedStrokes()
        inProgressStrokeSlots.clear()
        resetGestureState()

        currentNotebookId = notebookId
        this.flowMode = flowMode
        this.isWhiteboardDoc = isWhiteboard

        if (notebookChanged || modeChanged || flowMode == PageFlowMode.BOOK) {
            if (notebookChanged || flowMode == PageFlowMode.BOOK) {
                undoManager.clear()
            }
            selectedOwnerPageId = null
            selectedTextBoxId = null
            selectedImageId = null
            selectedStickerId = null
            selectedTapeId = null
            lassoOwnerPageId = null
            lassoSelection = LassoSelectionState()
            callbacks?.onSelectionChanged(lassoSelection, null)
            callbacks?.onSelectedTextBoxChanged(null)
            callbacks?.onSelectedImageChanged(null)
            callbacks?.onSelectedStickerChanged(null)
            callbacks?.onSelectedTapeChanged(null)
            if (notebookChanged) recycleBitmaps()
        }

        pageSlots.clear()
        val slotsToBuild: List<Pair<Int, NotePageData>> = if (isWhiteboard || flowMode == PageFlowMode.BOOK) {
            val safeIdx = activePageIndex.coerceIn(0, pages.lastIndex)
            listOf(safeIdx to pages[safeIdx])
        } else {
            pages.mapIndexed { idx, p -> idx to p }
        }

        val maxW = slotsToBuild.maxOfOrNull { it.second.width } ?: PageSizePreset.A4_PORTRAIT.width
        var runningY = 0f
        for ((origIdx, p) in slotsToBuild) {
            val existing = prevSlotsById[p.id]
            val offsetX = if (isWhiteboard || flowMode == PageFlowMode.BOOK) 0f else (maxW - p.width) * 0.5f
            val slot = if (existing != null && !notebookChanged) {
                existing.copy(
                    index = origIdx,
                    page = p,
                    offsetX = offsetX,
                    topY = runningY
                )
            } else {
                val decodedStrokes = p.strokes.mapNotNull { ser ->
                    BrushFactory.decodeStroke(ser)?.let { decoded ->
                        ActiveStroke(
                            id = ser.id,
                            penStyle = ser.penStyle,
                            rawColorArgb = ser.colorArgb,
                            stroke = decoded,
                            layerId = ser.layerId
                        )
                    }
                }.toMutableList()
                val slotLayers = p.layers.ifEmpty { listOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1")) }.toMutableList()
                PageSlot(
                    index = origIdx,
                    page = p,
                    offsetX = offsetX,
                    topY = runningY,
                    layers = slotLayers,
                    activeLayerId = slotLayers.first().id,
                    activeStrokes = decodedStrokes,
                    textBoxes = p.textBoxes.toMutableList(),
                    images = p.images.toMutableList(),
                    tapes = p.tapes.toMutableList(),
                    stickers = p.stickers.toMutableList()
                )
            }
            pageSlots.add(slot)
            runningY += p.height + pageGapWorld
        }

        docWorldWidth = if (pageSlots.isEmpty()) PageSizePreset.A4_PORTRAIT.width else maxW
        docWorldHeight = if (pageSlots.isEmpty()) PageSizePreset.A4_PORTRAIT.height else pageSlots.last().bottomY
        focusedSlotIndex = pageSlots.indexOfFirst { it.index == activePageIndex }.coerceAtLeast(0)

        preloadImageAssets()
        loadVisiblePdfPages()

        if (resetViewport || notebookChanged || modeChanged || (flowMode == PageFlowMode.BOOK && !workspaceConfig.zoomLocked)) {
            hasUserAdjustedViewport = false
            fitPreferredViewport()
        } else {
            clampPan()
            updateMatrices()
            updateLiveInkMaskPath()
        }
        dryPageView.invalidate()
        emitMinimapState()
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
    }

    private fun recomputeDocDimensions() {
        if (pageSlots.isEmpty()) return
        val maxW = pageSlots.maxOf { it.width }
        var runningY = 0f
        for (slot in pageSlots) {
            slot.offsetX = if (isWhiteboardDoc || flowMode == PageFlowMode.BOOK) 0f else (maxW - slot.width) * 0.5f
            slot.topY = runningY
            runningY += slot.height + pageGapWorld
        }
        docWorldWidth = maxW
        docWorldHeight = pageSlots.last().bottomY
    }

    private fun currentSlot(): PageSlot? =
        pageSlots.getOrNull(focusedSlotIndex) ?: pageSlots.firstOrNull()

    private fun findSlotById(pageId: String?): PageSlot? =
        pageSlots.find { it.page.id == pageId }

    private fun findSlotAtWorld(wx: Float, wy: Float, allowClosestFallback: Boolean): PageSlot? {
        for (slot in pageSlots) {
            if (slot.containsWorldPoint(wx, wy)) return slot
        }
        if (!allowClosestFallback || pageSlots.isEmpty()) return null
        return pageSlots.minByOrNull { slot ->
            val dy = when {
                wy < slot.topY -> slot.topY - wy
                wy > slot.bottomY -> wy - slot.bottomY
                else -> 0f
            }
            val dx = when {
                wx < slot.offsetX -> slot.offsetX - wx
                wx > slot.offsetX + slot.width -> wx - (slot.offsetX + slot.width)
                else -> 0f
            }
            dy + dx
        }
    }

    fun isWhiteboardPage(): Boolean = isWhiteboardDoc

    fun fitPreferredViewport() {
        if (flowMode == PageFlowMode.CONTINUOUS && !isWhiteboardDoc) {
            fitWidthToViewport()
        } else {
            fitPageToViewport()
        }
    }

    fun fitPageToViewport() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        val slot = currentSlot() ?: return
        if (vw <= 0f || vh <= 0f) return
        if (isWhiteboardDoc) {
            zoom = 1.0f
            panX = vw * 0.5f - (slot.width * 0.5f) * zoom
            panY = vh * 0.5f - (slot.height * 0.5f) * zoom
            if (rulerLocalX < 1000f && rulerLocalY < 1000f) {
                rulerLocalX = slot.width * 0.5f
                rulerLocalY = slot.height * 0.5f
                callbacks?.onRulerMoved(rulerLocalX, rulerLocalY, rulerLocalAngle)
            }
        } else {
            val pad = 32f * resources.displayMetrics.density
            val availW = (vw - pad * 2f).coerceAtLeast(100f)
            val availH = (vh - pad * 2f).coerceAtLeast(100f)
            val fitScale = min(availW / slot.width, availH / slot.height).coerceIn(0.35f, 2.5f)
            zoom = fitScale
            panX = (vw - docWorldWidth * zoom) * 0.5f
            panY = if (flowMode == PageFlowMode.CONTINUOUS) {
                pad - slot.topY * zoom
            } else {
                max(pad, (vh - slot.height * zoom) * 0.5f)
            }
        }
        updateMatrices()
        clampPan()
        updateMatrices()
        updateLiveInkMaskPath()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        emitMinimapState()
        loadVisiblePdfPages()
    }

    fun fitWidthToViewport() {
        val vw = width.toFloat()
        val slot = currentSlot() ?: return
        if (vw <= 0f) return
        val pad = 28f * resources.displayMetrics.density
        val availW = (vw - pad * 2f).coerceAtLeast(100f)
        val fitScale = (availW / slot.width).coerceIn(0.35f, 2.8f)
        zoom = fitScale
        panX = (vw - docWorldWidth * zoom) * 0.5f
        panY = (20f * resources.displayMetrics.density) - slot.topY * zoom
        clampPan()
        updateMatrices()
        updateLiveInkMaskPath()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        loadVisiblePdfPages()
    }

    fun setExactZoomPreset(targetZoom: Float) {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val oldLocked = workspaceConfig.zoomLocked
        val cx = vw * 0.5f
        val cy = vh * 0.5f
        val clamped = targetZoom.coerceIn(0.25f, 4.0f)
        val factor = clamped / zoom
        panX = cx - (cx - panX) * factor
        panY = cy - (cy - panY) * factor
        zoom = clamped
        clampPan()
        hasUserAdjustedViewport = true
        updateMatrices()
        updateLiveInkMaskPath()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        emitMinimapState()
        loadVisiblePdfPages()
        if (oldLocked) {
            callbacks?.onNotice("Zoom updated to ${(zoom * 100).roundToInt()}%")
        }
    }

    fun scrollToPage(pageIndex: Int) {
        val slot = pageSlots.find { it.index == pageIndex } ?: return
        focusedSlotIndex = pageSlots.indexOf(slot).coerceAtLeast(0)
        if (flowMode == PageFlowMode.CONTINUOUS && !isWhiteboardDoc && height > 0) {
            val topPad = 24f * resources.displayMetrics.density
            panY = topPad - slot.topY * zoom
            clampPan()
            updateMatrices()
            updateLiveInkMaskPath()
            dryPageView.invalidate()
            emitSelectionScreenBounds()
            loadVisiblePdfPages()
        }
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
        val slot = currentSlot() ?: return
        val center = viewToWorld(width * 0.5f, height * 0.5f)
        val local = slot.toPageLocal(center.x, center.y)
        rulerLocalX = local.x.coerceIn(100f, slot.width - 100f)
        rulerLocalY = local.y.coerceIn(100f, slot.height - 100f)
        rulerLocalAngle = 0f
        callbacks?.onRulerMoved(rulerLocalX, rulerLocalY, rulerLocalAngle)
        dryPageView.invalidate()
    }

    // Layer management on currently focused slot
    fun getLayers(): List<NoteLayer> = currentSlot()?.layers?.toList() ?: emptyList()
    fun getActiveLayerId(): String = currentSlot()?.activeLayerId ?: DEFAULT_LAYER_ID

    fun setActiveLayer(layerId: String) {
        val slot = currentSlot() ?: return
        if (slot.layers.any { it.id == layerId }) {
            slot.activeLayerId = layerId
        }
    }

    fun addLayer(name: String = "Layer ${(currentSlot()?.layers?.size ?: 1) + 1}") {
        val slot = currentSlot() ?: return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val layer = NoteLayer(name = name)
        slot.layers.add(layer)
        slot.activeLayerId = layer.id
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun toggleLayerVisibility(layerId: String) {
        val slot = currentSlot() ?: return
        val idx = slot.layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.layers[idx] = slot.layers[idx].copy(visible = !slot.layers[idx].visible)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun toggleLayerLock(layerId: String) {
        val slot = currentSlot() ?: return
        val idx = slot.layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.layers[idx] = slot.layers[idx].copy(locked = !slot.layers[idx].locked)
        notifySlotMutated(slot)
    }

    fun deleteLayer(layerId: String) {
        val slot = currentSlot() ?: return
        if (slot.layers.size <= 1) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.layers.removeAll { it.id == layerId }
        slot.activeStrokes.removeAll { it.layerId == layerId }
        slot.textBoxes.removeAll { it.layerId == layerId }
        slot.images.removeAll { it.layerId == layerId }
        slot.tapes.removeAll { it.layerId == layerId }
        slot.stickers.removeAll { it.layerId == layerId }
        if (slot.activeLayerId == layerId) slot.activeLayerId = slot.layers.first().id
        clearLassoSelection()
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun undo() {
        val currentTarget = undoManager.peekUndo() ?: return
        val slot = findSlotById(currentTarget.pageId) ?: return
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.undo(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot))) ?: return
        applyTaggedSnapshot(restored)
    }

    fun redo() {
        val currentTarget = undoManager.peekRedo() ?: return
        val slot = findSlotById(currentTarget.pageId) ?: return
        inProgressStrokesView.cancelUnfinishedStrokes()
        val restored = undoManager.redo(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot))) ?: return
        applyTaggedSnapshot(restored)
    }

    fun clearPageContent() {
        val slot = currentSlot() ?: return
        if (slot.activeStrokes.isEmpty() && slot.textBoxes.isEmpty() && slot.images.isEmpty() &&
            slot.tapes.isEmpty() && slot.stickers.isEmpty()
        ) {
            return
        }
        inProgressStrokesView.cancelUnfinishedStrokes()
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.activeStrokes.clear()
        slot.textBoxes.clear()
        slot.images.clear()
        slot.tapes.clear()
        slot.stickers.clear()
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
        notifySlotMutated(slot)
    }

    fun upsertTextBox(textBox: NoteTextBox) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val cleanText = textBox.text.trimEnd()
        val existingIdx = slot.textBoxes.indexOfFirst { it.id == textBox.id }
        if (cleanText.isBlank()) {
            if (existingIdx >= 0) {
                undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                slot.textBoxes.removeAt(existingIdx)
                if (selectedTextBoxId == textBox.id) {
                    selectedTextBoxId = null
                    callbacks?.onSelectedTextBoxChanged(null)
                }
                dryPageView.invalidate()
                notifySlotMutated(slot)
            }
            return
        }
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val updated = textBox.copy(
            text = cleanText,
            layerId = if (existingIdx >= 0) textBox.layerId else slot.activeLayerId
        )
        if (existingIdx >= 0) slot.textBoxes[existingIdx] = updated else slot.textBoxes.add(updated)
        selectedOwnerPageId = slot.page.id
        selectedTextBoxId = updated.id
        callbacks?.onSelectedTextBoxChanged(updated)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun toggleTextBoxLock(textBoxId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.textBoxes.indexOfFirst { it.id == textBoxId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val next = slot.textBoxes[idx].copy(locked = !slot.textBoxes[idx].locked)
        slot.textBoxes[idx] = next
        if (selectedTextBoxId == textBoxId) callbacks?.onSelectedTextBoxChanged(next)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun deleteTextBox(textBoxId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.textBoxes.indexOfFirst { it.id == textBoxId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.textBoxes.removeAt(idx)
        if (selectedTextBoxId == textBoxId) {
            selectedTextBoxId = null
            callbacks?.onSelectedTextBoxChanged(null)
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun addImageItem(fileName: String, bmpWidth: Int, bmpHeight: Int) {
        val center = viewToWorld(width * 0.5f, height * 0.45f)
        val slot = findSlotAtWorld(center.x, center.y, allowClosestFallback = true) ?: currentSlot() ?: return
        val local = slot.toPageLocal(center.x, center.y)
        val targetWidth = min(slot.width * 0.42f, 520f).coerceAtLeast(240f)
        val aspect = if (bmpWidth > 0) bmpHeight.toFloat() / bmpWidth.toFloat() else 0.75f
        val targetHeight = (targetWidth * aspect).coerceIn(140f, 700f)
        val item = NoteImageItem(
            fileName = fileName,
            x = (local.x - targetWidth * 0.5f).coerceIn(20f, max(20f, slot.width - targetWidth)),
            y = (local.y - targetHeight * 0.5f).coerceIn(20f, max(20f, slot.height - targetHeight)),
            width = targetWidth,
            height = targetHeight,
            layerId = slot.activeLayerId
        )
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.images.add(item)
        preloadImageAssets()
        selectedOwnerPageId = slot.page.id
        selectedImageId = item.id
        callbacks?.onSelectedImageChanged(item)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun updateImageCrop(imageId: String, left: Float, top: Float, right: Float, bottom: Float) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        val img = slot.images[idx]
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn(l + 0.08f, 1f)
        val b = bottom.coerceIn(t + 0.08f, 1f)
        val oldAspect = ((img.cropBottom - img.cropTop) / (img.cropRight - img.cropLeft).coerceAtLeast(0.05f))
        val newAspect = ((b - t) / (r - l).coerceAtLeast(0.05f))
        val updatedHeight = (img.height * (newAspect / oldAspect.coerceAtLeast(0.05f))).coerceIn(60f, 1200f)
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val updated = img.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b, height = updatedHeight)
        slot.images[idx] = updated
        if (selectedImageId == imageId) callbacks?.onSelectedImageChanged(updated)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun toggleImageLock(imageId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val next = slot.images[idx].copy(locked = !slot.images[idx].locked)
        slot.images[idx] = next
        if (selectedImageId == imageId) callbacks?.onSelectedImageChanged(next)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun deleteImageItem(imageId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.images.indexOfFirst { it.id == imageId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.images.removeAt(idx)
        if (selectedImageId == imageId) {
            selectedImageId = null
            callbacks?.onSelectedImageChanged(null)
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun addSticker(kind: StickerKind, label: String = kind.label) {
        val center = viewToWorld(width * 0.5f, height * 0.45f)
        val slot = findSlotAtWorld(center.x, center.y, allowClosestFallback = true) ?: currentSlot() ?: return
        if (!isSlotActiveLayerEditable(slot)) return
        val local = slot.toPageLocal(center.x, center.y)
        val isBadge = kind.name.startsWith("BADGE_")
        val isStudyCard = kind.category == com.slatenote.app.model.StickerCategory.STUDY && !isBadge
        val w = when {
            isBadge -> 220f
            isStudyCard -> 260f
            else -> 240f
        }
        val h = when {
            isBadge -> 74f
            isStudyCard -> 170f
            else -> 195f
        }
        val item = NoteStickerItem(
            kind = kind,
            x = (local.x - w * 0.5f).coerceIn(16f, max(16f, slot.width - w)),
            y = (local.y - h * 0.5f).coerceIn(16f, max(16f, slot.height - h)),
            width = w,
            height = h,
            label = label,
            layerId = slot.activeLayerId
        )
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.stickers.add(item)
        selectedOwnerPageId = slot.page.id
        selectedStickerId = item.id
        callbacks?.onSelectedStickerChanged(item)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun updateStickerLabel(stickerId: String, label: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val next = slot.stickers[idx].copy(label = label)
        slot.stickers[idx] = next
        if (selectedStickerId == stickerId) callbacks?.onSelectedStickerChanged(next)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun toggleStickerLock(stickerId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val next = slot.stickers[idx].copy(locked = !slot.stickers[idx].locked)
        slot.stickers[idx] = next
        if (selectedStickerId == stickerId) callbacks?.onSelectedStickerChanged(next)
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun deleteSticker(stickerId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.stickers.indexOfFirst { it.id == stickerId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.stickers.removeAt(idx)
        if (selectedStickerId == stickerId) {
            selectedStickerId = null
            callbacks?.onSelectedStickerChanged(null)
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun revealAllTapes(reveal: Boolean) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        if (slot.tapes.isEmpty()) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        for (i in slot.tapes.indices) {
            slot.tapes[i] = slot.tapes[i].copy(revealed = reveal)
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun deleteTape(tapeId: String) {
        val slot = findSlotById(selectedOwnerPageId) ?: currentSlot() ?: return
        val idx = slot.tapes.indexOfFirst { it.id == tapeId }
        if (idx < 0) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.tapes.removeAt(idx)
        if (selectedTapeId == tapeId) {
            selectedTapeId = null
            callbacks?.onSelectedTapeChanged(null)
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun deleteLassoSelection() {
        val slot = findSlotById(lassoOwnerPageId) ?: return
        if (lassoSelection.isEmpty) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        slot.activeStrokes.removeAll { it.id in lassoSelection.strokeIds }
        slot.textBoxes.removeAll { it.id in lassoSelection.textBoxIds }
        slot.images.removeAll { it.id in lassoSelection.imageIds }
        slot.tapes.removeAll { it.id in lassoSelection.tapeIds }
        slot.stickers.removeAll { it.id in lassoSelection.stickerIds }
        clearLassoSelection()
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun duplicateLassoSelection() {
        val slot = findSlotById(lassoOwnerPageId) ?: return
        if (lassoSelection.isEmpty) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        val offset = 36f
        val newStrokeIds = mutableSetOf<String>()
        val newTextIds = mutableSetOf<String>()
        val newImageIds = mutableSetOf<String>()
        val newTapeIds = mutableSetOf<String>()
        val newStickerIds = mutableSetOf<String>()

        slot.activeStrokes.filter { it.id in lassoSelection.strokeIds }.forEach { src ->
            val moved = InkGeometryUtils.transformStroke(src.stroke, offset, offset)
            val id = UUID.randomUUID().toString()
            slot.activeStrokes.add(src.copy(id = id, stroke = moved))
            newStrokeIds.add(id)
        }
        slot.textBoxes.filter { it.id in lassoSelection.textBoxIds }.forEach { tb ->
            val copy = tb.copy(id = UUID.randomUUID().toString(), x = tb.x + offset, y = tb.y + offset)
            slot.textBoxes.add(copy)
            newTextIds.add(copy.id)
        }
        slot.images.filter { it.id in lassoSelection.imageIds }.forEach { img ->
            val copy = img.copy(id = UUID.randomUUID().toString(), x = img.x + offset, y = img.y + offset)
            slot.images.add(copy)
            newImageIds.add(copy.id)
        }
        slot.tapes.filter { it.id in lassoSelection.tapeIds }.forEach { tape ->
            val copy = tape.copy(id = UUID.randomUUID().toString(), x = tape.x + offset, y = tape.y + offset)
            slot.tapes.add(copy)
            newTapeIds.add(copy.id)
        }
        slot.stickers.filter { it.id in lassoSelection.stickerIds }.forEach { st ->
            val copy = st.copy(id = UUID.randomUUID().toString(), x = st.x + offset, y = st.y + offset)
            slot.stickers.add(copy)
            newStickerIds.add(copy.id)
        }

        lassoSelection = LassoSelectionState(newStrokeIds, newTextIds, newImageIds, newTapeIds, newStickerIds)
        dryPageView.invalidate()
        emitSelectionScreenBounds()
        notifySlotMutated(slot)
    }

    fun recolorLassoSelection(newColorArgb: Long) {
        val slot = findSlotById(lassoOwnerPageId) ?: return
        if (lassoSelection.strokeIds.isEmpty() && lassoSelection.textBoxIds.isEmpty()) return
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        for (i in slot.activeStrokes.indices) {
            val s = slot.activeStrokes[i]
            if (s.id in lassoSelection.strokeIds) {
                val recolored = InkGeometryUtils.recolorStroke(
                    s.stroke,
                    s.penStyle,
                    newColorArgb
                )
                slot.activeStrokes[i] = s.copy(rawColorArgb = newColorArgb, stroke = recolored)
            }
        }
        for (i in slot.textBoxes.indices) {
            val tb = slot.textBoxes[i]
            if (tb.id in lassoSelection.textBoxIds) {
                slot.textBoxes[i] = tb.copy(colorArgb = newColorArgb)
            }
        }
        dryPageView.invalidate()
        notifySlotMutated(slot)
    }

    fun clearLassoSelection() {
        lassoOwnerPageId = null
        lassoSelection = LassoSelectionState()
        lassoPathPage.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        activeSnapGuidePageId = null
        callbacks?.onSelectionChanged(lassoSelection, null)
        dryPageView.invalidate()
    }

    fun setOverlayMaskRects(rects: List<RectF>) {
        uiOverlayMaskRects.clear()
        uiOverlayMaskRects.addAll(rects)
        updateLiveInkMaskPath()
    }

    private fun updateLiveInkMaskPath(restrictToSlot: PageSlot? = null) {
        val vw = width.toFloat()
        val vh = height.toFloat()
        val slotToMask = restrictToSlot
            ?: inProgressStrokeSlots.values.firstOrNull()
            ?: currentSlot()

        if (vw <= 0f || vh <= 0f) {
            inProgressStrokesView.maskPath = null
            return
        }

        val path = Path()
        for (r in uiOverlayMaskRects) {
            path.addRect(r, Path.Direction.CW)
        }

        // Clip live wet ink strictly inside the active page border on non-whiteboard pages
        if (!isWhiteboardDoc && slotToMask != null) {
            val pageWorldRect = RectF(
                slotToMask.offsetX,
                slotToMask.topY,
                slotToMask.offsetX + slotToMask.width,
                slotToMask.topY + slotToMask.height
            )
            worldToViewMatrix.mapRect(pageWorldRect)
            if (pageWorldRect.top > 0f) {
                path.addRect(0f, 0f, vw, pageWorldRect.top, Path.Direction.CW)
            }
            if (pageWorldRect.bottom < vh) {
                path.addRect(0f, pageWorldRect.bottom, vw, vh, Path.Direction.CW)
            }
            if (pageWorldRect.left > 0f) {
                path.addRect(0f, max(0f, pageWorldRect.top), pageWorldRect.left, min(vh, pageWorldRect.bottom), Path.Direction.CW)
            }
            if (pageWorldRect.right < vw) {
                path.addRect(pageWorldRect.right, max(0f, pageWorldRect.top), vw, min(vh, pageWorldRect.bottom), Path.Direction.CW)
            }
        }

        inProgressStrokesView.maskPath = if (path.isEmpty) null else path
    }

    // ---- Moto Pen Side Button Hardware Event Handling (Activity & View channels) ----

    fun handleActivityKeyEvent(event: KeyEvent): Boolean {
        if (!isStylusSideButtonKeyCode(event.keyCode)) return false
        val signalName = KeyEvent.keyCodeToString(event.keyCode)
        val now = SystemClock.uptimeMillis()
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount > 0) return true
                lastButtonSignalLabel = signalName
                if (stylusButtonTracker.onButtonDown(now)) {
                    uiHandler.removeCallbacks(buttonSingleClickRunnable)
                    uiHandler.postDelayed(buttonHoldRunnable, 325L)
                }
                return true
            }

            KeyEvent.ACTION_UP -> {
                lastButtonSignalLabel = signalName
                uiHandler.removeCallbacks(buttonHoldRunnable)
                if (stylusButtonTracker.onButtonUp(now)) {
                    uiHandler.postDelayed(buttonSingleClickRunnable, 315L)
                }
                return true
            }
        }
        return true
    }

    fun handleActivityGenericMotionEvent(event: MotionEvent): Boolean {
        return handleStylusButtonMotionEvent(event)
    }

    private fun isStylusSideButtonKeyCode(keyCode: Int): Boolean {
        return keyCode == KEYCODE_STYLUS_PRIMARY ||
            keyCode == KEYCODE_STYLUS_SECONDARY ||
            keyCode == KEYCODE_STYLUS_TERTIARY ||
            keyCode == KEYCODE_STYLUS_TAIL
    }

    private fun handleStylusButtonMotionEvent(event: MotionEvent): Boolean {
        val isStylusSource = event.isFromSource(InputDevice.SOURCE_STYLUS) ||
            (event.pointerCount > 0 && (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER))
        if (!isStylusSource) return false

        val now = SystemClock.uptimeMillis()
        val actionMasked = event.actionMasked
        if (actionMasked == MotionEvent.ACTION_BUTTON_PRESS) {
            val ab = event.actionButton
            if (ab == MotionEvent.BUTTON_STYLUS_PRIMARY || ab == MotionEvent.BUTTON_STYLUS_SECONDARY) {
                lastButtonSignalLabel = if (ab == MotionEvent.BUTTON_STYLUS_PRIMARY) "Side Btn 1" else "Side Btn 2"
                if (stylusButtonTracker.onButtonDown(now)) {
                    uiHandler.removeCallbacks(buttonSingleClickRunnable)
                    uiHandler.postDelayed(buttonHoldRunnable, 325L)
                }
                return true
            }
        } else if (actionMasked == MotionEvent.ACTION_BUTTON_RELEASE) {
            val ab = event.actionButton
            if (ab == MotionEvent.BUTTON_STYLUS_PRIMARY || ab == MotionEvent.BUTTON_STYLUS_SECONDARY) {
                lastButtonSignalLabel = if (ab == MotionEvent.BUTTON_STYLUS_PRIMARY) "Side Btn 1" else "Side Btn 2"
                uiHandler.removeCallbacks(buttonHoldRunnable)
                if (stylusButtonTracker.onButtonUp(now)) {
                    uiHandler.postDelayed(buttonSingleClickRunnable, 315L)
                }
                return true
            }
        }

        // Fallback edge detection via buttonState bitmask (some Lenovo/Moto USI drivers only toggle buttonState during hover/move)
        val btnPressed = (event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0
        if (btnPressed && !stylusButtonTracker.isButtonDown()) {
            lastButtonSignalLabel = "Barrel State"
            if (stylusButtonTracker.onButtonDown(now)) {
                uiHandler.removeCallbacks(buttonSingleClickRunnable)
                uiHandler.postDelayed(buttonHoldRunnable, 325L)
            }
        } else if (!btnPressed && stylusButtonTracker.isButtonDown()) {
            lastButtonSignalLabel = "Barrel State"
            uiHandler.removeCallbacks(buttonHoldRunnable)
            if (stylusButtonTracker.onButtonUp(now)) {
                uiHandler.postDelayed(buttonSingleClickRunnable, 315L)
            }
        }
        return false
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && handleActivityKeyEvent(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && handleActivityKeyEvent(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (handleStylusButtonMotionEvent(event)) return true
        return super.onGenericMotionEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (handleStylusButtonMotionEvent(event)) return true
        val masked = event.actionMasked
        if (masked == MotionEvent.ACTION_HOVER_ENTER ||
            masked == MotionEvent.ACTION_HOVER_MOVE ||
            masked == MotionEvent.ACTION_HOVER_EXIT
        ) {
            val toolType = event.getToolType(0)
            if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
                lastStylusHoverTimeMs = if (masked == MotionEvent.ACTION_HOVER_EXIT) 0L else SystemClock.uptimeMillis()
                if (masked == MotionEvent.ACTION_HOVER_EXIT) {
                    hoverWorldPoint = null
                    hoverUsesEraserCursor = false
                } else {
                    emitTelemetryThrottled(event, 0)
                    hoverWorldPoint = if (workspaceConfig.showHoverCursor) viewToWorld(event.x, event.y) else null
                    val holdEraser = stylusHoldOverrideTool == EditorTool.ERASER ||
                        ((event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0 &&
                            workspaceConfig.stylusButtonAction == StylusButtonAction.ERASER)
                    hoverUsesEraserCursor = toolType == MotionEvent.TOOL_TYPE_ERASER ||
                        activeTool == EditorTool.ERASER ||
                        holdEraser
                }
                dryPageView.invalidate()
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        handleStylusButtonMotionEvent(ev)

        val actionMasked = ev.actionMasked
        val actionIdx = ev.actionIndex
        val primaryToolType = ev.getToolType(0)
        val isStylusOrEraser = primaryToolType == MotionEvent.TOOL_TYPE_STYLUS ||
            primaryToolType == MotionEvent.TOOL_TYPE_ERASER

        if (isStylusOrEraser) {
            lastStylusTouchTimeMs = SystemClock.uptimeMillis()
            emitTelemetryThrottled(ev, 0)
            if ((ev.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0) {
                // Pressing stylus tip while holding side button activates hold tool immediately
                stylusButtonTracker.activateHoldImmediately()
            }
        }

        if (actionMasked == MotionEvent.ACTION_CANCEL || (ev.flags and MotionEvent.FLAG_CANCELED) != 0) {
            cancelActiveInteractions()
            return true
        }

        // Strict Palm Rejection: never let stray finger/palm touches cancel active stylus ink/erase/shape!
        if (actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            val addedTool = ev.getToolType(actionIdx)
            if (addedTool == MotionEvent.TOOL_TYPE_FINGER && workspaceConfig.stylusOnlyMode) {
                val activeStylusGesture = gestureMode != GestureMode.NONE && gestureMode != GestureMode.PAN_ZOOM
                if (activeStylusGesture || isStylusOrEraser) {
                    // Reject palm resting while stylus is active
                    return true
                }
                val touchMajor = ev.getTouchMajor(actionIdx)
                if (touchMajor > 42f * resources.displayMetrics.density) {
                    return true
                }
            }
            if (ev.pointerCount >= 2 && (gestureMode == GestureMode.NONE || gestureMode == GestureMode.PAN_ZOOM)) {
                cancelActiveInteractions()
                panGestureStartTimeMs = SystemClock.uptimeMillis()
                panStartFocusX = averageX(ev)
                panStartFocusY = averageY(ev)
                panMovedBeyondTap = false
                gestureMode = GestureMode.PAN_ZOOM
                panPeakPointers = max(panPeakPointers, ev.pointerCount)
                lastPanFocusX = panStartFocusX
                lastPanFocusY = panStartFocusY
                lastPanPointerCount = ev.pointerCount
                scaleGestureDetector.onTouchEvent(ev)
                return true
            }
            if (gestureMode != GestureMode.PAN_ZOOM) {
                return true
            }
        }

        if (gestureMode == GestureMode.PAN_ZOOM) {
            handlePanZoomTouch(ev)
            return true
        }

        // Interactive Ruler intercept (drag/rotate ruler before canvas tools)
        if (actionMasked == MotionEvent.ACTION_DOWN && workspaceConfig.showRuler) {
            val worldPt = viewToWorld(ev.x, ev.y)
            val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true)
            if (slot != null) {
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val hitRuler = hitTestRuler(localPt.x, localPt.y)
                if (hitRuler == RulerHit.ROTATE_HANDLE) {
                    interactionSlot = slot
                    gestureMode = GestureMode.RULER_ROTATE
                    return true
                } else if (hitRuler == RulerHit.BODY) {
                    interactionSlot = slot
                    gestureMode = GestureMode.RULER_DRAG
                    rulerDragStartPage = localPt
                    rulerDragOriginCenter = PointF(rulerLocalX, rulerLocalY)
                    return true
                }
            }
        }

        if (gestureMode == GestureMode.RULER_DRAG || gestureMode == GestureMode.RULER_ROTATE) {
            handleRulerTouch(ev)
            return true
        }

        // Tapping a study tape in finger/pan mode reveals/hides it seamlessly
        if (actionMasked == MotionEvent.ACTION_DOWN && primaryToolType == MotionEvent.TOOL_TYPE_FINGER && workspaceConfig.stylusOnlyMode) {
            val now = SystemClock.uptimeMillis()
            val worldPt = viewToWorld(ev.x, ev.y)
            val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = false)
            if (slot != null) {
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val tappedTape = findVisibleUnlockedTapeAt(slot, localPt.x, localPt.y, includeLocked = true)
                if (tappedTape != null && activeTool in listOf(EditorTool.PAN, EditorTool.PEN, EditorTool.HIGHLIGHTER, EditorTool.TAPE)) {
                    val idx = slot.tapes.indexOfFirst { it.id == tappedTape.id }
                    if (idx >= 0) {
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        slot.tapes[idx] = slot.tapes[idx].copy(revealed = !slot.tapes[idx].revealed)
                        dryPageView.invalidate()
                        notifySlotMutated(slot)
                        return true
                    }
                }
            }

            // Palm guard on single-finger touch while stylus is hovering or just lifted
            val touchMajor = ev.getTouchMajor(0)
            val palmSuspicious = (now - lastStylusHoverTimeMs) in 0L..420L ||
                (now - lastStylusTouchTimeMs) in 0L..320L ||
                touchMajor > 42f * resources.displayMetrics.density
            val objectTools = activeTool in listOf(EditorTool.TEXT, EditorTool.IMAGE, EditorTool.STICKER, EditorTool.TAPE)
            if (palmSuspicious && !objectTools && activeTool != EditorTool.PAN) {
                return true
            }
        }

        // Fingers scroll/pan/zoom when stylusOnlyMode is ON (except object manipulation tools)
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
        val override = stylusHoldOverrideTool
        if (override != null && (toolType == MotionEvent.TOOL_TYPE_STYLUS || gestureMode == GestureMode.INK || gestureMode == GestureMode.ERASE)) {
            return override
        }
        val stylusBtnPressed = (ev.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0
        if (stylusBtnPressed && (toolType == MotionEvent.TOOL_TYPE_STYLUS || gestureMode == GestureMode.INK)) {
            return when (workspaceConfig.stylusButtonAction) {
                StylusButtonAction.ERASER -> EditorTool.ERASER
                StylusButtonAction.LASSO -> EditorTool.LASSO
                StylusButtonAction.HOLD_PAN -> EditorTool.PAN
                else -> activeTool
            }
        }
        return activeTool
    }

    private fun isSlotActiveLayerEditable(slot: PageSlot): Boolean {
        val layer = slot.layers.find { it.id == slot.activeLayerId } ?: return true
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

    private fun isSlotLayerEditable(slot: PageSlot, layerId: String): Boolean {
        val layer = slot.layers.find { it.id == layerId } ?: return true
        return layer.visible && !layer.locked
    }

    private fun isSlotLayerVisible(slot: PageSlot, layerId: String): Boolean {
        return slot.layers.find { it.id == layerId }?.visible ?: true
    }

    private fun handlePanZoomTouch(ev: MotionEvent) {
        if (!workspaceConfig.zoomLocked) {
            scaleGestureDetector.onTouchEvent(ev)
        }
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
                    val rawDx = fx - lastPanFocusX
                    val rawDy = fy - lastPanFocusY
                    val lockHorizontalAndSingleBookPan = workspaceConfig.zoomLocked && !isWhiteboardDoc && count < 2 &&
                        (flowMode == PageFlowMode.BOOK || docWorldWidth * zoom <= width + 8f)
                    val dx = if (workspaceConfig.zoomLocked && docWorldWidth * zoom <= width + 8f) 0f else if (lockHorizontalAndSingleBookPan && flowMode == PageFlowMode.BOOK) 0f else rawDx
                    val dy = if (flowMode == PageFlowMode.BOOK && lockHorizontalAndSingleBookPan && docWorldHeight * zoom <= height + 8f) 0f else rawDy

                    if (abs(dx) > 0.1f || abs(dy) > 0.1f) {
                        panX += dx
                        panY += dy
                        clampPan()
                        hasUserAdjustedViewport = true
                        updateMatrices()
                        updateFocusedSlotFromViewport()
                        updateLiveInkMaskPath()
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
                loadVisiblePdfPages()
            }

            MotionEvent.ACTION_UP -> {
                val elapsed = SystemClock.uptimeMillis() - panGestureStartTimeMs
                if (!panMovedBeyondTap && elapsed <= 320L && workspaceConfig.twoFingerTapUndo) {
                    if (panPeakPointers == 2) undo() else if (panPeakPointers >= 3) redo()
                }
                gestureMode = GestureMode.NONE
                lastPanPointerCount = 0
                panPeakPointers = 0
                loadVisiblePdfPages()
            }

            MotionEvent.ACTION_CANCEL -> {
                gestureMode = GestureMode.NONE
                lastPanPointerCount = 0
                panPeakPointers = 0
            }
        }
    }

    private fun updateFocusedSlotFromViewport() {
        if (flowMode != PageFlowMode.CONTINUOUS || isWhiteboardDoc || pageSlots.size <= 1) return
        val centerWorld = viewToWorld(width * 0.5f, height * 0.45f)
        val slot = findSlotAtWorld(centerWorld.x, centerWorld.y, allowClosestFallback = true) ?: return
        val idxInSlots = pageSlots.indexOf(slot)
        if (idxInSlots >= 0 && idxInSlots != focusedSlotIndex) {
            focusedSlotIndex = idxInSlots
            callbacks?.onScrolledPageChanged(slot.index)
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
                // Only start ink if pen down lands inside an actual page border (strict check for non-whiteboard)
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = isWhiteboardDoc)
                    ?: return
                if (!isSlotActiveLayerEditable(slot)) return

                val slotPos = pageSlots.indexOf(slot)
                if (slotPos >= 0 && slotPos != focusedSlotIndex) {
                    focusedSlotIndex = slotPos
                    callbacks?.onScrolledPageChanged(slot.index)
                }
                interactionSlot = slot
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)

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

                if (workspaceConfig.showRuler) {
                    val snapped = ShapeAndGestureRecognizer.snapPointToRulerEdge(
                        worldX = localPt.x,
                        worldY = localPt.y,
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
                updateLiveInkMaskPath(restrictToSlot = slot)

                if (!ev.x.isFinite() || !ev.y.isFinite()) return
                activeInProgressStrokeId?.let { staleId ->
                    runCatching { inProgressStrokesView.cancelStroke(staleId) }
                    inProgressStrokeSlots.remove(staleId)
                    activeInProgressStrokeId = null
                }

                val pointerId = ev.getPointerId(0)
                activeInkPointerId = pointerId
                activeInkToolType = when (ev.getToolType(0)) {
                    MotionEvent.TOOL_TYPE_STYLUS, MotionEvent.TOOL_TYPE_ERASER -> InputToolType.STYLUS
                    MotionEvent.TOOL_TYPE_MOUSE -> InputToolType.MOUSE
                    else -> InputToolType.TOUCH
                }
                activeInkStartTimeMs = ev.eventTime
                lastInkElapsedTimeMs = 0L
                val dpi = resources.displayMetrics.xdpi.takeIf { it.isFinite() && it >= 72f } ?: 260f
                activeInkUnitCm = (2.54f / (dpi * zoom.coerceAtLeast(0.2f))).coerceIn(0.0005f, 0.2f)

                val downInput = buildStrokeInputFromMotionSample(
                    slot = slot,
                    vx = ev.x,
                    vy = ev.y,
                    eventTimeMs = ev.eventTime,
                    rawPressure = ev.pressure,
                    rawTilt = ev.getAxisValue(MotionEvent.AXIS_TILT, 0),
                    rawOrientation = ev.orientation,
                    forceMonotonicIncrement = false
                )
                val strokeToView = Matrix(worldToViewMatrix).apply { preTranslate(slot.offsetX, slot.topY) }
                val strokeId = runCatching {
                    inProgressStrokesView.startStroke(
                        input = downInput,
                        brush = brush,
                        strokeToViewTransform = strokeToView
                    )
                }.getOrElse {
                    activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                    gestureMode = GestureMode.NONE
                    return
                }
                activeInProgressStrokeId = strokeId
                inProgressStrokeSlots[strokeId] = slot

                activeInkPointsPage.clear()
                activeInkPointsPage.add(localPt)
                holdAnchorPage = localPt
                holdShapeBrush = brush
                snappedHoldShape = null
                gestureMode = GestureMode.INK
                rescheduleHoldTimer()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.INK) return
                val strokeId = activeInProgressStrokeId ?: return
                val slot = interactionSlot ?: return
                val idx = ev.findPointerIndex(activeInkPointerId)
                if (idx < 0) return

                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                activeInkPointsPage.add(localPt)
                if (hypot(localPt.x - holdAnchorPage.x, localPt.y - holdAnchorPage.y) > 14f / zoom) {
                    holdAnchorPage = localPt
                    rescheduleHoldTimer()
                }

                val realBatch = MutableStrokeInputBatch()
                for (h in 0 until ev.historySize) {
                    val hx = ev.getHistoricalX(idx, h)
                    val hy = ev.getHistoricalY(idx, h)
                    if (!hx.isFinite() || !hy.isFinite()) continue
                    val hInput = buildStrokeInputFromMotionSample(
                        slot = slot,
                        vx = hx,
                        vy = hy,
                        eventTimeMs = ev.getHistoricalEventTime(h),
                        rawPressure = ev.getHistoricalPressure(idx, h),
                        rawTilt = ev.getHistoricalAxisValue(MotionEvent.AXIS_TILT, idx, h),
                        rawOrientation = ev.getHistoricalOrientation(idx, h),
                        forceMonotonicIncrement = true
                    )
                    runCatching { realBatch.add(hInput) }
                }
                val cx = ev.getX(idx)
                val cy = ev.getY(idx)
                if (cx.isFinite() && cy.isFinite()) {
                    val curInput = buildStrokeInputFromMotionSample(
                        slot = slot,
                        vx = cx,
                        vy = cy,
                        eventTimeMs = ev.eventTime,
                        rawPressure = ev.getPressure(idx),
                        rawTilt = ev.getAxisValue(MotionEvent.AXIS_TILT, idx),
                        rawOrientation = ev.getOrientation(idx),
                        forceMonotonicIncrement = true
                    )
                    runCatching { realBatch.add(curInput) }
                }

                motionEventPredictor.record(ev)
                val predicted = motionEventPredictor.predict()
                val predBatch = MutableStrokeInputBatch()
                if (predicted != null) {
                    try {
                        val pIdx = predicted.findPointerIndex(activeInkPointerId)
                        if (pIdx >= 0) {
                            var predElapsed = lastInkElapsedTimeMs
                            for (h in 0 until predicted.historySize) {
                                val px = predicted.getHistoricalX(pIdx, h)
                                val py = predicted.getHistoricalY(pIdx, h)
                                if (!px.isFinite() || !py.isFinite()) continue
                                predElapsed = max(predElapsed + 1L, (predicted.getHistoricalEventTime(h) - activeInkStartTimeMs).coerceAtLeast(predElapsed + 1L))
                                val ptInput = buildStrokeInputAtElapsed(
                                    slot = slot,
                                    vx = px,
                                    vy = py,
                                    elapsedMs = predElapsed,
                                    rawPressure = predicted.getHistoricalPressure(pIdx, h),
                                    rawTilt = predicted.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pIdx, h),
                                    rawOrientation = predicted.getHistoricalOrientation(pIdx, h)
                                )
                                runCatching { predBatch.add(ptInput) }
                            }
                            val px = predicted.getX(pIdx)
                            val py = predicted.getY(pIdx)
                            if (px.isFinite() && py.isFinite()) {
                                predElapsed = max(predElapsed + 1L, (predicted.eventTime - activeInkStartTimeMs).coerceAtLeast(predElapsed + 1L))
                                val ptInput = buildStrokeInputAtElapsed(
                                    slot = slot,
                                    vx = px,
                                    vy = py,
                                    elapsedMs = predElapsed,
                                    rawPressure = predicted.getPressure(pIdx),
                                    rawTilt = predicted.getAxisValue(MotionEvent.AXIS_TILT, pIdx),
                                    rawOrientation = predicted.getOrientation(pIdx)
                                )
                                runCatching { predBatch.add(ptInput) }
                            }
                        }
                    } finally {
                        predicted.recycle()
                    }
                }
                if (!realBatch.isEmpty()) {
                    val sent = runCatching {
                        if (!predBatch.isEmpty()) {
                            inProgressStrokesView.addToStroke(realBatch, strokeId, predBatch)
                        } else {
                            inProgressStrokesView.addToStroke(realBatch, strokeId)
                        }
                    }.isSuccess
                    if (!sent) {
                        val recovered = runCatching {
                            inProgressStrokesView.addToStroke(realBatch, strokeId)
                        }.isSuccess
                        if (!recovered) {
                            runCatching { inProgressStrokesView.cancelStroke(strokeId) }
                            inProgressStrokeSlots.remove(strokeId)
                            activeInProgressStrokeId = null
                            activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                            gestureMode = GestureMode.NONE
                            return
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                if (gestureMode != GestureMode.INK) return
                uiHandler.removeCallbacks(holdToSnapRunnable)
                val pointerId = ev.getPointerId(ev.actionIndex)
                val slot = interactionSlot
                if (pointerId == activeInkPointerId) {
                    val strokeId = activeInProgressStrokeId
                    if (strokeId != null && slot != null &&
                        workspaceConfig.scribbleToErase &&
                        ShapeAndGestureRecognizer.isScribbleEraseGesture(activeInkPointsPage)
                    ) {
                        inProgressStrokesView.cancelStroke(strokeId)
                        inProgressStrokeSlots.remove(strokeId)
                        eraseStrokesUnderScribble(slot, activeInkPointsPage)
                    } else if (strokeId != null && slot != null) {
                        val upIdx = ev.actionIndex
                        val upInput = buildStrokeInputFromMotionSample(
                            slot = slot,
                            vx = ev.getX(upIdx),
                            vy = ev.getY(upIdx),
                            eventTimeMs = ev.eventTime,
                            rawPressure = ev.getPressure(upIdx),
                            rawTilt = ev.getAxisValue(MotionEvent.AXIS_TILT, upIdx),
                            rawOrientation = ev.getOrientation(upIdx),
                            forceMonotonicIncrement = true
                        )
                        runCatching { inProgressStrokesView.finishStroke(upInput, strokeId) }
                            .onFailure { inProgressStrokesView.cancelStroke(strokeId) }
                    }
                    activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                    activeInProgressStrokeId = null
                    activeInkPointsPage.clear()
                    holdShapeBrush = null
                    gestureMode = GestureMode.NONE
                }
            }
        }
    }

    private fun buildStrokeInputFromMotionSample(
        slot: PageSlot,
        vx: Float,
        vy: Float,
        eventTimeMs: Long,
        rawPressure: Float,
        rawTilt: Float,
        rawOrientation: Float,
        forceMonotonicIncrement: Boolean
    ): StrokeInput {
        val rawElapsed = (eventTimeMs - activeInkStartTimeMs).coerceAtLeast(0L)
        val elapsed = if (forceMonotonicIncrement) {
            max(lastInkElapsedTimeMs + 1L, rawElapsed)
        } else {
            rawElapsed
        }
        lastInkElapsedTimeMs = elapsed
        return buildStrokeInputAtElapsed(slot, vx, vy, elapsed, rawPressure, rawTilt, rawOrientation)
    }

    private fun buildStrokeInputAtElapsed(
        slot: PageSlot,
        vx: Float,
        vy: Float,
        elapsedMs: Long,
        rawPressure: Float,
        rawTilt: Float,
        rawOrientation: Float
    ): StrokeInput {
        val pagePt = slot.toPageLocal(viewToWorld(vx, vy))
        val mappedPressure = if (activeInkToolType == InputToolType.STYLUS && activeInkStyle == PenStyle.PRESSURE_PEN) {
            BrushFactory.mapStylusPressure(rawPressure, workspaceConfig.pressureSensitivity)
        } else {
            StrokeInput.NO_PRESSURE
        }
        val safeTilt = if (activeInkToolType == InputToolType.STYLUS) {
            InkGeometryUtils.normalizeMotionTilt(rawTilt)
        } else {
            StrokeInput.NO_TILT
        }
        val safeOrient = if (activeInkToolType == InputToolType.STYLUS) {
            InkGeometryUtils.normalizeMotionOrientation(rawOrientation)
        } else {
            StrokeInput.NO_ORIENTATION
        }
        return StrokeInput.create(
            x = pagePt.x,
            y = pagePt.y,
            elapsedTimeMillis = elapsedMs,
            toolType = activeInkToolType,
            strokeUnitLengthCm = activeInkUnitCm,
            pressure = mappedPressure,
            tiltRadians = safeTilt,
            orientationRadians = safeOrient
        )
    }

    private fun rescheduleHoldTimer() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        if (workspaceConfig.drawAndHoldShapes || workspaceConfig.scribbleToErase || workspaceConfig.circleToLasso) {
            uiHandler.postDelayed(holdToSnapRunnable, 460L)
        }
    }

    private fun onDrawHoldTimerFired() {
        if (gestureMode != GestureMode.INK || activeInkPointsPage.size < 6) return
        val strokeId = activeInProgressStrokeId ?: return
        val slot = interactionSlot ?: return

        if (workspaceConfig.scribbleToErase && ShapeAndGestureRecognizer.isScribbleEraseGesture(activeInkPointsPage)) {
            runCatching { inProgressStrokesView.cancelStroke(strokeId) }
            inProgressStrokeSlots.remove(strokeId)
            eraseStrokesUnderScribble(slot, activeInkPointsPage)
            activeInkPointerId = MotionEvent.INVALID_POINTER_ID
            activeInProgressStrokeId = null
            activeInkPointsPage.clear()
            gestureMode = GestureMode.NONE
            dryPageView.invalidate()
            return
        }

        if (workspaceConfig.circleToLasso && ShapeAndGestureRecognizer.isClosedLassoLoop(activeInkPointsPage)) {
            val hitAny = slot.activeStrokes.any {
                isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.strokeInsideLasso(it.stroke, activeInkPointsPage)
            } || slot.textBoxes.any {
                !it.locked && isSlotLayerEditable(slot, it.layerId) &&
                    InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + 24f, activeInkPointsPage)
            }
            if (hitAny) {
                runCatching { inProgressStrokesView.cancelStroke(strokeId) }
                inProgressStrokeSlots.remove(strokeId)
                selectLassoFromPolygon(slot, activeInkPointsPage)
                activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                activeInProgressStrokeId = null
                activeInkPointsPage.clear()
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
                return
            }
        }

        if (workspaceConfig.drawAndHoldShapes) {
            val recognized = ShapeAndGestureRecognizer.recognizeDrawAndHoldShape(activeInkPointsPage)
            if (recognized != null) {
                runCatching { inProgressStrokesView.cancelStroke(strokeId) }
                inProgressStrokeSlots.remove(strokeId)
                activeInProgressStrokeId = null
                snappedHoldShape = clampRecognizedShapeToSlot(recognized, slot)
                gestureMode = GestureMode.HOLD_SHAPE_ADJUST
                dryPageView.invalidate()
            }
        }
    }

    private fun clampRecognizedShapeToSlot(shape: RecognizedShape, slot: PageSlot): RecognizedShape {
        if (isWhiteboardDoc) return shape
        val pad = 2f
        val maxW = (slot.width - pad).coerceAtLeast(pad)
        val maxH = (slot.height - pad).coerceAtLeast(pad)
        return shape.copy(
            startX = shape.startX.coerceIn(pad, maxW),
            startY = shape.startY.coerceIn(pad, maxH),
            endX = shape.endX.coerceIn(pad, maxW),
            endY = shape.endY.coerceIn(pad, maxH)
        )
    }

    private fun handleHoldShapeAdjustTouch(ev: MotionEvent) {
        val slot = interactionSlot ?: return
        val localPt = slot.toPageLocal(viewToWorld(ev.x, ev.y))
        val shape = snappedHoldShape ?: return
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (shape.kind == ShapeKind.LINE) {
                    val cx = if (isWhiteboardDoc) localPt.x else localPt.x.coerceIn(2f, slot.width - 2f)
                    val cy = if (isWhiteboardDoc) localPt.y else localPt.y.coerceIn(2f, slot.height - 2f)
                    snappedHoldShape = shape.copy(endX = cx, endY = cy)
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
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        slot.activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = activeInkStyle,
                                rawColorArgb = activeInkColorArgb,
                                stroke = created,
                                layerId = slot.activeLayerId
                            )
                        )
                        notifySlotMutated(slot)
                    }
                }
                snappedHoldShape = null
                holdShapeBrush = null
                activeInkPointerId = MotionEvent.INVALID_POINTER_ID
                activeInkPointsPage.clear()
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private fun eraseStrokesUnderScribble(slot: PageSlot, scribblePts: List<PointF>) {
        if (scribblePts.size < 2) return
        val bounds = ShapeAndGestureRecognizer.computeBounds(scribblePts)
        val pad = 16f
        val toRemove = slot.activeStrokes.filter { active ->
            if (!isSlotLayerEditable(slot, active.layerId)) return@filter false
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
            undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
            val ids = toRemove.map { it.id }.toSet()
            slot.activeStrokes.removeAll { it.id in ids }
            notifySlotMutated(slot)
            callbacks?.onNotice("Scribble erased ${toRemove.size} stroke(s)")
        }
    }

    private fun handleRulerInkTouch(ev: MotionEvent) {
        val slot = interactionSlot ?: return
        val localPt = slot.toPageLocal(viewToWorld(ev.x, ev.y))
        val snapped = ShapeAndGestureRecognizer.snapPointToRulerEdge(
            worldX = localPt.x,
            worldY = localPt.y,
            rulerCenterX = rulerLocalX,
            rulerCenterY = rulerLocalY,
            rulerAngleDegrees = rulerLocalAngle,
            rulerHalfLength = rulerHalfLen,
            rulerHalfThickness = rulerHalfThick,
            snapMargin = 140f
        ) ?: localPt
        val clamped = if (isWhiteboardDoc) snapped else PointF(
            snapped.x.coerceIn(2f, slot.width - 2f),
            snapped.y.coerceIn(2f, slot.height - 2f)
        )

        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                rulerLineEnd = clamped
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                rulerLineEnd = clamped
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
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        slot.activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = activeInkStyle,
                                rawColorArgb = activeInkColorArgb,
                                stroke = stroke,
                                layerId = slot.activeLayerId
                            )
                        )
                        notifySlotMutated(slot)
                    }
                }
                rulerLineBrush = null
                gestureMode = GestureMode.NONE
                dryPageView.invalidate()
            }
        }
    }

    private enum class RulerHit { NONE, BODY, ROTATE_HANDLE }

    private fun hitTestRuler(px: Float, py: Float): RulerHit {
        val rad = Math.toRadians(rulerLocalAngle.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = px - rulerLocalX
        val dy = py - rulerLocalY
        val u = dx * cosA + dy * sinA
        val v = -dx * sinA + dy * cosA
        val handleDist = hypot(u - (rulerHalfLen - 34f), v)
        if (handleDist <= 30f / zoom.coerceAtLeast(0.5f)) return RulerHit.ROTATE_HANDLE
        if (abs(u) <= rulerHalfLen && abs(v) <= rulerHalfThick) return RulerHit.BODY
        return RulerHit.NONE
    }

    private fun handleRulerTouch(ev: MotionEvent) {
        val slot = interactionSlot ?: currentSlot() ?: return
        val localPt = slot.toPageLocal(viewToWorld(ev.x, ev.y))
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (gestureMode == GestureMode.RULER_DRAG) {
                    rulerLocalX = rulerDragOriginCenter.x + (localPt.x - rulerDragStartPage.x)
                    rulerLocalY = rulerDragOriginCenter.y + (localPt.y - rulerDragStartPage.y)
                } else if (gestureMode == GestureMode.RULER_ROTATE) {
                    var deg = Math.toDegrees(atan2((localPt.y - rulerLocalY).toDouble(), (localPt.x - rulerLocalX).toDouble())).toFloat()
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
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                interactionSlot = slot
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                gestureMode = GestureMode.ERASE
                eraseUndoPushed = false
                lastErasePageX = localPt.x
                lastErasePageY = localPt.y
                currentErasePagePoint = localPt
                eraseAtSegment(slot, localPt.x, localPt.y, localPt.x, localPt.y)
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.ERASE) return
                val slot = interactionSlot ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                currentErasePagePoint = localPt
                eraseAtSegment(slot, lastErasePageX, lastErasePageY, localPt.x, localPt.y)
                lastErasePageX = localPt.x
                lastErasePageY = localPt.y
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                currentErasePagePoint = null
                gestureMode = GestureMode.NONE
                if (eraseUndoPushed) notifySlotMutated(interactionSlot)
                dryPageView.invalidate()
            }
        }
    }

    private fun eraseAtSegment(slot: PageSlot, x1: Float, y1: Float, x2: Float, y2: Float) {
        val radius = workspaceConfig.eraserRadius
        val highlighterOnly = workspaceConfig.eraserMode == EraserMode.HIGHLIGHTER_ONLY
        val toRemove = slot.activeStrokes.filter { active ->
            isSlotLayerEditable(slot, active.layerId) &&
                (!highlighterOnly || active.penStyle == PenStyle.HIGHLIGHTER) &&
                InkGeometryUtils.strokeIntersectsEraser(active.stroke, x1, y1, x2, y2, radius)
        }
        if (toRemove.isNotEmpty()) {
            if (!eraseUndoPushed) {
                undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                eraseUndoPushed = true
            }
            val ids = toRemove.map { it.id }.toSet()
            slot.activeStrokes.removeAll { it.id in ids }
        }
    }

    private fun handleLassoTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val existingSlot = findSlotById(lassoOwnerPageId)
                if (existingSlot != null && !lassoSelection.isEmpty) {
                    val existingLocal = existingSlot.toPageLocal(worldPt.x, worldPt.y)
                    val selBounds = computeLassoSelectionBoundsPage(existingSlot)
                    if (selBounds != null) {
                        val resizeHandleRadius = 38f / zoom
                        val handleDist = hypot(existingLocal.x - selBounds.right, existingLocal.y - selBounds.bottom)
                        if (handleDist <= resizeHandleRadius) {
                            interactionSlot = existingSlot
                            gestureMode = GestureMode.LASSO_RESIZE
                            lassoResizePivot = PointF(selBounds.centerX(), selBounds.centerY())
                            lassoStartDistance = hypot(existingLocal.x - lassoResizePivot.x, existingLocal.y - lassoResizePivot.y).coerceAtLeast(16f)
                            lassoLiveScale = 1f
                            return
                        }
                        val expanded = RectF(selBounds).apply { inset(-20f / zoom, -20f / zoom) }
                        if (expanded.contains(existingLocal.x, existingLocal.y)) {
                            interactionSlot = existingSlot
                            gestureMode = GestureMode.LASSO_MOVE
                            lassoDragAnchorPage = existingLocal
                            lassoLiveDx = 0f
                            lassoLiveDy = 0f
                            return
                        }
                    }
                }
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                clearLassoSelection()
                interactionSlot = slot
                lassoOwnerPageId = slot.page.id
                gestureMode = GestureMode.LASSO_DRAW
                lassoPathPage.clear()
                lassoPathPage.add(slot.toPageLocal(worldPt.x, worldPt.y))
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val slot = interactionSlot ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                when (gestureMode) {
                    GestureMode.LASSO_DRAW -> {
                        val last = lassoPathPage.lastOrNull()
                        if (last == null || hypot(localPt.x - last.x, localPt.y - last.y) >= 8f / zoom) {
                            lassoPathPage.add(localPt)
                            dryPageView.invalidate()
                        }
                    }

                    GestureMode.LASSO_MOVE -> {
                        var rawDx = localPt.x - lassoDragAnchorPage.x
                        var rawDy = localPt.y - lassoDragAnchorPage.y
                        if (workspaceConfig.snapAlignmentGuides) {
                            val baseBounds = computeLassoSelectionBoundsPage(slot, applyLiveTransform = false)
                            if (baseBounds != null) {
                                val snapped = computeSnappedDelta(
                                    slot,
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
                        val curDist = hypot(localPt.x - lassoResizePivot.x, localPt.y - lassoResizePivot.y).coerceAtLeast(10f)
                        lassoLiveScale = (curDist / lassoStartDistance).coerceIn(0.3f, 3.5f)
                        dryPageView.invalidate()
                        emitSelectionScreenBounds()
                    }

                    else -> Unit
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val slot = interactionSlot
                activeSnapGuideX = null
                activeSnapGuideY = null
                activeSnapGuidePageId = null
                when (gestureMode) {
                    GestureMode.LASSO_DRAW -> {
                        if (slot != null && lassoPathPage.size >= 3) {
                            selectLassoFromPolygon(slot, lassoPathPage)
                        }
                        lassoPathPage.clear()
                        dryPageView.invalidate()
                    }

                    GestureMode.LASSO_MOVE -> {
                        if (slot != null && (abs(lassoLiveDx) > 1f || abs(lassoLiveDy) > 1f)) {
                            commitLassoTransform(slot, dx = lassoLiveDx, dy = lassoLiveDy, scale = 1f, pivot = PointF())
                        }
                        lassoLiveDx = 0f
                        lassoLiveDy = 0f
                        emitSelectionScreenBounds()
                        dryPageView.invalidate()
                    }

                    GestureMode.LASSO_RESIZE -> {
                        if (slot != null && abs(lassoLiveScale - 1f) > 0.02f) {
                            commitLassoTransform(slot, dx = 0f, dy = 0f, scale = lassoLiveScale, pivot = lassoResizePivot)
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

    private fun selectLassoFromPolygon(slot: PageSlot, polygon: List<PointF>) {
        lassoOwnerPageId = slot.page.id
        lassoSelection = LassoSelectionState(
            strokeIds = slot.activeStrokes
                .filter { isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.strokeInsideLasso(it.stroke, polygon) }
                .map { it.id }.toSet(),
            textBoxIds = slot.textBoxes
                .filter { !it.locked && isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + 24f, polygon) }
                .map { it.id }.toSet(),
            imageIds = slot.images
                .filter { !it.locked && isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon) }
                .map { it.id }.toSet(),
            tapeIds = slot.tapes
                .filter { !it.locked && isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon) }
                .map { it.id }.toSet(),
            stickerIds = slot.stickers
                .filter { !it.locked && isSlotLayerEditable(slot, it.layerId) && InkGeometryUtils.isPointInPolygon(it.x + it.width * 0.5f, it.y + it.height * 0.5f, polygon) }
                .map { it.id }.toSet()
        )
        emitSelectionScreenBounds()
    }

    private fun commitLassoTransform(slot: PageSlot, dx: Float, dy: Float, scale: Float, pivot: PointF) {
        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
        for (i in slot.activeStrokes.indices) {
            val s = slot.activeStrokes[i]
            if (s.id in lassoSelection.strokeIds) {
                val moved = InkGeometryUtils.transformStroke(s.stroke, dx, dy, scale, pivot.x, pivot.y)
                slot.activeStrokes[i] = s.copy(stroke = moved)
            }
        }
        for (i in slot.textBoxes.indices) {
            val tb = slot.textBoxes[i]
            if (tb.id in lassoSelection.textBoxIds) {
                slot.textBoxes[i] = tb.copy(
                    x = pivot.x + (tb.x - pivot.x) * scale + dx,
                    y = pivot.y + (tb.y - pivot.y) * scale + dy,
                    width = (tb.width * scale).coerceAtLeast(120f),
                    fontSizeSp = (tb.fontSizeSp * scale).coerceIn(10f, 64f)
                )
            }
        }
        for (i in slot.images.indices) {
            val img = slot.images[i]
            if (img.id in lassoSelection.imageIds) {
                slot.images[i] = img.copy(
                    x = pivot.x + (img.x - pivot.x) * scale + dx,
                    y = pivot.y + (img.y - pivot.y) * scale + dy,
                    width = (img.width * scale).coerceAtLeast(60f),
                    height = (img.height * scale).coerceAtLeast(60f)
                )
            }
        }
        for (i in slot.tapes.indices) {
            val tp = slot.tapes[i]
            if (tp.id in lassoSelection.tapeIds) {
                slot.tapes[i] = tp.copy(
                    x = pivot.x + (tp.x - pivot.x) * scale + dx,
                    y = pivot.y + (tp.y - pivot.y) * scale + dy,
                    width = (tp.width * scale).coerceAtLeast(48f),
                    height = (tp.height * scale).coerceAtLeast(18f)
                )
            }
        }
        for (i in slot.stickers.indices) {
            val st = slot.stickers[i]
            if (st.id in lassoSelection.stickerIds) {
                slot.stickers[i] = st.copy(
                    x = pivot.x + (st.x - pivot.x) * scale + dx,
                    y = pivot.y + (st.y - pivot.y) * scale + dy,
                    width = (st.width * scale).coerceAtLeast(80f),
                    height = (st.height * scale).coerceAtLeast(48f)
                )
            }
        }
        notifySlotMutated(slot)
    }

    private fun handleShapeTouch(ev: MotionEvent) {
        val worldPt = viewToWorld(ev.x, ev.y)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = isWhiteboardDoc) ?: return
                if (!isSlotActiveLayerEditable(slot)) return
                interactionSlot = slot
                gestureMode = GestureMode.SHAPE_DRAW
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                shapeStartPage = clampPagePt(localPt, slot)
                shapeEndPage = shapeStartPage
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
                val slot = interactionSlot ?: return
                shapeEndPage = clampPagePt(slot.toPageLocal(worldPt.x, worldPt.y), slot)
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                if (gestureMode != GestureMode.SHAPE_DRAW) return
                val slot = interactionSlot ?: return
                shapeEndPage = clampPagePt(slot.toPageLocal(worldPt.x, worldPt.y), slot)
                val brush = shapePreviewBrush
                if (brush != null) {
                    val style = workspaceConfig.activePenStyle.takeIf { it != PenStyle.HIGHLIGHTER } ?: PenStyle.BALLPOINT_PEN
                    val shapeStroke = InkGeometryUtils.createShapeStroke(
                        kind = workspaceConfig.shapeKind,
                        startX = shapeStartPage.x,
                        startY = shapeStartPage.y,
                        endX = shapeEndPage.x,
                        endY = shapeEndPage.y,
                        brush = brush
                    )
                    if (shapeStroke != null) {
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        slot.activeStrokes.add(
                            ActiveStroke(
                                id = UUID.randomUUID().toString(),
                                penStyle = style,
                                rawColorArgb = workspaceConfig.activeColorArgb,
                                stroke = shapeStroke,
                                layerId = slot.activeLayerId
                            )
                        )
                        notifySlotMutated(slot)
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
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                interactionSlot = slot
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val hit = findVisibleUnlockedTapeAt(slot, localPt.x, localPt.y, includeLocked = true)
                if (hit != null) {
                    selectedOwnerPageId = slot.page.id
                    selectedTapeId = hit.id
                    callbacks?.onSelectedTapeChanged(hit)
                    gestureMode = GestureMode.TAPE_DRAG
                    itemDragStartPage = localPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                    dryPageView.invalidate()
                    return
                }
                if (!isSlotActiveLayerEditable(slot)) return
                selectedTapeId = null
                callbacks?.onSelectedTapeChanged(null)
                gestureMode = GestureMode.TAPE_DRAW
                tapeStartPage = clampPagePt(localPt, slot)
                tapeEndPage = tapeStartPage
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val slot = interactionSlot ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                if (gestureMode == GestureMode.TAPE_DRAW) {
                    tapeEndPage = clampPagePt(localPt, slot)
                    dryPageView.invalidate()
                } else if (gestureMode == GestureMode.TAPE_DRAG) {
                    val id = selectedTapeId ?: return
                    val idx = slot.tapes.indexOfFirst { it.id == id }
                    if (idx < 0 || slot.tapes[idx].locked || !isSlotLayerEditable(slot, slot.tapes[idx].layerId)) return
                    val dx = localPt.x - itemDragStartPage.x
                    val dy = localPt.y - itemDragStartPage.y
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                            itemUndoPushed = true
                        }
                        val tp = slot.tapes[idx]
                        val updated = tp.copy(
                            x = (tp.x + dx).coerceIn(0f, max(0f, slot.width - tp.width)),
                            y = (tp.y + dy).coerceIn(0f, max(0f, slot.height - tp.height))
                        )
                        slot.tapes[idx] = updated
                        callbacks?.onSelectedTapeChanged(updated)
                        itemDragStartPage = localPt
                        dryPageView.invalidate()
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val slot = interactionSlot ?: return
                if (gestureMode == GestureMode.TAPE_DRAW) {
                    val left = min(tapeStartPage.x, tapeEndPage.x)
                    val right = max(tapeStartPage.x, tapeEndPage.x)
                    val cy = (tapeStartPage.y + tapeEndPage.y) * 0.5f
                    val w = (right - left).coerceAtLeast(110f)
                    val h = max(34f, abs(tapeEndPage.y - tapeStartPage.y).coerceAtMost(90f))
                    val newTape = NoteTapeItem(
                        x = left.coerceIn(0f, max(0f, slot.width - w)),
                        y = (cy - h * 0.5f).coerceIn(0f, max(0f, slot.height - h)),
                        width = w,
                        height = h,
                        colorArgb = workspaceConfig.tapeColorArgb,
                        layerId = slot.activeLayerId
                    )
                    undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                    slot.tapes.add(newTape)
                    selectedOwnerPageId = slot.page.id
                    selectedTapeId = newTape.id
                    callbacks?.onSelectedTapeChanged(newTape)
                    notifySlotMutated(slot)
                } else if (gestureMode == GestureMode.TAPE_DRAG) {
                    val id = selectedTapeId
                    if (itemMovedDuringDrag) {
                        notifySlotMutated(slot)
                    } else if (id != null) {
                        val idx = slot.tapes.indexOfFirst { it.id == id }
                        if (idx >= 0) {
                            undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                            val toggled = slot.tapes[idx].copy(revealed = !slot.tapes[idx].revealed)
                            slot.tapes[idx] = toggled
                            callbacks?.onSelectedTapeChanged(toggled)
                            notifySlotMutated(slot)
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
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                interactionSlot = slot
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val hit = findTextBoxAt(slot, localPt.x, localPt.y)
                if (hit != null) {
                    selectedOwnerPageId = slot.page.id
                    selectedTextBoxId = hit.id
                    callbacks?.onSelectedTextBoxChanged(hit)
                    gestureMode = GestureMode.TEXT_DRAG
                    itemDragStartPage = localPt
                    itemMovedDuringDrag = false
                    itemUndoPushed = false
                } else {
                    if (!isSlotActiveLayerEditable(slot)) return
                    selectedOwnerPageId = slot.page.id
                    selectedTextBoxId = null
                    callbacks?.onSelectedTextBoxChanged(null)
                    pendingNewTextTapPage = localPt
                    gestureMode = GestureMode.TEXT_DRAG
                    itemDragStartPage = localPt
                    itemMovedDuringDrag = false
                }
                dryPageView.invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (gestureMode != GestureMode.TEXT_DRAG) return
                val slot = interactionSlot ?: return
                val id = selectedTextBoxId ?: return
                val idx = slot.textBoxes.indexOfFirst { it.id == id }
                if (idx < 0 || slot.textBoxes[idx].locked || !isSlotLayerEditable(slot, slot.textBoxes[idx].layerId)) return

                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                var dx = localPt.x - itemDragStartPage.x
                var dy = localPt.y - itemDragStartPage.y
                if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                if (itemMovedDuringDrag) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        itemUndoPushed = true
                    }
                    val tb = slot.textBoxes[idx]
                    val estH = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                    if (workspaceConfig.snapAlignmentGuides) {
                        val snap = computeSnappedDelta(slot, RectF(tb.x + dx, tb.y + dy, tb.x + dx + tb.width, tb.y + dy + estH), setOf(tb.id))
                        dx += snap.first
                        dy += snap.second
                    }
                    val updated = tb.copy(
                        x = (tb.x + dx).coerceIn(0f, max(0f, slot.width - 80f)),
                        y = (tb.y + dy).coerceIn(0f, max(0f, slot.height - 40f))
                    )
                    slot.textBoxes[idx] = updated
                    callbacks?.onSelectedTextBoxChanged(updated)
                    itemDragStartPage = localPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val slot = interactionSlot ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                activeSnapGuideX = null
                activeSnapGuideY = null
                activeSnapGuidePageId = null
                val id = selectedTextBoxId
                if (id != null) {
                    if (itemMovedDuringDrag) {
                        notifySlotMutated(slot)
                    } else {
                        val tb = slot.textBoxes.find { it.id == id }
                        if (tb != null && isSlotLayerEditable(slot, tb.layerId)) {
                            callbacks?.onRequestEditTextBox(tb, false)
                        }
                    }
                } else if (hypot(localPt.x - pendingNewTextTapPage.x, localPt.y - pendingNewTextTapPage.y) < 18f / zoom) {
                    val newTb = NoteTextBox(
                        x = localPt.x.coerceIn(24f, max(24f, slot.width - 360f)),
                        y = localPt.y.coerceIn(24f, max(24f, slot.height - 120f)),
                        width = 460f,
                        text = "",
                        colorArgb = if (slot.page.paperColor.isDark) 0xFFF8FAFC else workspaceConfig.activeColorArgb,
                        fontSizeSp = 18f,
                        layerId = slot.activeLayerId
                    )
                    selectedOwnerPageId = slot.page.id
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
                val existingSlot = findSlotById(selectedOwnerPageId)
                val cur = existingSlot?.stickers?.find { it.id == selectedStickerId }
                if (existingSlot != null && cur != null && !cur.locked && isSlotLayerEditable(existingSlot, cur.layerId)) {
                    val localExisting = existingSlot.toPageLocal(worldPt.x, worldPt.y)
                    val handleDist = hypot(localExisting.x - (cur.x + cur.width), localExisting.y - (cur.y + cur.height))
                    if (handleDist <= 36f / zoom) {
                        interactionSlot = existingSlot
                        gestureMode = GestureMode.STICKER_RESIZE
                        itemDragStartPage = localExisting
                        itemUndoPushed = false
                        itemMovedDuringDrag = false
                        return
                    }
                }
                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val hit = slot.stickers.lastOrNull { st ->
                    isSlotLayerVisible(slot, st.layerId) && localPt.x in st.x..(st.x + st.width) && localPt.y in st.y..(st.y + st.height)
                }
                if (hit != null) {
                    interactionSlot = slot
                    selectedOwnerPageId = slot.page.id
                    selectedStickerId = hit.id
                    callbacks?.onSelectedStickerChanged(hit)
                    gestureMode = GestureMode.STICKER_DRAG
                    itemDragStartPage = localPt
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
                val slot = interactionSlot ?: return
                val id = selectedStickerId ?: return
                val idx = slot.stickers.indexOfFirst { it.id == id }
                if (idx < 0 || slot.stickers[idx].locked || !isSlotLayerEditable(slot, slot.stickers[idx].layerId)) return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val st = slot.stickers[idx]
                var dx = localPt.x - itemDragStartPage.x
                var dy = localPt.y - itemDragStartPage.y

                if (gestureMode == GestureMode.STICKER_DRAG) {
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                            itemUndoPushed = true
                        }
                        if (workspaceConfig.snapAlignmentGuides) {
                            val snap = computeSnappedDelta(slot, RectF(st.x + dx, st.y + dy, st.x + dx + st.width, st.y + dy + st.height), setOf(st.id))
                            dx += snap.first
                            dy += snap.second
                        }
                        val updated = st.copy(
                            x = (st.x + dx).coerceIn(0f, max(0f, slot.width - st.width)),
                            y = (st.y + dy).coerceIn(0f, max(0f, slot.height - st.height))
                        )
                        slot.stickers[idx] = updated
                        callbacks?.onSelectedStickerChanged(updated)
                        itemDragStartPage = localPt
                        dryPageView.invalidate()
                    }
                } else if (gestureMode == GestureMode.STICKER_RESIZE) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        itemUndoPushed = true
                    }
                    val updated = st.copy(
                        width = (st.width + dx).coerceIn(90f, min(900f, slot.width - st.x)),
                        height = (st.height + dy).coerceIn(56f, min(700f, slot.height - st.y))
                    )
                    slot.stickers[idx] = updated
                    callbacks?.onSelectedStickerChanged(updated)
                    itemMovedDuringDrag = true
                    itemDragStartPage = localPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val slot = interactionSlot
                activeSnapGuideX = null
                activeSnapGuideY = null
                activeSnapGuidePageId = null
                val id = selectedStickerId
                if (gestureMode == GestureMode.STICKER_DRAG && !itemMovedDuringDrag && id != null && slot != null) {
                    val st = slot.stickers.find { it.id == id }
                    if (st != null && !st.locked && isSlotLayerEditable(slot, st.layerId)) {
                        callbacks?.onRequestEditSticker(st)
                    }
                } else if (itemMovedDuringDrag) {
                    notifySlotMutated(slot)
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
                val existingSlot = findSlotById(selectedOwnerPageId)
                val currentSel = existingSlot?.images?.find { it.id == selectedImageId }
                if (existingSlot != null && currentSel != null && !currentSel.locked && isSlotLayerEditable(existingSlot, currentSel.layerId)) {
                    val localExisting = existingSlot.toPageLocal(worldPt.x, worldPt.y)
                    val distHandle = hypot(localExisting.x - (currentSel.x + currentSel.width), localExisting.y - (currentSel.y + currentSel.height))
                    if (distHandle <= 36f / zoom) {
                        interactionSlot = existingSlot
                        gestureMode = GestureMode.IMAGE_RESIZE
                        itemDragStartPage = localExisting
                        itemUndoPushed = false
                        itemMovedDuringDrag = false
                        return
                    }
                }

                val slot = findSlotAtWorld(worldPt.x, worldPt.y, allowClosestFallback = true) ?: return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val hit = slot.images.lastOrNull { img ->
                    isSlotLayerVisible(slot, img.layerId) && localPt.x in img.x..(img.x + img.width) && localPt.y in img.y..(img.y + img.height)
                }
                if (hit != null) {
                    interactionSlot = slot
                    selectedOwnerPageId = slot.page.id
                    selectedImageId = hit.id
                    callbacks?.onSelectedImageChanged(hit)
                    gestureMode = GestureMode.IMAGE_DRAG
                    itemDragStartPage = localPt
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
                val slot = interactionSlot ?: return
                val id = selectedImageId ?: return
                val idx = slot.images.indexOfFirst { it.id == id }
                if (idx < 0 || slot.images[idx].locked || !isSlotLayerEditable(slot, slot.images[idx].layerId)) return
                val localPt = slot.toPageLocal(worldPt.x, worldPt.y)
                val img = slot.images[idx]
                var dx = localPt.x - itemDragStartPage.x
                var dy = localPt.y - itemDragStartPage.y

                if (gestureMode == GestureMode.IMAGE_DRAG) {
                    if (!itemMovedDuringDrag && hypot(dx, dy) > 8f / zoom) itemMovedDuringDrag = true
                    if (itemMovedDuringDrag) {
                        if (!itemUndoPushed) {
                            undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                            itemUndoPushed = true
                        }
                        if (workspaceConfig.snapAlignmentGuides) {
                            val snap = computeSnappedDelta(slot, RectF(img.x + dx, img.y + dy, img.x + dx + img.width, img.y + dy + img.height), setOf(img.id))
                            dx += snap.first
                            dy += snap.second
                        }
                        val updated = img.copy(
                            x = (img.x + dx).coerceIn(0f, max(0f, slot.width - img.width)),
                            y = (img.y + dy).coerceIn(0f, max(0f, slot.height - img.height))
                        )
                        slot.images[idx] = updated
                        callbacks?.onSelectedImageChanged(updated)
                        itemDragStartPage = localPt
                        dryPageView.invalidate()
                    }
                } else if (gestureMode == GestureMode.IMAGE_RESIZE) {
                    if (!itemUndoPushed) {
                        undoManager.recordBeforeMutation(TaggedPageSnapshot(slot.page.id, captureSlotSnapshot(slot)))
                        itemUndoPushed = true
                    }
                    val ratio = if (img.width > 0f) img.height / img.width else 1f
                    val newW = (img.width + dx).coerceIn(80f, slot.width - img.x)
                    val newH = (newW * ratio).coerceIn(80f, slot.height - img.y)
                    val updated = img.copy(width = newW, height = newH)
                    slot.images[idx] = updated
                    callbacks?.onSelectedImageChanged(updated)
                    itemMovedDuringDrag = true
                    itemDragStartPage = localPt
                    dryPageView.invalidate()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                activeSnapGuideX = null
                activeSnapGuideY = null
                activeSnapGuidePageId = null
                if (itemMovedDuringDrag) notifySlotMutated(interactionSlot)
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

    private fun clampPagePt(pt: PointF, slot: PageSlot): PointF {
        if (isWhiteboardDoc) return pt
        return PointF(
            pt.x.coerceIn(2f, max(2f, slot.width - 2f)),
            pt.y.coerceIn(2f, max(2f, slot.height - 2f))
        )
    }

    private fun computeSnappedDelta(slot: PageSlot, movingRect: RectF, excludeIds: Set<String>): Pair<Float, Float> {
        val snapThreshold = 14f / zoom
        var snapDx = 0f
        var snapDy = 0f
        var guideX: Float? = null
        var guideY: Float? = null

        val targetXs = mutableListOf(slot.width * 0.5f)
        val targetYs = mutableListOf(slot.height * 0.5f)

        slot.textBoxes.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y)
            }
        }
        slot.images.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y); targetYs.add(it.y + it.height * 0.5f); targetYs.add(it.y + it.height)
            }
        }
        slot.stickers.forEach {
            if (it.id !in excludeIds) {
                targetXs.add(it.x); targetXs.add(it.x + it.width * 0.5f); targetXs.add(it.x + it.width)
                targetYs.add(it.y); targetYs.add(it.y + it.height * 0.5f); targetYs.add(it.y + it.height)
            }
        }

        val cx = movingRect.centerX()
        var bestDistX = snapThreshold
        for (tx in targetXs) {
            val dCenter = tx - cx
            if (abs(dCenter) < bestDistX) { bestDistX = abs(dCenter); snapDx = dCenter; guideX = tx }
            val dLeft = tx - movingRect.left
            if (abs(dLeft) < bestDistX) { bestDistX = abs(dLeft); snapDx = dLeft; guideX = tx }
        }

        val cy = movingRect.centerY()
        var bestDistY = snapThreshold
        for (ty in targetYs) {
            val dCenter = ty - cy
            if (abs(dCenter) < bestDistY) { bestDistY = abs(dCenter); snapDy = dCenter; guideY = ty }
            val dTop = ty - movingRect.top
            if (abs(dTop) < bestDistY) { bestDistY = abs(dTop); snapDy = dTop; guideY = ty }
        }

        activeSnapGuideX = guideX
        activeSnapGuideY = guideY
        activeSnapGuidePageId = slot.page.id
        return Pair(snapDx, snapDy)
    }

    private fun cancelActiveInteractions() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        activeInProgressStrokeId?.let { id ->
            runCatching { inProgressStrokesView.cancelStroke(id) }
            inProgressStrokeSlots.remove(id)
        }
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        activeInkPointsPage.clear()
        snappedHoldShape = null
        holdShapeBrush = null
        rulerLineBrush = null
        shapePreviewBrush = null
        lassoPathPage.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        activeSnapGuidePageId = null
        currentErasePagePoint = null
        gestureMode = GestureMode.NONE
        dryPageView.invalidate()
    }

    private fun resetGestureState() {
        uiHandler.removeCallbacks(holdToSnapRunnable)
        activeInkPointerId = MotionEvent.INVALID_POINTER_ID
        activeInProgressStrokeId = null
        activeInkPointsPage.clear()
        snappedHoldShape = null
        holdShapeBrush = null
        rulerLineBrush = null
        shapePreviewBrush = null
        lassoPathPage.clear()
        lassoLiveDx = 0f
        lassoLiveDy = 0f
        lassoLiveScale = 1f
        activeSnapGuideX = null
        activeSnapGuideY = null
        activeSnapGuidePageId = null
        currentErasePagePoint = null
        hoverWorldPoint = null
        gestureMode = GestureMode.NONE
    }

    private fun emitTelemetryThrottled(ev: MotionEvent, ptrIdx: Int) {
        val now = SystemClock.uptimeMillis()
        if (now - lastTelemetryDispatchMs < 35L) return
        lastTelemetryDispatchMs = now
        val safeIdx = ptrIdx.coerceIn(0, ev.pointerCount - 1)
        val pressure = ev.getPressure(safeIdx).coerceIn(0f, 1f)
        val tiltRad = ev.getAxisValue(MotionEvent.AXIS_TILT, safeIdx)
        val tiltDeg = Math.toDegrees(tiltRad.toDouble()).toFloat()
        callbacks?.onStylusTelemetry(pressure, tiltDeg)
    }

    private fun findTextBoxAt(slot: PageSlot, px: Float, py: Float): NoteTextBox? {
        return slot.textBoxes.lastOrNull { tb ->
            if (!isSlotLayerVisible(slot, tb.layerId)) return@lastOrNull false
            val estHeight = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.8f)
            px in tb.x..(tb.x + tb.width) && py in tb.y..(tb.y + estHeight)
        }
    }

    private fun findVisibleUnlockedTapeAt(slot: PageSlot, px: Float, py: Float, includeLocked: Boolean): NoteTapeItem? {
        return slot.tapes.lastOrNull { tp ->
            isSlotLayerVisible(slot, tp.layerId) && (includeLocked || !tp.locked) &&
                px in tp.x..(tp.x + tp.width) && py in tp.y..(tp.y + tp.height)
        }
    }

    private fun computeLassoSelectionBoundsPage(slot: PageSlot, applyLiveTransform: Boolean = true): RectF? {
        if (lassoSelection.isEmpty || lassoOwnerPageId != slot.page.id) return null
        val rect = RectF(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)
        var any = false
        for (s in slot.activeStrokes) {
            if (s.id in lassoSelection.strokeIds) {
                val b = s.stroke.shape.computeBoundingBox() ?: continue
                rect.left = min(rect.left, b.xMin); rect.top = min(rect.top, b.yMin)
                rect.right = max(rect.right, b.xMax); rect.bottom = max(rect.bottom, b.yMax)
                any = true
            }
        }
        for (tb in slot.textBoxes) {
            if (tb.id in lassoSelection.textBoxIds) {
                val h = max(72f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                rect.left = min(rect.left, tb.x); rect.top = min(rect.top, tb.y)
                rect.right = max(rect.right, tb.x + tb.width); rect.bottom = max(rect.bottom, tb.y + h)
                any = true
            }
        }
        for (img in slot.images) {
            if (img.id in lassoSelection.imageIds) {
                rect.left = min(rect.left, img.x); rect.top = min(rect.top, img.y)
                rect.right = max(rect.right, img.x + img.width); rect.bottom = max(rect.bottom, img.y + img.height)
                any = true
            }
        }
        for (tp in slot.tapes) {
            if (tp.id in lassoSelection.tapeIds) {
                rect.left = min(rect.left, tp.x); rect.top = min(rect.top, tp.y)
                rect.right = max(rect.right, tp.x + tp.width); rect.bottom = max(rect.bottom, tp.y + tp.height)
                any = true
            }
        }
        for (st in slot.stickers) {
            if (st.id in lassoSelection.stickerIds) {
                rect.left = min(rect.left, st.x); rect.top = min(rect.top, st.y)
                rect.right = max(rect.right, st.x + st.width); rect.bottom = max(rect.bottom, st.y + st.height)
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
        val slot = currentSlot() ?: return null
        val rect = RectF(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY)
        var any = false
        for (s in slot.activeStrokes) {
            val b = s.stroke.shape.computeBoundingBox() ?: continue
            rect.left = min(rect.left, b.xMin); rect.top = min(rect.top, b.yMin)
            rect.right = max(rect.right, b.xMax); rect.bottom = max(rect.bottom, b.yMax)
            any = true
        }
        for (tb in slot.textBoxes) {
            rect.left = min(rect.left, tb.x); rect.top = min(rect.top, tb.y)
            rect.right = max(rect.right, tb.x + tb.width); rect.bottom = max(rect.bottom, tb.y + 120f)
            any = true
        }
        for (img in slot.images) {
            rect.left = min(rect.left, img.x); rect.top = min(rect.top, img.y)
            rect.right = max(rect.right, img.x + img.width); rect.bottom = max(rect.bottom, img.y + img.height)
            any = true
        }
        for (st in slot.stickers) {
            rect.left = min(rect.left, st.x); rect.top = min(rect.top, st.y)
            rect.right = max(rect.right, st.x + st.width); rect.bottom = max(rect.bottom, st.y + st.height)
            any = true
        }
        return if (any) rect else null
    }

    private fun emitSelectionScreenBounds() {
        val slot = findSlotById(lassoOwnerPageId)
        val pageBounds = slot?.let { computeLassoSelectionBoundsPage(it) }
        if (slot == null || pageBounds == null) {
            callbacks?.onSelectionChanged(lassoSelection, null)
            return
        }
        val screenBounds = RectF(pageBounds).apply { offset(slot.offsetX, slot.topY) }
        worldToViewMatrix.mapRect(screenBounds)
        callbacks?.onSelectionChanged(lassoSelection, screenBounds)
    }

    private fun emitMinimapState() {
        val slot = currentSlot()
        if (!isWhiteboardDoc || slot == null || width <= 0 || height <= 0) {
            callbacks?.onMinimapUpdated(null)
            return
        }
        val topLeft = viewToWorld(0f, 0f)
        val bottomRight = viewToWorld(width.toFloat(), height.toFloat())
        val cw = slot.width
        val ch = slot.height
        val vpNorm = RectF(
            (topLeft.x / cw).coerceIn(0f, 1f),
            (topLeft.y / ch).coerceIn(0f, 1f),
            (bottomRight.x / cw).coerceIn(0f, 1f),
            (bottomRight.y / ch).coerceIn(0f, 1f)
        )
        val dots = mutableListOf<PointF>()
        slot.activeStrokes.takeLast(120).forEach { s ->
            s.stroke.shape.computeBoundingBox()?.let { b ->
                dots.add(PointF(((b.xMin + b.xMax) * 0.5f / cw).coerceIn(0f, 1f), ((b.yMin + b.yMax) * 0.5f / ch).coerceIn(0f, 1f)))
            }
        }
        slot.stickers.forEach {
            dots.add(PointF(((it.x + it.width * 0.5f) / cw).coerceIn(0f, 1f), ((it.y + it.height * 0.5f) / ch).coerceIn(0f, 1f)))
        }
        slot.images.forEach {
            dots.add(PointF(((it.x + it.width * 0.5f) / cw).coerceIn(0f, 1f), ((it.y + it.height * 0.5f) / ch).coerceIn(0f, 1f)))
        }
        callbacks?.onMinimapUpdated(WhiteboardMinimapState(cw, ch, vpNorm, dots))
    }

    private fun applyZoomAround(newZoom: Float, focusX: Float, focusY: Float) {
        val minZoom = if (isWhiteboardDoc) 0.2f else 0.35f
        val clamped = newZoom.coerceIn(minZoom, 5.0f)
        val factor = clamped / zoom
        panX = focusX - (focusX - panX) * factor
        panY = focusY - (focusY - panY) * factor
        zoom = clamped
        clampPan()
        hasUserAdjustedViewport = true
        updateMatrices()
        updateFocusedSlotFromViewport()
        updateLiveInkMaskPath()
        dryPageView.invalidate()
        callbacks?.onZoomChanged(zoom)
        emitSelectionScreenBounds()
        emitMinimapState()
        loadVisiblePdfPages()
    }

    private fun clampPan() {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        val scaledW = docWorldWidth * zoom
        val scaledH = docWorldHeight * zoom
        if (scaledW <= vw && !isWhiteboardDoc) {
            panX = (vw - scaledW) * 0.5f
        } else {
            val marginX = 140f
            panX = panX.coerceIn(-scaledW + marginX, vw - marginX)
        }
        val marginY = if (flowMode == PageFlowMode.CONTINUOUS && !isWhiteboardDoc) vh * 0.35f else 140f
        panY = panY.coerceIn(-scaledH + marginY, vh - marginY)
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

    private fun captureSlotSnapshot(slot: PageSlot): PageSnapshot = PageSnapshot(
        layers = slot.layers.toList(),
        strokes = slot.activeStrokes.toList(),
        textBoxes = slot.textBoxes.toList(),
        images = slot.images.toList(),
        tapes = slot.tapes.toList(),
        stickers = slot.stickers.toList()
    )

    private fun applyTaggedSnapshot(tagged: TaggedPageSnapshot) {
        val slot = findSlotById(tagged.pageId) ?: return
        val snapshot = tagged.snapshot
        slot.layers.clear()
        slot.layers.addAll(snapshot.layers.ifEmpty { listOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1")) })
        if (slot.layers.none { it.id == slot.activeLayerId }) slot.activeLayerId = slot.layers.first().id
        slot.activeStrokes.clear(); slot.activeStrokes.addAll(snapshot.strokes)
        slot.textBoxes.clear(); slot.textBoxes.addAll(snapshot.textBoxes)
        slot.images.clear(); slot.images.addAll(snapshot.images)
        slot.tapes.clear(); slot.tapes.addAll(snapshot.tapes)
        slot.stickers.clear(); slot.stickers.addAll(snapshot.stickers)
        clearLassoSelection()
        preloadImageAssets()
        dryPageView.invalidate()
        notifySlotMutated(slot)
        callbacks?.onScrolledPageChanged(slot.index)
    }

    private fun notifySlotMutated(slot: PageSlot?) {
        if (slot == null) return
        emitMinimapState()
        callbacks?.onUndoRedoChanged(undoManager.canUndo, undoManager.canRedo)
        callbacks?.onPageContentMutated(
            slot.page.id,
            slot.layers.toList(),
            slot.activeStrokes.toList(),
            slot.textBoxes.toList(),
            slot.images.toList(),
            slot.tapes.toList(),
            slot.stickers.toList()
        )
    }

    private fun preloadImageAssets() {
        val nbId = currentNotebookId
        if (nbId.isEmpty()) return
        val needed = pageSlots.flatMap { it.images }.map { it.fileName }.toSet()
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

    private fun loadVisiblePdfPages() {
        val nbId = currentNotebookId
        if (nbId.isEmpty() || pageSlots.isEmpty()) return
        val topVis = if (height > 0) viewToWorld(0f, 0f).y - 600f else -Float.MAX_VALUE
        val botVis = if (height > 0) viewToWorld(0f, height.toFloat()).y + 600f else Float.MAX_VALUE

        for (slot in pageSlots) {
            val pdfFileName = slot.page.pdfFileName ?: continue
            val pdfPageIdx = slot.page.pdfPageIndex ?: continue
            if (slot.bottomY < topVis || slot.topY > botVis) continue

            val desiredWidthBucket = when {
                zoom > 2.2f -> (slot.width * 2.5f).roundToInt()
                zoom > 1.3f -> (slot.width * 1.75f).roundToInt()
                else -> (slot.width * 1.25f).roundToInt()
            }.coerceIn(900, 3200)

            if (slot.pdfBitmap != null && slot.pdfWidthBucket == desiredWidthBucket) continue

            pdfLoadJobs[slot.page.id]?.cancel()
            pdfLoadJobs[slot.page.id] = viewScope.launch {
                val file = repository.assetFile(nbId, pdfFileName)
                val targetH = (desiredWidthBucket * (slot.height / slot.width)).roundToInt()
                val bmp = PdfDocumentController.renderPdfPageBitmap(file, pdfPageIdx, desiredWidthBucket, targetH)
                if (bmp != null) {
                    slot.pdfBitmap = bmp
                    slot.pdfWidthBucket = desiredWidthBucket
                    dryPageView.invalidate()
                }
            }
        }
    }

    private fun recycleBitmaps() {
        imageBitmapCache.values.forEach { if (!it.isRecycled) it.recycle() }
        imageBitmapCache.clear()
        pageSlots.forEach {
            it.pdfBitmap = null
            it.pdfWidthBucket = 0
        }
    }

    private inner class DryPageView(context: Context) : View(context) {
        private val viewStrokeRenderer = ViewStrokeRenderer(canvasStrokeRenderer, this)
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x26111111 }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x80181818.toInt(); strokeWidth = 1.5f }
        private val pageBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF57534E.toInt(); textSize = 22f }

        fun applyThemePreset(isDark: Boolean) {
            shadowPaint.color = if (isDark) 0x66000000 else 0x26111111
            borderPaint.color = if (isDark) 0x66F24E1E else 0x80181818.toInt()
            pageBadgePaint.color = if (isDark) 0xFFA8A29E.toInt() else 0xFF57534E.toInt()
            invalidate()
        }
        private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val lassoStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = 0xFF0284C7.toInt(); strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        private val lassoFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x160284C7 }
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFF0284C7.toInt() }
        private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt(); strokeWidth = 2.5f }
        private val shapePreviewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val snapGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = 0xFF06B6D4.toInt(); strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f }
        private val rulerBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xDDF8FAFC.toInt() }
        private val rulerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF64748B.toInt(); strokeWidth = 2.2f }
        private val rulerTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF334155.toInt(); strokeWidth = 1.6f }
        private val rulerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt(); textSize = 22f; textAlign = Paint.Align.CENTER }
        private val laserOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

        private val scratchImageSrcRect = Rect()
        private val scratchImageDstRect = RectF()
        private val scratchLassoBoxRect = RectF()
        private val scratchLassoPath = Path()
        private val scratchRulerRect = RectF()
        private val scratchTapeRect = RectF()
        private val scratchStickerRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val visTop = if (height > 0) viewToWorld(0f, 0f).y - 60f else -Float.MAX_VALUE
            val visBot = if (height > 0) viewToWorld(0f, height.toFloat()).y + 60f else Float.MAX_VALUE

            viewStrokeRenderer.drawWithStrokes(canvas) { scope ->
                canvas.concat(worldToViewMatrix)

                for (slot in pageSlots) {
                    if (slot.bottomY < visTop || slot.topY > visBot) continue

                    canvas.save()
                    canvas.translate(slot.offsetX, slot.topY)

                    if (!isWhiteboardDoc) {
                        val shadowOffset = 8f / zoom
                        canvas.drawRect(shadowOffset, shadowOffset, slot.width + shadowOffset, slot.height + shadowOffset, shadowPaint)
                    }

                    PaperTemplateRenderer.drawPageBackground(
                        canvas = canvas,
                        width = slot.width,
                        height = slot.height,
                        paperColor = slot.page.paperColor,
                        template = slot.page.template,
                        pdfPageBitmap = slot.pdfBitmap
                    )
                    canvas.drawRect(0f, 0f, slot.width, slot.height, borderPaint)

                    // Strict page-border clipping: guarantees zero ink, sticker, shape, or tape bleed outside page edges
                    val clipSave = if (!isWhiteboardDoc) {
                        canvas.save().also { canvas.clipRect(0f, 0f, slot.width, slot.height) }
                    } else -1

                    val visibleIds = slot.layers.filter { it.visible }.map { it.id }.toSet()
                    val knownIds = slot.layers.map { it.id }.toSet()
                    val isLassoSlot = lassoOwnerPageId == slot.page.id
                    val isInteractSlot = interactionSlot?.page?.id == slot.page.id

                    // Images
                    for (img in slot.images) {
                        if (img.layerId !in visibleIds && img.layerId in knownIds) continue
                        val bmp = imageBitmapCache[img.fileName]
                        if (bmp != null && !bmp.isRecycled) {
                            val isLassoed = isLassoSlot && img.id in lassoSelection.imageIds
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
                            if (selectedOwnerPageId == slot.page.id && img.id == selectedImageId) {
                                lassoStrokePaint.strokeWidth = 3f / zoom
                                canvas.drawRect(scratchImageDstRect, lassoStrokePaint)
                                if (!img.locked) drawCornerHandle(canvas, scratchImageDstRect.right, scratchImageDstRect.bottom)
                            }
                            canvas.restore()
                        }
                    }

                    // Dry Jetpack Ink strokes
                    for (active in slot.activeStrokes) {
                        if (active.layerId !in visibleIds && active.layerId in knownIds) continue
                        val isLassoed = isLassoSlot && active.id in lassoSelection.strokeIds
                        if (isLassoed && (lassoLiveDx != 0f || lassoLiveDy != 0f || lassoLiveScale != 1f)) {
                            canvas.save()
                            applyLiveLassoCanvasTransform(canvas)
                            scope.drawStroke(active.stroke)
                            canvas.restore()
                        } else {
                            scope.drawStroke(active.stroke)
                        }
                    }

                    // Subject Stickers & Sticky Notes
                    for (st in slot.stickers) {
                        if (st.layerId !in visibleIds && st.layerId in knownIds) continue
                        val isLassoed = isLassoSlot && st.id in lassoSelection.stickerIds
                        canvas.save()
                        if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                        StickerRenderer.drawSticker(canvas, st)
                        if (selectedOwnerPageId == slot.page.id && st.id == selectedStickerId) {
                            scratchStickerRect.set(st.x, st.y, st.x + st.width, st.y + st.height)
                            lassoStrokePaint.strokeWidth = 3f / zoom
                            canvas.drawRect(scratchStickerRect, lassoStrokePaint)
                            if (!st.locked) drawCornerHandle(canvas, scratchStickerRect.right, scratchStickerRect.bottom)
                        }
                        canvas.restore()
                    }

                    // Text Boxes
                    for (tb in slot.textBoxes) {
                        if (tb.layerId !in visibleIds && tb.layerId in knownIds) continue
                        val isLassoed = isLassoSlot && tb.id in lassoSelection.textBoxIds
                        canvas.save()
                        if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                        PdfDocumentController.drawTextBox(canvas, tb)
                        if (selectedOwnerPageId == slot.page.id && tb.id == selectedTextBoxId) {
                            val estH = max(68f, (tb.text.lines().size + 1) * tb.fontSizeSp * 2.6f)
                            lassoStrokePaint.strokeWidth = 2.5f / zoom
                            canvas.drawRect(tb.x - 6f, tb.y - 6f, tb.x + tb.width + 6f, tb.y + estH, lassoStrokePaint)
                        }
                        canvas.restore()
                    }

                    // Study Tapes
                    for (tp in slot.tapes) {
                        if (tp.layerId !in visibleIds && tp.layerId in knownIds) continue
                        val isLassoed = isLassoSlot && tp.id in lassoSelection.tapeIds
                        canvas.save()
                        if (isLassoed) applyLiveLassoCanvasTransform(canvas)
                        PdfDocumentController.drawTape(canvas, tp, zoom)
                        if (selectedOwnerPageId == slot.page.id && tp.id == selectedTapeId) {
                            scratchTapeRect.set(tp.x, tp.y, tp.x + tp.width, tp.y + tp.height)
                            lassoStrokePaint.strokeWidth = 2.5f / zoom
                            canvas.drawRect(scratchTapeRect, lassoStrokePaint)
                        }
                        canvas.restore()
                    }

                    // Live previews scoped to active interaction slot
                    if (isInteractSlot) {
                        if (gestureMode == GestureMode.TAPE_DRAW) {
                            val left = min(tapeStartPage.x, tapeEndPage.x)
                            val right = max(tapeStartPage.x, tapeEndPage.x)
                            val cy = (tapeStartPage.y + tapeEndPage.y) * 0.5f
                            val h = max(34f, abs(tapeEndPage.y - tapeStartPage.y).coerceAtMost(90f))
                            scratchTapeRect.set(left, cy - h * 0.5f, max(left + 40f, right), cy + h * 0.5f)
                            shapePreviewPaint.color = workspaceConfig.tapeColorArgb.toInt()
                            shapePreviewPaint.strokeWidth = h
                            canvas.drawLine(scratchTapeRect.left, cy, scratchTapeRect.right, cy, shapePreviewPaint)
                        }
                        if (gestureMode == GestureMode.SHAPE_DRAW && shapePreviewBrush != null) {
                            drawShapePreview(canvas, workspaceConfig.shapeKind, shapeStartPage.x, shapeStartPage.y, shapeEndPage.x, shapeEndPage.y, shapePreviewBrush!!)
                        }
                        if (gestureMode == GestureMode.HOLD_SHAPE_ADJUST && snappedHoldShape != null && holdShapeBrush != null) {
                            val s = snappedHoldShape!!
                            drawShapePreview(canvas, s.kind, s.startX, s.startY, s.endX, s.endY, holdShapeBrush!!)
                        }
                        if (gestureMode == GestureMode.RULER_INK && rulerLineBrush != null) {
                            shapePreviewPaint.color = rulerLineBrush!!.colorIntArgb
                            shapePreviewPaint.strokeWidth = rulerLineBrush!!.size
                            canvas.drawLine(rulerLineStart.x, rulerLineStart.y, rulerLineEnd.x, rulerLineEnd.y, shapePreviewPaint)
                        }
                        currentErasePagePoint?.let { pt ->
                            cursorPaint.color = 0xFFDC2626.toInt()
                            cursorPaint.strokeWidth = 2.5f / zoom
                            canvas.drawCircle(pt.x, pt.y, workspaceConfig.eraserRadius, cursorPaint)
                        }
                    }

                    if (activeSnapGuidePageId == slot.page.id) {
                        activeSnapGuideX?.let { gx ->
                            snapGuidePaint.strokeWidth = 2f / zoom
                            canvas.drawLine(gx, 0f, gx, slot.height, snapGuidePaint)
                        }
                        activeSnapGuideY?.let { gy ->
                            snapGuidePaint.strokeWidth = 2f / zoom
                            canvas.drawLine(0f, gy, slot.width, gy, snapGuidePaint)
                        }
                    }

                    if (isLassoSlot && gestureMode == GestureMode.LASSO_DRAW && lassoPathPage.size >= 2) {
                        scratchLassoPath.reset()
                        scratchLassoPath.moveTo(lassoPathPage[0].x, lassoPathPage[0].y)
                        for (i in 1 until lassoPathPage.size) scratchLassoPath.lineTo(lassoPathPage[i].x, lassoPathPage[i].y)
                        scratchLassoPath.close()
                        lassoStrokePaint.strokeWidth = 3f / zoom
                        canvas.drawPath(scratchLassoPath, lassoFillPaint)
                        canvas.drawPath(scratchLassoPath, lassoStrokePaint)
                    }

                    if (isLassoSlot && !lassoSelection.isEmpty) {
                        val selBounds = computeLassoSelectionBoundsPage(slot)
                        if (selBounds != null) {
                            val pad = 12f / zoom
                            scratchLassoBoxRect.set(selBounds.left - pad, selBounds.top - pad, selBounds.right + pad, selBounds.bottom + pad)
                            lassoStrokePaint.strokeWidth = 3f / zoom
                            canvas.drawRect(scratchLassoBoxRect, lassoFillPaint)
                            canvas.drawRect(scratchLassoBoxRect, lassoStrokePaint)
                            drawCornerHandle(canvas, scratchLassoBoxRect.right, scratchLassoBoxRect.bottom)
                        }
                    }

                    if (workspaceConfig.showRuler && currentSlot()?.page?.id == slot.page.id) {
                        drawRulerOverlay(canvas)
                    }

                    if (clipSave >= 0) canvas.restoreToCount(clipSave)

                    // Subtle continuous-scroll page footer indicator inside gap
                    if (flowMode == PageFlowMode.CONTINUOUS && !isWhiteboardDoc && pageSlots.size > 1) {
                        pageBadgePaint.textSize = (18f / zoom).coerceIn(12f, 28f)
                        canvas.drawText("Page ${slot.index + 1}", 14f, slot.height + pageGapWorld * 0.62f, pageBadgePaint)
                    }

                    canvas.restore()
                }

                // Laser Trail (DocWorld space)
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

                // Hover Cursor Ring (DocWorld space)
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
                        val slot = findSlotAtWorld(pt.x, pt.y, allowClosestFallback = true)
                        cursorPaint.color = if (slot?.page?.paperColor?.isDark == true) 0xCCFFFFFF.toInt() else 0xAA0F172A.toInt()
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

            var x = -rulerHalfLen + 20f
            var tickIdx = 0
            while (x <= rulerHalfLen - 20f) {
                val len = if (tickIdx % 5 == 0) 14f else 8f
                canvas.drawLine(x, -rulerHalfThick, x, -rulerHalfThick + len, rulerTickPaint)
                canvas.drawLine(x, rulerHalfThick, x, rulerHalfThick - len, rulerTickPaint)
                x += 16f
                tickIdx++
            }

            canvas.drawText("${rulerLocalAngle.roundToInt()}°", 0f, 8f, rulerTextPaint)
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

        private fun drawShapePreview(canvas: Canvas, kind: ShapeKind, sx: Float, sy: Float, ex: Float, ey: Float, brush: Brush) {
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
                        canvas.drawLine(ex, ey, ex - (headLen * cos(angle - wing)).toFloat(), ey - (headLen * sin(angle - wing)).toFloat(), shapePreviewPaint)
                        canvas.drawLine(ex, ey, ex - (headLen * cos(angle + wing)).toFloat(), ey - (headLen * sin(angle + wing)).toFloat(), shapePreviewPaint)
                    }
                }
                ShapeKind.RECTANGLE -> canvas.drawRect(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey), shapePreviewPaint)
                ShapeKind.CIRCLE -> canvas.drawOval(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey), shapePreviewPaint)
                ShapeKind.TRIANGLE -> {
                    val left = min(sx, ex); val right = max(sx, ex); val top = min(sy, ey); val bottom = max(sy, ey)
                    val topX = (left + right) * 0.5f
                    canvas.drawLine(topX, top, right, bottom, shapePreviewPaint)
                    canvas.drawLine(right, bottom, left, bottom, shapePreviewPaint)
                    canvas.drawLine(left, bottom, topX, top, shapePreviewPaint)
                }
            }
        }
    }

    companion object {
        private const val KEYCODE_STYLUS_PRIMARY = 311
        private const val KEYCODE_STYLUS_SECONDARY = 312
        private const val KEYCODE_STYLUS_TERTIARY = 313
        private const val KEYCODE_STYLUS_TAIL = 314
    }
}
