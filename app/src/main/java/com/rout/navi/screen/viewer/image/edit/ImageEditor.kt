package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaScannerConnection
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import com.rout.navi.App.Companion.globalClass
import com.rout.navi.App.Companion.logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Operasi bitmap untuk editor foto: membaca sumber, menerapkan langkah edit,
 * dan menyandikan hasilnya kembali ke berkas. Semuanya bebas dari state Compose
 * supaya bisa dipakai ulang dan diuji terpisah.
 */
object ImageEditor {

    /** Batas bawah sisi bitmap kerja, sama dengan perilaku sebelumnya. */
    private const val MIN_WORKING_DIM = 4096

    /** Batas atas sisi bitmap kerja; di atas ini risiko kehabisan memori naik. */
    private const val MAX_WORKING_DIM = 6144

    private const val JPEG_QUALITY = 95

    /** Format yang isinya boleh ditulis balik ke berkas asli tanpa mengubah jenisnya. */
    private val OVERWRITABLE = setOf("jpg", "jpeg", "png")

    /**
     * Sisi terpanjang bitmap kerja, dihitung dari memori yang tersedia untuk
     * aplikasi. Angka ini menjaga agar menyalin bitmap saat putar atau balik
     * tidak kehabisan memori, dan tetap dijepit ke [MIN_WORKING_DIM] sampai
     * [MAX_WORKING_DIM].
     */
    val maxWorkingDim: Int by lazy { computeMaxWorkingDim() }

    private fun computeMaxWorkingDim(): Int {
        // Tiga salinan bitmap disediakan (sumber, hasil, dan cadangan), dan satu
        // piksel ARGB_8888 memakai 4 byte.
        val pixelBudget = (Runtime.getRuntime().maxMemory() / 3.0) / 4.0
        val side = sqrt(pixelBudget).toInt()
        val clamped = side.coerceIn(MIN_WORKING_DIM, MAX_WORKING_DIM)
        return clamped / 256 * 256
    }

