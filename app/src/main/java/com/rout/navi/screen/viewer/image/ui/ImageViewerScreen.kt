package com.rout.navi.screen.viewer.image.ui

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.WidthFull
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.palette.graphics.Palette
import coil3.Image
import coil3.request.ImageRequest
import coil3.toBitmap
import com.rout.navi.App.Companion.globalClass
import com.rout.navi.App.Companion.logger
import com.rout.navi.R
import com.rout.navi.common.emptyString
import com.rout.navi.screen.main.tab.files.misc.FileMimeType
import com.rout.navi.screen.main.tab.files.holder.LocalFileHolder
import com.rout.navi.screen.main.tab.files.task.CopyTask
import com.rout.navi.screen.main.tab.files.task.CopyTaskParameters
import com.rout.navi.screen.main.tab.files.task.DeleteTask
import com.rout.navi.screen.main.tab.files.task.DeleteTaskParameters
import com.rout.navi.screen.main.tab.files.ui.dialog.CopiableText
import com.rout.navi.screen.viewer.ViewerActivity
import com.rout.navi.screen.viewer.ViewerInstance
import com.rout.navi.screen.viewer.image.ImageViewerInstance
import com.rout.navi.screen.viewer.image.edit.ImageEditActivity
import com.rout.navi.screen.viewer.image.misc.ImageInfo
import com.rout.navi.screen.viewer.image.misc.ImageInfo.Companion.extractImageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File

/** Otoritas FileProvider yang dipakai aplikasi, konsisten dengan LocalFileHolder. */
private const val FILE_PROVIDER_AUTHORITY = "com.rout.navi.provider"

/**
 * Satu foto dalam galeri. [file] terisi bila fotonya berkas lokal dari folder
 * yang dibuka file explorer; bila null, fotonya datang dari [uri] app lain.
 */
private data class PhotoItem(val file: File?, val uri: Uri) {
    /** Data untuk Coil: berkas lokal bila ada, uri-nya bila bukan. */
    val data: Any get() = file ?: uri

    val name: String
        get() = file?.name ?: uri.lastPathSegment ?: emptyString
}

private fun fileUri(file: File): Uri =
    FileProvider.getUriForFile(globalClass, FILE_PROVIDER_AUTHORITY, file)

/**
 * Daftar foto galeri. Untuk folder, urutannya terlama di depan sehingga
 * geser kiri menuju foto terbaru dan geser kanan menuju foto terlama.
 * Prioritas sumbernya:
 * daftar kategori ([ImageViewerInstance.photoPaths], urutannya persis
 * seperti tampilan kategori), lalu folder asal, dan bila keduanya tidak
 * ada (misal dibuka dari app lain) hanya foto yang dibuka.
 */
