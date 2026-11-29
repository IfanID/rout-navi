package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rout.navi.R
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Pegangan pangkas yang sedang digeser. */
private enum class CropHandle {
    TopLeft, TopRight, BottomLeft, BottomRight,
    EdgeTop, EdgeBottom, EdgeLeft, EdgeRight,
    Move
}

/** Gaya garis bantu di dalam kotak pangkas. */
private enum class CropGrid { Thirds, Grid, Diagonal, None }

private const val MAX_ZOOM = 6f

/** Benar bila pegangan menggeser sisi kiri kotak. */
private val CropHandle.gripsLeft: Boolean
    get() = this == CropHandle.TopLeft || this == CropHandle.BottomLeft || this == CropHandle.EdgeLeft

/** Benar bila pegangan menggeser sisi atas kotak. */
private val CropHandle.gripsTop: Boolean
    get() = this == CropHandle.TopLeft || this == CropHandle.TopRight || this == CropHandle.EdgeTop

/** Benar bila pegangan ada di salah satu sudut. */
private val CropHandle.isCorner: Boolean
    get() = this == CropHandle.TopLeft || this == CropHandle.TopRight ||
        this == CropHandle.BottomLeft || this == CropHandle.BottomRight

/** Pilihan rasio pangkas: label dan nilai lebar/tinggi; null berarti bebas. */
private val cropRatios = listOf(
    R.string.crop_ratio_free to null,
    R.string.crop_ratio_square to 1f,
    R.string.crop_ratio_four_three to 4f / 3f,
    R.string.crop_ratio_sixteen_nine to 16f / 9f
)

/**
 * Lapisan pangkas. Gambar ditampilkan pas di tengah, bisa di-zoom dan digeser
 * dengan dua jari. Kotak pangkas diubah lewat empat sudut atau keempat sisinya,
 * badan kotak untuk menggeser, dan kaca pembesar membantu menempatkan sudut
 * dengan presisi. Hasil dikirim sebagai [ImageEditOp.Crop] ternormalisasi.
 */
