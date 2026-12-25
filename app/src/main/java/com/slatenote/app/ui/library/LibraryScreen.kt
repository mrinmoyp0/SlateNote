package com.slatenote.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.FolderItem
import com.slatenote.app.model.LibraryDestination
import com.slatenote.app.model.LibraryFilterTab
import com.slatenote.app.model.LibrarySortOrder
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.RecentNotePreview
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.theme.AuroraDropletLogo
import com.slatenote.app.ui.theme.AuroraFloatingOrb
import com.slatenote.app.ui.theme.AuroraPalette
import com.slatenote.app.ui.theme.GlassCircleButton
import com.slatenote.app.ui.theme.auroraGlassSurface
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FOLDER_COLORS = listOf(
    0xFF38BDF8L,
    0xFF60A5FAL,
    0xFF2DD4BFL,
    0xFFFBBF24L,
    0xFFF87171L,
    0xFFA78BFAL,
    0xFFF472B6L,
    0xFF94A3B8L
)

@Composable
fun LibraryScreen(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var newDocInitialKind by remember { mutableStateOf(DocumentKind.NOTEBOOK) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showCreateOrbMenu by remember { mutableStateOf(false) }
    var showSettingsMenu by remember { mutableStateOf(false) }
    var renameNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var editFolderTarget by remember { mutableStateOf<FolderItem?>(null) }
    var moveNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }

    val pdfImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importPdfFromUri(context, uri)
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportBackupZipToUri(context, uri)
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importBackupZipFromUri(context, uri)
    }

    val currentFolder = uiState.library.folders.find { it.id == uiState.currentFolderId }

    val childFolders = remember(
        uiState.library.folders,
        uiState.currentFolderId,
        uiState.destination,
        uiState.searchQuery,
        uiState.filterTab
    ) {
        if (uiState.destination == LibraryDestination.ALL_DOCUMENTS &&
            uiState.searchQuery.isBlank() &&
            uiState.filterTab == LibraryFilterTab.ALL
        ) {
            uiState.library.folders
                .filter { it.parentId == uiState.currentFolderId }
                .sortedBy { it.name.lowercase() }
        } else {
            emptyList()
        }
    }

    val visibleNotebooks = remember(
        uiState.library.notebooks,
        uiState.destination,
        uiState.filterTab,
        uiState.currentFolderId,
        uiState.sortOrder,
        uiState.searchQuery,
        uiState.searchMatchedNotebookIds
    ) {
        val base = when (uiState.destination) {
            LibraryDestination.TRASH -> uiState.library.notebooks.filter { it.trashed }
            LibraryDestination.FAVORITES -> uiState.library.notebooks.filter { !it.trashed && it.starred }
            LibraryDestination.ALL_DOCUMENTS -> {
                val activePool = if (uiState.searchQuery.isNotBlank()) {
                    uiState.library.notebooks.filter { nb ->
                        !nb.trashed && (
                            nb.title.contains(uiState.searchQuery, ignoreCase = true) ||
                                nb.id in uiState.searchMatchedNotebookIds
                            )
                    }
                } else {
                    uiState.library.notebooks.filter { !it.trashed && it.folderId == uiState.currentFolderId }
                }

                when (uiState.filterTab) {
                    LibraryFilterTab.ALL,
                    LibraryFilterTab.RECENT -> activePool
                    LibraryFilterTab.FAVORITES -> activePool.filter { it.starred }
                    LibraryFilterTab.BOARDS -> activePool.filter { it.documentKind == DocumentKind.WHITEBOARD }
                    LibraryFilterTab.DOCS -> activePool.filter { it.documentKind == DocumentKind.TEXT_DOCUMENT }
                }
            }
        }
        val order = if (uiState.filterTab == LibraryFilterTab.RECENT) LibrarySortOrder.RECENT else uiState.sortOrder
        when (order) {
            LibrarySortOrder.RECENT -> base.sortedByDescending { it.updatedAt }
            LibrarySortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySortOrder.CREATED -> base.sortedByDescending { it.createdAt }
        }
    }

    val recentHighlights = remember(uiState.library.notebooks) {
        uiState.library.notebooks
            .filter { !it.trashed }
            .sortedByDescending { it.updatedAt }
            .take(6)
    }

    val activeSelection = isSelectionMode || uiState.selectedLibraryNotebookIds.isNotEmpty()
    val totalActiveCount = uiState.library.notebooks.count { !it.trashed }
    val totalActivePages = uiState.library.notebooks.filter { !it.trashed }.sumOf { it.pageIds.size.coerceAtLeast(1) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 780.dp

        val sidebarContent: @Composable () -> Unit = {
            LibrarySidebar(
                uiState = uiState,
                totalActiveCount = totalActiveCount,
                onSelectDestination = { dest ->
                    isSelectionMode = false
                    viewModel.setDestination(dest)
                    scope.launch { drawerState.close() }
                },
                onSelectFilterTab = { tab ->
                    isSelectionMode = false
                    viewModel.openFolder(null)
                    viewModel.setFilterTab(tab)
                    scope.launch { drawerState.close() }
                },
                onSelectFolder = { fid ->
                    isSelectionMode = false
                    viewModel.setFilterTab(LibraryFilterTab.ALL)
                    viewModel.openFolder(fid)
                    scope.launch { drawerState.close() }
                },
                onNewFolder = { showNewFolderDialog = true },
                onExportBackup = { backupExportLauncher.launch("SlateNote_Backup.zip") },
                onImportBackup = { backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }
            )
        }

        val mainStudioContent: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Bar: Wide Frosted Pill Search + Circular Glass Utility Cluster
                    LibraryTopUtilityRow(
                        isWideTablet = isWideTablet,
                        uiState = uiState,
                        activeSelection = activeSelection,
                        showSettingsMenu = showSettingsMenu,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onSearchChanged = { viewModel.updateSearchQuery(it) },
                        onSortChanged = { viewModel.setSortOrder(it) },
                        onToggleGrid = { viewModel.toggleGridView() },
                        onToggleSelectMode = {
                            if (activeSelection) {
                                isSelectionMode = false
                                viewModel.clearLibrarySelection()
                            } else {
                                isSelectionMode = true
                            }
                        },
                        onToggleSettingsMenu = { showSettingsMenu = !showSettingsMenu },
                        onDismissSettingsMenu = { showSettingsMenu = false },
                        onExportBackup = { showSettingsMenu = false; backupExportLauncher.launch("SlateNote_Backup.zip") },
                        onImportBackup = { showSettingsMenu = false; backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        onImportPdf = { showSettingsMenu = false; pdfImportLauncher.launch(arrayOf("application/pdf")) },
                        onNewFolder = { showSettingsMenu = false; showNewFolderDialog = true }
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 182.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 10.dp, end = 20.dp, top = 6.dp, bottom = 92.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // 1. Hero Library Header + Quick Action Cluster + Segmented Glass Filter
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LibraryHeroHeader(
                                uiState = uiState,
                                currentFolder = currentFolder,
                                totalNotebooks = totalActiveCount,
                                totalPages = totalActivePages,
                                activeSelection = activeSelection,
                                onNavigateUp = { viewModel.openFolder(currentFolder?.parentId) },
                                onQuickNote = { viewModel.quickCreateNote() },
                                onSelectFilterTab = { viewModel.setFilterTab(it) },
                                onBatchMove = { showBatchMoveDialog = true },
                                onBatchTrash = {
                                    viewModel.batchTrashSelectedNotebooks()
                                    isSelectionMode = false
                                },
                                onBatchDeleteForever = {
                                    viewModel.batchDeleteSelectedForever()
                                    isSelectionMode = false
                                },
                                onToggleSelectDone = {
                                    isSelectionMode = false
                                    viewModel.clearLibrarySelection()
                                },
                                onEmptyTrash = { confirmEmptyTrash = true }
                            )
                        }

                        // 2. Folder Chips Strip (when nested inside a root/parent folder)
                        if (childFolders.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    items(childFolders, key = { it.id }) { folder ->
                                        val count = uiState.library.notebooks.count { !it.trashed && it.folderId == folder.id }
                                        FolderGlassCard(
                                            folder = folder,
                                            notebookCount = count,
                                            onOpen = { viewModel.openFolder(folder.id) },
                                            onEdit = { editFolderTarget = folder },
                                            onDelete = { viewModel.deleteFolder(folder.id) }
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Section Label ("Notebooks" / "Trash" / "Favorites" / "Search Results")
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        uiState.searchQuery.isNotBlank() -> "Matching Notes"
                                        uiState.destination == LibraryDestination.TRASH -> "Trash"
                                        uiState.destination == LibraryDestination.FAVORITES -> "Favorite Notebooks"
                                        uiState.filterTab == LibraryFilterTab.BOARDS -> "Infinite Whiteboards"
                                        uiState.filterTab == LibraryFilterTab.DOCS -> "Text Documents"
                                        else -> "Notebooks"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 17.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "${visibleNotebooks.size} item${if (visibleNotebooks.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                            }
                        }

                        // 4. Empty state OR Grid/List Showcase
                        if (visibleNotebooks.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                EmptyLibraryView(
                                    destination = uiState.destination,
                                    isSearching = uiState.searchQuery.isNotBlank(),
                                    onCreateNotebook = {
                                        newDocInitialKind = DocumentKind.NOTEBOOK
                                        showNewNotebookDialog = true
                                    },
                                    onCreateWhiteboard = { viewModel.quickCreateWhiteboard() },
                                    onImportPdf = { pdfImportLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                        } else if (uiState.isGridView) {
                            items(visibleNotebooks, key = { it.id }) { nb ->
                                val selected = nb.id in uiState.selectedLibraryNotebookIds
                                NotebookGlassGridCard(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    selectionMode = activeSelection,
                                    isSelected = selected,
                                    onOpen = {
                                        if (activeSelection) viewModel.toggleLibrarySelection(nb.id)
                                        else if (!nb.trashed) viewModel.openNotebook(nb.id)
                                    },
                                    onLongPress = {
                                        isSelectionMode = true
                                        viewModel.toggleLibrarySelection(nb.id)
                                    },
                                    onToggleStar = { viewModel.toggleStarNotebook(nb.id) },
                                    onRename = { renameNotebookTarget = nb },
                                    onDuplicate = { viewModel.duplicateNotebook(nb.id) },
                                    onMove = { moveNotebookTarget = nb },
                                    onSharePdf = { viewModel.shareNotebookPdf(context, nb) },
                                    onTrash = { viewModel.trashNotebook(nb.id) },
                                    onRestore = { viewModel.restoreNotebook(nb.id) },
                                    onDeleteForever = { viewModel.deleteNotebookPermanently(nb.id) }
                                )
                            }
                        } else {
                            items(
                                items = visibleNotebooks,
                                key = { it.id },
                                span = { GridItemSpan(maxLineSpan) }
                            ) { nb ->
                                val selected = nb.id in uiState.selectedLibraryNotebookIds
                                NotebookListRow(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    selectionMode = activeSelection,
                                    isSelected = selected,
                                    onOpen = {
                                        if (activeSelection) viewModel.toggleLibrarySelection(nb.id)
                                        else if (!nb.trashed) viewModel.openNotebook(nb.id)
                                    },
                                    onToggleStar = { viewModel.toggleStarNotebook(nb.id) },
                                    onRename = { renameNotebookTarget = nb },
                                    onDuplicate = { viewModel.duplicateNotebook(nb.id) },
                                    onMove = { moveNotebookTarget = nb },
                                    onSharePdf = { viewModel.shareNotebookPdf(context, nb) },
                                    onTrash = { viewModel.trashNotebook(nb.id) },
                                    onRestore = { viewModel.restoreNotebook(nb.id) },
                                    onDeleteForever = { viewModel.deleteNotebookPermanently(nb.id) }
                                )
                            }
                        }

                        // 5. "Recent Notes" Bottom Rich Glass Preview Strip (matching reference layout!)
                        if (uiState.destination != LibraryDestination.TRASH &&
                            uiState.searchQuery.isBlank() &&
                            recentHighlights.isNotEmpty()
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Recent Notes",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontSize = 17.sp,
                                        color = Color.White
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(recentHighlights, key = { "recent_${it.id}" }) { nb ->
                                            RecentNoteGlassCard(
                                                notebook = nb,
                                                preview = uiState.recentPreviews[nb.id],
                                                onClick = { viewModel.openNotebook(nb.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom-Right Glowing Aurora Create Orb FAB
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 22.dp, bottom = 18.dp)
                ) {
                    AuroraFloatingOrb(onClick = { showCreateOrbMenu = true })
                    DropdownMenu(
                        expanded = showCreateOrbMenu,
                        onDismissRequest = { showCreateOrbMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Notebook") },
                            leadingIcon = { Icon(Icons.Default.AutoStories, null, tint = Color(0xFF67E8F9)) },
                            onClick = {
                                showCreateOrbMenu = false
                                newDocInitialKind = DocumentKind.NOTEBOOK
                                showNewNotebookDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Quick Ink Note") },
                            leadingIcon = { Icon(Icons.Default.Bolt, null, tint = Color(0xFFFBBF24)) },
                            onClick = { showCreateOrbMenu = false; viewModel.quickCreateNote() }
                        )
                        DropdownMenuItem(
                            text = { Text("Infinite Whiteboard") },
                            leadingIcon = { Icon(Icons.Default.Dashboard, null, tint = Color(0xFF2DD4BF)) },
                            onClick = { showCreateOrbMenu = false; viewModel.quickCreateWhiteboard() }
                        )
                        DropdownMenuItem(
                            text = { Text("Rich Text Document") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Article, null, tint = Color(0xFFA78BFA)) },
                            onClick = { showCreateOrbMenu = false; viewModel.quickCreateTextDocument() }
                        )
                        DropdownMenuItem(
                            text = { Text("Import PDF") },
                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFF87171)) },
                            onClick = { showCreateOrbMenu = false; pdfImportLauncher.launch(arrayOf("application/pdf")) }
                        )
                    }
                }
            }
        }

        if (isWideTablet) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(232.dp)
                        .fillMaxHeight()
                ) {
                    sidebarContent()
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainStudioContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(276.dp).padding(10.dp),
                        drawerContainerColor = Color.Transparent
                    ) {
                        sidebarContent()
                    }
                }
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
                    mainStudioContent()
                }
            }
        }
    }

    if (showNewNotebookDialog) {
        NewNotebookDialog(
            initialKind = newDocInitialKind,
            onDismiss = { showNewNotebookDialog = false },
            onCreate = { title, kind, flowMode, cover, template, color, size ->
                showNewNotebookDialog = false
                viewModel.createAndOpenNotebook(title, kind, flowMode, cover, template, color, size)
            }
        )
    }

    if (showNewFolderDialog) {
        FolderEditorDialog(
            title = "New Folder",
            initialName = "",
            initialColor = FOLDER_COLORS.first(),
            confirmLabel = "Create",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name, color ->
                showNewFolderDialog = false
                viewModel.createFolder(name, color)
            }
        )
    }

    editFolderTarget?.let { target ->
        FolderEditorDialog(
            title = "Edit Folder",
            initialName = target.name,
            initialColor = target.colorArgb,
            confirmLabel = "Save",
            onDismiss = { editFolderTarget = null },
            onConfirm = { name, color ->
                editFolderTarget = null
                viewModel.updateFolder(target.id, name, color)
            }
        )
    }

    renameNotebookTarget?.let { target ->
        TextPromptDialog(
            title = "Rename Document",
            initialValue = target.title,
            label = "Title",
            confirmLabel = "Save",
            onDismiss = { renameNotebookTarget = null },
            onConfirm = { name ->
                renameNotebookTarget = null
                viewModel.renameNotebook(target.id, name)
            }
        )
    }

    moveNotebookTarget?.let { target ->
        MoveNotebookDialog(
            title = "Move \"${target.title}\"",
            folders = uiState.library.folders,
            onDismiss = { moveNotebookTarget = null },
            onMove = { folderId ->
                moveNotebookTarget = null
                viewModel.moveNotebookToFolder(target.id, folderId)
            }
        )
    }

    if (showBatchMoveDialog) {
        MoveNotebookDialog(
            title = "Move ${uiState.selectedLibraryNotebookIds.size} Selected Item(s)",
            folders = uiState.library.folders,
            onDismiss = { showBatchMoveDialog = false },
            onMove = { folderId ->
                showBatchMoveDialog = false
                viewModel.batchMoveSelectedNotebooks(folderId)
                isSelectionMode = false
            }
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text("Empty Trash?") },
            text = { Text("All notebooks in Trash will be permanently deleted.") },
            confirmButton = {
                Button(onClick = { confirmEmptyTrash = false; viewModel.emptyTrash() }) { Text("Empty Trash") }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LibrarySidebar(
    uiState: SlateNoteUiState,
    totalActiveCount: Int,
    onSelectDestination: (LibraryDestination) -> Unit,
    onSelectFilterTab: (LibraryFilterTab) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onNewFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .auroraGlassSurface(shape = RoundedCornerShape(26.dp), darkGlass = false)
            .padding(horizontal = 14.dp, vertical = 18.dp)
    ) {
        // Brand Logo + Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            AuroraDropletLogo(modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = "SlateNote",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                letterSpacing = (-0.3).sp
            )
        }

        Spacer(Modifier.height(18.dp))

        val isAllRoot = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == null
        SidebarGlassItem(
            label = "All Notes",
            icon = Icons.Default.Description,
            selected = isAllRoot && uiState.filterTab == LibraryFilterTab.ALL,
            onClick = { onSelectFilterTab(LibraryFilterTab.ALL) }
        )
        SidebarGlassItem(
            label = "Notebooks",
            icon = Icons.Default.AutoStories,
            selected = isAllRoot && uiState.filterTab == LibraryFilterTab.RECENT,
            onClick = { onSelectFilterTab(LibraryFilterTab.RECENT) }
        )
        SidebarGlassItem(
            label = "Favorites",
            icon = Icons.Default.Star,
            selected = uiState.destination == LibraryDestination.FAVORITES || uiState.filterTab == LibraryFilterTab.FAVORITES,
            onClick = { onSelectDestination(LibraryDestination.FAVORITES) }
        )
        SidebarGlassItem(
            label = "Boards",
            icon = Icons.Default.Dashboard,
            selected = isAllRoot && uiState.filterTab == LibraryFilterTab.BOARDS,
            onClick = { onSelectFilterTab(LibraryFilterTab.BOARDS) }
        )
        SidebarGlassItem(
            label = "Trash",
            icon = Icons.Default.Delete,
            selected = uiState.destination == LibraryDestination.TRASH,
            onClick = { onSelectDestination(LibraryDestination.TRASH) }
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            color = Color.White.copy(alpha = 0.14f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FOLDERS",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                color = Color.White.copy(alpha = 0.56f)
            )
            IconButton(onClick = onNewFolder, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Default.CreateNewFolder,
                    contentDescription = "New Folder",
                    tint = Color(0xFF67E8F9),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            uiState.library.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                val selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == folder.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .then(
                            if (selected) {
                                Modifier.auroraGlassSurface(RoundedCornerShape(14.dp), highlighted = true)
                            } else {
                                Modifier.clip(RoundedCornerShape(14.dp))
                            }
                        )
                        .clickable { onSelectFolder(folder.id) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(folder.colorArgb))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = folder.name,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = Color.White.copy(alpha = if (selected) 1f else 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            color = Color.White.copy(alpha = 0.14f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .auroraGlassSurface(RoundedCornerShape(12.dp), darkGlass = false)
                    .clickable(onClick = onExportBackup)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Archive, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Backup", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.9f))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .auroraGlassSurface(RoundedCornerShape(12.dp), darkGlass = false)
                    .clickable(onClick = onImportBackup)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Unarchive, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore", fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.9f))
            }
        }

        Spacer(Modifier.height(12.dp))

        // Live Storage Usage Meter (real disk footprint + note count)
        val mbText = formatStorageMb(uiState.storageUsedBytes)
        Text(
            text = "$totalActiveCount note${if (totalActiveCount == 1) "" else "s"} · $mbText",
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(6.dp))
        val progress = (uiState.storageUsedBytes.toFloat() / (50f * 1024f * 1024f)).coerceIn(0.06f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF38BDF8), Color(0xFF67E8F9))
                        )
                    )
            )
        }
    }
}

