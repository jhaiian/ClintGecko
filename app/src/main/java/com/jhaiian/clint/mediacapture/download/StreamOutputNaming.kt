package com.jhaiian.clint.mediacapture.download

internal class StreamOutputPlan(val extension: String, val convertTsToMp4: Boolean, val convertTsToAac: Boolean)

internal object StreamOutputNaming {

    private const val ASSUMED_TRACK_EXTENSION = "ts"
    private const val SUBTITLE_EXTENSION = "vtt"
    private val MP4_EXTENSIONS = setOf("mp4", "m4v", "m4a", "mov", "3gp")

    fun plan(
        filename: String,
        trackExtension: String,
        hasCompanionAudio: Boolean,
        primaryIsAudio: Boolean,
        convertTsToMp4: Boolean
    ): StreamOutputPlan {
        val userExtension = userExtension(filename)?.lowercase()
        val isTs = trackExtension.equals("ts", ignoreCase = true)
        val convertTs = convertTsToMp4 && isTs && !hasCompanionAudio && userExtension != "ts"
        val extension = when {
            hasCompanionAudio -> "mp4"
            convertTs && primaryIsAudio -> "aac"
            convertTs -> "mp4"
            isTs -> "ts"
            userExtension != null && isMp4Family(userExtension) -> userExtension
            primaryIsAudio -> "m4a"
            else -> "mp4"
        }
        return StreamOutputPlan(extension, convertTs && !primaryIsAudio, convertTs && primaryIsAudio)
    }

    fun suggestedExtension(
        trackExtension: String?,
        isDash: Boolean,
        hasCompanionAudio: Boolean,
        primaryIsAudio: Boolean,
        convertTsToMp4: Boolean
    ): String = plan(
        "", trackExtension ?: if (isDash) "mp4" else ASSUMED_TRACK_EXTENSION, hasCompanionAudio, primaryIsAudio, convertTsToMp4
    ).extension

    fun subtitleName(filename: String, fetchedExtension: String = SUBTITLE_EXTENSION): String =
        "${baseName(filename)}.${userExtension(filename) ?: fetchedExtension}"

    fun expectedName(
        filename: String,
        subtitleOnly: Boolean,
        hasCompanionAudio: Boolean,
        primaryIsAudio: Boolean,
        convertTsToMp4: Boolean
    ): String {
        if (subtitleOnly) return subtitleName(filename)
        val assumedTrack = if (isMp4Family(userExtension(filename))) "mp4" else ASSUMED_TRACK_EXTENSION
        return "${baseName(filename)}.${plan(filename, assumedTrack, hasCompanionAudio, primaryIsAudio, convertTsToMp4).extension}"
    }

    fun baseName(filename: String): String {
        val dot = filename.lastIndexOf('.')
        return if (dot > 0) filename.substring(0, dot) else filename
    }

    private fun isMp4Family(extension: String?): Boolean = extension != null && extension.lowercase() in MP4_EXTENSIONS

    private fun userExtension(filename: String): String? =
        filename.substringAfterLast('.', "").trim().takeIf { it.isNotBlank() }
}
