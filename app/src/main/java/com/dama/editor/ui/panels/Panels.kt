package com.dama.editor.ui.panels

import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dama.editor.data.Adjustments
import com.dama.editor.data.Clip
import com.dama.editor.data.Filters
import com.dama.editor.data.Overlay
import com.dama.editor.editor.EditorUiState
import com.dama.editor.editor.EditorViewModel
import com.dama.editor.ui.ChipButton
import com.dama.editor.ui.ColorDot
import com.dama.editor.ui.EmptyHint
import com.dama.editor.ui.LabeledSlider
import com.dama.editor.ui.SectionTitle
import com.dama.editor.ui.theme.Accent
import com.dama.editor.ui.theme.Accent2
import com.dama.editor.ui.theme.Surface1
import com.dama.editor.ui.theme.Surface2
import com.dama.editor.ui.theme.TextDim
import com.dama.editor.ui.theme.TextMain
import com.dama.editor.util.formatTime
import java.io.File

@Composable
fun TrimPanel(state: EditorUiState, vm: EditorViewModel, onAddMedia: () -> Unit) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChipButton("تقسيم عند المؤشر", onClick = vm::splitAtPlayhead)
            ChipButton("حذف", onClick = { vm.deleteClip(clip.id) })
            ChipButton("تكرار", onClick = { vm.duplicateClip(clip.id) })
            ChipButton("◀ نقل", onClick = { vm.moveClip(clip.id, -1) })
            ChipButton("نقل ▶", onClick = { vm.moveClip(clip.id, 1) })
            ChipButton("+ إضافة مقطع", onClick = onAddMedia)
        }
        Spacer(Modifier.height(12.dp))
        LabeledSlider(
            label = "بداية القص",
            value = clip.trimStartMs.toFloat(),
            valueRange = 0f..(clip.sourceDurationMs - 200L).coerceAtLeast(1L).toFloat(),
            valueText = formatTime(clip.trimStartMs),
            onValueChange = { vm.trimStart(it.toLong()) }
        )
        LabeledSlider(
            label = "نهاية القص",
            value = clip.effectiveEndMs.toFloat(),
            valueRange = (clip.trimStartMs + 200L).toFloat()..clip.sourceDurationMs.coerceAtLeast(clip.trimStartMs + 300L).toFloat(),
            valueText = formatTime(clip.effectiveEndMs),
            onValueChange = { vm.trimEnd(it.toLong()) }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "المدة بعد القص: ${formatTime(clip.timelineDurationMs)} • المصدر: ${formatTime(clip.sourceDurationMs)}",
            color = TextDim,
            fontSize = 12.sp
        )
    }
}

@Composable
fun SpeedPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("سرعة المقطع")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            speeds.forEach { speed ->
                ChipButton(
                    text = if (speed == 1f) "عادي" else "${speed}×",
                    selected = clip.speed == speed,
                    onClick = { vm.setSpeed(speed) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LabeledSlider(
            label = "سرعة مخصصة",
            value = clip.speed,
            valueRange = 0.25f..4f,
            valueText = String.format("%.2f×", clip.speed),
            onValueChange = { vm.setSpeed(it) }
        )
        Text(
            "المدة النهائية: ${formatTime(clip.timelineDurationMs)}",
            color = TextDim,
            fontSize = 12.sp
        )
    }
}

@Composable
fun FilterPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("فلاتر جاهزة")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Filters.all) { preset ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(width = 62.dp, height = 62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2)
                            .clickable { vm.setFilter(preset.id) }
                    ) {
                        if (clip.filterId == preset.id) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Accent)
                            )
                        }
                        Text(
                            preset.name,
                            color = TextMain,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(4.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        preset.name,
                        color = if (clip.filterId == preset.id) Accent else TextDim,
                        fontSize = 9.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "المعاينة أعلاه تعرض فلتر الصورة الثابتة؛ يُطبَّق الفلتر على كامل الفيديو عند التصدير.",
            color = TextDim,
            fontSize = 11.sp
        )
    }
}

