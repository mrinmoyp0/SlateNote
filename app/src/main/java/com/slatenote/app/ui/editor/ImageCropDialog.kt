package com.slatenote.app.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.slatenote.app.model.NoteImageItem
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImageCropDialog(
    imageItem: NoteImageItem,
    imageFile: File,
    onDismiss: () -> Unit,
    onApplyCrop: (Float, Float, Float, Float) -> Unit
) {
    val bitmap: Bitmap? = remember(imageFile.absolutePath) {
        if (imageFile.exists()) BitmapFactory.decodeFile(imageFile.absolutePath) else null
    }
    var cropLeft by remember { mutableFloatStateOf(imageItem.cropLeft) }
    var cropTop by remember { mutableFloatStateOf(imageItem.cropTop) }
    var cropRight by remember { mutableFloatStateOf(imageItem.cropRight) }
    var cropBottom by remember { mutableFloatStateOf(imageItem.cropBottom) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop Image") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (bitmap != null) {
                    val imgBmp = remember(bitmap) { bitmap.asImageBitmap() }
                    val aspect = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)).coerceIn(0.5f, 2.2f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dx = dragAmount.x / size.width
                                    val dy = dragAmount.y / size.height
                                    val w = cropRight - cropLeft
                                    val h = cropBottom - cropTop
                                    val nl = (cropLeft + dx).coerceIn(0f, 1f - w)
                                    val nt = (cropTop + dy).coerceIn(0f, 1f - h)
                                    cropLeft = nl
                                    cropTop = nt
                                    cropRight = nl + w
                                    cropBottom = nt + h
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawImage(
                                image = imgBmp,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(bitmap.width, bitmap.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                            )
                            val l = cropLeft * size.width
                            val t = cropTop * size.height
                            val r = cropRight * size.width
                            val b = cropBottom * size.height
                            // Dim outside crop
                            drawRect(Color.Black.copy(alpha = 0.5f), Offset.Zero, Size(size.width, t))
                            drawRect(Color.Black.copy(alpha = 0.5f), Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(Color.Black.copy(alpha = 0.5f), Offset(0f, t), Size(l, b - t))
                            drawRect(Color.Black.copy(alpha = 0.5f), Offset(r, t), Size(size.width - r, b - t))
                            drawRect(
                                color = Color(0xFF38BDF8),
                                topLeft = Offset(l, t),
                                size = Size(r - l, b - t),
                                style = Stroke(width = 4f)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cropLeft == 0f && cropTop == 0f && cropRight == 1f && cropBottom == 1f,
                        onClick = { cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f },
                        label = { Text("Full") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            cropLeft = 0.12f; cropTop = 0.12f; cropRight = 0.88f; cropBottom = 0.88f
                        },
                        label = { Text("Trim Margin") }
                    )
                }

                Text("Left ${(cropLeft * 100).roundToInt()}% – Right ${(cropRight * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(
                        value = cropLeft,
                        onValueChange = { cropLeft = it.coerceAtMost(cropRight - 0.1f) },
                        valueRange = 0f..0.85f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = cropRight,
                        onValueChange = { cropRight = it.coerceAtLeast(cropLeft + 0.1f) },
                        valueRange = 0.15f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Top ${(cropTop * 100).roundToInt()}% – Bottom ${(cropBottom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(
                        value = cropTop,
                        onValueChange = { cropTop = it.coerceAtMost(cropBottom - 0.1f) },
                        valueRange = 0f..0.85f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = cropBottom,
                        onValueChange = { cropBottom = it.coerceAtLeast(cropTop + 0.1f) },
                        valueRange = 0.15f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApplyCrop(cropLeft, cropTop, cropRight, cropBottom) }) {
                Text("Apply Crop")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
