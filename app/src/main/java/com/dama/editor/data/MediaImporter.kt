package com.dama.editor.data

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Copies picked media into the app's private folder so a project keeps working after
 * a reboot (picker permissions are temporary) and never needs network access.
 */
object MediaImporter {

    fun import(context: Context, uri: Uri): Uri {
        if (uri.scheme == "file") return uri
        val dir = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }
        val target = File(dir, "m_${System.currentTimeMillis()}_${(100..999).random()}")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("تعذر قراءة الملف المحدد")
        return Uri.fromFile(target)
    }
}
