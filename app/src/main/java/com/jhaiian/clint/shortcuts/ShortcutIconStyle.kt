package com.jhaiian.clint.shortcuts

import org.json.JSONObject

enum class ShortcutIconShape(val key: String) {
    AUTO("auto"),
    CIRCLE("circle"),
    SQUARE("square");

    companion object {
        fun of(key: String?): ShortcutIconShape = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class ShortcutIconStyle(
    val shape: ShortcutIconShape = ShortcutIconShape.AUTO,
    val background: Int? = null,
    val padding: Int = 0,
    val letter: Boolean = false,
    val profileBadge: Boolean = false
) {
    fun toJson(): String {
        val json = JSONObject()
        if (shape != ShortcutIconShape.AUTO) json.put(KEY_SHAPE, shape.key)
        background?.let { json.put(KEY_BACKGROUND, it) }
        if (padding != 0) json.put(KEY_PADDING, padding)
        if (letter) json.put(KEY_LETTER, true)
        if (profileBadge) json.put(KEY_PROFILE_BADGE, true)
        return json.toString()
    }

    companion object {
        const val PADDING_MAX = 30
        const val PADDING_STEP = 5

        private const val KEY_SHAPE = "shape"
        private const val KEY_BACKGROUND = "background"
        private const val KEY_PADDING = "padding"
        private const val KEY_LETTER = "letter"
        private const val KEY_PROFILE_BADGE = "profile_badge"

        fun fromJson(text: String?): ShortcutIconStyle {
            if (text.isNullOrBlank()) return ShortcutIconStyle()
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return ShortcutIconStyle()
            return ShortcutIconStyle(
                shape = ShortcutIconShape.of(json.optString(KEY_SHAPE)),
                background = if (json.has(KEY_BACKGROUND)) json.optInt(KEY_BACKGROUND) else null,
                padding = json.optInt(KEY_PADDING).coerceIn(0, PADDING_MAX),
                letter = json.optBoolean(KEY_LETTER),
                profileBadge = json.optBoolean(KEY_PROFILE_BADGE)
            )
        }
    }
}
