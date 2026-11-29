package com.rout.navi.screen.viewer.image.edit

/** Alat anotasi yang bisa dipilih di layar gambar. */
enum class AnnotateTool { Pen, Arrow, Highlight, Text, Mosaic, Blur }

/**
 * Palet warna anotasi. Nilainya ARGB siap pakai supaya sama antara pratinjau
 * Compose dan hasil akhir di bitmap.
 */
val annotateColors = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFFE53935.toInt(),
    0xFFFFB300.toInt(),
    0xFF43A047.toInt(),
    0xFF1E88E5.toInt(),
    0xFF8E24AA.toInt()
)

/** Ketebalan awal goresan sebagai pecahan sisi pendek gambar. */
const val annotateDefaultWidth = 0.008f