@Composable
private fun SidebarGlassItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(
                if (selected) {
                    Modifier.auroraGlassSurface(RoundedCornerShape(16.dp), highlighted = true)
                } else {
                    Modifier.clip(RoundedCornerShape(16.dp))
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (selected) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.35f))
        )
        Spacer(Modifier.width(9.dp))
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryTopUtilityRow(
    isWideTablet: Boolean,
    uiState: SlateNoteUiState,
    activeSelection: Boolean,
    showSettingsMenu: Boolean,
    onOpenMenu: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSortChanged: (LibrarySortOrder) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSelectMode: () -> Unit,
    onToggleSettingsMenu: () -> Unit,
    onDismissSettingsMenu: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportPdf: () -> Unit,
    onNewFolder: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isWideTablet) {
            GlassCircleButton(onClick = onOpenMenu, size = 42.dp) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // Wide Centered Frosted Search Pill (matches reference top bar)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .auroraGlassSurface(shape = RoundedCornerShape(24.dp), darkGlass = false)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (uiState.searchQuery.isEmpty()) {
                    Text(
                        text = "Search notes, stickers, or notebooks...",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.52f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChanged,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Color(0xFF67E8F9)),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (uiState.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChanged("") }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                }
            }
            Box {
                IconButton(onClick = { sortMenuExpanded = true }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = "Sort", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    LibrarySortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text("Sort: ${order.label}") },
                            onClick = { sortMenuExpanded = false; onSortChanged(order) }
                        )
                    }
                }
            }
        }

        // Right Circular Glass Controls
        GlassCircleButton(onClick = onToggleSelectMode, size = 42.dp, highlighted = activeSelection) {
            Icon(
                imageVector = Icons.Default.Checklist,
                contentDescription = "Multi Select",
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }

        GlassCircleButton(onClick = onToggleGrid, size = 42.dp) {
            Icon(
                imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                contentDescription = "Toggle View",
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }

        Box {
            GlassCircleButton(onClick = onToggleSettingsMenu, size = 42.dp) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Studio Actions",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            DropdownMenu(expanded = showSettingsMenu, onDismissRequest = onDismissSettingsMenu) {
                DropdownMenuItem(
                    text = { Text("Import PDF Document") },
                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, null) },
                    onClick = onImportPdf
                )
                DropdownMenuItem(
                    text = { Text("New Folder") },
                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                    onClick = onNewFolder
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Backup Library (.zip)") },
                    leadingIcon = { Icon(Icons.Default.Archive, null) },
                    onClick = onExportBackup
                )
                DropdownMenuItem(
                    text = { Text("Restore Backup (.zip)") },
                    leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                    onClick = onImportBackup
                )
            }
        }
    }
}