@Composable
fun CropView(
    bitmap: Bitmap,
    onApply: (ImageEditOp.Crop) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ratio by remember { mutableStateOf<Float?>(null) }
    var grid by remember { mutableStateOf(CropGrid.Thirds) }
    var pendingCrop by remember { mutableStateOf<ImageEditOp.Crop?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        CropCanvas(
            bitmap = bitmap,
            ratio = ratio,
            grid = grid,
            onCropChanged = { pendingCrop = it },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        ControlRow {
            cropRatios.forEach { (labelRes, value) ->
                FilterChip(
                    selected = ratio == value,
                    onClick = { ratio = value },
                    label = { Text(stringResource(labelRes)) }
                )
            }
        }

        ControlRow {
            gridOptions.forEach { (labelRes, value) ->
                FilterChip(
                    selected = grid == value,
                    onClick = { grid = value },
                    label = { Text(stringResource(labelRes)) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { pendingCrop?.let(onApply) },
                enabled = pendingCrop != null
            ) {
                Text(stringResource(R.string.crop_apply))
            }
        }
    }
}

private val gridOptions = listOf(
    R.string.crop_grid_thirds to CropGrid.Thirds,
    R.string.crop_grid_grid to CropGrid.Grid,
    R.string.crop_grid_diagonal to CropGrid.Diagonal,
    R.string.crop_grid_none to CropGrid.None
)

/** Deretan chip yang bisa digulir mendatar. */
@Composable
private fun ControlRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Kanvas pangkas. Kotak disimpan dalam koordinat ternormalisasi terhadap
 * gambar, sedangkan zoom dan geser hanya mengubah tampilan, sehingga kotak
 * tetap menempel pada bagian gambar yang sama.
 */
@Composable
private fun CropCanvas(
    bitmap: Bitmap,
    ratio: Float?,
    grid: CropGrid,
    onCropChanged: (ImageEditOp.Crop) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val fullWidth = with(density) { maxWidth.toPx() }
        val fullHeight = with(density) { maxHeight.toPx() }

        // Jarak aman di tepi kanvas supaya sudut kotak tidak menempel ke tepi
        // layar. Tepi layar dipakai gestur sistem, dan jari sulit menjangkaunya.
        val insetDp = minOf(24.dp, minOf(maxWidth, maxHeight) / 6)
        val inset = with(density) { insetDp.toPx() }
        val baseRect = ImageFit.rect(
            (fullWidth - inset * 2f).coerceAtLeast(1f),
            (fullHeight - inset * 2f).coerceAtLeast(1f),
            bitmap.width,
            bitmap.height
        )

        var zoom by remember { mutableStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        var activeHandle by remember { mutableStateOf<CropHandle?>(null) }
        var crop by remember(bitmap) { mutableStateOf(Rect(0f, 0f, 1f, 1f)) }

        LaunchedEffect(ratio) {
            crop = normalizeRect(fittedRect(baseRect, ratio), baseRect)
        }

        LaunchedEffect(crop) {
            onCropChanged(ImageEditOp.Crop(crop.left, crop.top, crop.right, crop.bottom))
        }

        val touchRadius = with(density) { 32.dp.toPx() }
        val snap = with(density) { 12.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insetDp)
                .pointerInput(baseRect, ratio, bitmap) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val disp = displayRect(baseRect, zoom, pan)
                        val target = toCanvas(crop, disp)
                        val handle = handleAt(down.position, target, touchRadius)
                        activeHandle = handle
                        down.consume()

                        var previous = down.position
                        var pointerCount = 1
                        var previousSpan = 0f

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                val centroid = pressed.centroid()
                                val span = pressed.span()
                                if (pointerCount < 2) {
                                    previous = centroid
                                    previousSpan = span
                                } else {
                                    val factor = if (previousSpan > 1f) span / previousSpan else 1f
                                    val nextZoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
                                    val current = displayRect(baseRect, zoom, pan)
                                    pan = zoomAround(current, baseRect, zoom, nextZoom, centroid, pan)
                                    zoom = nextZoom
                                    pan = clampPan(Offset(pan.x + centroid.x - previous.x, pan.y + centroid.y - previous.y), baseRect, zoom)
                                    previous = centroid
                                    previousSpan = span
                                }
                                pointerCount = 2
                                event.changes.forEach { it.consume() }
                            } else {
                                val position = pressed[0].position
                                if (pointerCount != 1) {
                                    pointerCount = 1
                                    previous = position
                                }
                                val delta = Offset(position.x - previous.x, position.y - previous.y)
                                previous = position

                                val current = displayRect(baseRect, zoom, pan)
                                val activeHandleNow = activeHandle
                                if (activeHandleNow == null) {
                                    pan = clampPan(Offset(pan.x + delta.x, pan.y + delta.y), baseRect, zoom)
                                } else {
                                    val resized = resizeCrop(
                                        current = toCanvas(crop, current),
                                        handle = activeHandleNow,
                                        dx = delta.x,
                                        dy = delta.y,
                                        bounds = current,
                                        ratio = ratio,
                                        snap = snap
                                    )
                                    crop = toNormalized(resized, current)
                                }
                                pressed[0].consume()
                            }
                        }
                        activeHandle = null
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = 1f
                            pan = Offset.Zero
                        }
                    )
                }
        ) {
            val disp = displayRect(baseRect, zoom, pan)
            val cropCanvas = toCanvas(crop, disp)

            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCropOverlay(cropCanvas, grid, zoom)
                val handle = activeHandle
                if (handle != null && handle.isCorner) {
                    drawLoupe(bitmap, disp, handlePoint(cropCanvas, handle), cropCanvas, size)
                }
            }
        }
    }
}

/** Kotak tampilan gambar untuk [zoom] dan [pan] tertentu. */
private fun displayRect(base: Rect, zoom: Float, pan: Offset): Rect {
    val width = base.width * zoom
    val height = base.height * zoom
    val centerX = base.left + base.width / 2f + pan.x
    val centerY = base.top + base.height / 2f + pan.y
    return Rect(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f)
}

/** Membatasi geser agar gambar selalu menutupi area dasarnya. */
private fun clampPan(pan: Offset, base: Rect, zoom: Float): Offset {
    val maxX = (base.width * zoom - base.width) / 2f
    val maxY = (base.height * zoom - base.height) / 2f
    return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
}

/** Geser yang membuat titik di bawah [focus] tetap di tempatnya saat zoom berubah. */
private fun zoomAround(current: Rect, base: Rect, oldZoom: Float, newZoom: Float, focus: Offset, pan: Offset): Offset {
    val centerX = base.left + base.width / 2f
    val centerY = base.top + base.height / 2f
    val baseX = centerX + (focus.x - centerX - pan.x) / oldZoom
    val baseY = centerY + (focus.y - centerY - pan.y) / oldZoom
    return Offset(
        focus.x - centerX - (baseX - centerX) * newZoom,
        focus.y - centerY - (baseY - centerY) * newZoom
    )
}

