package com.dama.editor.editor

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dama.editor.data.Adjustments
import com.dama.editor.data.AudioTrack
import com.dama.editor.data.Clip
import com.dama.editor.data.ClipType
import com.dama.editor.data.ExportSettings
import com.dama.editor.data.MediaImporter
import com.dama.editor.data.MediaRepo
import com.dama.editor.data.Overlay
import com.dama.editor.data.OverlayType
import com.dama.editor.data.Project
import com.dama.editor.data.ProjectStore
import com.dama.editor.data.newId
import com.dama.editor.render.VideoExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class EditorTool { NONE, TRIM, SPEED, FILTER, ADJUST, TEXT, STICKER, AUDIO, TRANSFORM, EXPORT }

data class EditorUiState(
    val project: Project = Project(),
    val selectedClipId: String? = null,
    val selectedOverlayId: String? = null,
    val playheadMs: Long = 0L,
    val tool: EditorTool = EditorTool.NONE,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val busy: Boolean = false,
    val exporting: Boolean = false,
    val exportProgress: Float = 0f,
    val message: String? = null,
    val exportedUri: String? = null,
    val loaded: Boolean = false
) {
    val selectedClip: Clip? get() = project.clips.firstOrNull { it.id == selectedClipId }
}

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    private val store = ProjectStore(app)
    private val exporter = VideoExporter(app)

    private val undoStack = ArrayDeque<Project>()
    private val redoStack = ArrayDeque<Project>()

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private var openedId: String? = null
    private var exportJob: Job? = null

    fun open(projectId: String) {
        if (openedId == projectId) return
        openedId = projectId
        val project = store.load(projectId) ?: Project(id = projectId)
        undoStack.clear()
        redoStack.clear()
        _state.value = EditorUiState(
            project = project,
            selectedClipId = project.clips.firstOrNull()?.id,
            loaded = true
        )
    }

    // ---------- infrastructure ----------

    private fun commit(newProject: Project, recordUndo: Boolean = true) {
        val current = _state.value.project
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        val stamped = newProject.copy(updatedAt = System.currentTimeMillis())
        val selected = _state.value.selectedClipId?.takeIf { id -> stamped.clips.any { it.id == id } }
            ?: stamped.clips.firstOrNull()?.id
        _state.value = _state.value.copy(
            project = stamped,
            selectedClipId = selected,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
        store.save(stamped)
    }

    private fun updateClip(clipId: String?, transform: (Clip) -> Clip) {
        val id = clipId ?: return
        val project = _state.value.project
        val clips = project.clips.map { if (it.id == id) transform(it) else it }
        commit(project.copy(clips = clips))
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value.project)
        _state.value = _state.value.copy(
            project = previous,
            canUndo = undoStack.isNotEmpty(),
            canRedo = true
        )
        store.save(previous)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value.project)
        _state.value = _state.value.copy(
            project = next,
            canUndo = true,
            canRedo = redoStack.isNotEmpty()
        )
        store.save(next)
    }

    fun selectClip(id: String?) {
        _state.value = _state.value.copy(selectedClipId = id, selectedOverlayId = null)
    }

    fun selectOverlay(id: String?) {
        _state.value = _state.value.copy(selectedOverlayId = id)
    }

    fun setTool(tool: EditorTool) {
        _state.value = _state.value.copy(tool = if (_state.value.tool == tool) EditorTool.NONE else tool)
    }

    fun setPlayhead(ms: Long) {
        _state.value = _state.value.copy(playheadMs = ms.coerceIn(0L, _state.value.project.durationMs))
    }

    fun rename(name: String) {
        commit(_state.value.project.copy(name = name), recordUndo = false)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, exportedUri = null)
    }

    private fun notify(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    // ---------- media ----------

    fun addMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.value = _state.value.copy(busy = true)
        viewModelScope.launch {
            val clips = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val local = MediaImporter.import(getApplication(), uri)
                        val meta = MediaRepo.meta(getApplication(), local.toString())
                        val isImage = !meta.hasVideo
                        val duration = if (isImage) 3_000L else meta.durationMs
                        Clip(
                            uri = local.toString(),
                            type = if (isImage) ClipType.IMAGE else ClipType.VIDEO,
                            sourceDurationMs = duration,
                            trimStartMs = 0L,
                            trimEndMs = duration,
                            sourceWidth = meta.width,
                            sourceHeight = meta.height
                        )
                    }.getOrNull()
                }
            }
            _state.value = _state.value.copy(busy = false)
            if (clips.isEmpty()) {
                notify("لم يتم إضافة أي ملف")
                return@launch
            }
            val project = _state.value.project
            commit(project.copy(clips = project.clips + clips))
            _state.value = _state.value.copy(selectedClipId = clips.first().id)
        }
    }

    fun addAudio(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.value = _state.value.copy(busy = true)
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val local = MediaImporter.import(getApplication(), uri)
                        val meta = MediaRepo.meta(getApplication(), local.toString())
                        AudioTrack(
                            uri = local.toString(),
                            name = "موسيقى",
                            durationMs = meta.durationMs
                        )
                    }.getOrNull()
                }
            }
            _state.value = _state.value.copy(busy = false)
            if (tracks.isEmpty()) {
                notify("لم يتم إضافة مقطع صوتي")
                return@launch
            }
            val project = _state.value.project
            commit(project.copy(audioTracks = project.audioTracks + tracks))
        }
    }

    fun addRecordedVoice(filePath: String, durationMs: Long) {
        val track = AudioTrack(
            uri = Uri.fromFile(java.io.File(filePath)).toString(),
            name = "تعليق صوتي",
            volume = 1f,
            durationMs = durationMs
        )
        val project = _state.value.project
        commit(project.copy(audioTracks = project.audioTracks + track))
    }

    fun removeAudio(id: String) {
        val project = _state.value.project
        commit(project.copy(audioTracks = project.audioTracks.filterNot { it.id == id }))
    }

    fun setAudioVolume(id: String, volume: Float) {
        val project = _state.value.project
        commit(
            project.copy(audioTracks = project.audioTracks.map {
                if (it.id == id) it.copy(volume = volume) else it
            }),
            recordUndo = false
        )
    }

    fun setAudioLoop(id: String, loop: Boolean) {
        val project = _state.value.project
        commit(
            project.copy(audioTracks = project.audioTracks.map {
                if (it.id == id) it.copy(loop = loop) else it
            })
        )
    }

    // ---------- clip editing ----------

    fun trimStart(ms: Long) {
        val clip = _state.value.selectedClip ?: return
        val start = ms.coerceIn(0L, clip.effectiveEndMs - 200L)
        updateClip(clip.id) { it.copy(trimStartMs = start) }
    }

    fun trimEnd(ms: Long) {
        val clip = _state.value.selectedClip ?: return
        val end = ms.coerceIn(clip.trimStartMs + 200L, clip.sourceDurationMs)
        updateClip(clip.id) { it.copy(trimEndMs = end) }
    }

    fun setSpeed(speed: Float) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(speed = speed.coerceIn(0.25f, 4f)) }
    }

    fun splitAtPlayhead() {
        val project = _state.value.project
        val clipId = _state.value.selectedClipId ?: return
        val index = project.clips.indexOfFirst { it.id == clipId }
        if (index < 0) return
        val clip = project.clips[index]
        val startOnTimeline = project.clipStartMs(index)
        val offset = (_state.value.playheadMs - startOnTimeline)
        if (offset <= 150L || offset >= clip.timelineDurationMs - 150L) {
            notify("حرّك المؤشر داخل المقطع أولاً")
            return
        }
        val sourceSplit = clip.trimStartMs + (offset * clip.speed).toLong()
        val first = clip.copy(trimEndMs = sourceSplit)
        val second = clip.copy(id = newId(), trimStartMs = sourceSplit)
        val clips = project.clips.toMutableList()
        clips[index] = first
        clips.add(index + 1, second)
        commit(project.copy(clips = clips))
        _state.value = _state.value.copy(selectedClipId = second.id)
    }

    fun deleteClip(id: String) {
        val project = _state.value.project
        if (project.clips.size <= 1) {
            notify("لا يمكن حذف المقطع الأخير")
            return
        }
        commit(project.copy(clips = project.clips.filterNot { it.id == id }))
    }

    fun duplicateClip(id: String) {
        val project = _state.value.project
        val index = project.clips.indexOfFirst { it.id == id }
        if (index < 0) return
        val copy = project.clips[index].copy(id = newId())
        val clips = project.clips.toMutableList()
        clips.add(index + 1, copy)
        commit(project.copy(clips = clips))
        _state.value = _state.value.copy(selectedClipId = copy.id)
    }

    fun moveClip(id: String, delta: Int) {
        val project = _state.value.project
        val index = project.clips.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target < 0 || target >= project.clips.size) return
        val clips = project.clips.toMutableList()
        val moved = clips.removeAt(index)
        clips.add(target, moved)
        commit(project.copy(clips = clips))
    }

    fun setFilter(filterId: String) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(filterId = filterId) }
    }

    fun setAdjustments(adjustments: Adjustments) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(adjustments = adjustments) }
    }

    fun setClipVolume(volume: Float) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(volume = volume.coerceIn(0f, 1f)) }
    }

    fun toggleMute() {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(muted = !it.muted) }
    }

    fun toggleMuteOriginal() {
        val project = _state.value.project
        commit(project.copy(export = project.export.copy(muteOriginal = !project.export.muteOriginal)))
    }

    fun rotate(degrees: Int) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(rotationDegrees = ((it.rotationDegrees + degrees) % 360 + 360) % 360) }
    }

    fun flipHorizontal() {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(flipHorizontal = !it.flipHorizontal) }
    }

    fun flipVertical() {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(flipVertical = !it.flipVertical) }
    }

    fun setCrop(left: Float, right: Float, top: Float, bottom: Float) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) {
            it.copy(
                cropLeft = left.coerceIn(0f, 0.45f),
                cropRight = right.coerceIn(0f, 0.45f),
                cropTop = top.coerceIn(0f, 0.45f),
                cropBottom = bottom.coerceIn(0f, 0.45f)
            )
        }
    }

    fun resetTransform() {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) {
            it.copy(
                rotationDegrees = 0,
                flipHorizontal = false,
                flipVertical = false,
                cropLeft = 0f,
                cropRight = 0f,
                cropTop = 0f,
                cropBottom = 0f
            )
        }
    }

    fun resetAdjustments() {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { it.copy(filterId = "none", adjustments = Adjustments()) }
    }

    // ---------- overlays ----------

    fun addTextOverlay(text: String) {
        if (text.isBlank()) return
        val clip = _state.value.selectedClip ?: return
        val overlay = Overlay(type = OverlayType.TEXT, text = text, y = 0.5f)
        updateClip(clip.id) { it.copy(overlays = it.overlays + overlay) }
        _state.value = _state.value.copy(selectedOverlayId = overlay.id)
    }

    fun addSticker(emoji: String) {
        val clip = _state.value.selectedClip ?: return
        val overlay = Overlay(
            type = OverlayType.STICKER,
            text = emoji,
            fontSize = 120f,
            y = 0.3f
        )
        updateClip(clip.id) { it.copy(overlays = it.overlays + overlay) }
        _state.value = _state.value.copy(selectedOverlayId = overlay.id)
    }

    fun updateOverlay(overlayId: String, transform: (Overlay) -> Overlay) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { c ->
            c.copy(overlays = c.overlays.map { if (it.id == overlayId) transform(it) else it })
        }
    }

    fun deleteOverlay(overlayId: String) {
        val clip = _state.value.selectedClip ?: return
        updateClip(clip.id) { c -> c.copy(overlays = c.overlays.filterNot { it.id == overlayId }) }
        _state.value = _state.value.copy(selectedOverlayId = null)
    }

    // ---------- project / export ----------

    fun setAspect(aspect: String) {
        val project = _state.value.project
        val base = baseSize(aspect)
        commit(
            project.copy(
                aspect = aspect,
                export = project.export.copy(width = base.first, height = base.second)
            )
        )
    }

    fun setQuality(scale: Float) {
        val project = _state.value.project
        val base = baseSize(project.aspect)
        commit(
            project.copy(
                export = project.export.copy(
                    width = even(base.first * scale),
                    height = even(base.second * scale),
                    videoBitrate = (base.first * base.second * scale * scale * 4).toInt()
                )
            ),
            recordUndo = false
        )
    }

    fun setFps(fps: Int) {
        val project = _state.value.project
        commit(project.copy(export = project.export.copy(fps = fps)), recordUndo = false)
    }

    fun setBitrate(bitrate: Int) {
        val project = _state.value.project
        commit(project.copy(export = project.export.copy(videoBitrate = bitrate)), recordUndo = false)
    }

    fun updateExport(settings: ExportSettings) {
        val project = _state.value.project
        commit(project.copy(export = settings), recordUndo = false)
    }

    fun export() {
        val project = _state.value.project
        if (project.clips.isEmpty()) {
            notify("أضف مقطعاً واحداً على الأقل")
            return
        }
        if (_state.value.exporting) return
        _state.value = _state.value.copy(exporting = true, exportProgress = 0f, message = null)
        exportJob = viewModelScope.launch {
            runCatching { exporter.export(project) { progress ->
                _state.value = _state.value.copy(exportProgress = progress)
            } }
                .onSuccess { uri ->
                    _state.value = _state.value.copy(
                        exporting = false,
                        exportProgress = 1f,
                        exportedUri = uri.toString(),
                        message = "تم حفظ الفيديو في المعرض"
                    )
                }
                .onFailure { error ->
                    val cancelled = error is CancellationException
                    _state.value = _state.value.copy(
                        exporting = false,
                        exportProgress = 0f,
                        message = if (cancelled) "تم إلغاء التصدير"
                        else "فشل التصدير: ${error.message ?: error.javaClass.simpleName}"
                    )
                }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _state.value = _state.value.copy(exporting = false, exportProgress = 0f)
    }

    private fun baseSize(aspect: String): Pair<Int, Int> = when (aspect) {
        "16:9" -> 1920 to 1080
        "1:1" -> 1080 to 1080
        "4:5" -> 1080 to 1350
        "3:4" -> 1080 to 1440
        "21:9" -> 2520 to 1080
        else -> 1080 to 1920
    }

    private fun even(value: Float): Int {
        val v = value.roundToInt()
        return if (v % 2 == 0) v else v + 1
    }
}
