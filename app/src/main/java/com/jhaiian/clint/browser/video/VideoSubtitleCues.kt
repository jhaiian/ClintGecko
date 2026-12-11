package com.jhaiian.clint.browser.video

import org.json.JSONArray

internal data class VideoSubtitleCue(val start: Double, val end: Double, val text: String)

internal object VideoSubtitleCues {
    private val timing = Regex("""(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->\s*(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{1,3})""")
    private val dialogue = Regex("""^Dialogue:\s*[^,]*,(\d+):(\d{2}):(\d{2})[.](\d{1,3}),(\d+):(\d{2}):(\d{2})[.](\d{1,3}),(?:[^,]*,){6}(.*)$""")
    private val assOverrides = Regex("""\{[^}]*\}""")
    private val unsupportedTags = Regex("""<(?!/?[ibu]>)[^>\n]*>""", RegexOption.IGNORE_CASE)
    private val imageReference = Regex("""\.(?:jpe?g|png|webp|gif|avif)(?:[?#]|$)|#xywh=""", RegexOption.IGNORE_CASE)

    fun parse(text: String): List<VideoSubtitleCue> {
        val lines = text.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val cues = ArrayList<VideoSubtitleCue>()
        var i = 0
        while (i < lines.size) {
            val match = timing.find(lines[i])
            if (match == null) {
                dialogue.matchEntire(lines[i].trim())?.let(::dialogueCue)?.let(cues::add)
                i++
                continue
            }
            val g = match.groupValues
            val start = seconds(g[1], g[2], g[3], g[4])
            val end = seconds(g[5], g[6], g[7], g[8])
            val body = StringBuilder()
            i++
            while (i < lines.size && lines[i].isNotBlank() && !timing.containsMatchIn(lines[i])) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(lines[i])
                i++
            }
            val cleaned = body.toString().replace(unsupportedTags, "").replace(assOverrides, "").trim()
            if (end > start && cleaned.isNotEmpty()) cues += VideoSubtitleCue(start, end, cleaned)
        }
        return cues.sortedBy { it.start }
    }

    fun isThumbnailTrack(cues: List<VideoSubtitleCue>): Boolean =
        cues.count { imageReference.containsMatchIn(it.text) } * 2 > cues.size

    fun toJson(cues: List<VideoSubtitleCue>): JSONArray = JSONArray().apply {
        cues.forEach { put(JSONArray().put(it.start).put(it.end).put(it.text)) }
    }

    private fun dialogueCue(match: MatchResult): VideoSubtitleCue? {
        val g = match.groupValues
        val start = seconds(g[1], g[2], g[3], g[4])
        val end = seconds(g[5], g[6], g[7], g[8])
        val text = g[9]
            .replace(assOverrides, "")
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")
            .replace("<", "&lt;")
            .trim()
        return if (end > start && text.isNotEmpty()) VideoSubtitleCue(start, end, text) else null
    }

    private fun seconds(hours: String, minutes: String, seconds: String, fraction: String): Double {
        val h = hours.toIntOrNull() ?: 0
        val m = minutes.toIntOrNull() ?: 0
        val s = seconds.toIntOrNull() ?: 0
        val f = "0.$fraction".toDoubleOrNull() ?: 0.0
        return h * 3600.0 + m * 60.0 + s + f
    }
}
