package com.slatenote.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.slatenote.app.model.CURRENT_CONFIG_SCHEMA_VERSION
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.FolderItem
import com.slatenote.app.model.LibrarySnapshot
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.NotebookSummary
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.RecentNotePreview
import com.slatenote.app.model.TextBlockType
import com.slatenote.app.model.TextDocBlock
import com.slatenote.app.model.WHITEBOARD_CANVAS_SIZE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Atomic, file-backed offline repository for SlateNote folders, notebooks, pages,
 * serialized Jetpack Ink strokes, attached images/PDFs, and pen workspace preferences.
 */
class NoteRepository(
    private val rootDir: File
) {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val ioMutex = Mutex()
    private val libraryFile = File(rootDir, "library.json")
    private val settingsFile = File(rootDir, "settings.json")
    private val notebooksDir = File(rootDir, "notebooks")

    private val _libraryFlow = MutableStateFlow(LibrarySnapshot())
    val libraryFlow: Flow<LibrarySnapshot> = _libraryFlow.asStateFlow()

    private val _configFlow = MutableStateFlow(
        PenWorkspaceConfig(configSchemaVersion = CURRENT_CONFIG_SCHEMA_VERSION)
    )
    val configFlow: Flow<PenWorkspaceConfig> = _configFlow.asStateFlow()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            rootDir.mkdirs()
            notebooksDir.mkdirs()
            val loadedLib = loadLibraryLocked()
            val loadedConfig = loadConfigLocked()
            if (loadedLib.notebooks.isEmpty() && loadedLib.folders.isEmpty() && !libraryFile.exists()) {
                val seeded = seedWelcomeLibraryLocked()
                _libraryFlow.value = seeded
            } else {
                _libraryFlow.value = loadedLib
            }
            _configFlow.value = loadedConfig
        }
    }

    private fun loadLibraryLocked(): LibrarySnapshot {
        if (!libraryFile.exists()) return LibrarySnapshot()
        return runCatching {
            json.decodeFromString<LibrarySnapshot>(libraryFile.readText(Charsets.UTF_8))
        }.getOrDefault(LibrarySnapshot())
    }

    private fun loadConfigLocked(): PenWorkspaceConfig {
        if (!settingsFile.exists()) {
            return PenWorkspaceConfig(configSchemaVersion = CURRENT_CONFIG_SCHEMA_VERSION)
        }
        val parsed = runCatching {
            json.decodeFromString<PenWorkspaceConfig>(settingsFile.readText(Charsets.UTF_8))
        }.getOrDefault(PenWorkspaceConfig(configSchemaVersion = CURRENT_CONFIG_SCHEMA_VERSION))
        val upgradedPresets = if (parsed.thicknessPresets.size < 5) {
            PenWorkspaceConfig().thicknessPresets
        } else {
            parsed.thicknessPresets
        }
        val upgradedHl = if (parsed.highlighterThicknessPresets.size < 5) {
            PenWorkspaceConfig().highlighterThicknessPresets
        } else {
            parsed.highlighterThicknessPresets
        }
        val needsScribbleDefaultMigration = parsed.configSchemaVersion < CURRENT_CONFIG_SCHEMA_VERSION
        val migrated = parsed.copy(
            thicknessPresets = upgradedPresets,
            highlighterThicknessPresets = upgradedHl,
            activeThicknessIndex = parsed.activeThicknessIndex.coerceIn(0, upgradedPresets.lastIndex),
            scribbleToErase = if (needsScribbleDefaultMigration) false else parsed.scribbleToErase,
            configSchemaVersion = CURRENT_CONFIG_SCHEMA_VERSION
        )
        if (needsScribbleDefaultMigration) {
            writeTextAtomicLocked(settingsFile, json.encodeToString(migrated))
        }
        return migrated
    }

    private fun writeTextAtomicLocked(target: File, text: String) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(temp).use { fos ->
            fos.write(text.toByteArray(Charsets.UTF_8))
            fos.fd.sync()
        }
        if (target.exists() && !target.delete()) {
            // Best-effort overwrite fallback on filesystems that disallow delete-before-rename
            temp.copyTo(target, overwrite = true)
            temp.delete()
            return
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private fun saveLibraryLocked(snapshot: LibrarySnapshot) {
        writeTextAtomicLocked(libraryFile, json.encodeToString(snapshot))
        _libraryFlow.value = snapshot
    }

    suspend fun updateWorkspaceConfig(transform: (PenWorkspaceConfig) -> PenWorkspaceConfig) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val next = transform(_configFlow.value)
                    .copy(configSchemaVersion = CURRENT_CONFIG_SCHEMA_VERSION)
                writeTextAtomicLocked(settingsFile, json.encodeToString(next))
                _configFlow.value = next
            }
        }
    }

    suspend fun createFolder(name: String, parentId: String? = null, colorArgb: Long = 0xFF3B82F6): FolderItem {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val folder = FolderItem(
                    name = name.trim().ifBlank { "Untitled Folder" },
                    parentId = parentId,
                    colorArgb = colorArgb
                )
                val current = loadLibraryLocked()
                saveLibraryLocked(current.copy(folders = current.folders + folder))
                folder
            }
        }
    }

    suspend fun renameFolder(folderId: String, newName: String) {
        val clean = newName.trim().ifBlank { return }
        updateFolder(folderId) { it.copy(name = clean) }
    }

    suspend fun updateFolder(folderId: String, transform: (FolderItem) -> FolderItem) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                saveLibraryLocked(
                    current.copy(
                        folders = current.folders.map {
                            if (it.id == folderId) transform(it) else it
                        }
                    )
                )
            }
        }
    }

    suspend fun deleteFolder(folderId: String) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                val toRemoveIds = collectDescendantFolderIds(folderId, current.folders)
                val updatedFolders = current.folders.filterNot { it.id in toRemoveIds }
                val updatedNotebooks = current.notebooks.map { nb ->
                    if (nb.folderId in toRemoveIds) {
                        nb.copy(folderId = null, trashed = true, updatedAt = System.currentTimeMillis())
                    } else {
                        nb
                    }
                }
                saveLibraryLocked(LibrarySnapshot(folders = updatedFolders, notebooks = updatedNotebooks))
            }
        }
    }

    private fun collectDescendantFolderIds(rootId: String, folders: List<FolderItem>): Set<String> {
        val result = mutableSetOf(rootId)
        var added = true
        while (added) {
            added = false
            for (folder in folders) {
                if (folder.parentId in result && result.add(folder.id)) {
                    added = true
                }
            }
        }
        return result
    }

    suspend fun createNotebook(
        title: String,
        folderId: String? = null,
        documentKind: DocumentKind = DocumentKind.NOTEBOOK,
        coverStyle: CoverStyle = CoverStyle.MIDNIGHT_SLATE,
        template: PaperTemplate = PaperTemplate.RULED,
        paperColor: PaperColor = PaperColor.IVORY,
        pageSize: PageSizePreset = PageSizePreset.A4_PORTRAIT,
        pageFlowMode: PageFlowMode = PageFlowMode.CONTINUOUS,
        initialPages: List<NotePageData>? = null,
        isPdfBacked: Boolean = false
    ): NotebookSummary {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val notebookId = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                val pageW = if (documentKind == DocumentKind.WHITEBOARD) WHITEBOARD_CANVAS_SIZE else pageSize.width
                val pageH = if (documentKind == DocumentKind.WHITEBOARD) WHITEBOARD_CANVAS_SIZE else pageSize.height
                val resolvedTemplate = when (documentKind) {
                    DocumentKind.WHITEBOARD -> PaperTemplate.WHITEBOARD_DOTS
                    DocumentKind.TEXT_DOCUMENT -> PaperTemplate.BLANK
                    DocumentKind.NOTEBOOK -> template
                }
                val pages = initialPages ?: listOf(
                    NotePageData(
                        pageNumber = 1,
                        width = pageW,
                        height = pageH,
                        template = resolvedTemplate,
                        paperColor = paperColor,
                        textBlocks = if (documentKind == DocumentKind.TEXT_DOCUMENT) {
                            listOf(
                                TextDocBlock(type = TextBlockType.H1, text = title.trim().ifBlank { "Untitled Document" }),
                                TextDocBlock(type = TextBlockType.BODY, text = "")
                            )
                        } else {
                            emptyList()
                        }
                    )
                )
                pages.forEachIndexed { idx, p ->
                    val normalized = p.copy(pageNumber = idx + 1)
                    writePageLocked(notebookId, normalized)
                }
                val summary = NotebookSummary(
                    id = notebookId,
                    title = title.trim().ifBlank { "Untitled Note" },
                    folderId = folderId,
                    documentKind = documentKind,
                    pageFlowMode = pageFlowMode,
                    coverStyle = coverStyle,
                    defaultTemplate = resolvedTemplate,
                    defaultPaperColor = paperColor,
                    pageSize = pageSize,
                    pageIds = pages.map { it.id },
                    isPdfBacked = isPdfBacked,
                    createdAt = now,
                    updatedAt = now
                )
                val current = loadLibraryLocked()
                saveLibraryLocked(current.copy(notebooks = listOf(summary) + current.notebooks))
                summary
            }
        }
    }

    suspend fun updateNotebookSummary(notebookId: String, transform: (NotebookSummary) -> NotebookSummary) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                saveLibraryLocked(
                    current.copy(
                        notebooks = current.notebooks.map {
                            if (it.id == notebookId) transform(it) else it
                        }
                    )
                )
            }
        }
    }

    suspend fun duplicateNotebook(notebookId: String): NotebookSummary? {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                val src = current.notebooks.find { it.id == notebookId } ?: return@withLock null
                val newId = UUID.randomUUID().toString()
                val newPageIds = mutableListOf<String>()
                val srcDir = notebookDir(notebookId)
                val dstDir = notebookDir(newId)
                val srcAssets = File(srcDir, "assets")
                if (srcAssets.exists()) {
                    srcAssets.copyRecursively(File(dstDir, "assets"), overwrite = true)
                }
                src.pageIds.forEachIndexed { index, oldPageId ->
                    val oldPage = loadPageLocked(notebookId, oldPageId)
                    if (oldPage != null) {
                        val newPage = oldPage.copy(
                            id = UUID.randomUUID().toString(),
                            pageNumber = index + 1
                        )
                        writePageLocked(newId, newPage)
                        newPageIds.add(newPage.id)
                    }
                }
                val now = System.currentTimeMillis()
                val copySummary = src.copy(
                    id = newId,
                    title = "${src.title} (Copy)",
                    pageIds = newPageIds,
                    starred = false,
                    trashed = false,
                    createdAt = now,
                    updatedAt = now
                )
                saveLibraryLocked(current.copy(notebooks = listOf(copySummary) + current.notebooks))
                copySummary
            }
        }
    }

    suspend fun deleteNotebookPermanently(notebookId: String) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                saveLibraryLocked(
                    current.copy(notebooks = current.notebooks.filterNot { it.id == notebookId })
                )
                notebookDir(notebookId).deleteRecursively()
            }
        }
    }

    suspend fun emptyTrash() {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                val trashed = current.notebooks.filter { it.trashed }
                trashed.forEach { notebookDir(it.id).deleteRecursively() }
                saveLibraryLocked(
                    current.copy(notebooks = current.notebooks.filterNot { it.trashed })
                )
            }
        }
    }

    suspend fun loadNotebook(notebookId: String): Pair<NotebookSummary, List<NotePageData>>? {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val current = loadLibraryLocked()
                val summary = current.notebooks.find { it.id == notebookId } ?: return@withLock null
                val pages = summary.pageIds.mapIndexedNotNull { idx, pageId ->
                    loadPageLocked(notebookId, pageId)?.copy(pageNumber = idx + 1)
                }
                val resolvedPages = if (pages.isEmpty()) {
                    val fallback = NotePageData(
                        pageNumber = 1,
                        width = summary.pageSize.width,
                        height = summary.pageSize.height,
                        template = summary.defaultTemplate,
                        paperColor = summary.defaultPaperColor
                    )
                    writePageLocked(notebookId, fallback)
                    val updated = summary.copy(pageIds = listOf(fallback.id))
                    saveLibraryLocked(
                        current.copy(notebooks = current.notebooks.map {
                            if (it.id == notebookId) updated else it
                        })
                    )
                    return@withLock updated to listOf(fallback)
                } else {
                    pages
                }
                summary to resolvedPages
            }
        }
    }

    suspend fun savePage(notebookId: String, page: NotePageData) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                writePageLocked(notebookId, page)
                val current = loadLibraryLocked()
                val now = System.currentTimeMillis()
                saveLibraryLocked(
                    current.copy(
                        notebooks = current.notebooks.map { nb ->
                            if (nb.id == notebookId) nb.copy(updatedAt = now) else nb
                        }
                    )
                )
            }
        }
    }

    suspend fun saveNotebookPagesOrderAndCreateMissing(
        notebookId: String,
        pages: List<NotePageData>
    ) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val normalized = pages.mapIndexed { idx, p -> p.copy(pageNumber = idx + 1) }
                val keepIds = normalized.map { it.id }.toSet()
                val pagesDir = File(notebookDir(notebookId), "pages")
                pagesDir.listFiles()?.forEach { file ->
                    val id = file.nameWithoutExtension
                    if (file.extension == "json" && id !in keepIds) {
                        file.delete()
                    }
                }
                normalized.forEach { writePageLocked(notebookId, it) }
                val current = loadLibraryLocked()
                val now = System.currentTimeMillis()
                saveLibraryLocked(
                    current.copy(
                        notebooks = current.notebooks.map { nb ->
                            if (nb.id == notebookId) {
                                nb.copy(
                                    pageIds = normalized.map { it.id },
                                    updatedAt = now
                                )
                            } else {
                                nb
                            }
                        }
                    )
                )
            }
        }
    }

    suspend fun searchTextContent(query: String): Set<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim().lowercase()
        if (trimmed.isBlank()) return@withContext emptySet()
        ioMutex.withLock {
            val current = loadLibraryLocked()
            val matches = mutableSetOf<String>()
            for (nb in current.notebooks) {
                if (nb.trashed) continue
                if (nb.title.lowercase().contains(trimmed)) {
                    matches.add(nb.id)
                    continue
                }
                for (pid in nb.pageIds) {
                    val page = loadPageLocked(nb.id, pid) ?: continue
                    val matched = page.textBoxes.any { it.text.lowercase().contains(trimmed) } ||
                        page.stickers.any { it.label.lowercase().contains(trimmed) } ||
                        page.textBlocks.any { it.text.lowercase().contains(trimmed) } ||
                        nb.outlines.any { it.title.lowercase().contains(trimmed) }
                    if (matched) {
                        matches.add(nb.id)
                        break
                    }
                }
            }
            matches
        }
    }

    /**
     * Loads lightweight snippet & stroke/sticker counts for the top recently modified
     * notebooks plus total offline repository disk footprint.
     */
    suspend fun loadRecentNotePreviews(limit: Int = 8): Map<String, RecentNotePreview> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val current = loadLibraryLocked()
            val recent = current.notebooks
                .filter { !it.trashed }
                .sortedByDescending { it.updatedAt }
                .take(limit)

            val result = mutableMapOf<String, RecentNotePreview>()
            for (nb in recent) {
                val firstPid = nb.pageIds.firstOrNull()
                val page = if (firstPid != null) loadPageLocked(nb.id, firstPid) else null
                val lines = mutableListOf<String>()

                nb.outlines.take(2).forEach { outline ->
                    val clean = outline.title.trim()
                    if (clean.isNotEmpty() && lines.size < 3) lines.add(clean)
                }
                page?.textBlocks?.forEach { block ->
                    if (lines.size < 3) {
                        block.text.lines().map { it.trim().removePrefix("•").trim() }
                            .filter { it.isNotEmpty() }
                            .forEach { ln -> if (lines.size < 3 && ln !in lines) lines.add(ln) }
                    }
                }
                page?.textBoxes?.forEach { tb ->
                    if (lines.size < 3) {
                        tb.text.lines().map { it.trim().removePrefix("•").trim() }
                            .filter { it.isNotEmpty() }
                            .forEach { ln -> if (lines.size < 3 && ln !in lines) lines.add(ln) }
                    }
                }
                val sCount = page?.strokes?.size ?: 0
                val tCount = (page?.textBoxes?.size ?: 0) + (page?.textBlocks?.size ?: 0)
                val stCount = page?.stickers?.size ?: 0
                val imgCount = page?.images?.size ?: 0

                if (lines.isEmpty()) {
                    if (sCount > 0) lines.add("$sCount handwritten ink stroke${if (sCount == 1) "" else "s"}")
                    if (stCount > 0) lines.add("$stCount subject diagram sticker${if (stCount == 1) "" else "s"}")
                    if (nb.isPdfBacked) lines.add("${nb.pageIds.size} PDF page${if (nb.pageIds.size == 1) "" else "s"}")
                    if (lines.isEmpty()) lines.add("${nb.defaultTemplate.label} · ${nb.pageSize.label}")
                }

                result[nb.id] = RecentNotePreview(
                    notebookId = nb.id,
                    snippetLines = lines.take(3),
                    strokeCount = sCount,
                    textBoxCount = tCount,
                    stickerCount = stCount,
                    imageCount = imgCount,
                    template = page?.template ?: nb.defaultTemplate,
                    isDarkPaper = page?.paperColor?.isDark ?: nb.defaultPaperColor.isDark
                )
            }
            result
        }
    }

    suspend fun computeStorageUsedBytes(): Long = withContext(Dispatchers.IO) {
        if (!rootDir.exists()) return@withContext 0L
        rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun assetFile(notebookId: String, fileName: String): File {
        val dir = File(notebookDir(notebookId), "assets")
        dir.mkdirs()
        return File(dir, fileName)
    }

    suspend fun copyStreamToAsset(notebookId: String, fileName: String, input: InputStream): File {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val dest = assetFile(notebookId, fileName)
                val temp = File(dest.parentFile, "$fileName.tmp")
                FileOutputStream(temp).use { out ->
                    input.copyTo(out)
                    out.fd.sync()
                }
                if (dest.exists()) dest.delete()
                if (!temp.renameTo(dest)) {
                    temp.copyTo(dest, overwrite = true)
                    temp.delete()
                }
                dest
            }
        }
    }

    suspend fun saveBitmapAsset(notebookId: String, bitmap: Bitmap): String {
        val fileName = "img_${UUID.randomUUID()}.png"
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val dest = assetFile(notebookId, fileName)
                FileOutputStream(dest).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    out.fd.sync()
                }
                fileName
            }
        }
    }

    suspend fun importUriAsset(context: Context, notebookId: String, uri: Uri, fileName: String): File? {
        return withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                copyStreamToAsset(notebookId, fileName, stream)
            }
        }
    }

    suspend fun exportBackupZip(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
                val baseUri = rootDir.toURI()
                rootDir.walkTopDown()
                    .filter { it.isFile && !it.name.endsWith(".tmp") }
                    .forEach { file ->
                        val rel = baseUri.relativize(file.toURI()).path
                        zip.putNextEntry(ZipEntry(rel))
                        FileInputStream(file).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
            }
        }
    }

    suspend fun importBackupZip(inputStream: InputStream): Int = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val tempExtract = File(rootDir.parentFile, "slatenote_restore_${System.currentTimeMillis()}")
            tempExtract.mkdirs()
            try {
                ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val target = File(tempExtract, entry.name)
                        val canonicalTarget = target.canonicalPath
                        val canonicalBase = tempExtract.canonicalPath
                        if (!canonicalTarget.startsWith(canonicalBase + File.separator)) {
                            throw SecurityException("Invalid zip entry path: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            FileOutputStream(target).use { out -> zip.copyTo(out) }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
                val restoredLibFile = File(tempExtract, "library.json")
                if (!restoredLibFile.exists()) {
                    throw IllegalArgumentException("Backup archive does not contain library.json")
                }
                val restoredLib = json.decodeFromString<LibrarySnapshot>(
                    restoredLibFile.readText(Charsets.UTF_8)
                )
                val current = loadLibraryLocked()
                val existingNbIds = current.notebooks.map { it.id }.toSet()
                val existingFolderIds = current.folders.map { it.id }.toSet()

                val mergedFolders = current.folders + restoredLib.folders.filter { it.id !in existingFolderIds }
                val newNotebooks = restoredLib.notebooks.filter { it.id !in existingNbIds }
                for (nb in newNotebooks) {
                    val srcNbDir = File(tempExtract, "notebooks/${nb.id}")
                    if (srcNbDir.exists()) {
                        srcNbDir.copyRecursively(notebookDir(nb.id), overwrite = true)
                    }
                }
                saveLibraryLocked(
                    LibrarySnapshot(
                        folders = mergedFolders,
                        notebooks = newNotebooks + current.notebooks
                    )
                )
                newNotebooks.size
            } finally {
                tempExtract.deleteRecursively()
            }
        }
    }

    private fun notebookDir(notebookId: String): File = File(notebooksDir, notebookId)

    private fun pageFile(notebookId: String, pageId: String): File =
        File(File(notebookDir(notebookId), "pages"), "$pageId.json")

    private fun writePageLocked(notebookId: String, page: NotePageData) {
        writeTextAtomicLocked(pageFile(notebookId, page.id), json.encodeToString(page))
    }

    private fun loadPageLocked(notebookId: String, pageId: String): NotePageData? {
        val file = pageFile(notebookId, pageId)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<NotePageData>(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun seedWelcomeLibraryLocked(): LibrarySnapshot {
        val now = System.currentTimeMillis()
        val nbId = UUID.randomUUID().toString()
        val page1 = NotePageData(
            pageNumber = 1,
            width = PageSizePreset.A4_PORTRAIT.width,
            height = PageSizePreset.A4_PORTRAIT.height,
            template = PaperTemplate.CORNELL,
            paperColor = PaperColor.IVORY,
            textBoxes = listOf(
                NoteTextBox(
                    x = 240f,
                    y = 85f,
                    width = 920f,
                    text = "Welcome to SlateNote",
                    colorArgb = 0xFF0F172A,
                    fontSizeSp = 24f,
                    isBold = true
                ),
                NoteTextBox(
                    x = 240f,
                    y = 220f,
                    width = 920f,
                    text = "• Low-latency handwriting powered by Android's Jetpack Ink engine and motion prediction.\n" +
                        "• Stylus-only palm rejection is enabled by default so you can rest your palm while writing (or switch to touch drawing anytime).\n" +
                        "• If your stylus has a side button, hold it to quickly switch to Eraser or Lasso Select.\n" +
                        "• Pinch with two fingers to zoom (0.4x – 5x) and drag with one finger to pan.\n" +
                        "• Import any PDF to annotate, add pages, or export your notebook back to PDF.",
                    colorArgb = 0xFF334155,
                    fontSizeSp = 15f,
                    isBold = false
                )
            )
        )
        val page2 = NotePageData(
            pageNumber = 2,
            width = PageSizePreset.A4_PORTRAIT.width,
            height = PageSizePreset.A4_PORTRAIT.height,
            template = PaperTemplate.DOTTED,
            paperColor = PaperColor.WHITE,
            textBoxes = listOf(
                NoteTextBox(
                    x = 90f,
                    y = 80f,
                    width = 760f,
                    text = "Sketch & Diagram Scratchpad (Dotted Grid)",
                    colorArgb = 0xFF1E293B,
                    fontSizeSp = 18f,
                    isBold = true
                )
            )
        )
        writePageLocked(nbId, page1)
        writePageLocked(nbId, page2)

        val folder = FolderItem(name = "Study & Lectures", colorArgb = 0xFF0EA5E9)
        val welcomeNotebook = NotebookSummary(
            id = nbId,
            title = "SlateNote Quick Guide",
            folderId = null,
            coverStyle = CoverStyle.MIDNIGHT_SLATE,
            defaultTemplate = PaperTemplate.RULED,
            defaultPaperColor = PaperColor.IVORY,
            pageSize = PageSizePreset.A4_PORTRAIT,
            pageIds = listOf(page1.id, page2.id),
            starred = true,
            createdAt = now,
            updatedAt = now
        )
        val snapshot = LibrarySnapshot(
            folders = listOf(folder),
            notebooks = listOf(welcomeNotebook)
        )
        saveLibraryLocked(snapshot)
        return snapshot
    }
}
