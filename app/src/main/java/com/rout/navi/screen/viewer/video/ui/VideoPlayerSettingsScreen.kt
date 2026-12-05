package com.rout.navi.screen.viewer.video.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rout.navi.R
import com.rout.navi.screen.viewer.video.OrientationMode
import com.rout.navi.screen.viewer.video.VideoPlayerPreferences

/**
 * Setelan pemutar video. Nama, urutan, dan arti setiap baris mengikuti layar
 * kontrol video pada pemutar acuan; tampilannya memakai baris ringkas yang sama
 * supaya terasa satu pemutar.
 */
@Composable
fun VideoPlayerSettingsContent(
    prefs: VideoPlayerPreferences,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.video_player_settings),
                fontSize = 21.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        VideoPlayerSettingsBody(prefs = prefs)
    }
}

/**
 * Daftar setelan tanpa header. Dipakai dua tempat: layar Preferensi dan panel
 * di dalam pemutar. Susunannya mengikuti pemutar acuan: judul bagian, baris
 * saklar dengan keterangan singkat, baris penggeser, lalu baris pilihan.
 */
@Composable
fun VideoPlayerSettingsBody(
    prefs: VideoPlayerPreferences,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        SettingsGroupTitle(stringResource(R.string.video_gesture_section))

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_volume),
            description = stringResource(R.string.video_gesture_volume_summary),
            active = prefs.volumeGesture,
            onToggle = prefs::updateVolumeGesture
        )

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_brightness),
            description = stringResource(R.string.video_gesture_brightness_summary),
            active = prefs.brightnessGesture,
            onToggle = prefs::updateBrightnessGesture
        )

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_save_brightness),
            description = stringResource(R.string.video_gesture_save_brightness_summary),
            active = prefs.saveBrightness,
            onToggle = prefs::updateSaveBrightness
        )

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_swipe_seek),
            description = stringResource(R.string.video_gesture_swipe_seek_summary),
            active = prefs.swipeSeek,
            onToggle = prefs::updateSwipeSeek
        )

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_double_tap_seek),
            description = stringResource(R.string.video_gesture_double_tap_seek_summary),
            active = prefs.doubleTapSeek,
            onToggle = prefs::updateDoubleTapSeek
        )

        SettingsSliderRow(
            label = stringResource(R.string.video_double_tap_delay),
            valueText = stringResource(
                R.string.video_seconds_value,
                prefs.doubleTapJumpDelaySeconds
            ),
            value = prefs.doubleTapJumpDelaySeconds.toFloat(),
            range = 5f..30f,
            steps = 24,
            enabled = prefs.doubleTapSeek,
            onValueChange = { prefs.setDoubleTapJumpDelay(it.toInt()) }
        )

        SettingsSwitchRow(
            label = stringResource(R.string.video_gesture_double_tap_play),
            description = stringResource(R.string.video_gesture_double_tap_play_summary),
            active = prefs.doubleTapPlay,
            onToggle = prefs::updateDoubleTapPlay
        )

        SettingsGroupTitle(stringResource(R.string.video_fastplay_section))

        SettingsSwitchRow(
            label = stringResource(R.string.video_fastplay),
            description = stringResource(R.string.video_fastplay_summary),
            active = prefs.fastPlay,
            onToggle = prefs::updateFastPlay
        )

        SettingsSliderRow(
            label = stringResource(R.string.video_fastplay_speed),
            valueText = stringResource(
                R.string.video_speed_value,
                formatSpeed(prefs.fastPlaySpeed)
            ),
            value = prefs.fastPlaySpeed,
            range = VideoPlayerPreferences.FASTPLAY_SPEED_MIN..VideoPlayerPreferences.FASTPLAY_SPEED_MAX,
            // Langkah 0,25 seperti rentang kecepatan pada pemutar acuan.
            steps = 10,
            enabled = prefs.fastPlay,
            onValueChange = { prefs.updateFastPlaySpeed(it) }
        )

        SettingsGroupTitle(stringResource(R.string.video_playback_section))

        SettingsSwitchRow(
            label = stringResource(R.string.video_resume_playback),
            description = stringResource(R.string.video_resume_playback_summary),
            active = prefs.resumePlayback,
            onToggle = prefs::updateResumePlayback
        )

        SettingsGroupTitle(stringResource(R.string.video_orientation_section))

        // Setiap mode ditandai bila aktif; penanda memakai ikon yang sama
        // dengan tombol rotasi di pemutar supaya kedua tempat terasa satu fitur.
        listOf(
            OrientationMode.AUTO_VIDEO to stringResource(R.string.video_orientation_auto),
            OrientationMode.LANDSCAPE to stringResource(R.string.video_orientation_landscape),
            OrientationMode.PORTRAIT to stringResource(R.string.video_orientation_portrait)
        ).forEach { (mode, label) ->
            SettingsChoiceRow(
                label = label,
                selected = prefs.orientationMode == mode,
                onClick = { prefs.updateOrientationMode(mode) }
            )
        }
    }
}

/** Judul grup setelan, sama seperti judul bagian pada pemutar acuan. */
@Composable
private fun SettingsGroupTitle(title: String) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Baris saklar: nama pilihan, keterangan singkat, lalu saklarnya di kanan.
 * Seluruh baris bisa ditekan supaya area sentuhnya luas.
 */
@Composable
private fun SettingsSwitchRow(
    label: String,
    active: Boolean,
    onToggle: (Boolean) -> Unit,
    description: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onToggle(!active) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = active,
            onCheckedChange = onToggle,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

/**
 * Baris penggeser: nama pilihan dan nilainya di atas, lalu penggesernya. Bila
 * [enabled] mati, barisnya diredupkan dan tidak bisa digeser karena pilihan
 * induknya sedang dimatikan.
 */
@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .padding(top = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps.coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )
    }
}

/** Satu baris pilihan. Pilihan aktif ditandai centang dan warna aksen. */
@Composable
private fun SettingsChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(18.dp)
            )
        }
    }
}
