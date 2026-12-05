package com.rout.navi.screen.viewer.video

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rout.navi.screen.viewer.video.model.SUBTITLE_EDGE_MAX
import com.rout.navi.screen.viewer.video.model.SUBTITLE_EDGE_MIN
import com.rout.navi.screen.viewer.video.model.SubtitleBackground
import com.rout.navi.screen.viewer.video.model.SubtitleColor
import com.rout.navi.screen.viewer.video.model.SubtitleEdge
import com.rout.navi.screen.viewer.video.model.SubtitleEdgeColor
import com.rout.navi.screen.viewer.video.model.SubtitleFont
import com.rout.navi.screen.viewer.video.model.SubtitlePosition
import com.rout.navi.screen.viewer.video.model.SubtitleSize
import com.rout.navi.screen.viewer.video.model.SubtitleTextStyle
import com.rout.navi.screen.viewer.video.model.VideoSubtitleStyle

/**
 * Setelan tampilan subtitle yang bertahan antar pemutaran.
 *
 * Tiap pilihan disimpan sebagai nama enum. Nilai yang tidak dikenali, misalnya
 * setelah pilihan berganti nama, diabaikan lalu diganti nilai bawaan, jadi
 * setelan lama tidak pernah membuat pemutaran gagal.
 */
class VideoSubtitlePreferences private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var style by mutableStateOf(read())
        private set

    fun update(value: VideoSubtitleStyle) {
        val safe = value.copy(edgeThickness = value.edgeThickness.coerceIn(SUBTITLE_EDGE_MIN, SUBTITLE_EDGE_MAX))
        style = safe
        prefs.edit()
            .putString(KEY_SIZE, safe.size.name)
            .putString(KEY_FONT, safe.font.name)
            .putString(KEY_TEXT_STYLE, safe.textStyle.name)
            .putString(KEY_COLOR, safe.color.name)
            .putString(KEY_BACKGROUND, safe.background.name)
            .putString(KEY_EDGE, safe.edge.name)
            .putFloat(KEY_EDGE_THICKNESS, safe.edgeThickness)
            .putString(KEY_EDGE_COLOR, safe.edgeColor.name)
            .putString(KEY_POSITION, safe.position.name)
            .apply()
    }

    /** Mengembalikan seluruh pilihan ke nilai bawaan. */
    fun reset() = update(VideoSubtitleStyle())

    private fun read(): VideoSubtitleStyle = VideoSubtitleStyle(
        size = readEnum(prefs.getString(KEY_SIZE, null), SubtitleSize.entries, SubtitleSize.MEDIUM),
        font = readEnum(prefs.getString(KEY_FONT, null), SubtitleFont.entries, SubtitleFont.DEFAULT),
        textStyle = readEnum(
            prefs.getString(KEY_TEXT_STYLE, null),
            SubtitleTextStyle.entries,
            SubtitleTextStyle.NORMAL,
        ),
        color = readEnum(prefs.getString(KEY_COLOR, null), SubtitleColor.entries, SubtitleColor.WHITE),
        background = readEnum(
            prefs.getString(KEY_BACKGROUND, null),
            SubtitleBackground.entries,
            SubtitleBackground.TRANSPARENT,
        ),
        edge = readEnum(prefs.getString(KEY_EDGE, null), SubtitleEdge.entries, SubtitleEdge.OUTLINE),
        edgeThickness = prefs.getFloat(KEY_EDGE_THICKNESS, 0.14f)
            .coerceIn(SUBTITLE_EDGE_MIN, SUBTITLE_EDGE_MAX),
        edgeColor = readEnum(
            prefs.getString(KEY_EDGE_COLOR, null),
            SubtitleEdgeColor.entries,
            SubtitleEdgeColor.BLACK,
        ),
        position = readEnum(
            prefs.getString(KEY_POSITION, null),
            SubtitlePosition.entries,
            SubtitlePosition.LOW,
        ),
    )

    private fun <T : Enum<T>> readEnum(
        name: String?,
        values: List<T>,
        fallback: T,
    ): T = values.firstOrNull { it.name == name } ?: fallback

    companion object {
        private const val FILE_NAME = "video_subtitle_style"
        private const val KEY_SIZE = "subtitle_size"
        private const val KEY_FONT = "subtitle_font"
        private const val KEY_TEXT_STYLE = "subtitle_text_style"
        private const val KEY_COLOR = "subtitle_color"
        private const val KEY_BACKGROUND = "subtitle_background"
        private const val KEY_EDGE = "subtitle_edge"
        private const val KEY_EDGE_THICKNESS = "subtitle_edge_thickness"
        private const val KEY_EDGE_COLOR = "subtitle_edge_color"
        private const val KEY_POSITION = "subtitle_position"

        @Volatile
        private var instance: VideoSubtitlePreferences? = null

        fun get(context: Context): VideoSubtitlePreferences =
            instance ?: synchronized(this) {
                instance ?: VideoSubtitlePreferences(context).also { instance = it }
            }
    }
}
