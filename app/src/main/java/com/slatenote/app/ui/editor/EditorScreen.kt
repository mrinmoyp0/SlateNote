package com.slatenote.app.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.slatenote.app.MainActivity
import com.slatenote.app.audio.AudioNoteController
import com.slatenote.app.ink.ActiveStroke
import com.slatenote.app.ink.LassoSelectionState
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.canvas.NoteCanvasView
import com.slatenote.app.ui.canvas.WhiteboardMinimapState
import com.slatenote.app.ui.theme.LocalVeloTheme
import com.slatenote.app.ui.theme.VeloBrandLogoIcon
import com.slatenote.app.ui.theme.VeloChromeButton
import com.slatenote.app.ui.theme.accentGradientBrush
import com.slatenote.app.ui.theme.headerBrush
import com.slatenote.app.ui.theme.veloLiquidGlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private val EXTRA_COLORS = listOf(
    0xFF0F172A, 0xFF334155, 0xFF1D4ED8, 0xFF0284C7,
    0xFF059669, 0xFF16A34A, 0xFFD97706, 0xFFEA580C,
    0xFFDC2626, 0xFFDB2777, 0xFF7C3AED, 0xFFF8FAFC
)

private val TAPE_COLORS = listOf(
    0xFFFDE68AL, 0xFFBAE6FDL, 0xFFFBCFE8L, 0xFFBBF7D0L, 0xFFE9D5FFL
)

private val URL_REGEX = Regex("https?://\\S+")

