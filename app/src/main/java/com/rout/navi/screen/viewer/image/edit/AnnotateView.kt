package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.rout.navi.R
import kotlin.math.max
import kotlin.math.roundToInt

/** Satu coretan yang sudah selesai; dipakai untuk urutan undo. */
private sealed interface AnnotateEntry {
    data class Item(val item: AnnotationItem) : AnnotateEntry

    /** [blur] benar bila coretan ini blur; kalau tidak, mosaik. */
    data class Stroke(val stroke: BrushStroke, val blur: Boolean) : AnnotateEntry
}

private val strokeSizeRange = 0.003f..0.03f
private val textSizeRange = 0.03f..0.25f

/**
 * Layar anotasi. Coretan digambar di kanvas pratinjau secara langsung lalu
 * dikemas menjadi langkah [ImageEditOp.Annotation], [ImageEditOp.Mosaic], dan
 * [ImageEditOp.Blur] saat pengguna selesai, supaya bitmap besar tidak dihitung
 * ulang tiap frame.
 */
@Composable
fun AnnotateView(
    bitmap: Bitmap,
    onCommit: (List<AnnotationItem>, List<BrushStroke>, List<BrushStroke>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tool by remember { mutableStateOf(AnnotateTool.Pen) }
    var color by remember { mutableStateOf(annotateColors.first()) }
    var sizeFraction by remember { mutableStateOf(annotateDefaultWidth) }
    val entries = remember { mutableStateListOf<AnnotateEntry>() }

    var draftPoints by remember { mutableStateOf<List<EditPoint>>(emptyList()) }
    var draftStart by remember { mutableStateOf<EditPoint?>(null) }
    var draftEnd by remember { mutableStateOf<EditPoint?>(null) }
    var selectedText by remember { mutableStateOf(-1) }

    var textDialogAt by remember { mutableStateOf<EditPoint?>(null) }
    var textInput by remember { mutableStateOf("") }

    val mosaicSmall = remember(bitmap) {
        AnnotationRenderer.mosaicSource(bitmap, bitmap.width, bitmap.height)
    }
    val blurSmall = remember(bitmap) {
        AnnotationRenderer.blurSource(bitmap, bitmap.width, bitmap.height)
    }
    DisposableEffect(bitmap) {
        onDispose {
            mosaicSmall.recycle()
            blurSmall.recycle()
        }
    }

    val sizeRange = if (tool == AnnotateTool.Text) textSizeRange else strokeSizeRange
    LaunchedEffect(tool) {
        sizeFraction = sizeFraction.coerceIn(sizeRange.start, sizeRange.endInclusive)
    }

    fun ubahUkuran(value: Float) {
        sizeFraction = value
        if (tool == AnnotateTool.Text) {
            val index = selectedText
            val entry = entries.getOrNull(index)
            if (entry is AnnotateEntry.Item && entry.item is AnnotationItem.Text) {
                entries[index] = AnnotateEntry.Item(entry.item.copy(size = value))
            }
        }
    }

    fun tambahTeks(teks: String, posisi: EditPoint) {
        entries.add(
            AnnotateEntry.Item(
                AnnotationItem.Text(teks, posisi, sizeFraction, color)
            )
        )
        selectedText = entries.lastIndex
    }

    val previewItems = buildList {
        entries.forEach { if (it is AnnotateEntry.Item) add(it.item) }
        when (tool) {
            AnnotateTool.Pen ->
                if (draftPoints.isNotEmpty()) add(AnnotationItem.Ink(draftPoints, color, sizeFraction))

            AnnotateTool.Arrow -> {
                val start = draftStart
                val end = draftEnd
                if (start != null && end != null) add(AnnotationItem.Arrow(start, end, color, sizeFraction))
            }

            AnnotateTool.Highlight -> {
                val start = draftStart
                val end = draftEnd
                if (start != null && end != null) add(AnnotationItem.Highlight(start, end, color, sizeFraction))
            }

            else -> Unit
        }
    }

    val previewStrokes = buildList {
        entries.forEach {
            if (it is AnnotateEntry.Stroke && !it.blur) add(it.stroke)
        }
        if ((tool == AnnotateTool.Mosaic) && draftPoints.isNotEmpty()) {
            add(BrushStroke(draftPoints, sizeFraction))
        }
    }

    val previewBlur = buildList {
        entries.forEach {
            if (it is AnnotateEntry.Stroke && it.blur) add(it.stroke)
        }
        if ((tool == AnnotateTool.Blur) && draftPoints.isNotEmpty()) {
            add(BrushStroke(draftPoints, sizeFraction))
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val density = LocalDensity.current
            val canvasWidth = with(density) { maxWidth.toPx() }
            val canvasHeight = with(density) { maxHeight.toPx() }
            val imageRect = ImageFit.rect(canvasWidth, canvasHeight, bitmap.width, bitmap.height)

            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val width = imageRect.width.roundToInt().coerceAtLeast(1)
                        val height = imageRect.height.roundToInt().coerceAtLeast(1)
                        native.save()
                        native.translate(imageRect.left, imageRect.top)
                        AnnotationRenderer.render(native, previewItems, width, height)
                        AnnotationRenderer.renderMosaic(native, previewStrokes, mosaicSmall, width, height)
                        AnnotationRenderer.renderBlur(native, previewBlur, blurSmall, width, height)
                        native.restore()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(tool, color, sizeFraction, imageRect) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val start = toNormalized(down.position, imageRect)

                                when (tool) {
                                    AnnotateTool.Pen, AnnotateTool.Mosaic, AnnotateTool.Blur -> {
                                        val points = mutableListOf(start)
                                        draftPoints = points.toList()
                                        trackDrag { position ->
                                            points.add(toNormalized(position, imageRect))
                                            draftPoints = points.toList()
                                        }
                                        val finished = points.toList()
                                        when (tool) {
                                            AnnotateTool.Pen ->
                                                entries.add(AnnotateEntry.Item(AnnotationItem.Ink(finished, color, sizeFraction)))

                                            AnnotateTool.Mosaic ->
                                                entries.add(AnnotateEntry.Stroke(BrushStroke(finished, sizeFraction), blur = false))

                                            else ->
                                                entries.add(AnnotateEntry.Stroke(BrushStroke(finished, sizeFraction), blur = true))
                                        }
                                        draftPoints = emptyList()
                                    }

                                    AnnotateTool.Arrow, AnnotateTool.Highlight -> {
                                        draftStart = start
                                        draftEnd = start
                                        trackDrag { position -> draftEnd = toNormalized(position, imageRect) }
                                        val from = draftStart
                                        val to = draftEnd
                                        if (from != null && to != null) {
                                            val item = if (tool == AnnotateTool.Arrow) {
                                                AnnotationItem.Arrow(from, to, color, sizeFraction)
                                            } else {
                                                AnnotationItem.Highlight(from, to, color, sizeFraction)
                                            }
                                            entries.add(AnnotateEntry.Item(item))
                                        }
                                        draftStart = null
                                        draftEnd = null
                                    }

                                    AnnotateTool.Text -> {
                                        val hit = hitText(down.position, imageRect, bitmap, entries)
                                        if (hit >= 0) {
                                            selectedText = hit
                                            trackDrag { position ->
                                                val entry = entries.getOrNull(hit)
                                                if (entry is AnnotateEntry.Item && entry.item is AnnotationItem.Text) {
                                                    entries[hit] = AnnotateEntry.Item(
                                                        entry.item.copy(position = toNormalized(position, imageRect))
                                                    )
                                                }
                                            }
                                        } else {
                                            var moved = false
                                            trackDrag { position ->
                                                if ((position - down.position).getDistance() > touchSlop) {
                                                    moved = true
                                                }
                                            }
                                            if (!moved) {
                                                textDialogAt = start
                                                textInput = ""
                                            }
                                        }
                                    }
                                }
                            }
                        }
                )
            }
        }

        DrawToolbar(
            tool = tool,
            onToolChange = { tool = it },
            color = color,
            onColorChange = { color = it },
            sizeFraction = sizeFraction,
            sizeRange = sizeRange,
            onSizeChange = { ubahUkuran(it) },
            canUndo = entries.isNotEmpty(),
            onUndo = { if (entries.isNotEmpty()) entries.removeAt(entries.lastIndex) },
            onAddText = {
                textDialogAt = EditPoint(0.5f, 0.5f)
                textInput = ""
            },
            onCancel = onCancel,
            onDone = {
                onCommit(
                    entries.filterIsInstance<AnnotateEntry.Item>().map { it.item },
                    entries.filterIsInstance<AnnotateEntry.Stroke>().filter { !it.blur }.map { it.stroke },
                    entries.filterIsInstance<AnnotateEntry.Stroke>().filter { it.blur }.map { it.stroke }
                )
            }
        )
    }

    val dialogAt = textDialogAt
    if (dialogAt != null) {
        AlertDialog(
            onDismissRequest = { textDialogAt = null },
            title = { Text(stringResource(R.string.annotate_text_title)) },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text(stringResource(R.string.annotate_text_hint)) },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val teks = textInput.trim()
                        if (teks.isNotEmpty()) tambahTeks(teks, dialogAt)
                        textDialogAt = null
                    },
                    enabled = textInput.isNotBlank()
                ) {
                    Text(stringResource(R.string.crop_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { textDialogAt = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** Mengikuti gerakan jari selama masih menekan, lalu berhenti saat jari diangkat. */
private suspend fun AwaitPointerEventScope.trackDrag(onMove: (Offset) -> Unit) {
    while (true) {
        val event = awaitPointerEvent()
        val change: PointerInputChange = event.changes.firstOrNull { it.pressed } ?: break
        change.consume()
        onMove(change.position)
    }
}

/** Mengubah titik layar menjadi koordinat gambar ternormalisasi 0..1. */
private fun toNormalized(position: Offset, rect: Rect): EditPoint {
    val width = rect.width.coerceAtLeast(1f)
    val height = rect.height.coerceAtLeast(1f)
    return EditPoint(
        ((position.x - rect.left) / width).coerceIn(0f, 1f),
        ((position.y - rect.top) / height).coerceIn(0f, 1f)
    )
}

/** Indeks teks yang tersentuh, atau -1 bila tidak ada. */
private fun hitText(
    position: Offset,
    rect: Rect,
    bitmap: Bitmap,
    entries: List<AnnotateEntry>
): Int {
    val scaleX = rect.width / max(1, bitmap.width)
    val scaleY = rect.height / max(1, bitmap.height)
    for (index in entries.indices.reversed()) {
        val item = (entries[index] as? AnnotateEntry.Item)?.item as? AnnotationItem.Text ?: continue
        val bounds = AnnotationRenderer.textBounds(item, bitmap.width, bitmap.height)
        val left = rect.left + (bounds.left - TEXT_TOUCH_MARGIN) * scaleX
        val top = rect.top + (bounds.top - TEXT_TOUCH_MARGIN) * scaleY
        val right = rect.left + (bounds.right + TEXT_TOUCH_MARGIN) * scaleX
        val bottom = rect.top + (bounds.bottom + TEXT_TOUCH_MARGIN) * scaleY
        if (position.x in left..right && position.y in top..bottom) return index
    }
    return -1
}

/** Toleransi sentuh teks dalam piksel gambar. */
private const val TEXT_TOUCH_MARGIN = 16f
