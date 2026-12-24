package com.slatenote.app.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.slatenote.app.ink.ActiveStroke
import com.slatenote.app.ink.LassoSelectionState
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.pdf.PdfDocumentController
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.canvas.NoteCanvasView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val EXTRA_COLORS = listOf(
    0xFF0F172A, 0xFF334155, 0xFF1D4ED8, 0xFF0284C7,
    0xFF059669, 0xFF16A34A, 0xFFD97706, 0xFFEA580C,
    0xFFDC2626, 0xFFDB2777, 0xFF7C3AED, 0xFFF8FAFC
)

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

    var canvasViewRef by remember { mutableStateOf<NoteCanvasView?>(null) }
    var lastBoundPageId by remember { mutableStateOf<String?>(null) }

    var showThumbnailsDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showPenSettingsDialog by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showPenStyleMenu by remember { mutableStateOf(false) }
    var showEraserMenu by remember { mutableStateOf(false) }
    var showShapeMenu by remember { mutableStateOf(false) }
    var showExtraColorsMenu by remember { mutableStateOf(false) }
    var confirmClearPage by remember { mutableStateOf(false) }
    var editingTextBox by remember { mutableStateOf<Pair<NoteTextBox, Boolean>?>(null) }
    var showLassoRecolorMenu by remember { mutableStateOf(false) }

    var canvasWindowTopLeft by remember { mutableStateOf(Pair(0f, 0f)) }
    var pageNavMaskRect by remember { mutableStateOf<RectF?>(null) }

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
        if (uri != null) {
            viewModel.exportNotebookPdfToUri(context, uri)
        }
    }

    val pngExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportCurrentPagePngToUri(context, uri)
        }
    }

    BackHandler {
        viewModel.closeNotebook()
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
            viewModel.flushPendingSavesSyncAsync()
        }
    }

    LaunchedEffect(pageNavMaskRect, canvasWindowTopLeft) {
        val r = pageNavMaskRect
        if (r != null) {
            val local = RectF(
                r.left - canvasWindowTopLeft.first,
                r.top - canvasWindowTopLeft.second,
                r.right - canvasWindowTopLeft.first,
                r.bottom - canvasWindowTopLeft.second
            )
            canvasViewRef?.setOverlayMaskRects(listOf(local))
        } else {
            canvasViewRef?.setOverlayMaskRects(emptyList())
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Row 1: GoodNotes Document Header Bar (non-overlapping with InProgressStrokes SurfaceView)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 10.dp),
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
                        text = "Page ${uiState.currentPageIndex + 1} of ${uiState.openPages.size} · ${currentPage.template.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { canvasViewRef?.fitPageToViewport() }
                ) {
                    Text(
                        text = "${(uiState.zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(onClick = { showThumbnailsDialog = true }) {
                    Icon(Icons.Default.GridView, contentDescription = "Page Thumbnails")
                }
                IconButton(onClick = { viewModel.addPage(insertAfterCurrent = true) }) {
                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = "Add Page")
                }
                IconButton(onClick = { viewModel.toggleBookmarkCurrentPage() }) {
                    Icon(
                        imageVector = if (currentPage.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark Page",
                        tint = if (currentPage.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { showTemplateDialog = true }) {
                    Icon(Icons.Default.Layers, contentDescription = "Paper Template")
                }
                IconButton(onClick = { showPenSettingsDialog = true }) {
                    Icon(Icons.Default.Tune, contentDescription = "Moto Pen Settings")
                }

                Box {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Export / Share")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share Notebook PDF") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = {
                                showExportMenu = false
                                viewModel.shareNotebookPdf(context)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Notebook PDF As...") },
                            leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                            onClick = {
                                showExportMenu = false
                                pdfExportLauncher.launch("${notebook.title}.pdf")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save Current Page PNG...") },
                            leadingIcon = { Icon(Icons.Default.Image, null) },
                            onClick = {
                                showExportMenu = false
                                pngExportLauncher.launch("${notebook.title}_p${uiState.currentPageIndex + 1}.png")
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        // Row 2: Ergonomic Pen & Tool Dock
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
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

                // Pen tool (with style selector)
                Box {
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
                    DropdownMenu(
                        expanded = showPenStyleMenu,
                        onDismissRequest = { showPenStyleMenu = false }
                    ) {
                        listOf(PenStyle.PRESSURE_PEN, PenStyle.BALLPOINT_PEN, PenStyle.DASHED_PEN).forEach { style ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (style == PenStyle.PRESSURE_PEN) "Fountain (Moto Pen Pressure)" else style.label,
                                        fontWeight = if (uiState.config.activePenStyle == style) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showPenStyleMenu = false
                                    viewModel.selectPenStyle(style)
                                }
                            )
                        }
                    }
                }

                ToolDockButton(
                    icon = Icons.Default.BorderColor,
                    label = "Highlight",
                    selected = uiState.activeTool == EditorTool.HIGHLIGHTER,
                    onClick = { viewModel.setTool(EditorTool.HIGHLIGHTER) }
                )

                // Eraser tool
                Box {
                    ToolDockButton(
                        icon = Icons.Default.AutoFixHigh,
                        label = "Eraser",
                        selected = uiState.activeTool == EditorTool.ERASER,
                        onClick = {
                            if (uiState.activeTool == EditorTool.ERASER) {
                                showEraserMenu = true
                            } else {
                                viewModel.setTool(EditorTool.ERASER)
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = showEraserMenu,
                        onDismissRequest = { showEraserMenu = false }
                    ) {
                        EraserMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        mode.label,
                                        fontWeight = if (uiState.config.eraserMode == mode) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.setEraserMode(mode)
                                    showEraserMenu = false
                                }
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
                            onClick = {
                                showEraserMenu = false
                                confirmClearPage = true
                            }
                        )
                    }
                }

                ToolDockButton(
                    icon = Icons.Default.Gesture,
                    label = "Lasso",
                    selected = uiState.activeTool == EditorTool.LASSO,
                    onClick = { viewModel.setTool(EditorTool.LASSO) }
                )

                // Shape tool
                Box {
                    ToolDockButton(
                        icon = Icons.Default.Category,
                        label = uiState.config.shapeKind.label,
                        selected = uiState.activeTool == EditorTool.SHAPE,
                        onClick = {
                            if (uiState.activeTool == EditorTool.SHAPE) {
                                showShapeMenu = true
                            } else {
                                viewModel.setTool(EditorTool.SHAPE)
                            }
                        }
                    )
                    DropdownMenu(
                        expanded = showShapeMenu,
                        onDismissRequest = { showShapeMenu = false }
                    ) {
                        ShapeKind.entries.forEach { kind ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        kind.label,
                                        fontWeight = if (uiState.config.shapeKind == kind) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showShapeMenu = false
                                    viewModel.setShapeKind(kind)
                                }
                            )
                        }
                    }
                }

                ToolDockButton(
                    icon = Icons.Default.TextFields,
                    label = "Text",
                    selected = uiState.activeTool == EditorTool.TEXT,
                    onClick = { viewModel.setTool(EditorTool.TEXT) }
                )

                ToolDockButton(
                    icon = Icons.Default.Image,
                    label = "Image",
                    selected = uiState.activeTool == EditorTool.IMAGE,
                    onClick = {
                        viewModel.setTool(EditorTool.IMAGE)
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )

                ToolDockButton(
                    icon = Icons.Default.PanTool,
                    label = "Pan",
                    selected = uiState.activeTool == EditorTool.PAN,
                    onClick = { viewModel.setTool(EditorTool.PAN) }
                )

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 4.dp))

                // 3 Thickness Dots (Pen or Highlighter width)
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
                    IconButton(
                        onClick = { showExtraColorsMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = "More Colors", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showExtraColorsMenu,
                        onDismissRequest = { showExtraColorsMenu = false }
                    ) {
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

                // Palm Rejection / Stylus-Only Pill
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

        // Main Low-Latency Jetpack Ink Canvas Area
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
                                strokes: List<ActiveStroke>,
                                textBoxes: List<NoteTextBox>,
                                images: List<NoteImageItem>
                            ) {
                                viewModel.onPageContentMutated(pageId, strokes, textBoxes, images)
                            }

                            override fun onRequestEditTextBox(textBox: NoteTextBox, isNew: Boolean) {
                                editingTextBox = textBox to isNew
                            }

                            override fun onSelectedTextBoxChanged(textBox: NoteTextBox?) {
                                viewModel.updateSelectedTextBox(textBox)
                            }

                            override fun onSelectedImageChanged(image: NoteImageItem?) {
                                viewModel.updateSelectedImage(image)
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
                        Text(
                            text = "${uiState.lassoSelection.count} selected",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Box {
                            TextButton(onClick = { showLassoRecolorMenu = true }) {
                                Icon(Icons.Default.Palette, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Color")
                            }
                            DropdownMenu(
                                expanded = showLassoRecolorMenu,
                                onDismissRequest = { showLassoRecolorMenu = false }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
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
                        IconButton(
                            onClick = { canvasViewRef?.clearLassoSelection() },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Done", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Floating Selected Text Box / Image Action Pill
            val selText = uiState.selectedTextBox
            val selImg = uiState.selectedImage
            if (selText != null && uiState.activeTool == EditorTool.TEXT) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingTextBox = selText to false }) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Text")
                        }
                        TextButton(onClick = { canvasViewRef?.deleteTextBox(selText.id) }) {
                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else if (selImg != null && uiState.activeTool == EditorTool.IMAGE) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.OpenWith, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Drag to move · Drag corner to resize", fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { canvasViewRef?.deleteImageItem(selImg.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Floating Bottom-Right Page Navigation Pill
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
        }
    }

    // Dialogs & Sheets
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
            onDismiss = { showPenSettingsDialog = false }
        )
    }

    if (confirmClearPage) {
        AlertDialog(
            onDismissRequest = { confirmClearPage = false },
            title = { Text("Clear Current Page?") },
            text = { Text("Removes all ink strokes, text boxes, and images from this page (you can still Undo).") },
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
            .padding(horizontal = 10.dp, vertical = 5.dp),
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Text Box (Stylus Handwriting Ready)" else "Edit Text Box") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Write or type note...") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Size ${fontSize.roundToInt()}sp", style = MaterialTheme.typography.labelMedium)
                    FilterChip(
                        selected = isBold,
                        onClick = { isBold = !isBold },
                        label = { Text("Bold") }
                    )
                }
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 12f..38f
                )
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
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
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
        confirmButton = {
            Button(onClick = { onApply(template, paperColor) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MotoPenSettingsDialog(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel,
    onDismiss: () -> Unit
) {
    val cfg = uiState.config
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moto Pen Pro & Canvas Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Stylus-Only Drawing (Palm Rejection)", fontWeight = FontWeight.Medium)
                        Text(
                            "Fingers only pan & pinch-zoom; Moto Pen draws.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.stylusOnlyMode,
                        onCheckedChange = { viewModel.toggleStylusOnlyMode() }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Pen Hover Ring", fontWeight = FontWeight.Medium)
                        Text(
                            "Preview pen nib & eraser circle while hovering.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.showHoverCursor,
                        onCheckedChange = { viewModel.setShowHoverCursor(it) }
                    )
                }

                Text("Moto Pen Side Button Action", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StylusButtonAction.entries.forEach { action ->
                        FilterChip(
                            selected = cfg.stylusButtonAction == action,
                            onClick = { viewModel.setStylusButtonAction(action) },
                            label = { Text(action.label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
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
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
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
    var thumbBitmap by remember(page.id, page.strokes.size, page.template, page.paperColor, page.textBoxes.size) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(page.id, page.strokes.size, page.template, page.paperColor, page.textBoxes.size) {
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
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Page ${index + 1}", style = MaterialTheme.typography.labelMedium)
                Row {
                    IconButton(
                        onClick = { viewModel.movePage(index, index - 1) },
                        enabled = index > 0,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { viewModel.movePage(index, index + 1) },
                        enabled = index < total - 1,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = { viewModel.duplicatePage(index) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                    }
                    if (total > 1) {
                        IconButton(
                            onClick = { viewModel.deletePage(index) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}
