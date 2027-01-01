package com.jhaiian.clint.downloads.torrent

import java.util.Locale

internal object TorrentPaths {

    private const val MAX_NAME_BYTES = 240
    private const val MAX_EXTENSION_LENGTH = 12
    private val FORBIDDEN = Regex("[\\\\/:*?\"<>|\\x00-\\x1F\\x7F]")
    private val DIRECTION_MARKS = Regex("[\u200E\u200F\u202A-\u202E]")

    fun rootName(metadata: TorrentMetadata): String = clean(metadata.files.first().path.substringBefore('/'))

    fun clean(name: String): String =
        shorten(name.replace(FORBIDDEN, "_").trim().trimEnd('.', ' ').ifEmpty { "_" })

    fun torrentName(name: String): String = clean(name.replace(DIRECTION_MARKS, ""))

    fun numbered(name: String, number: Int, isFolder: Boolean): String {
        if (number == 0) return name
        val dot = if (isFolder) -1 else name.lastIndexOf('.')
        return if (dot > 0) "${name.substring(0, dot)}($number)${name.substring(dot)}" else "$name($number)"
    }

    fun relativePaths(metadata: TorrentMetadata, rootName: String): Map<Int, String> {
        if (!metadata.multiFile) return metadata.files.associate { it.index to rootName }
        val parts = metadata.files.map { file -> file.path.split('/').drop(1).map(::clean) }
        val taken = HashSet<String>()
        for (path in parts) {
            for (depth in 1 until path.size) taken += key(path.take(depth))
        }
        return metadata.files.mapIndexed { position, file ->
            val folders = parts[position].dropLast(1)
            val name = parts[position].last()
            val free = generateSequence(0) { it + 1 }
                .map { numbered(name, it, isFolder = false) }
                .first { taken.add(key(folders + it)) }
            file.index to (listOf(rootName) + folders + free).joinToString("/")
        }.toMap()
    }

    private fun key(parts: List<String>): String = parts.joinToString("/").lowercase(Locale.ROOT)

    private fun shorten(name: String): String {
        if (name.toByteArray().size <= MAX_NAME_BYTES) return name
        val extension = name.substringAfterLast('.', "").takeIf { it.length in 1..MAX_EXTENSION_LENGTH }?.let { ".$it" }.orEmpty()
        var base = name.removeSuffix(extension)
        while ((base + extension).toByteArray().size > MAX_NAME_BYTES || base.last().isHighSurrogate()) base = base.dropLast(1)
        return base + extension
    }
}