private suspend fun listPhotos(instance: ImageViewerInstance): List<PhotoItem> =
    withContext(Dispatchers.IO) {
        runCatching {
            instance.photoPaths.takeIf { it.isNotEmpty() }
                ?.mapNotNull { path ->
                    // Berkas yang sudah tidak ada dilewati supaya tidak
                    // menyisakan halaman galat di tengah galeri.
                    File(path).takeIf { it.isFile }
                        ?.let { PhotoItem(file = it, uri = fileUri(it)) }
                }
                ?.takeIf { it.isNotEmpty() }
                ?: instance.folderPath.takeIf { it.isNotEmpty() }
                    ?.let { folder ->
                        File(folder).listFiles { f ->
                            f.isFile &&
                                    f.extension.lowercase() in FileMimeType.imageFileType
                        }?.sortedBy { it.lastModified() }
                            ?.map { PhotoItem(file = it, uri = fileUri(it)) }
                            ?.takeIf { it.isNotEmpty() }
                    }
        }.getOrNull() ?: listOf(PhotoItem(file = null, uri = instance.uri))
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(instance: ViewerInstance) {
    val defaultColor = MaterialTheme.colorScheme.surface
    var dominantColor by remember { mutableStateOf(defaultColor) }
    var secondaryColor by remember { mutableStateOf(defaultColor) }
    val imageBackgroundColors = arrayListOf(
        Color.Transparent,
        Color.White,
        Color.Gray,
        Color.Black
    )
    var currentImageBackgroundColorIndex by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var showInfo by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var rotationAngle by remember { mutableFloatStateOf(0f) }
    var imageDimensions by remember { mutableStateOf("" to "") }
    var contentScale by remember { mutableStateOf(ContentScale.Fit) }
    val context = LocalContext.current

    val imageInstance = instance as? ImageViewerInstance
    var photos by remember { mutableStateOf<List<PhotoItem>?>(null) }
    var startIndex by remember { mutableIntStateOf(0) }

    // Dinaikkan setelah kembali dari editor supaya foto yang tampil dimuat
    // ulang; berkas yang ditimpa punya cap waktu baru sehingga cache Coil
    // menghasilkan kunci berbeda dan gambar dibaca kembali dari berkas.
    var refreshToken by remember { mutableIntStateOf(0) }

    // Mendaftar foto sefolder di thread IO, sekali saat layar dibuka.
    LaunchedEffect(instance.uri) {
        val items = listPhotos(imageInstance ?: ImageViewerInstance(instance.uri, instance.id))
        startIndex = items.indexOfFirst { it.name == imageInstance?.initialName }.coerceAtLeast(0)
        photos = items
        isLoading = false
    }

    val items = photos

    // key membuat state pager dibuat ulang saat daftar foto berubah, supaya
    // initialPage (foto yang diketuk) diterapkan pada daftar yang sudah siap.
    val pagerState = key(items, refreshToken) {
        rememberPagerState(initialPage = startIndex) { items?.size ?: 0 }
    }

    val current = items?.getOrNull(pagerState.currentPage)

    // Membuka editor foto untuk berkas lokal; hasil edit memaksa pemuatan ulang.
    val editLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Pager dibuat ulang, jadi jaga halaman tetap di foto yang sama.
            startIndex = pagerState.currentPage
            refreshToken += 1
        }
    }

    // Info berkas untuk sheet informasi. Nilai awalnya dibentuk dari data yang
    // sudah ada supaya sheet bisa dibuka seketika, lalu dilengkapi hasil
    // pembacaan berkas di thread IO. Tanpa nilai awal, sheet tidak muncul
    // selama pembacaan berjalan sehingga tombol informasi terasa tidak bereaksi.
    val imageInfo by produceState(
        initialValue = ImageInfo(
            name = current?.name.orEmpty(),
            size = emptyString,
            dimensions = imageDimensions
                .takeIf { it.first.isNotEmpty() }
                ?.let { "${it.first} × ${it.second}" }
                ?: globalClass.getString(R.string.unknown),
            format = emptyString,
            lastModified = emptyString,
            path = emptyString
        ),
        current,
        imageDimensions,
        refreshToken
    ) {
        val item = current
        if (item != null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    extractImageInfo(item.uri, imageDimensions.first, imageDimensions.second)
                }.onFailure { logger.logError(it) }.getOrNull() ?: value
            }
        }
    }

    // Menentukan cara hapus memakai pengaturan aplikasi: berkas yang belum
    // ada di keranjang sampah dipindahkan ke sana bila opsi aktif, sisanya
    // dihapus permanen. Dipakai bersama oleh dialog dan aksi hapus supaya
    // keterangan di dialog tidak berbeda dengan yang benar-benar terjadi.
    fun pindahKeKeranjangSampah(file: File): Boolean {
        val recycleBinPrefix = globalClass.recycleBinDir.file.absolutePath + File.separator
        return globalClass.preferencesManager.moveToRecycleBin &&
                !file.absolutePath.startsWith(recycleBinPrefix)
    }

    // Hapus foto yang sedang tampil. Hanya berlaku untuk berkas lokal; foto
    // dari aplikasi lain tidak punya berkas yang bisa dihapus.
    fun hapusFotoYangTampil() {
        val item = current ?: return
        val file = item.file ?: return

        val holder = LocalFileHolder(file)
        if (pindahKeKeranjangSampah(file)) {
            val newDir = File(globalClass.recycleBinDir.file, System.currentTimeMillis().toString())
            if (!newDir.mkdirs()) {
                globalClass.showMsg(globalClass.getString(R.string.unable_to_move_to_recycle_bin))
                return
            }
            globalClass.taskManager.addTaskAndRun(
                CopyTask(listOf(holder), deleteSourceFiles = true),
                CopyTaskParameters(LocalFileHolder(newDir))
            )
        } else {
            globalClass.taskManager.addTaskAndRun(
                DeleteTask(listOf(holder)),
                DeleteTaskParameters()
            )
        }

        // Buang dari daftar pager; tutup penampil bila tidak ada foto tersisa.
        val sisa = items.orEmpty().filterNot { it.file == file }
        if (sisa.isEmpty()) {
            (context as? ViewerActivity)?.finish()
        } else {
            // Pager dibuat ulang saat daftar berubah, jadi arahkan halaman
            // awal ke posisi foto berikutnya supaya tidak melompat ke awal.
            startIndex = pagerState.currentPage.coerceAtMost(sisa.lastIndex)
            photos = sisa
        }
    }

    // Pindah foto: bersihkan keadaan yang khusus untuk satu foto.
    LaunchedEffect(pagerState.currentPage, items) {
        rotationAngle = 0f
        contentScale = ContentScale.Fit
        isError = false
        imageDimensions = emptyString to emptyString
        showInfo = false
        showDeleteConfirm = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        dominantColor.copy(alpha = 0.8f),
                        secondaryColor.copy(alpha = 0.8f)
                    )
                )
            )
    ) {
        when {
            isLoading -> LoadingState()
            items.isNullOrEmpty() -> ErrorState(onClose = {
                (context as? ViewerActivity)?.finish()
            })

            else -> {
                // Gambar foto yang sedang tampil, untuk ekstraksi warna.
                var image by remember(items) { mutableStateOf<Image?>(null) }

                HorizontalPager(
                    state = pagerState,
                    // Tetangga dimuat duluan supaya geserannya tidak menunggu.
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = items[page]
                    PhotoPage(
                        item = item,
                        isCurrent = page == pagerState.currentPage,
                        rotationAngle = rotationAngle,
                        contentScale = contentScale,
                        backgroundColor = imageBackgroundColors[currentImageBackgroundColorIndex],
                        onToggleControls = { showControls = !showControls },
                        onLoaded = { loaded, dimensions ->
                            // Hanya foto yang sedang tampil yang mengatur keadaan layar.
                            if (page == pagerState.currentPage) {
                                image = loaded
                                imageDimensions = dimensions
                            }
                        },
                        onError = { if (page == pagerState.currentPage) isError = true }
                    )
                }

                // Warna latar diambil dari foto yang sedang tampil.
                LaunchedEffect(image, pagerState.currentPage) {
                    val bitmap = image ?: return@LaunchedEffect
                    runCatching {
                        val copy = bitmap.toBitmap()
                            .copy(Bitmap.Config.ARGB_8888, false)
                        val palette = Palette.from(copy).generate()
                        dominantColor = Color(palette.getDominantColor(defaultColor.toArgb()))
                        secondaryColor = Color(palette.getMutedColor(defaultColor.toArgb()))
                    }.onFailure { logger.logError(it) }
                }

                // Animated gradient overlay for top bar
                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                TopAppBarDefaults.MediumAppBarCollapsedHeight
                                        + WindowInsets.statusBars.asPaddingValues()
                                    .calculateTopPadding()
                                        + 8.dp
                            )
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        defaultColor.copy(alpha = 0.8f),
                                        defaultColor.copy(alpha = 0.4f)
                                    )
                                )
                            )
                    )
                }

                // Animated gradient overlay for controls
                AnimatedVisibility(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    visible = showControls,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                    exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                TopAppBarDefaults.MediumAppBarCollapsedHeight
                                        + WindowInsets.statusBars.asPaddingValues()
                                    .calculateTopPadding()
                            )
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        defaultColor.copy(alpha = 0.4f),
                                        defaultColor.copy(alpha = 0.8f)
                                    )
                                )
                            )
                    )
                }

                // Top bar
                AnimatedVisibility(
                    visible = showControls,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut()
                ) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = current?.name ?: stringResource(R.string.unknown),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (imageInfo.size.isNotEmpty()) {
                                            append("${imageInfo.size} • ${imageInfo.dimensions}")
                                        }
                                        if (items.size > 1) {
                                            if (isNotEmpty()) append(" • ")
                                            append(
                                                stringResource(
                                                    R.string.image_position,
                                                    pagerState.currentPage + 1,
                                                    items.size
                                                )
                                            )
                                        }
                                    },
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                (context as? ViewerActivity)?.finish()
                            }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { showInfo = true }) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                }

                // Bottom controls
                AnimatedVisibility(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    visible = showControls,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    BottomControls(
                        onDelete = { showDeleteConfirm = true },
                        deleteEnabled = current?.file != null,
                        onInvertBackgroundColors = {
                            currentImageBackgroundColorIndex =
                                (currentImageBackgroundColorIndex + 1) % imageBackgroundColors.size
                        },
                        onRotate = {
                            rotationAngle = (rotationAngle + 90f) % 360f
                        },
                        onEdit = {
                            val foto = current?.file ?: return@BottomControls
                            editLauncher.launch(ImageEditActivity.intent(context, foto))
                        },
                        editEnabled = current?.file != null,
                        onContentScale = {
                            contentScale = it
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                // Info bottom sheet
                if (showInfo) {
                    ImageInfoBottomSheet(
                        imageInfo = imageInfo,
                        onDismiss = { showInfo = false }
                    )
                }

                // Konfirmasi hapus foto yang sedang tampil. Tombol hapus
                // diwarnai error supaya tindakan berbahaya tegas; keterangan
                // mengikuti pengaturan keranjang sampah agar tidak menipu.
                if (showDeleteConfirm) {
                    val keKeranjangSampah = current?.file?.let { pindahKeKeranjangSampah(it) } == true
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text(stringResource(R.string.delete_photo_title)) },
                        text = {
                            Column {
                                Text(
                                    text = current?.name ?: stringResource(R.string.unknown),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (imageInfo.size.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = imageInfo.size,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(
                                        if (keKeranjangSampah) R.string.delete_photo_note_recycle_bin
                                        else R.string.delete_photo_note_permanent
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showDeleteConfirm = false
                                    hapusFotoYangTampil()
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) { Text(stringResource(R.string.delete)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteConfirm = false }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }
            }
        }

        // Kegagalan memuat foto yang sedang tampil menampilkan lapisan error
        // di atas pager, dengan tombol kembali menutup penampil.
        if (isError && !isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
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
                    Text(
                        text = stringResource(R.string.failed_to_load_image),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Satu halaman foto di pager. Warna dan kegagalan muat diurus di sini per
 * foto, sedangkan keadaan layar (rotasi, skala, info) hanya milik halaman
 * yang sedang tampil. Animasi pindah foto memakai slide bawaan pager.
 */
@Composable
private fun PhotoPage(
    item: PhotoItem,
    isCurrent: Boolean,
    rotationAngle: Float,
    contentScale: ContentScale,
    backgroundColor: Color,
    onToggleControls: () -> Unit,
    onLoaded: (Image, Pair<String, String>) -> Unit,
    onError: () -> Unit
) {
    var failed by remember(item.uri) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Animasi dasar: slide bawaan pager, hanya rotasi tombol.
                rotationZ = rotationAngle
            }
    ) {
        if (failed) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.BrokenImage,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.failed_to_load_image),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        } else {
            ZoomableAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.data)
                    .listener(
                        onSuccess = { _, state ->
                            val loaded = state.image
                            if (loaded != null) {
                                onLoaded(
                                    loaded,
                                    "${loaded.width}" to "${loaded.height}"
                                )
                            }
                        },
                        onError = { _, error ->
                            logger.logError(error.throwable)
                            failed = true
                            onError()
                        }
                    ).build(),
                contentDescription = null,
                contentScale = contentScale,
                onClick = {
                    // Ketukan hanya berlaku di foto yang sedang tampil.
                    if (isCurrent) onToggleControls()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundColor)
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 4.dp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.loading_image),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ErrorState(onClose: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.failed_to_load_image),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.check_file_exists_and_try_again),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.Close, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.close))
            }
        }
    }
}