private fun toCanvas(norm: Rect, disp: Rect): Rect = Rect(
    disp.left + norm.left * disp.width,
    disp.top + norm.top * disp.height,
    disp.left + norm.right * disp.width,
    disp.top + norm.bottom * disp.height
)

private fun toNormalized(rect: Rect, disp: Rect): Rect {
    val width = disp.width.coerceAtLeast(1f)
    val height = disp.height.coerceAtLeast(1f)
    return Rect(
        ((rect.left - disp.left) / width).coerceIn(0f, 1f),
        ((rect.top - disp.top) / height).coerceIn(0f, 1f),
        ((rect.right - disp.left) / width).coerceIn(0f, 1f),
        ((rect.bottom - disp.top) / height).coerceIn(0f, 1f)
    )
}

private fun normalizeRect(rect: Rect, base: Rect): Rect = toNormalized(rect, base)

private fun List<androidx.compose.ui.input.pointer.PointerInputChange>.centroid(): Offset {
    var x = 0f
    var y = 0f
    forEach { x += it.position.x; y += it.position.y }
    return Offset(x / size, y / size)
}

private fun List<androidx.compose.ui.input.pointer.PointerInputChange>.span(): Float =
    if (size >= 2) (this[0].position - this[1].position).getDistance() else 0f

/** Titik sebuah pegangan di dalam kotak pangkas kanvas. */
private fun handlePoint(crop: Rect, handle: CropHandle): Offset = when (handle) {
    CropHandle.TopLeft -> Offset(crop.left, crop.top)
    CropHandle.TopRight -> Offset(crop.right, crop.top)
    CropHandle.BottomLeft -> Offset(crop.left, crop.bottom)
    CropHandle.BottomRight -> Offset(crop.right, crop.bottom)
    CropHandle.EdgeTop -> Offset(crop.left + crop.width / 2f, crop.top)
    CropHandle.EdgeBottom -> Offset(crop.left + crop.width / 2f, crop.bottom)
    CropHandle.EdgeLeft -> Offset(crop.left, crop.top + crop.height / 2f)
    CropHandle.EdgeRight -> Offset(crop.right, crop.top + crop.height / 2f)
    CropHandle.Move -> Offset(crop.left + crop.width / 2f, crop.top + crop.height / 2f)
}

