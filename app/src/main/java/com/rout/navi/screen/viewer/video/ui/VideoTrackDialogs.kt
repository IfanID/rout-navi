package com.rout.navi.screen.viewer.video.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rout.navi.R
import com.rout.navi.screen.viewer.video.model.VideoScaleMode
import com.rout.navi.screen.viewer.video.model.VideoTrackInfo
import kotlin.math.abs

/** Bagian yang sedang tampil di dalam panel opsi lain. */
private enum class BagianLain { UTAMA, AUDIO, SKALA, KECEPATAN }

/**
 * Panel opsi lain, dibuka tombol tiga titik di ujung kanan bar kendali.
 *
 * Susunannya mengikuti pemutar acuan: baris ringkas berisi ikon, nama pilihan,
 * dan nilainya. Audio, skala gambar, dan kecepatan putar dibuka sebagai
 * subbagian di dalam menu yang sama supaya menu tetap pendek walau tracknya
 * banyak. Mute dan setelan pemutar tetap di sini sebagai baris tambahan.
 */
@Composable
fun OtherOptionsPanel(
    audioTracks: List<VideoTrackInfo>,
    selectedAudioId: Int,
    isMuted: Boolean,
    scaleMode: VideoScaleMode,
    speed: Float,
    onSelectAudio: (Int) -> Unit,
    onSelectScale: (VideoScaleMode) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        MenuScrim(onDismiss = onDismiss)

        AnimatedMenu(
            transformOrigin = OriginBottomEnd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 12.dp, bottom = MenuBottomGap)
                .widthIn(min = 240.dp, max = 300.dp)
        ) {
            IsiPanelLain(
                audioTracks = audioTracks,
                selectedAudioId = selectedAudioId,
                isMuted = isMuted,
                scaleMode = scaleMode,
                speed = speed,
                onSelectAudio = onSelectAudio,
                onSelectScale = onSelectScale,
                onSelectSpeed = onSelectSpeed,
                onToggleMute = onToggleMute,
                onOpenSettings = onOpenSettings
            )
        }
    }
}

@Composable
private fun IsiPanelLain(
    audioTracks: List<VideoTrackInfo>,
    selectedAudioId: Int,
    isMuted: Boolean,
    scaleMode: VideoScaleMode,
    speed: Float,
    onSelectAudio: (Int) -> Unit,
    onSelectScale: (VideoScaleMode) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val daftarKecepatan = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    var bagian by remember { mutableStateOf(BagianLain.UTAMA) }
    val audioAktif = if (selectedAudioId < 0) {
        stringResource(R.string.video_track_none)
    } else {
        audioTracks.firstOrNull { it.id == selectedAudioId }?.name
    }

    Column(
        modifier = Modifier
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp)
    ) {
        when (bagian) {
            BagianLain.UTAMA -> {
                PanelRow(
                    ikonRes = R.drawable.ic_player_audiotrack,
                    label = stringResource(R.string.video_audio_track),
                    nilai = audioAktif,
                    onClick = { bagian = BagianLain.AUDIO }
                )
                MenuDivider()
                PanelRow(
                    ikonRes = R.drawable.ic_player_ratio,
                    label = stringResource(R.string.video_scale),
                    nilai = stringResource(scaleMode.labelRes()),
                    onClick = { bagian = BagianLain.SKALA }
                )
                MenuDivider()
                PanelRow(
                    ikonRes = R.drawable.ic_auto_speed,
                    label = stringResource(R.string.video_speed),
                    nilai = stringResource(R.string.video_speed_value, formatSpeed(speed)),
                    onClick = { bagian = BagianLain.KECEPATAN }
                )
                MenuDivider()
                PanelRow(
                    ikonRes = R.drawable.ic_player_volume,
                    label = stringResource(if (isMuted) R.string.unmute else R.string.mute),
                    nilai = null,
                    onClick = onToggleMute
                )
                MenuDivider()
                PanelRow(
                    ikonRes = R.drawable.ic_display_settings,
                    label = stringResource(R.string.video_player_settings),
                    nilai = null,
                    onClick = onOpenSettings
                )
            }

            BagianLain.AUDIO -> {
                PanelHeader(
                    judul = stringResource(R.string.video_audio_track),
                    onKembali = { bagian = BagianLain.UTAMA }
                )
                TrackChoice(
                    label = stringResource(R.string.video_track_none),
                    selected = selectedAudioId < 0,
                    onClick = {
                        onSelectAudio(-1)
                        bagian = BagianLain.UTAMA
                    }
                )
                audioTracks.forEach { track ->
                    TrackChoice(
                        label = track.name,
                        selected = track.id == selectedAudioId,
                        onClick = {
                            onSelectAudio(track.id)
                            bagian = BagianLain.UTAMA
                        }
                    )
                }
            }

            BagianLain.SKALA -> {
                PanelHeader(
                    judul = stringResource(R.string.video_scale),
                    onKembali = { bagian = BagianLain.UTAMA }
                )
                VideoScaleMode.entries.forEach { skala ->
                    TrackChoice(
                        label = stringResource(skala.labelRes()),
                        selected = skala == scaleMode,
                        onClick = {
                            onSelectScale(skala)
                            bagian = BagianLain.UTAMA
                        }
                    )
                }
            }

            BagianLain.KECEPATAN -> {
                PanelHeader(
                    judul = stringResource(R.string.video_speed),
                    onKembali = { bagian = BagianLain.UTAMA }
                )
                daftarKecepatan.forEach { satu ->
                    TrackChoice(
                        label = stringResource(
                            R.string.video_speed_value,
                            formatSpeed(satu)
                        ),
                        selected = abs(speed - satu) < 0.01f,
                        onClick = {
                            onSelectSpeed(satu)
                            bagian = BagianLain.UTAMA
                        }
                    )
                }
            }
        }
    }
}
