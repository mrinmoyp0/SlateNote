package com.slatenote.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slatenote.app.BuildConfig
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
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.editor.AppSettingsAndUpdatesDialog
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
    var showSortMenu by remember { mutableStateOf(false) }
    var renameNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var editFolderTarget by remember { mutableStateOf<FolderItem?>(null) }
    var moveNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    var showAppSettingsDialog by remember { mutableStateOf(false) }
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
        when (uiState.sortOrder) {
            LibrarySortOrder.RECENT -> base.sortedByDescending { it.updatedAt }
            LibrarySortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySortOrder.CREATED -> base.sortedByDescending { it.createdAt }
        }
    }

    val activeSelection = isSelectionMode || uiState.selectedLibraryNotebookIds.isNotEmpty()
    val totalActiveCount = uiState.library.notebooks.count { !it.trashed }
    val totalActivePages = uiState.library.notebooks.filter { !it.trashed }.sumOf { it.pageIds.size.coerceAtLeast(1) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 780.dp

        val sidebarContent: @Composable () -> Unit = {
            VeloCleanSidebar(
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
                onNewFolder = { showNewFolderDialog = true }
            )
        }

        val mainContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Single Clean Top Omnibox & Utility Chrome Bar
                VeloCleanTopBar(
                    isWideTablet = isWideTablet,
                    uiState = uiState,
                    activeSelection = activeSelection,
                    showThemeMenu = showThemeMenu,
                    showSortMenu = showSortMenu,
                    showStudioMenu = showStudioMenu,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSearchChanged = { viewModel.updateSearchQuery(it) },
                    onToggleStylusOnly = { viewModel.toggleStylusOnlyMode() },
                    onToggleSortMenu = { showSortMenu = !showSortMenu },
                    onDismissSortMenu = { showSortMenu = false },
                    onSortChanged = { o -> showSortMenu = false; viewModel.setSortOrder(o) },
                    onToggleGrid = { viewModel.toggleGridView() },
                    onToggleSelectMode = {
                        if (activeSelection) {
                            isSelectionMode = false
                            viewModel.clearLibrarySelection()
                        } else {
                            isSelectionMode = true
                        }
                    },
                    onToggleThemeMenu = { showThemeMenu = !showThemeMenu },
                    onDismissThemeMenu = { showThemeMenu = false },
                    onSelectTheme = { id -> showThemeMenu = false; viewModel.setStudioTheme(id) },
                    onToggleStudioMenu = { showStudioMenu = !showStudioMenu },
                    onDismissStudioMenu = { showStudioMenu = false },
                    onImportPdf = { showStudioMenu = false; pdfImportLauncher.launch(arrayOf("application/pdf")) },
                    onNewFolder = { showStudioMenu = false; showNewFolderDialog = true },
                    onExportBackup = { showStudioMenu = false; backupExportLauncher.launch("SlateNote_Backup.zip") },
                    onImportBackup = { showStudioMenu = false; backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                    onOpenSettingsAndUpdates = { showStudioMenu = false; showAppSettingsDialog = true }
                )

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (isWideTablet) {
                        Box(modifier = Modifier.width(222.dp).fillMaxHeight()) {
                            sidebarContent()
                        }
                    }

                    // Airy Main Showcase with Generous Breathing Room
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 204.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 26.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Hero Row (Shown cleanly at root view when not searching/selecting)
                        if (uiState.searchQuery.isBlank() && uiState.destination != LibraryDestination.TRASH && !activeSelection && currentFolder == null) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                VeloCalmHeroRow(
                                    totalNotebooks = totalActiveCount,
                                    totalPages = totalActivePages,
                                    onNewDocument = {
                                        newDocInitialKind = DocumentKind.NOTEBOOK
                                        showNewNotebookDialog = true
                                    },
                                    onQuickNote = { viewModel.quickCreateNote() },
                                    onImportPdf = { pdfImportLauncher.launch(arrayOf("application/pdf")) }
                                )
                            }
                        } else {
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

                        // Optional Folders Strip
                        if (childFolders.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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

                        // Quiet Section Label
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val sectionTitle = when {
                                uiState.searchQuery.isNotBlank() -> "Matching Notes"
                                uiState.destination == LibraryDestination.TRASH -> "Trash"
                                uiState.destination == LibraryDestination.FAVORITES -> "Favorites"
                                uiState.filterTab == LibraryFilterTab.BOARDS -> "Whiteboards"
                                uiState.filterTab == LibraryFilterTab.DOCS -> "Text Documents"
                                currentFolder != null -> currentFolder.name
                                else -> "Notebooks"
                            }
                            Text(
                                text = sectionTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.text,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }

                        // Empty State OR Clean Single Liquid-Glass Grid / List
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
                    }
                }
            }
        }

        if (isWideTablet) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(268.dp),
                        drawerContainerColor = Color.Transparent
                    ) {
                        sidebarContent()
                    }
                }
            ) {
                mainContent()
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

    if (showAppSettingsDialog) {
        AppSettingsAndUpdatesDialog(
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { showAppSettingsDialog = false }
        )
    }
}