    /**
     * Membaca dimensi asli gambar tanpa mendekode isinya, dipakai untuk
     * memberi tahu pengguna bila resolusinya akan diturunkan.
     */
    fun readImageSize(uri: Uri): Pair<Int, Int>? = try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        globalClass.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
        if (options.outWidth > 0 && options.outHeight > 0) {
            options.outWidth to options.outHeight
        } else {
            null
        }
    } catch (t: Throwable) {
        logger.logError(t)
        null
    }

    /**
     * Membaca bitmap dari [uri] memakai ImageLoader aplikasi. Coil sudah
     * menerapkan orientasi EXIF dan mengenali JPEG XL, jadi hasilnya selalu
     * tegak apa pun format sumbernya. Ukuran dibatasi [maxWorkingDim] per sisi.
     */
    suspend fun decode(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val limit = maxWorkingDim
            val request = ImageRequest.Builder(globalClass)
                .data(uri)
                .size(limit, limit)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                // Bitmap hasil dekode dipegang dan didaur ulang oleh editor,
                // jadi jangan ditaruh di cache memori Coil agar tidak dipakai bersama.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            val image = (SingletonImageLoader.get(globalClass).execute(request) as? SuccessResult)
                ?.image?.toBitmap()
            // Bitmap perangkat keras tidak bisa digambar ulang oleh Matrix, jadi
            // disalin dulu ke bitmap biasa sebelum diedit.
            if (image != null && image.config == Bitmap.Config.HARDWARE) {
                image.copy(Bitmap.Config.ARGB_8888, false) ?: image
            } else {
                image
            }
        } catch (t: Throwable) {
            logger.logError(t)
            null
        }
    }

    /**
     * Menerapkan seluruh [ops] berurutan pada [source]. Bitmap sumber tidak
     * pernah didaur ulang karena masih dipakai saat undo menghitung ulang.
     */
    fun applyOps(source: Bitmap, ops: List<ImageEditOp>): Bitmap {
        var current = source
        for (op in ops) {
            val next = applyOne(current, op)
            if (next !== current) {
                if (current !== source) current.recycle()
                current = next
            }
        }
        return current
    }

    private fun applyOne(bitmap: Bitmap, op: ImageEditOp): Bitmap = when (op) {
        ImageEditOp.RotateRight -> transform(bitmap) { it.postRotate(90f) }
        ImageEditOp.RotateLeft -> transform(bitmap) { it.postRotate(-90f) }
        ImageEditOp.FlipHorizontal -> transform(bitmap) { it.postScale(-1f, 1f) }
        ImageEditOp.FlipVertical -> transform(bitmap) { it.postScale(1f, -1f) }
        is ImageEditOp.Straighten -> straighten(bitmap, op)
        is ImageEditOp.Crop -> crop(bitmap, op)
        is ImageEditOp.Annotation -> drawOps(bitmap) { canvas ->
            AnnotationRenderer.render(canvas, op.items, bitmap.width, bitmap.height)
        }
        is ImageEditOp.Mosaic -> drawOps(bitmap) { canvas ->
            val small = AnnotationRenderer.mosaicSource(bitmap, bitmap.width, bitmap.height)
            AnnotationRenderer.renderMosaic(canvas, op.strokes, small, bitmap.width, bitmap.height)
            small.recycle()
        }
        is ImageEditOp.Blur -> drawOps(bitmap) { canvas ->
            val small = AnnotationRenderer.blurSource(bitmap, bitmap.width, bitmap.height)
            AnnotationRenderer.renderBlur(canvas, op.strokes, small, bitmap.width, bitmap.height)
            small.recycle()
        }
        is ImageEditOp.Resize -> resize(bitmap, op)
    }

    /** Mengubah ukuran bitmap; mengembalikan bitmap yang sama bila ukurannya tidak berubah. */
    private fun resize(bitmap: Bitmap, op: ImageEditOp.Resize): Bitmap {
        val width = op.width.coerceAtLeast(1)
        val height = op.height.coerceAtLeast(1)
        if (width == bitmap.width && height == bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private inline fun transform(bitmap: Bitmap, setup: (Matrix) -> Unit): Bitmap {
        val matrix = Matrix().also(setup)
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** Menyalin bitmap ke bitmap yang bisa digambar, lalu menjalankan [block]. */
    private inline fun drawOps(bitmap: Bitmap, block: (Canvas) -> Unit): Bitmap {
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, true) ?: return bitmap
        block(Canvas(copy))
        return copy
    }

    private fun crop(bitmap: Bitmap, op: ImageEditOp.Crop): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val left = (op.left * w).roundToInt().coerceIn(0, w - 1)
        val top = (op.top * h).roundToInt().coerceIn(0, h - 1)
        val right = (op.right * w).roundToInt().coerceIn(left + 1, w)
        val bottom = (op.bottom * h).roundToInt().coerceIn(top + 1, h)
        return Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    }

    /**
     * Meluruskan gambar. Rotasi digambar langsung ke bitmap hasil, sehingga
     * jalur pangkas otomatis tidak perlu membuat kotak pembatas yang besar.
     */
    private fun straighten(bitmap: Bitmap, op: ImageEditOp.Straighten): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val theta = Math.toRadians(op.degrees.toDouble())
        val cosT = abs(cos(theta)).toFloat()
        val sinT = abs(sin(theta)).toFloat()

        val filter = Paint().apply { isFilterBitmap = true }

        if (!op.autoCrop) {
            // Sudut kosong diisi hitam, jadi hasilnya sebesar kotak pembatas.
            val boxWidth = (w * cosT + h * sinT).roundToInt().coerceAtLeast(1)
            val boxHeight = (w * sinT + h * cosT).roundToInt().coerceAtLeast(1)
            val output = Bitmap.createBitmap(boxWidth, boxHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(bitmap, rotateMatrix(w, h, op.degrees, boxWidth / 2f, boxHeight / 2f), filter)
            return output
        }

        // Pangkas otomatis: ambil kotak terbesar dengan rasio gambar asli yang
        // masih berada di dalam gambar yang sudah diputar.
        val fw = w.toFloat()
        val fh = h.toFloat()
        val scale = min(fw / (fw * cosT + fh * sinT), fh / (fw * sinT + fh * cosT)).coerceIn(0f, 1f)
        val cropWidth = (fw * scale).roundToInt().coerceIn(1, w)
        val cropHeight = (fh * scale).roundToInt().coerceIn(1, h)
        val output = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(bitmap, rotateMatrix(w, h, op.degrees, cropWidth / 2f, cropHeight / 2f), filter)
        return output
    }

    /** Matriks yang memutar gambar pada pusatnya lalu menaruh pusatnya di [centerX], [centerY]. */
    private fun rotateMatrix(width: Int, height: Int, degrees: Float, centerX: Float, centerY: Float): Matrix =
        Matrix().apply {
            postTranslate(-width / 2f, -height / 2f)
            postRotate(degrees)
            postTranslate(centerX, centerY)
        }

    /** Benar bila hasil edit boleh menimpa berkas asli tanpa mengganti jenis berkas. */
    fun isOverwritable(extension: String): Boolean = extension.lowercase() in OVERWRITABLE

    /** Menimpa [target] lewat berkas sementara supaya berkas asli aman bila gagal. */
    fun saveOverwrite(bitmap: Bitmap, target: File): Boolean {
        val parent = target.parentFile ?: return false
        val format = outputFormat(target.extension).first

        val tmp = File(parent, "${target.name}.tmp")
        if (tmp.exists()) tmp.delete()
        if (!encode(bitmap, tmp, format)) {
            tmp.delete()
            return false
        }

        val backup = File(parent, "${target.name}.bak")
        if (backup.exists()) backup.delete()

        val hadOriginal = target.exists()
        if (hadOriginal && !target.renameTo(backup)) {
            tmp.delete()
            return false
        }
        if (!tmp.renameTo(target)) {
            // Gagal menimpa: kembalikan berkas asli agar tidak hilang.
            if (hadOriginal) backup.renameTo(target)
            tmp.delete()
            return false
        }
        backup.delete()
        return true
    }

    /** Menyimpan hasil sebagai berkas baru di sebelah [target]; null bila gagal. */
    fun saveAsCopy(bitmap: Bitmap, target: File): File? {
        val (format, extension) = outputFormat(target.extension)
        val copy = uniqueCopyFile(target, extension)
        return if (encode(bitmap, copy, format)) copy else null
    }

    /**
     * Nama berkas salinan `<nama>_edit.<ext>`; format yang tidak bisa disandikan
     * ulang (mis. JPEG XL) memakai `.jpg`, dan bentrok nama diberi angka.
     */
    private fun uniqueCopyFile(target: File, extension: String): File {
        val dir = target.parentFile ?: return target
        val base = target.nameWithoutExtension
        var candidate = File(dir, "${base}_edit.$extension")
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_edit ($index).$extension")
            index++
        }
        return candidate
    }

    private fun outputFormat(extension: String): Pair<Bitmap.CompressFormat, String> =
        if (extension.equals("png", ignoreCase = true)) {
            Bitmap.CompressFormat.PNG to "png"
        } else {
            Bitmap.CompressFormat.JPEG to "jpg"
        }

    private fun encode(bitmap: Bitmap, file: File, format: Bitmap.CompressFormat): Boolean =
        try {
            file.outputStream().use { out -> bitmap.compress(format, JPEG_QUALITY, out) }
        } catch (t: Throwable) {
            logger.logError(t)
            false
        }

    /** Meminta MediaStore memindai berkas hasil supaya galeri lain ikut segar. */
    fun notifyMediaScanner(file: File) {
        try {
            MediaScannerConnection.scanFile(globalClass, arrayOf(file.absolutePath), null, null)
        } catch (t: Throwable) {
            logger.logError(t)
        }
    }
}
