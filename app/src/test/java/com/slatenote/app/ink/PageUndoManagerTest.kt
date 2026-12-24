package com.slatenote.app.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PageUndoManagerTest {

    @Test
    fun undoAndRedo_restoresStatesAndClearsRedoOnNewMutation() {
        val manager = PageUndoManager<String>(maxHistory = 10)
        var current = "v0"

        assertThat(manager.canUndo).isFalse()
        assertThat(manager.canRedo).isFalse()

        manager.recordBeforeMutation(current)
        current = "v1"
        manager.recordBeforeMutation(current)
        current = "v2"

        assertThat(manager.canUndo).isTrue()
        assertThat(manager.undoDepth).isEqualTo(2)

        val undone1 = manager.undo(current)
        assertThat(undone1).isEqualTo("v1")
        current = undone1!!
        assertThat(manager.canRedo).isTrue()

        val undone2 = manager.undo(current)
        assertThat(undone2).isEqualTo("v0")
        current = undone2!!
        assertThat(manager.canUndo).isFalse()

        val redone1 = manager.redo(current)
        assertThat(redone1).isEqualTo("v1")
        current = redone1!!

        // New mutation clears redo stack
        manager.recordBeforeMutation(current)
        current = "v1-branched"
        assertThat(manager.canRedo).isFalse()
        assertThat(manager.redo(current)).isNull()
    }

    @Test
    fun recordBeforeMutation_enforcesMaxHistoryLimit() {
        val manager = PageUndoManager<Int>(maxHistory = 3)
        var current = 0
        for (i in 1..5) {
            manager.recordBeforeMutation(current)
            current = i
        }
        assertThat(manager.undoDepth).isEqualTo(3)
        assertThat(manager.undo(current)).isEqualTo(4)
        assertThat(manager.undo(4)).isEqualTo(3)
        assertThat(manager.undo(3)).isEqualTo(2)
        assertThat(manager.undo(2)).isNull()
    }
}
