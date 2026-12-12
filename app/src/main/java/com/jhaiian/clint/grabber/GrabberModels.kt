package com.jhaiian.clint.grabber

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

internal object GrabberKind {
    const val LINK = "a"
    const val IMAGE = "img"
    const val VIDEO = "video"
    const val AUDIO = "audio"
    const val SUBTITLE = "track"
    const val FRAME = "frame"
    const val MEDIA = "media"
}

internal data class GrabberRawLink(val url: String, val kind: String)

internal data class GrabberPageSnapshot(
    val url: String,
    val title: String,
    val links: List<GrabberRawLink>
)

internal data class GrabberLink(
    val url: String,
    val name: String,
    val extension: String,
    val hint: GrabberFileType?,
    val host: String,
    val location: String
)

internal data class GrabberGroup(val type: GrabberFileType, val links: List<GrabberLink>)

internal fun GrabberLink.groupFor(custom: Set<String>): GrabberFileType = when {
    extension.isNotEmpty() && extension in custom -> GrabberFileType.CUSTOM
    else -> GrabberFileType.forExtension(extension) ?: hint ?: GrabberFileType.OTHER
}

internal object GrabberHandoff {
    private val snapshots = ConcurrentHashMap<Long, GrabberPageSnapshot>()
    private val sequence = AtomicLong()

    fun put(snapshot: GrabberPageSnapshot): Long {
        val token = sequence.incrementAndGet()
        snapshots[token] = snapshot
        return token
    }

    fun peek(token: Long): GrabberPageSnapshot? = snapshots[token]

    fun release(token: Long) {
        snapshots.remove(token)
    }
}
