package com.jhaiian.clint.downloads.torrent.feeds

import java.util.Locale

internal data class TorrentFeedRule(
    val isEnabled: Boolean = false,
    val include: String = "",
    val exclude: String = "",
    val oncePerEpisode: Boolean = true
) {
    private val wantedLines = include.lines().map(TorrentTitles::words).filter { it.isNotEmpty() }
    private val unwantedWords = TorrentTitles.words(exclude)

    fun matches(title: String): Boolean {
        val text = TorrentTitles.normalize(title)
        val isWanted = include.isBlank() || wantedLines.any { line -> line.all { TorrentTitles.hasWordStart(text, it) } }
        return isWanted && unwantedWords.none { TorrentTitles.hasWord(text, it) }
    }
}

internal object TorrentTitles {

    private val WHITESPACE = Regex("\\s+")
    private val APOSTROPHES = Regex("['\u2019`]")
    private val SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val GROUP_TAGS = Regex("^(?:\\s*(?:\\[[^\\]]*\\]|\\([^)]*\\)))+")
    private val NUMBERS = Regex("\\d+")
    private val EPISODES = listOf(
        Regex("(?<![A-Za-z0-9])(S\\d{1,3}[ ._-]?E\\d{1,4}(?:-?E\\d{1,4})*)", RegexOption.IGNORE_CASE),
        Regex("(?<![A-Za-z0-9])(\\d{1,2}x\\d{2,3})(?![A-Za-z0-9])", RegexOption.IGNORE_CASE),
        Regex("(?<!\\d)((?:19|20)\\d{2}[ .-]\\d{2}[ .-]\\d{2})(?!\\d)"),
        Regex("\\s-\\s(\\d{1,4})(?:v\\d)?(?=\\s|\\[|\\(|$)", RegexOption.IGNORE_CASE)
    )
    private val UNSPACED_SCRIPTS = setOf(
        Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.THAI
    )

    fun normalize(text: String): String =
        " " + text.lowercase(Locale.ROOT).replace(APOSTROPHES, "").replace(SEPARATORS, " ").trim() + " "

    fun words(text: String): List<String> = text.split(WHITESPACE).map { normalize(it).trim() }.filter { it.isNotEmpty() }

    fun hasWordStart(normalizedTitle: String, word: String): Boolean =
        if (isUnspaced(word)) word in normalizedTitle else " $word" in normalizedTitle

    fun hasWord(normalizedTitle: String, word: String): Boolean =
        if (isUnspaced(word)) word in normalizedTitle else " $word " in normalizedTitle

    fun episode(title: String): String {
        for (pattern in EPISODES) {
            val match = pattern.find(title) ?: continue
            val show = normalize(title.substring(0, match.range.first).replace(GROUP_TAGS, "")).trim()
            if (show.isEmpty()) continue
            return show + "|" + NUMBERS.findAll(match.groupValues[1]).joinToString("x") { it.value.toInt().toString() }
        }
        return ""
    }

    private fun isUnspaced(word: String): Boolean = word.codePoints().anyMatch { Character.UnicodeScript.of(it) in UNSPACED_SCRIPTS }
}