@Composable
fun AdjustPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    val adjustments = clip.adjustments
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column(Modifier.width(360.dp)) {
            LabeledSlider(
                "السطوع", adjustments.brightness, -1f..1f,
                String.format("%.2f", adjustments.brightness)
            ) { vm.setAdjustments(adjustments.copy(brightness = it)) }
            LabeledSlider(
                "التباين", adjustments.contrast, -1f..1f,
                String.format("%.2f", adjustments.contrast)
            ) { vm.setAdjustments(adjustments.copy(contrast = it)) }
            LabeledSlider(
                "التشبع", adjustments.saturation, -1f..1f,
                String.format("%.2f", adjustments.saturation)
            ) { vm.setAdjustments(adjustments.copy(saturation = it)) }
            LabeledSlider(
                "درجة اللون", adjustments.hue, -180f..180f,
                "${adjustments.hue.toInt()}°"
            ) { vm.setAdjustments(adjustments.copy(hue = it)) }
            LabeledSlider(
                "حرارة اللون", adjustments.temperature, -1f..1f,
                String.format("%.2f", adjustments.temperature)
            ) { vm.setAdjustments(adjustments.copy(temperature = it)) }
            Spacer(Modifier.height(8.dp))
            ChipButton("إعادة ضبط", onClick = vm::resetAdjustments)
        }
    }
}

@Composable
fun TextPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    var text by remember { mutableStateOf("") }
    val colors = listOf(
        Color.White,
        Color.Black,
        Color(0xFFFF7A45),
        Color(0xFF4C6FFF),
        Color(0xFFFFD93D),
        Color(0xFF32D74B),
        Color(0xFFFF2D55)
    )
    var colorIndex by remember { mutableStateOf(0) }
    var fontSize by remember { mutableStateOf(44f) }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("نص جديد") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 3
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEachIndexed { index, color ->
                ColorDot(color = color, selected = colorIndex == index) { colorIndex = index }
            }
        }
        Spacer(Modifier.height(8.dp))
        LabeledSlider(
            "حجم الخط", fontSize, 18f..120f, "${fontSize.toInt()}"
        ) { fontSize = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipButton("إضافة النص", selected = true, onClick = {
                if (text.isNotBlank()) {
                    vm.addTextOverlay(text)
                    val overlays = vm.state.value.selectedClip?.overlays ?: emptyList()
                    overlays.lastOrNull()?.let { overlay ->
                        vm.updateOverlay(overlay.id) {
                            it.copy(
                                colorArgb = colors[colorIndex].value.toLong().let { v ->
                                    (v shr 32).toInt()
                                },
                                fontSize = fontSize
                            )
                        }
                    }
                    text = ""
                }
            })
        }
        if (clip.overlays.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            SectionTitle("الطبقات على هذا المقطع")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clip.overlays) { overlay ->
                    OverlayRow(
                        overlay = overlay,
                        selected = state.selectedOverlayId == overlay.id,
                        onSelect = { vm.selectOverlay(overlay.id) },
                        onDelete = { vm.deleteOverlay(overlay.id) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            state.selectedOverlayId?.let { id ->
                val overlay = clip.overlays.firstOrNull { it.id == id }
                if (overlay != null) {
                    OverlayControls(overlay, vm)
                }
            }
        }
    }
}