/** Menggambar peredupan, grid, bingkai, dan pegangan kotak pangkas. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCropOverlay(
    crop: Rect,
    grid: CropGrid,
    zoom: Float
) {
    val scrim = Color.Black.copy(alpha = 0.55f)
    drawRect(scrim, topLeft = Offset(0f, 0f), size = Size(size.width, crop.top.coerceAtLeast(0f)))
    drawRect(
        scrim,
        topLeft = Offset(0f, crop.bottom),
        size = Size(size.width, (size.height - crop.bottom).coerceAtLeast(0f))
    )
    drawRect(
        scrim,
        topLeft = Offset(0f, crop.top),
        size = Size(crop.left.coerceAtLeast(0f), crop.height)
    )
    drawRect(
        scrim,
        topLeft = Offset(crop.right, crop.top),
        size = Size((size.width - crop.right).coerceAtLeast(0f), crop.height)
    )

    val guideColor = Color.White.copy(alpha = 0.45f)
    val guideWidth = 1.dp.toPx()
    when (grid) {
        CropGrid.Thirds -> {
            for (i in 1..2) {
                val x = crop.left + crop.width * i / 3f
                drawLine(guideColor, Offset(x, crop.top), Offset(x, crop.bottom), guideWidth)
                val y = crop.top + crop.height * i / 3f
                drawLine(guideColor, Offset(crop.left, y), Offset(crop.right, y), guideWidth)
            }
        }
        CropGrid.Grid -> {
            for (i in 1..3) {
                val x = crop.left + crop.width * i / 4f
                drawLine(guideColor, Offset(x, crop.top), Offset(x, crop.bottom), guideWidth)
                val y = crop.top + crop.height * i / 4f
                drawLine(guideColor, Offset(crop.left, y), Offset(crop.right, y), guideWidth)
            }
        }
        CropGrid.Diagonal -> {
            drawLine(guideColor, Offset(crop.left, crop.top), Offset(crop.right, crop.bottom), guideWidth)
            drawLine(guideColor, Offset(crop.right, crop.top), Offset(crop.left, crop.bottom), guideWidth)
        }
        CropGrid.None -> Unit
    }

    drawRect(
        color = Color.White,
        topLeft = Offset(crop.left, crop.top),
        size = Size(crop.width, crop.height),
        style = Stroke(width = 2.dp.toPx())
    )

    // Penanda sisi: batang pendek di tengah tiap sisi.
    val barLength = 28.dp.toPx()
    val barWidth = 4.dp.toPx()
    val centerX = crop.left + crop.width / 2f
    val centerY = crop.top + crop.height / 2f
    drawLine(Color.White, Offset(centerX - barLength / 2f, crop.top), Offset(centerX + barLength / 2f, crop.top), barWidth, StrokeCap.Round)
    drawLine(Color.White, Offset(centerX - barLength / 2f, crop.bottom), Offset(centerX + barLength / 2f, crop.bottom), barWidth, StrokeCap.Round)
    drawLine(Color.White, Offset(crop.left, centerY - barLength / 2f), Offset(crop.left, centerY + barLength / 2f), barWidth, StrokeCap.Round)
    drawLine(Color.White, Offset(crop.right, centerY - barLength / 2f), Offset(crop.right, centerY + barLength / 2f), barWidth, StrokeCap.Round)

    val handleRadius = if (zoom > 1.2f) 7.dp.toPx() else 9.dp.toPx()
    val borderWidth = 2.dp.toPx()
    listOf(
        Offset(crop.left, crop.top),
        Offset(crop.right, crop.top),
        Offset(crop.left, crop.bottom),
        Offset(crop.right, crop.bottom)
    ).forEach { point ->
        drawCircle(Color.White, radius = handleRadius, center = point)
        drawCircle(Color.Black.copy(alpha = 0.3f), radius = handleRadius, center = point, style = Stroke(width = borderWidth))
    }
}

/**
 * Kaca pembesar di dekat sudut yang sedang digeser. Isinya potongan gambar
 * pada perbesaran tetap, sehingga sudut bisa ditempatkan dengan teliti.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLoupe(
    bitmap: Bitmap,
    disp: Rect,
    corner: Offset,
    crop: Rect,
    canvasSize: Size
) {
    if (disp.width <= 0f || disp.height <= 0f) return
    val diameter = 104.dp.toPx()
    val scale = disp.width / bitmap.width
    if (scale <= 0f) return

    // Tempatkan kaca di sisi berlawanan dari sudut agar tidak tertutup jari.
    val above = corner.y > canvasSize.height / 2f
    val centerX = corner.x.coerceIn(diameter / 2f, canvasSize.width - diameter / 2f)
    val rawY = if (above) corner.y - diameter / 2f - 48.dp.toPx() else corner.y + diameter / 2f + 48.dp.toPx()
    val centerY = rawY.coerceIn(diameter / 2f, canvasSize.height - diameter / 2f)

    // Potongan gambar di sekitar sudut, dibagi perbesaran kaca.
    val sample = diameter / (2.5f * scale)
    val bitmapX = (corner.x - disp.left) / disp.width * bitmap.width
    val bitmapY = (corner.y - disp.top) / disp.height * bitmap.height
    val srcLeft = (bitmapX - sample / 2f).roundToInt().coerceIn(0, bitmap.width - 1)
    val srcTop = (bitmapY - sample / 2f).roundToInt().coerceIn(0, bitmap.height - 1)
    val srcSize = sample.roundToInt().coerceIn(1, min(bitmap.width, bitmap.height))

    val circle = Path().apply {
        addOval(
            Rect(
                centerX - diameter / 2f,
                centerY - diameter / 2f,
                centerX + diameter / 2f,
                centerY + diameter / 2f
            )
        )
    }

    clipPath(circle) {
        drawImage(
            image = bitmap.asImageBitmap(),
            srcOffset = IntOffset(srcLeft, srcTop),
            srcSize = IntSize(srcSize, srcSize),
            dstOffset = IntOffset((centerX - diameter / 2f).roundToInt(), (centerY - diameter / 2f).roundToInt()),
            dstSize = IntSize(diameter.roundToInt(), diameter.roundToInt()),
            filterQuality = FilterQuality.Medium
        )
    }
    drawPath(circle, Color.White, style = Stroke(width = 3.dp.toPx()))

    // Garis bidik di tengah kaca.
    val armLen = diameter / 4f
    drawLine(Color.White.copy(alpha = 0.8f), Offset(centerX - armLen, centerY), Offset(centerX + armLen, centerY), 1.dp.toPx())
    drawLine(Color.White.copy(alpha = 0.8f), Offset(centerX, centerY - armLen), Offset(centerX, centerY + armLen), 1.dp.toPx())
}

/** Menentukan pegangan mana yang tersentuh, atau badan kotak untuk digeser. */
private fun handleAt(position: Offset, crop: Rect, radius: Float): CropHandle? {
    val corners = listOf(
        CropHandle.TopLeft to Offset(crop.left, crop.top),
        CropHandle.TopRight to Offset(crop.right, crop.top),
        CropHandle.BottomLeft to Offset(crop.left, crop.bottom),
        CropHandle.BottomRight to Offset(crop.right, crop.bottom)
    )
    corners.forEach { (handle, point) ->
        if ((position - point).getDistance() <= radius) return handle
    }

    val withinX = position.x in crop.left..crop.right
    val withinY = position.y in crop.top..crop.bottom
    if (withinX && abs(position.y - crop.top) <= radius) return CropHandle.EdgeTop
    if (withinX && abs(position.y - crop.bottom) <= radius) return CropHandle.EdgeBottom
    if (withinY && abs(position.x - crop.left) <= radius) return CropHandle.EdgeLeft
    if (withinY && abs(position.x - crop.right) <= radius) return CropHandle.EdgeRight

    return if (crop.contains(position)) CropHandle.Move else null
}

