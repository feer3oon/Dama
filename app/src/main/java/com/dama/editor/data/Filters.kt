package com.dama.editor.data

/**
 * A colour preset. The values are fed into the render pipeline as
 * HSL / RGB adjustments; they are intentionally simple and cheap.
 */
data class FilterPreset(
    val id: String,
    val name: String,
    val saturation: Float = 0f,
    val hue: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val temperature: Float = 0f
)

object Filters {
    val all: List<FilterPreset> = listOf(
        FilterPreset("none", "بدون"),
        FilterPreset("vivid", "زاهي", saturation = 0.45f, contrast = 0.18f, brightness = 0.04f),
        FilterPreset("cinema", "سينمائي", saturation = -0.15f, contrast = 0.28f, temperature = 0.12f),
        FilterPreset("warm", "دافئ", saturation = 0.1f, temperature = 0.5f, brightness = 0.05f),
        FilterPreset("cool", "بارد", saturation = -0.05f, temperature = -0.5f, contrast = 0.1f),
        FilterPreset("mono", "أبيض وأسود", saturation = -1f, contrast = 0.2f),
        FilterPreset("sepia", "سيبيا", saturation = -0.6f, hue = 22f, temperature = 0.45f),
        FilterPreset("fade", "باهت", saturation = -0.25f, contrast = -0.25f, brightness = 0.12f),
        FilterPreset("noir", "نوار", saturation = -1f, contrast = 0.45f, brightness = -0.08f),
        FilterPreset("vintage", "عتيق", saturation = -0.35f, hue = -12f, temperature = 0.3f, contrast = 0.12f),
        FilterPreset("punch", "حاد", saturation = 0.3f, contrast = 0.4f),
        FilterPreset("dream", "حالم", saturation = 0.2f, brightness = 0.18f, contrast = -0.12f)
    )

    fun byId(id: String): FilterPreset = all.firstOrNull { it.id == id } ?: all.first()

    /** Merges the preset with the user's manual adjustments. */
    fun merge(preset: FilterPreset, adj: Adjustments): Adjustments = Adjustments(
        brightness = (preset.brightness + adj.brightness).coerceIn(-1f, 1f),
        contrast = (preset.contrast + adj.contrast).coerceIn(-1f, 1f),
        saturation = (preset.saturation + adj.saturation).coerceIn(-1f, 1f),
        hue = (preset.hue + adj.hue).coerceIn(-180f, 180f),
        temperature = (preset.temperature + adj.temperature).coerceIn(-1f, 1f)
    )

    val stickers: List<String> = listOf(
        "😀", "😍", "🔥", "⭐", "❤️", "✨", "🎉", "👏", "💯", "😂",
        "😎", "🤩", "👍", "🙌", "💥", "🎬", "🎵", "📌", "🏆", "💡",
        "☀️", "🌙", "🌸", "🍕", "☕", "🚀", "🐱", "🐶", "🎈", "💎"
    )
}
