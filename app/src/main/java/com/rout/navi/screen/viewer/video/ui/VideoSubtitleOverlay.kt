package com.rout.navi.screen.viewer.video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rout.navi.screen.viewer.video.model.SubtitleEdge
import com.rout.navi.screen.viewer.video.model.SubtitleFont
import com.rout.navi.screen.viewer.video.model.SubtitleTextStyle
import com.rout.navi.screen.viewer.video.model.VideoSubtitleStyle

/**
 * Menggambar satu teks subtitle sesuai gaya pemakai.
 *
 * Dipakai bersama oleh pratinjau di panel setelan dan oleh subtitle yang tampil
 * di atas video, supaya warna, latar, tepi, dan huruf yang terlihat di panel
 * sama dengan yang tampil saat menonton. Ukurannya berbeda: pratinjau memakai
 * ukuran tetap sebesar panel, sedangkan di video ukurannya mengikuti tinggi
 * layar. Tepi garis digambar dengan menindih huruf bergaris di bawah huruf
 * isian, sehingga ketebalannya bisa diatur.
 */
@Composable
internal fun VideoSubtitleOverlay(
    text: String,
    style: VideoSubtitleStyle,
    heightPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Ukuran mengikuti tinggi permukaan gambar, tapi tidak ikut skala huruf
    // sistem supaya ukurannya tetap terhadap video.
    val fontSize = with(density) {
        (heightPx * style.size.fraction / density.density / density.fontScale).sp
    }
    SubtitleStyledText(
        text = text,
        style = style,
        fontSize = fontSize,
        modifier = modifier,
    )
}

/** Teks subtitle bergaya dengan ukuran eksplisit, dipakai pratinjau panel. */
@Composable
internal fun SubtitleStyledText(
    text: String,
    style: VideoSubtitleStyle,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val bold = style.textStyle == SubtitleTextStyle.BOLD ||
        style.textStyle == SubtitleTextStyle.BOLD_ITALIC
    val italic = style.textStyle == SubtitleTextStyle.ITALIC ||
        style.textStyle == SubtitleTextStyle.BOLD_ITALIC
    val edgeColor = Color(style.edgeColor.argb)
    val base = TextStyle(
        fontFamily = style.font.family(),
        fontSize = fontSize,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        color = Color(style.color.argb),
        textAlign = TextAlign.Center,
    )
    val edgeWidth = with(LocalDensity.current) { fontSize.toPx() * style.edgeThickness }

    Box(
        modifier = modifier
            .background(Color(style.background.argb))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        when (style.edge) {
            SubtitleEdge.OUTLINE -> Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    style = base.copy(
                        color = edgeColor,
                        drawStyle = Stroke(width = edgeWidth),
                    ),
                )
                Text(text = text, style = base)
            }

            SubtitleEdge.SHADOW -> Text(
                text = text,
                style = base.copy(
                    shadow = Shadow(edgeColor, Offset(edgeWidth, edgeWidth), edgeWidth * 2f),
                ),
            )

            SubtitleEdge.NONE -> Text(text = text, style = base)
        }
    }
}

/** Rupa huruf Compose dari pilihan pemakai. */
private fun SubtitleFont.family(): FontFamily = when (this) {
    SubtitleFont.DEFAULT -> FontFamily.Default
    SubtitleFont.SANS -> FontFamily.SansSerif
    SubtitleFont.SERIF -> FontFamily.Serif
    SubtitleFont.MONO -> FontFamily.Monospace
}
