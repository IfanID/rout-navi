package com.rout.navi.screen.viewer.image.edit

import androidx.compose.runtime.mutableStateListOf

/**
 * Riwayat edit: daftar langkah yang sudah diterapkan dan daftar langkah yang
 * bisa di-redo. Perubahan bisa diamati Compose karena memakai SnapshotStateList.
 */
class ImageEditSession {
    private val applied = mutableStateListOf<ImageEditOp>()
    private val undone = mutableStateListOf<ImageEditOp>()

    val ops: List<ImageEditOp> get() = applied
    val canUndo: Boolean get() = applied.isNotEmpty()
    val canRedo: Boolean get() = undone.isNotEmpty()
    val hasChanges: Boolean get() = applied.isNotEmpty()

    /** Menambah langkah baru; langkah yang sempat di-undo dibuang. */
    fun add(op: ImageEditOp) {
        applied.add(op)
        undone.clear()
    }

    fun undo() {
        if (applied.isNotEmpty()) undone.add(applied.removeAt(applied.lastIndex))
    }

    fun redo() {
        if (undone.isNotEmpty()) applied.add(undone.removeAt(undone.lastIndex))
    }

    /** Menghapus seluruh langkah, mengembalikan gambar ke kondisi asli. */
    fun clearAll() {
        applied.clear()
        undone.clear()
    }
}
