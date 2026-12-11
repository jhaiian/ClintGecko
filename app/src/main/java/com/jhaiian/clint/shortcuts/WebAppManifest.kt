package com.jhaiian.clint.shortcuts

import android.graphics.Color
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

data class WebAppManifestIcon(val url: String, val size: Int, val maskable: Boolean)

data class WebAppManifest(
    val name: String?,
    val shortName: String?,
    val themeColor: Int?,
    val scope: String?,
    val icons: List<WebAppManifestIcon>,
    val shareUrl: String? = null
) {
    val label: String? get() = shortName ?: name

    fun bestIcon(): WebAppManifestIcon? =
        pick(icons.filter { it.maskable }) ?: pick(icons.filter { !it.maskable })

    private fun pick(candidates: List<WebAppManifestIcon>): WebAppManifestIcon? =
        candidates.filter { it.size >= PREFERRED_SIZE }.minByOrNull { it.size }
            ?: candidates.filter { it.size >= MIN_SIZE }.maxByOrNull { it.size }

    companion object {
        private const val PREFERRED_SIZE = 192
        private const val MIN_SIZE = 96
        private const val VECTOR_SIZE = 512
        private val whitespace = Regex("\\s+")
        private val rgbFunction = Regex("rgba?\\(([^)]*)\\)", RegexOption.IGNORE_CASE)

        fun parse(json: JSONObject, baseUrl: String): WebAppManifest? {
            val name = json.optString("name").trim().takeIf { it.isNotEmpty() }
            val shortName = json.optString("short_name").trim().takeIf { it.isNotEmpty() }
            val icons = json.optJSONArray("icons")?.let { parseIcons(it, baseUrl) }.orEmpty()
            val themeColor = parseColor(json.optString("theme_color"))
            val scope = json.optString("scope").trim().takeIf { it.isNotEmpty() }?.let { resolve(baseUrl, it) }
            if (name == null && shortName == null && icons.isEmpty() && themeColor == null) return null
            val shareUrl = json.optJSONObject("share_target")?.let { parseShareTarget(it, baseUrl) }
            return WebAppManifest(name, shortName, themeColor, scope, icons, shareUrl)
        }

        private fun parseShareTarget(json: JSONObject, baseUrl: String): String? {
            if (!json.optString("method", "GET").equals("GET", ignoreCase = true)) return null
            val action = json.optString("action").trim().takeIf { it.isNotEmpty() }?.let { resolve(baseUrl, it) } ?: return null
            val params = json.optJSONObject("params") ?: return null
            val query = listOf(
                "title" to ShortcutShare.TITLE,
                "text" to ShortcutShare.TEXT,
                "url" to ShortcutShare.URL
            ).mapNotNull { (key, slot) ->
                params.optString(key).trim().takeIf { it.isNotEmpty() }?.let { "${Uri.encode(it)}=$slot" }
            }
            if (query.isEmpty()) return null
            return action + (if ('?' in action) "&" else "?") + query.joinToString("&")
        }

        private fun parseIcons(array: JSONArray, baseUrl: String): List<WebAppManifestIcon> {
            val result = ArrayList<WebAppManifestIcon>()
            for (i in 0 until array.length()) {
                val icon = array.optJSONObject(i) ?: continue
                val src = icon.optString("src").trim().takeIf { it.isNotEmpty() } ?: continue
                val url = resolve(baseUrl, src) ?: continue
                val purposes = tokens(icon.opt("purpose")).ifEmpty { listOf("any") }
                val vector = icon.optString("type").contains("svg", ignoreCase = true) ||
                    url.substringBefore('?').endsWith(".svg", ignoreCase = true)
                val size = if (vector) VECTOR_SIZE else largestSize(tokens(icon.opt("sizes"))) ?: 0
                if ("maskable" in purposes) result.add(WebAppManifestIcon(url, size, maskable = true))
                if ("any" in purposes) result.add(WebAppManifestIcon(url, size, maskable = false))
            }
            return result
        }

        private fun tokens(value: Any?): List<String> = when (value) {
            is JSONArray -> (0 until value.length()).flatMap { tokens(value.opt(it)) }
            is String -> value.trim().lowercase().split(whitespace).filter { it.isNotEmpty() }
            else -> emptyList()
        }

        private fun largestSize(sizes: List<String>): Int? {
            if ("any" in sizes) return VECTOR_SIZE
            return sizes.mapNotNull { it.substringBefore('x').toIntOrNull() }.maxOrNull()
        }

        private fun resolve(base: String, href: String): String? = runCatching {
            val resolved = URL(URL(base), href)
            if (resolved.protocol != "http" && resolved.protocol != "https") null else resolved.toString()
        }.getOrNull()

        fun parseColor(value: String?): Int? {
            val text = value?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            val color = if (text.startsWith("#")) {
                parseHex(text.substring(1))
            } else {
                rgbFunction.matchEntire(text)?.let { parseRgb(it.groupValues[1]) }
                    ?: runCatching { Color.parseColor(text) }.getOrNull()
            } ?: return null
            return color or 0xFF000000.toInt()
        }

        private fun parseHex(hex: String): Int? {
            val expanded = when (hex.length) {
                3, 4 -> hex.take(3).map { "$it$it" }.joinToString("")
                6, 8 -> hex.take(6)
                else -> return null
            }
            return expanded.toIntOrNull(16)
        }

        private fun parseRgb(body: String): Int? {
            val parts = body.split(',', ' ', '/').filter { it.isNotBlank() }.take(3)
            if (parts.size < 3) return null
            val channels = parts.map { part ->
                val number = part.removeSuffix("%").toFloatOrNull() ?: return null
                val scaled = if (part.endsWith("%")) number * 2.55f else number
                scaled.toInt().coerceIn(0, 255)
            }
            return Color.rgb(channels[0], channels[1], channels[2])
        }
    }
}
