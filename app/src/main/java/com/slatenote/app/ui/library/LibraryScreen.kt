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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.FolderItem
import com.slatenote.app.model.LibraryDestination
import com.slatenote.app.model.LibrarySortOrder
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FOLDER_COLORS = listOf(
    0xFF0284C7L,
    0xFF2563EBL,
    0xFF059669L,
    0xFFD97706L,
    0xFFDC2626L,
    0xFF7C3AEDL,
    0xFFDB2777L,
    0xFF475569L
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

    val childFolders = remember(uiState.library.folders, uiState.currentFolderId, uiState.destination, uiState.searchQuery) {
        if (uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.searchQuery.isBlank()) {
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
        uiState.currentFolderId,
        uiState.sortOrder,
        uiState.searchQuery,
        uiState.searchMatchedNotebookIds
    ) {
        val base = when (uiState.destination) {
            LibraryDestination.ALL_DOCUMENTS -> {
                if (uiState.searchQuery.isNotBlank()) {
                    uiState.library.notebooks.filter { nb ->
                        !nb.trashed && (
                            nb.title.contains(uiState.searchQuery, ignoreCase = true) ||
                                nb.id in uiState.searchMatchedNotebookIds
                            )
                    }
                } else {
                    uiState.library.notebooks.filter { !it.trashed && it.folderId == uiState.currentFolderId }
                }
            }
            LibraryDestination.FAVORITES -> uiState.library.notebooks.filter { !it.trashed && it.starred }
            LibraryDestination.TRASH -> uiState.library.notebooks.filter { it.trashed }
        }
        when (uiState.sortOrder) {
            LibrarySortOrder.RECENT -> base.sortedByDescending { it.updatedAt }
            LibrarySortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
            LibrarySortOrder.CREATED -> base.sortedByDescending { it.createdAt }
        }
    }

    val activeSelection = isSelectionMode || uiState.selectedLibraryNotebookIds.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 780.dp

        val sidebarContent: @Composable () -> Unit = {
            LibrarySidebar(
                uiState = uiState,
                onSelectDestination = { dest ->
                    isSelectionMode = false
                    viewModel.setDestination(dest)
                    scope.launch { drawerState.close() }
                },
                onSelectFolder = { fid ->
                    isSelectionMode = false
                    viewModel.openFolder(fid)
                    scope.launch { drawerState.close() }
                },
                onNewFolder = { showNewFolderDialog = true },
                onExportBackup = { backupExportLauncher.launch("SlateNote_Backup.zip") },
                onImportBackup = { backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }
            )
        }

        val mainGridContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LibraryTopBar(
                        isWideTablet = isWideTablet,
                        uiState = uiState,
                        documentCount = visibleNotebooks.size,
                        currentFolder = currentFolder,
                        activeSelection = activeSelection,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onNavigateUp = { viewModel.openFolder(currentFolder?.parentId) },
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
                        onBatchMove = { showBatchMoveDialog = true },
                        onBatchTrash = {
                            viewModel.batchTrashSelectedNotebooks()
                            isSelectionMode = false
                        },
                        onBatchDeleteForever = {
                            viewModel.batchDeleteSelectedForever()
                            isSelectionMode = false
                        },
                        onEmptyTrash = { confirmEmptyTrash = true }
                    )

                    if (uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.searchQuery.isBlank() && !activeSelection) {
                        StudioCreateRow(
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

                    if (childFolders.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(childFolders, key = { it.id }) { folder ->
                                val count = uiState.library.notebooks.count {
                                    !it.trashed && it.folderId == folder.id
                                }
                                FolderCard(
                                    folder = folder,
                                    notebookCount = count,
                                    onOpen = { viewModel.openFolder(folder.id) },
                                    onEdit = { editFolderTarget = folder },
                                    onDelete = { viewModel.deleteFolder(folder.id) }
                                )
                            }
                        }
                    }

                    if (childFolders.isEmpty() && visibleNotebooks.isEmpty()) {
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
                    } else if (uiState.isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 185.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            items(visibleNotebooks, key = { it.id }) { nb ->
                                val selected = nb.id in uiState.selectedLibraryNotebookIds
                                NotebookGridCard(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    selectionMode = activeSelection,
                                    isSelected = selected,
                                    onOpen = {
                                        if (activeSelection) {
                                            viewModel.toggleLibrarySelection(nb.id)
                                        } else if (!nb.trashed) {
                                            viewModel.openNotebook(nb.id)
                                        }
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
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleNotebooks, key = { it.id }) { nb ->
                                val selected = nb.id in uiState.selectedLibraryNotebookIds
                                NotebookListRow(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    selectionMode = activeSelection,
                                    isSelected = selected,
                                    onOpen = {
                                        if (activeSelection) {
                                            viewModel.toggleLibrarySelection(nb.id)
                                        } else if (!nb.trashed) {
                                            viewModel.openNotebook(nb.id)
                                        }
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
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier.width(264.dp).fillMaxHeight(),
                    tonalElevation = 2.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    sidebarContent()
                }
                HorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                Box(modifier = Modifier.weight(1f)) {
                    mainGridContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                        sidebarContent()
                    }
                }
            ) {
                mainGridContent()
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
    onSelectDestination: (LibraryDestination) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onNewFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            // Modern Studio Hero Brand Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("SlateNote", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Moto Pen Pro Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val totalCount = uiState.library.notebooks.count { !it.trashed }
            val favCount = uiState.library.notebooks.count { !it.trashed && it.starred }
            val trashCount = uiState.library.notebooks.count { it.trashed }

            SidebarNavRow(
                label = "All Documents",
                count = totalCount,
                icon = Icons.Default.Description,
                selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == null,
                onClick = {
                    onSelectDestination(LibraryDestination.ALL_DOCUMENTS)
                    onSelectFolder(null)
                }
            )
            SidebarNavRow(
                label = "Favorites",
                count = favCount,
                icon = Icons.Default.Star,
                selected = uiState.destination == LibraryDestination.FAVORITES,
                onClick = { onSelectDestination(LibraryDestination.FAVORITES) }
            )
            SidebarNavRow(
                label = "Trash",
                count = trashCount,
                icon = Icons.Default.Delete,
                selected = uiState.destination == LibraryDestination.TRASH,
                onClick = { onSelectDestination(LibraryDestination.TRASH) }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "FOLDERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(onClick = onNewFolder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.CreateNewFolder,
                            contentDescription = "New Folder",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "New",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                uiState.library.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                    val folderDocCount = uiState.library.notebooks.count { !it.trashed && it.folderId == folder.id }
                    NavigationDrawerItem(
                        label = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (folderDocCount > 0) {
                                    Text(
                                        "$folderDocCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                        icon = { Icon(Icons.Default.Folder, contentDescription = null, tint = Color(folder.colorArgb)) },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportBackup,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Archive, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Backup", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Unarchive, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restore", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, null) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun StudioCreateRow(
    onNewNotebook: () -> Unit,
    onQuickNote: () -> Unit,
    onNewWhiteboard: () -> Unit,
    onNewTextDoc: () -> Unit,
    onImportPdf: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioHeroActionTile(
            title = "New Notebook",
            subtitle = "Templates & covers",
            icon = Icons.Default.AutoStories,
            accentColor = Color(0xFF2563EB),
            isPrimary = true,
            onClick = onNewNotebook
        )
        StudioHeroActionTile(
            title = "Quick Note",
            subtitle = "Instant ink sheet",
            icon = Icons.Default.Bolt,
            accentColor = Color(0xFFD97706),
            onClick = onQuickNote
        )
        StudioHeroActionTile(
            title = "Infinite Board",
            subtitle = "Freeform diagram",
            icon = Icons.Default.Dashboard,
            accentColor = Color(0xFF0D9488),
            onClick = onNewWhiteboard
        )
        StudioHeroActionTile(
            title = "Text Doc",
            subtitle = "Notes & blocks",
            icon = Icons.AutoMirrored.Filled.Article,
            accentColor = Color(0xFF7C3AED),
            onClick = onNewTextDoc
        )
        StudioHeroActionTile(
            title = "Import PDF",
            subtitle = "Mark up documents",
            icon = Icons.Default.PictureAsPdf,
            accentColor = Color(0xFFE11D48),
            onClick = onImportPdf
        )
    }
}

@Composable
private fun StudioHeroActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isPrimary) accentColor else MaterialTheme.colorScheme.surface,
        shadowElevation = if (isPrimary) 4.dp else 1.dp,
        modifier = Modifier
            .width(172.dp)
            .border(
                width = 1.dp,
                color = if (isPrimary) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isPrimary) Color.White.copy(alpha = 0.22f)
                        else accentColor.copy(alpha = 0.13f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isPrimary) Color.White else accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isPrimary) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = if (isPrimary) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LibraryTopBar(
    isWideTablet: Boolean,
    uiState: SlateNoteUiState,
    documentCount: Int,
    currentFolder: FolderItem?,
    activeSelection: Boolean,
    onOpenMenu: () -> Unit,
    onNavigateUp: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSortChanged: (LibrarySortOrder) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSelectMode: () -> Unit,
    onBatchMove: () -> Unit,
    onBatchTrash: () -> Unit,
    onBatchDeleteForever: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (!isWideTablet) {
                    IconButton(onClick = onOpenMenu) { Icon(Icons.Default.Menu, contentDescription = "Menu") }
                }
                if (currentFolder != null && uiState.destination == LibraryDestination.ALL_DOCUMENTS) {
                    IconButton(onClick = onNavigateUp) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up") }
                }
                val title = when {
                    activeSelection -> "${uiState.selectedLibraryNotebookIds.size} Selected"
                    uiState.destination == LibraryDestination.ALL_DOCUMENTS -> currentFolder?.name ?: "Library"
                    uiState.destination == LibraryDestination.FAVORITES -> "Favorites"
                    else -> "Trash"
                }
                Column {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "$documentCount item${if (documentCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activeSelection) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val hasSel = uiState.selectedLibraryNotebookIds.isNotEmpty()
                    if (uiState.destination != LibraryDestination.TRASH) {
                        FilledTonalButton(onClick = onBatchMove, enabled = hasSel) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Move")
                        }
                        OutlinedButton(onClick = onBatchTrash, enabled = hasSel) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Trash")
                        }
                    } else {
                        OutlinedButton(onClick = onBatchDeleteForever, enabled = hasSel) {
                            Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                    TextButton(onClick = onToggleSelectMode) { Text("Done") }
                }
            } else if (uiState.destination == LibraryDestination.TRASH) {
                OutlinedButton(onClick = onEmptyTrash, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Empty Trash")
                }
            }
        }

        // Studio Pill Search + Segmented Utility Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text("Search notebooks, stickers & handwritten text...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Search", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.weight(1f)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleSelectMode) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Select Multiple",
                            tint = if (activeSelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        TextButton(onClick = { sortMenuExpanded = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(uiState.sortOrder.label, fontSize = 13.sp)
                        }
                        DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                            LibrarySortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = { sortMenuExpanded = false; onSortChanged(order) }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onToggleGrid) {
                        Icon(
                            imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle View",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCard(
    folder: FolderItem,
    notebookCount: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.width(210.dp).clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Folder, contentDescription = null, tint = Color(folder.colorArgb), modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(folder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$notebookCount item${if (notebookCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Folder Menu", modifier = Modifier.size(18.dp))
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotebookGridCard(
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isSelected) 3.dp else 0.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            NotebookCoverArtwork(
                title = notebook.title,
                coverStyle = notebook.coverStyle,
                documentKind = notebook.documentKind,
                isPdfBacked = notebook.isPdfBacked,
                pageCount = notebook.pageIds.size,
                modifier = Modifier.fillMaxSize()
            )

            if (selectionMode) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp)
                )
            } else if (!isTrash) {
                IconButton(
                    onClick = onToggleStar,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.25f))
                ) {
                    Icon(
                        imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (notebook.starred) Color(0xFFFACC15) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(notebook.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = when (notebook.documentKind) {
                    DocumentKind.WHITEBOARD -> "Whiteboard · ${formatShortDate(notebook.updatedAt)}"
                    DocumentKind.TEXT_DOCUMENT -> "Text Doc · ${formatShortDate(notebook.updatedAt)}"
                    DocumentKind.NOTEBOOK -> "${notebook.pageIds.size}p · ${notebook.pageFlowMode.label} · ${formatShortDate(notebook.updatedAt)}"
                }
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options", modifier = Modifier.size(18.dp))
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(width = 48.dp, height = 64.dp).clip(RoundedCornerShape(8.dp))) {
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
                Text(notebook.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${notebook.documentKind.label} · ${notebook.pageIds.size} pg · Updated ${formatShortDate(notebook.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selectionMode) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            } else if (!isTrash) {
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (notebook.starred) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Options") }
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 8.dp else 16.dp))
            .border(
                width = 1.dp,
                color = Color.Black.copy(alpha = 0.08f),
                shape = RoundedCornerShape(if (compact) 8.dp else 16.dp)
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseColor = Color(coverStyle.primaryArgb)
            val spineColor = Color(coverStyle.spineArgb)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(baseColor, baseColor.copy(alpha = 0.88f), spineColor.copy(alpha = 0.72f))
                ),
                cornerRadius = CornerRadius(if (compact) 10f else 20f, if (compact) 10f else 20f)
            )
            val spineW = size.width * 0.13f
            drawRect(color = spineColor, topLeft = Offset.Zero, size = Size(spineW, size.height))
            // Subtle leather spine crease sheen
            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = Offset(spineW + 1.5f, 0f),
                end = Offset(spineW + 1.5f, size.height),
                strokeWidth = 2f
            )
            // Classic accent belly band
            drawRect(
                color = Color(coverStyle.accentArgb).copy(alpha = 0.90f),
                topLeft = Offset(spineW, size.height * 0.72f),
                size = Size(size.width - spineW, size.height * 0.065f)
            )
        }

        if (!compact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 28.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.92f),
                    shadowElevation = 2.dp,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(0.92f)
                ) {
                    Text(
                        text = title,
                        color = Color(0xFF0F172A),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val badge = when {
                        isPdfBacked -> "PDF"
                        documentKind == DocumentKind.WHITEBOARD -> "BOARD"
                        documentKind == DocumentKind.TEXT_DOCUMENT -> "DOC"
                        else -> "NOTE"
                    }
                    Surface(color = Color.Black.copy(alpha = 0.36f), shape = RoundedCornerShape(7.dp)) {
                        Text(
                            text = badge,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(7.dp)) {
                        Text(
                            text = if (documentKind == DocumentKind.WHITEBOARD) "∞" else "${pageCount}p",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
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
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (destination == LibraryDestination.TRASH) Icons.Default.Delete else Icons.Default.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                isSearching -> "No documents match your search"
                destination == LibraryDestination.FAVORITES -> "No starred documents yet"
                destination == LibraryDestination.TRASH -> "Trash is empty"
                else -> "Start a Notebook, Whiteboard, or Text Doc"
            },
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(14.dp))
        if (destination == LibraryDestination.ALL_DOCUMENTS && !isSearching) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onCreateNotebook) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Notebook")
                }
                OutlinedButton(onClick = onCreateWhiteboard) {
                    Icon(Icons.Default.Dashboard, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Whiteboard")
                }
                OutlinedButton(onClick = onImportPdf) {
                    Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import PDF")
                }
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
                        modifier = Modifier.width(98.dp).height(130.dp)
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
    var colorArgb by remember { mutableLongStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Folder Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FOLDER_COLORS.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (colorArgb == c) 3.dp else 1.dp,
                                    color = if (colorArgb == c) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, colorArgb) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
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
                    Text("Root (All Documents)", modifier = Modifier.fillMaxWidth())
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

private fun formatShortDate(millis: Long): String {
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
}
