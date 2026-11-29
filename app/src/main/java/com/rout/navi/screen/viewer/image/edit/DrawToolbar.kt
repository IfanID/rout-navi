package com.rout.navi.screen.viewer.image.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rout.navi.R

/**
 * Bilah alat anotasi: pilih alat, warna, ukuran, lalu batal atau selesai.
 * Terpisah dari kanvas supaya state gambar tetap ringkas.
 */
@Composable
fun DrawToolbar(
    tool: AnnotateTool,
    onToolChange: (AnnotateTool) -> Unit,
    color: Int,
    onColorChange: (Int) -> Unit,
    sizeFraction: Float,
    sizeRange: ClosedFloatingPointRange<Float>,
    onSizeChange: (Float) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onAddText: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                toolOptions.forEach { (labelRes, icon, value) ->
                    FilterChip(
                        selected = tool == value,
                        onClick = { onToolChange(value) },
                        label = { Text(stringResource(labelRes)) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tool != AnnotateTool.Mosaic && tool != AnnotateTool.Blur) {
                        annotateColors.forEach { value ->
                            ColorSwatch(
                                color = value,
                                selected = color == value,
                                onClick = { onColorChange(value) }
                            )
                        }
                    }
                }
                if (tool == AnnotateTool.Text) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = onAddText) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.annotate_add_text))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.annotate_width),
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = sizeFraction,
                    onValueChange = onSizeChange,
                    valueRange = sizeRange,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.annotate_undo)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onDone) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.annotate_done))
                }
            }
        }
    }
}

private val toolOptions = listOf(
    Triple(R.string.annotate_pen, Icons.Default.Brush, AnnotateTool.Pen),
    Triple(R.string.annotate_arrow, Icons.Default.NorthEast, AnnotateTool.Arrow),
    Triple(R.string.annotate_highlight, Icons.Default.Highlight, AnnotateTool.Highlight),
    Triple(R.string.annotate_text, Icons.Default.TextFields, AnnotateTool.Text),
    Triple(R.string.annotate_mosaic, Icons.Default.BlurOn, AnnotateTool.Mosaic),
    Triple(R.string.annotate_blur, Icons.Default.BlurCircular, AnnotateTool.Blur)
)

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    val value = Color(color)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(value)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}
