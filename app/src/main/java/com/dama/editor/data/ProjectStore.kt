package com.dama.editor.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Projects are stored as plain JSON files in the app's private storage, so the app
 * works completely offline and never needs an account.
 */
class ProjectStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val dir: File
        get() = File(context.filesDir, "projects").apply { if (!exists()) mkdirs() }

    fun list(): List<Project> = dir.listFiles { f -> f.extension == "json" }
        ?.mapNotNull { runCatching { json.decodeFromString<Project>(it.readText()) }.getOrNull() }
        ?.sortedByDescending { it.updatedAt }
        ?: emptyList()

    fun save(project: Project): Project {
        val stamped = project.copy(updatedAt = System.currentTimeMillis())
        File(dir, "${stamped.id}.json").writeText(json.encodeToString(Project.serializer(), stamped))
        return stamped
    }

    fun load(id: String): Project? {
        val f = File(dir, "$id.json")
        if (!f.exists()) return null
        return runCatching { json.decodeFromString<Project>(f.readText()) }.getOrNull()
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
    }

    fun duplicate(project: Project): Project {
        val copy = project.copy(
            id = newId(),
            name = project.name + " - نسخة",
            createdAt = System.currentTimeMillis()
        )
        return save(copy)
    }
}