@Composable
private fun VeloCleanTopBar(
    isWideTablet: Boolean,
    uiState: SlateNoteUiState,
    activeSelection: Boolean,
    showThemeMenu: Boolean,
    showSortMenu: Boolean,
    showStudioMenu: Boolean,
    onOpenDrawer: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onToggleSortMenu: () -> Unit,
    onDismissSortMenu: () -> Unit,
    onSortChanged: (LibrarySortOrder) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSelectMode: () -> Unit,
    onToggleThemeMenu: () -> Unit,
    onDismissThemeMenu: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onToggleStudioMenu: () -> Unit,
    onDismissStudioMenu: () -> Unit,
    onImportPdf: () -> Unit,
    onNewFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenSettingsAndUpdates: () -> Unit
) {
    val theme = LocalVeloTheme.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.headerBrush())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isWideTablet) {
                VeloChromeButton(
                    icon = Icons.Default.Menu,
                    onClick = onOpenDrawer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    VeloBrandLogoIcon(modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SLATE",
                        color = theme.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            // Single Clean Search Omnibox Pill
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(theme.omniboxBg)
                    .border(1.dp, theme.border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = theme.mutedText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Search notes, notebooks, or handwritten text...",
                            color = theme.mutedText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChanged,
                        singleLine = true,
                        textStyle = TextStyle(color = theme.text, fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.highlight),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChanged("") }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = theme.mutedText, modifier = Modifier.size(14.dp))
                    }
                }

                // Quiet Emerald Stylus Lock Shield
                val stylusOn = uiState.config.stylusOnlyMode
                Text(
                    text = if (stylusOn) "STYLUS" else "TOUCH",
                    color = if (stylusOn) Color(0xFF15803D) else theme.mutedText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (stylusOn) Color(0x1F1D9E4A) else theme.buttonBg)
                        .border(1.dp, if (stylusOn) Color(0xFF1D9E4A) else theme.border, RoundedCornerShape(3.dp))
                        .clickable(onClick = onToggleStylusOnly)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Concise Right Icon Utility Cluster
            Box {
                VeloChromeButton(icon = Icons.AutoMirrored.Filled.Sort, onClick = onToggleSortMenu)
                DropdownMenu(expanded = showSortMenu, onDismissRequest = onDismissSortMenu) {
                    LibrarySortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    order.label,
                                    fontWeight = if (uiState.sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = { onSortChanged(order) }
                        )
                    }
                }
            }

            VeloChromeButton(
                icon = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                onClick = onToggleGrid
            )

            VeloChromeButton(
                icon = Icons.Default.Checklist,
                highlighted = activeSelection,
                onClick = onToggleSelectMode
            )

            Box {
                VeloChromeButton(
                    icon = Icons.Default.Palette,
                    text = if (isWideTablet) theme.shortName else null,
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
                VeloChromeButton(icon = Icons.Default.Settings, onClick = onToggleStudioMenu)
                DropdownMenu(expanded = showStudioMenu, onDismissRequest = onDismissStudioMenu) {
                    DropdownMenuItem(
                        text = { Text("Import PDF") },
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
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Settings & Updates (v${BuildConfig.VERSION_NAME})") },
                        leadingIcon = { Icon(Icons.Default.SystemUpdate, null) },
                        onClick = onOpenSettingsAndUpdates
                    )
                }
            }
        }

        HorizontalDivider(color = theme.border, thickness = 1.dp)
    }
}