@Composable
private fun OverlayRow(
    overlay: Overlay,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Accent2 else Surface2)
            .clickable { onSelect() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(overlay.text.take(12), color = TextMain, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        IconButton(onClick = onDelete, modifier = Modifier.size(22.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = TextMain, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun OverlayControls(overlay: Overlay, vm: EditorViewModel) {
    Column(Modifier.fillMaxWidth()) {
        LabeledSlider("الموضع الأفقي", overlay.x, 0f..1f, "${(overlay.x * 100).toInt()}%") {
            vm.updateOverlay(overlay.id) { o -> o.copy(x = it) }
        }
        LabeledSlider("الموضع الرأسي", overlay.y, 0f..1f, "${(overlay.y * 100).toInt()}%") {
            vm.updateOverlay(overlay.id) { o -> o.copy(y = it) }
        }
        LabeledSlider("الحجم", overlay.scale, 0.3f..3f, String.format("%.1f×", overlay.scale)) {
            vm.updateOverlay(overlay.id) { o -> o.copy(scale = it) }
        }
        LabeledSlider("الدوران", overlay.rotation, -180f..180f, "${overlay.rotation.toInt()}°") {
            vm.updateOverlay(overlay.id) { o -> o.copy(rotation = it) }
        }
    }
}

@Composable
fun StickerPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("اضغط على ملصق لإضافته")
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.fillMaxWidth().height(140.dp)
        ) {
            items(Filters.stickers) { emoji ->
                Box(
                    Modifier
                        .size(44.dp)
                        .padding(2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Surface2)
                        .clickable { vm.addSticker(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 20.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val selectedId = state.selectedOverlayId
        val overlay = clip.overlays.firstOrNull { it.id == selectedId }
        if (overlay != null) {
            OverlayControls(overlay, vm)
            ChipButton("حذف الملصق", onClick = { vm.deleteOverlay(overlay.id) })
        } else if (clip.overlays.isNotEmpty()) {
            SectionTitle("الملصقات على المقطع")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clip.overlays) { item ->
                    OverlayRow(
                        overlay = item,
                        selected = false,
                        onSelect = { vm.selectOverlay(item.id) },
                        onDelete = { vm.deleteOverlay(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun AudioPanel(state: EditorUiState, vm: EditorViewModel, onAddAudio: () -> Unit) {
    val context = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recording by remember { mutableStateOf(false) }
    var recordStart by remember { mutableStateOf(0L) }
    var pendingFile by remember { mutableStateOf<File?>(null) }

    fun stopRecording() {
        val current = recorder
        recorder = null
        recording = false
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
            val file = pendingFile
            if (file != null && file.exists() && file.length() > 0) {
                vm.addRecordedVoice(file.absolutePath, System.currentTimeMillis() - recordStart)
            }
        }
    }

    fun startRecording() {
        val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        pendingFile = file
        val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        runCatching {
            created.setAudioSource(MediaRecorder.AudioSource.MIC)
            created.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            created.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            created.setAudioEncodingBitRate(128_000)
            created.setAudioSamplingRate(44_100)
            created.setOutputFile(file.absolutePath)
            created.prepare()
            created.start()
            recorder = created
            recording = true
            recordStart = System.currentTimeMillis()
        }.onFailure {
            runCatching { created.release() }
            recorder = null
            recording = false
        }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startRecording() }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChipButton("+ موسيقى من الجهاز", onClick = onAddAudio)
            ChipButton(
                text = if (recording) "إيقاف التسجيل" else "تعليق صوتي",
                selected = recording,
                onClick = {
                    if (recording) stopRecording()
                    else micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("كتم صوت المقاطع الأصلية", color = TextMain, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = state.project.export.muteOriginal,
                onCheckedChange = { vm.toggleMuteOriginal() }
            )
        }
        state.selectedClip?.let { clip ->
            LabeledSlider(
                "مستوى صوت المقطع",
                clip.volume,
                0f..1f,
                "${(clip.volume * 100).toInt()}%"
            ) { vm.setClipVolume(it) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("كتم هذا المقطع", color = TextMain, fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                Switch(checked = clip.muted, onCheckedChange = { vm.toggleMute() })
            }
        }
        if (state.project.audioTracks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionTitle("المقاطع الصوتية المضافة")
            state.project.audioTracks.forEach { track ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Surface1)
                        .padding(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(track.name, color = TextMain, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(formatTime(track.durationMs), color = TextDim, fontSize = 11.sp)
                        IconButton(onClick = { vm.removeAudio(track.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = TextDim)
                        }
                    }
                    LabeledSlider(
                        "المستوى", track.volume, 0f..1f, "${(track.volume * 100).toInt()}%"
                    ) { vm.setAudioVolume(track.id, it) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تكرار حتى نهاية الفيديو", color = TextDim, fontSize = 11.sp)
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = track.loop,
                            onCheckedChange = { vm.setAudioLoop(track.id, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TransformPanel(state: EditorUiState, vm: EditorViewModel) {
    val clip = state.selectedClip
    if (clip == null) {
        EmptyHint("لا يوجد مقطع محدد")
        return
    }
    val aspects = listOf("9:16", "16:9", "1:1", "4:5", "3:4")
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("نسبة أبعاد المشروع")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            aspects.forEach { aspect ->
                ChipButton(
                    text = aspect,
                    selected = state.project.aspect == aspect,
                    onClick = { vm.setAspect(aspect) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionTitle("تدوير وقلب المقطع")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { vm.rotate(90) }) {
                Icon(Icons.Filled.RotateRight, contentDescription = null, tint = TextMain)
            }
            ChipButton("دوران 90°", onClick = { vm.rotate(90) })
            ChipButton("قلب أفقي", onClick = vm::flipHorizontal)
            ChipButton("قلب رأسي", onClick = vm::flipVertical)
            ChipButton("إعادة ضبط", onClick = vm::resetTransform)
        }
        Spacer(Modifier.height(10.dp))
        SectionTitle("اقتصاص (Crop)")
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Column(Modifier.width(360.dp)) {
                LabeledSlider("من اليسار", clip.cropLeft, 0f..0.45f, "${(clip.cropLeft * 100).toInt()}%") {
                    vm.setCrop(it, clip.cropRight, clip.cropTop, clip.cropBottom)
                }
                LabeledSlider("من اليمين", clip.cropRight, 0f..0.45f, "${(clip.cropRight * 100).toInt()}%") {
                    vm.setCrop(clip.cropLeft, it, clip.cropTop, clip.cropBottom)
                }
                LabeledSlider("من الأعلى", clip.cropTop, 0f..0.45f, "${(clip.cropTop * 100).toInt()}%") {
                    vm.setCrop(clip.cropLeft, clip.cropRight, it, clip.cropBottom)
                }
                LabeledSlider("من الأسفل", clip.cropBottom, 0f..0.45f, "${(clip.cropBottom * 100).toInt()}%") {
                    vm.setCrop(clip.cropLeft, clip.cropRight, clip.cropTop, it)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "الدوران: ${clip.rotationDegrees}° • القلب: ${if (clip.flipHorizontal) "أفقي " else ""}${if (clip.flipVertical) "رأسي" else ""}",
            color = TextDim,
            fontSize = 11.sp
        )
    }
}

@Composable
fun ExportDialog(
    state: EditorUiState,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onCancelExport: () -> Unit,
    vm: EditorViewModel
) {
    val project = state.project
    val qualities = listOf(
        "480p" to 0.444f,
        "720p" to 0.667f,
        "1080p" to 1f,
        "4K" to 2f
    )
    Dialog(onDismissRequest = { if (!state.exporting) onDismiss() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Surface1)
                .padding(16.dp)
        ) {
            Text("تصدير الفيديو", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "${project.export.width} × ${project.export.height} • ${project.export.fps} إطار/ث",
                color = TextDim,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))

            if (state.exporting) {
                LinearProgressIndicator(
                    progress = { state.exportProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = Accent
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "جارٍ التصدير على الجهاز… ${(state.exportProgress * 100).toInt()}%",
                    color = TextMain,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancelExport) { Text("إلغاء", color = Accent) }
                }
            } else {
                SectionTitle("الدقة")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    qualities.forEach { (label, scale) ->
                        ChipButton(
                            text = label,
                            selected = false,
                            onClick = { vm.setQuality(scale) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SectionTitle("الإطارات في الثانية")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        ChipButton(
                            text = "$fps",
                            selected = project.export.fps == fps,
                            onClick = { vm.setFps(fps) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                LabeledSlider(
                    "معدل البِت (فيديو)",
                    project.export.videoBitrate.toFloat(),
                    1_000_000f..40_000_000f,
                    "${project.export.videoBitrate / 1_000_000} ميجابت/ث"
                ) { vm.setBitrate(it.toInt()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("كتم الصوت الأصلي", color = TextMain, fontSize = 13.sp)
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = project.export.muteOriginal,
                        onCheckedChange = { vm.toggleMuteOriginal() }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("إغلاق", color = TextDim) }
                    Spacer(Modifier.width(8.dp))
                    ChipButton("ابدأ التصدير", selected = true, onClick = onExport)
                }
            }
        }
    }
}
