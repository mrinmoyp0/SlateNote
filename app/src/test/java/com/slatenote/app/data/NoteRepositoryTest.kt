package com.slatenote.app.data

import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.OutlineNode
import com.slatenote.app.model.PageFlowMode
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.PenWorkspaceConfig
import com.slatenote.app.model.PressureSensitivity
import com.slatenote.app.model.SerializedStroke
import com.slatenote.app.model.StickerKind
import com.slatenote.app.model.StylusButtonAction
import com.slatenote.app.model.TextBlockType
import com.slatenote.app.model.TextDocBlock
import com.slatenote.app.model.WHITEBOARD_CANVAS_SIZE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class NoteRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun initialize_seedsWelcomeLibraryOnceAndPersistsAcrossReloads() = runTest {
        val root = tempFolder.newFolder("notes_root")
        val repo1 = NoteRepository(root)
        repo1.initialize()

        val seeded = repo1.libraryFlow.first()
        assertThat(seeded.notebooks).hasSize(1)
        assertThat(seeded.folders).hasSize(1)
        val welcome = seeded.notebooks.first()
        assertThat(welcome.title).contains("SlateNote")

        val loaded = repo1.loadNotebook(welcome.id)
        assertThat(loaded).isNotNull()
        assertThat(loaded!!.second).hasSize(2)

        // Re-opening from disk does not duplicate welcome notebook
        val repo2 = NoteRepository(root)
        repo2.initialize()
        assertThat(repo2.libraryFlow.first().notebooks).hasSize(1)
    }

    @Test
    fun folderAndNotebookLifecycle_createDuplicateSearchTrashRestoreAndBackup() = runTest {
        val root = tempFolder.newFolder("repo_lifecycle")
        val repo = NoteRepository(root)
        repo.initialize()

        val parentFolder = repo.createFolder("University")
        val childFolder = repo.createFolder("Physics 101", parentId = parentFolder.id)

        val nb = repo.createNotebook(
            title = "Quantum Notes",
            folderId = childFolder.id,
            coverStyle = CoverStyle.CORAL_STUDIO,
            template = PaperTemplate.CORNELL,
            paperColor = PaperColor.WHITE,
            pageSize = PageSizePreset.TABLET_WIDE
        )
        val loaded = repo.loadNotebook(nb.id)!!
        val updatedPage = loaded.second.first().copy(
            textBoxes = listOf(NoteTextBox(x = 50f, y = 60f, text = "Schrodinger Equation")),
            strokes = listOf(
                SerializedStroke(
                    penStyle = PenStyle.PRESSURE_PEN,
                    colorArgb = 0xFF0F172A,
                    size = 5f,
                    epsilon = 0.2f,
                    encodedInputBatchBase64 = "AAAA"
                )
            )
        )
        repo.savePage(nb.id, updatedPage)

        // Content search finds notebook via textBox text
        val searchHits = repo.searchTextContent("schrodinger")
        assertThat(searchHits).contains(nb.id)

        // Duplicate notebook copies pages & strokes
        val dup = repo.duplicateNotebook(nb.id)!!
        assertThat(dup.title).isEqualTo("Quantum Notes (Copy)")
        val dupLoaded = repo.loadNotebook(dup.id)!!
        assertThat(dupLoaded.second.first().textBoxes).hasSize(1)
        assertThat(dupLoaded.second.first().strokes).hasSize(1)

        // Backup ZIP export and import into clean repository
        val zipBytes = ByteArrayOutputStream()
        repo.exportBackupZip(zipBytes)

        val restoreRoot = tempFolder.newFolder("restore_root")
        val restoreRepo = NoteRepository(restoreRoot)
        restoreRepo.initialize()
        val importedCount = restoreRepo.importBackupZip(ByteArrayInputStream(zipBytes.toByteArray()))
        assertThat(importedCount).isAtLeast(3)
        val restoredNb = restoreRepo.loadNotebook(nb.id)
        assertThat(restoredNb).isNotNull()
        assertThat(restoredNb!!.second.first().textBoxes.first().text).isEqualTo("Schrodinger Equation")

        // Deleting parent folder cascades child folder removal and trashes nested notebooks
        repo.deleteFolder(parentFolder.id)
        val afterDelete = repo.libraryFlow.first()
        assertThat(afterDelete.folders.map { it.id }).containsNoneOf(parentFolder.id, childFolder.id)
        assertThat(afterDelete.notebooks.find { it.id == nb.id }?.trashed).isTrue()

        // Empty trash removes trashed notebooks permanently
        repo.emptyTrash()
        val afterEmpty = repo.libraryFlow.first()
        assertThat(afterEmpty.notebooks.none { it.trashed }).isTrue()
        assertThat(File(root, "notebooks/${nb.id}").exists()).isFalse()
    }

    @Test
    fun pageOrderingAndRemoval_updatesNotebookSummaryAndDeletesRemovedPageJson() = runTest {
        val root = tempFolder.newFolder("repo_pages")
        val repo = NoteRepository(root)
        repo.initialize()

        val nb = repo.createNotebook("MultiPage")
        val p1 = repo.loadNotebook(nb.id)!!.second.first()
        val p2 = NotePageData(pageNumber = 2, template = PaperTemplate.GRID)
        val p3 = NotePageData(pageNumber = 3, template = PaperTemplate.DOTTED)

        repo.saveNotebookPagesOrderAndCreateMissing(nb.id, listOf(p3, p1, p2))
        val reordered = repo.loadNotebook(nb.id)!!
        assertThat(reordered.second.map { it.id }).containsExactly(p3.id, p1.id, p2.id).inOrder()
        assertThat(reordered.second.map { it.pageNumber }).containsExactly(1, 2, 3).inOrder()

        // Remove p1
        repo.saveNotebookPagesOrderAndCreateMissing(nb.id, listOf(p3, p2))
        val afterRemove = repo.loadNotebook(nb.id)!!
        assertThat(afterRemove.second.map { it.id }).containsExactly(p3.id, p2.id).inOrder()
        assertThat(File(root, "notebooks/${nb.id}/pages/${p1.id}.json").exists()).isFalse()
    }

    @Test
    fun whiteboardTextDocLayersTapesStickersAndFolderColors_persistCleanly() = runTest {
        val root = tempFolder.newFolder("repo_document_features")
        val repo = NoteRepository(root)
        repo.initialize()

        val folder = repo.createFolder("Semesters", colorArgb = 0xFF059669L)
        repo.updateFolder(folder.id) { it.copy(name = "Fall 2026", colorArgb = 0xFFD97706L) }
        assertThat(repo.libraryFlow.first().folders.find { it.id == folder.id }?.colorArgb).isEqualTo(0xFFD97706L)

        val wb = repo.createNotebook(
            title = "Architecture Map",
            folderId = folder.id,
            documentKind = DocumentKind.WHITEBOARD
        )
        val loadedWb = repo.loadNotebook(wb.id)!!
        assertThat(loadedWb.first.documentKind).isEqualTo(DocumentKind.WHITEBOARD)
        assertThat(loadedWb.second.first().width).isEqualTo(WHITEBOARD_CANVAS_SIZE)

        val layer2 = NoteLayer(id = "l2", name = "Answers", visible = false, locked = true)
        val tape = NoteTapeItem(x = 200f, y = 200f, width = 180f, revealed = false, layerId = layer2.id)
        val sticker = NoteStickerItem(kind = StickerKind.FORMULA_BOX, x = 400f, y = 400f, label = "E=mc^2")
        repo.savePage(
            wb.id,
            loadedWb.second.first().copy(
                layers = loadedWb.second.first().layers + layer2,
                tapes = listOf(tape),
                stickers = listOf(sticker)
            )
        )
        repo.updateNotebookSummary(wb.id) {
            it.copy(outlines = listOf(OutlineNode(title = "Core Diagram", pageId = loadedWb.second.first().id)))
        }

        assertThat(repo.searchTextContent("e=mc^2")).contains(wb.id)
        assertThat(repo.searchTextContent("Core Diagram")).contains(wb.id)

        val textDoc = repo.createNotebook(
            title = "Meeting Minutes",
            documentKind = DocumentKind.TEXT_DOCUMENT
        )
        val loadedDoc = repo.loadNotebook(textDoc.id)!!
        repo.savePage(
            textDoc.id,
            loadedDoc.second.first().copy(
                textBlocks = listOf(
                    TextDocBlock(type = TextBlockType.H1, text = "Sprint Review"),
                    TextDocBlock(type = TextBlockType.CHECKLIST, text = "Ship stylus update", checked = true)
                )
            )
        )
        assertThat(repo.searchTextContent("Sprint Review")).contains(textDoc.id)

        // Page flow mode & expanded 5-thickness / button / zoomLock config persistence
        repo.updateNotebookSummary(wb.id) { it.copy(pageFlowMode = PageFlowMode.BOOK) }
        assertThat(repo.loadNotebook(wb.id)!!.first.pageFlowMode).isEqualTo(PageFlowMode.BOOK)

        repo.updateWorkspaceConfig { cfg ->
            cfg.copy(
                zoomLocked = true,
                pressureSensitivity = PressureSensitivity.SOFT,
                stylusButtonClickAction = StylusButtonAction.CYCLE_THICKNESS,
                stylusButtonDoubleClickAction = StylusButtonAction.REDO,
                studioThemeId = "editorial-noir",
                autoCheckUpdates = false,
                lastUpdateCheckDate = "2026-12-29",
                lastUpdatePromptDate = "2026-12-29",
                skippedUpdateVersion = "2.6.0"
            )
        }
        val reloadedRepo = NoteRepository(root)
        reloadedRepo.initialize()
        val cfg = reloadedRepo.configFlow.first()
        assertThat(cfg.thicknessPresets).hasSize(5)
        assertThat(cfg.zoomLocked).isTrue()
        assertThat(cfg.scribbleToErase).isFalse()
        assertThat(cfg.pressureSensitivity).isEqualTo(PressureSensitivity.SOFT)
        assertThat(cfg.stylusButtonClickAction).isEqualTo(StylusButtonAction.CYCLE_THICKNESS)
        assertThat(cfg.stylusButtonDoubleClickAction).isEqualTo(StylusButtonAction.REDO)
        assertThat(cfg.studioThemeId).isEqualTo("editorial-noir")
        assertThat(cfg.autoCheckUpdates).isFalse()
        assertThat(cfg.lastUpdateCheckDate).isEqualTo("2026-12-29")
        assertThat(cfg.lastUpdatePromptDate).isEqualTo("2026-12-29")
        assertThat(cfg.skippedUpdateVersion).isEqualTo("2.6.0")

        // Verify legacy pre-2.4.2 settings.json (with scribbleToErase=true and no configSchemaVersion) resets to false once,
        // while subsequent manual enabling persists across restarts.
        val legacyRoot = tempFolder.newFolder("legacy_cfg_migration")
        java.io.File(legacyRoot, "settings.json").writeText("""{"scribbleToErase":true}""")
        val migratedRepo = NoteRepository(legacyRoot)
        migratedRepo.initialize()
        assertThat(migratedRepo.configFlow.first().scribbleToErase).isFalse()

        migratedRepo.updateWorkspaceConfig { it.copy(scribbleToErase = true) }
        val optedInRepo = NoteRepository(legacyRoot)
        optedInRepo.initialize()
        assertThat(optedInRepo.configFlow.first().scribbleToErase).isTrue()
        assertThat(PenWorkspaceConfig().scribbleToErase).isFalse()

        val previews = repo.loadRecentNotePreviews(limit = 5)
        assertThat(previews).containsKey(textDoc.id)
        val docPreview = previews[textDoc.id]!!
        assertThat(docPreview.snippetLines).contains("Sprint Review")
        assertThat(docPreview.snippetLines).contains("Ship stylus update")

        val wbPreview = previews[wb.id]!!
        assertThat(wbPreview.snippetLines).contains("Core Diagram")
        assertThat(wbPreview.stickerCount).isEqualTo(1)

        val bytesUsed = repo.computeStorageUsedBytes()
        assertThat(bytesUsed).isGreaterThan(0L)
    }
}
