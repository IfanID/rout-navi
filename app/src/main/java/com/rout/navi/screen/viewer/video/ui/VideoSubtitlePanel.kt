package com.rout.navi.screen.viewer.video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rout.navi.R
import com.rout.navi.screen.viewer.video.model.SubtitleBackground
import com.rout.navi.screen.viewer.video.model.SubtitleColor
import com.rout.navi.screen.viewer.video.model.SubtitleEdge
import com.rout.navi.screen.viewer.video.model.SubtitleEdgeColor
import com.rout.navi.screen.viewer.video.model.SubtitleFont
import com.rout.navi.screen.viewer.video.model.SubtitlePosition
import com.rout.navi.screen.viewer.video.model.SubtitleSize
import com.rout.navi.screen.viewer.video.model.SubtitleTextStyle
import com.rout.navi.screen.viewer.video.model.VideoSubtitleStyle
import com.rout.navi.screen.viewer.video.model.VideoTrackInfo

/**
 * Panel subtitle di tombol kiri bar kendali.
 *
 * Isinya dipisah menjadi dua bagian supaya tidak bercampur: "Bahasa subtitle"
 * untuk memilih berkas subtitle yang diputar, dan "Tampilan subtitle" untuk
 * mengatur gayanya. Pilihan audio tidak di sini, melainkan di menu opsi lain
 * yang dibuka tombol titik-tiga.
 *
 * [note] diisi keterangan singkat saat mesin pemutar menggambar subtitle
 * sendiri, karena perubahan gaya baru berlaku pada pemutaran berikutnya.
 */
@Composable
fun SubtitlePanel(
    subtitleTracks: List<VideoTrackInfo>,
    selectedSubtitleId: Int,
    style: VideoSubtitleStyle,
    note: String?,
    onSelectSubtitle: (Int) -> Unit,
    onStyleChange: (VideoSubtitleStyle) -> Unit,
    onResetStyle: () -> Unit,
    onAddSubtitle: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        MenuScrim(onDismiss = onDismiss)

        AnimatedMenu(
            transformOrigin = OriginBottomStart,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 12.dp, bottom = MenuBottomGap)
                .widthIn(min = 260.dp, max = 360.dp)
        ) {
            IsiPanelSubtitle(
                subtitleTracks = subtitleTracks,
                selectedSubtitleId = selectedSubtitleId,
                style = style,
                note = note,
                onSelectSubtitle = onSelectSubtitle,
                onStyleChange = onStyleChange,
                onResetStyle = onResetStyle,
                onAddSubtitle = onAddSubtitle
            )
        }
    }
}

/** Bagian yang sedang tampil di dalam panel subtitle. */
private enum class BagianSubtitle { UTAMA, BAHASA, TAMPILAN }

/**
 * Isi panel subtitle.
 *
 * Dipisah menjadi dua bagian supaya pemilihan bahasa subtitle tidak bercampur
 * dengan pengaturan tampilannya: daftar utama punya dua baris, "Bahasa
 * subtitle" membuka daftar berkas subtitle dan "Tampilan subtitle" membuka
 * setelan gaya. Pada bagian tampilan, pratinjaunya dipaku di atas supaya contoh
 * selalu terlihat sambil gaya diubah.
 */
