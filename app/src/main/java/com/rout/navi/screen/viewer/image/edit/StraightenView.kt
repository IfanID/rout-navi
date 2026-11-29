package com.rout.navi.screen.viewer.image.edit

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rout.navi.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Layar luruskan. Sudut diatur dengan penggeser, dan hasilnya bisa dipangkas
 * otomatis agar tidak ada sudut kosong. Pratinjau memakai rotasi di layer
 * gambar supaya ringan; langkah yang sesungguhnya diterapkan saat [onApply].
 */
@Composable
fun StraightenView(
    bitmap: Bitmap,
    onApply: (ImageEditOp.Straighten) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var degrees by remember { mutableStateOf(0f) }
    var autoCrop by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val scale = if (autoCrop) autoCropScale(bitmap.width, bitmap.height, degrees) else 1f
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = degrees
                        scaleX = scale
                        scaleY = scale
                    }
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${degrees.roundToInt()}°",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = degrees,
                    onValueChange = { degrees = it },
                    valueRange = -45f..45f,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.straighten_auto_crop),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.weight(1f))
                Switch(checked = autoCrop, onCheckedChange = { autoCrop = it })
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
                    onClick = { onApply(ImageEditOp.Straighten(degrees, autoCrop)) },
                    enabled = degrees != 0f
                ) {
                    Text(stringResource(R.string.crop_apply))
                }
            }
        }
    }
}

/**
 * Skala gambar setelah diputar agar sudut kosong hilang. Rumusnya sama dengan
 * perhitungan di [ImageEditor] supaya pratinjau dan hasil akhir seragam.
 */
private fun autoCropScale(width: Int, height: Int, degrees: Float): Float {
    if (width <= 0 || height <= 0) return 1f
    val theta = Math.toRadians(degrees.toDouble())
    val cosT = abs(cos(theta)).toFloat()
    val sinT = abs(sin(theta)).toFloat()
    val w = width.toFloat()
    val h = height.toFloat()
    val scale = min(w / (w * cosT + h * sinT), h / (w * sinT + h * cosT))
    return scale.coerceIn(0f, 1f)
}