/** Kotak pangkas terbesar dengan [ratio] tertentu di tengah area gambar. */
private fun fittedRect(bounds: Rect, ratio: Float?): Rect {
    if (ratio == null || ratio <= 0f || bounds.height <= 0f) return bounds
    var width = bounds.width
    var height = width / ratio
    if (height > bounds.height) {
        height = bounds.height
        width = height * ratio
    }
    val centerX = bounds.left + bounds.width / 2f
    val centerY = bounds.top + bounds.height / 2f
    return Rect(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f)
}

/**
 * Menghitung kotak pangkas baru dari geseran. Sudut atau tepi digeser sesuai
 * pegangan, ukuran minimum dijaga, hasilnya selalu di dalam gambar, dan sisi
 * yang mendekati tepi gambar akan menempel ke tepi ([snap]).
 */
private fun resizeCrop(
    current: Rect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    bounds: Rect,
    ratio: Float?,
    snap: Float
): Rect {
    val minSize = min(bounds.width, bounds.height).coerceAtMost(64f).coerceAtLeast(48f)

    if (handle == CropHandle.Move) {
        val width = current.width
        val height = current.height
        val left = (current.left + dx).coerceIn(bounds.left, (bounds.right - width).coerceAtLeast(bounds.left))
        val top = (current.top + dy).coerceIn(bounds.top, (bounds.bottom - height).coerceAtLeast(bounds.top))
        return Rect(left, top, left + width, top + height)
    }

    return if (ratio == null) {
        resizeFree(current, handle, dx, dy, bounds, minSize, snap)
    } else {
        resizeFixedRatio(current, handle, dx, dy, bounds, ratio, minSize)
    }
}

/** Geser bebas tanpa rasio tetap, dengan snap ke tepi gambar. */
private fun resizeFree(
    current: Rect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    bounds: Rect,
    minSize: Float,
    snap: Float
): Rect {
    var left = current.left
    var top = current.top
    var right = current.right
    var bottom = current.bottom

    when (handle) {
        CropHandle.TopLeft -> { left += dx; top += dy }
        CropHandle.TopRight -> { right += dx; top += dy }
        CropHandle.BottomLeft -> { left += dx; bottom += dy }
        CropHandle.BottomRight -> { right += dx; bottom += dy }
        CropHandle.EdgeLeft -> left += dx
        CropHandle.EdgeRight -> right += dx
        CropHandle.EdgeTop -> top += dy
        CropHandle.EdgeBottom -> bottom += dy
        CropHandle.Move -> {}
    }

    left = left.coerceIn(bounds.left, right - minSize)
    top = top.coerceIn(bounds.top, bottom - minSize)
    right = right.coerceIn(left + minSize, bounds.right)
    bottom = bottom.coerceIn(top + minSize, bounds.bottom)

    left = snapTo(left, bounds.left, snap)
    top = snapTo(top, bounds.top, snap)
    right = snapTo(right, bounds.right, snap)
    bottom = snapTo(bottom, bounds.bottom, snap)

    return Rect(left, top, right, bottom)
}

