package com.dama.editor.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.dama.editor.data.Clip
import com.dama.editor.data.ClipType
import com.dama.editor.data.Filters
import com.dama.editor.data.Project
import com.dama.editor.data.ProjectStore
import com.dama.editor.editor.EditorTool
import com.dama.editor.editor.EditorViewModel
import com.dama.editor.editor.TimelineMath
import com.dama.editor.ui.panels.AdjustPanel
import com.dama.editor.ui.panels.AudioPanel
import com.dama.editor.ui.panels.ExportDialog
import com.dama.editor.ui.panels.FilterPanel
import com.dama.editor.ui.panels.SpeedPanel
import com.dama.editor.ui.panels.StickerPanel
import com.dama.editor.ui.panels.TextPanel
import com.dama.editor.ui.panels.TransformPanel
import com.dama.editor.ui.panels.TrimPanel
import com.dama.editor.ui.theme.Accent
import com.dama.editor.ui.theme.Surface0
import com.dama.editor.ui.theme.Surface1
import com.dama.editor.ui.theme.Surface2
import com.dama.editor.ui.theme.TextDim
import com.dama.editor.ui.theme.TextMain
import com.dama.editor.util.formatTime
import com.dama.editor.util.formatTimeFine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditorScreen(
    projectId: String,
    store: ProjectStore,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: EditorViewModel = viewModel()
    LaunchedEffect(projectId) { vm.open(projectId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val project = state.project
    val selectedClip = state.selectedClip
    val snackbar = remember { SnackbarHostState() }

    var isPlaying by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }

    // Load the selected clip into the preview player.
    val latestState by rememberUpdatedState(state)
    LaunchedEffect(selectedClip?.id, selectedClip?.trimStartMs, selectedClip?.trimEndMs) {
        val clip = latestState.selectedClip ?: return@LaunchedEffect
        if (clip.type == ClipType.IMAGE) {
            player.pause()
            isPlaying = false
            return@LaunchedEffect
        }
        val item = MediaItem.Builder()
            .setUri(clip.uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(if (clip.trimEndMs > 0L) clip.trimEndMs else C.TIME_END_OF_SOURCE)
                    .build()
            )
            .build()
        player.setMediaItem(item)
        player.setPlaybackSpeed(clip.speed)
        player.volume = if (clip.muted) 0f else clip.volume
        player.prepare()
        val index = latestState.project.indexOfClip(clip.id)
        val offset = (latestState.playheadMs - latestState.project.clipStartMs(index))
            .coerceIn(0L, clip.timelineDurationMs)
        player.seekTo(offset)
        player.playWhenReady = false
        isPlaying = false
    }

    LaunchedEffect(isPlaying, selectedClip?.id) {
        val clip = latestState.selectedClip
        if (isPlaying && clip != null && clip.type == ClipType.VIDEO) {
            player.play()
            while (isPlaying) {
                val position = player.currentPosition
                val index = latestState.project.indexOfClip(clip.id)
                val timelinePosition = latestState.project.clipStartMs(index) +
                    (position * clip.speed).toLong()
                vm.setPlayhead(timelinePosition)
                if (position >= clip.timelineDurationMs - 30L || player.playbackState == 4) {
                    isPlaying = false
                    player.pause()
                    break
                }
                delay(80)
            }
        } else {
            player.pause()
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris -> if (uris.isNotEmpty()) vm.addMedia(uris) }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) vm.addAudio(uris) }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceIn(0L, project.durationMs)
        vm.setPlayhead(clamped)
        val (index, offset) = TimelineMath.locate(project, clamped)
        val clip = project.clips.getOrNull(index) ?: return
        if (clip.id != latestState.selectedClipId) vm.selectClip(clip.id)
        if (clip.type == ClipType.VIDEO) {
            player.seekTo(offset)
        }
    }

    Scaffold(
        containerColor = Surface0,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            EditorTopBar(
                project = project,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                onBack = onBack,
                onUndo = vm::undo,
                onRedo = vm::redo,
                onExport = { showExport = true },
                onRename = vm::rename
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PreviewArea(
                project = project,
                clip = selectedClip,
                tool = state.tool,
                player = player,
                playheadMs = state.playheadMs
            )

            TransportBar(
                isPlaying = isPlaying,
                playheadMs = state.playheadMs,
                totalMs = project.durationMs,
                onTogglePlay = {
                    val clip = selectedClip
                    if (clip != null && clip.type == ClipType.VIDEO) {
                        if (!isPlaying && state.playheadMs >= project.durationMs - 50L) {
                            seekTo(0L)
                        }
                        isPlaying = !isPlaying
                    }
                },
                onStep = { delta ->
                    seekTo(state.playheadMs + delta)
                },
                onJumpClip = { forward ->
                    val (index, _) = TimelineMath.locate(project, state.playheadMs)
                    val target = if (forward) index + 1 else index - 1
                    val clamped = target.coerceIn(0, project.clips.lastIndex)
                    seekTo(project.clipStartMs(clamped))
                }
            )

            TimelineStrip(
                project = project,
                selectedClipId = state.selectedClipId,
                playheadMs = state.playheadMs,
                onSelect = vm::selectClip,
                onSeek = ::seekTo
            )

            ToolBar(
                selected = state.tool,
                onSelect = vm::setTool
            )

            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Surface1)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            ) {
                PanelHost(
                    state = state,
                    vm = vm,
                    onAddMedia = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onAddAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onExportClick = { showExport = true }
                )
            }
        }
    }

    if (showExport || state.exporting) {
        ExportDialog(
            state = state,
            onDismiss = { showExport = false },
            onExport = { vm.export() },
            onCancelExport = { vm.cancelExport() },
            vm = vm
        )
    }
}