@Composable
private fun LibraryHeroHeader(
    uiState: SlateNoteUiState,
    currentFolder: FolderItem?,
    totalNotebooks: Int,
    totalPages: Int,
    activeSelection: Boolean,
    onNavigateUp: () -> Unit,
    onQuickNote: () -> Unit,
    onSelectFilterTab: (LibraryFilterTab) -> Unit,
    onBatchMove: () -> Unit,
    onBatchTrash: () -> Unit,
    onBatchDeleteForever: () -> Unit,
    onToggleSelectDone: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (currentFolder != null && uiState.destination == LibraryDestination.ALL_DOCUMENTS) {
                    GlassCircleButton(
                        onClick = onNavigateUp,
                        size = 38.dp,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Column {
                    val title = when {
                        activeSelection -> "${uiState.selectedLibraryNotebookIds.size} Selected"
                        uiState.destination == LibraryDestination.TRASH -> "Trash"
                        uiState.destination == LibraryDestination.FAVORITES -> "Favorites"
                        currentFolder != null -> currentFolder.name
                        else -> "My Library"
                    }
                    Text(
                        text = title,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "$totalNotebooks Notebook${if (totalNotebooks == 1) "" else "s"} · $totalPages Page${if (totalPages == 1) "" else "s"}",
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeSelection) {
                    val hasSel = uiState.selectedLibraryNotebookIds.isNotEmpty()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.destination != LibraryDestination.TRASH) {
                            FilledTonalButton(onClick = onBatchMove, enabled = hasSel) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Move")
                            }
                            OutlinedButton(onClick = onBatchTrash, enabled = hasSel) {
                                Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Trash")
                            }
                        } else {
                            OutlinedButton(onClick = onBatchDeleteForever, enabled = hasSel) {
                                Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                        TextButton(onClick = onToggleSelectDone) { Text("Done", color = Color.White) }
                    }
                } else if (uiState.destination == LibraryDestination.TRASH) {
                    Row(
                        modifier = Modifier
                            .auroraGlassSurface(RoundedCornerShape(22.dp), darkGlass = false)
                            .clickable(onClick = onEmptyTrash)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DeleteForever, null, tint = Color(0xFFF87171), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Empty Trash", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    }
                } else {
                    // + Quick Note glass capsule matching top-right reference button
                    Row(
                        modifier = Modifier
                            .auroraGlassSurface(RoundedCornerShape(22.dp), darkGlass = false)
                            .clickable(onClick = onQuickNote)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Quick Note", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    }
                }

                // Segmented Frosted Glass Filter Track (All | Recent | Favorites | Boards | Docs)
                if (uiState.destination != LibraryDestination.TRASH && !activeSelection) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .auroraGlassSurface(shape = RoundedCornerShape(20.dp), darkGlass = false)
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LibraryFilterTab.entries.forEach { tab ->
                            val selected = uiState.filterTab == tab
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (selected) {
                                            Modifier.auroraGlassSurface(RoundedCornerShape(16.dp), highlighted = true)
                                        } else {
                                            Modifier.clip(RoundedCornerShape(16.dp))
                                        }
                                    )
                                    .clickable { onSelectFilterTab(tab) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderGlassCard(
    folder: FolderItem,
    notebookCount: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .width(196.dp)
            .auroraGlassSurface(RoundedCornerShape(18.dp), darkGlass = false)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Folder, contentDescription = null, tint = Color(folder.colorArgb), modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "$notebookCount item${if (notebookCount == 1) "" else "s"}",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Folder Menu", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Rename & Color") }, onClick = { menuOpen = false; onEdit() })
                DropdownMenuItem(
                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotebookGlassGridCard(
    notebook: NotebookSummary,
    isTrash: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onSharePdf: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (isSelected) Modifier.border(2.5.dp, Color(0xFF67E8F9), RoundedCornerShape(20.dp))
                else Modifier
            )
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        NotebookCoverArtwork(
            title = notebook.title,
            coverStyle = notebook.coverStyle,
            documentKind = notebook.documentKind,
            isPdfBacked = notebook.isPdfBacked,
            pageCount = notebook.pageIds.size,
            starred = notebook.starred,
            modifier = Modifier.fillMaxSize()
        )

        if (selectionMode) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = if (isSelected) Color(0xFF67E8F9) else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(24.dp)
            )
        } else {
            // Subtle top-right action strip (Star + Context Menu) integrated smoothly on the glass cover
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTrash) {
                    IconButton(onClick = onToggleStar, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (notebook.starred) Icons.Default.Bookmark else Icons.Default.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (notebook.starred) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Notebook Options",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    NotebookContextMenu(
                        expanded = menuOpen,
                        isTrash = isTrash,
                        onDismiss = { menuOpen = false },
                        onRename = onRename,
                        onDuplicate = onDuplicate,
                        onMove = onMove,
                        onSharePdf = onSharePdf,
                        onTrash = onTrash,
                        onRestore = onRestore,
                        onDeleteForever = onDeleteForever
                    )
                }
            }
        }
    }
}

