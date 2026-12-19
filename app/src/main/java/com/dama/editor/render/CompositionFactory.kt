package com.dama.editor.render

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.dama.editor.data.Clip
import com.dama.editor.data.ClipType
import com.dama.editor.data.Filters
import com.dama.editor.data.Project

/**
 * Turns the editable project model into a Media3 [Composition].
 * Every clip becomes one edited item: trim -> colour -> rotate/flip -> fit canvas -> overlays.
 */
object CompositionFactory {

    fun build(context: Context, project: Project): Composition {
        val export = project.export
        val items = project.clips
            .filter { it.uri.isNotEmpty() }
            .map { editedItem(context, project, it) }

        require(items.isNotEmpty()) { "لا توجد مقاطع للتصدير" }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences += EditedMediaItemSequence(items)

        project.audioTracks.forEach { track ->
            val clipEnd = if (track.durationMs > 0L) track.trimStartMs + track.durationMs else C.TIME_END_OF_SOURCE
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(track.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(track.trimStartMs)
                        .setEndPositionMs(clipEnd)
                        .build()
                )
                .build()
            val processors = listOf<AudioProcessor>(
                VolumeAudioProcessor(
                    volume = track.volume,
                    fadeInMs = track.fadeInMs,
                    fadeOutMs = track.fadeOutMs,
                    totalDurationUs = project.durationMs * 1000L
                )
            )
            val item = EditedMediaItem.Builder(mediaItem)
                .setRemoveVideo(true)
                .setEffects(Effects(processors, emptyList()))
                .build()
            sequences += EditedMediaItemSequence(listOf(item), track.loop)
        }

        return Composition.Builder(sequences).build()
    }

    fun editedItem(context: Context, project: Project, clip: Clip): EditedMediaItem {
        val export = project.export
        val endMs = if (clip.trimEndMs > 0L) clip.trimEndMs else C.TIME_END_OF_SOURCE

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(clip.uri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        // 1. crop (normalised, applied before scaling)
        if (clip.hasCrop) {
            videoEffects += Crop(clip.cropLeft, clip.cropRight, clip.cropBottom, clip.cropTop)
        }

        // 2. colour: preset merged with manual adjustments
        val merged = Filters.merge(Filters.byId(clip.filterId), clip.adjustments)
        if (!merged.isNeutral) {
            videoEffects += HslAdjustment.Builder()
                .adjustSaturation((merged.saturation * 100f).coerceIn(-100f, 100f))
                .adjustHue(merged.hue.coerceIn(-180f, 180f))
                .adjustLightness((merged.brightness * 45f).coerceIn(-100f, 100f))
                .build()
            if (merged.temperature != 0f) {
                videoEffects += RgbAdjustment.Builder()
                    .setRedScale(1f + merged.temperature * 0.18f)
                    .setGreenScale(1f + merged.temperature * 0.04f)
                    .setBlueScale(1f - merged.temperature * 0.18f)
                    .build()
            }
            if (merged.contrast != 0f) {
                videoEffects += Contrast(1f + merged.contrast * 0.85f)
            }
        }

        // 3. rotation / mirror
        val scaleX = if (clip.flipHorizontal) -1f else 1f
        val scaleY = if (clip.flipVertical) -1f else 1f
        if (clip.rotationDegrees != 0 || scaleX < 0f || scaleY < 0f) {
            videoEffects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(clip.rotationDegrees.toFloat())
                .setScale(scaleX, scaleY)
                .build()
        }

        // 4. speed
        if (clip.type == ClipType.VIDEO && clip.speed != 1f) {
            videoEffects += SpeedChangeEffect(clip.speed)
            audioProcessors += SonicAudioProcessor().apply { setSpeed(clip.speed) }
        }

        // 5. fit every clip into the export canvas
        videoEffects += Presentation.createForWidthAndHeight(
            export.width,
            export.height,
            Presentation.LAYOUT_SCALE_TO_FIT
        )

        // 6. baked text / sticker layers, drawn in canvas coordinates
        OverlayRenderer.render(clip, export.width, export.height)?.let { overlayBitmap ->
            videoEffects += OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)))
        }

        // 7. volume
        if (!clip.muted && clip.volume != 1f) {
            audioProcessors += VolumeAudioProcessor(clip.volume)
        }

        val builder = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(audioProcessors, videoEffects))

        if (clip.type == ClipType.IMAGE) {
            builder.setDurationUs(clip.timelineDurationMs.coerceAtLeast(500L) * 1000L)
            builder.setFrameRate(export.fps)
        }
        if (clip.muted || export.muteOriginal) {
            builder.setRemoveAudio(true)
        }
        return builder.build()
    }
}