@Composable
private fun EditorTopBar(
    project: Project,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExport: () -> Unit,
    onRename: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface0)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع", tint = TextMain)
        }
        Column(Modifier.weight(1f)) {
            Text(
                project.name,
                color = TextMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                "${project.clips.size} مقطع • ${formatTime(project.durationMs)}",
                color = TextDim,
                fontSize = 11.sp
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(
                Icons.Filled.Undo,
                contentDescription = "تراجع",
                tint = if (canUndo) TextMain else TextDim
            )
        }
        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(
                Icons.Filled.Redo,
                contentDescription = "إعادة",
                tint = if (canRedo) TextMain else TextDim
            )
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Accent)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(78.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = null,
                    tint = Color(0xFF0B0B0D),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("تصدير", color = Color(0xFF0B0B0D), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)).background(Color.Transparent))
        }
    }
}

@Composable
private fun PreviewArea(
    project: Project,
    clip: Clip?,
    tool: EditorTool,
    player: ExoPlayer,
    playheadMs: Long
) {
    val context = LocalContext.current
    val showColourPreview = (tool == EditorTool.FILTER || tool == EditorTool.ADJUST) && clip != null

    val still by produceState<Bitmap?>(initialValue = null, clip?.id, clip?.filterId, clip?.adjustments) {
        value = null
        val current = clip
        if (current != null && showColourPreview) {
            value = withContext(Dispatchers.IO) {
                com.dama.editor.data.MediaRepo.thumbnail(
                    context,
                    current.uri,
                    current.trimStartMs,
                    900
                )
            }
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(project.aspectRatio()),
            contentAlignment = Alignment.Center
        ) {
            val transform: Modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rotation = (clip?.rotationDegrees ?: 0).toFloat()
                    rotationZ = rotation
                    scaleX = if (clip?.flipHorizontal == true) -1f else 1f
                    scaleY = if (clip?.flipVertical == true) -1f else 1f
                }

            val showStill = clip?.type == ClipType.IMAGE || showColourPreview
            if (showStill) {
                val bitmap = still
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = clip?.let {
                            ColorPreview.filterFor(
                                Filters.merge(Filters.byId(it.filterId), it.adjustments)
                            )
                        },
                        modifier = transform
                    )
                } else {
                    Text("جارٍ تحضير المعاينة...", color = TextDim, fontSize = 12.sp)
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        android.view.TextureView(ctx).also { player.setVideoTextureView(it) }
                    },
                    modifier = transform
                )
            }

            clip?.overlays?.takeIf { it.isNotEmpty() }?.let { overlays ->
                OverlayPreview(overlays = overlays)
            }

            if (showColourPreview) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Accent.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("معاينة الألوان", color = Color(0xFF0B0B0D), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun OverlayPreview(overlays: List<com.dama.editor.data.Overlay>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        overlays.forEach { overlay ->
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        translationX = overlay.x * width.toPx() - 60f
                        translationY = overlay.y * height.toPx() - 20f
                        rotationZ = overlay.rotation
                        scaleX = overlay.scale
                        scaleY = overlay.scale
                    }
                    .padding(4.dp)
            ) {
                Text(
                    text = overlay.text,
                    color = Color(overlay.colorArgb),
                    fontSize = (overlay.fontSize / 3.2f).sp,
                    fontWeight = if (overlay.bold) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun TransportBar(
    isPlaying: Boolean,
    playheadMs: Long,
    totalMs: Long,
    onTogglePlay: () -> Unit,
    onStep: (Long) -> Unit,
    onJumpClip: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(formatTimeFine(playheadMs), color = TextMain, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Text("/ ${formatTime(totalMs)}", color = TextDim, fontSize = 11.sp)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { onJumpClip(false) }) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = null, tint = TextMain)
        }
        IconButton(onClick = { onStep(-100L) }) {
            Text("◀|", color = TextMain, fontSize = 11.sp)
        }
        IconButton(onClick = onTogglePlay) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(30.dp)
            )
        }
        IconButton(onClick = { onStep(100L) }) {
            Text("|▶", color = TextMain, fontSize = 11.sp)
        }
        IconButton(onClick = { onJumpClip(true) }) {
            Icon(Icons.Filled.SkipNext, contentDescription = null, tint = TextMain)
        }
    }
}