@Composable
private fun NotebookListRow(
    notebook: NotebookSummary,
    isTrash: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onSharePdf: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .auroraGlassSurface(RoundedCornerShape(18.dp), highlighted = isSelected, darkGlass = false)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(width = 48.dp, height = 58.dp).clip(RoundedCornerShape(10.dp))) {
            NotebookCoverArtwork(
                title = "",
                coverStyle = notebook.coverStyle,
                documentKind = notebook.documentKind,
                isPdfBacked = notebook.isPdfBacked,
                pageCount = notebook.pageIds.size,
                compact = true,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(notebook.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${notebook.documentKind.label} · ${notebook.pageIds.size} pg · Updated ${formatShortDate(notebook.updatedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
        if (selectionMode) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = if (isSelected) Color(0xFF67E8F9) else Color.White.copy(alpha = 0.5f)
            )
        } else if (!isTrash) {
            IconButton(onClick = onToggleStar) {
                Icon(
                    imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (notebook.starred) Color(0xFFFACC15) else Color.White.copy(alpha = 0.7f)
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = Color.White.copy(alpha = 0.8f))
            }
            NotebookContextMenu(
                expanded = menuOpen,
                isTrash = isTrash,
                onDismiss = { menuOpen = false },
                onRename = onRename,
                onDuplicate = onDuplicate,
                onMove = onMove,
                onSharePdf = onSharePdf,
                onTrash = onTrash,
                onRestore = onRestore,
                onDeleteForever = onDeleteForever
            )
        }
    }
}

@Composable
private fun NotebookContextMenu(
    expanded: Boolean,
    isTrash: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onSharePdf: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (isTrash) {
            DropdownMenuItem(
                text = { Text("Restore") },
                leadingIcon = { Icon(Icons.Default.RestoreFromTrash, null) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Delete Forever", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onDeleteForever() }
            )
        } else {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { onDismiss(); onRename() })
            DropdownMenuItem(text = { Text("Duplicate") }, onClick = { onDismiss(); onDuplicate() })
            DropdownMenuItem(text = { Text("Move to Folder") }, onClick = { onDismiss(); onMove() })
            DropdownMenuItem(text = { Text("Export & Share PDF") }, onClick = { onDismiss(); onSharePdf() })
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                onClick = { onDismiss(); onTrash() }
            )
        }
    }
}

