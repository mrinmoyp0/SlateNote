package com.slatenote.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.slatenote.app.BuildConfig
import com.slatenote.app.SlateNoteApp
import com.slatenote.app.ink.ActiveStroke
import com.slatenote.app.ink.BrushFactory
import com.slatenote.app.ink.LassoSelectionState
import com.slatenote.app.model.AudioClipItem
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.EditorTool
import com.slatenote.app.model.EraserMode
import com.slatenote.app.model.FolderItem
import com.slatenote.app.model.LibraryDestination
import com.slatenote.app.model.LibraryFilterTab
import com.slatenote.app.model.LibrarySnapshot
import com.slatenote.app.model.LibrarySortOrder
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.OutlineNode
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.RecentNotePreview
import com.slatenote.app.model.ShapeKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.model.TextDocBlock
import com.slatenote.app.model.WHITEBOARD_CANVAS_SIZE
import com.slatenote.app.pdf.PdfDocumentController
import com.slatenote.app.ui.canvas.WhiteboardMinimapState
import com.slatenote.app.update.AppUpdateManager
import com.slatenote.app.update.AppUpdateRelease
import com.slatenote.app.update.InstallLaunchOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableRelease: AppUpdateRelease? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadedApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null,
    val lastStatusSummary: String? = null
)

data class StylusTelemetry(
    val pressure: Float = 0f,
    val tiltDegrees: Float = 0f,
    val lastButtonSignal: String = "Press stylus side button to test",
    val eventCount: Int = 0
)

data class SlateNoteUiState(
    val isInitialized: Boolean = false,
    val library: LibrarySnapshot = LibrarySnapshot(),
    val config: PenWorkspaceConfig = PenWorkspaceConfig(),
    val destination: LibraryDestination = LibraryDestination.ALL_DOCUMENTS,
    val filterTab: LibraryFilterTab = LibraryFilterTab.ALL,
    val currentFolderId: String? = null,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENT,
    val isGridView: Boolean = true,
    val searchQuery: String = "",
    val searchMatchedNotebookIds: Set<String> = emptySet(),
    val selectedLibraryNotebookIds: Set<String> = emptySet(),
    val recentPreviews: Map<String, RecentNotePreview> = emptyMap(),
    val storageUsedBytes: Long = 0L,

    // Editor state
    val openNotebook: NotebookSummary? = null,
    val openPages: List<NotePageData> = emptyList(),
    val currentPageIndex: Int = 0,
    val scrollToPageNonce: Long = 0L,
    val scrollTargetPageIndex: Int = 0,
    val activeTool: EditorTool = EditorTool.PEN,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val zoom: Float = 1f,
    val lassoSelection: LassoSelectionState = LassoSelectionState(),
    val selectedTextBox: NoteTextBox? = null,
    val selectedImage: NoteImageItem? = null,
    val selectedSticker: NoteStickerItem? = null,
    val selectedTape: NoteTapeItem? = null,
    val minimapState: WhiteboardMinimapState? = null,
    val stylusTelemetry: StylusTelemetry = StylusTelemetry(),
    val updateUiState: UpdateUiState = UpdateUiState(),
    val isBusy: Boolean = false,
    val statusMessage: String? = null
) {
    val currentPage: NotePageData?
        get() = openPages.getOrNull(currentPageIndex)
}

class SlateNoteViewModel(application: Application) : AndroidViewModel(application) {

    val repository = (application as SlateNoteApp).repository

    private val _uiState = MutableStateFlow(SlateNoteUiState())
    val uiState: StateFlow<SlateNoteUiState> = _uiState.asStateFlow()