@Composable
fun EditorScreen(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val notebook = uiState.openNotebook ?: return
    val currentPage = uiState.currentPage ?: return
    val isWhiteboard = notebook.documentKind == DocumentKind.WHITEBOARD
    val flowMode = if (isWhiteboard) PageFlowMode.BOOK else notebook.pageFlowMode

    var canvasViewRef by remember { mutableStateOf<NoteCanvasView?>(null) }
    var lastHandledScrollNonce by remember { mutableLongStateOf(-1L) }

    val audioController = remember { AudioNoteController(context.applicationContext) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var playingAudioId by remember { mutableStateOf<String?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var pendingAudioFileName by remember { mutableStateOf<String?>(null) }

    var isFocusMode by remember { mutableStateOf(false) }
    var showBrushPopover by remember { mutableStateOf(false) }
    var showZoomMenu by remember { mutableStateOf(false) }
    var showThumbnailsDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showPenSettingsDialog by remember { mutableStateOf(false) }
    var showLayersDialog by remember { mutableStateOf(false) }
    var showOutlinesDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showToolbarCustomizer by remember { mutableStateOf(false) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var showQuickToolPalette by remember { mutableStateOf(false) }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showEraserMenu by remember { mutableStateOf(false) }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showTapeMenu by remember { mutableStateOf(false) }
    var showExtraColorsMenu by remember { mutableStateOf(false) }
    var confirmClearPage by remember { mutableStateOf(false) }
    var editingTextBox by remember { mutableStateOf<Pair<NoteTextBox, Boolean>?>(null) }
    var editingSticker by remember { mutableStateOf<NoteStickerItem?>(null) }
    var croppingImage by remember { mutableStateOf<NoteImageItem?>(null) }
    var showLassoRecolorMenu by remember { mutableStateOf(false) }

    // Screen-space masks for floating liquid-glass overlays so wet ink clips beneath chrome
    var canvasWindowTopLeft by remember { mutableStateOf(Pair(0f, 0f)) }
    var focusPillMaskRect by remember { mutableStateOf<RectF?>(null) }
    var toolDockMaskRect by remember { mutableStateOf<RectF?>(null) }
    var brushPopoverMaskRect by remember { mutableStateOf<RectF?>(null) }
    var pageNavMaskRect by remember { mutableStateOf<RectF?>(null) }
    var minimapMaskRect by remember { mutableStateOf<RectF?>(null) }
    var contextPillMaskRect by remember { mutableStateOf<RectF?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val fileName = "audio_${UUID.randomUUID()}.m4a"
            val dest = viewModel.repository.assetFile(notebook.id, fileName)
            runCatching {
                audioController.startRecording(dest)
                pendingAudioFileName = fileName
                recordingSeconds = 0
                isRecordingAudio = true
            }.onFailure {
                viewModel.showMessage("Could not start audio recording: ${it.message}")
            }
        } else {
            viewModel.showMessage("Microphone permission is needed to record voice notes")
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = viewModel.importImageFromUriForOpenNotebook(context, uri)
                if (imported != null) {
                    canvasViewRef?.addImageItem(imported.first, imported.second, imported.third)
                    viewModel.setTool(EditorTool.IMAGE)
                }
            }
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportNotebookPdfToUri(context, uri)
    }

    val pngExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportCurrentPagePngToUri(context, uri)
    }

    BackHandler {
        when {
            showBrushPopover -> showBrushPopover = false
            isFocusMode -> isFocusMode = false
            else -> viewModel.closeNotebook()
        }
    }

    fun executeStylusGestureAction(action: StylusButtonAction, gestureLabel: String) {
        viewModel.recordStylusButtonSignal("$gestureLabel -> ${action.label}")
        when (action) {
            StylusButtonAction.TOGGLE_ERASER -> {
                val next = if (uiState.activeTool == EditorTool.ERASER) EditorTool.PEN else EditorTool.ERASER
                viewModel.setTool(next)
            }
            StylusButtonAction.TOGGLE_HIGHLIGHTER -> {
                val next = if (uiState.activeTool == EditorTool.HIGHLIGHTER) EditorTool.PEN else EditorTool.HIGHLIGHTER
                viewModel.setTool(next)
            }
            StylusButtonAction.TOGGLE_LASSO -> {
                val next = if (uiState.activeTool == EditorTool.LASSO) EditorTool.PEN else EditorTool.LASSO
                viewModel.setTool(next)
            }
            StylusButtonAction.CYCLE_PEN_STYLE -> {
                val styles = listOf(PenStyle.PRESSURE_PEN, PenStyle.BALLPOINT_PEN, PenStyle.DASHED_PEN)
                val next = styles[(styles.indexOf(uiState.config.activePenStyle) + 1) % styles.size]
                viewModel.selectPenStyle(next)
            }
            StylusButtonAction.CYCLE_COLOR -> {
                val swatches = if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                    uiState.config.highlighterSwatches
                } else {
                    uiState.config.penColorSwatches
                }
                val cur = if (uiState.activeTool == EditorTool.HIGHLIGHTER) uiState.config.highlighterColorArgb else uiState.config.activeColorArgb
                val nextIdx = (swatches.indexOf(cur) + 1) % swatches.size
                viewModel.selectActiveColor(swatches[nextIdx])
            }
            StylusButtonAction.CYCLE_THICKNESS -> {
                val presets = uiState.config.thicknessPresets
                if (presets.isNotEmpty()) {
                    val nextIdx = (uiState.config.activeThicknessIndex + 1) % presets.size
                    viewModel.selectThicknessIndex(nextIdx)
                }
            }
            StylusButtonAction.UNDO -> canvasViewRef?.undo()
            StylusButtonAction.REDO -> canvasViewRef?.redo()
            StylusButtonAction.QUICK_TOOL_MENU -> showQuickToolPalette = !showQuickToolPalette
            StylusButtonAction.TOGGLE_ZOOM_LOCK -> viewModel.toggleZoomLock()
            StylusButtonAction.TOGGLE_RULER -> {
                viewModel.toggleRuler()
                if (!uiState.config.showRuler) canvasViewRef?.resetRulerToViewportCenter()
            }
            StylusButtonAction.OPEN_STICKERS -> showStickerPicker = true
            StylusButtonAction.ADD_PAGE -> viewModel.addPage(insertAfterCurrent = true)
            StylusButtonAction.ERASER,
            StylusButtonAction.LASSO,
            StylusButtonAction.HOLD_PAN,
            StylusButtonAction.NONE -> Unit
        }
    }

    LaunchedEffect(isRecordingAudio) {
        while (isRecordingAudio) {
            delay(1000)
            recordingSeconds++
        }
    }

    DisposableEffect(activity, canvasViewRef) {
        if (activity != null && canvasViewRef != null) {
            activity.activeStylusKeyInterceptor = { ev -> canvasViewRef?.handleActivityKeyEvent(ev) == true }
            activity.activeStylusMotionInterceptor = { ev -> canvasViewRef?.handleActivityGenericMotionEvent(ev) == true }
        }
        onDispose {
            if (activity != null) {
                activity.activeStylusKeyInterceptor = null
                activity.activeStylusMotionInterceptor = null
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushPendingSavesSyncAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isRecordingAudio) {
                val dur = audioController.stopRecording()
                pendingAudioFileName?.let { fn ->
                    viewModel.addAudioClip(fn, "Voice Note ${notebook.audioClips.size + 1}", dur)
                }
                isRecordingAudio = false
                pendingAudioFileName = null
            }
            audioController.release()
            viewModel.flushPendingSavesSyncAsync()
        }
    }

    LaunchedEffect(
        focusPillMaskRect,
        toolDockMaskRect,
        brushPopoverMaskRect,
        pageNavMaskRect,
        minimapMaskRect,
        contextPillMaskRect,
        canvasWindowTopLeft
    ) {
        val rects = listOfNotNull(
            focusPillMaskRect,
            toolDockMaskRect,
            brushPopoverMaskRect,
            pageNavMaskRect,
            minimapMaskRect,
            contextPillMaskRect
        ).map { r ->
            RectF(
                r.left - canvasWindowTopLeft.first,
                r.top - canvasWindowTopLeft.second,
                r.right - canvasWindowTopLeft.first,
                r.bottom - canvasWindowTopLeft.second
            )
        }
        canvasViewRef?.setOverlayMaskRects(rects)
    }

    fun startOrStopAudioRecording() {
        if (isRecordingAudio) {
            val dur = audioController.stopRecording()
            pendingAudioFileName?.let { fn ->
                viewModel.addAudioClip(fn, "Voice Note ${notebook.audioClips.size + 1}", dur)
                viewModel.showMessage("Saved ${dur / 1000}s voice note")
            }
            isRecordingAudio = false
            pendingAudioFileName = null
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                val fileName = "audio_${UUID.randomUUID()}.m4a"
                val dest = viewModel.repository.assetFile(notebook.id, fileName)
                runCatching {
                    audioController.startRecording(dest)
                    pendingAudioFileName = fileName
                    recordingSeconds = 0
                    isRecordingAudio = true
                }.onFailure {
                    viewModel.showMessage("Microphone error: ${it.message}")
                }
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val theme = LocalVeloTheme.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Row 0: VeloBrowser Architectural Gradient Top Chrome (hidden in Focus Mode)
        if (!isFocusMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.headerBrush())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VeloChromeButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = { viewModel.closeNotebook() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.width(8.dp))

                    // Brand mark + Notebook Title & Meta
                    VeloBrandLogoIcon(modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(
                            text = notebook.title,
                            color = theme.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isWhiteboard) {
                                "[ INFINITE BOARD · ${currentPage.layers.size} LAYERS ]"
                            } else {
                                "[ PAGE ${uiState.currentPageIndex + 1}/${uiState.openPages.size} · ${currentPage.template.label} ]"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isRecordingAudio) {
                        Row(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                                .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(3.dp))
                                .clickable { startOrStopAudioRecording() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Stop, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${recordingSeconds / 60}:${(recordingSeconds % 60).toString().padStart(2, '0')}",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { canvasViewRef?.undo() }, enabled = uiState.canUndo, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = theme.text, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { canvasViewRef?.redo() }, enabled = uiState.canRedo, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = theme.text, modifier = Modifier.size(18.dp))
                        }

                        // Page Flow Mode Switcher Tab Pill (with top vermilion bar!)
                        if (!isWhiteboard) {
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(theme.tabActive)
                                    .border(1.dp, theme.text, RoundedCornerShape(3.dp))
                                    .clickable {
                                        val nextMode = if (flowMode == PageFlowMode.CONTINUOUS) {
                                            PageFlowMode.BOOK
                                        } else {
                                            PageFlowMode.CONTINUOUS
                                        }
                                        viewModel.setPageFlowMode(nextMode)
                                    }
                            ) {
                                Box(modifier = Modifier.width(102.dp).height(2.5.dp).background(theme.accentGradientBrush()))
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (flowMode == PageFlowMode.CONTINUOUS) Icons.Default.ViewStream else Icons.Default.AutoStories,
                                        contentDescription = "Page Flow Mode",
                                        tint = theme.highlight,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (flowMode == PageFlowMode.CONTINUOUS) "CONTINUOUS" else "BOOK STYLE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.text
                                    )
                                }
                            }
                        }

                        // Zoom Aspect + Lock Control Pill
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (uiState.config.zoomLocked) theme.highlight.copy(alpha = 0.14f) else theme.buttonBg)
                                    .border(1.dp, if (uiState.config.zoomLocked) theme.highlight else theme.border, RoundedCornerShape(3.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${(uiState.zoom * 100).roundToInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.config.zoomLocked) theme.highlight else theme.text,
                                    modifier = Modifier
                                        .clickable { showZoomMenu = true }
                                        .padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                                )
                                IconButton(
                                    onClick = { viewModel.toggleZoomLock() },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.config.zoomLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = if (uiState.config.zoomLocked) "Unlock Zoom" else "Lock Zoom",
                                        tint = if (uiState.config.zoomLocked) theme.highlight else theme.mutedText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            DropdownMenu(expanded = showZoomMenu, onDismissRequest = { showZoomMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Fit Page Width") },
                                    onClick = { showZoomMenu = false; canvasViewRef?.fitWidthToViewport() }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isWhiteboard) "Center Content" else "Fit Full Page") },
                                    onClick = {
                                        showZoomMenu = false
                                        if (isWhiteboard) canvasViewRef?.jumpToWhiteboardContent() else canvasViewRef?.fitPageToViewport()
                                    }
                                )
                                HorizontalDivider()
                                listOf(0.75f to "75%", 1.0f to "100%", 1.25f to "125%", 1.5f to "150%").forEach { (z, lbl) ->
                                    DropdownMenuItem(
                                        text = { Text(lbl) },
                                        onClick = { showZoomMenu = false; canvasViewRef?.setExactZoomPreset(z) }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (uiState.config.zoomLocked) "Unlock Zoom Aspect" else "Lock Current Zoom") },
                                    leadingIcon = {
                                        Icon(if (uiState.config.zoomLocked) Icons.Default.LockOpen else Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = { showZoomMenu = false; viewModel.toggleZoomLock() }
                                )
                            }
                        }

                        if (!isWhiteboard) {
                            VeloChromeButton(
                                icon = Icons.AutoMirrored.Filled.NoteAdd,
                                onClick = { viewModel.addPage(insertAfterCurrent = true) },
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                            )
                            VeloChromeButton(
                                icon = Icons.Default.GridView,
                                onClick = { showThumbnailsDialog = true },
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                            )
                        }
                        VeloChromeButton(
                            icon = Icons.Default.EmojiEmotions,
                            onClick = { showStickerPicker = true },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                        )
                        VeloChromeButton(
                            icon = if (currentPage.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            highlighted = currentPage.bookmarked,
                            onClick = { viewModel.toggleBookmarkCurrentPage() },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                        )
                        VeloChromeButton(
                            text = theme.shortName,
                            onClick = { viewModel.cycleStudioTheme() },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                        )
                        VeloChromeButton(
                            icon = Icons.Default.Tune,
                            onClick = { showPenSettingsDialog = true },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                        )
                        VeloChromeButton(
                            icon = Icons.Default.Fullscreen,
                            onClick = { isFocusMode = true; showBrushPopover = false },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                        )

                        Box {
                            VeloChromeButton(
                                icon = Icons.Default.MoreHoriz,
                                onClick = { showMoreMenu = true },
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
                            )
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Subject Stickers Library") },
                                    leadingIcon = { Icon(Icons.Default.EmojiEmotions, null) },
                                    onClick = { showMoreMenu = false; showStickerPicker = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Template & Paper Tone") },
                                    leadingIcon = { Icon(Icons.Default.DashboardCustomize, null) },
                                    onClick = { showMoreMenu = false; showTemplateDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Page Layers (${currentPage.layers.size})") },
                                    leadingIcon = { Icon(Icons.Default.Layers, null) },
                                    onClick = { showMoreMenu = false; showLayersDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Document Outline") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, null) },
                                    onClick = { showMoreMenu = false; showOutlinesDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (uiState.config.showRuler) "Hide Ruler" else "Show Ruler") },
                                    leadingIcon = { Icon(Icons.Default.Straighten, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.toggleRuler()
                                        if (!uiState.config.showRuler) canvasViewRef?.resetRulerToViewportCenter()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Voice Notes (${notebook.audioClips.size})") },
                                    leadingIcon = { Icon(Icons.Default.Mic, null) },
                                    onClick = { showMoreMenu = false; showAudioDialog = true }
                                )
                                if (!isWhiteboard) {
                                    DropdownMenuItem(
                                        text = { Text("Convert Page to Whiteboard") },
                                        onClick = { showMoreMenu = false; viewModel.convertCurrentNotebookToWhiteboard() }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Share PDF") },
                                    leadingIcon = { Icon(Icons.Default.Share, null) },
                                    onClick = { showMoreMenu = false; viewModel.shareNotebookPdf(context) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save PDF As...") },
                                    leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                                    onClick = { showMoreMenu = false; pdfExportLauncher.launch("${notebook.title}.pdf") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save Page PNG...") },
                                    leadingIcon = { Icon(Icons.Default.Image, null) },
                                    onClick = { showMoreMenu = false; pngExportLauncher.launch("${notebook.title}_p${uiState.currentPageIndex + 1}.png") }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Customize Toolbar") },
                                    onClick = { showMoreMenu = false; showToolbarCustomizer = true }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = theme.border, thickness = 1.dp)
            }
        }

        // Row 1: Ink Canvas + Liquid-Glass Floating Tool Overlays
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    canvasWindowTopLeft = Pair(b.left, b.top)
                }
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    NoteCanvasView(ctx, viewModel.repository).apply {
                        callbacks = object : NoteCanvasView.Callbacks {
                            override fun onUndoRedoChanged(canUndo: Boolean, canRedo: Boolean) {
                                viewModel.updateUndoRedo(canUndo, canRedo)
                            }

                            override fun onZoomChanged(zoom: Float) {
                                viewModel.updateZoom(zoom)
                            }

                            override fun onScrolledPageChanged(pageIndex: Int) {
                                viewModel.onScrolledPageChanged(pageIndex)
                            }

                            override fun onSelectionChanged(selection: LassoSelectionState, selectionScreenBounds: RectF?) {
                                viewModel.updateSelection(selection)
                            }

                            override fun onPageContentMutated(
                                pageId: String,
                                layers: List<NoteLayer>,
                                strokes: List<ActiveStroke>,
                                textBoxes: List<NoteTextBox>,
                                images: List<NoteImageItem>,
                                tapes: List<NoteTapeItem>,
                                stickers: List<NoteStickerItem>
                            ) {
                                viewModel.onPageContentMutated(pageId, layers, strokes, textBoxes, images, tapes, stickers)
                            }

                            override fun onRequestEditTextBox(textBox: NoteTextBox, isNew: Boolean) {
                                editingTextBox = textBox to isNew
                            }

                            override fun onRequestEditSticker(sticker: NoteStickerItem) {
                                editingSticker = sticker
                            }

                            override fun onSelectedTextBoxChanged(textBox: NoteTextBox?) {
                                viewModel.updateSelectedTextBox(textBox)
                            }

                            override fun onSelectedImageChanged(image: NoteImageItem?) {
                                viewModel.updateSelectedImage(image)
                            }

                            override fun onSelectedStickerChanged(sticker: NoteStickerItem?) {
                                viewModel.updateSelectedSticker(sticker)
                            }

                            override fun onSelectedTapeChanged(tape: NoteTapeItem?) {
                                viewModel.updateSelectedTape(tape)
                            }

                            override fun onRulerMoved(centerX: Float, centerY: Float, angleDegrees: Float) {
                                viewModel.updateRulerPose(centerX, centerY, angleDegrees)
                            }

                            override fun onMinimapUpdated(minimap: WhiteboardMinimapState?) {
                                viewModel.updateMinimap(minimap)
                            }

                            override fun onStylusButtonTriggered(action: StylusButtonAction, gestureLabel: String) {
                                executeStylusGestureAction(action, gestureLabel)
                            }

                            override fun onStylusTelemetry(pressure: Float, tiltDegrees: Float) {
                                viewModel.updateStylusTelemetry(pressure, tiltDegrees)
                            }

                            override fun onNotice(message: String) {
                                viewModel.showMessage(message)
                            }
                        }
                        canvasViewRef = this
                    }
                },
                update = { view ->
                    canvasViewRef = view
                    view.setToolAndConfig(uiState.activeTool, uiState.config)
                    view.bindNotebookPages(
                        notebookId = notebook.id,
                        pages = uiState.openPages,
                        activePageIndex = uiState.currentPageIndex,
                        flowMode = flowMode,
                        isWhiteboard = isWhiteboard,
                        resetViewport = false
                    )
                    if (lastHandledScrollNonce != uiState.scrollToPageNonce) {
                        lastHandledScrollNonce = uiState.scrollToPageNonce
                        view.scrollToPage(uiState.scrollTargetPageIndex)
                    }
                }
            )

            // Whiteboard Minimap (Bottom-Left Liquid Glass Card)
            val minimap = uiState.minimapState
            if (isWhiteboard && minimap != null && !isFocusMode) {
                WhiteboardMinimapCard(
                    minimap = minimap,
                    onJumpToContent = { canvasViewRef?.jumpToWhiteboardContent() },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 86.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            minimapMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                )
            } else {
                minimapMaskRect = null
            }

            // Focus Mode Exit Pill (Top-Right Liquid Glass Capsule)
            if (isFocusMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 10.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            focusPillMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { canvasViewRef?.undo() }, enabled = uiState.canUndo, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = theme.text, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.toggleZoomLock() }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (uiState.config.zoomLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                "Zoom Lock",
                                tint = if (uiState.config.zoomLocked) theme.highlight else theme.mutedText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(onClick = { isFocusMode = false }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.FullscreenExit, "Exit Focus", tint = theme.text, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                focusPillMaskRect = null
            }

            // Context Action Pill (Top-Center inside Canvas Box)
            val selText = uiState.selectedTextBox
            val selImg = uiState.selectedImage
            val selSticker = uiState.selectedSticker
            val selTape = uiState.selectedTape
            val hasContextPill = !uiState.lassoSelection.isEmpty ||
                (selText != null && uiState.activeTool == EditorTool.TEXT) ||
                (selImg != null && uiState.activeTool == EditorTool.IMAGE) ||
                (selSticker != null && uiState.activeTool == EditorTool.STICKER) ||
                (selTape != null && uiState.activeTool == EditorTool.TAPE)

            if (hasContextPill && !isFocusMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            contextPillMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                ) {
                    if (!uiState.lassoSelection.isEmpty) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp,
                            color = Color.Transparent,
                            modifier = Modifier.veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("${uiState.lassoSelection.count} selected", style = MaterialTheme.typography.labelMedium, color = theme.text)
                                Box {
                                    TextButton(onClick = { showLassoRecolorMenu = true }) {
                                        Icon(Icons.Default.Palette, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Color")
                                    }
                                    DropdownMenu(expanded = showLassoRecolorMenu, onDismissRequest = { showLassoRecolorMenu = false }) {
                                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            uiState.config.penColorSwatches.forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(c))
                                                        .border(1.dp, Color.Gray, CircleShape)
                                                        .clickable {
                                                            showLassoRecolorMenu = false
                                                            canvasViewRef?.recolorLassoSelection(c)
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { canvasViewRef?.duplicateLassoSelection() }) {
                                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Duplicate")
                                }
                                TextButton(onClick = { canvasViewRef?.deleteLassoSelection() }) {
                                    Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                                IconButton(onClick = { canvasViewRef?.clearLassoSelection() }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Done", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else if (selText != null && uiState.activeTool == EditorTool.TEXT) {
                        val matchedUrl = URL_REGEX.find(selText.text)?.value
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp,
                            color = Color.Transparent,
                            modifier = Modifier.veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { editingTextBox = selText to false }) {
                                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text("Edit")
                                }
                                if (matchedUrl != null) {
                                    TextButton(onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, matchedUrl.toUri())) }
                                    }) {
                                        Icon(Icons.Default.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp)); Text("Open Link")
                                    }
                                }
                                TextButton(onClick = { canvasViewRef?.toggleTextBoxLock(selText.id) }) {
                                    Icon(if (selText.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text(if (selText.locked) "Unlock" else "Lock")
                                }
                                TextButton(onClick = { canvasViewRef?.deleteTextBox(selText.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else if (selImg != null && uiState.activeTool == EditorTool.IMAGE) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp,
                            color = Color.Transparent,
                            modifier = Modifier.veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { croppingImage = selImg }) {
                                    Icon(Icons.Default.Crop, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text("Crop")
                                }
                                TextButton(onClick = { canvasViewRef?.toggleImageLock(selImg.id) }) {
                                    Icon(if (selImg.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text(if (selImg.locked) "Unlock" else "Lock")
                                }
                                TextButton(onClick = { canvasViewRef?.deleteImageItem(selImg.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else if (selSticker != null && uiState.activeTool == EditorTool.STICKER) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp,
                            color = Color.Transparent,
                            modifier = Modifier.veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { editingSticker = selSticker }) {
                                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text("Caption")
                                }
                                TextButton(onClick = { canvasViewRef?.toggleStickerLock(selSticker.id) }) {
                                    Icon(if (selSticker.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp)); Text(if (selSticker.locked) "Unlock" else "Lock")
                                }
                                TextButton(onClick = { canvasViewRef?.deleteSticker(selSticker.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else if (selTape != null && uiState.activeTool == EditorTool.TAPE) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp,
                            color = Color.Transparent,
                            modifier = Modifier.veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Tap tape to reveal/hide", fontSize = 12.sp, color = theme.text, modifier = Modifier.padding(horizontal = 6.dp))
                                TextButton(onClick = { canvasViewRef?.deleteTape(selTape.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            } else {
                contextPillMaskRect = null
            }

            // Liquid-Glass Floating Ink & Pressure Studio Popover
            if (showBrushPopover && !isFocusMode && (uiState.activeTool == EditorTool.PEN || uiState.activeTool == EditorTool.HIGHLIGHTER)) {
                val isHl = uiState.activeTool == EditorTool.HIGHLIGHTER
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 14.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 86.dp, start = 16.dp, end = 16.dp)
                        .widthIn(max = 470.dp)
                        .veloLiquidGlassSurface(RoundedCornerShape(20.dp), theme, tintAlpha = 0.92f)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            brushPopoverMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isHl) "[ HIGHLIGHTER STUDIO ]" else "[ ${uiState.config.activePenStyle.label.uppercase()} PEN ]",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.text
                                )
                                if (!isHl) {
                                    Text(
                                        text = "Moto Pen Pressure: ${uiState.config.pressureSensitivity.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = theme.highlight
                                    )
                                }
                            }
                            IconButton(onClick = { showBrushPopover = false }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, "Close", tint = theme.text, modifier = Modifier.size(16.dp))
                            }
                        }

                        if (!isHl) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(PenStyle.PRESSURE_PEN, PenStyle.BALLPOINT_PEN, PenStyle.DASHED_PEN).forEach { style ->
                                    FilterChip(
                                        selected = uiState.config.activePenStyle == style,
                                        onClick = { viewModel.selectPenStyle(style) },
                                        label = { Text(if (style == PenStyle.PRESSURE_PEN) "Pressure Pen" else style.label, fontSize = 12.sp) }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Pressure:", style = MaterialTheme.typography.labelSmall, color = theme.mutedText)
                                PressureSensitivity.entries.forEach { sens ->
                                    FilterChip(
                                        selected = uiState.config.pressureSensitivity == sens,
                                        onClick = { viewModel.setPressureSensitivity(sens) },
                                        label = { Text(sens.label, fontSize = 11.5.sp) }
                                    )
                                }
                            }
                        }

                        val activeVal = if (isHl) {
                            uiState.config.highlighterSize
                        } else {
                            uiState.config.thicknessPresets.getOrElse(uiState.config.activeThicknessIndex) { 5.6f }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val tenth = (activeVal * 10f).roundToInt()
                            Text(
                                text = "Stroke Weight: ${tenth / 10}.${tenth % 10} px",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.text
                            )
                            Text(
                                text = if (isHl) "10 – 72 px" else "Preset ${uiState.config.activeThicknessIndex + 1} of 5",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.mutedText
                            )
                        }
                        Slider(
                            value = activeVal,
                            onValueChange = { v ->
                                if (isHl) viewModel.setHighlighterSize(v) else viewModel.setSelectedPresetThickness(v)
                            },
                            valueRange = if (isHl) 10f..72f else 0.8f..24f
                        )

                        EXTRA_COLORS.chunked(6).forEach { rowColors ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowColors.forEach { c ->
                                    val cur = if (isHl) uiState.config.highlighterColorArgb else uiState.config.activeColorArgb
                                    val selected = cur == c
                                    val isLightSwatch = c == 0xFFF8FAFC
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) theme.highlight else Color.Gray.copy(alpha = 0.45f),
                                                shape = CircleShape
                                            )
                                            .clickable { viewModel.selectActiveColor(c) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected Color",
                                                tint = if (isLightSwatch) Color(0xFF0F172A) else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                brushPopoverMaskRect = null
            }

            // Bottom-Center Floating Liquid-Glass Ink Dock
            if (!isFocusMode) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 12.dp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .veloLiquidGlassSurface(RoundedCornerShape(22.dp), theme)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            toolDockMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        uiState.config.visibleToolbarTools.forEach { tool ->
                            when (tool) {
                                EditorTool.PEN -> CapsuleToolButton(
                                    icon = Icons.Default.Edit,
                                    label = uiState.config.activePenStyle.takeIf { it != PenStyle.HIGHLIGHTER }?.label ?: "Pen",
                                    selected = uiState.activeTool == EditorTool.PEN,
                                    onClick = {
                                        if (uiState.activeTool == EditorTool.PEN) {
                                            showBrushPopover = !showBrushPopover
                                        } else {
                                            showBrushPopover = false
                                            if (uiState.config.activePenStyle == PenStyle.HIGHLIGHTER) {
                                                viewModel.selectPenStyle(PenStyle.PRESSURE_PEN)
                                            } else {
                                                viewModel.setTool(EditorTool.PEN)
                                            }
                                        }
                                    }
                                )

                                EditorTool.HIGHLIGHTER -> CapsuleToolButton(
                                    icon = Icons.Default.BorderColor,
                                    label = "Highlight",
                                    selected = uiState.activeTool == EditorTool.HIGHLIGHTER,
                                    onClick = {
                                        if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                                            showBrushPopover = !showBrushPopover
                                        } else {
                                            showBrushPopover = false
                                            viewModel.setTool(EditorTool.HIGHLIGHTER)
                                        }
                                    }
                                )

                                EditorTool.ERASER -> Box {
                                    CapsuleToolButton(
                                        icon = Icons.Default.AutoFixHigh,
                                        label = "Eraser",
                                        selected = uiState.activeTool == EditorTool.ERASER,
                                        onClick = {
                                            showBrushPopover = false
                                            if (uiState.activeTool == EditorTool.ERASER) showEraserMenu = true
                                            else viewModel.setTool(EditorTool.ERASER)
                                        }
                                    )
                                    DropdownMenu(expanded = showEraserMenu, onDismissRequest = { showEraserMenu = false }) {
                                        EraserMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = { Text(mode.label, fontWeight = if (uiState.config.eraserMode == mode) FontWeight.Bold else FontWeight.Normal) },
                                                onClick = { viewModel.setEraserMode(mode); showEraserMenu = false }
                                            )
                                        }
                                        HorizontalDivider()
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                            Text("Eraser Radius (${uiState.config.eraserRadius.roundToInt()}px)", fontSize = 12.sp)
                                            Slider(
                                                value = uiState.config.eraserRadius,
                                                onValueChange = { viewModel.setEraserRadius(it) },
                                                valueRange = 10f..64f,
                                                modifier = Modifier.width(180.dp)
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Clear Page", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Default.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = { showEraserMenu = false; confirmClearPage = true }
                                        )
                                    }
                                }

                                EditorTool.LASSO -> CapsuleToolButton(
                                    icon = Icons.Default.Gesture,
                                    label = "Lasso",
                                    selected = uiState.activeTool == EditorTool.LASSO,
                                    onClick = { showBrushPopover = false; viewModel.setTool(EditorTool.LASSO) }
                                )

                                EditorTool.SHAPE -> Box {
                                    CapsuleToolButton(
                                        icon = Icons.Default.Category,
                                        label = uiState.config.shapeKind.label,
                                        selected = uiState.activeTool == EditorTool.SHAPE,
                                        onClick = {
                                            showBrushPopover = false
                                            if (uiState.activeTool == EditorTool.SHAPE) showShapeMenu = true
                                            else viewModel.setTool(EditorTool.SHAPE)
                                        }
                                    )
                                    DropdownMenu(expanded = showShapeMenu, onDismissRequest = { showShapeMenu = false }) {
                                        ShapeKind.entries.forEach { kind ->
                                            DropdownMenuItem(
                                                text = { Text(kind.label, fontWeight = if (uiState.config.shapeKind == kind) FontWeight.Bold else FontWeight.Normal) },
                                                onClick = { showShapeMenu = false; viewModel.setShapeKind(kind) }
                                            )
                                        }
                                    }
                                }

                                EditorTool.TAPE -> Box {
                                    CapsuleToolButton(
                                        icon = Icons.Default.Flip,
                                        label = "Tape",
                                        selected = uiState.activeTool == EditorTool.TAPE,
                                        onClick = {
                                            showBrushPopover = false
                                            if (uiState.activeTool == EditorTool.TAPE) showTapeMenu = true
                                            else viewModel.setTool(EditorTool.TAPE)
                                        }
                                    )
                                    DropdownMenu(expanded = showTapeMenu, onDismissRequest = { showTapeMenu = false }) {
                                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TAPE_COLORS.forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(c))
                                                        .border(
                                                            width = if (uiState.config.tapeColorArgb == c) 2.5.dp else 1.dp,
                                                            color = if (uiState.config.tapeColorArgb == c) theme.highlight else Color.Gray,
                                                            shape = CircleShape
                                                        )
                                                        .clickable { viewModel.setTapeColor(c); showTapeMenu = false }
                                                )
                                            }
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(text = { Text("Reveal All Tape") }, onClick = { showTapeMenu = false; canvasViewRef?.revealAllTapes(true) })
                                        DropdownMenuItem(text = { Text("Hide All Tape") }, onClick = { showTapeMenu = false; canvasViewRef?.revealAllTapes(false) })
                                    }
                                }

                                EditorTool.STICKER -> CapsuleToolButton(
                                    icon = Icons.Default.EmojiEmotions,
                                    label = "Stickers",
                                    selected = uiState.activeTool == EditorTool.STICKER,
                                    onClick = {
                                        showBrushPopover = false
                                        viewModel.setTool(EditorTool.STICKER)
                                        showStickerPicker = true
                                    }
                                )

                                EditorTool.TEXT -> CapsuleToolButton(
                                    icon = Icons.Default.TextFields,
                                    label = "Text",
                                    selected = uiState.activeTool == EditorTool.TEXT,
                                    onClick = { showBrushPopover = false; viewModel.setTool(EditorTool.TEXT) }
                                )

                                EditorTool.IMAGE -> CapsuleToolButton(
                                    icon = Icons.Default.Image,
                                    label = "Image",
                                    selected = uiState.activeTool == EditorTool.IMAGE,
                                    onClick = {
                                        showBrushPopover = false
                                        viewModel.setTool(EditorTool.IMAGE)
                                        imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )

                                EditorTool.LASER -> CapsuleToolButton(
                                    icon = Icons.Default.Flare,
                                    label = "Laser",
                                    selected = uiState.activeTool == EditorTool.LASER,
                                    onClick = { showBrushPopover = false; viewModel.setTool(EditorTool.LASER) }
                                )

                                EditorTool.PAN -> CapsuleToolButton(
                                    icon = Icons.Default.PanTool,
                                    label = "Pan",
                                    selected = uiState.activeTool == EditorTool.PAN,
                                    onClick = { showBrushPopover = false; viewModel.setTool(EditorTool.PAN) }
                                )
                            }
                        }

                        VerticalDivider(modifier = Modifier.height(24.dp).padding(horizontal = 5.dp), color = theme.border)

                        // 5 Thickness Weight Dots
                        if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                            uiState.config.highlighterThicknessPresets.forEach { w ->
                                val active = abs(uiState.config.highlighterSize - w) < 3.5f
                                ThicknessDot(
                                    dotDiameterDp = (w / 3.2f).coerceIn(7f, 20f),
                                    color = Color(uiState.config.highlighterColorArgb),
                                    selected = active,
                                    onClick = {
                                        if (active) showBrushPopover = !showBrushPopover
                                        else viewModel.setHighlighterSize(w)
                                    }
                                )
                            }
                        } else {
                            uiState.config.thicknessPresets.forEachIndexed { idx, w ->
                                val active = uiState.config.activeThicknessIndex == idx
                                ThicknessDot(
                                    dotDiameterDp = (w * 1.45f).coerceIn(5.5f, 19f),
                                    color = Color(uiState.config.activeColorArgb),
                                    selected = active,
                                    onClick = {
                                        if (active && uiState.activeTool == EditorTool.PEN) {
                                            showBrushPopover = !showBrushPopover
                                        } else {
                                            viewModel.selectThicknessIndex(idx)
                                        }
                                    }
                                )
                            }
                        }

                        VerticalDivider(modifier = Modifier.height(24.dp).padding(horizontal = 5.dp), color = theme.border)

                        // Quick Color Swatches
                        val swatches = if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                            uiState.config.highlighterSwatches
                        } else {
                            uiState.config.penColorSwatches
                        }
                        val currentColor = if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                            uiState.config.highlighterColorArgb
                        } else {
                            uiState.config.activeColorArgb
                        }
                        swatches.forEach { swatchArgb ->
                            val selected = currentColor == swatchArgb
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(if (selected) 26.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatchArgb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) theme.highlight else Color.Gray.copy(alpha = 0.5f),
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.selectActiveColor(swatchArgb) }
                            )
                        }

                        Box {
                            IconButton(onClick = { showExtraColorsMenu = true }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.Palette, "More Colors", tint = theme.text, modifier = Modifier.size(17.dp))
                            }
                            DropdownMenu(expanded = showExtraColorsMenu, onDismissRequest = { showExtraColorsMenu = false }) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Ink Palette", style = MaterialTheme.typography.labelMedium)
                                    EXTRA_COLORS.chunked(4).forEach { rowColors ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            rowColors.forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(c))
                                                        .border(1.dp, Color.Gray, CircleShape)
                                                        .clickable {
                                                            viewModel.selectActiveColor(c)
                                                            showExtraColorsMenu = false
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        VerticalDivider(modifier = Modifier.height(24.dp).padding(horizontal = 5.dp), color = theme.border)

                        // Velo-Styled Emerald Stylus Shield Toggle
                        val stylusOn = uiState.config.stylusOnlyMode
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (stylusOn) Color(0x1F1D9E4A) else theme.buttonBg)
                                .border(1.dp, if (stylusOn) Color(0xFF1D9E4A) else theme.border, RoundedCornerShape(4.dp))
                                .clickable { viewModel.toggleStylusOnlyMode() }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (stylusOn) Icons.Default.Draw else Icons.Default.PanTool,
                                contentDescription = "Palm Rejection Mode",
                                tint = if (stylusOn) Color(0xFF15803D) else theme.mutedText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (stylusOn) "STYLUS" else "TOUCH",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (stylusOn) Color(0xFF15803D) else theme.mutedText
                            )
                        }
                    }
                }
            } else {
                toolDockMaskRect = null
            }

            // Liquid-Glass Page Jump Pill (Bottom-Right)
            if (!isWhiteboard && !isFocusMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 86.dp)
                        .veloLiquidGlassSurface(RoundedCornerShape(18.dp), theme)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            pageNavMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        },
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 10.dp,
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.selectPage(uiState.currentPageIndex - 1) },
                            enabled = uiState.currentPageIndex > 0,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous Page", tint = theme.text, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "${uiState.currentPageIndex + 1}/${uiState.openPages.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.text,
                            modifier = Modifier
                                .clickable { showThumbnailsDialog = true }
                                .padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { viewModel.selectPage(uiState.currentPageIndex + 1) },
                            enabled = uiState.currentPageIndex < uiState.openPages.lastIndex,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next Page", tint = theme.text, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { viewModel.addPage(insertAfterCurrent = true) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Add, "Add Page", tint = theme.highlight, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            } else {
                pageNavMaskRect = null
            }
        }
    }

    // Dialogs & Quick Tool Palette
    if (showStickerPicker) {
        StickerPickerDialog(
            onDismiss = { showStickerPicker = false },
            onSelectSticker = { kind, label ->
                showStickerPicker = false
                viewModel.setTool(EditorTool.STICKER)
                canvasViewRef?.addSticker(kind, label)
            }
        )
    }

    if (showQuickToolPalette) {
        Dialog(onDismissRequest = { showQuickToolPalette = false }) {
            Surface(shape = RoundedCornerShape(22.dp), tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Moto Pen Quick Palette", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(EditorTool.PEN, EditorTool.HIGHLIGHTER, EditorTool.ERASER, EditorTool.LASSO).forEach { tool ->
                            FilterChip(
                                selected = uiState.activeTool == tool,
                                onClick = { showQuickToolPalette = false; viewModel.setTool(tool) },
                                label = { Text(tool.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.config.zoomLocked,
                            onClick = { showQuickToolPalette = false; viewModel.toggleZoomLock() },
                            label = { Text(if (uiState.config.zoomLocked) "Unlock Zoom" else "Lock Zoom", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showQuickToolPalette = false; showStickerPicker = true },
                            label = { Text("Stickers", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { showQuickToolPalette = false; canvasViewRef?.undo() },
                            label = { Text("Undo", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }
    }

    editingTextBox?.let { (tb, isNew) ->
        TextBoxEditorDialog(
            initialTextBox = tb,
            isNew = isNew,
            onDismiss = { editingTextBox = null },
            onSave = { updated -> editingTextBox = null; canvasViewRef?.upsertTextBox(updated) },
            onDelete = { editingTextBox = null; if (!isNew) canvasViewRef?.deleteTextBox(tb.id) }
        )
    }

    editingSticker?.let { st ->
        StickerLabelDialog(
            sticker = st,
            onDismiss = { editingSticker = null },
            onSave = { newLabel -> editingSticker = null; canvasViewRef?.updateStickerLabel(st.id, newLabel) }
        )
    }

    croppingImage?.let { img ->
        ImageCropDialog(
            imageItem = img,
            imageFile = viewModel.repository.assetFile(notebook.id, img.fileName),
            onDismiss = { croppingImage = null },
            onApplyCrop = { l, t, r, b -> croppingImage = null; canvasViewRef?.updateImageCrop(img.id, l, t, r, b) }
        )
    }

    if (showLayersDialog) {
        val viewLayers = canvasViewRef?.getLayers() ?: currentPage.layers
        val activeLayer = canvasViewRef?.getActiveLayerId() ?: viewLayers.firstOrNull()?.id
        LayersManagerDialog(
            layers = viewLayers,
            activeLayerId = activeLayer,
            onDismiss = { showLayersDialog = false },
            onSelectActive = { canvasViewRef?.setActiveLayer(it); showLayersDialog = false },
            onAddLayer = { canvasViewRef?.addLayer() },
            onToggleVisible = { canvasViewRef?.toggleLayerVisibility(it) },
            onToggleLock = { canvasViewRef?.toggleLayerLock(it) },
            onDeleteLayer = { canvasViewRef?.deleteLayer(it) }
        )
    }

    if (showOutlinesDialog) {
        OutlinesManagerDialog(
            outlines = notebook.outlines,
            pages = uiState.openPages,
            onDismiss = { showOutlinesDialog = false },
            onAddOutline = { title, level -> viewModel.addOutlineNode(title, level) },
            onJumpToPageId = { pageId -> showOutlinesDialog = false; viewModel.selectPageById(pageId) },
            onToggleCollapse = { viewModel.toggleOutlineCollapsed(it) },
            onDelete = { viewModel.deleteOutlineNode(it) }
        )
    }

    if (showAudioDialog) {
        AudioVoiceNotesDialog(
            clips = notebook.audioClips,
            isRecording = isRecordingAudio,
            recordingSeconds = recordingSeconds,
            playingClipId = playingAudioId,
            onToggleRecord = { startOrStopAudioRecording() },
            onPlayToggle = { clip ->
                val f = viewModel.repository.assetFile(notebook.id, clip.fileName)
                val started = audioController.togglePlayback(clip.id, f) { playingAudioId = null }
                playingAudioId = if (started) clip.id else null
            },
            onDeleteClip = { clip ->
                if (playingAudioId == clip.id) {
                    audioController.stopPlayback()
                    playingAudioId = null
                }
                viewModel.deleteAudioClip(clip)
            },
            onDismiss = { showAudioDialog = false }
        )
    }

    if (showThumbnailsDialog) {
        PageThumbnailsDialog(
            notebookId = notebook.id,
            pages = uiState.openPages,
            currentIndex = uiState.currentPageIndex,
            viewModel = viewModel,
            onDismiss = { showThumbnailsDialog = false },
            onSelectPage = { idx -> showThumbnailsDialog = false; viewModel.selectPage(idx) }
        )
    }

    if (showTemplateDialog) {
        PageAppearanceDialog(
            currentTemplate = currentPage.template,
            currentPaperColor = currentPage.paperColor,
            onDismiss = { showTemplateDialog = false },
            onApply = { tpl, color -> showTemplateDialog = false; viewModel.updateCurrentPageStyle(tpl, color) }
        )
    }

    if (showPenSettingsDialog) {
        MotoPenSettingsDialog(
            uiState = uiState,
            viewModel = viewModel,
            onOpenToolbarCustomizer = { showPenSettingsDialog = false; showToolbarCustomizer = true },
            onDismiss = { showPenSettingsDialog = false }
        )
    }

    if (showToolbarCustomizer) {
        ToolbarCustomizerDialog(
            visibleTools = uiState.config.visibleToolbarTools,
            onToggleTool = { viewModel.toggleToolbarToolVisibility(it) },
            onMoveTool = { t, delta -> viewModel.moveToolbarTool(t, delta) },
            onDismiss = { showToolbarCustomizer = false }
        )
    }

    if (confirmClearPage) {
        AlertDialog(
            onDismissRequest = { confirmClearPage = false },
            title = { Text("Clear Current Page?") },
            text = { Text("Removes all ink strokes, text boxes, images, stickers, and tape from this page (you can Undo).") },
            confirmButton = { Button(onClick = { confirmClearPage = false; canvasViewRef?.clearPageContent() }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClearPage = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WhiteboardMinimapCard(
    minimap: WhiteboardMinimapState,
    onJumpToContent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    Surface(
        modifier = modifier
            .size(width = 148.dp, height = 112.dp)
            .veloLiquidGlassSurface(RoundedCornerShape(16.dp), theme)
            .clickable(onClick = onJumpToContent),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 10.dp,
        color = Color.Transparent
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = theme.surface, size = size)
                minimap.itemDotsNorm.forEach { pt ->
                    drawCircle(color = theme.highlight, radius = 2.5f, center = Offset(pt.x * size.width, pt.y * size.height))
                }
                val l = minimap.viewportNorm.left * size.width
                val t = minimap.viewportNorm.top * size.height
                val w = (minimap.viewportNorm.width() * size.width).coerceAtLeast(10f)
                val h = (minimap.viewportNorm.height() * size.height).coerceAtLeast(8f)
                drawRect(color = theme.highlight, topLeft = Offset(l, t), size = Size(w, h), style = ComposeStroke(width = 2.5f))
            }
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Center Content",
                tint = theme.highlight,
                modifier = Modifier.align(Alignment.BottomEnd).size(16.dp)
            )
        }
    }
}

@Composable
private fun CapsuleToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    val bg = if (selected) theme.highlight.copy(alpha = 0.14f) else Color.Transparent
    val fg = if (selected) theme.highlight else theme.mutedText

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) theme.highlight else Color.Transparent)
        )
    }
}

@Composable
private fun ThicknessDot(
    dotDiameterDp: Float,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (selected) theme.highlight.copy(alpha = 0.15f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) theme.highlight else Color.Transparent,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotDiameterDp.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.6.dp, Color.Gray.copy(alpha = 0.55f), CircleShape)
        )
    }
}
