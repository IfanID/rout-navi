package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Menggambar anotasi dan mosaic pada sebuah Canvas. Dipakai bersama oleh
 * penyimpanan hasil (Canvas bitmap) dan pratinjau di layar (Canvas Compose),
 * supaya hasil akhir sama persis dengan yang terlihat saat menggambar.
 */
object AnnotationRenderer {

    /** Ketebalan goresan untuk [fraction] terhadap sisi pendek gambar. */
    fun strokeWidth(fraction: Float, width: Int, height: Int): Float =
        fraction * min(width, height)

    /** Menggambar seluruh anotasi berurutan pada canvas berukuran width x height. */
    fun render(canvas: Canvas, items: List<AnnotationItem>, width: Int, height: Int) {
        items.forEach { item ->
            when (item) {
                is AnnotationItem.Ink ->
                    drawInk(canvas, item, width, height)

                is AnnotationItem.Highlight ->
                    drawLine(canvas, item.start, item.end, item.color, strokeWidth(item.width, width, height), width, height)

                is AnnotationItem.Arrow ->
                    drawArrow(canvas, item, width, height)

                is AnnotationItem.Text ->
                    drawText(canvas, item, width, height)
            }
        }
    }

    /** Sisi blok mosaic sebagai pecahan sisi pendek gambar. */
    private const val MOSAIC_BLOCK_FRACTION = 0.02f

    /** Sisi blok sumber blur; lebih besar agar hasilnya halus, bukan berkotak. */
    private const val BLUR_BLOCK_FRACTION = 0.06f

    /** Membuat sumber mosaic yang diperkecil untuk satu gambar. */
    fun mosaicSource(base: Bitmap, width: Int, height: Int): Bitmap =
        brushSource(base, width, height, MOSAIC_BLOCK_FRACTION)

    /** Membuat sumber blur yang diperkecil untuk satu gambar. */
    fun blurSource(base: Bitmap, width: Int, height: Int): Bitmap =
        brushSource(base, width, height, BLUR_BLOCK_FRACTION)

    /**
     * Membuat salinan gambar yang diperkecil sebagai sumber kuas efektif.
     * Dipisah supaya pratinjau di layar menghitungnya sekali saja, bukan tiap
     * frame.
     */
    private fun brushSource(base: Bitmap, width: Int, height: Int, blockFraction: Float): Bitmap {
        val block = (min(width, height) * blockFraction).coerceAtLeast(4f)
        val smallWidth = max(1, (width / block).toInt())
        val smallHeight = max(1, (height / block).toInt())
        return Bitmap.createScaledBitmap(base, smallWidth, smallHeight, true)
    }

    /**
     * Menggambar mosaic dari [strokes] dengan warna diambil dari [small].
     * [small] adalah hasil [mosaicSource] dengan ukuran lebih kecil, lalu
     * diperbesar tanpa penghalusan agar kotak pikselnya terlihat.
     */
    fun renderMosaic(canvas: Canvas, strokes: List<BrushStroke>, small: Bitmap, width: Int, height: Int) {
        renderBrush(canvas, strokes, small, width, height, smooth = false)
    }

    /**
     * Menggambar blur dari [strokes]. Berbeda dari mosaic, [small] di sini
     * diperbesar dengan penghalusan sehingga hasilnya lembut.
     */
    fun renderBlur(canvas: Canvas, strokes: List<BrushStroke>, small: Bitmap, width: Int, height: Int) {
        renderBrush(canvas, strokes, small, width, height, smooth = true)
    }

    private fun renderBrush(
        canvas: Canvas,
        strokes: List<BrushStroke>,
        small: Bitmap,
        width: Int,
        height: Int,
        smooth: Boolean
    ) {
        if (strokes.isEmpty() || width <= 0 || height <= 0) return
        if (small.width <= 0 || small.height <= 0) return

        val shader = BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(
                Matrix().apply { setScale(width / small.width.toFloat(), height / small.height.toFloat()) }
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isFilterBitmap = smooth
        }

        strokes.forEach { stroke ->
            paint.strokeWidth = strokeWidth(stroke.width, width, height)
            canvas.drawPath(pathOf(stroke.points, width, height), paint)
        }
    }

    private fun drawInk(canvas: Canvas, item: AnnotationItem.Ink, width: Int, height: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeWidth(item.width, width, height)
        }
        if (item.points.size == 1) {
            val point = item.points.first()
            canvas.drawCircle(point.x * width, point.y * height, paint.strokeWidth / 2f, paint)
        } else {
            canvas.drawPath(pathOf(item.points, width, height), paint)
        }
    }

    private fun drawLine(
        canvas: Canvas,
        start: EditPoint,
        end: EditPoint,
        color: Int,
        strokeWidth: Float,
        width: Int,
        height: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            this.strokeWidth = strokeWidth
        }
        canvas.drawLine(start.x * width, start.y * height, end.x * width, end.y * height, paint)
    }

    private fun drawArrow(canvas: Canvas, item: AnnotationItem.Arrow, width: Int, height: Int) {
        val stroke = strokeWidth(item.width, width, height)
        val sx = item.start.x * width
        val sy = item.start.y * height
        val ex = item.end.x * width
        val ey = item.end.y * height

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = stroke
        }
        canvas.drawLine(sx, sy, ex, ey, paint)

        // Ujung panah: dua garis pendek dari titik akhir ke arah belakang.
        val head = max(stroke * 3f, min(width, height) * 0.02f)
        val angle = atan2(ey - sy, ex - sx)
        val spread = (35f * Math.PI / 180f).toFloat()
        canvas.drawLine(ex, ey, ex - head * cos(angle - spread), ey - head * sin(angle - spread), paint)
        canvas.drawLine(ex, ey, ex - head * cos(angle + spread), ey - head * sin(angle + spread), paint)
    }

    private fun drawText(canvas: Canvas, item: AnnotationItem.Text, width: Int, height: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.color
            textSize = item.size * height
        }
        val textWidth = paint.measureText(item.text)
        val metrics = paint.fontMetrics
        val centerX = item.position.x * width - textWidth / 2f
        val centerY = item.position.y * height - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(item.text, centerX, centerY, paint)
    }

    /**
     * Kotak yang ditempati sebuah teks di dalam bidang width x height, dipakai
     * untuk menguji sentuhan saat teks dipindah.
     */
    fun textBounds(item: AnnotationItem.Text, width: Int, height: Int): android.graphics.RectF {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = item.size * height }
        val textWidth = paint.measureText(item.text)
        val metrics = paint.fontMetrics
        val left = item.position.x * width - textWidth / 2f
        val centerY = item.position.y * height - (metrics.ascent + metrics.descent) / 2f
        val top = centerY + metrics.ascent
        val bottom = centerY + metrics.descent
        return android.graphics.RectF(left, top, left + textWidth, bottom)
    }

    private fun pathOf(points: List<EditPoint>, width: Int, height: Int): Path {
        val path = Path()
        points.forEachIndexed { index, point ->
            val x = point.x * width
            val y = point.y * height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        return path
    }
}
