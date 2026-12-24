package com.slatenote.app.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CreateNewFolder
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.FolderItem
import com.slatenote.app.model.LibraryDestination
import com.slatenote.app.model.LibrarySortOrder
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.ui.SlateNoteUiState
import com.slatenote.app.ui.SlateNoteViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    uiState: SlateNoteUiState,
    viewModel: SlateNoteViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var renameFolderTarget by remember { mutableStateOf<FolderItem?>(null) }
    var moveNotebookTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }

    val pdfImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPdfFromUri(context, uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportBackupZipToUri(context, uri)
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importBackupZipFromUri(context, uri)
        }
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 780.dp

        val sidebarContent: @Composable () -> Unit = {
            LibrarySidebar(
                uiState = uiState,
                onSelectDestination = { dest ->
                    viewModel.setDestination(dest)
                    scope.launch { drawerState.close() }
                },
                onSelectFolder = { fid ->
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
                        currentFolder = currentFolder,
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onNavigateUp = { viewModel.openFolder(currentFolder?.parentId) },
                        onQuickNote = { viewModel.quickCreateNote() },
                        onNewNotebook = { showNewNotebookDialog = true },
                        onImportPdf = { pdfImportLauncher.launch(arrayOf("application/pdf")) },
                        onSearchChanged = { viewModel.updateSearchQuery(it) },
                        onSortChanged = { viewModel.setSortOrder(it) },
                        onToggleGrid = { viewModel.toggleGridView() },
                        onEmptyTrash = { confirmEmptyTrash = true }
                    )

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
                                    onRename = { renameFolderTarget = folder },
                                    onDelete = { viewModel.deleteFolder(folder.id) }
                                )
                            }
                        }
                    }

                    if (childFolders.isEmpty() && visibleNotebooks.isEmpty()) {
                        EmptyLibraryView(
                            destination = uiState.destination,
                            isSearching = uiState.searchQuery.isNotBlank(),
                            onCreateNotebook = { showNewNotebookDialog = true },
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
                                NotebookGridCard(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    onOpen = {
                                        if (!nb.trashed) viewModel.openNotebook(nb.id)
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
                                NotebookListRow(
                                    notebook = nb,
                                    isTrash = uiState.destination == LibraryDestination.TRASH,
                                    onOpen = { if (!nb.trashed) viewModel.openNotebook(nb.id) },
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
                    modifier = Modifier
                        .width(264.dp)
                        .fillMaxHeight(),
                    tonalElevation = 2.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    sidebarContent()
                }
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                )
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
            onDismiss = { showNewNotebookDialog = false },
            onCreate = { title, cover, template, color, size ->
                showNewNotebookDialog = false
                viewModel.createAndOpenNotebook(title, cover, template, color, size)
            }
        )
    }

    if (showNewFolderDialog) {
        TextPromptDialog(
            title = "New Folder",
            initialValue = "",
            label = "Folder name",
            confirmLabel = "Create",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                showNewFolderDialog = false
                viewModel.createFolder(name)
            }
        )
    }

    renameFolderTarget?.let { target ->
        TextPromptDialog(
            title = "Rename Folder",
            initialValue = target.name,
            label = "Folder name",
            confirmLabel = "Save",
            onDismiss = { renameFolderTarget = null },
            onConfirm = { name ->
                renameFolderTarget = null
                viewModel.renameFolder(target.id, name)
            }
        )
    }

    renameNotebookTarget?.let { target ->
        TextPromptDialog(
            title = "Rename Notebook",
            initialValue = target.title,
            label = "Notebook title",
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
            notebook = target,
            folders = uiState.library.folders,
            onDismiss = { moveNotebookTarget = null },
            onMove = { folderId ->
                moveNotebookTarget = null
                viewModel.moveNotebookToFolder(target.id, folderId)
            }
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text("Empty Trash?") },
            text = { Text("All notebooks in Trash will be permanently deleted.") },
            confirmButton = {
                Button(onClick = {
                    confirmEmptyTrash = false
                    viewModel.emptyTrash()
                }) {
                    Text("Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") }
            }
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Draw,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "SlateNote",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Moto Pen Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val totalCount = uiState.library.notebooks.count { !it.trashed }
        val favCount = uiState.library.notebooks.count { !it.trashed && it.starred }
        val trashCount = uiState.library.notebooks.count { it.trashed }

        NavigationDrawerItem(
            label = { Text("All Documents ($totalCount)") },
            selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS && uiState.currentFolderId == null,
            onClick = {
                onSelectDestination(LibraryDestination.ALL_DOCUMENTS)
                onSelectFolder(null)
            },
            icon = { Icon(Icons.Default.Description, null) }
        )
        NavigationDrawerItem(
            label = { Text("Favorites ($favCount)") },
            selected = uiState.destination == LibraryDestination.FAVORITES,
            onClick = { onSelectDestination(LibraryDestination.FAVORITES) },
            icon = { Icon(Icons.Default.Star, null) }
        )
        NavigationDrawerItem(
            label = { Text("Trash ($trashCount)") },
            selected = uiState.destination == LibraryDestination.TRASH,
            onClick = { onSelectDestination(LibraryDestination.TRASH) },
            icon = { Icon(Icons.Default.Delete, null) }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FOLDERS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onNewFolder, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", modifier = Modifier.size(18.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            uiState.library.folders.sortedBy { it.name.lowercase() }.forEach { folder ->
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = folder.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    selected = uiState.destination == LibraryDestination.ALL_DOCUMENTS &&
                        uiState.currentFolderId == folder.id,
                    onClick = { onSelectFolder(folder.id) },
                    icon = {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color(folder.colorArgb)
                        )
                    }
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportBackup,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Archive, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Backup", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onImportBackup,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Unarchive, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LibraryTopBar(
    isWideTablet: Boolean,
    uiState: SlateNoteUiState,
    currentFolder: FolderItem?,
    onOpenMenu: () -> Unit,
    onNavigateUp: () -> Unit,
    onQuickNote: () -> Unit,
    onNewNotebook: () -> Unit,
    onImportPdf: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSortChanged: (LibrarySortOrder) -> Unit,
    onToggleGrid: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isWideTablet) {
                        IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    }
                    if (currentFolder != null && uiState.destination == LibraryDestination.ALL_DOCUMENTS) {
                        IconButton(onClick = onNavigateUp) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up")
                        }
                    }
                    val title = when (uiState.destination) {
                        LibraryDestination.ALL_DOCUMENTS -> currentFolder?.name ?: "All Documents"
                        LibraryDestination.FAVORITES -> "Favorites"
                        LibraryDestination.TRASH -> "Trash"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.destination == LibraryDestination.TRASH) {
                        OutlinedButton(onClick = onEmptyTrash) {
                            Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Empty Trash")
                        }
                    } else {
                        FilledTonalButton(onClick = onQuickNote) {
                            Icon(Icons.Default.Bolt, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Quick Note")
                        }
                        FilledTonalButton(onClick = onImportPdf) {
                            Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import PDF")
                        }
                        Button(onClick = onNewNotebook) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Notebook")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChanged,
                    placeholder = { Text("Search notebooks & typed text...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    OutlinedButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(uiState.sortOrder.label)
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        LibrarySortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChanged(order)
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = onToggleGrid) {
                    Icon(
                        imageVector = if (uiState.isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle View"
                    )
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
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = Color(folder.colorArgb),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$notebookCount item${if (notebookCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Folder Menu", modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        onClick = {
                            menuOpen = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotebookGridCard(
    notebook: NotebookSummary,
    isTrash: Boolean,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(14.dp))
        ) {
            NotebookCoverArtwork(
                title = notebook.title,
                coverStyle = notebook.coverStyle,
                isPdfBacked = notebook.isPdfBacked,
                pageCount = notebook.pageIds.size,
                modifier = Modifier.fillMaxSize()
            )

            if (!isTrash) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 4.dp, end = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notebook.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${notebook.pageIds.size} pg · ${formatShortDate(notebook.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 64.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                NotebookCoverArtwork(
                    title = "",
                    coverStyle = notebook.coverStyle,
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
                    "${notebook.pageIds.size} pages · ${notebook.defaultTemplate.label} · Updated ${formatShortDate(notebook.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isTrash) {
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (notebook.starred) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (notebook.starred) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options")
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
                onClick = {
                    onDismiss()
                    onRestore()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete Forever", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Default.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    onDismiss()
                    onDeleteForever()
                }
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
    isPdfBacked: Boolean,
    pageCount: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = Color(coverStyle.primaryArgb),
                cornerRadius = CornerRadius(18f, 18f)
            )
            // Left spine binding strip
            val spineW = size.width * 0.13f
            drawRect(
                color = Color(coverStyle.spineArgb),
                topLeft = Offset.Zero,
                size = Size(spineW, size.height)
            )
            // Decorative horizontal accent band
            drawRect(
                color = Color(coverStyle.accentArgb).copy(alpha = 0.85f),
                topLeft = Offset(spineW, size.height * 0.66f),
                size = Size(size.width - spineW, size.height * 0.06f)
            )
        }

        if (!compact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 30.dp, end = 14.dp, top = 22.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color(coverStyle.textArgb).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = title,
                        color = Color(coverStyle.textArgb),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPdfBacked) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "PDF",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Text(
                        text = "$pageCount p",
                        color = Color(coverStyle.textArgb).copy(alpha = 0.8f),
                        fontSize = 11.sp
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
    onImportPdf: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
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
                isSearching -> "No notebooks match your search"
                destination == LibraryDestination.FAVORITES -> "No starred notebooks yet"
                destination == LibraryDestination.TRASH -> "Trash is empty"
                else -> "Start your first Moto Pen notebook"
            },
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(14.dp))
        if (destination == LibraryDestination.ALL_DOCUMENTS && !isSearching) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onCreateNotebook) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Notebook")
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
    onDismiss: () -> Unit,
    onCreate: (String, CoverStyle, PaperTemplate, PaperColor, PageSizePreset) -> Unit
) {
    var title by remember { mutableStateOf("Untitled Notebook") }
    var selectedCover by remember { mutableStateOf(CoverStyle.MIDNIGHT_SLATE) }
    var selectedTemplate by remember { mutableStateOf(PaperTemplate.RULED) }
    var selectedPaperColor by remember { mutableStateOf(PaperColor.IVORY) }
    var selectedSize by remember { mutableStateOf(PageSizePreset.A4_PORTRAIT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Notebook") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotebookCoverArtwork(
                        title = title.ifBlank { "Notebook" },
                        coverStyle = selectedCover,
                        isPdfBacked = false,
                        pageCount = 1,
                        modifier = Modifier
                            .width(104.dp)
                            .height(138.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Notebook Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Paper: ${selectedTemplate.label} · ${selectedPaperColor.label} · ${selectedSize.label}",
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
                                .size(38.dp)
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

                Text("Paper Tone", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaperColor.entries.forEach { color ->
                        val active = color == selectedPaperColor
                        FilterChip(
                            selected = active,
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
        },
        confirmButton = {
            Button(onClick = {
                onCreate(title, selectedCover, selectedTemplate, selectedPaperColor, selectedSize)
            }) {
                Text("Create & Open")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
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
            Button(
                onClick = { onConfirm(value) },
                enabled = value.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MoveNotebookDialog(
    notebook: NotebookSummary,
    folders: List<FolderItem>,
    onDismiss: () -> Unit,
    onMove: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move \"${notebook.title}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { onMove(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Root (All Documents)", modifier = Modifier.fillMaxWidth())
                }
                folders.sortedBy { it.name.lowercase() }.forEach { f ->
                    TextButton(
                        onClick = { onMove(f.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Folder, null, tint = Color(f.colorArgb))
                        Spacer(Modifier.width(8.dp))
                        Text(f.name, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun formatShortDate(millis: Long): String {
    return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
}
