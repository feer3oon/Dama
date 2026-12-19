package com.dama.editor.render

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.dama.editor.data.Project
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Runs the whole export on the device with Media3 Transformer: decode -> effects -> encode.
 * Nothing is uploaded anywhere.
 */
class VideoExporter(private val context: Context) {

    suspend fun export(project: Project, onProgress: (Float) -> Unit): Uri = withContext(Dispatchers.Main) {
        val composition = CompositionFactory.build(context, project)
        val outputFile = File(context.cacheDir, "export_${System.currentTimeMillis()}.mp4")

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(project.export.videoBitrate)
                    .build()
            )
            .setRequestedAudioEncoderSettings(
                AudioEncoderSettings.Builder()
                    .setBitrate(project.export.audioBitrate)
                    .build()
            )
            .build()

        val result = suspendCancellableCoroutine<Result<Unit>> { cont ->
            val scope = CoroutineScope(Dispatchers.Main)
            val holder = ProgressHolder()
            var pollJob: Job? = null

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    pollJob?.cancel()
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    pollJob?.cancel()
                    if (cont.isActive) cont.resume(Result.failure(exportException))
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()

            pollJob = scope.launch {
                while (isActive) {
                    val progressState = transformer.getProgress(holder)
                    if (progressState == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress / 100f)
                    }
                    delay(200)
                }
            }

            cont.invokeOnCancellation {
                pollJob?.cancel()
                transformer.cancel()
            }

            try {
                transformer.start(composition, outputFile.absolutePath)
            } catch (t: Throwable) {
                pollJob?.cancel()
                if (cont.isActive) cont.resume(Result.failure(t))
            }
        }

        result.getOrThrow()
        onProgress(1f)
        withContext(Dispatchers.IO) {
            MediaSaver.saveVideo(
                context,
                outputFile,
                "VideoEditor_${System.currentTimeMillis()}.mp4"
            )
        }
    }
}
