package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rout.navi.R
import com.rout.navi.common.showMsg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Layar editor foto. Bitmap sumber dibaca sekali, lalu seluruh langkah edit
 * disimpan sebagai riwayat sehingga undo/redo cukup menghitung ulang dari
 * sumber tanpa menyimpan banyak salinan bitmap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageEditScreen(
    file: File,
    onClose: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = remember { ImageEditSession() }

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var showCrop by remember { mutableStateOf(false) }
    var showStraighten by remember { mutableStateOf(false) }
    var showAnnotate by remember { mutableStateOf(false) }
    var showResize by remember { mutableStateOf(false) }
    var showingOriginal by remember { mutableStateOf(false) }
    var showDownscaleWarning by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(file) {
        val decoded = ImageEditor.decode(Uri.fromFile(file))
        if (decoded == null) loadFailed = true else source = decoded
    }

    // Beri tahu bila foto lebih besar dari batas kerja, karena hasil simpan
    // akan beresolusi lebih rendah daripada aslinya.
    LaunchedEffect(file) {
        val size = withContext(Dispatchers.IO) {
            ImageEditor.readImageSize(Uri.fromFile(file))
        }
        val limit = ImageEditor.maxWorkingDim
        if (size != null && maxOf(size.first, size.second) > limit) {
            showDownscaleWarning = true
        }
    }

    // Hasil = sumber + seluruh langkah. Dihitung di thread lain supaya
    // menambah putar/pangkas tidak menghambat animasi.
    LaunchedEffect(source, session.ops.toList()) {
        val base = source ?: return@LaunchedEffect
        val ops = session.ops.toList()
        val result = withContext(Dispatchers.Default) {
            runCatching { ImageEditor.applyOps(base, ops) }.getOrDefault(base)
        }
        val previous = working
        working = result
        if (previous != null && previous !== result && previous !== base) previous.recycle()
    }

    fun tutup() {
        if (session.hasChanges) showDiscardDialog = true else onClose()
    }

    val adaMode = showCrop || showStraighten || showAnnotate

    fun keluarMode() {
        showCrop = false
        showStraighten = false
        showAnnotate = false
    }

    fun simpan(overwrite: Boolean) {
        val result = working ?: return
        showSaveDialog = false
        isSaving = true
        scope.launch {
            val berhasil = withContext(Dispatchers.IO) {
                if (overwrite) {
                    val ok = ImageEditor.saveOverwrite(result, file)
                    if (ok) ImageEditor.notifyMediaScanner(file)
                    ok
                } else {
                    val copy = ImageEditor.saveAsCopy(result, file)
                    if (copy != null) ImageEditor.notifyMediaScanner(copy)
                    copy != null
                }
            }
            isSaving = false
            if (berhasil) onSaved() else showMsg(R.string.image_save_failed)
        }
    }

    BackHandler(enabled = !isSaving) { if (adaMode) keluarMode() else tutup() }

    val canOverwrite = ImageEditor.isOverwritable(file.extension)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = file.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (adaMode) keluarMode() else tutup() }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                    }
                },
                actions = {
                    if (!adaMode) {
                        CompareButton(
                            enabled = source != null && working !== source && !isSaving,
                            onHoldChange = { showingOriginal = it }
                        )
                        IconButton(onClick = { session.undo() }, enabled = session.canUndo && !isSaving) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.undo)
                            )
                        }
                        IconButton(onClick = { session.redo() }, enabled = session.canRedo && !isSaving) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = stringResource(R.string.redo)
                            )
                        }
                        IconButton(
                            onClick = { if (session.hasChanges) showSaveDialog = true else onClose() },
                            enabled = source != null && !isSaving
                        ) {
                            Icon(Icons.Default.Save, contentDescription = stringResource(R.string.save))
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!adaMode) {
                EditControls(
                    enabled = !isSaving,
                    onRotateLeft = { session.add(ImageEditOp.RotateLeft) },
                    onRotateRight = { session.add(ImageEditOp.RotateRight) },
                    onFlipHorizontal = { session.add(ImageEditOp.FlipHorizontal) },
                    onFlipVertical = { session.add(ImageEditOp.FlipVertical) },
                    onCrop = { showCrop = true },
                    onStraighten = { showStraighten = true },
                    onAnnotate = { showAnnotate = true },
                    onResize = { showResize = true },
                    onReset = { session.clearAll() },
                    hasChanges = session.hasChanges
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        // Bar atas/bawah sudah menangani insetnya sendiri, dan SafeSurface di
        // atas layar ini sudah memberi jarak bilah navigasi.
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val bitmap = working ?: source
            val shown = if (showingOriginal) source else bitmap
            when {
                loadFailed -> FailedState()
                bitmap == null -> LoadingState()
                showCrop -> CropView(
                    bitmap = bitmap,
                    onApply = { op ->
                        // Pangkas penuh tidak mengubah apa pun, jadi tidak perlu
                        // menambah langkah ke riwayat.
                        if (!op.isFull) session.add(op)
                        showCrop = false
                    },
                    onCancel = { showCrop = false }
                )

                showStraighten -> StraightenView(
                    bitmap = bitmap,
                    onApply = { op ->
                        if (op.degrees != 0f) session.add(op)
                        showStraighten = false
                    },
                    onCancel = { showStraighten = false }
                )

                showAnnotate -> AnnotateView(
                    bitmap = bitmap,
                    onCommit = { items, mosaic, blur ->
                        if (items.isNotEmpty()) session.add(ImageEditOp.Annotation(items))
                        if (mosaic.isNotEmpty()) session.add(ImageEditOp.Mosaic(mosaic))
                        if (blur.isNotEmpty()) session.add(ImageEditOp.Blur(blur))
                        showAnnotate = false
                    },
                    onCancel = { showAnnotate = false }
                )

                else -> Image(
                    bitmap = (shown ?: bitmap).asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (showDownscaleWarning && !loadFailed && bitmap != null) {
                DownscaleWarning(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(8.dp)
                )
            }

            if (isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.image_editor_saving),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveChangesDialog(
            canOverwrite = canOverwrite,
            onCopy = { simpan(false) },
            onOverwrite = { simpan(true) },
            onDismiss = { showSaveDialog = false }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.discard_changes_title)) },
            text = { Text(stringResource(R.string.discard_changes_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onClose()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.discard)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showResize) {
        val result = working
        ResizeDialog(
            currentWidth = result?.width ?: 0,
            currentHeight = result?.height ?: 0,
            onApply = { width, height ->
                session.add(ImageEditOp.Resize(width, height))
                showResize = false
            },
            onDismiss = { showResize = false }
        )
    }
}

/** Tombol bandingkan: tahan untuk melihat foto asli, lepas untuk kembali. */
@Composable
private fun CompareButton(enabled: Boolean, onHoldChange: (Boolean) -> Unit) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onHoldChange(true)
                        tryAwaitRelease()
                        onHoldChange(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Compare,
            contentDescription = stringResource(R.string.image_editor_compare),
            tint = tint
        )
    }
}

