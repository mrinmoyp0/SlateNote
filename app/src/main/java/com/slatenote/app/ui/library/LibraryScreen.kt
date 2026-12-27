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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.slatenote.app.ui.theme.LocalVeloTheme
import com.slatenote.app.ui.theme.VeloBrandLogoIcon
import com.slatenote.app.ui.theme.VeloChromeButton
import com.slatenote.app.ui.theme.VeloLiquidGlassTile
import com.slatenote.app.ui.theme.VeloNavRadioItem
import com.slatenote.app.ui.theme.VeloSwatches
import com.slatenote.app.ui.theme.VeloThemes
import com.slatenote.app.ui.theme.accentGradientBrush
import com.slatenote.app.ui.theme.drawerBrush
import com.slatenote.app.ui.theme.headerBrush
import com.slatenote.app.ui.theme.wordmarkBrush
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FOLDER_COLORS = listOf(
    0xFFF24E1EL,
    0xFF1D9E4AL,
    0xFF4F46E5L,
    0xFFD97706L,
    0xFFE11D48L,
    0xFF0EA5E9L,
    0xFF78350FL,
    0xFF57534EL
)

@Composable
fun LibraryScreen(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val theme = LocalVeloTheme.current

    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var newDocInitialKind by remember { mutableStateOf(DocumentKind.NOTEBOOK) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showStudioMenu by remember { mutableStateOf(false) }
    var showThemeMenu by remember { mutableStateOf(false) }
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
            VeloEditorialSidebar(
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

        val workspaceBodyContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Architectural Chrome Header (matches VeloBrowser MainWindow TopChromeBorder!)
                VeloTopChromeBar(
                    isWideTablet = isWideTablet,
                    uiState = uiState,
                    activeSelection = activeSelection,
                    totalNotes = totalActiveCount,
                    totalPages = totalActivePages,
                    showThemeMenu = showThemeMenu,
                    showStudioMenu = showStudioMenu,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSelectTab = { tab ->
                        isSelectionMode = false
                        viewModel.setFilterTab(tab)
                    },
                    onOpenTrash = {
                        isSelectionMode = false
                        viewModel.setDestination(LibraryDestination.TRASH)
                    },
                    onNewNotebook = {
                        newDocInitialKind = DocumentKind.NOTEBOOK
                        showNewNotebookDialog = true
                    },
                    onQuickNote = { viewModel.quickCreateNote() },
                    onToggleThemeMenu = { showThemeMenu = !showThemeMenu },
                    onDismissThemeMenu = { showThemeMenu = false },
                    onSelectTheme = { id -> showThemeMenu = false; viewModel.setStudioTheme(id) },
                    onToggleStudioMenu = { showStudioMenu = !showStudioMenu },
                    onDismissStudioMenu = { showStudioMenu = false },
                    onImportPdf = { showStudioMenu = false; pdfImportLauncher.launch(arrayOf("application/pdf")) },
                    onNewFolder = { showStudioMenu = false; showNewFolderDialog = true },
                    onExportBackup = { showStudioMenu = false; backupExportLauncher.launch("SlateNote_Backup.zip") },
                    onImportBackup = { showStudioMenu = false; backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                    onSearchChanged = { viewModel.updateSearchQuery(it) },
                    onSortChanged = { viewModel.setSortOrder(it) },
                    onToggleStylusOnly = { viewModel.toggleStylusOnlyMode() },
                    onToggleGrid = { viewModel.toggleGridView() },
                    onToggleSelectMode = {
                        if (activeSelection) {
                            isSelectionMode = false
                            viewModel.clearLibrarySelection()
                        } else {
                            isSelectionMode = true
                        }
                    }
                )

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (isWideTablet) {
                        Box(modifier = Modifier.width(236.dp).fillMaxHeight()) {
                            sidebarContent()
                        }
                    }

                    // Main Velo Start-Page Inspired Hero + Liquid Glass Notebooks Stage
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 196.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Editorial Wordmark Hero & Quick-Create Action Column (matches StartPageGenerator!)
                        if (uiState.searchQuery.isBlank() && uiState.destination != LibraryDestination.TRASH && !activeSelection && currentFolder == null) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                VeloEditorialHeroSection(
                                    uiState = uiState,
                                    onNewNotebook = {
                                        newDocInitialKind = DocumentKind.NOTEBOOK
                                        showNewNotebookDialog = true
                                    },
                                    onQuickNote = { viewModel.quickCreateNote() },
                                    onNewWhiteboard = { viewModel.quickCreateWhiteboard() },
                                    onNewTextDoc = { viewModel.quickCreateTextDocument() },
                                    onImportPdf = { pdfImportLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                        } else {
                            // Contextual Header (Folder / Search / Batch Selection / Trash)
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                VeloContextActionBar(
                                    uiState = uiState,
                                    currentFolder = currentFolder,
                                    activeSelection = activeSelection,
                                    resultCount = visibleNotebooks.size,
                                    onNavigateUp = { viewModel.openFolder(currentFolder?.parentId) },
                                    onBatchMove = { showBatchMoveDialog = true },
                                    onBatchTrash = {
                                        viewModel.batchTrashSelectedNotebooks()
                                        isSelectionMode = false
                                    },
                                    onBatchDeleteForever = {
                                        viewModel.batchDeleteSelectedForever()
                                        isSelectionMode = false
                                    },
                                    onDoneSelect = {
                                        isSelectionMode = false
                                        viewModel.clearLibrarySelection()
                                    },
                                    onEmptyTrash = { confirmEmptyTrash = true }
                                )
                            }
                        }

                        // 2. Folder Chips Row (sharp Studio cards)
                        if (childFolders.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    items(childFolders, key = { it.id }) { folder ->
                                        val count = uiState.library.notebooks.count { !it.trashed && it.folderId == folder.id }
                                        VeloFolderCard(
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

                        // 3. Strip Header ("FEATURED NOTEBOOKS ]") matching StartPageGenerator.strip-header
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        uiState.searchQuery.isNotBlank() -> "SEARCH RESULTS ]"
                                        uiState.destination == LibraryDestination.TRASH -> "TRASHED DOCUMENTS ]"
                                        uiState.destination == LibraryDestination.FAVORITES -> "FAVORITE NOTEBOOKS ]"
                                        uiState.filterTab == LibraryFilterTab.BOARDS -> "INFINITE BOARDS ]"
                                        uiState.filterTab == LibraryFilterTab.DOCS -> "TEXT DOCUMENTS ]"
                                        else -> "FEATURED NOTEBOOKS ]"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                    color = theme.text
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VeloChromeButton(
                                        text = "[ + ADD NOTEBOOK ]",
                                        onClick = {
                                            newDocInitialKind = DocumentKind.NOTEBOOK
                                            showNewNotebookDialog = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                    VeloChromeButton(
                                        text = "[ IMPORT PDF ]",
                                        onClick = { pdfImportLauncher.launch(arrayOf("application/pdf")) },
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // 4. Liquid-Glass Notebook Grid / Studio List View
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
                                VeloNotebookGlassTileCard(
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

                        // 5. Recent Notes Editorial Preview Cards + Footer Spec Strip
                        if (uiState.destination != LibraryDestination.TRASH &&
                            uiState.searchQuery.isBlank() &&
                            recentHighlights.isNotEmpty()
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "RECENT NOTES & PREVIEWS ]",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp,
                                        color = theme.text
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(recentHighlights, key = { "recent_${it.id}" }) { nb ->
                                            VeloRecentNoteCard(
                                                notebook = nb,
                                                preview = uiState.recentPreviews[nb.id],
                                                onClick = { viewModel.openNotebook(nb.id) }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Text(
                                            text = "[ JETPACK INK · LIQUID GLASS WORKSPACE · ${theme.shortName} ]",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.8.sp,
                                            color = theme.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWideTablet) {
            workspaceBodyContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(276.dp),
                        drawerContainerColor = Color.Transparent
                    ) {
                        sidebarContent()
                    }
                }
            ) {
                workspaceBodyContent()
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
private fun VeloTopChromeBar(
    isWideTablet: Boolean,
    uiState: SlateNoteUiState,
    activeSelection: Boolean,
    totalNotes: Int,
    totalPages: Int,
    showThemeMenu: Boolean,
    showStudioMenu: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectTab: (LibraryFilterTab) -> Unit,
    onOpenTrash: () -> Unit,
    onNewNotebook: () -> Unit,
    onQuickNote: () -> Unit,
    onToggleThemeMenu: () -> Unit,
    onDismissThemeMenu: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onToggleStudioMenu: () -> Unit,
    onDismissStudioMenu: () -> Unit,
    onImportPdf: () -> Unit,
    onNewFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSortChanged: (LibrarySortOrder) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSelectMode: () -> Unit
) {
    val theme = LocalVeloTheme.current
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.headerBrush())
    ) {
        // Row 1: Tab Strip & Brand Badge (MainWindow.xaml Grid Height=42)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isWideTablet) {
                VeloChromeButton(
                    icon = Icons.Default.Menu,
                    onClick = onOpenDrawer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            // [ VELO ] / [ SLATE ] BrandBadge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(theme.cardSurface)
                    .border(1.dp, theme.border, RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VeloBrandLogoIcon(modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "[ SLATE ]",
                    color = theme.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(Modifier.width(8.dp))

            // Top Tab Pills with 2.5dp top vermilion accent bar (MainWindow TabsItemsControl)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                LibraryFilterTab.entries.forEach { tab ->
                    val selected = uiState.destination != LibraryDestination.TRASH && uiState.filterTab == tab
                    VeloTabPill(
                        label = tab.label,
                        selected = selected,
                        onClick = { onSelectTab(tab) }
                    )
                }
                VeloTabPill(
                    label = "Trash",
                    selected = uiState.destination == LibraryDestination.TRASH,
                    onClick = onOpenTrash
                )
            }

            Spacer(Modifier.width(8.dp))

            // Quick Top Action Cluster matching [ + ] [ ⚙ ] buttons
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                VeloChromeButton(
                    text = "[ + NOTE ]",
                    onClick = onQuickNote,
                    accentHighlight = true
                )
                if (isWideTablet) {
                    VeloChromeButton(
                        text = "[ + BOOK ]",
                        onClick = onNewNotebook
                    )
                }
                Box {
                    VeloChromeButton(
                        icon = Icons.Default.Palette,
                        text = if (isWideTablet) "[ ${theme.shortName} ]" else null,
                        onClick = onToggleThemeMenu
                    )
                    DropdownMenu(expanded = showThemeMenu, onDismissRequest = onDismissThemeMenu) {
                        VeloThemes.All.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        preset.name,
                                        fontWeight = if (preset.id == theme.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(preset.accentStart, preset.accentEnd)))
                                            .border(1.dp, preset.highlight, CircleShape)
                                    )
                                },
                                onClick = { onSelectTheme(preset.id) }
                            )
                        }
                    }
                }
                Box {
                    VeloChromeButton(
                        icon = Icons.Default.Settings,
                        text = if (isWideTablet) "[ ⚙ ]" else null,
                        onClick = onToggleStudioMenu
                    )
                    DropdownMenu(expanded = showStudioMenu, onDismissRequest = onDismissStudioMenu) {
                        DropdownMenuItem(
                            text = { Text("New Notebook / Board / Doc") },
                            leadingIcon = { Icon(Icons.Default.Add, null) },
                            onClick = { onDismissStudioMenu(); onNewNotebook() }
                        )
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

        // Row 2: Omnibox Search + Shield/Telemetry Badges (MainWindow Omnibox row)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Crisp StudioOmnibox Frame (CornerRadius 2dp, Border 1dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(theme.omniboxBg)
                    .border(1.dp, theme.border, RoundedCornerShape(2.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(theme.buttonBg)
                            .border(1.dp, theme.border, RoundedCornerShape(2.dp))
                            .clickable { sortMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.sortOrder.label.uppercase(Locale.US)} ▾",
                            color = theme.text,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        LibrarySortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                onClick = { sortMenuOpen = false; onSortChanged(order) }
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.Search, contentDescription = null, tint = theme.mutedText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Search notes, handwritten text, stickers or folders...",
                            color = theme.mutedText,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChanged,
                        singleLine = true,
                        textStyle = TextStyle(color = theme.text, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(theme.highlight),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChanged("") }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = theme.mutedText, modifier = Modifier.size(14.dp))
                    }
                }

                // Emerald Shield Stylus Rejection Badge (mirrors AdBlockButton in MainWindow.xaml!)
                val stylusOn = uiState.config.stylusOnlyMode
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (stylusOn) Color(0x1F1D9E4A) else theme.buttonBg)
                        .border(1.dp, if (stylusOn) Color(0xFF1D9E4A) else theme.border, RoundedCornerShape(2.dp))
                        .clickable(onClick = onToggleStylusOnly)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (stylusOn) "PEN SHIELD: ON" else "PEN + TOUCH",
                        color = if (stylusOn) Color(0xFF15803D) else theme.mutedText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isWideTablet) {
                    // Telemetry Pill (mirrors DnsEcoButton in MainWindow.xaml!)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(theme.buttonBg)
                            .border(1.dp, theme.border, RoundedCornerShape(2.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$totalNotes NOTES · $totalPages PG",
                            color = theme.mutedText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            VeloChromeButton(
                icon = Icons.Default.Checklist,
                text = if (isWideTablet) (if (activeSelection) "[ DONE ]" else "[ SELECT ]") else null,
                highlighted = activeSelection,
                onClick = onToggleSelectMode
            )
            VeloChromeButton(
                icon = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                onClick = onToggleGrid
            )
        }

        HorizontalDivider(color = theme.border, thickness = 1.dp)
    }
}

@Composable
private fun VeloTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
            .background(if (selected) theme.tabActive else theme.tabInactive)
            .border(
                width = 1.dp,
                color = if (selected) theme.text else theme.border,
                shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
            )
            .clickable(onClick = onClick)
    ) {
        // 2.5dp top vermilion active bar (MainWindow TabActiveBar)
        Box(
            modifier = Modifier
                .widthIn(min = 84.dp)
                .height(2.5.dp)
                .then(
                    if (selected) Modifier.background(theme.accentGradientBrush())
                    else Modifier.background(Color.Transparent)
                )
        )
        Text(
            text = label,
            color = if (selected) theme.text else theme.mutedText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun VeloEditorialSidebar(
    uiState: SlateNoteUiState,
    totalActiveCount: Int,
    onSelectDestination: (LibraryDestination) -> Unit,
    onSelectFilterTab: (LibraryFilterTab) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onNewFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val theme = LocalVeloTheme.current

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(theme.drawerBrush())
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Text(
                text = "[ 01 / WORKSPACE ]",
                color = theme.highlight,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            val isRootAll = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == null
            VeloNavRadioItem(
                label = "ALL DOCUMENTS",
                icon = Icons.Default.Description,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.ALL,
                trailingBadge = "$totalActiveCount",
                onClick = { onSelectFilterTab(LibraryFilterTab.ALL) }
            )
            VeloNavRadioItem(
                label = "NOTEBOOKS",
                icon = Icons.Default.AutoStories,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.RECENT,
                onClick = { onSelectFilterTab(LibraryFilterTab.RECENT) }
            )
            VeloNavRadioItem(
                label = "FAVORITES",
                icon = Icons.Default.Star,
                selected = uiState.destination == LibraryDestination.FAVORITES || uiState.filterTab == LibraryFilterTab.FAVORITES,
                trailingBadge = "${uiState.library.notebooks.count { !it.trashed && it.starred }}",
                onClick = { onSelectDestination(LibraryDestination.FAVORITES) }
            )
            VeloNavRadioItem(
                label = "WHITEBOARDS",
                icon = Icons.Default.Dashboard,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.BOARDS,
                onClick = { onSelectFilterTab(LibraryFilterTab.BOARDS) }
            )
            VeloNavRadioItem(
                label = "TEXT DOCS",
                icon = Icons.AutoMirrored.Filled.Article,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.DOCS,
                onClick = { onSelectFilterTab(LibraryFilterTab.DOCS) }
            )
            VeloNavRadioItem(
                label = "TRASH",
                icon = Icons.Default.Delete,
                selected = uiState.destination == LibraryDestination.TRASH,
                trailingBadge = "${uiState.library.notebooks.count { it.trashed }}",
                onClick = { onSelectDestination(LibraryDestination.TRASH) }
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "[ 02 / FOLDERS ]",
                    color = theme.highlight,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                VeloChromeButton(
                    text = "[ + ]",
                    onClick = onNewFolder,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                uiState.library.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                    val folderCount = uiState.library.notebooks.count { !it.trashed && it.folderId == folder.id }
                    VeloNavRadioItem(
                        label = folder.name.uppercase(Locale.US),
                        icon = Icons.Default.Folder,
                        selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == folder.id,
                        leadingDotColor = Color(folder.colorArgb),
                        trailingBadge = if (folderCount > 0) "$folderCount" else null,
                        onClick = { onSelectFolder(folder.id) }
                    )
                }
            }

            // Bottom Studio Storage Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(theme.cardSurface)
                    .border(1.dp, theme.border, RoundedCornerShape(3.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "[ STORAGE ]",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.highlight
                    )
                    Text(
                        text = formatStorageMb(uiState.storageUsedBytes),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.mutedText
                    )
                }
                val progress = (uiState.storageUsedBytes.toFloat() / (50f * 1024f * 1024f)).coerceIn(0.08f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(theme.buttonBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(theme.accentGradientBrush())
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VeloChromeButton(
                        text = "BACKUP",
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 5.dp)
                    )
                    VeloChromeButton(
                        text = "RESTORE",
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 5.dp)
                    )
                }
            }
        }

        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(theme.border))
    }
}

@Composable
private fun VeloEditorialHeroSection(
    uiState: SlateNoteUiState,
    onNewNotebook: () -> Unit,
    onQuickNote: () -> Unit,
    onNewWhiteboard: () -> Unit,
    onNewTextDoc: () -> Unit,
    onImportPdf: () -> Unit
) {
    val theme = LocalVeloTheme.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Telemetry Top Bar inside Start Stage (StartPageGenerator.cs .top-bar)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VeloBrandLogoIcon(modifier = Modifier.size(16.dp))
                Text(
                    text = "[ SLATE STUDIO ]",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = theme.text
                )
            }
            Text(
                text = "[ ENGINE: JETPACK INK · ${if (uiState.config.stylusOnlyMode) "STYLUS LOCKED" else "HYBRID TOUCH"} ]",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = theme.mutedText
            )
            Text(
                text = "[ PRESSURE: ${uiState.config.pressureSensitivity.label.uppercase(Locale.US)} ]",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                color = theme.text
            )
        }

        // Giant Condensed Gradient Wordmark (StartPageGenerator .wordmark!)
        Text(
            text = "SLATENOTE",
            style = TextStyle(
                brush = theme.wordmarkBrush(),
                fontSize = 54.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = (-2.2).sp
            ),
            maxLines = 1
        )

        // Right-Aligned Editorial Blurb + Architectural Action Strip (.mid-row!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "A lightweight tablet studio engineered for Moto Pad 70 Pro & Moto Pen Pro. Hardware-predicted ink, continuous page flow, subject stickers, and offline PDF annotations.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = theme.text.copy(alpha = 0.86f)
                )

                // Sharp 1.5dp Architectural Bar with Primary Gradient CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(theme.omniboxBg.copy(alpha = 0.78f))
                        .border(1.5.dp, if (theme.isDark) theme.border else Color(0xFF181818), RoundedCornerShape(3.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VeloChromeButton(text = "QUICK NOTE", icon = Icons.Default.Bolt, onClick = onQuickNote)
                        VeloChromeButton(text = "BOARD", icon = Icons.Default.Dashboard, onClick = onNewWhiteboard)
                        VeloChromeButton(text = "TEXT DOC", icon = Icons.AutoMirrored.Filled.Article, onClick = onNewTextDoc)
                        VeloChromeButton(text = "PDF", icon = Icons.Default.PictureAsPdf, onClick = onImportPdf)
                    }
                    Row(
                        modifier = Modifier
                            .background(theme.accentGradientBrush())
                            .clickable(onClick = onNewNotebook)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[ + CREATE -> ]",
                            color = Color(0xFFF4F3EE),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VeloContextActionBar(
    uiState: SlateNoteUiState,
    currentFolder: FolderItem?,
    activeSelection: Boolean,
    resultCount: Int,
    onNavigateUp: () -> Unit,
    onBatchMove: () -> Unit,
    onBatchTrash: () -> Unit,
    onBatchDeleteForever: () -> Unit,
    onDoneSelect: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.border, RoundedCornerShape(3.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (currentFolder != null && uiState.destination == LibraryDestination.ALL_DOCUMENTS) {
                VeloChromeButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onNavigateUp,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
            Column {
                val heading = when {
                    activeSelection -> "${uiState.selectedLibraryNotebookIds.size} SELECTED"
                    uiState.destination == LibraryDestination.TRASH -> "TRASH"
                    uiState.searchQuery.isNotBlank() -> "SEARCH: \"${uiState.searchQuery.uppercase(Locale.US)}\""
                    currentFolder != null -> currentFolder.name.uppercase(Locale.US)
                    else -> "WORKSPACE"
                }
                Text(text = heading, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = theme.text)
                Text(
                    text = "$resultCount document${if (resultCount == 1) "" else "s"}",
                    fontSize = 11.sp,
                    color = theme.mutedText
                )
            }
        }

        if (activeSelection) {
            val hasSel = uiState.selectedLibraryNotebookIds.isNotEmpty()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (uiState.destination != LibraryDestination.TRASH) {
                    if (hasSel) {
                        VeloChromeButton(text = "[ MOVE ]", icon = Icons.AutoMirrored.Filled.DriveFileMove, onClick = onBatchMove)
                        VeloChromeButton(text = "[ TRASH ]", icon = Icons.Default.Delete, onClick = onBatchTrash)
                    }
                } else if (hasSel) {
                    VeloChromeButton(text = "[ DELETE FOREVER ]", icon = Icons.Default.DeleteForever, onClick = onBatchDeleteForever)
                }
                VeloChromeButton(text = "[ DONE ]", accentHighlight = true, onClick = onDoneSelect)
            }
        } else if (uiState.destination == LibraryDestination.TRASH) {
            VeloChromeButton(text = "[ EMPTY TRASH ]", icon = Icons.Default.DeleteForever, onClick = onEmptyTrash)
        }
    }
}

@Composable
private fun VeloFolderCard(
    folder: FolderItem,
    notebookCount: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val theme = LocalVeloTheme.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .width(204.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(folder.colorArgb))
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.name, color = theme.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "$notebookCount ITEM${if (notebookCount == 1) "" else "S"}",
                color = theme.mutedText,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Folder Menu", tint = theme.mutedText, modifier = Modifier.size(16.dp))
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

/**
 * Port of VeloBrowser's `.tile` Liquid Glass Card (StartPageGenerator.cs):
 * saturated translucent gradient glass fill, orb refraction glow, specular 125deg
 * top-left shine, uppercase kicker tag, dark frosted micro-action pills, and crisp bottom title/meta.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VeloNotebookGlassTileCard(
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
    val swatch = VeloSwatches.forCoverStyle(notebook.coverStyle)
    var menuOpen by remember { mutableStateOf(false) }

    VeloLiquidGlassTile(
        swatch = swatch,
        selected = isSelected,
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Kicker badge + Frosted Micro Controls (.tile-top)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val kicker = when {
                    notebook.isPdfBacked -> "PDF DOCUMENT"
                    notebook.documentKind == DocumentKind.WHITEBOARD -> "WHITEBOARD"
                    notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "TEXT DOC"
                    else -> notebook.defaultTemplate.label.uppercase(Locale.US)
                }
                Text(
                    text = kicker,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )

                if (selectionMode) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isTrash) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x73111111))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .clickable(onClick = onToggleStar)
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (notebook.starred) "★" else "☆",
                                    color = if (notebook.starred) Color(0xFFFDE047) else Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x73111111))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .clickable { menuOpen = true }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "•••",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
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

            // Bottom Block: Crisp Bold Title + Meta (.tile-bottom)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = notebook.title,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = when {
                    notebook.documentKind == DocumentKind.WHITEBOARD -> "∞ Canvas · ${formatShortDate(notebook.updatedAt)}"
                    notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "Structured Doc · ${formatShortDate(notebook.updatedAt)}"
                    else -> "${notebook.pageIds.size} pg · ${notebook.pageFlowMode.label} · ${formatShortDate(notebook.updatedAt)}"
                }
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.84f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val theme = LocalVeloTheme.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(if (isSelected) theme.tabActive else theme.cardSurface)
            .border(1.dp, if (isSelected) theme.highlight else theme.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(width = 48.dp, height = 58.dp)) {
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
            Text(notebook.title, color = theme.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${notebook.documentKind.label} · ${notebook.pageIds.size} pg · Updated ${formatShortDate(notebook.updatedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = theme.mutedText
            )
        }
        if (selectionMode) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = if (isSelected) theme.highlight else theme.mutedText
            )
        } else if (!isTrash) {
            IconButton(onClick = onToggleStar) {
                Icon(
                    imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (notebook.starred) theme.highlight else theme.mutedText
                )
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = theme.mutedText)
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
 * Used in NewNotebookDialog live preview and compact ListView cover thumbnails,
 * rendering VeloBrowser liquid-glass sheen + crisp spine detail.
 */
@Composable
fun NotebookCoverArtwork(
    title: String,
    coverStyle: CoverStyle,
    documentKind: DocumentKind,
    isPdfBacked: Boolean,
    pageCount: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val swatch = VeloSwatches.forCoverStyle(coverStyle)
    VeloLiquidGlassTile(swatch = swatch, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compact) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (!compact) {
                Text(
                    text = if (isPdfBacked) "PDF" else documentKind.label.uppercase(Locale.US),
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Column {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (documentKind == DocumentKind.WHITEBOARD) "∞ Canvas" else "$pageCount pg",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun VeloRecentNoteCard(
    notebook: NotebookSummary,
    preview: RecentNotePreview?,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Column(
        modifier = Modifier
            .width(316.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
    ) {
        // Signature top vermilion bar when starred
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .then(
                    if (notebook.starred) Modifier.background(theme.accentGradientBrush())
                    else Modifier.background(theme.border.copy(alpha = 0.3f))
                )
        )
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = notebook.title,
                    color = theme.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatShortDate(notebook.updatedAt).uppercase(Locale.US),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = theme.mutedText
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val flowBadge = when {
                    notebook.isPdfBacked -> "[ PDF ]"
                    notebook.documentKind == DocumentKind.WHITEBOARD -> "[ BOARD ]"
                    notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "[ DOC ]"
                    else -> "[ ${notebook.pageFlowMode.label.uppercase(Locale.US)} ]"
                }
                val tplBadge = "[ ${notebook.defaultTemplate.label.uppercase(Locale.US)} ]"
                listOf(flowBadge, tplBadge).forEach { badge ->
                    Text(
                        text = badge,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = theme.highlight,
                        modifier = Modifier
                            .background(theme.buttonBg, RoundedCornerShape(2.dp))
                            .border(1.dp, theme.border, RoundedCornerShape(2.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val lines = preview?.snippetLines?.takeIf { it.isNotEmpty() } ?: listOf(
                    "${notebook.pageIds.size} page${if (notebook.pageIds.size == 1) "" else "s"}",
                    "${notebook.defaultTemplate.label} paper"
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    lines.take(3).forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(4.dp).background(theme.highlight))
                            Text(
                                text = line,
                                fontSize = 11.5.sp,
                                color = theme.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Wireframe miniature page sketch card
                Box(
                    modifier = Modifier
                        .size(width = 78.dp, height = 56.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (preview?.isDarkPaper == true) Color(0xFF1B1F27) else theme.omniboxBg)
                        .border(1.dp, theme.border, RoundedCornerShape(3.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val w = size.width
                        val h = size.height
                        if ((preview?.strokeCount ?: 0) > 0) {
                            val path = Path().apply {
                                moveTo(0f, h * 0.35f)
                                cubicTo(w * 0.3f, 0f, w * 0.55f, h * 0.7f, w * 0.9f, h * 0.25f)
                            }
                            drawPath(path, theme.highlight, style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        for (i in 1..3) {
                            val y = h * (0.24f + i * 0.22f)
                            drawLine(theme.border, Offset(0f, y), Offset(w * if (i == 3) 0.58f else 0.92f, y), 1.5f)
                        }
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
    val theme = LocalVeloTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.omniboxBg.copy(alpha = 0.76f))
            .border(1.5.dp, theme.border, RoundedCornerShape(14.dp))
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (destination == LibraryDestination.TRASH) Icons.Default.Delete else Icons.Default.Description,
            contentDescription = null,
            tint = theme.mutedText,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = when {
                isSearching -> "[ NO MATCHING DOCUMENTS FOUND ]"
                destination == LibraryDestination.FAVORITES -> "[ NO STARRED DOCUMENTS YET ]"
                destination == LibraryDestination.TRASH -> "[ TRASH IS EMPTY ]"
                else -> "[ + CREATE YOUR FIRST NOTEBOOK OR WHITEBOARD ]"
            },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = theme.text
        )
        Spacer(Modifier.height(12.dp))
        if (destination == LibraryDestination.ALL_DOCUMENTS && !isSearching) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VeloChromeButton(text = "[ + NEW NOTEBOOK ]", accentHighlight = true, onClick = onCreateNotebook)
                VeloChromeButton(text = "[ WHITEBOARD ]", onClick = onCreateWhiteboard)
                VeloChromeButton(text = "[ IMPORT PDF ]", onClick = onImportPdf)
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
    var selectedCover by remember { mutableStateOf(CoverStyle.CORAL_STUDIO) }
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

                Text("Liquid Glass Tint", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CoverStyle.entries.forEach { style ->
                        val active = style == selectedCover
                        val sw = VeloSwatches.forCoverStyle(style)
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.linearGradient(listOf(sw.tintStart, sw.tintEnd)))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else sw.rimColor,
                                    shape = RoundedCornerShape(7.dp)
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
        return "$kb KB"
    }
    val tenths = ((bytes * 10L) / (1024L * 1024L)).coerceAtLeast(1L)
    return "${tenths / 10}.${tenths % 10} MB"
}