/**
 * Renders the signature 3D translucent frosted glass hardcover notebook from the
 * reference design: cylindrical specular spine + aurora-tinted frosted body +
 * subtle embossed line-art emblem + centered crisp white title & page count.
 */
@Composable
fun NotebookCoverArtwork(
    title: String,
    coverStyle: CoverStyle,
    documentKind: DocumentKind,
    isPdfBacked: Boolean,
    pageCount: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    starred: Boolean = false
) {
    val paletteColors = when (coverStyle) {
        CoverStyle.MIDNIGHT_SLATE -> Triple(Color(0xFF4CC6D8), Color(0xFF2F8FA8), Color(0xFF1D4F6E))
        CoverStyle.PLUM_JOURNAL -> Triple(Color(0xFFA78BFA), Color(0xFF7B62D6), Color(0xFF4E3B99))
        CoverStyle.OCEAN_LINEN -> Triple(Color(0xFF5D96D8), Color(0xFF3B6BB0), Color(0xFF20427A))
        CoverStyle.CREAM_CLASSIC -> Triple(Color(0xFFDCE6F7), Color(0xFFCBB6E8), Color(0xFF8A79AD))
        CoverStyle.SAGE_BOTANICAL -> Triple(Color(0xFF4FD1C5), Color(0xFF2C8E89), Color(0xFF19585A))
        CoverStyle.CORAL_STUDIO -> Triple(Color(0xFFF472B6), Color(0xFFB85CD6), Color(0xFF6B3480))
        CoverStyle.AMBER_CRAFT -> Triple(Color(0xFFFBBF24), Color(0xFFCC7E3B), Color(0xFF7C3F19))
        CoverStyle.GRAPHITE_PRO -> Triple(Color(0xFF64748B), Color(0xFF475569), Color(0xFF263348))
    }

    Box(
        modifier = modifier
            .shadow(if (compact) 4.dp else 10.dp, RoundedCornerShape(if (compact) 10.dp else 18.dp))
            .clip(RoundedCornerShape(if (compact) 10.dp else 18.dp))
            .border(
                width = 1.1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.58f),
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.34f)
                    )
                ),
                shape = RoundedCornerShape(if (compact) 10.dp else 18.dp)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rad = if (compact) 12f else 22f
            val spineW = w * 0.15f

            // Main frosted iridescent cover gradient
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        paletteColors.first.copy(alpha = 0.78f),
                        paletteColors.second.copy(alpha = 0.68f),
                        paletteColors.third.copy(alpha = 0.76f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                cornerRadius = CornerRadius(rad, rad)
            )

            // Subtle upper diagonal specular glass sheen
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.75f, h * 0.65f)
                )
            )

            // Cylindrical 3D rounded spine gradient on left edge
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.36f),
                        Color.Black.copy(alpha = 0.14f)
                    ),
                    startX = 0f,
                    endX = spineW
                ),
                topLeft = Offset.Zero,
                size = Size(spineW, h)
            )
            // Vertical specular spine crease line
            drawLine(
                color = Color.White.copy(alpha = 0.34f),
                start = Offset(spineW, 0f),
                end = Offset(spineW, h),
                strokeWidth = 1.6f
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(spineW + 1.8f, 0f),
                end = Offset(spineW + 1.8f, h),
                strokeWidth = 1.2f
            )

            // Bottom translucent binding ledge highlight
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(spineW, h - 6f),
                end = Offset(w, h - 6f),
                strokeWidth = 2.5f
            )

            if (!compact) {
                // Upper-center debossed thin-line emblem inspired by the 4 cover glyphs
                val cx = spineW + (w - spineW) * 0.5f
                val cy = h * 0.34f
                val emblemR = minOf(w, h) * 0.145f
                val strokeColor = Color.White.copy(alpha = 0.42f)
                val lineStroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                when {
                    isPdfBacked -> {
                        // Clean document lines glyph
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(cx - emblemR * 0.72f, cy - emblemR * 0.9f),
                            size = Size(emblemR * 1.44f, emblemR * 1.8f),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = lineStroke
                        )
                        drawLine(strokeColor, Offset(cx - emblemR * 0.38f, cy - emblemR * 0.25f), Offset(cx + emblemR * 0.38f, cy - emblemR * 0.25f), strokeWidth = 2f)
                        drawLine(strokeColor, Offset(cx - emblemR * 0.38f, cy + emblemR * 0.15f), Offset(cx + emblemR * 0.38f, cy + emblemR * 0.15f), strokeWidth = 2f)
                        drawLine(strokeColor, Offset(cx - emblemR * 0.38f, cy + emblemR * 0.55f), Offset(cx + emblemR * 0.14f, cy + emblemR * 0.55f), strokeWidth = 2f)
                    }
                    documentKind == DocumentKind.WHITEBOARD -> {
                        // Rising chart & node trend glyph
                        val axis = Path().apply {
                            moveTo(cx - emblemR, cy - emblemR * 0.75f)
                            lineTo(cx - emblemR, cy + emblemR * 0.8f)
                            lineTo(cx + emblemR, cy + emblemR * 0.8f)
                        }
                        drawPath(axis, strokeColor, style = lineStroke)
                        val trend = Path().apply {
                            moveTo(cx - emblemR * 0.65f, cy + emblemR * 0.35f)
                            lineTo(cx - emblemR * 0.15f, cy - emblemR * 0.15f)
                            lineTo(cx + emblemR * 0.25f, cy + emblemR * 0.12f)
                            lineTo(cx + emblemR * 0.82f, cy - emblemR * 0.58f)
                        }
                        drawPath(trend, strokeColor, style = lineStroke)
                    }
                    coverStyle == CoverStyle.PLUM_JOURNAL || coverStyle == CoverStyle.CORAL_STUDIO -> {
                        // Stylus quill / feather curve glyph
                        val quill = Path().apply {
                            moveTo(cx - emblemR * 0.75f, cy + emblemR * 0.82f)
                            quadraticTo(cx - emblemR * 0.10f, cy - emblemR * 0.90f, cx + emblemR * 0.82f, cy - emblemR * 0.82f)
                            quadraticTo(cx + emblemR * 0.55f, cy + emblemR * 0.25f, cx - emblemR * 0.35f, cy + emblemR * 0.48f)
                            close()
                        }
                        drawPath(quill, strokeColor, style = lineStroke)
                        drawLine(strokeColor, Offset(cx - emblemR * 0.75f, cy + emblemR * 0.82f), Offset(cx + emblemR * 0.35f, cy - emblemR * 0.35f), strokeWidth = 2f)
                    }
                    coverStyle == CoverStyle.CREAM_CLASSIC || coverStyle == CoverStyle.SAGE_BOTANICAL -> {
                        // Organic botanical sprig glyph
                        val stem = Path().apply {
                            moveTo(cx - emblemR * 0.2f, cy + emblemR * 0.85f)
                            quadraticTo(cx + emblemR * 0.05f, cy, cx + emblemR * 0.45f, cy - emblemR * 0.85f)
                        }
                        drawPath(stem, strokeColor, style = lineStroke)
                        val leaf1 = Path().apply {
                            moveTo(cx - emblemR * 0.05f, cy + emblemR * 0.25f)
                            quadraticTo(cx - emblemR * 0.9f, cy - emblemR * 0.05f, cx - emblemR * 0.55f, cy - emblemR * 0.55f)
                            quadraticTo(cx - emblemR * 0.1f, cy - emblemR * 0.25f, cx - emblemR * 0.05f, cy + emblemR * 0.25f)
                        }
                        drawPath(leaf1, strokeColor, style = lineStroke)
                        val leaf2 = Path().apply {
                            moveTo(cx + emblemR * 0.12f, cy - emblemR * 0.05f)
                            quadraticTo(cx + emblemR * 0.95f, cy - emblemR * 0.1f, cx + emblemR * 0.65f, cy - emblemR * 0.7f)
                            quadraticTo(cx + emblemR * 0.2f, cy - emblemR * 0.5f, cx + emblemR * 0.12f, cy - emblemR * 0.05f)
                        }
                        drawPath(leaf2, strokeColor, style = lineStroke)
                    }
                    else -> {
                        // Rounded design grid glyph
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(cx - emblemR * 0.88f, cy - emblemR * 0.88f),
                            size = Size(emblemR * 1.76f, emblemR * 1.76f),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = lineStroke
                        )
                        drawLine(strokeColor, Offset(cx - emblemR * 0.3f, cy - emblemR * 0.88f), Offset(cx - emblemR * 0.3f, cy + emblemR * 0.88f), strokeWidth = 1.8f)
                        drawLine(strokeColor, Offset(cx + emblemR * 0.3f, cy - emblemR * 0.88f), Offset(cx + emblemR * 0.3f, cy + emblemR * 0.88f), strokeWidth = 1.8f)
                        drawLine(strokeColor, Offset(cx - emblemR * 0.88f, cy - emblemR * 0.3f), Offset(cx + emblemR * 0.88f, cy - emblemR * 0.3f), strokeWidth = 1.8f)
                        drawLine(strokeColor, Offset(cx - emblemR * 0.88f, cy + emblemR * 0.3f), Offset(cx + emblemR * 0.88f, cy + emblemR * 0.3f), strokeWidth = 1.8f)
                    }
                }
            }
        }

        if (!compact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 12.dp, bottom = 18.dp, top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val subtitle = when {
                    isPdfBacked -> "PDF · $pageCount p"
                    documentKind == DocumentKind.WHITEBOARD -> "∞ Board"
                    documentKind == DocumentKind.TEXT_DOCUMENT -> "Text Doc"
                    else -> "$pageCount Note${if (pageCount == 1) "" else "s"}"
                }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center
                )
            }

            if (starred) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 34.dp).size(15.dp)
                )
            }
        }
    }
}