/** Menempelkan [value] ke [target] bila selisihnya tidak lebih dari [threshold]. */
private fun snapTo(value: Float, target: Float, threshold: Float): Float =
    if (abs(value - target) <= threshold) target else value

/**
 * Geser dengan rasio tetap. Sudut memakai sudut lawan sebagai jangkar, tepi
 * memakai tepi lawan sebagai jangkar, dan sisi lainnya mengikuti pusat kotak
 * supaya bentuk tidak melompat saat salah satu sisi digeser.
 */
private fun resizeFixedRatio(
    current: Rect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    bounds: Rect,
    ratio: Float,
    minSize: Float
): Rect {
    val anchorX = if (handle.gripsLeft) current.right else current.left
    val anchorY = if (handle.gripsTop) current.bottom else current.top

    var width: Float
    var height: Float

    when {
        handle.isCorner -> {
            val draggedX = if (handle.gripsLeft) current.left + dx else current.right + dx
            val draggedY = if (handle.gripsTop) current.top + dy else current.bottom + dy
            width = abs(draggedX - anchorX)
            height = abs(draggedY - anchorY)
            // Ikuti sisi yang bergerak lebih jauh agar sudut terasa menempel.
            if (width / ratio >= height) height = width / ratio else width = height * ratio
        }

        handle == CropHandle.EdgeLeft || handle == CropHandle.EdgeRight -> {
            val draggedX = if (handle.gripsLeft) current.left + dx else current.right + dx
            width = abs(draggedX - anchorX)
            height = width / ratio
        }

        else -> {
            val draggedY = if (handle.gripsTop) current.top + dy else current.bottom + dy
            height = abs(draggedY - anchorY)
            width = height * ratio
        }
    }

    val centerX = current.left + current.width / 2f
    val centerY = current.top + current.height / 2f

    val maxWidth = when {
        handle == CropHandle.EdgeTop || handle == CropHandle.EdgeBottom ->
            2f * min(centerX - bounds.left, bounds.right - centerX)
        handle.gripsLeft -> anchorX - bounds.left
        else -> bounds.right - anchorX
    }
    val maxHeight = when {
        handle == CropHandle.EdgeLeft || handle == CropHandle.EdgeRight ->
            2f * min(centerY - bounds.top, bounds.bottom - centerY)
        handle.gripsTop -> anchorY - bounds.top
        else -> bounds.bottom - anchorY
    }

    if (width > maxWidth) {
        width = maxWidth
        height = width / ratio
    }
    if (height > maxHeight) {
        height = maxHeight
        width = height * ratio
    }
    width = width.coerceAtLeast(minSize)
    height = height.coerceAtLeast(minSize)

    val left: Float
    val top: Float
    when (handle) {
        CropHandle.TopLeft -> { left = anchorX - width; top = anchorY - height }
        CropHandle.TopRight -> { left = anchorX; top = anchorY - height }
        CropHandle.BottomLeft -> { left = anchorX - width; top = anchorY }
        CropHandle.BottomRight -> { left = anchorX; top = anchorY }
        CropHandle.EdgeLeft -> { left = anchorX - width; top = centerY - height / 2f }
        CropHandle.EdgeRight -> { left = anchorX; top = centerY - height / 2f }
        CropHandle.EdgeTop -> { left = centerX - width / 2f; top = anchorY - height }
        CropHandle.EdgeBottom -> { left = centerX - width / 2f; top = anchorY }
        CropHandle.Move -> { left = current.left; top = current.top }
    }

    return clampInside(Rect(left, top, left + width, top + height), bounds)
}

/** Menggeser kotak agar seluruhnya berada di dalam [bounds]. */
private fun clampInside(rect: Rect, bounds: Rect): Rect {
    val dx = when {
        rect.width >= bounds.width -> bounds.left - rect.left
        rect.left < bounds.left -> bounds.left - rect.left
        rect.right > bounds.right -> bounds.right - rect.right
        else -> 0f
    }
    val dy = when {
        rect.height >= bounds.height -> bounds.top - rect.top
        rect.top < bounds.top -> bounds.top - rect.top
        rect.bottom > bounds.bottom -> bounds.bottom - rect.bottom
        else -> 0f
    }
    return if (dx == 0f && dy == 0f) {
        rect
    } else {
        Rect(rect.left + dx, rect.top + dy, rect.right + dx, rect.bottom + dy)
    }
}
