package com.dama.editor.editor

import com.dama.editor.data.Project

/** Helpers that map between the timeline (output time) and a clip's source time. */
object TimelineMath {

    /** Returns the clip index at [timeMs] and the offset inside that clip on the timeline. */
    fun locate(project: Project, timeMs: Long): Pair<Int, Long> {
        if (project.clips.isEmpty()) return -1 to 0L
        var acc = 0L
        for ((index, clip) in project.clips.withIndex()) {
            val duration = clip.timelineDurationMs
            if (timeMs < acc + duration || index == project.clips.lastIndex) {
                return index to (timeMs - acc).coerceIn(0L, duration)
            }
            acc += duration
        }
        return project.clips.lastIndex to 0L
    }

    /** Converts an offset inside a clip on the timeline into a position in the source file. */
    fun toSourceMs(trimStartMs: Long, speed: Float, offsetMs: Long): Long =
        trimStartMs + (offsetMs * speed.coerceAtLeast(0.05f)).toLong()
}
