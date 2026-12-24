package com.slatenote.app.data

import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.CoverStyle
import com.slatenote.app.model.NotePageData
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PageSizePreset
import com.slatenote.app.model.PaperColor
import com.slatenote.app.model.PaperTemplate
import com.slatenote.app.model.PenStyle
import com.slatenote.app.model.SerializedStroke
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
        assertThat(welcome.title).contains("Moto Pen")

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
}
