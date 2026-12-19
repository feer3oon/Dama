package com.dama.editor.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

@Serializable
enum class ClipType { VIDEO, IMAGE }

@Serializable
enum class OverlayType { TEXT, STICKER }

/** A text or sticker layer drawn on top of a clip. Positions are normalized 0..1 of the frame. */
@Serializable
data class Overlay(
    val id: String = newId(),
    val type: OverlayType = OverlayType.TEXT,
    val text: String = "",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val fontSize: Float = 44f,
    val backgroundArgb: Int = 0x00000000,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val shadow: Boolean = true
)

@Serializable
data class Adjustments(
    val brightness: Float = 0f,   // -1..1
    val contrast: Float = 0f,     // -1..1
    val saturation: Float = 0f,   // -1..1
    val hue: Float = 0f,          // -180..180 degrees
    val temperature: Float = 0f   // -1 (cool) .. 1 (warm)
) {
    val isNeutral: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f && hue == 0f && temperature == 0f
}

@Serializable
data class Clip(
    val id: String = newId(),
    val uri: String = "",
    val type: ClipType = ClipType.VIDEO,
    val sourceDurationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,          // 0 == till the end of the source
    val speed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropLeft: Float = 0f,
    val cropRight: Float = 0f,
    val cropTop: Float = 0f,
    val cropBottom: Float = 0f,
    val filterId: String = "none",
    val adjustments: Adjustments = Adjustments(),
    val overlays: List<Overlay> = emptyList(),
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0
) {
    val effectiveEndMs: Long
        get() = if (trimEndMs <= 0L) sourceDurationMs else trimEndMs

    /** Duration of the source range kept by the trim. */
    val trimmedDurationMs: Long
        get() = (effectiveEndMs - trimStartMs).coerceAtLeast(0L)

    /** Duration this clip occupies on the timeline after the speed change. */
    val timelineDurationMs: Long
        get() = (trimmedDurationMs / speed.coerceAtLeast(0.05f)).toLong()

    val hasCrop: Boolean
        get() = cropLeft > 0f || cropRight > 0f || cropTop > 0f || cropBottom > 0f
}

@Serializable
data class AudioTrack(
    val id: String = newId(),
    val uri: String = "",
    val name: String = "موسيقى",
    val volume: Float = 0.8f,
    val trimStartMs: Long = 0L,
    val durationMs: Long = 0L,
    val loop: Boolean = true,
    val fadeInMs: Long = 500L,
    val fadeOutMs: Long = 800L
)

@Serializable
data class ExportSettings(
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Int = 30,
    val videoBitrate: Int = 8_000_000,
    val audioBitrate: Int = 160_000,
    val muteOriginal: Boolean = false
)

@Serializable
data class Project(
    val id: String = newId(),
    val name: String = "مشروع جديد",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val clips: List<Clip> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val export: ExportSettings = ExportSettings(),
    val aspect: String = "9:16"
) {
    val durationMs: Long get() = clips.sumOf { it.timelineDurationMs }

    fun aspectRatio(): Float = when (aspect) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "4:5" -> 4f / 5f
        "3:4" -> 3f / 4f
        "21:9" -> 21f / 9f
        else -> 9f / 16f
    }

    fun indexOfClip(clipId: String?): Int = clips.indexOfFirst { it.id == clipId }

    fun clipStartMs(index: Int): Long {
        var acc = 0L
        for (i in 0 until index.coerceIn(0, clips.size)) acc += clips[i].timelineDurationMs
        return acc
    }
}