@Composable
private fun VeloCleanSidebar(
    uiState: SlateNoteUiState,
    totalActiveCount: Int,
    onSelectDestination: (LibraryDestination) -> Unit,
    onSelectFilterTab: (LibraryFilterTab) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onNewFolder: () -> Unit
) {
    val theme = LocalVeloTheme.current

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(theme.drawerBrush())
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Text(
                text = "WORKSPACE",
                color = theme.mutedText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )

            val isRootAll = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == null
            VeloNavRadioItem(
                label = "All Notes",
                icon = Icons.Default.Description,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.ALL,
                trailingBadge = "$totalActiveCount",
                onClick = { onSelectFilterTab(LibraryFilterTab.ALL) }
            )
            VeloNavRadioItem(
                label = "Favorites",
                icon = Icons.Default.Star,
                selected = uiState.destination == LibraryDestination.FAVORITES || uiState.filterTab == LibraryFilterTab.FAVORITES,
                trailingBadge = "${uiState.library.notebooks.count { !it.trashed && it.starred }}",
                onClick = { onSelectDestination(LibraryDestination.FAVORITES) }
            )
            VeloNavRadioItem(
                label = "Boards",
                icon = Icons.Default.Dashboard,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.BOARDS,
                onClick = { onSelectFilterTab(LibraryFilterTab.BOARDS) }
            )
            VeloNavRadioItem(
                label = "Text Docs",
                icon = Icons.AutoMirrored.Filled.Article,
                selected = isRootAll && uiState.filterTab == LibraryFilterTab.DOCS,
                onClick = { onSelectFilterTab(LibraryFilterTab.DOCS) }
            )
            VeloNavRadioItem(
                label = "Trash",
                icon = Icons.Default.Delete,
                selected = uiState.destination == LibraryDestination.TRASH,
                trailingBadge = uiState.library.notebooks.count { it.trashed }.takeIf { it > 0 }?.toString(),
                onClick = { onSelectDestination(LibraryDestination.TRASH) }
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FOLDERS",
                    color = theme.mutedText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                IconButton(onClick = onNewFolder, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", tint = theme.highlight, modifier = Modifier.size(16.dp))
                }
            }

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                uiState.library.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                    val folderCount = uiState.library.notebooks.count { !it.trashed && it.folderId == folder.id }
                    VeloNavRadioItem(
                        label = folder.name,
                        icon = Icons.Default.Folder,
                        selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == folder.id,
                        leadingDotColor = Color(folder.colorArgb),
                        trailingBadge = if (folderCount > 0) "$folderCount" else null,
                        onClick = { onSelectFolder(folder.id) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quiet minimal offline storage bar at the bottom of rail
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$totalActiveCount note${if (totalActiveCount == 1) "" else "s"} · ${formatStorageMb(uiState.storageUsedBytes)}",
                    fontSize = 11.sp,
                    color = theme.mutedText
                )
                val progress = (uiState.storageUsedBytes.toFloat() / (50f * 1024f * 1024f)).coerceIn(0.08f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(theme.border.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(theme.accentGradientBrush())
                    )
                }
            }
        }

        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(theme.border))
    }
}

