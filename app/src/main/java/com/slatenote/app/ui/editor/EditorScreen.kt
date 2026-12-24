package com.slatenote.app.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.slatenote.app.audio.AudioNoteController
import com.slatenote.app.ink.ActiveStroke
import com.slatenote.app.ink.LassoSelectionState
import com.slatenote.app.ink.MathExpressionEvaluator
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StickerKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.pdf.PdfDocumentController
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.canvas.NoteCanvasView
import com.slatenote.app.ui.canvas.WhiteboardMinimapState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val notebook = uiState.openNotebook ?: return
    val currentPage = uiState.currentPage ?: return
    val isWhiteboard = notebook.documentKind == DocumentKind.WHITEBOARD

    var canvasViewRef by remember { mutableStateOf<NoteCanvasView?>(null) }
    var lastBoundPageId by remember { mutableStateOf<String?>(null) }

    val audioController = remember { AudioNoteController(context.applicationContext) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var playingAudioId by remember { mutableStateOf<String?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var pendingAudioFileName by remember { mutableStateOf<String?>(null) }

    var showThumbnailsDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showPenSettingsDialog by remember { mutableStateOf(false) }
    var showLayersDialog by remember { mutableStateOf(false) }
    var showOutlinesDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showToolbarCustomizer by remember { mutableStateOf(false) }

    var showExportMenu by remember { mutableStateOf(false) }
    var showPenStyleMenu by remember { mutableStateOf(false) }
    var showEraserMenu by remember { mutableStateOf(false) }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showTapeMenu by remember { mutableStateOf(false) }
    var showStickerMenu by remember { mutableStateOf(false) }
    var showExtraColorsMenu by remember { mutableStateOf(false) }
    var confirmClearPage by remember { mutableStateOf(false) }
    var editingTextBox by remember { mutableStateOf<Pair<NoteTextBox, Boolean>?>(null) }
    var editingSticker by remember { mutableStateOf<NoteStickerItem?>(null) }
    var croppingImage by remember { mutableStateOf<NoteImageItem?>(null) }
    var showLassoRecolorMenu by remember { mutableStateOf(false) }

    var canvasWindowTopLeft by remember { mutableStateOf(Pair(0f, 0f)) }
    var pageNavMaskRect by remember { mutableStateOf<RectF?>(null) }
    var minimapMaskRect by remember { mutableStateOf<RectF?>(null) }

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

    BackHandler { viewModel.closeNotebook() }

    LaunchedEffect(isRecordingAudio) {
        while (isRecordingAudio) {
            delay(1000)
            recordingSeconds++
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

    LaunchedEffect(pageNavMaskRect, minimapMaskRect, canvasWindowTopLeft) {
        val rects = buildList {
            pageNavMaskRect?.let { r ->
                add(
                    RectF(
                        r.left - canvasWindowTopLeft.first,
                        r.top - canvasWindowTopLeft.second,
                        r.right - canvasWindowTopLeft.first,
                        r.bottom - canvasWindowTopLeft.second
                    )
                )
            }
            minimapMaskRect?.let { r ->
                add(
                    RectF(
                        r.left - canvasWindowTopLeft.first,
                        r.top - canvasWindowTopLeft.second,
                        r.right - canvasWindowTopLeft.first,
                        r.bottom - canvasWindowTopLeft.second
                    )
                )
            }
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Row 1: Goodnotes Document Header Bar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.closeNotebook() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Library")
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notebook.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isWhiteboard) {
                            "Infinite Whiteboard · ${currentPage.layers.size} layer(s)"
                        } else {
                            "Page ${uiState.currentPageIndex + 1} of ${uiState.openPages.size} · ${currentPage.template.label}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isRecordingAudio) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clickable { startOrStopAudioRecording() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Stop, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "REC ${recordingSeconds / 60}:${(recordingSeconds % 60).toString().padStart(2, '0')}",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable {
                        if (isWhiteboard) canvasViewRef?.jumpToWhiteboardContent() else canvasViewRef?.fitPageToViewport()
                    }
                ) {
                    Text(
                        text = "${(uiState.zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                IconButton(onClick = { showOutlinesDialog = true }) {
                    Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Outlines")
                }
                IconButton(onClick = { showLayersDialog = true }) {
                    Icon(Icons.Default.Layers, contentDescription = "Layers")
                }
                IconButton(onClick = {
                    viewModel.toggleRuler()
                    if (!uiState.config.showRuler) {
                        canvasViewRef?.resetRulerToViewportCenter()
                    }
                }) {
                    Icon(
                        imageVector = Icons.Default.Straighten,
                        contentDescription = "Ruler",
                        tint = if (uiState.config.showRuler) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { showAudioDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice Notes",
                        tint = if (isRecordingAudio) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!isWhiteboard) {
                    IconButton(onClick = { showThumbnailsDialog = true }) {
                        Icon(Icons.Default.GridView, contentDescription = "Page Thumbnails")
                    }
                    IconButton(onClick = { viewModel.addPage(insertAfterCurrent = true) }) {
                        Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "Add Page")
                    }
                }
                IconButton(onClick = { viewModel.toggleBookmarkCurrentPage() }) {
                    Icon(
                        imageVector = if (currentPage.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (currentPage.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { showTemplateDialog = true }) {
                    Icon(Icons.Default.DashboardCustomize, contentDescription = "Template & Paper")
                }
                IconButton(onClick = { showPenSettingsDialog = true }) {
                    Icon(Icons.Default.Tune, contentDescription = "Pen & Gesture Settings")
                }

                Box {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Export / More")
                    }
                    DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                        if (!isWhiteboard) {
                            DropdownMenuItem(
                                text = { Text("Convert Page to Whiteboard") },
                                onClick = {
                                    showExportMenu = false
                                    viewModel.convertCurrentNotebookToWhiteboard()
                                }
                            )
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text("Share PDF") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { showExportMenu = false; viewModel.shareNotebookPdf(context) }
                        )
                        DropdownMenuItem(
                            text = { Text("Save PDF As...") },
                            leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                            onClick = { showExportMenu = false; pdfExportLauncher.launch("${notebook.title}.pdf") }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Page PNG...") },
                            leadingIcon = { Icon(Icons.Default.Image, null) },
                            onClick = { showExportMenu = false; pngExportLauncher.launch("${notebook.title}_p${uiState.currentPageIndex + 1}.png") }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Customize Toolbar") },
                            onClick = { showExportMenu = false; showToolbarCustomizer = true }
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        // Row 2: Customizable Pen & Tool Dock
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { canvasViewRef?.undo() },
                    enabled = uiState.canUndo,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = { canvasViewRef?.redo() },
                    enabled = uiState.canRedo,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 4.dp))

                uiState.config.visibleToolbarTools.forEach { tool ->
                    when (tool) {
                        EditorTool.PEN -> Box {
                            ToolDockButton(
                                icon = Icons.Default.Edit,
                                label = uiState.config.activePenStyle.takeIf { it != PenStyle.HIGHLIGHTER }?.label ?: "Pen",
                                selected = uiState.activeTool == EditorTool.PEN,
                                onClick = {
                                    if (uiState.activeTool == EditorTool.PEN) {
                                        showPenStyleMenu = true
                                    } else {
                                        if (uiState.config.activePenStyle == PenStyle.HIGHLIGHTER) {
                                            viewModel.selectPenStyle(PenStyle.PRESSURE_PEN)
                                        } else {
                                            viewModel.setTool(EditorTool.PEN)
                                        }
                                    }
                                }
                            )
                            DropdownMenu(expanded = showPenStyleMenu, onDismissRequest = { showPenStyleMenu = false }) {
                                listOf(PenStyle.PRESSURE_PEN, PenStyle.BALLPOINT_PEN, PenStyle.DASHED_PEN).forEach { style ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (style == PenStyle.PRESSURE_PEN) "Fountain (Moto Pen Pressure)" else style.label,
                                                fontWeight = if (uiState.config.activePenStyle == style) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = { showPenStyleMenu = false; viewModel.selectPenStyle(style) }
                                    )
                                }
                            }
                        }

                        EditorTool.HIGHLIGHTER -> ToolDockButton(
                            icon = Icons.Default.BorderColor,
                            label = "Highlight",
                            selected = uiState.activeTool == EditorTool.HIGHLIGHTER,
                            onClick = { viewModel.setTool(EditorTool.HIGHLIGHTER) }
                        )

                        EditorTool.ERASER -> Box {
                            ToolDockButton(
                                icon = Icons.Default.AutoFixHigh,
                                label = "Eraser",
                                selected = uiState.activeTool == EditorTool.ERASER,
                                onClick = {
                                    if (uiState.activeTool == EditorTool.ERASER) showEraserMenu = true
                                    else viewModel.setTool(EditorTool.ERASER)
                                }
                            )
                            DropdownMenu(expanded = showEraserMenu, onDismissRequest = { showEraserMenu = false }) {
                                EraserMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                mode.label,
                                                fontWeight = if (uiState.config.eraserMode == mode) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = { viewModel.setEraserMode(mode); showEraserMenu = false }
                                    )
                                }
                                HorizontalDivider()
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                    Text("Eraser Size (${uiState.config.eraserRadius.roundToInt()}px)", fontSize = 12.sp)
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

                        EditorTool.LASSO -> ToolDockButton(
                            icon = Icons.Default.Gesture,
                            label = "Lasso",
                            selected = uiState.activeTool == EditorTool.LASSO,
                            onClick = { viewModel.setTool(EditorTool.LASSO) }
                        )

                        EditorTool.SHAPE -> Box {
                            ToolDockButton(
                                icon = Icons.Default.Category,
                                label = uiState.config.shapeKind.label,
                                selected = uiState.activeTool == EditorTool.SHAPE,
                                onClick = {
                                    if (uiState.activeTool == EditorTool.SHAPE) showShapeMenu = true
                                    else viewModel.setTool(EditorTool.SHAPE)
                                }
                            )
                            DropdownMenu(expanded = showShapeMenu, onDismissRequest = { showShapeMenu = false }) {
                                ShapeKind.entries.forEach { kind ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                kind.label,
                                                fontWeight = if (uiState.config.shapeKind == kind) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = { showShapeMenu = false; viewModel.setShapeKind(kind) }
                                    )
                                }
                            }
                        }

                        EditorTool.TAPE -> Box {
                            ToolDockButton(
                                icon = Icons.Default.Flip,
                                label = "Tape",
                                selected = uiState.activeTool == EditorTool.TAPE,
                                onClick = {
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
                                                    color = if (uiState.config.tapeColorArgb == c) MaterialTheme.colorScheme.primary else Color.Gray,
                                                    shape = CircleShape
                                                )
                                                .clickable { viewModel.setTapeColor(c); showTapeMenu = false }
                                        )
                                    }
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Reveal All Tape") },
                                    onClick = { showTapeMenu = false; canvasViewRef?.revealAllTapes(true) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hide All Tape") },
                                    onClick = { showTapeMenu = false; canvasViewRef?.revealAllTapes(false) }
                                )
                            }
                        }

                        EditorTool.TEXT -> ToolDockButton(
                            icon = Icons.Default.TextFields,
                            label = "Text",
                            selected = uiState.activeTool == EditorTool.TEXT,
                            onClick = { viewModel.setTool(EditorTool.TEXT) }
                        )

                        EditorTool.STICKER -> Box {
                            ToolDockButton(
                                icon = Icons.Default.EmojiEmotions,
                                label = "Stickers",
                                selected = uiState.activeTool == EditorTool.STICKER,
                                onClick = {
                                    viewModel.setTool(EditorTool.STICKER)
                                    showStickerMenu = true
                                }
                            )
                            DropdownMenu(expanded = showStickerMenu, onDismissRequest = { showStickerMenu = false }) {
                                StickerKind.entries.forEach { kind ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(Color(kind.fillArgb))
                                                        .border(1.dp, Color(kind.borderArgb), RoundedCornerShape(4.dp))
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(kind.label)
                                            }
                                        },
                                        onClick = {
                                            showStickerMenu = false
                                            canvasViewRef?.addSticker(kind, kind.label)
                                        }
                                    )
                                }
                            }
                        }

                        EditorTool.IMAGE -> ToolDockButton(
                            icon = Icons.Default.Image,
                            label = "Image",
                            selected = uiState.activeTool == EditorTool.IMAGE,
                            onClick = {
                                viewModel.setTool(EditorTool.IMAGE)
                                imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )

                        EditorTool.LASER -> ToolDockButton(
                            icon = Icons.Default.Flare,
                            label = "Laser",
                            selected = uiState.activeTool == EditorTool.LASER,
                            onClick = { viewModel.setTool(EditorTool.LASER) }
                        )

                        EditorTool.PAN -> ToolDockButton(
                            icon = Icons.Default.PanTool,
                            label = "Pan",
                            selected = uiState.activeTool == EditorTool.PAN,
                            onClick = { viewModel.setTool(EditorTool.PAN) }
                        )
                    }
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 4.dp))

                // 3 Thickness Dots
                if (uiState.activeTool == EditorTool.HIGHLIGHTER) {
                    listOf(22f, 34f, 48f).forEach { w ->
                        val active = kotlin.math.abs(uiState.config.highlighterSize - w) < 3f
                        ThicknessDot(
                            dotDiameterDp = (w / 3f).coerceIn(10f, 20f),
                            color = Color(uiState.config.highlighterColorArgb),
                            selected = active,
                            onClick = { viewModel.setHighlighterSize(w) }
                        )
                    }
                } else {
                    uiState.config.thicknessPresets.forEachIndexed { idx, w ->
                        ThicknessDot(
                            dotDiameterDp = (w * 1.9f).coerceIn(7f, 18f),
                            color = Color(uiState.config.activeColorArgb),
                            selected = uiState.config.activeThicknessIndex == idx,
                            onClick = { viewModel.selectThicknessIndex(idx) }
                        )
                    }
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 4.dp))

                // Color Swatches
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
                            .size(if (selected) 28.dp else 22.dp)
                            .clip(CircleShape)
                            .background(Color(swatchArgb))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable { viewModel.selectActiveColor(swatchArgb) }
                    )
                }

                Box {
                    IconButton(onClick = { showExtraColorsMenu = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = "More Colors", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = showExtraColorsMenu, onDismissRequest = { showExtraColorsMenu = false }) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ink Color", style = MaterialTheme.typography.labelMedium)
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

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 4.dp))

                FilterChip(
                    selected = uiState.config.stylusOnlyMode,
                    onClick = { viewModel.toggleStylusOnlyMode() },
                    label = {
                        Text(
                            text = if (uiState.config.stylusOnlyMode) "Pen Only" else "Touch + Pen",
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        HorizontalDivider()

        // Main Canvas Area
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

                            override fun onSelectionChanged(
                                selection: LassoSelectionState,
                                selectionScreenBounds: RectF?
                            ) {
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
                    if (lastBoundPageId != currentPage.id) {
                        lastBoundPageId = currentPage.id
                        view.bindPage(notebook.id, currentPage, resetViewport = true)
                    } else {
                        view.updatePageAppearance(currentPage)
                    }
                }
            )

            // Whiteboard Minimap (Bottom-Left)
            val minimap = uiState.minimapState
            if (isWhiteboard && minimap != null) {
                WhiteboardMinimapCard(
                    minimap = minimap,
                    onJumpToContent = { canvasViewRef?.jumpToWhiteboardContent() },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            minimapMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        }
                )
            } else {
                minimapMaskRect = null
            }

            // Floating Lasso Action Pill
            if (!uiState.lassoSelection.isEmpty) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp,
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("${uiState.lassoSelection.count} selected", style = MaterialTheme.typography.labelMedium)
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
            }

            // Context Pills for Selected Text Box / Image / Sticker / Tape
            val selText = uiState.selectedTextBox
            val selImg = uiState.selectedImage
            val selSticker = uiState.selectedSticker
            val selTape = uiState.selectedTape

            if (selText != null && uiState.activeTool == EditorTool.TEXT) {
                val matchedUrl = URL_REGEX.find(selText.text)?.value
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { editingTextBox = selText to false }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        if (matchedUrl != null) {
                            TextButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(matchedUrl)))
                                }
                            }) {
                                Icon(Icons.Default.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Link")
                            }
                        }
                        TextButton(onClick = { canvasViewRef?.toggleTextBoxLock(selText.id) }) {
                            Icon(if (selText.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selText.locked) "Unlock" else "Lock")
                        }
                        TextButton(onClick = { canvasViewRef?.deleteTextBox(selText.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else if (selImg != null && uiState.activeTool == EditorTool.IMAGE) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { croppingImage = selImg }) {
                            Icon(Icons.Default.Crop, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Crop")
                        }
                        TextButton(onClick = { canvasViewRef?.toggleImageLock(selImg.id) }) {
                            Icon(if (selImg.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selImg.locked) "Unlock" else "Lock")
                        }
                        TextButton(onClick = { canvasViewRef?.deleteImageItem(selImg.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else if (selSticker != null && uiState.activeTool == EditorTool.STICKER) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { editingSticker = selSticker }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Note")
                        }
                        TextButton(onClick = { canvasViewRef?.toggleStickerLock(selSticker.id) }) {
                            Icon(if (selSticker.locked) Icons.Default.Lock else Icons.Default.LockOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selSticker.locked) "Unlock" else "Lock")
                        }
                        TextButton(onClick = { canvasViewRef?.deleteSticker(selSticker.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else if (selTape != null && uiState.activeTool == EditorTool.TAPE) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tap tape to reveal/hide", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        TextButton(onClick = { canvasViewRef?.deleteTape(selTape.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Bottom-Right Page Navigation Pill (Notebook mode)
            if (!isWhiteboard) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInWindow()
                            pageNavMaskRect = RectF(b.left, b.top, b.right, b.bottom)
                        },
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 4.dp,
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.selectPage(uiState.currentPageIndex - 1) },
                            enabled = uiState.currentPageIndex > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Page")
                        }
                        Text(
                            text = "${uiState.currentPageIndex + 1} / ${uiState.openPages.size}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .clickable { showThumbnailsDialog = true }
                                .padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = { viewModel.selectPage(uiState.currentPageIndex + 1) },
                            enabled = uiState.currentPageIndex < uiState.openPages.lastIndex,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Page")
                        }
                        IconButton(
                            onClick = { viewModel.addPage(insertAfterCurrent = true) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Page")
                        }
                    }
                }
            } else {
                pageNavMaskRect = null
            }
        }
    }

    // Dialogs & Panels
    editingTextBox?.let { (tb, isNew) ->
        TextBoxEditorDialog(
            initialTextBox = tb,
            isNew = isNew,
            onDismiss = { editingTextBox = null },
            onSave = { updated ->
                editingTextBox = null
                canvasViewRef?.upsertTextBox(updated)
            },
            onDelete = {
                editingTextBox = null
                if (!isNew) canvasViewRef?.deleteTextBox(tb.id)
            }
        )
    }

    editingSticker?.let { st ->
        StickerLabelDialog(
            sticker = st,
            onDismiss = { editingSticker = null },
            onSave = { newLabel ->
                editingSticker = null
                canvasViewRef?.updateStickerLabel(st.id, newLabel)
            }
        )
    }

    croppingImage?.let { img ->
        ImageCropDialog(
            imageItem = img,
            imageFile = viewModel.repository.assetFile(notebook.id, img.fileName),
            onDismiss = { croppingImage = null },
            onApplyCrop = { l, t, r, b ->
                croppingImage = null
                canvasViewRef?.updateImageCrop(img.id, l, t, r, b)
            }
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
            onJumpToPageId = { pageId ->
                showOutlinesDialog = false
                viewModel.selectPageById(pageId)
            },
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
            onSelectPage = { idx ->
                showThumbnailsDialog = false
                viewModel.selectPage(idx)
            }
        )
    }

    if (showTemplateDialog) {
        PageAppearanceDialog(
            currentTemplate = currentPage.template,
            currentPaperColor = currentPage.paperColor,
            onDismiss = { showTemplateDialog = false },
            onApply = { tpl, color ->
                showTemplateDialog = false
                viewModel.updateCurrentPageStyle(tpl, color)
            }
        )
    }

    if (showPenSettingsDialog) {
        MotoPenSettingsDialog(
            uiState = uiState,
            viewModel = viewModel,
            onOpenToolbarCustomizer = {
                showPenSettingsDialog = false
                showToolbarCustomizer = true
            },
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
            confirmButton = {
                Button(onClick = {
                    confirmClearPage = false
                    canvasViewRef?.clearPageContent()
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearPage = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WhiteboardMinimapCard(
    minimap: WhiteboardMinimapState,
    onJumpToContent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(width = 148.dp, height = 112.dp)
            .clickable(onClick = onJumpToContent),
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 4.dp,
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color(0xFFF1F5F9), size = size)
                minimap.itemDotsNorm.forEach { pt ->
                    drawCircle(
                        color = Color(0xFF0284C7),
                        radius = 2.5f,
                        center = Offset(pt.x * size.width, pt.y * size.height)
                    )
                }
                val l = minimap.viewportNorm.left * size.width
                val t = minimap.viewportNorm.top * size.height
                val w = (minimap.viewportNorm.width() * size.width).coerceAtLeast(10f)
                val h = (minimap.viewportNorm.height() * size.height).coerceAtLeast(8f)
                drawRect(
                    color = Color(0xFF0284C7),
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    style = ComposeStroke(width = 2.5f)
                )
            }
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Center Content",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
            )
        }
    }
}

