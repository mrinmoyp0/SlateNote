package com.slatenote.app.ink

import androidx.ink.strokes.Stroke
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PenStyle
import java.util.UUID

data class ActiveStroke(
    val id: String = UUID.randomUUID().toString(),
    val penStyle: PenStyle,
    val rawColorArgb: Long,
    val stroke: Stroke
)

data class PageSnapshot(
    val strokes: List<ActiveStroke>,
    val textBoxes: List<NoteTextBox>,
    val images: List<NoteImageItem>
)

data class LassoSelectionState(
    val strokeIds: Set<String> = emptySet(),
    val textBoxIds: Set<String> = emptySet(),
    val imageIds: Set<String> = emptySet()
) {
    val isEmpty: Boolean
        get() = strokeIds.isEmpty() && textBoxIds.isEmpty() && imageIds.isEmpty()

    val count: Int
        get() = strokeIds.size + textBoxIds.size + imageIds.size
}
