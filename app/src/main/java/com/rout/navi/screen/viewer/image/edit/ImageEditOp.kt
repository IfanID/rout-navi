package com.rout.navi.screen.viewer.image.edit

/** Titik pada gambar dalam koordinat ternormalisasi 0..1. */
data class EditPoint(val x: Float, val y: Float)

/**
 * Satu primitif gambar yang menempel di atas foto. Semua ukuran disimpan
 * sebagai pecahan terhadap sisi gambar supaya tetap proporsional di resolusi
 * mana pun.
 */
sealed interface AnnotationItem {
    /** Goresan tangan bebas. */
    data class Ink(val points: List<EditPoint>, val color: Int, val width: Float) : AnnotationItem

    /** Garis dengan ujung panah. */
    data class Arrow(val start: EditPoint, val end: EditPoint, val color: Int, val width: Float) : AnnotationItem

    /** Garis tebal transparan untuk menandai area. */
    data class Highlight(val start: EditPoint, val end: EditPoint, val color: Int, val width: Float) : AnnotationItem

    /** Teks di posisi tertentu; [size] adalah pecahan tinggi gambar. */
    data class Text(val text: String, val position: EditPoint, val size: Float, val color: Int) : AnnotationItem
}

/** Satu goresan kuas, dipakai mosaik maupun blur; [width] pecahan sisi pendek gambar. */
data class BrushStroke(val points: List<EditPoint>, val width: Float)

/**
 * Satu langkah edit yang diterapkan berurutan pada bitmap kerja. Langkah
 * disimpan sebagai data kecil, bukan salinan bitmap, supaya riwayat undo/redo
 * hemat memori.
 */
sealed interface ImageEditOp {
    data object RotateRight : ImageEditOp
    data object RotateLeft : ImageEditOp
    data object FlipHorizontal : ImageEditOp
    data object FlipVertical : ImageEditOp

    /**
     * Rotasi halus untuk meluruskan. Bila [autoCrop] benar, sudut kosong
     * dipangkas otomatis; bila tidak, sudut kosong diisi hitam.
     */
    data class Straighten(val degrees: Float, val autoCrop: Boolean) : ImageEditOp

    /**
     * Pangkas dengan koordinat ternormalisasi (0..1) pada ruang bitmap saat
     * langkah ini dijalankan, jadi tetap benar walau ukuran bitmap sudah
     * berubah karena putar atau balik sebelumnya.
     */
    data class Crop(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) : ImageEditOp {
        val width: Float get() = right - left
        val height: Float get() = bottom - top

        /** Benar bila kotaknya praktis menutupi seluruh gambar. */
        val isFull: Boolean
            get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
    }

    /** Seluruh anotasi dari satu sesi gambar sebagai satu langkah. */
    data class Annotation(val items: List<AnnotationItem>) : ImageEditOp

    /** Seluruh goresan kuas mosaic dari satu sesi sebagai satu langkah. */
    data class Mosaic(val strokes: List<BrushStroke>) : ImageEditOp

    /** Seluruh goresan kuas blur dari satu sesi sebagai satu langkah. */
    data class Blur(val strokes: List<BrushStroke>) : ImageEditOp

    /**
     * Mengubah ukuran gambar menjadi [width] x [height] piksel. Dipakai paling
     * akhir setelah semua langkah lain, karena langkah sesudahnya bekerja pada
     * ruang ternormalisasi sehingga tetap benar di ukuran baru.
     */
    data class Resize(val width: Int, val height: Int) : ImageEditOp
}