@Composable
private fun VeloCalmHeroRow(
    totalNotebooks: Int,
    totalPages: Int,
    onNewDocument: () -> Unit,
    onQuickNote: () -> Unit,
    onImportPdf: () -> Unit
) {
    val theme = LocalVeloTheme.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "SLATENOTE",
                style = TextStyle(
                    brush = theme.wordmarkBrush(),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = (-1.8).sp
                ),
                maxLines = 1
            )
            Text(
                text = "$totalNotebooks Notebook${if (totalNotebooks == 1) "" else "s"} · $totalPages Page${if (totalPages == 1) "" else "s"}",
                fontSize = 13.sp,
                color = theme.mutedText
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VeloChromeButton(
                text = "Quick Note",
                icon = Icons.Default.Bolt,
                onClick = onQuickNote,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            )
            VeloChromeButton(
                text = "Import PDF",
                icon = Icons.Default.PictureAsPdf,
                onClick = onImportPdf,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            )
            VeloChromeButton(
                text = "New",
                icon = Icons.Default.Add,
                accentHighlight = true,
                onClick = onNewDocument,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
            )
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
            .clip(RoundedCornerShape(4.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.border, RoundedCornerShape(4.dp))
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
                    activeSelection -> "${uiState.selectedLibraryNotebookIds.size} Selected"
                    uiState.destination == LibraryDestination.TRASH -> "Trash"
                    uiState.searchQuery.isNotBlank() -> "Results for \"${uiState.searchQuery}\""
                    currentFolder != null -> currentFolder.name
                    else -> "Workspace"
                }
                Text(text = heading, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = theme.text)
                Text(
                    text = "$resultCount item${if (resultCount == 1) "" else "s"}",
                    fontSize = 11.5.sp,
                    color = theme.mutedText
                )
            }
        }

        if (activeSelection) {
            val hasSel = uiState.selectedLibraryNotebookIds.isNotEmpty()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (uiState.destination != LibraryDestination.TRASH) {
                    if (hasSel) {
                        VeloChromeButton(text = "Move", icon = Icons.AutoMirrored.Filled.DriveFileMove, onClick = onBatchMove)
                        VeloChromeButton(text = "Trash", icon = Icons.Default.Delete, onClick = onBatchTrash)
                    }
                } else if (hasSel) {
                    VeloChromeButton(text = "Delete", icon = Icons.Default.DeleteForever, onClick = onBatchDeleteForever)
                }
                VeloChromeButton(text = "Done", accentHighlight = true, onClick = onDoneSelect)
            }
        } else if (uiState.destination == LibraryDestination.TRASH) {
            VeloChromeButton(text = "Empty Trash", icon = Icons.Default.DeleteForever, onClick = onEmptyTrash)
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
            .width(194.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(folder.colorArgb))
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.name, color = theme.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "$notebookCount item${if (notebookCount == 1) "" else "s"}",
                color = theme.mutedText,
                fontSize = 11.sp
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
 * Calm, spacious Liquid Glass Tile matching VeloBrowser's `.tile` design:
 * clean translucent tinted glass card, orb refraction, diagonal glass sheen,
 * crisp upper-left kicker, transparent micro actions, and clean bottom title.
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
            .height(168.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val kicker = when {
                    notebook.isPdfBacked -> "PDF"
                    notebook.documentKind == DocumentKind.WHITEBOARD -> "BOARD"
                    notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "DOC"
                    else -> notebook.defaultTemplate.label.uppercase(Locale.US)
                }
                Text(
                    text = kicker,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )

                if (selectionMode) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isTrash) {
                            IconButton(onClick = onToggleStar, modifier = Modifier.size(26.dp)) {
                                Icon(
                                    imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = if (notebook.starred) Color(0xFFFDE047) else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(26.dp)) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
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
                    notebook.documentKind == DocumentKind.WHITEBOARD -> "Infinite Board · ${formatShortDate(notebook.updatedAt)}"
                    notebook.documentKind == DocumentKind.TEXT_DOCUMENT -> "Text Document · ${formatShortDate(notebook.updatedAt)}"
                    else -> "${notebook.pageIds.size} pg · ${formatShortDate(notebook.updatedAt)}"
                }
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 11.5.sp,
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
            .clip(RoundedCornerShape(4.dp))
            .background(if (isSelected) theme.tabActive else theme.cardSurface)
            .border(1.dp, if (isSelected) theme.highlight else theme.border, RoundedCornerShape(4.dp))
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
            .background(theme.omniboxBg.copy(alpha = 0.74f))
            .border(1.dp, theme.border, RoundedCornerShape(14.dp))
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (destination == LibraryDestination.TRASH) Icons.Default.Delete else Icons.Default.Description,
            contentDescription = null,
            tint = theme.mutedText,
            modifier = Modifier.size(46.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = when {
                isSearching -> "No matching documents found"
                destination == LibraryDestination.FAVORITES -> "No starred documents yet"
                destination == LibraryDestination.TRASH -> "Trash is empty"
                else -> "Create your first notebook or board"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = theme.text
        )
        Spacer(Modifier.height(14.dp))
        if (destination == LibraryDestination.ALL_DOCUMENTS && !isSearching) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VeloChromeButton(text = "New Notebook", accentHighlight = true, onClick = onCreateNotebook)
                VeloChromeButton(text = "Whiteboard", onClick = onCreateWhiteboard)
                VeloChromeButton(text = "Import PDF", onClick = onImportPdf)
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
