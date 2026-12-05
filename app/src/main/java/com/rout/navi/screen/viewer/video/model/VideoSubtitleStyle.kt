package com.rout.navi.screen.viewer.video.model

/** Batas ketebalan tepi, sebagai pecahan dari ukuran teks. */
const val SUBTITLE_EDGE_MIN = 0.04f
const val SUBTITLE_EDGE_MAX = 0.30f

/** Ukuran teks subtitle, sebagai pecahan tinggi permukaan gambar. */
enum class SubtitleSize(val fraction: Float) {
    SMALL(0.040f),
    MEDIUM(0.053f),
    LARGE(0.072f),
    EXTRA_LARGE(0.092f),
}

/** Rupa huruf subtitle. [DEFAULT] memakai huruf bawaan sistem. */
enum class SubtitleFont {
    DEFAULT,
    SANS,
    SERIF,
    MONO,
}

/** Ketebalan dan kemiringan huruf subtitle. */
enum class SubtitleTextStyle {
    NORMAL,
    BOLD,
    ITALIC,
    BOLD_ITALIC,
}

/** Warna huruf subtitle, dalam ARGB. Semuanya terang supaya tegas di atas video. */
enum class SubtitleColor(val argb: Long) {
    WHITE(0xFFFFFFFF),
    YELLOW(0xFFFFEB3B),
    GREEN(0xFF69F0AE),
    BLUE(0xFF80D8FF),
    RED(0xFFFF8A80),
}

/** Latar kotak di belakang teks subtitle, bertingkat dari bening ke pekat. */
enum class SubtitleBackground(val argb: Long) {
    TRANSPARENT(0x00000000),
    LIGHT(0x59000000),
    DARK(0x99000000),
    SOLID(0xE6000000),
}

/** Warna garis atau bayangan tepi huruf subtitle. */
enum class SubtitleEdgeColor(val argb: Long) {
    BLACK(0xFF000000),
    WHITE(0xFFFFFFFF),
}

/** Cara tepi huruf subtitle dibedakan dari gambarnya. */
enum class SubtitleEdge {
    NONE,
    SHADOW,
    OUTLINE,
}

/** Posisi tegak subtitle di atas tepi bawah gambar. */
enum class SubtitlePosition {
    LOW,
    MEDIUM,
    HIGH,
}

/** Seluruh pilihan tampilan subtitle yang bisa diatur pemakai. */
data class VideoSubtitleStyle(
    val size: SubtitleSize = SubtitleSize.MEDIUM,
    val font: SubtitleFont = SubtitleFont.DEFAULT,
    val textStyle: SubtitleTextStyle = SubtitleTextStyle.NORMAL,
    val color: SubtitleColor = SubtitleColor.WHITE,
    val background: SubtitleBackground = SubtitleBackground.TRANSPARENT,
    val edge: SubtitleEdge = SubtitleEdge.OUTLINE,
    val edgeThickness: Float = 0.14f,
    val edgeColor: SubtitleEdgeColor = SubtitleEdgeColor.BLACK,
    val position: SubtitlePosition = SubtitlePosition.LOW,
)
