package com.rout.navi.screen.viewer.image.edit

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rout.navi.base.BaseActivity
import com.rout.navi.common.ui.SafeSurface
import com.rout.navi.theme.FileExplorerTheme
import java.io.File

/**
 * Layar editor foto. Dibuka dari penampil gambar dengan path berkas lokal,
 * jadi hasil edit bisa ditulis kembali ke berkas yang sama.
 */
class ImageEditActivity : BaseActivity() {

    companion object {
        private const val EXTRA_PATH = "extra_image_edit_path"

        /** Intent untuk membuka editor atas [file]. */
        fun intent(context: Context, file: File): Intent =
            Intent(context, ImageEditActivity::class.java)
                .putExtra(EXTRA_PATH, file.absolutePath)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkPermissions()
    }

    override fun onPermissionGranted() {
        val file = intent.getStringExtra(EXTRA_PATH)?.let { File(it) }
        if (file == null || !file.isFile) {
            finish()
            return
        }

        setContent {
            FileExplorerTheme {
                SafeSurface(enableStatusBarsPadding = false) {
                    ImageEditScreen(
                        file = file,
                        onClose = { finish() },
                        onSaved = {
                            setResult(Activity.RESULT_OK)
                            finish()
                        }
                    )
                }
            }
        }
    }
}