@Composable
private fun TimelineStrip(
    project: Project,
    selectedClipId: String?,
    playheadMs: Long,
    onSelect: (String) -> Unit,
    onSeek: (Long) -> Unit
) {
    if (project.clips.isEmpty()) return
    val total = project.durationMs.coerceAtLeast(1L)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(84.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        val available = maxWidth
        val pixelsPerSecond = 26.dp
        val contentWidth = maxOf(available, (total / 1000f * pixelsPerSecond.value).dp)
        val density = androidx.compose.ui.platform.LocalDensity.current

        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(Surface1)
                .pointerInput(project.clips.size, total) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((fraction * total).toLong())
                    }
                }
                .pointerInput(project.clips.size, total) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((fraction * total).toLong())
                        }
                    ) { change, _ ->
                        val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        onSeek((fraction * total).toLong())
                    }
                }
        ) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .height(84.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                project.clips.forEachIndexed { index, clip ->
                    val widthFraction = clip.timelineDurationMs.toFloat() / total
                    val widthDp = maxOf(52.dp, (available * widthFraction).coerceAtLeast(0.04f.dp))
                    ClipThumb(
                        clip = clip,
                        index = index,
                        selected = clip.id == selectedClipId,
                        width = widthDp,
                        onClick = { onSelect(clip.id) }
                    )
                }
            }

            val playheadFraction = (playheadMs.toFloat() / total).coerceIn(0f, 1f)
            Box(
                Modifier
                    .offset(x = (available * playheadFraction))
                    .width(2.dp)
                    .height(84.dp)
                    .background(Accent)
            )
        }
    }
}

