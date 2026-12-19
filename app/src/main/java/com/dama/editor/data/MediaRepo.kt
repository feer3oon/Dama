package com.dama.editor.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads local media metadata and frames. Nothing leaves the device. */
object MediaRepo {

    data class Meta(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotation: Int,
        val hasAudio: Boolean,
        val hasVideo: Boolean
    )

    private val thumbCache = LruCache<String, Bitmap>(80)

    fun meta(context: Context, uri: String): Meta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uri))
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            Meta(duration, w, h, rot, hasAudio, hasVideo)
        } catch (t: Throwable) {
            Meta(0L, 0, 0, 0, false, false)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun thumbnail(context: Context, uri: String, timeMs: Long, maxWidth: Int = 512): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = "$uri#$timeMs#$maxWidth"
            thumbCache.get(key)?.let { return@withContext it }
            val bitmap = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(uri))
                    val frame = if (android.os.Build.VERSION.SDK_INT >= 27) {
                        retriever.getScaledFrameAtTime(
                            timeMs * 1000,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            maxWidth,
                            maxWidth
                        )
                    } else {
                        retriever.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                    frame
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
            if (bitmap != null) thumbCache.put(key, bitmap)
            bitmap
        }

    /** Builds a strip of evenly spaced frames for the timeline. */
    suspend fun strip(context: Context, clip: Clip, count: Int): List<Bitmap> = withContext(Dispatchers.IO) {
        if (clip.sourceDurationMs <= 0L || count <= 0) return@withContext emptyList()
        val start = clip.trimStartMs
        val end = clip.effectiveEndMs
        val step = ((end - start) / count).coerceAtLeast(1L)
        (0 until count).mapNotNull { i ->
            thumbnail(context, clip.uri, start + step * i, 220)
        }
    }
}
