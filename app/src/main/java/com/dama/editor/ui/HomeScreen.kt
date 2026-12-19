package com.dama.editor.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dama.editor.data.Clip
import com.dama.editor.data.ClipType
import com.dama.editor.data.MediaImporter
import com.dama.editor.data.MediaRepo
import com.dama.editor.data.Project
import com.dama.editor.data.ProjectStore
import com.dama.editor.ui.theme.Accent
import com.dama.editor.ui.theme.Accent2
import com.dama.editor.ui.theme.Surface1
import com.dama.editor.ui.theme.Surface2
import com.dama.editor.ui.theme.TextDim
import com.dama.editor.ui.theme.TextMain
import com.dama.editor.util.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    store: ProjectStore,
    onOpenProject: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf(store.list()) }
    var pendingDelete by remember { mutableStateOf<Project?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                val project = withContext(Dispatchers.IO) {
                    buildProject(context, store, uris)
                }
                busy = false
                if (project != null) {
                    projects = store.list()
                    onOpenProject(project.id)
                }
            }
        }
    }

    Scaffold(
        containerColor = com.dama.editor.ui.theme.Surface0,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                containerColor = Accent,
                contentColor = androidx.compose.ui.graphics.Color(0xFF0B0B0D),
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(if (busy) "جارٍ الاستيراد..." else "مشروع جديد", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DamaMark(Modifier.size(38.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    DamaWordmark(fontSize = 24.sp, letterSpacing = 6.sp)
                    Text(
                        "PREMIUM VIDEO EDITOR",
                        color = TextDim,
                        fontSize = 8.sp,
                        letterSpacing = 3.sp
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            if (projects.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DamaMark(Modifier.size(64.dp))
                        Spacer(Modifier.height(16.dp))
                        Text("ابدأ أول فيلم لك", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "اضغط «مشروع جديد» واختر فيديوهات أو صوراً من جهازك",
                            color = TextDim,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(projects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.id) },
                            onDuplicate = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { store.duplicate(project) }
                                    projects = store.list()
                                }
                            },
                            onDelete = { pendingDelete = project }
                        )
                    }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
        }
    }

    pendingDelete?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف المشروع") },
            text = { Text("سيتم حذف «${project.name}» من التطبيق. الملفات الأصلية في المعرض لن تتأثر.") },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(project.id)
                    projects = store.list()
                    pendingDelete = null
                }) { Text("حذف", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val firstClip = project.clips.firstOrNull()
    val frame by produceState<android.graphics.Bitmap?>(initialValue = null, firstClip?.id, firstClip?.trimStartMs) {
        value = firstClip?.let {
            withContext(Dispatchers.IO) {
                MediaRepo.thumbnail(context, it.uri, it.trimStartMs, 480)
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface1)
            .clickable { onOpen() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(96.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Surface2),
            contentAlignment = Alignment.Center
        ) {
            val bitmap = frame
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = TextDim)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(project.name, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                "${project.clips.size} مقطع • ${formatTime(project.durationMs)} • ${project.aspect}",
                color = TextDim,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(project.updatedAt)),
                color = TextDim,
                fontSize = 11.sp
            )
        }
        IconButton(onClick = onDuplicate) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخة", tint = TextDim)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = TextDim)
        }
    }
}

/** Imports the picked media and creates a saved project from it. */
fun buildProject(context: Context, store: ProjectStore, uris: List<Uri>): Project? {
    val clips = uris.mapNotNull { uri ->
        runCatching {
            val local = MediaImporter.import(context, uri)
            val meta = MediaRepo.meta(context, local.toString())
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
    if (clips.isEmpty()) return null
    val project = Project(
        name = "مشروع " + SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date()),
        clips = clips
    )
    return store.save(project)
}
