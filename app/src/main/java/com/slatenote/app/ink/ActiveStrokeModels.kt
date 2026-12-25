package com.slatenote.app.ink

import androidx.ink.strokes.Stroke
import com.slatenote.app.model.DEFAULT_LAYER_ID
import com.slatenote.app.model.NoteImageItem
import com.slatenote.app.model.NoteLayer
import com.slatenote.app.model.NoteStickerItem
import com.slatenote.app.model.NoteTapeItem
import com.slatenote.app.model.NoteTextBox
import com.slatenote.app.model.PenStyle
import java.util.UUID

data class ActiveStroke(
    val id: String = UUID.randomUUID().toString(),
    val penStyle: PenStyle,
    val rawColorArgb: Long,
    val stroke: Stroke,
    val layerId: String = DEFAULT_LAYER_ID
)

data class PageSnapshot(
    val layers: List<NoteLayer>,
    val strokes: List<ActiveStroke>,
    val textBoxes: List<NoteTextBox>,
    val images: List<NoteImageItem>,
    val tapes: List<NoteTapeItem>,
    val stickers: List<NoteStickerItem>
)

data class TaggedPageSnapshot(
    val pageId: String,
    val snapshot: PageSnapshot
)

data class LassoSelectionState(
    val strokeIds: Set<String> = emptySet(),
    val textBoxIds: Set<String> = emptySet(),
    val imageIds: Set<String> = emptySet(),
    val tapeIds: Set<String> = emptySet(),
    val stickerIds: Set<String> = emptySet()
) {
    val isEmpty: Boolean
        get() = strokeIds.isEmpty() && textBoxIds.isEmpty() && imageIds.isEmpty() &&
            tapeIds.isEmpty() && stickerIds.isEmpty()

    val count: Int
        get() = strokeIds.size + textBoxIds.size + imageIds.size + tapeIds.size + stickerIds.size
}