/**
 * Rich translucent bottom "Recent Notes" card matching the reference screenshot:
 * real snippets, date & mode tags, and miniature page/wireframe sketch thumbnail.
 */
@Composable
private fun RecentNoteGlassCard(
    notebook: NotebookSummary,
    preview: RecentNotePreview?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(326.dp)
            .auroraGlassSurface(shape = RoundedCornerShape(22.dp), darkGlass = false)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = when (notebook.documentKind) {
                    DocumentKind.WHITEBOARD -> Icons.Default.Dashboard
                    DocumentKind.TEXT_DOCUMENT -> Icons.AutoMirrored.Filled.Article
                    DocumentKind.NOTEBOOK -> Icons.Default.Description
                },
                contentDescription = null,
                tint = Color(0xFF93C5FD),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = notebook.title,
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Date + Pill tags row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = formatShortDate(notebook.updatedAt),
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.65f)
            )
            val primaryTag = when {
                notebook.isPdfBacked -> "#PDF"
                notebook.documentKind == DocumentKind.WHITEBOARD -> "#Board"
                notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "#Doc"
                else -> "#${notebook.pageFlowMode.label}"
            }
            val secondaryTag = "#${notebook.defaultTemplate.label.split(" ").first()}"
            listOf(primaryTag, secondaryTag).forEach { tag ->
                Box(
                    modifier = Modifier
                        .auroraGlassSurface(RoundedCornerShape(8.dp), darkGlass = false, strongBorder = false)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(text = tag, fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val lines = preview?.snippetLines?.takeIf { it.isNotEmpty() } ?: listOf(
                "${notebook.pageIds.size} page${if (notebook.pageIds.size == 1) "" else "s"}",
                "${notebook.defaultTemplate.label} paper",
                "Tap to resume editing"
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                lines.take(3).forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF67E8F9))
                        )
                        Text(
                            text = line,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Miniature live layout thumbnail card on the right
            MiniNoteWireframePreview(
                notebook = notebook,
                preview = preview,
                modifier = Modifier.size(width = 88.dp, height = 66.dp)
            )
        }
    }
}

