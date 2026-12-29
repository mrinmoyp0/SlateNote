package com.slatenote.app.ui.editor

import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.slatenote.app.BuildConfig
import com.slatenote.app.ink.MathExpressionEvaluator
import com.slatenote.app.model.AudioClipItem
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.OutlineNode
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.pdf.PdfDocumentController
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun TextBoxEditorDialog(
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
                onSave(initialTextBox.copy(text = text, fontSizeSp = fontSize, isBold = isBold, colorArgb = colorArgb))
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun StickerLabelDialog(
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
fun LayersManagerDialog(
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
                        modifier = Modifier.fillMaxWidth().clickable { onSelectActive(layer.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(layer.name, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onToggleVisible(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, "Visibility", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onToggleLock(layer.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen, "Lock", modifier = Modifier.size(18.dp))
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
fun OutlinesManagerDialog(
    outlines: List<OutlineNode>,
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
                    Button(onClick = { if (title.isNotBlank()) { onAddOutline(title, level); title = "" } }) { Text("Add") }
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
                            if (hiddenLvl != null && node.level > hiddenLvl) false else {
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
fun AudioVoiceNotesDialog(
    clips: List<AudioClipItem>,
    isRecording: Boolean,
    recordingSeconds: Int,
    playingClipId: String?,
    onToggleRecord: () -> Unit,
    onPlayToggle: (AudioClipItem) -> Unit,
    onDeleteClip: (AudioClipItem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Voice Notes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onToggleRecord, modifier = Modifier.fillMaxWidth()) {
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
fun PageAppearanceDialog(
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
                        FilterChip(selected = tpl == template, onClick = { template = tpl }, label = { Text(tpl.label) })
                    }
                }
                Text("Paper Tone", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaperColor.entries.forEach { c ->
                        FilterChip(selected = c == paperColor, onClick = { paperColor = c }, label = { Text(c.label) })
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onApply(template, paperColor) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun StylusSettingsDialog(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel,
    onOpenToolbarCustomizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val cfg = uiState.config
    val tel = uiState.stylusTelemetry
    var liveTestPressure by remember { mutableFloatStateOf(0f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stylus & Gesture Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Hardware Telemetry & Pressure Test Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val shownPressure = if (liveTestPressure > 0f) liveTestPressure else tel.pressure
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Analog Pressure Tester", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "${(shownPressure * 100).roundToInt()}% · Tilt ${tel.tiltDegrees.roundToInt()}°",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { shownPressure.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                .pointerInteropFilter { ev ->
                                    when (ev.actionMasked) {
                                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                            liveTestPressure = ev.pressure.coerceIn(0f, 1f)
                                            viewModel.updateStylusTelemetry(ev.pressure, Math.toDegrees(ev.getAxisValue(MotionEvent.AXIS_TILT).toDouble()).toFloat())
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> liveTestPressure = 0f
                                    }
                                    true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.TouchApp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text("Press stylus tip here to test live pressure", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "Button signal: ${tel.lastButtonSignal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("Pressure Response Curve (Fountain Pen)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PressureSensitivity.entries.forEach { sens ->
                        FilterChip(
                            selected = cfg.pressureSensitivity == sens,
                            onClick = { viewModel.setPressureSensitivity(sens) },
                            label = { Text(sens.label, fontSize = 12.sp) }
                        )
                    }
                }

                HorizontalDivider()
                Text("Stylus Side Button Gestures", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)

                StylusGestureActionDropdown(
                    label = "Single Click",
                    current = cfg.stylusButtonClickAction,
                    options = StylusButtonAction.entries.filter { it !in listOf(StylusButtonAction.ERASER, StylusButtonAction.LASSO, StylusButtonAction.HOLD_PAN) },
                    onSelected = { viewModel.setStylusButtonClickAction(it) }
                )
                StylusGestureActionDropdown(
                    label = "Double Click",
                    current = cfg.stylusButtonDoubleClickAction,
                    options = StylusButtonAction.entries.filter { it !in listOf(StylusButtonAction.ERASER, StylusButtonAction.LASSO, StylusButtonAction.HOLD_PAN) },
                    onSelected = { viewModel.setStylusButtonDoubleClickAction(it) }
                )
                StylusGestureActionDropdown(
                    label = "Press & Hold",
                    current = cfg.stylusButtonAction,
                    options = StylusButtonAction.entries,
                    onSelected = { viewModel.setStylusButtonAction(it) }
                )
                Text(
                    "Note: SlateNote handles stylus button events inside the app. If your device's system stylus menu intercepts clicks before they reach apps, disable system stylus shortcuts in Android Settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                SettingsToggleRow(
                    title = "Stylus-Only Drawing (Palm Rejection)",
                    subtitle = "Fingers scroll and zoom cleanly; palm touches are ignored while a stylus hovers or writes.",
                    checked = cfg.stylusOnlyMode,
                    onCheckedChange = { viewModel.toggleStylusOnlyMode() }
                )
                SettingsToggleRow(
                    title = "Lock Zoom Aspect",
                    subtitle = "Freeze current zoom ratio and prevent accidental pinch-zoom while writing.",
                    checked = cfg.zoomLocked,
                    onCheckedChange = { viewModel.setZoomLocked(it) }
                )
                SettingsToggleRow(
                    title = "Draw & Hold Shape Snapping",
                    subtitle = "Pause briefly after drawing to snap lines, circles, boxes & triangles.",
                    checked = cfg.drawAndHoldShapes,
                    onCheckedChange = { viewModel.setDrawAndHoldShapes(it) }
                )
                SettingsToggleRow(
                    title = "Scribble to Erase",
                    subtitle = "Scribble back and forth over existing strokes with your stylus to erase.",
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
                    title = "Show Stylus Hover Ring",
                    subtitle = "Preview the nib and eraser circle while hovering a stylus.",
                    checked = cfg.showHoverCursor,
                    onCheckedChange = { viewModel.setShowHoverCursor(it) }
                )

                OutlinedButton(onClick = onOpenToolbarCustomizer, modifier = Modifier.fillMaxWidth()) {
                    Text("Customize Stylus Toolbar Tools")
                }

                HorizontalDivider()
                AppVersionAndUpdatesSection(uiState = uiState, viewModel = viewModel)
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun AppSettingsAndUpdatesDialog(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Settings & Updates") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsToggleRow(
                    title = "Stylus-Only Drawing (Palm Rejection)",
                    subtitle = "Fingers scroll and zoom cleanly; palm touches are ignored while a stylus hovers or writes.",
                    checked = uiState.config.stylusOnlyMode,
                    onCheckedChange = { viewModel.toggleStylusOnlyMode() }
                )
                HorizontalDivider()
                AppVersionAndUpdatesSection(uiState = uiState, viewModel = viewModel)
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun AppVersionAndUpdatesSection(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val cfg = uiState.config
    val upd = uiState.updateUiState
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Update, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Version & Auto-Update", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        SettingsToggleRow(
            title = "Auto-Check Daily on Launch",
            subtitle = "Prompt once a day on first launch when a newer GitHub release is available.",
            checked = cfg.autoCheckUpdates,
            onCheckedChange = { viewModel.setAutoCheckUpdates(it) }
        )

        val statusText = upd.errorMessage ?: upd.lastStatusSummary
        if (!statusText.isNullOrBlank()) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (upd.errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (!cfg.lastUpdateCheckDate.isNullOrBlank()) {
            Text(
                text = "Last checked: ${cfg.lastUpdateCheckDate}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = { viewModel.checkForUpdatesManually() },
            enabled = !upd.isChecking,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (upd.isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Checking GitHub...")
            } else {
                Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Check for Updates")
            }
        }
    }
}

@Composable
fun AppUpdateAvailableDialog(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val upd = uiState.updateUiState
    val release = upd.availableRelease ?: return
    val context = LocalContext.current
    val readyApk = upd.downloadedApkFile?.exists() == true

    AlertDialog(
        onDismissRequest = { if (!upd.isDownloading) viewModel.dismissUpdateDialog() },
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = "App Update",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Update Available · ${release.tagName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Current: v${BuildConfig.VERSION_NAME}  ->  New: ${release.tagName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (release.apkSizeBytes > 0L) {
                        Text(
                            text = formatUpdateApkMb(release.apkSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = release.releaseNotes.ifBlank { "A newer SlateNote release is ready on GitHub." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (upd.isDownloading) {
                    val prog = upd.downloadProgress
                    if (prog != null) {
                        LinearProgressIndicator(
                            progress = { prog.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                        Text(
                            text = "Downloading update... ${(prog * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape))
                        Text(
                            text = "Downloading update...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (upd.needsInstallPermission) {
                    Text(
                        text = "Permission needed: enable 'Allow from this source' in Android Settings, then tap Install Update.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                upd.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.downloadAndInstallUpdate(context) },
                enabled = !upd.isDownloading
            ) {
                Text(
                    when {
                        upd.isDownloading -> "Downloading..."
                        readyApk -> "Install Update"
                        release.apkDownloadUrl == null -> "Open GitHub"
                        else -> "Download & Install"
                    }
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { viewModel.skipCurrentUpdate() },
                    enabled = !upd.isDownloading
                ) {
                    Text("Skip")
                }
                TextButton(
                    onClick = { viewModel.dismissUpdateDialog() },
                    enabled = !upd.isDownloading
                ) {
                    Text("Later")
                }
            }
        }
    )
}

private fun formatUpdateApkMb(bytes: Long): String {
    val tenths = ((bytes * 10L) / (1024L * 1024L)).coerceAtLeast(1L)
    return "${tenths / 10}.${tenths % 10} MB"
}

@Composable
private fun StylusGestureActionDropdown(
    label: String,
    current: StylusButtonAction,
    options: List<StylusButtonAction>,
    onSelected: (StylusButtonAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(current.label, fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { act ->
                    DropdownMenuItem(
                        text = { Text(act.label, fontWeight = if (act == current) FontWeight.Bold else FontWeight.Normal) },
                        onClick = { expanded = false; onSelected(act) }
                    )
                }
            }
        }
    }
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
fun ToolbarCustomizerDialog(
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
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
fun PageThumbnailsDialog(
    notebookId: String,
    pages: List<NotePageData>,
    currentIndex: Int,
    viewModel: SlateNoteViewModel,
    onDismiss: () -> Unit,
    onSelectPage: (Int) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pages (${pages.size})", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.addPage(insertAfterCurrent = false) }) {
                            Icon(Icons.AutoMirrored.Filled.NoteAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Page")
                        }
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 180.dp),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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
        page.id, page.strokes.size, page.template, page.paperColor,
        page.textBoxes.size, page.stickers.size, page.tapes.size
    ) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(
        page.id, page.strokes.size, page.template, page.paperColor,
        page.textBoxes.size, page.stickers.size, page.tapes.size
    ) {
        thumbBitmap = withContext(Dispatchers.IO) {
            val scale = 0.24f
            val w = (page.width * scale).roundToInt().coerceAtLeast(160)
            val h = (page.height * scale).roundToInt().coerceAtLeast(160)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.scale(scale, scale)
            val pdfBg = if (page.pdfFileName != null && page.pdfPageIndex != null) {
                PdfDocumentController.renderPdfPageBitmap(viewModel.repository.assetFile(notebookId, page.pdfFileName), page.pdfPageIndex, w, h)
            } else null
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
            bmp
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().border(
            width = if (isCurrent) 2.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            shape = RoundedCornerShape(14.dp)
        ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(page.width / page.height)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(page.paperColor.argb))
                    .clickable(onClick = onSelect)
            ) {
                thumbBitmap?.let { bmp ->
                    Image(bmp.asImageBitmap(), "Page ${index + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                if (page.bookmarked) {
                    Icon(
                        Icons.Default.Bookmark,
                        contentDescription = "Bookmarked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Page ${index + 1}", style = MaterialTheme.typography.labelMedium)
                Row {
                    IconButton(onClick = { viewModel.movePage(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.ArrowUpward, "Move up", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { viewModel.movePage(index, index + 1) }, enabled = index < total - 1, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.ArrowDownward, "Move down", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { viewModel.duplicatePage(index) }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.ContentCopy, "Duplicate", modifier = Modifier.size(16.dp))
                    }
                    if (total > 1) {
                        IconButton(onClick = { viewModel.deletePage(index) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
