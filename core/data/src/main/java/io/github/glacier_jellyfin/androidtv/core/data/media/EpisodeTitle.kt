package io.github.glacier_jellyfin.androidtv.core.data.media

/** Characters that separate the series name, the episode code and the title in a file-name-derived name. */
private const val SEPARATORS = "\\s._:|·–—-"

private val SeparatorChars = setOf(' ', '\t', '-', '–', '—', '.', '_', ':', '|', '·')

private val EpisodeCode = "(?:S\\d{1,4}[$SEPARATORS]*E\\d{1,4}(?:[$SEPARATORS]*E\\d{1,4})*|\\d{1,2}x\\d{1,3})"

private val TrailingYear = Regex("\\s*\\(\\d{4}\\)\\s*$")

private fun String.trimSeparators() = trim { it in SeparatorChars }

private fun String.trimEndSeparators() = trimEnd { it in SeparatorChars }

/** Regex for the series name that treats every run of spaces as any separator run. */
private fun seriesPattern(seriesName: String): String {
    val words = seriesName.replace(TrailingYear, "").split(Regex("[$SEPARATORS]+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""
    val name = words.joinToString("[$SEPARATORS]+") { Regex.escape(it) }
    return "(?:$name(?:\\s*\\(\\d{4}\\))?[$SEPARATORS]*)?"
}

/**
 * The title of an episode without the series name and episode code that Jellyfin derives from the file name
 * when it has no metadata, e.g. "The Walking Dead - S08E01 - Mercy -" becomes "Mercy". Names without a leading
 * episode code stay as they are. Never blank for a non-blank [name].
 */
fun episodeTitle(name: String, seriesName: String?): String {
    if (name.isBlank()) return name
    val trimmed = name.trim()
    if (seriesName != null && trimmed.equals(seriesName.trim(), ignoreCase = true)) return name
    val series = seriesName?.let { seriesPattern(it) }.orEmpty()
    val match = Regex("^$series$EpisodeCode(?![\\p{L}\\d])", RegexOption.IGNORE_CASE).find(trimmed)
        ?: return name
    val rest = trimmed.substring(match.range.last + 1).trimSeparators()
    return rest.ifEmpty { trimmed.trimEndSeparators().ifEmpty { name } }
}