@Composable
private fun BottomControls(
    onDelete: () -> Unit,
    deleteEnabled: Boolean,
    onInvertBackgroundColors: () -> Unit,
    onRotate: () -> Unit,
    onEdit: () -> Unit,
    editEnabled: Boolean,
    onContentScale: (contentScale: ContentScale) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentScales = arrayListOf<ContentScale>().apply {
        add(ContentScale.Fit)
        add(ContentScale.Crop)
        add(ContentScale.FillWidth)
        add(ContentScale.FillHeight)
        add(ContentScale.FillBounds)
        add(ContentScale.Inside)
    }
    var selectedContentScale by remember { mutableStateOf(contentScales[0]) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Hapus foto. Nonaktif untuk foto dari aplikasi lain yang tidak
        // punya berkas lokal.
        ActionButton(
            icon = Icons.Default.Delete,
            onClick = onDelete,
            contentDescription = stringResource(R.string.delete),
            enabled = deleteEnabled,
            backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )

        // Invert background colors
        ActionButton(
            icon = Icons.Default.InvertColors,
            onClick = onInvertBackgroundColors,
            backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )

        // Fit to screen
        ActionButton(
            icon = when (selectedContentScale) {
                ContentScale.Fit -> Icons.Default.FitScreen
                ContentScale.Crop -> Icons.Default.Crop
                ContentScale.FillWidth -> Icons.Default.WidthFull
                ContentScale.FillHeight -> Icons.Default.Height
                ContentScale.FillBounds -> Icons.Default.BorderOuter
                else -> Icons.Default.FilterCenterFocus
            },
            onClick = {
                val currentScaleIndex = contentScales.indexOf(selectedContentScale)
                selectedContentScale = contentScales[
                    if (currentScaleIndex == contentScales.lastIndex) 0
                    else currentScaleIndex + 1
                ]
                onContentScale(selectedContentScale)
            },
            backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )

        // Rotate
        ActionButton(
            icon = Icons.AutoMirrored.Filled.RotateRight,
            onClick = onRotate,
            backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )

        // Edit foto dengan editor bawaan. Nonaktif untuk foto dari aplikasi
        // lain yang tidak punya berkas lokal untuk ditulis kembali.
        ActionButton(
            icon = Icons.Default.Edit,
            onClick = onEdit,
            enabled = editEnabled,
            backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    backgroundColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
    enabled: Boolean = true
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(backgroundColor)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageInfoBottomSheet(
    imageInfo: ImageInfo,
    onDismiss: () -> Unit
) {
    val bottomSheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = bottomSheetState,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.size(width = 32.dp, height = 4.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = stringResource(R.string.image_details),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            InfoRow(stringResource(R.string.name), imageInfo.name, copiable = true)
            InfoRow(stringResource(R.string.size), imageInfo.size)
            InfoRow(stringResource(R.string.dimensions), imageInfo.dimensions)
            InfoRow(stringResource(R.string.format), imageInfo.format)
            InfoRow(stringResource(R.string.last_modified), imageInfo.lastModified)
            InfoRow(
                label = stringResource(R.string.path),
                value = imageInfo.path,
                copiable = true
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    copiable: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        if (copiable) {
            // Perilaku sama seperti properti berkas: long-press untuk menyalin
            CopiableText(
                text = value,
                maxLines = 3,
                modifier = Modifier.weight(2f)
            )
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(2f)
            )
        }
    }
}
