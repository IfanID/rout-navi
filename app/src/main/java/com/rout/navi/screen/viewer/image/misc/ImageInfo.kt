package com.rout.navi.screen.viewer.image.misc

import android.net.Uri
import com.anggrayudi.storage.extension.toDocumentFile
import com.rout.navi.App.Companion.globalClass
import com.rout.navi.R
import com.rout.navi.common.emptyString
import com.rout.navi.common.toDisplayPath
import com.rout.navi.common.toFormattedDate
import com.rout.navi.common.toFormattedSize

// Data class for image information
data class ImageInfo(
    val name: String,
    val size: String,
    val dimensions: String,
    val format: String,
    val lastModified: String,
    val path: String
) {
    companion object {
        /**
         * Membaca keterangan berkas gambar. Setiap pembacaan dibungkus
         * runCatching supaya satu bagian yang gagal (mis. URI tanpa izin)
         * tidak menggagalkan seluruh keterangan. Nilai yang tidak terbaca
         * dikosongkan atau diisi bawaan.
         */
        fun extractImageInfo(uri: Uri, width: String, height: String): ImageInfo {
            val file = runCatching { uri.toDocumentFile(globalClass) }.getOrNull()

            val length = runCatching { file?.length() }.getOrNull() ?: 0L
            val lastModified = runCatching { file?.lastModified() }.getOrNull() ?: 0L
            val mimeType = runCatching { globalClass.contentResolver.getType(uri) }.getOrNull()

            return ImageInfo(
                name = runCatching { file?.name }.getOrNull() ?: emptyString,
                size = length.toFormattedSize(),
                dimensions = if (width.isNotEmpty() && height.isNotEmpty()) "$width × $height" else globalClass.getString(
                    R.string.unknown
                ),
                format = mimeType
                    ?.substringAfter("image/", globalClass.getString(R.string.not_available))
                    ?.uppercase()
                    ?: globalClass.getString(R.string.not_available),
                lastModified = lastModified.toFormattedDate(),
                path = uri.toDisplayPath()
            )
        }
    }
}