@Composable
private fun IsiPanelSubtitle(
    subtitleTracks: List<VideoTrackInfo>,
    selectedSubtitleId: Int,
    style: VideoSubtitleStyle,
    note: String?,
    onSelectSubtitle: (Int) -> Unit,
    onStyleChange: (VideoSubtitleStyle) -> Unit,
    onResetStyle: () -> Unit,
    onAddSubtitle: () -> Unit
) {
    var bagian by remember { mutableStateOf(BagianSubtitle.UTAMA) }
    val bahasaAktif = if (selectedSubtitleId < 0) {
        stringResource(R.string.video_track_none)
    } else {
        subtitleTracks.firstOrNull { it.id == selectedSubtitleId }?.name
    }

    Column(
        modifier = Modifier
            .heightIn(max = if (bagian == BagianSubtitle.TAMPILAN) 470.dp else 360.dp)
            .padding(vertical = 4.dp)
    ) {
        when (bagian) {
            BagianSubtitle.UTAMA -> {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    PanelRow(
                        ikonRes = R.drawable.ic_languages,
                        label = stringResource(R.string.video_subtitle_language),
                        nilai = bahasaAktif,
                        onClick = { bagian = BagianSubtitle.BAHASA }
                    )
                    MenuDivider()
                    PanelRow(
                        ikonRes = R.drawable.ic_player_subtitles,
                        label = stringResource(R.string.video_subtitle_style),
                        nilai = stringResource(style.size.labelRes()),
                        onClick = { bagian = BagianSubtitle.TAMPILAN }
                    )
                }
            }

            BagianSubtitle.BAHASA -> {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    PanelHeader(
                        judul = stringResource(R.string.video_subtitle_language),
                        onKembali = { bagian = BagianSubtitle.UTAMA }
                    )
                    TrackChoice(
                        label = stringResource(R.string.video_track_none),
                        selected = selectedSubtitleId < 0,
                        onClick = {
                            onSelectSubtitle(-1)
                            bagian = BagianSubtitle.UTAMA
                        }
                    )
                    subtitleTracks.forEach { track ->
                        TrackChoice(
                            label = track.name,
                            selected = track.id == selectedSubtitleId,
                            onClick = {
                                onSelectSubtitle(track.id)
                                bagian = BagianSubtitle.UTAMA
                            }
                        )
                    }
                    MenuDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(onClick = onAddSubtitle)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_download_subtitles),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            modifier = Modifier.padding(start = 10.dp),
                            text = stringResource(R.string.video_add_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            BagianSubtitle.TAMPILAN -> {
                PanelHeader(
                    judul = stringResource(R.string.video_subtitle_style),
                    onKembali = { bagian = BagianSubtitle.UTAMA }
                )
                PratinjauSubtitle(style = style)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    IsiSetelanSubtitle(
                        style = style,
                        onStyleChange = onStyleChange,
                        onResetStyle = onResetStyle,
                        note = note
                    )
                }
            }
        }
    }
}

/**
 * Seluruh deretan setelan tampilan subtitle. Dipisah dari cabang panel supaya
 * bisa digeser sendiri di bawah pratinjau yang dipaku di atas.
 */