@Composable
private fun MiniNoteWireframePreview(
    notebook: NotebookSummary,
    preview: RecentNotePreview?,
    modifier: Modifier = Modifier
) {
    val bgTop = if (preview?.isDarkPaper == true) Color(0xFF1E293B) else Color(0xFFF1F5F9).copy(alpha = 0.90f)
    val fgLine = if (preview?.isDarkPaper == true) Color(0xFF67E8F9).copy(alpha = 0.6f) else Color(0xFF475569).copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgTop)
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            val w = size.width
            val h = size.height
            when {
                notebook.documentKind == DocumentKind.WHITEBOARD -> {
                    // Mini connected diagram nodes
                    drawRoundRect(fgLine, Offset(w * 0.34f, h * 0.32f), Size(w * 0.32f, h * 0.28f), CornerRadius(5f, 5f), style = Stroke(2f))
                    drawLine(fgLine, Offset(w * 0.34f, h * 0.46f), Offset(w * 0.08f, h * 0.16f), 1.6f)
                    drawLine(fgLine, Offset(w * 0.66f, h * 0.46f), Offset(w * 0.92f, h * 0.20f), 1.6f)
                    drawLine(fgLine, Offset(w * 0.50f, h * 0.60f), Offset(w * 0.25f, h * 0.88f), 1.6f)
                    drawCircle(fgLine, radius = 4f, center = Offset(w * 0.08f, h * 0.16f))
                    drawCircle(fgLine, radius = 4f, center = Offset(w * 0.92f, h * 0.20f))
                    drawCircle(fgLine, radius = 4f, center = Offset(w * 0.25f, h * 0.88f))
                }
                (preview?.strokeCount ?: 0) > 0 -> {
                    // Expressive miniature handwritten curve + annotation bars
                    val scribble = Path().apply {
                        moveTo(0f, h * 0.30f)
                        cubicTo(w * 0.25f, h * 0.08f, w * 0.45f, h * 0.55f, w * 0.85f, h * 0.24f)
                    }
                    drawPath(scribble, Color(0xFF0284C7), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
                    drawLine(fgLine, Offset(0f, h * 0.65f), Offset(w * 0.72f, h * 0.65f), 2f)
                    drawLine(fgLine, Offset(0f, h * 0.85f), Offset(w * 0.52f, h * 0.85f), 2f)
                }
                else -> {
                    // Structured note template lines + header box
                    drawRoundRect(fgLine, Offset(0f, 0f), Size(w * 0.62f, h * 0.22f), CornerRadius(3f, 3f), style = Stroke(1.6f))
                    for (r in 1..3) {
                        val y = h * (0.28f + r * 0.20f)
                        drawLine(fgLine, Offset(0f, y), Offset(w * if (r == 3) 0.55f else 0.92f, y), 1.6f)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryView(
    destination: LibraryDestination,
    isSearching: Boolean,
    onCreateNotebook: () -> Unit,
    onCreateWhiteboard: () -> Unit,
    onImportPdf: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .auroraGlassSurface(RoundedCornerShape(24.dp), darkGlass = false)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (destination == LibraryDestination.TRASH) Icons.Default.Delete else Icons.Default.Description,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(54.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                isSearching -> "No documents match your search"
                destination == LibraryDestination.FAVORITES -> "No starred documents yet"
                destination == LibraryDestination.TRASH -> "Trash is empty"
                else -> "Start a Notebook, Whiteboard, or Text Doc"
            },
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Spacer(Modifier.height(14.dp))
        if (destination == LibraryDestination.ALL_DOCUMENTS && !isSearching) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onCreateNotebook) { Text("New Notebook") }
                FilledTonalButton(onClick = onCreateWhiteboard) { Text("Whiteboard") }
                OutlinedButton(onClick = onImportPdf) { Text("Import PDF", color = Color.White) }
            }
        }
    }
}

