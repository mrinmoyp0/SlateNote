package com.slatenote.app.ui.editor

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.slatenote.app.ink.MathExpressionEvaluator
import com.slatenote.app.model.TextBlockType
import com.slatenote.app.model.TextDocBlock
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.theme.auroraGlassSurface
import kotlinx.coroutines.launch

/**
 * Goodnotes-style block-based Text Document editor with Android native Stylus Handwriting
 * support, checklists, headings, callouts, code blocks, inline images, math evaluation, and
 * PDF/Markdown export.
 */
@Composable
fun TextDocumentScreen(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val notebook = uiState.openNotebook ?: return
    val page = uiState.currentPage ?: return
    val blocks = page.textBlocks.ifEmpty {
        listOf(TextDocBlock(type = TextBlockType.H1, text = notebook.title))
    }

    var focusedBlockId by remember { mutableStateOf(blocks.firstOrNull()?.id) }
    var showExportMenu by remember { mutableStateOf(false) }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportNotebookPdfToUri(context, uri)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = viewModel.importImageFromUriForOpenNotebook(context, uri)
                if (imported != null) {
                    val imgBlock = TextDocBlock(type = TextBlockType.BODY, text = "", imageFileName = imported.first)
                    viewModel.updateTextDocBlocks(blocks + imgBlock)
                    focusedBlockId = imgBlock.id
                }
            }
        }
    }

    BackHandler { viewModel.closeNotebook() }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .auroraGlassSurface(RoundedCornerShape(22.dp), darkGlass = true)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.closeNotebook() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Library")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(notebook.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Text Document · ${blocks.size} blocks · Stylus Handwriting Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(onClick = {
                    val newBlock = TextDocBlock(type = TextBlockType.BODY, text = "")
                    viewModel.updateTextDocBlocks(blocks + newBlock)
                    focusedBlockId = newBlock.id
                }) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Block")
                }

                IconButton(onClick = {
                    imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Default.Image, contentDescription = "Insert Image")
                }

                Box {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Export")
                    }
                    DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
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
                            text = { Text("Share Markdown") },
                            onClick = { showExportMenu = false; viewModel.shareTextDocumentMarkdown(context) }
                        )
                    }
                }
            }
        }

        // Block Type Formatting Bar
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .auroraGlassSurface(RoundedCornerShape(20.dp), darkGlass = false)
        ) {
            val focusedIdx = blocks.indexOfFirst { it.id == focusedBlockId }.coerceAtLeast(0)
            val focusedBlock = blocks.getOrNull(focusedIdx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextBlockType.entries.forEach { t ->
                    FilterChip(
                        selected = focusedBlock?.type == t,
                        onClick = {
                            if (focusedBlock != null) {
                                val next = blocks.toMutableList().apply {
                                    set(focusedIdx, focusedBlock.copy(type = t))
                                }
                                viewModel.updateTextDocBlocks(next)
                            }
                        },
                        label = { Text(t.label, fontSize = 12.sp) }
                    )
                }

                IconButton(
                    onClick = {
                        if (focusedIdx > 0) {
                            val next = blocks.toMutableList().apply {
                                val b = removeAt(focusedIdx)
                                add(focusedIdx - 1, b)
                            }
                            viewModel.updateTextDocBlocks(next)
                        }
                    },
                    enabled = focusedIdx > 0
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move Block Up")
                }
                IconButton(
                    onClick = {
                        if (focusedIdx < blocks.lastIndex) {
                            val next = blocks.toMutableList().apply {
                                val b = removeAt(focusedIdx)
                                add(focusedIdx + 1, b)
                            }
                            viewModel.updateTextDocBlocks(next)
                        }
                    },
                    enabled = focusedIdx < blocks.lastIndex
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move Block Down")
                }
                IconButton(
                    onClick = {
                        if (blocks.size > 1 && focusedBlock != null) {
                            val next = blocks.toMutableList().apply { removeAt(focusedIdx) }
                            viewModel.updateTextDocBlocks(next)
                            focusedBlockId = next.getOrNull((focusedIdx - 1).coerceAtLeast(0))?.id
                        }
                    },
                    enabled = blocks.size > 1
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Block")
                }
            }
        }

        // Centered Glass/Slate Paper Sheet for Structured Writing
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .auroraGlassSurface(RoundedCornerShape(24.dp), darkGlass = true),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 10.dp,
                color = Color.Transparent
            ) {
                var numCounter = 1
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(blocks, key = { _, b -> b.id }) { index, block ->
                        val displayNum = if (block.type == TextBlockType.NUMBERED) {
                            // Count contiguous numbered blocks before index
                            var count = 1
                            var k = index - 1
                            while (k >= 0 && blocks[k].type == TextBlockType.NUMBERED) {
                                count++; k--
                            }
                            count
                        } else {
                            numCounter = 1
                            0
                        }

                        val mathPreview = remember(block.text) {
                            val lastLine = block.text.lines().lastOrNull()?.trim().orEmpty()
                            if (lastLine.endsWith("=")) MathExpressionEvaluator.evaluateFormatted(lastLine) else null
                        }

                        val containerColor = when (block.type) {
                            TextBlockType.CALLOUT -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            TextBlockType.CODE -> MaterialTheme.colorScheme.surfaceVariant
                            else -> Color.Transparent
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(containerColor)
                                .clickable { focusedBlockId = block.id }
                                .padding(
                                    horizontal = if (containerColor != Color.Transparent) 14.dp else 4.dp,
                                    vertical = if (containerColor != Color.Transparent) 10.dp else 4.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when (block.type) {
                                TextBlockType.BULLET -> Text("•  ", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                TextBlockType.NUMBERED -> Text("$displayNum.  ", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                TextBlockType.CHECKLIST -> Checkbox(
                                    checked = block.checked,
                                    onCheckedChange = { checked ->
                                        val next = blocks.toMutableList().apply {
                                            set(index, block.copy(checked = checked))
                                        }
                                        viewModel.updateTextDocBlocks(next)
                                    }
                                )
                                else -> Unit
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                if (block.imageFileName != null) {
                                    val imgFile = viewModel.repository.assetFile(notebook.id, block.imageFileName)
                                    val bmp = remember(imgFile.absolutePath) {
                                        if (imgFile.exists()) BitmapFactory.decodeFile(imgFile.absolutePath) else null
                                    }
                                    bmp?.let {
                                        Image(
                                            bitmap = it.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 360.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                    }
                                }

                                val textStyle = TextStyle(
                                    color = if (block.type == TextBlockType.CHECKLIST && block.checked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    fontSize = when (block.type) {
                                        TextBlockType.H1 -> 28.sp
                                        TextBlockType.H2 -> 22.sp
                                        TextBlockType.H3 -> 18.sp
                                        TextBlockType.CODE -> 14.sp
                                        else -> 16.sp
                                    },
                                    fontWeight = when (block.type) {
                                        TextBlockType.H1, TextBlockType.H2, TextBlockType.H3 -> FontWeight.Bold
                                        else -> FontWeight.Normal
                                    },
                                    fontFamily = if (block.type == TextBlockType.CODE) FontFamily.Monospace else FontFamily.Default,
                                    textDecoration = if (block.type == TextBlockType.CHECKLIST && block.checked) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    }
                                )

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (block.text.isEmpty() && block.imageFileName == null) {
                                        Text(
                                            text = if (block.type == TextBlockType.H1) "Title..." else "Type or handwrite with Moto Pen...",
                                            style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                        )
                                    }
                                    BasicTextField(
                                        value = block.text,
                                        onValueChange = { updated ->
                                            focusedBlockId = block.id
                                            val next = blocks.toMutableList().apply {
                                                set(index, block.copy(text = updated))
                                            }
                                            viewModel.updateTextDocBlocks(next)
                                        },
                                        textStyle = textStyle,
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (mathPreview != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .clickable {
                                            val next = blocks.toMutableList().apply {
                                                set(index, block.copy(text = "${block.text.trimEnd()} $mathPreview"))
                                            }
                                            viewModel.updateTextDocBlocks(next)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Calculate, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("= $mathPreview", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