@Composable
private fun IsiSetelanSubtitle(
    style: VideoSubtitleStyle,
    onStyleChange: (VideoSubtitleStyle) -> Unit,
    onResetStyle: () -> Unit,
    note: String?
) {
    PanelSectionTitle(stringResource(R.string.video_subtitle_group_text))
    PillRow(
        label = stringResource(R.string.video_subtitle_size),
        pilihan = SubtitleSize.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.size,
        onPilih = { onStyleChange(style.copy(size = it)) }
    )
    PillRow(
        label = stringResource(R.string.video_subtitle_font),
        pilihan = SubtitleFont.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.font,
        onPilih = { onStyleChange(style.copy(font = it)) }
    )
    PillRow(
        label = stringResource(R.string.video_subtitle_text_style),
        pilihan = SubtitleTextStyle.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.textStyle,
        onPilih = { onStyleChange(style.copy(textStyle = it)) }
    )
    PanelSectionTitle(stringResource(R.string.video_subtitle_group_color))
    PillRow(
        label = stringResource(R.string.video_subtitle_color),
        pilihan = SubtitleColor.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.color,
        warna = { Color(it.argb) },
        onPilih = { onStyleChange(style.copy(color = it)) }
    )
    PillRow(
        label = stringResource(R.string.video_subtitle_background),
        pilihan = SubtitleBackground.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.background,
        onPilih = { onStyleChange(style.copy(background = it)) }
    )
    PanelSectionTitle(stringResource(R.string.video_subtitle_group_edge))
    PillRow(
        label = stringResource(R.string.video_subtitle_edge),
        pilihan = SubtitleEdge.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.edge,
        onPilih = { onStyleChange(style.copy(edge = it)) }
    )
    if (style.edge != SubtitleEdge.NONE) {
        EdgeThicknessSlider(
            nilai = style.edgeThickness,
            onNilai = { onStyleChange(style.copy(edgeThickness = it)) }
        )
    }
    PillRow(
        label = stringResource(R.string.video_subtitle_edge_color),
        pilihan = SubtitleEdgeColor.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.edgeColor,
        warna = { Color(it.argb) },
        onPilih = { onStyleChange(style.copy(edgeColor = it)) }
    )
    PillRow(
        label = stringResource(R.string.video_subtitle_position),
        pilihan = SubtitlePosition.entries.map { it to stringResource(it.labelRes()) },
        terpilih = style.position,
        onPilih = { onStyleChange(style.copy(position = it)) }
    )
    MenuDivider()
    ResetStyleRow(onKlik = onResetStyle)
    if (note != null) {
        Text(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 2.dp),
            text = note,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Pratinjau gaya subtitle di atas kotak gelap yang meniru permukaan video.
 *
 * Teksnya contoh, bukan subtitle asli, tetapi warna, ukuran, latar, tepi, dan
 * posisinya mengikuti pilihan pemakai, jadi perubahan langsung terlihat tanpa
 * menutup panel.
 */
@Composable
private fun PratinjauSubtitle(style: VideoSubtitleStyle) {
    val contoh = stringResource(R.string.video_subtitle_preview)
    val ukuranTeks = when (style.size) {
        SubtitleSize.SMALL -> 11.sp
        SubtitleSize.MEDIUM -> 14.sp
        SubtitleSize.LARGE -> 18.sp
        SubtitleSize.EXTRA_LARGE -> 22.sp
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .height(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LatarContohVideo),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(modifier = Modifier.padding(bottom = jarakBawahPratinjau(style.position))) {
            SubtitleStyledText(text = contoh, style = style, fontSize = ukuranTeks)
        }
    }
}

/** Jarak pratinjau dari tepi bawah, mengikuti pilihan posisi. */
private fun jarakBawahPratinjau(posisi: SubtitlePosition): Dp = when (posisi) {
    SubtitlePosition.LOW -> 8.dp
    SubtitlePosition.MEDIUM -> 24.dp
    SubtitlePosition.HIGH -> 40.dp
}

@Composable
private fun SubtitleSize.labelRes(): Int = when (this) {
    SubtitleSize.SMALL -> R.string.video_subtitle_size_small
    SubtitleSize.MEDIUM -> R.string.video_subtitle_size_medium
    SubtitleSize.LARGE -> R.string.video_subtitle_size_large
    SubtitleSize.EXTRA_LARGE -> R.string.video_subtitle_size_xlarge
}

@Composable
private fun SubtitleFont.labelRes(): Int = when (this) {
    SubtitleFont.DEFAULT -> R.string.video_subtitle_font_default
    SubtitleFont.SANS -> R.string.video_subtitle_font_sans
    SubtitleFont.SERIF -> R.string.video_subtitle_font_serif
    SubtitleFont.MONO -> R.string.video_subtitle_font_mono
}

@Composable
private fun SubtitleTextStyle.labelRes(): Int = when (this) {
    SubtitleTextStyle.NORMAL -> R.string.video_subtitle_text_normal
    SubtitleTextStyle.BOLD -> R.string.video_subtitle_text_bold
    SubtitleTextStyle.ITALIC -> R.string.video_subtitle_text_italic
    SubtitleTextStyle.BOLD_ITALIC -> R.string.video_subtitle_text_bold_italic
}

@Composable
private fun SubtitleColor.labelRes(): Int = when (this) {
    SubtitleColor.WHITE -> R.string.video_subtitle_color_white
    SubtitleColor.YELLOW -> R.string.video_subtitle_color_yellow
    SubtitleColor.GREEN -> R.string.video_subtitle_color_green
    SubtitleColor.BLUE -> R.string.video_subtitle_color_blue
    SubtitleColor.RED -> R.string.video_subtitle_color_red
}

@Composable
private fun SubtitleBackground.labelRes(): Int = when (this) {
    SubtitleBackground.TRANSPARENT -> R.string.video_subtitle_bg_transparent
    SubtitleBackground.LIGHT -> R.string.video_subtitle_bg_light
    SubtitleBackground.DARK -> R.string.video_subtitle_bg_dark
    SubtitleBackground.SOLID -> R.string.video_subtitle_bg_solid
}

@Composable
private fun SubtitleEdge.labelRes(): Int = when (this) {
    SubtitleEdge.NONE -> R.string.video_subtitle_edge_none
    SubtitleEdge.SHADOW -> R.string.video_subtitle_edge_shadow
    SubtitleEdge.OUTLINE -> R.string.video_subtitle_edge_outline
}

@Composable
private fun SubtitleEdgeColor.labelRes(): Int = when (this) {
    SubtitleEdgeColor.BLACK -> R.string.video_subtitle_edge_color_black
    SubtitleEdgeColor.WHITE -> R.string.video_subtitle_edge_color_white
}

@Composable
private fun SubtitlePosition.labelRes(): Int = when (this) {
    SubtitlePosition.LOW -> R.string.video_subtitle_position_low
    SubtitlePosition.MEDIUM -> R.string.video_subtitle_position_medium
    SubtitlePosition.HIGH -> R.string.video_subtitle_position_high
}
