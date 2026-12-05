package com.rout.navi.screen.viewer.video.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rout.navi.R
import com.rout.navi.screen.viewer.video.model.SUBTITLE_EDGE_MAX
import com.rout.navi.screen.viewer.video.model.SUBTITLE_EDGE_MIN
import kotlin.math.roundToInt

/**
 * Jarak menu ke tepi bawah, dihitung dari tinggi bar kontrol supaya menu
 * berhenti sekitar 8dp di atas tombol pemicunya.
 */
internal val MenuBottomGap = 164.dp

internal val MenuShape = RoundedCornerShape(PlayerRadius.Large)

/** Sudut asal animasi menu, mengikuti tombol yang membukanya. */
internal val OriginBottomStart = TransformOrigin(0f, 1f)
internal val OriginBottomEnd = TransformOrigin(1f, 1f)

/**
 * Latar contoh permukaan video untuk pratinjau subtitle. Gradasi abu-abu
 * dipilih supaya teks terang maupun tepi gelap sama-sama terlihat.
 */
internal val LatarContohVideo = Brush.verticalGradient(
    listOf(Color(0xFF98A4B3), Color(0xFF4E565F))
)

/**
 * Pembungkus menu kecil: permukaan melayang dengan animasi masuk singkat dari
 * sudut tombol pemicu, jadi terasa tumbuh dari tempatnya, bukan muncul tiba-tiba.
 */
@Composable
internal fun AnimatedMenu(
    transformOrigin: TransformOrigin,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    val transition = remember {
        MutableTransitionState(false).apply { targetState = true }
    }

    AnimatedVisibility(
        visibleState = transition,
        enter = fadeIn(tween(120)) + scaleIn(
            initialScale = 0.94f,
            transformOrigin = transformOrigin,
            animationSpec = tween(120)
        ),
        exit = fadeOut(tween(90)),
        modifier = modifier
    ) {
        Surface(
            shape = MenuShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            )
        ) {
            content()
        }
    }
}

/** Lapisan transparan penangkap ketukan di luar menu. */
@Composable
internal fun MenuScrim(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
    )
}

@Composable
internal fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    )
}

@Composable
internal fun PanelSectionTitle(title: String) {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Kepala subbagian: panah kembali dan judulnya. Seluruh baris bisa ditekan
 * supaya balik ke daftar utama terasa mudah, tanpa menutup menunya.
 */
@Composable
internal fun PanelHeader(judul: String, onKembali: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onKembali)
            .padding(start = 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(R.string.back),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Text(
            modifier = Modifier.padding(start = 16.dp),
            text = judul,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Baris pembuka subbagian: ikon di kiri, nama pilihan, lalu nilai aktif di
 * kanan. Nilainya ditampilkan supaya pemakai tidak perlu membuka subbagian
 * hanya untuk tahu setelan yang sedang dipakai.
 */
@Composable
internal fun PanelRow(
    ikonRes: Int,
    label: String,
    nilai: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(ikonRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (nilai != null) {
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = nilai,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Satu baris pilihan. Pilihan aktif ditandai centang dan warna aksen, jadi
 * tidak perlu tombol radio seperti dialog lama.
 */
@Composable
internal fun TrackChoice(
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

/**
 * Satu setelan subtitle: namanya di atas, deretan pil pilihan di bawahnya.
 * Deretnya bisa digeser mendatar, jadi pilihan yang panjang tetap muat di panel
 * sempit tanpa teksnya terpotong.
 */
@Composable
internal fun <T> PillRow(
    label: String,
    pilihan: List<Pair<T, String>>,
    terpilih: T,
    onPilih: (T) -> Unit,
    warna: ((T) -> Color)? = null
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pilihan.forEach { (nilai, teks) ->
                Pill(
                    label = teks,
                    terpilih = nilai == terpilih,
                    warnaTitik = warna?.invoke(nilai),
                    onClick = { onPilih(nilai) }
                )
            }
        }
    }
}

/**
 * Satu pil pilihan. Bentuk pilnya ringkas, tetapi area sentuhnya tetap 48 dp
 * supaya nyaman dipakai jari.
 */
@Composable
private fun Pill(
    label: String,
    terpilih: Boolean,
    onClick: () -> Unit,
    warnaTitik: Color? = null
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .selectable(
                selected = terpilih,
                role = Role.RadioButton,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = if (terpilih) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            border = if (terpilih) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (warnaTitik != null) {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(warnaTitik)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    color = if (terpilih) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

/**
 * Pengatur ketebalan tepi huruf subtitle, dari tipis ke tebal. Nilainya
 * pecahan dari ukuran teks dan ditampilkan sebagai persen supaya mudah dibaca.
 */
@Composable
internal fun EdgeThicknessSlider(nilai: Float, onNilai: (Float) -> Unit) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.video_subtitle_edge_thickness),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.video_subtitle_edge_thickness_value,
                    (nilai * 100).roundToInt()
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = nilai,
            onValueChange = onNilai,
            valueRange = SUBTITLE_EDGE_MIN..SUBTITLE_EDGE_MAX,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        )
    }
}

/** Baris untuk mengembalikan seluruh tampilan subtitle ke setelan bawaan. */
@Composable
internal fun ResetStyleRow(onKlik: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onKlik)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_restart),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            modifier = Modifier.padding(start = 14.dp),
            text = stringResource(R.string.video_subtitle_reset),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