@Composable
private fun ToolDockButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Text(text = label, fontSize = 10.sp, color = fg, maxLines = 1)
    }
}

@Composable
private fun ThicknessDot(
    dotDiameterDp: Float,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(dotDiameterDp.dp)
                .clip(CircleShape)
                .background(color)
                .border(0.5.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
        )
    }
}

@Composable
private fun TextBoxEditorDialog(
    initialTextBox: NoteTextBox,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (NoteTextBox) -> Unit,
    onDelete: () -> Unit
) {
    var text by remember { mutableStateOf(initialTextBox.text) }
    var fontSize by remember { mutableFloatStateOf(initialTextBox.fontSizeSp) }
    var isBold by remember { mutableStateOf(initialTextBox.isBold) }
    var colorArgb by remember { mutableLongStateOf(initialTextBox.colorArgb) }

    val evalResult = remember(text) {
        val lastLine = text.lines().lastOrNull()?.trim().orEmpty()
        if (lastLine.endsWith("=")) MathExpressionEvaluator.evaluateFormatted(lastLine) else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Text Box (Stylus Handwriting Ready)" else "Edit Text Box") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Write, type, or enter math like 24*18=") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                if (evalResult != null) {
                    OutlinedButton(onClick = { text = "${text.trimEnd()} $evalResult" }) {
                        Icon(Icons.Default.Calculate, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Insert Result: $evalResult")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Size ${fontSize.roundToInt()}sp", style = MaterialTheme.typography.labelMedium)
                    FilterChip(selected = isBold, onClick = { isBold = !isBold }, label = { Text("Bold") })
                }
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..38f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0xFF0F172A, 0xFF1D4ED8, 0xFFDC2626, 0xFF059669, 0xFF7C3AED, 0xFFF8FAFC).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (colorArgb == c) 2.5.dp else 1.dp,
                                    color = if (colorArgb == c) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    initialTextBox.copy(
                        text = text,
                        fontSizeSp = fontSize,
                        isBold = isBold,
                        colorArgb = colorArgb
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun StickerLabelDialog(
    sticker: NoteStickerItem,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var label by remember { mutableStateOf(sticker.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${sticker.kind.label}") },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Sticker text") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { Button(onClick = { onSave(label) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LayersManagerDialog(
    layers: List<NoteLayer>,
    activeLayerId: String?,
    onDismiss: () -> Unit,
    onSelectActive: (String) -> Unit,
    onAddLayer: () -> Unit,
    onToggleVisible: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDeleteLayer: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Page Layers")
                TextButton(onClick = onAddLayer) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Layer")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                layers.forEach { layer ->
                    val isActive = layer.id == activeLayerId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectActive(layer.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = layer.name,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onToggleVisible(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Visibility",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { onToggleLock(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Lock",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (layers.size > 1) {
                                IconButton(onClick = { onDeleteLayer(layer.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun OutlinesManagerDialog(
    outlines: List<com.slatenote.app.model.OutlineNode>,
    pages: List<NotePageData>,
    onDismiss: () -> Unit,
    onAddOutline: (String, Int) -> Unit,
    onJumpToPageId: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Outline") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Add heading on current page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onAddOutline(title, level)
                                title = ""
                            }
                        }
                    ) { Text("Add") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Section (L1)", "Sub (L2)", "Detail (L3)").forEachIndexed { idx, lbl ->
                        FilterChip(selected = level == idx, onClick = { level = idx }, label = { Text(lbl, fontSize = 11.sp) })
                    }
                }
                HorizontalDivider()
                if (outlines.isEmpty()) {
                    Text("No outline headings yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        var hiddenAboveLevel: Int? = null
                        val visibleItems = outlines.filter { node ->
                            val hiddenLvl = hiddenAboveLevel
                            if (hiddenLvl != null && node.level > hiddenLvl) {
                                false
                            } else {
                                hiddenAboveLevel = if (node.collapsed) node.level else null
                                true
                            }
                        }
                        items(visibleItems, key = { it.id }) { node ->
                            val pageNum = pages.indexOfFirst { it.id == node.pageId }.let { if (it >= 0) it + 1 else 1 }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (node.level * 16).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onJumpToPageId(node.pageId) }
                                    .padding(vertical = 4.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleCollapse(node.id) }, modifier = Modifier.size(24.dp)) {
                                    Icon(
                                        imageVector = if (node.collapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Collapse",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(node.title, modifier = Modifier.weight(1f), fontWeight = if (node.level == 0) FontWeight.SemiBold else FontWeight.Normal)
                                Text("p.$pageNum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { onDelete(node.id) }, modifier = Modifier.size(26.dp)) {
                                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AudioVoiceNotesDialog(
    clips: List<com.slatenote.app.model.AudioClipItem>,
    isRecording: Boolean,
    recordingSeconds: Int,
    playingClipId: String?,
    onToggleRecord: () -> Unit,
    onPlayToggle: (com.slatenote.app.model.AudioClipItem) -> Unit,
    onDeleteClip: (com.slatenote.app.model.AudioClipItem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Voice Notes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onToggleRecord,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isRecording) {
                            "Stop Recording (${recordingSeconds / 60}:${(recordingSeconds % 60).toString().padStart(2, '0')})"
                        } else {
                            "Record New Voice Note"
                        }
                    )
                }
                HorizontalDivider()
                if (clips.isEmpty()) {
                    Text("No voice recordings in this notebook yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(clips, key = { it.id }) { clip ->
                            val isPlaying = playingClipId == clip.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onPlayToggle(clip) }, modifier = Modifier.size(32.dp)) {
                                    Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Play")
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(clip.title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text("${(clip.durationMs / 1000).coerceAtLeast(1)}s", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onDeleteClip(clip) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun PageAppearanceDialog(
    currentTemplate: PaperTemplate,
    currentPaperColor: PaperColor,
    onDismiss: () -> Unit,
    onApply: (PaperTemplate, PaperColor) -> Unit
) {
    var template by remember { mutableStateOf(currentTemplate) }
    var paperColor by remember { mutableStateOf(currentPaperColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Page Template & Paper Tone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Template", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperTemplate.entries.forEach { tpl ->
                        FilterChip(
                            selected = tpl == template,
                            onClick = { template = tpl },
                            label = { Text(tpl.label) }
                        )
                    }
                }
                Text("Paper Tone", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperColor.entries.forEach { c ->
                        FilterChip(
                            selected = c == paperColor,
                            onClick = { paperColor = c },
                            label = { Text(c.label) }
                        )
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onApply(template, paperColor) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MotoPenSettingsDialog(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel,
    onOpenToolbarCustomizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val cfg = uiState.config
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moto Pen Pro & Goodnotes Gestures") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsToggleRow(
                    title = "Stylus-Only Drawing (Palm Rejection)",
                    subtitle = "Fingers pan & pinch-zoom; Moto Pen writes.",
                    checked = cfg.stylusOnlyMode,
                    onCheckedChange = { viewModel.toggleStylusOnlyMode() }
                )
                SettingsToggleRow(
                    title = "Draw & Hold Shape Snapping",
                    subtitle = "Pause briefly after drawing to snap lines, circles & boxes.",
                    checked = cfg.drawAndHoldShapes,
                    onCheckedChange = { viewModel.setDrawAndHoldShapes(it) }
                )
                SettingsToggleRow(
                    title = "Scribble to Erase",
                    subtitle = "Scribble back and forth over strokes with Pen to erase.",
                    checked = cfg.scribbleToErase,
                    onCheckedChange = { viewModel.setScribbleToErase(it) }
                )
                SettingsToggleRow(
                    title = "Circle to Lasso",
                    subtitle = "Draw a loop around strokes and hold briefly to select.",
                    checked = cfg.circleToLasso,
                    onCheckedChange = { viewModel.setCircleToLasso(it) }
                )
                SettingsToggleRow(
                    title = "2-Finger Tap Undo / 3-Finger Redo",
                    subtitle = "Quick multi-finger tap shortcuts anywhere on canvas.",
                    checked = cfg.twoFingerTapUndo,
                    onCheckedChange = { viewModel.setTwoFingerTapUndo(it) }
                )
                SettingsToggleRow(
                    title = "Object Alignment Snap Guides",
                    subtitle = "Snap text boxes, images, and stickers with alignment guides.",
                    checked = cfg.snapAlignmentGuides,
                    onCheckedChange = { viewModel.setSnapAlignmentGuides(it) }
                )
                SettingsToggleRow(
                    title = "Show Pen Hover Ring",
                    subtitle = "Preview nib & eraser circle while hovering Moto Pen.",
                    checked = cfg.showHoverCursor,
                    onCheckedChange = { viewModel.setShowHoverCursor(it) }
                )

                Text("Moto Pen Side Button", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StylusButtonAction.entries.forEach { action ->
                        FilterChip(
                            selected = cfg.stylusButtonAction == action,
                            onClick = { viewModel.setStylusButtonAction(action) },
                            label = { Text(action.label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedButton(onClick = onOpenToolbarCustomizer, modifier = Modifier.fillMaxWidth()) {
                    Text("Customize Pen Toolbar Tools")
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ToolbarCustomizerDialog(
    visibleTools: List<EditorTool>,
    onToggleTool: (EditorTool) -> Unit,
    onMoveTool: (EditorTool, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ordered = visibleTools + EditorTool.entries.filter { it !in visibleTools }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Toolbar") },
        text = {
            LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(ordered, key = { it.name }) { tool ->
                    val enabled = tool in visibleTools
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = enabled, onCheckedChange = { onToggleTool(tool) })
                        Text(tool.label, modifier = Modifier.weight(1f))
                        if (enabled) {
                            IconButton(onClick = { onMoveTool(tool, -1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ArrowUpward, null, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveTool(tool, 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.ArrowDownward, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun PageThumbnailsDialog(
    notebookId: String,
    pages: List<NotePageData>,
    currentIndex: Int,
    viewModel: SlateNoteViewModel,
    onDismiss: () -> Unit,
    onSelectPage: (Int) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pages (${pages.size})", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { viewModel.addPage(insertAfterCurrent = false) }) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Page")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 180.dp),
                    contentPadding = PaddingValues(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                        PageThumbnailCard(
                            notebookId = notebookId,
                            page = page,
                            index = idx,
                            total = pages.size,
                            isCurrent = idx == currentIndex,
                            viewModel = viewModel,
                            onSelect = { onSelectPage(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageThumbnailCard(
    notebookId: String,
    page: NotePageData,
    index: Int,
    total: Int,
    isCurrent: Boolean,
    viewModel: SlateNoteViewModel,
    onSelect: () -> Unit
) {
    var thumbBitmap by remember(
        page.id,
        page.strokes.size,
        page.template,
        page.paperColor,
        page.textBoxes.size,
        page.stickers.size,
        page.tapes.size
    ) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(
        page.id,
        page.strokes.size,
        page.template,
        page.paperColor,
        page.textBoxes.size,
        page.stickers.size,
        page.tapes.size
    ) {
        val bmp = withContext(Dispatchers.IO) {
            val scale = 0.22f
            val w = (page.width * scale).roundToInt().coerceAtLeast(160)
            val h = (page.height * scale).roundToInt().coerceAtLeast(160)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.scale(scale, scale)
            val pdfBg = if (page.pdfFileName != null && page.pdfPageIndex != null) {
                PdfDocumentController.renderPdfPageBitmap(
                    viewModel.repository.assetFile(notebookId, page.pdfFileName),
                    page.pdfPageIndex,
                    w,
                    h
                )
            } else {
                null
            }
            PdfDocumentController.renderFullPageContent(
                canvas = canvas,
                page = page,
                notebookId = notebookId,
                repository = viewModel.repository,
                strokeRenderer = CanvasStrokeRenderer.create(),
                strokesOverride = null,
                pdfBgBitmap = pdfBg,
                strokeScale = scale
            )
            out
        }
        thumbBitmap = bmp
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isCurrent) 3.dp else 1.dp,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(page.width / page.height)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(page.paperColor.argb))
            ) {
                thumbBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (page.bookmarked) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Page ${index + 1}", style = MaterialTheme.typography.labelMedium)
                Row {
                    IconButton(onClick = { viewModel.movePage(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { viewModel.movePage(index, index + 1) }, enabled = index < total - 1, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { viewModel.duplicatePage(index) }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                    }
                    if (total > 1) {
                        IconButton(onClick = { viewModel.deletePage(index) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}