    private var saveDebounceJob: Job? = null
    private var searchJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var hasCheckedAutoUpdateThisProcess: Boolean = false
    private val dirtyPageIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.initialize()
            _uiState.update { it.copy(isInitialized = true) }
            maybeAutoCheckForUpdatesOnLaunch()
        }
        viewModelScope.launch {
            repository.libraryFlow.collect { lib ->
                val previews = repository.loadRecentNotePreviews(limit = 8)
                val usedBytes = repository.computeStorageUsedBytes()
                _uiState.update { state ->
                    val updatedOpen = state.openNotebook?.let { cur ->
                        lib.notebooks.find { it.id == cur.id } ?: cur
                    }
                    state.copy(
                        library = lib,
                        openNotebook = updatedOpen,
                        recentPreviews = previews,
                        storageUsedBytes = usedBytes
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.configFlow.collect { cfg ->
                _uiState.update { it.copy(config = cfg) }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun setDestination(dest: LibraryDestination) {
        _uiState.update {
            it.copy(
                destination = dest,
                filterTab = when (dest) {
                    LibraryDestination.FAVORITES -> LibraryFilterTab.FAVORITES
                    else -> if (it.filterTab == LibraryFilterTab.FAVORITES) LibraryFilterTab.ALL else it.filterTab
                },
                currentFolderId = if (dest == LibraryDestination.ALL_DOCUMENTS) it.currentFolderId else null,
                selectedLibraryNotebookIds = emptySet()
            )
        }
    }

    fun setFilterTab(tab: LibraryFilterTab) {
        _uiState.update {
            val dest = if (tab == LibraryFilterTab.FAVORITES) LibraryDestination.FAVORITES else LibraryDestination.ALL_DOCUMENTS
            it.copy(
                filterTab = tab,
                destination = dest,
                selectedLibraryNotebookIds = emptySet()
            )
        }
    }

    fun openFolder(folderId: String?) {
        _uiState.update {
            it.copy(
                destination = LibraryDestination.ALL_DOCUMENTS,
                currentFolderId = folderId,
                selectedLibraryNotebookIds = emptySet()
            )
        }
    }

    fun setSortOrder(order: LibrarySortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun toggleGridView() {
        _uiState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun toggleLibrarySelection(notebookId: String) {
        _uiState.update { s ->
            val next = if (notebookId in s.selectedLibraryNotebookIds) {
                s.selectedLibraryNotebookIds - notebookId
            } else {
                s.selectedLibraryNotebookIds + notebookId
            }
            s.copy(selectedLibraryNotebookIds = next)
        }
    }

    fun clearLibrarySelection() {
        _uiState.update { it.copy(selectedLibraryNotebookIds = emptySet()) }
    }

    fun batchMoveSelectedNotebooks(targetFolderId: String?) {
        val ids = _uiState.value.selectedLibraryNotebookIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            ids.forEach { id ->
                repository.updateNotebookSummary(id) { it.copy(folderId = targetFolderId, updatedAt = now) }
            }
            _uiState.update { it.copy(selectedLibraryNotebookIds = emptySet(), statusMessage = "Moved ${ids.size} item(s)") }
        }
    }

    fun batchTrashSelectedNotebooks() {
        val ids = _uiState.value.selectedLibraryNotebookIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            ids.forEach { id ->
                repository.updateNotebookSummary(id) { it.copy(trashed = true, updatedAt = now) }
            }
            _uiState.update { it.copy(selectedLibraryNotebookIds = emptySet(), statusMessage = "Moved ${ids.size} item(s) to Trash") }
        }
    }

    fun batchDeleteSelectedForever() {
        val ids = _uiState.value.selectedLibraryNotebookIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repository.deleteNotebookPermanently(it) }
            _uiState.update { it.copy(selectedLibraryNotebookIds = emptySet(), statusMessage = "Deleted ${ids.size} item(s)") }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchMatchedNotebookIds = emptySet()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(180)
            val matched = repository.searchTextContent(query)
            _uiState.update { it.copy(searchMatchedNotebookIds = matched) }
        }
    }

    fun createFolder(name: String, colorArgb: Long = 0xFF0284C7) {
        viewModelScope.launch {
            val parentId = _uiState.value.currentFolderId
            repository.createFolder(name, parentId, colorArgb)
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        viewModelScope.launch { repository.renameFolder(folderId, newName) }
    }

    fun recolorFolder(folderId: String, colorArgb: Long) {
        viewModelScope.launch {
            repository.updateFolder(folderId) { it.copy(colorArgb = colorArgb) }
        }
    }

    fun updateFolder(folderId: String, name: String, colorArgb: Long) {
        val clean = name.trim().ifBlank { return }
        viewModelScope.launch {
            repository.updateFolder(folderId) { it.copy(name = clean, colorArgb = colorArgb) }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            if (_uiState.value.currentFolderId == folderId) {
                _uiState.update { it.copy(currentFolderId = null) }
            }
            repository.deleteFolder(folderId)
        }
    }

    fun createAndOpenNotebook(
        title: String,
        documentKind: DocumentKind = DocumentKind.NOTEBOOK,
        pageFlowMode: PageFlowMode = PageFlowMode.CONTINUOUS,
        coverStyle: CoverStyle = CoverStyle.MIDNIGHT_SLATE,
        template: PaperTemplate = PaperTemplate.RULED,
        paperColor: PaperColor = PaperColor.IVORY,
        pageSize: PageSizePreset = PageSizePreset.A4_PORTRAIT
    ) {
        viewModelScope.launch {
            val folderId = _uiState.value.currentFolderId
            val summary = repository.createNotebook(
                title = title,
                folderId = folderId,
                documentKind = documentKind,
                pageFlowMode = pageFlowMode,
                coverStyle = coverStyle,
                template = template,
                paperColor = paperColor,
                pageSize = pageSize
            )
            openNotebook(summary.id)
        }
    }

    fun quickCreateNote() {
        val count = _uiState.value.library.notebooks.count { !it.trashed } + 1
        createAndOpenNotebook(
            title = "Quick Note $count",
            documentKind = DocumentKind.NOTEBOOK,
            coverStyle = CoverStyle.SAGE_BOTANICAL,
            template = PaperTemplate.RULED,
            paperColor = PaperColor.IVORY,
            pageSize = PageSizePreset.A4_PORTRAIT
        )
    }

    fun quickCreateWhiteboard() {
        val count = _uiState.value.library.notebooks.count { !it.trashed && it.documentKind == DocumentKind.WHITEBOARD } + 1
        createAndOpenNotebook(
            title = "Whiteboard $count",
            documentKind = DocumentKind.WHITEBOARD,
            coverStyle = CoverStyle.OCEAN_LINEN,
            template = PaperTemplate.WHITEBOARD_DOTS,
            paperColor = PaperColor.WHITE,
            pageSize = PageSizePreset.TABLET_WIDE
        )
    }

    fun quickCreateTextDocument() {
        val count = _uiState.value.library.notebooks.count { !it.trashed && it.documentKind == DocumentKind.TEXT_DOCUMENT } + 1
        createAndOpenNotebook(
            title = "Document $count",
            documentKind = DocumentKind.TEXT_DOCUMENT,
            coverStyle = CoverStyle.GRAPHITE_PRO,
            template = PaperTemplate.BLANK,
            paperColor = PaperColor.WHITE,
            pageSize = PageSizePreset.A4_PORTRAIT
        )
    }

    fun convertCurrentNotebookToWhiteboard() {
        val nb = _uiState.value.openNotebook ?: return
        val curPage = _uiState.value.currentPage ?: return
        if (nb.documentKind == DocumentKind.WHITEBOARD) return
        viewModelScope.launch {
            flushPendingSaves()
            val offsetX = (WHITEBOARD_CANVAS_SIZE - curPage.width) * 0.5f
            val offsetY = (WHITEBOARD_CANVAS_SIZE - curPage.height) * 0.5f
            val wbPage = curPage.copy(
                width = WHITEBOARD_CANVAS_SIZE,
                height = WHITEBOARD_CANVAS_SIZE,
                template = PaperTemplate.WHITEBOARD_DOTS,
                textBoxes = curPage.textBoxes.map { it.copy(x = it.x + offsetX, y = it.y + offsetY) },
                images = curPage.images.map { it.copy(x = it.x + offsetX, y = it.y + offsetY) },
                tapes = curPage.tapes.map { it.copy(x = it.x + offsetX, y = it.y + offsetY) },
                stickers = curPage.stickers.map { it.copy(x = it.x + offsetX, y = it.y + offsetY) }
            )
            val created = repository.createNotebook(
                title = "${nb.title} (Whiteboard)",
                folderId = nb.folderId,
                documentKind = DocumentKind.WHITEBOARD,
                coverStyle = nb.coverStyle,
                template = PaperTemplate.WHITEBOARD_DOTS,
                paperColor = curPage.paperColor,
                initialPages = listOf(wbPage)
            )
            openNotebook(created.id)
            _uiState.update { it.copy(statusMessage = "Converted page to infinite Whiteboard") }
        }
    }

    fun renameNotebook(notebookId: String, newTitle: String) {
        val clean = newTitle.trim().ifBlank { return }
        viewModelScope.launch {
            repository.updateNotebookSummary(notebookId) {
                it.copy(title = clean, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun toggleStarNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.updateNotebookSummary(notebookId) { it.copy(starred = !it.starred) }
        }
    }

    fun moveNotebookToFolder(notebookId: String, targetFolderId: String?) {
        viewModelScope.launch {
            repository.updateNotebookSummary(notebookId) {
                it.copy(folderId = targetFolderId, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun trashNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.updateNotebookSummary(notebookId) {
                it.copy(trashed = true, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun restoreNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.updateNotebookSummary(notebookId) {
                it.copy(trashed = false, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun duplicateNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.duplicateNotebook(notebookId)
            _uiState.update { it.copy(statusMessage = "Notebook duplicated") }
        }
    }

    fun deleteNotebookPermanently(notebookId: String) {
        viewModelScope.launch {
            repository.deleteNotebookPermanently(notebookId)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            _uiState.update { it.copy(statusMessage = "Trash emptied") }
        }
    }

    fun openNotebook(notebookId: String) {
        viewModelScope.launch {
            flushPendingSaves()
            val loaded = repository.loadNotebook(notebookId) ?: return@launch
            _uiState.update {
                it.copy(
                    openNotebook = loaded.first,
                    openPages = loaded.second,
                    currentPageIndex = 0,
                    scrollToPageNonce = it.scrollToPageNonce + 1L,
                    scrollTargetPageIndex = 0,
                    activeTool = EditorTool.PEN,
                    canUndo = false,
                    canRedo = false,
                    lassoSelection = LassoSelectionState(),
                    selectedTextBox = null,
                    selectedImage = null,
                    selectedSticker = null,
                    selectedTape = null,
                    minimapState = null
                )
            }
        }
    }

    fun closeNotebook() {
        viewModelScope.launch {
            flushPendingSaves()
            _uiState.update {
                it.copy(
                    openNotebook = null,
                    openPages = emptyList(),
                    currentPageIndex = 0,
                    lassoSelection = LassoSelectionState(),
                    selectedTextBox = null,
                    selectedImage = null,
                    selectedSticker = null,
                    selectedTape = null,
                    minimapState = null
                )
            }
        }
    }

    fun setPageFlowMode(mode: PageFlowMode) {
        val nb = _uiState.value.openNotebook ?: return
        if (nb.pageFlowMode == mode) return
        viewModelScope.launch {
            flushPendingSaves()
            repository.updateNotebookSummary(nb.id) {
                it.copy(pageFlowMode = mode, updatedAt = System.currentTimeMillis())
            }
            _uiState.update { s ->
                s.copy(
                    openNotebook = s.openNotebook?.copy(pageFlowMode = mode),
                    scrollToPageNonce = s.scrollToPageNonce + 1L,
                    scrollTargetPageIndex = s.currentPageIndex,
                    statusMessage = "Switched to ${mode.label}"
                )
            }
        }
    }

    fun onScrolledPageChanged(index: Int) {
        val pages = _uiState.value.openPages
        if (index in pages.indices && index != _uiState.value.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = index) }
        }
    }

    fun selectPage(index: Int) {
        val pages = _uiState.value.openPages
        if (index !in pages.indices) return
        val isContinuous = _uiState.value.openNotebook?.pageFlowMode == PageFlowMode.CONTINUOUS &&
            _uiState.value.openNotebook?.documentKind == DocumentKind.NOTEBOOK
        if (isContinuous) {
            _uiState.update {
                it.copy(
                    currentPageIndex = index,
                    scrollToPageNonce = it.scrollToPageNonce + 1L,
                    scrollTargetPageIndex = index
                )
            }
            return
        }
        if (index == _uiState.value.currentPageIndex) return
        viewModelScope.launch {
            flushPendingSaves()
            _uiState.update {
                it.copy(
                    currentPageIndex = index,
                    scrollToPageNonce = it.scrollToPageNonce + 1L,
                    scrollTargetPageIndex = index,
                    canUndo = false,
                    canRedo = false,
                    lassoSelection = LassoSelectionState(),
                    selectedTextBox = null,
                    selectedImage = null,
                    selectedSticker = null,
                    selectedTape = null
                )
            }
        }
    }

    fun selectPageById(pageId: String) {
        val idx = _uiState.value.openPages.indexOfFirst { it.id == pageId }
        if (idx >= 0) selectPage(idx)
    }

    fun addPage(
        template: PaperTemplate? = null,
        paperColor: PaperColor? = null,
        insertAfterCurrent: Boolean = true
    ) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        val cur = pages.getOrNull(_uiState.value.currentPageIndex)
        val newPage = NotePageData(
            width = if (nb.documentKind == DocumentKind.WHITEBOARD) WHITEBOARD_CANVAS_SIZE else nb.pageSize.width,
            height = if (nb.documentKind == DocumentKind.WHITEBOARD) WHITEBOARD_CANVAS_SIZE else nb.pageSize.height,
            template = template ?: cur?.template ?: nb.defaultTemplate,
            paperColor = paperColor ?: cur?.paperColor ?: nb.defaultPaperColor
        )
        val insertIdx = if (insertAfterCurrent) {
            (_uiState.value.currentPageIndex + 1).coerceAtMost(pages.size)
        } else {
            pages.size
        }
        val nextPages = pages.toMutableList().apply { add(insertIdx, newPage) }
            .mapIndexed { idx, p -> p.copy(pageNumber = idx + 1) }

        viewModelScope.launch {
            flushPendingSaves()
            repository.saveNotebookPagesOrderAndCreateMissing(nb.id, nextPages)
            val isContinuous = nb.pageFlowMode == PageFlowMode.CONTINUOUS && nb.documentKind == DocumentKind.NOTEBOOK
            _uiState.update {
                it.copy(
                    openPages = nextPages,
                    currentPageIndex = insertIdx,
                    scrollToPageNonce = it.scrollToPageNonce + 1L,
                    scrollTargetPageIndex = insertIdx,
                    canUndo = if (isContinuous) it.canUndo else false,
                    canRedo = if (isContinuous) it.canRedo else false,
                    lassoSelection = LassoSelectionState()
                )
            }
        }
    }

    fun duplicatePage(index: Int) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        val src = pages.getOrNull(index) ?: return
        val copyPage = src.copy(
            id = UUID.randomUUID().toString(),
            bookmarked = false
        )
        val insertIdx = (index + 1).coerceAtMost(pages.size)
        val nextPages = pages.toMutableList().apply { add(insertIdx, copyPage) }
            .mapIndexed { idx, p -> p.copy(pageNumber = idx + 1) }

        viewModelScope.launch {
            flushPendingSaves()
            repository.saveNotebookPagesOrderAndCreateMissing(nb.id, nextPages)
            _uiState.update {
                it.copy(
                    openPages = nextPages,
                    currentPageIndex = insertIdx,
                    statusMessage = "Page duplicated"
                )
            }
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        if (fromIndex !in pages.indices || toIndex !in pages.indices || fromIndex == toIndex) return
        val nextPages = pages.toMutableList().apply {
            val moved = removeAt(fromIndex)
            add(toIndex, moved)
        }.mapIndexed { idx, p -> p.copy(pageNumber = idx + 1) }

        val curId = _uiState.value.currentPage?.id
        val newCurIdx = nextPages.indexOfFirst { it.id == curId }.coerceAtLeast(0)
        viewModelScope.launch {
            flushPendingSaves()
            repository.saveNotebookPagesOrderAndCreateMissing(nb.id, nextPages)
            _uiState.update { it.copy(openPages = nextPages, currentPageIndex = newCurIdx) }
        }
    }

    fun deletePage(index: Int) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        if (pages.size <= 1 || index !in pages.indices) {
            _uiState.update { it.copy(statusMessage = "A notebook needs at least one page") }
            return
        }
        val nextPages = pages.toMutableList().apply { removeAt(index) }
            .mapIndexed { idx, p -> p.copy(pageNumber = idx + 1) }
        val nextIdx = _uiState.value.currentPageIndex.coerceIn(0, nextPages.lastIndex)
        viewModelScope.launch {
            flushPendingSaves()
            repository.saveNotebookPagesOrderAndCreateMissing(nb.id, nextPages)
            _uiState.update {
                it.copy(
                    openPages = nextPages,
                    currentPageIndex = nextIdx,
                    canUndo = false,
                    canRedo = false,
                    lassoSelection = LassoSelectionState()
                )
            }
        }
    }

    fun updateCurrentPageStyle(template: PaperTemplate, paperColor: PaperColor) {
        val nb = _uiState.value.openNotebook ?: return
        val idx = _uiState.value.currentPageIndex
        val page = _uiState.value.openPages.getOrNull(idx) ?: return
        val updated = page.copy(template = template, paperColor = paperColor)
        val nextPages = _uiState.value.openPages.toMutableList().apply { set(idx, updated) }
        _uiState.update { it.copy(openPages = nextPages) }
        viewModelScope.launch { repository.savePage(nb.id, updated) }
    }

    fun toggleBookmarkCurrentPage() {
        val nb = _uiState.value.openNotebook ?: return
        val idx = _uiState.value.currentPageIndex
        val page = _uiState.value.openPages.getOrNull(idx) ?: return
        val updated = page.copy(bookmarked = !page.bookmarked)
        val nextPages = _uiState.value.openPages.toMutableList().apply { set(idx, updated) }
        _uiState.update { it.copy(openPages = nextPages) }
        viewModelScope.launch { repository.savePage(nb.id, updated) }
    }

    // Outlines (multi-level collapsible table of contents)
    fun addOutlineNode(title: String, level: Int) {
        val nb = _uiState.value.openNotebook ?: return
        val page = _uiState.value.currentPage ?: return
        val clean = title.trim().ifBlank { return }
        val node = OutlineNode(title = clean, pageId = page.id, level = level.coerceIn(0, 2))
        viewModelScope.launch {
            repository.updateNotebookSummary(nb.id) {
                it.copy(outlines = it.outlines + node, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun toggleOutlineCollapsed(nodeId: String) {
        val nb = _uiState.value.openNotebook ?: return
        viewModelScope.launch {
            repository.updateNotebookSummary(nb.id) {
                it.copy(outlines = it.outlines.map { o -> if (o.id == nodeId) o.copy(collapsed = !o.collapsed) else o })
            }
        }
    }

    fun deleteOutlineNode(nodeId: String) {
        val nb = _uiState.value.openNotebook ?: return
        viewModelScope.launch {
            repository.updateNotebookSummary(nb.id) {
                it.copy(outlines = it.outlines.filterNot { o -> o.id == nodeId })
            }
        }
    }

    // Audio voice clips
    fun addAudioClip(fileName: String, title: String, durationMs: Long) {
        val nb = _uiState.value.openNotebook ?: return
        val pageId = _uiState.value.currentPage?.id
        val clip = AudioClipItem(
            fileName = fileName,
            title = title,
            durationMs = durationMs,
            pageId = pageId
        )
        viewModelScope.launch {
            repository.updateNotebookSummary(nb.id) {
                it.copy(audioClips = it.audioClips + clip, updatedAt = System.currentTimeMillis())
            }
        }
    }

    fun deleteAudioClip(clip: AudioClipItem) {
        val nb = _uiState.value.openNotebook ?: return
        viewModelScope.launch {
            repository.assetFile(nb.id, clip.fileName).delete()
            repository.updateNotebookSummary(nb.id) {
                it.copy(audioClips = it.audioClips.filterNot { c -> c.id == clip.id })
            }
        }
    }

    fun updateTextDocBlocks(blocks: List<TextDocBlock>) {
        val nb = _uiState.value.openNotebook ?: return
        val idx = _uiState.value.currentPageIndex
        val page = _uiState.value.openPages.getOrNull(idx) ?: return
        val updated = page.copy(textBlocks = blocks)
        val nextPages = _uiState.value.openPages.toMutableList().apply { set(idx, updated) }
        _uiState.update { it.copy(openPages = nextPages) }
        dirtyPageIds.add(page.id)
        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(450)
            persistDirtyPages(nb.id)
        }
    }

    fun onPageContentMutated(
        pageId: String,
        layers: List<NoteLayer>,
        strokes: List<ActiveStroke>,
        textBoxes: List<NoteTextBox>,
        images: List<NoteImageItem>,
        tapes: List<NoteTapeItem>,
        stickers: List<NoteStickerItem>
    ) {
        val nbId = _uiState.value.openNotebook?.id ?: return
        val idx = _uiState.value.openPages.indexOfFirst { it.id == pageId }
        if (idx < 0) return

        val serializedStrokes = strokes.map { active ->
            BrushFactory.encodeStroke(
                id = active.id,
                stroke = active.stroke,
                penStyleOverride = active.penStyle,
                rawColorArgbOverride = active.rawColorArgb,
                layerId = active.layerId
            )
        }
        val updatedPage = _uiState.value.openPages[idx].copy(
            layers = layers,
            strokes = serializedStrokes,
            textBoxes = textBoxes,
            images = images,
            tapes = tapes,
            stickers = stickers
        )
        val nextPages = _uiState.value.openPages.toMutableList().apply { set(idx, updatedPage) }
        _uiState.update { it.copy(openPages = nextPages) }
        dirtyPageIds.add(pageId)

        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(450)
            persistDirtyPages(nbId)
        }
    }

    fun flushPendingSavesSyncAsync() {
        viewModelScope.launch { flushPendingSaves() }
    }

    private suspend fun flushPendingSaves() {
        saveDebounceJob?.cancel()
        val nbId = _uiState.value.openNotebook?.id ?: return
        persistDirtyPages(nbId)
    }

    private suspend fun persistDirtyPages(notebookId: String) {
        if (dirtyPageIds.isEmpty()) return
        val idsToSave = dirtyPageIds.toSet()
        dirtyPageIds.clear()
        val pagesById = _uiState.value.openPages.associateBy { it.id }
        for (pid in idsToSave) {
            val p = pagesById[pid] ?: continue
            repository.savePage(notebookId, p)
        }
    }

    fun setTool(tool: EditorTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun updateUndoRedo(canUndo: Boolean, canRedo: Boolean) {
        _uiState.update { it.copy(canUndo = canUndo, canRedo = canRedo) }
    }

    fun updateZoom(zoom: Float) {
        _uiState.update { it.copy(zoom = zoom) }
    }

    fun updateSelection(selection: LassoSelectionState) {
        _uiState.update { it.copy(lassoSelection = selection) }
    }

    fun updateSelectedTextBox(tb: NoteTextBox?) {
        _uiState.update { it.copy(selectedTextBox = tb) }
    }

    fun updateSelectedImage(img: NoteImageItem?) {
        _uiState.update { it.copy(selectedImage = img) }
    }

    fun updateSelectedSticker(st: NoteStickerItem?) {
        _uiState.update { it.copy(selectedSticker = st) }
    }

    fun updateSelectedTape(tp: NoteTapeItem?) {
        _uiState.update { it.copy(selectedTape = tp) }
    }

    fun updateMinimap(minimap: WhiteboardMinimapState?) {
        _uiState.update { it.copy(minimapState = minimap) }
    }

    fun updateStylusTelemetry(pressure: Float, tiltDegrees: Float) {
        _uiState.update { s ->
            s.copy(
                stylusTelemetry = s.stylusTelemetry.copy(
                    pressure = pressure.coerceIn(0f, 1f),
                    tiltDegrees = tiltDegrees
                )
            )
        }
    }

    fun recordStylusButtonSignal(signal: String) {
        _uiState.update { s ->
            s.copy(
                stylusTelemetry = s.stylusTelemetry.copy(
                    lastButtonSignal = signal,
                    eventCount = s.stylusTelemetry.eventCount + 1
                )
            )
        }
    }

    // Pen and editor settings
    fun selectPenStyle(style: PenStyle) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(activePenStyle = style) }
            _uiState.update { it.copy(activeTool = if (style == PenStyle.HIGHLIGHTER) EditorTool.HIGHLIGHTER else EditorTool.PEN) }
        }
    }

    fun selectActiveColor(colorArgb: Long) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cfg ->
                if (_uiState.value.activeTool == EditorTool.HIGHLIGHTER) {
                    cfg.copy(highlighterColorArgb = colorArgb)
                } else {
                    cfg.copy(activeColorArgb = colorArgb)
                }
            }
        }
    }

    fun selectThicknessIndex(idx: Int) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cfg ->
                cfg.copy(activeThicknessIndex = idx.coerceIn(0, (cfg.thicknessPresets.size - 1).coerceAtLeast(0)))
            }
        }
    }

    fun setSelectedPresetThickness(size: Float) {
        val clamped = size.coerceIn(0.8f, 24f)
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cfg ->
                val list = cfg.thicknessPresets.toMutableList()
                val idx = cfg.activeThicknessIndex.coerceIn(0, list.lastIndex)
                if (idx in list.indices) {
                    list[idx] = clamped
                }
                cfg.copy(thicknessPresets = list)
            }
        }
    }

    fun setHighlighterSize(size: Float) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(highlighterSize = size.coerceIn(10f, 72f)) }
        }
    }

    fun setEraserMode(mode: EraserMode) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(eraserMode = mode) }
        }
    }

    fun setEraserRadius(radius: Float) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(eraserRadius = radius.coerceIn(10f, 64f)) }
        }
    }

    fun setShapeKind(kind: ShapeKind) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(shapeKind = kind) }
            _uiState.update { it.copy(activeTool = EditorTool.SHAPE) }
        }
    }

    fun setTapeColor(colorArgb: Long) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(tapeColorArgb = colorArgb) }
        }
    }

    fun toggleStylusOnlyMode() {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(stylusOnlyMode = !it.stylusOnlyMode) }
        }
    }

    fun setPressureSensitivity(sensitivity: PressureSensitivity) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(pressureSensitivity = sensitivity) }
        }
    }

    fun setStudioTheme(themeId: String) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(studioThemeId = themeId) }
        }
    }

    fun cycleStudioTheme() {
        val ids = listOf("studio-bone", "studio-vermilion", "studio-emerald", "editorial-noir", "system-you")
        val cur = _uiState.value.config.studioThemeId
        val next = ids[(ids.indexOf(cur) + 1) % ids.size]
        setStudioTheme(next)
    }

    fun toggleZoomLock() {
        val next = !_uiState.value.config.zoomLocked
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(zoomLocked = next) }
            _uiState.update {
                it.copy(
                    statusMessage = if (next) {
                        "Zoom locked at ${(it.zoom * 100).toInt()}%"
                    } else {
                        "Zoom unlocked"
                    }
                )
            }
        }
    }

    fun setZoomLocked(locked: Boolean) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(zoomLocked = locked) }
        }
    }

    fun setStylusButtonAction(action: StylusButtonAction) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(stylusButtonAction = action) }
        }
    }

    fun setStylusButtonClickAction(action: StylusButtonAction) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(stylusButtonClickAction = action) }
        }
    }

    fun setStylusButtonDoubleClickAction(action: StylusButtonAction) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(stylusButtonDoubleClickAction = action) }
        }
    }

    fun setShowHoverCursor(show: Boolean) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(showHoverCursor = show) }
        }
    }

    fun toggleRuler() {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(showRuler = !it.showRuler) }
        }
    }

    fun updateRulerPose(cx: Float, cy: Float, angle: Float) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig {
                it.copy(rulerCenterX = cx, rulerCenterY = cy, rulerAngleDegrees = angle)
            }
        }
    }

    fun setDrawAndHoldShapes(enabled: Boolean) {
        viewModelScope.launch { repository.updateWorkspaceConfig { it.copy(drawAndHoldShapes = enabled) } }
    }

    fun setScribbleToErase(enabled: Boolean) {
        viewModelScope.launch { repository.updateWorkspaceConfig { it.copy(scribbleToErase = enabled) } }
    }

    fun setCircleToLasso(enabled: Boolean) {
        viewModelScope.launch { repository.updateWorkspaceConfig { it.copy(circleToLasso = enabled) } }
    }

    fun setTwoFingerTapUndo(enabled: Boolean) {
        viewModelScope.launch { repository.updateWorkspaceConfig { it.copy(twoFingerTapUndo = enabled) } }
    }

    fun setSnapAlignmentGuides(enabled: Boolean) {
        viewModelScope.launch { repository.updateWorkspaceConfig { it.copy(snapAlignmentGuides = enabled) } }
    }

    // ---- GitHub Auto-Update & Version Settings ----

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { it.copy(autoCheckUpdates = enabled) }
        }
    }

    private suspend fun maybeAutoCheckForUpdatesOnLaunch() {
        if (hasCheckedAutoUpdateThisProcess) return
        hasCheckedAutoUpdateThisProcess = true
        val cfg = repository.configFlow.first()
        val today = LocalDate.now().toString()
        if (!AppUpdateManager.shouldAutoCheckOnLaunch(cfg, today)) return

        val release = runCatching { AppUpdateManager.fetchLatestRelease() }.getOrNull() ?: return
        val latestCfg = repository.configFlow.first()
        val shouldPrompt = AppUpdateManager.shouldAutoPromptRelease(
            release = release,
            currentVersion = BuildConfig.VERSION_NAME,
            config = latestCfg,
            todayIsoDate = today
        )
        repository.updateWorkspaceConfig { cur ->
            cur.copy(
                lastUpdateCheckDate = today,
                lastUpdatePromptDate = if (shouldPrompt) today else cur.lastUpdatePromptDate
            )
        }
        if (shouldPrompt) {
            _uiState.update {
                it.copy(
                    updateUiState = UpdateUiState(
                        availableRelease = release,
                        lastStatusSummary = "Update ${release.tagName} available"
                    )
                )
            }
        }
    }

    fun checkForUpdatesManually() {
        if (_uiState.value.updateUiState.isChecking) return
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateUiState = it.updateUiState.copy(
                        isChecking = true,
                        errorMessage = null,
                        lastStatusSummary = "Checking GitHub releases..."
                    )
                )
            }
            try {
                val release = AppUpdateManager.fetchLatestRelease()
                val today = LocalDate.now().toString()
                if (release == null) {
                    _uiState.update {
                        it.copy(
                            updateUiState = it.updateUiState.copy(
                                isChecking = false,
                                lastStatusSummary = "No published GitHub releases found yet."
                            )
                        )
                    }
                    return@launch
                }
                val hasNewer = AppUpdateManager.isRemoteVersionNewer(
                    remoteRaw = release.normalizedVersion,
                    currentRaw = BuildConfig.VERSION_NAME
                )
                repository.updateWorkspaceConfig { cur ->
                    cur.copy(
                        lastUpdateCheckDate = today,
                        lastUpdatePromptDate = if (hasNewer) today else cur.lastUpdatePromptDate
                    )
                }
                if (hasNewer) {
                    _uiState.update {
                        it.copy(
                            updateUiState = UpdateUiState(
                                availableRelease = release,
                                lastStatusSummary = "Update ${release.tagName} available"
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            statusMessage = "SlateNote is up to date (v${BuildConfig.VERSION_NAME})",
                            updateUiState = it.updateUiState.copy(
                                isChecking = false,
                                availableRelease = null,
                                errorMessage = null,
                                lastStatusSummary = "Up to date (v${BuildConfig.VERSION_NAME})"
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        updateUiState = it.updateUiState.copy(
                            isChecking = false,
                            errorMessage = "Update check failed: ${e.message ?: "network error"}",
                            lastStatusSummary = null
                        )
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val state = _uiState.value.updateUiState
        val release = state.availableRelease ?: return
        if (state.isDownloading) return

        val readyApk = state.downloadedApkFile?.takeIf { it.exists() }
        if (readyApk != null) {
            launchUpdateInstaller(context, readyApk)
            return
        }

        if (release.apkDownloadUrl.isNullOrBlank()) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, release.releasePageUrl.toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateUiState = it.updateUiState.copy(
                        isDownloading = true,
                        downloadProgress = 0f,
                        errorMessage = null,
                        needsInstallPermission = false
                    )
                )
            }
            try {
                val apkFile = AppUpdateManager.downloadApk(
                    context = context.applicationContext,
                    release = release,
                    onProgress = { prog ->
                        _uiState.update {
                            it.copy(updateUiState = it.updateUiState.copy(downloadProgress = prog))
                        }
                    }
                )
                _uiState.update {
                    it.copy(
                        updateUiState = it.updateUiState.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedApkFile = apkFile
                        )
                    )
                }
                launchUpdateInstaller(context, apkFile)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        updateUiState = it.updateUiState.copy(
                            isDownloading = false,
                            downloadProgress = null,
                            errorMessage = "Download failed: ${e.message ?: "unknown error"}"
                        )
                    )
                }
            }
        }
    }

    private fun launchUpdateInstaller(context: Context, apkFile: File) {
        runCatching {
            when (AppUpdateManager.launchApkInstallerOrPermission(context, apkFile)) {
                InstallLaunchOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION -> {
                    _uiState.update {
                        it.copy(
                            updateUiState = it.updateUiState.copy(
                                needsInstallPermission = true,
                                errorMessage = null,
                                lastStatusSummary = "Allow app installs for SlateNote, then tap Install Update."
                            )
                        )
                    }
                }
                InstallLaunchOutcome.LAUNCHED_INSTALLER -> {
                    _uiState.update {
                        it.copy(
                            updateUiState = UpdateUiState(
                                lastStatusSummary = "Installer launched"
                            )
                        )
                    }
                }
            }
        }.onFailure { e ->
            _uiState.update {
                it.copy(
                    updateUiState = it.updateUiState.copy(
                        errorMessage = "Could not open installer: ${e.message ?: "error"}"
                    )
                )
            }
        }
    }

    fun skipCurrentUpdate() {
        val release = _uiState.value.updateUiState.availableRelease ?: return
        updateDownloadJob?.cancel()
        val today = LocalDate.now().toString()
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cur ->
                cur.copy(
                    skippedUpdateVersion = release.normalizedVersion,
                    lastUpdatePromptDate = today
                )
            }
        }
        _uiState.update {
            it.copy(
                updateUiState = UpdateUiState(
                    lastStatusSummary = "Skipped ${release.tagName}"
                )
            )
        }
    }

    fun dismissUpdateDialog() {
        updateDownloadJob?.cancel()
        _uiState.update {
            it.copy(
                updateUiState = it.updateUiState.copy(
                    availableRelease = null,
                    isDownloading = false,
                    downloadProgress = null,
                    needsInstallPermission = false,
                    errorMessage = null
                )
            )
        }
    }

    fun toggleToolbarToolVisibility(tool: EditorTool) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cfg ->
                val cur = cfg.visibleToolbarTools.toMutableList()
                if (tool in cur) {
                    if (cur.size > 2) cur.remove(tool)
                } else {
                    cur.add(tool)
                }
                cfg.copy(visibleToolbarTools = cur)
            }
        }
    }

    fun moveToolbarTool(tool: EditorTool, delta: Int) {
        viewModelScope.launch {
            repository.updateWorkspaceConfig { cfg ->
                val cur = cfg.visibleToolbarTools.toMutableList()
                val idx = cur.indexOf(tool)
                val target = idx + delta
                if (idx >= 0 && target in cur.indices) {
                    cur.removeAt(idx)
                    cur.add(target, tool)
                }
                cfg.copy(visibleToolbarTools = cur)
            }
        }
    }

    // PDF Import / Image Insert / Export / Share / Backup
    fun importPdfFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Importing PDF...") }
            try {
                val displayName = queryDisplayName(context, uri)
                    ?.removeSuffix(".pdf")
                    ?.removeSuffix(".PDF")
                    ?.ifBlank { "Imported PDF" } ?: "Imported PDF"
                val folderId = _uiState.value.currentFolderId
                val tempSummary = repository.createNotebook(
                    title = displayName,
                    folderId = folderId,
                    documentKind = DocumentKind.NOTEBOOK,
                    coverStyle = CoverStyle.OCEAN_LINEN,
                    template = PaperTemplate.BLANK,
                    paperColor = PaperColor.WHITE,
                    pageSize = PageSizePreset.A4_PORTRAIT,
                    isPdfBacked = true
                )
                val pdfAssetName = "source.pdf"
                val destFile = repository.importUriAsset(context, tempSummary.id, uri, pdfAssetName)
                    ?: throw IllegalStateException("Could not read PDF file")

                val pdfPages = PdfDocumentController.buildPagesFromPdf(destFile, pdfAssetName)
                if (pdfPages.isEmpty()) {
                    repository.deleteNotebookPermanently(tempSummary.id)
                    _uiState.update { it.copy(isBusy = false, statusMessage = "PDF has no readable pages") }
                    return@launch
                }
                repository.saveNotebookPagesOrderAndCreateMissing(tempSummary.id, pdfPages)
                openNotebook(tempSummary.id)
                _uiState.update { it.copy(isBusy = false, statusMessage = "Imported ${pdfPages.size} PDF pages") }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isBusy = false, statusMessage = "PDF import failed: ${e.message ?: "Unknown error"}")
                }
            }
        }
    }

    suspend fun importImageFromUriForOpenNotebook(context: Context, uri: Uri): Triple<String, Int, Int>? {
        val nbId = _uiState.value.openNotebook?.id ?: return null
        val fileName = "img_${UUID.randomUUID()}.png"
        val file = repository.importUriAsset(context, nbId, uri, fileName) ?: return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return Triple(fileName, opts.outWidth.coerceAtLeast(100), opts.outHeight.coerceAtLeast(100))
    }

    fun exportNotebookPdfToUri(context: Context, uri: Uri) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Exporting PDF...") }
            try {
                flushPendingSaves()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfDocumentController.exportNotebookToPdf(repository, nb.id, nb, pages, out)
                }
                _uiState.update { it.copy(isBusy = false, statusMessage = "PDF saved") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Export failed: ${e.message}") }
            }
        }
    }

    fun shareNotebookPdf(context: Context, targetNotebook: NotebookSummary? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Preparing PDF...") }
            try {
                flushPendingSaves()
                val (nb, pages) = if (targetNotebook != null && targetNotebook.id != _uiState.value.openNotebook?.id) {
                    repository.loadNotebook(targetNotebook.id) ?: return@launch
                } else {
                    val curNb = _uiState.value.openNotebook ?: return@launch
                    curNb to _uiState.value.openPages
                }
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeTitle = nb.title.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                val outFile = File(exportDir, "$safeTitle.pdf")
                FileOutputStream(outFile).use { out ->
                    PdfDocumentController.exportNotebookToPdf(repository, nb.id, nb, pages, out)
                }
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, nb.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share ${nb.title}.pdf"))
                _uiState.update { it.copy(isBusy = false, statusMessage = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Share failed: ${e.message}") }
            }
        }
    }

    fun shareTextDocumentMarkdown(context: Context) {
        val nb = _uiState.value.openNotebook ?: return
        val pages = _uiState.value.openPages
        val md = PdfDocumentController.exportTextDocumentToMarkdown(nb, pages)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${nb.title}.md")
            putExtra(Intent.EXTRA_TEXT, md)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Markdown"))
    }

    fun exportCurrentPagePngToUri(context: Context, uri: Uri) {
        val nb = _uiState.value.openNotebook ?: return
        val page = _uiState.value.currentPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Exporting PNG...") }
            try {
                flushPendingSaves()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfDocumentController.exportPageToPng(repository, nb.id, page, out, scale = 2f)
                }
                _uiState.update { it.copy(isBusy = false, statusMessage = "Page image saved") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "PNG export failed: ${e.message}") }
            }
        }
    }

    fun exportBackupZipToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Creating backup...") }
            try {
                flushPendingSaves()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    repository.exportBackupZip(out)
                }
                _uiState.update { it.copy(isBusy = false, statusMessage = "Backup saved") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Backup failed: ${e.message}") }
            }
        }
    }

    fun importBackupZipFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusMessage = "Restoring backup...") }
            try {
                val count = context.contentResolver.openInputStream(uri)?.use { input ->
                    repository.importBackupZip(input)
                } ?: 0
                _uiState.update {
                    it.copy(isBusy = false, statusMessage = "Restored $count new notebook(s)")
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Restore failed: ${e.message}") }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }
}