@Composable
private fun ClipThumb(
    clip: Clip,
    index: Int,
    selected: Boolean,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val frame by produceState<Bitmap?>(initialValue = null, clip.id, clip.trimStartMs) {
        value = withContext(Dispatchers.IO) {
            com.dama.editor.data.MediaRepo.thumbnail(context, clip.uri, clip.trimStartMs, 200)
        }
    }
    Box(
        Modifier
            .padding(end = 3.dp)
            .width(width)
            .height(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Surface2)
            .border(2.dp, if (selected) Accent else Color.Transparent, RoundedCornerShape(8.dp))
            .pointerInput(clip.id) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.BottomStart
    ) {
        frame?.let {
            androidx.compose.foundation.Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color(0x99000000))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                "${index + 1} • ${formatTime(clip.timelineDurationMs)}",
                color = TextMain,
                fontSize = 9.sp
            )
        }
    }
}

private data class ToolSpec(
    val tool: EditorTool,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val tools = listOf(
    ToolSpec(EditorTool.TRIM, "قص", Icons.Filled.ContentCut),
    ToolSpec(EditorTool.SPEED, "سرعة", Icons.Filled.Speed),
    ToolSpec(EditorTool.FILTER, "فلاتر", Icons.Filled.Palette),
    ToolSpec(EditorTool.ADJUST, "تعديل", Icons.Filled.Tune),
    ToolSpec(EditorTool.TEXT, "نص", Icons.Filled.TextFields),
    ToolSpec(EditorTool.STICKER, "ملصقات", Icons.Filled.EmojiEmotions),
    ToolSpec(EditorTool.AUDIO, "صوت", Icons.Filled.MusicNote),
    ToolSpec(EditorTool.TRANSFORM, "تحويل", Icons.Filled.CropRotate),
    ToolSpec(EditorTool.EXPORT, "تصدير", Icons.Filled.Download)
)

@Composable
private fun ToolBar(selected: EditorTool, onSelect: (EditorTool) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tools.forEach { spec ->
            val active = selected == spec.tool
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Accent else Surface2)
                    .pointerInput(spec.tool) { detectTapGestures { onSelect(spec.tool) } }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    spec.icon,
                    contentDescription = spec.label,
                    tint = if (active) Color(0xFF0B0B0D) else TextMain,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    spec.label,
                    color = if (active) Color(0xFF0B0B0D) else TextMain,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun PanelHost(
    state: com.dama.editor.editor.EditorUiState,
    vm: EditorViewModel,
    onAddMedia: () -> Unit,
    onAddAudio: () -> Unit,
    onExportClick: () -> Unit
) {
    val clip = state.selectedClip
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        when (state.tool) {
            EditorTool.NONE -> EmptyHint(
                if (clip == null) "أضف مقطعاً للبدء" else "اختر أداة من الشريط بالأعلى لتحرير المقطع"
            )

            EditorTool.TRIM -> TrimPanel(state, vm, onAddMedia)
            EditorTool.SPEED -> SpeedPanel(state, vm)
            EditorTool.FILTER -> FilterPanel(state, vm)
            EditorTool.ADJUST -> AdjustPanel(state, vm)
            EditorTool.TEXT -> TextPanel(state, vm)
            EditorTool.STICKER -> StickerPanel(state, vm)
            EditorTool.AUDIO -> AudioPanel(state, vm, onAddAudio)
            EditorTool.TRANSFORM -> TransformPanel(state, vm)
            EditorTool.EXPORT -> ExportPanelInline(state, vm, onExportClick)
        }
    }
}

@Composable
private fun ExportPanelInline(
    state: com.dama.editor.editor.EditorUiState,
    vm: EditorViewModel,
    onExportClick: () -> Unit
) {
    val project = state.project
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("إعدادات التصدير")
        Text(
            "${project.export.width} × ${project.export.height} • ${project.export.fps} إطار/ث • " +
                "${project.export.videoBitrate / 1_000_000} ميجابت/ث",
            color = TextMain,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "يتم التصدير على الجهاز بترميز H.264 + AAC ويُحفظ في المعرض داخل مجلد VideoEditorPro.",
            color = TextDim,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(14.dp))
        ChipButton("فتح إعدادات التصدير", selected = true, onClick = onExportClick)
    }
}
