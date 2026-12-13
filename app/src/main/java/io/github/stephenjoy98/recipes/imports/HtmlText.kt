package io.github.stephenjoy98.recipes.imports

/** Small HTML helpers that don't need Android: entity decoding, tag stripping, page text, meta tags. */
object HtmlText {
    private val NAMED = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "frac12" to "½", "frac14" to "¼", "frac34" to "¾", "frac13" to "⅓", "frac23" to "⅔",
        "deg" to "°", "ndash" to "–", "mdash" to "—", "hellip" to "…", "rsquo" to "’", "lsquo" to "‘",
        "rdquo" to "”", "ldquo" to "“", "times" to "×", "eacute" to "é", "egrave" to "è", "ntilde" to "ñ",
        "uuml" to "ü", "ouml" to "ö", "auml" to "ä", "ccedil" to "ç", "bull" to "•", "middot" to "·",
    )
    private val ENTITY = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z][a-zA-Z0-9]*);""")

    fun decode(s: String): String = ENTITY.replace(s) { m ->
        val e = m.groupValues[1]
        when {
            e.startsWith("#x") || e.startsWith("#X") -> e.drop(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
            e.startsWith("#") -> e.drop(1).toIntOrNull()?.let { String(Character.toChars(it)) }
            else -> NAMED[e]
        } ?: m.value
    }

    /** Text of an HTML fragment on one line: tags removed, entities decoded, spaces collapsed. */
    fun inline(html: String): String =
        decode(html.replace(Regex("<[^>]*>"), " ")).replace(' ', ' ').replace(Regex("\\s+"), " ").trim()

    /** A page's readable text, one block per line: scripts, styles and navigation dropped. */
    fun pageText(html: String): String {
        var s = html
        s = s.replace(Regex("(?is)<(script|style|noscript|svg|head|nav|footer|header|aside|form)\\b.*?</\\1>"), " ")
        s = s.replace(Regex("(?is)<!--.*?-->"), " ")
        s = s.replace(Regex("(?i)<br\\s*/?>"), "\n")
        s = s.replace(Regex("(?i)</?(p|div|li|h[1-6]|tr|section|article|ul|ol|table|dt|dd|blockquote)\\b[^>]*>"), "\n")
        s = s.replace(Regex("(?i)<li\\b[^>]*>"), "\n")
        s = s.replace(Regex("<[^>]*>"), " ")
        return decode(s).replace(' ', ' ').lines()
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /** The content of <meta property|name="[key]" content="…">, whichever attribute order is used. */
    fun meta(html: String, key: String): String? {
        val k = Regex.escape(key)
        val a = Regex("""(?is)<meta[^>]+(?:property|name|itemprop)\s*=\s*["']$k["'][^>]*?content\s*=\s*["']([^"']*)["']""")
        val b = Regex("""(?is)<meta[^>]+content\s*=\s*["']([^"']*)["'][^>]*?(?:property|name|itemprop)\s*=\s*["']$k["']""")
        return (a.find(html) ?: b.find(html))?.groupValues?.get(1)?.let { decode(it).trim() }?.ifEmpty { null }
    }

    fun title(html: String): String? =
        Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)?.let { inline(it) }?.ifEmpty { null }

    /** Makes [url] absolute against [base]. */
    fun resolve(base: String, url: String): String = runCatching { java.net.URI(base).resolve(url.trim()).toString() }.getOrDefault(url)
}
