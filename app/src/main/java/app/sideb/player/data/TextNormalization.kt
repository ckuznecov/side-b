package app.sideb.player.data

import java.util.Locale

private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
private val MULTI_SPACE_REGEX = Regex("\\s+")
private val NUMERIC_HTML_ENTITY_REGEX = Regex("&#(?:[xX]([0-9a-fA-F]+)|([0-9]+));")

fun normalizeTrackText(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
}

fun normalizeTrackMatchKey(artist: String, title: String): String {
    val cleanArtist = normalizeTrackText(artist)
    val cleanTitle = normalizeTrackText(title)
    if (cleanArtist.isEmpty() && cleanTitle.isEmpty()) return ""
    return "$cleanArtist|$cleanTitle"
}

fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    val named = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")

    if (!named.contains("&#")) return named

    return NUMERIC_HTML_ENTITY_REGEX.replace(named) { match ->
        val hex = match.groupValues[1]
        val dec = match.groupValues[2]
        val codePoint = if (hex.isNotEmpty()) {
            hex.toIntOrNull(16)
        } else {
            dec.toIntOrNull(10)
        }
        if (codePoint != null && Character.isValidCodePoint(codePoint)) {
            String(Character.toChars(codePoint))
        } else {
            match.value
        }
    }
}