/**
 * Dialog ukuran gambar. Rasio asli dikunci: mengubah satu sisi menghitung sisi
 * lainnya otomatis, dan ada pilihan persentase cepat.
 */
@Composable
private fun ResizeDialog(
    currentWidth: Int,
    currentHeight: Int,
    onApply: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var widthText by remember { mutableStateOf(currentWidth.toString()) }
    var heightText by remember { mutableStateOf(currentHeight.toString()) }

    val width = widthText.toIntOrNull()
    val height = heightText.toIntOrNull()
    val valid = width != null && height != null && width >= 1 && height >= 1

    fun ubahLebar(teks: String) {
        widthText = teks
        val w = teks.toIntOrNull() ?: return
        if (currentWidth > 0 && w >= 1) {
            heightText = (w.toLong() * currentHeight / currentWidth).coerceAtLeast(1L).toString()
        }
    }

    fun ubahTinggi(teks: String) {
        heightText = teks
        val h = teks.toIntOrNull() ?: return
        if (currentHeight > 0 && h >= 1) {
            widthText = (h.toLong() * currentWidth / currentHeight).coerceAtLeast(1L).toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.resize_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.resize_current, currentWidth, currentHeight),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { ubahLebar(it) },
                        label = { Text(stringResource(R.string.resize_width)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { ubahTinggi(it) },
                        label = { Text(stringResource(R.string.resize_height)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(100, 75, 50, 25).forEach { percent ->
                        TextButton(onClick = {
                            widthText = (currentWidth.toLong() * percent / 100).coerceAtLeast(1L).toString()
                            heightText = (currentHeight.toLong() * percent / 100).coerceAtLeast(1L).toString()
                        }) {
                            Text("$percent%")
                        }
                    }
                }
                if (!valid) {
                    Text(
                        text = stringResource(R.string.resize_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (width != null && height != null) onApply(width, height) },
                enabled = valid
            ) {
                Text(stringResource(R.string.crop_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/** Baris alat edit di bawah: putar, balik, pangkas, luruskan, gambar, ukuran, reset. */
@Composable
private fun EditControls(
    enabled: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onCrop: () -> Unit,
    onStraighten: () -> Unit,
    onAnnotate: () -> Unit,
    onResize: () -> Unit,
    onReset: () -> Unit,
    hasChanges: Boolean
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorToolButton(
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                labelRes = R.string.image_editor_rotate_left,
                enabled = enabled,
                onClick = onRotateLeft
            )
            EditorToolButton(
                icon = Icons.AutoMirrored.Filled.RotateRight,
                labelRes = R.string.image_editor_rotate_right,
                enabled = enabled,
                onClick = onRotateRight
            )
            EditorToolButton(
                icon = Icons.Default.Flip,
                labelRes = R.string.image_editor_flip_horizontal,
                enabled = enabled,
                onClick = onFlipHorizontal
            )
            EditorToolButton(
                icon = Icons.Default.Flip,
                labelRes = R.string.image_editor_flip_vertical,
                enabled = enabled,
                rotateIcon = true,
                onClick = onFlipVertical
            )
            EditorToolButton(
                icon = Icons.Default.Crop,
                labelRes = R.string.image_editor_crop,
                enabled = enabled,
                onClick = onCrop
            )
            EditorToolButton(
                icon = Icons.Default.Straighten,
                labelRes = R.string.image_editor_straighten,
                enabled = enabled,
                onClick = onStraighten
            )
            EditorToolButton(
                icon = Icons.Default.Brush,
                labelRes = R.string.image_editor_annotate,
                enabled = enabled,
                onClick = onAnnotate
            )
            EditorToolButton(
                icon = Icons.Default.AspectRatio,
                labelRes = R.string.image_editor_resize,
                enabled = enabled,
                onClick = onResize
            )
            EditorToolButton(
                icon = Icons.Default.Refresh,
                labelRes = R.string.image_editor_reset,
                enabled = enabled && hasChanges,
                onClick = onReset
            )
        }
    }
}

@Composable
private fun EditorToolButton(
    icon: ImageVector,
    labelRes: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    rotateIcon: Boolean = false
) {
    val label = stringResource(labelRes)
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .then(if (rotateIcon) Modifier.graphicsLayer { rotationZ = 90f } else Modifier)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Dialog pilihan cara menyimpan: salinan baru atau menimpa berkas asli. */
@Composable
private fun SaveChangesDialog(
    canOverwrite: Boolean,
    onCopy: () -> Unit,
    onOverwrite: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_changes_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.save_changes_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                SaveOption(
                    icon = Icons.Default.FileCopy,
                    title = stringResource(R.string.save_as_copy),
                    note = stringResource(R.string.save_copy_note),
                    onClick = onCopy
                )
                Spacer(modifier = Modifier.height(8.dp))
                SaveOption(
                    icon = Icons.Default.Save,
                    title = stringResource(R.string.save_overwrite),
                    note = stringResource(
                        if (canOverwrite) R.string.save_overwrite_note else R.string.save_convert_note
                    ),
                    enabled = canOverwrite,
                    onClick = onOverwrite
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun SaveOption(
    icon: ImageVector,
    title: String,
    note: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor)
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor
            )
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(R.string.image_editor_loading))
        }
    }
}

@Composable
private fun FailedState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(R.string.image_editor_failed))
        }
    }
}

/** Pemberitahuan bahwa foto lebih besar dari batas kerja editor. */
@Composable
private fun DownscaleWarning(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.image_editor_downscale_warning),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