@Composable
private fun NewNotebookDialog(
    initialKind: DocumentKind,
    onDismiss: () -> Unit,
    onCreate: (String, DocumentKind, PageFlowMode, CoverStyle, PaperTemplate, PaperColor, PageSizePreset) -> Unit
) {
    var title by remember { mutableStateOf("Untitled") }
    var selectedKind by remember { mutableStateOf(initialKind) }
    var selectedFlowMode by remember { mutableStateOf(PageFlowMode.CONTINUOUS) }
    var selectedCover by remember { mutableStateOf(CoverStyle.MIDNIGHT_SLATE) }
    var selectedTemplate by remember { mutableStateOf(PaperTemplate.RULED) }
    var selectedPaperColor by remember { mutableStateOf(PaperColor.IVORY) }
    var selectedSize by remember { mutableStateOf(PageSizePreset.A4_PORTRAIT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Document") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DocumentKind.entries.forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(k.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotebookCoverArtwork(
                        title = title.ifBlank { selectedKind.label },
                        coverStyle = selectedCover,
                        documentKind = selectedKind,
                        isPdfBacked = false,
                        pageCount = 1,
                        modifier = Modifier.width(104.dp).height(124.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Document Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = when (selectedKind) {
                                DocumentKind.WHITEBOARD -> "Infinite canvas · Minimap · ${selectedPaperColor.label}"
                                DocumentKind.TEXT_DOCUMENT -> "Block editor · Checklists · Math & Markdown"
                                DocumentKind.NOTEBOOK -> "${selectedTemplate.label} · ${selectedPaperColor.label} · ${selectedSize.label}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("Cover Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoverStyle.entries.forEach { style ->
                        val active = style == selectedCover
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(style.primaryArgb))
                                .border(
                                    width = if (active) 3.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { selectedCover = style }
                        )
                    }
                }

                if (selectedKind != DocumentKind.TEXT_DOCUMENT) {
                    if (selectedKind == DocumentKind.NOTEBOOK) {
                        Text("Paper Template", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaperTemplate.entries.forEach { tpl ->
                                FilterChip(
                                    selected = tpl == selectedTemplate,
                                    onClick = { selectedTemplate = tpl },
                                    label = { Text(tpl.label) }
                                )
                            }
                        }
                    }

                    Text("Paper Tone", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperColor.entries.forEach { color ->
                            FilterChip(
                                selected = color == selectedPaperColor,
                                onClick = { selectedPaperColor = color },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(color.argb))
                                            .border(1.dp, Color.Gray, CircleShape)
                                    )
                                },
                                label = { Text(color.label) }
                            )
                        }
                    }

                    if (selectedKind == DocumentKind.NOTEBOOK) {
                        Text("Page Layout Mode", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PageFlowMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = selectedFlowMode == mode,
                                    onClick = { selectedFlowMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        Text("Page Size", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PageSizePreset.entries.forEach { sz ->
                                FilterChip(
                                    selected = sz == selectedSize,
                                    onClick = { selectedSize = sz },
                                    label = { Text(sz.label) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(title, selectedKind, selectedFlowMode, selectedCover, selectedTemplate, selectedPaperColor, selectedSize)
            }) { Text("Create & Open") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FolderEditorDialog(
    title: String,
    initialName: String,
    initialColor: Long,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableLongStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FOLDER_COLORS.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (color == c) 3.dp else 1.dp,
                                    color = if (color == c) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { color = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, color) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TextPromptDialog(
    title: String,
    initialValue: String,
    label: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MoveNotebookDialog(
    title: String,
    folders: List<FolderItem>,
    onDismiss: () -> Unit,
    onMove: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onMove(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Root (All Notes)", modifier = Modifier.fillMaxWidth())
                }
                folders.sortedBy { it.name.lowercase() }.forEach { f ->
                    TextButton(onClick = { onMove(f.id) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Folder, null, tint = Color(f.colorArgb))
                        Spacer(Modifier.width(8.dp))
                        Text(f.name, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun formatShortDate(millis: Long): String =
    SimpleDateFormat("MMM d", Locale.US).format(Date(millis))

private fun formatStorageMb(bytes: Long): String {
    if (bytes < 1024L * 1024L) {
        val kb = (bytes / 1024L).coerceAtLeast(1L)
        return "$kb KB stored"
    }
    val tenths = ((bytes * 10L) / (1024L * 1024L)).coerceAtLeast(1L)
    return "${tenths / 10}.${tenths % 10} MB stored"
}
