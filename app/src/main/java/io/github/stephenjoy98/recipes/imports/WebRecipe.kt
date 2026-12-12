package io.github.stephenjoy98.recipes.imports

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Reads a recipe from a web page: the schema.org Recipe data most recipe sites publish as JSON-LD, then the page's
 * meta tags, then (if there's no recipe data) its readable text via [RecipeText].
 */
object WebRecipe {
    data class Result(val parsed: Parsed, val fromRecipeData: Boolean)

    fun parse(html: String, url: String): Result {
        val data = jsonLdRecipe(html)?.let { fromJsonLd(it, url) }
        val meta = Parsed(
            title = HtmlText.meta(html, "og:title") ?: HtmlText.title(html).orEmpty(),
            author = HtmlText.meta(html, "author") ?: HtmlText.meta(html, "article:author")?.takeUnless { it.startsWith("http") }.orEmpty(),
            published = (HtmlText.meta(html, "article:published_time") ?: HtmlText.meta(html, "datePublished"))?.let(::isoDate),
            notes = "",
            imageUrls = listOfNotNull(HtmlText.meta(html, "og:image"), HtmlText.meta(html, "twitter:image")).map { HtmlText.resolve(url, it) },
        )
        if (data != null && data.isRecipe) return Result(data.orElse(meta), true)
        val text = RecipeText.parse(HtmlText.pageText(html))
        // Page text: the page title beats a guessed first line.
        return Result(Parsed(title = meta.title).orElse(data ?: Parsed()).orElse(text).orElse(meta), false)
    }

    /** The first schema.org Recipe object in the page's JSON-LD blocks (top level, in a list or in @graph). */
    fun jsonLdRecipe(html: String): JSONObject? {
        val blocks = Regex("""(?is)<script[^>]+type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""").findAll(html)
        for (b in blocks) {
            val raw = b.groupValues[1].trim().removePrefix("<!--").removeSuffix("-->").trim()
            val value = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: continue
            find(value)?.let { return it }
        }
        return null
    }

    private fun isRecipeType(t: Any?): Boolean = when (t) {
        is String -> t.substringAfterLast('/').equals("Recipe", ignoreCase = true)
        is JSONArray -> (0 until t.length()).any { isRecipeType(t.opt(it)) }
        else -> false
    }

    private fun find(v: Any?): JSONObject? = when (v) {
        is JSONObject -> when {
            isRecipeType(v.opt("@type")) -> v
            else -> find(v.opt("@graph")) ?: find(v.opt("mainEntity")) ?: find(v.opt("mainEntityOfPage")?.takeIf { it is JSONObject })
        }
        is JSONArray -> (0 until v.length()).firstNotNullOfOrNull { find(v.opt(it)) }
        else -> null
    }

    fun fromJsonLd(o: JSONObject, url: String): Parsed = Parsed(
        title = text(o.opt("name")),
        author = names(o.opt("author")).ifEmpty { names(o.opt("creator")) }.joinToString(", "),
        published = text(o.opt("datePublished")).let(::isoDate),
        servings = servings(o.opt("recipeYield")),
        totalTime = (duration(text(o.opt("totalTime"))) ?: run {
            val p = minutes(text(o.opt("prepTime")))
            val c = minutes(text(o.opt("cookTime")))
            if (p == null && c == null) null else formatMinutes((p ?: 0) + (c ?: 0))
        }).orEmpty(),
        tags = (strings(o.opt("recipeCategory")) + strings(o.opt("recipeCuisine")))
            .flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotEmpty() && it.length < 30 }
            .distinctBy { it.lowercase() }.take(4),
        ingredients = strings(o.opt("recipeIngredient")).ifEmpty { strings(o.opt("ingredients")) }
            .map(HtmlText::inline).filter { it.isNotEmpty() },
        steps = instructions(o.opt("recipeInstructions")),
        notes = HtmlText.inline(text(o.opt("description"))),
        imageUrls = images(o.opt("image")).map { HtmlText.resolve(url, it) },
    )

    private fun text(v: Any?): String = when (v) {
        null, JSONObject.NULL -> ""
        is String -> HtmlText.inline(v)
        is Number -> v.toString()
        is JSONArray -> if (v.length() > 0) text(v.opt(0)) else ""
        is JSONObject -> text(v.opt("name") ?: v.opt("text") ?: v.opt("@value"))
        else -> v.toString()
    }

    private fun strings(v: Any?): List<String> = when (v) {
        null, JSONObject.NULL -> emptyList()
        is JSONArray -> (0 until v.length()).map { text(v.opt(it)) }.filter { it.isNotEmpty() }
        else -> listOf(text(v)).filter { it.isNotEmpty() }
    }

    private fun names(v: Any?): List<String> = strings(v)

    private fun images(v: Any?): List<String> = when (v) {
        null, JSONObject.NULL -> emptyList()
        is String -> listOf(v)
        is JSONArray -> (0 until v.length()).flatMap { images(v.opt(it)) }
        is JSONObject -> listOfNotNull((v.opt("url") ?: v.opt("contentUrl"))?.toString())
        else -> emptyList()
    }.filter { it.isNotBlank() }.distinct()

    private fun servings(v: Any?): String {
        val all = strings(v)
        // Sites often give ["4", "4 servings"]: take the most descriptive one.
        return all.maxByOrNull { it.length }.orEmpty()
    }

    /** recipeInstructions: a string, a list of strings or HowToSteps, or HowToSections of those. */
    private fun instructions(v: Any?): List<String> = when (v) {
        null, JSONObject.NULL -> emptyList()
        is String -> RecipeText.splitSteps(HtmlText.pageText(v.replace("\\n", "\n")))
        is JSONArray -> (0 until v.length()).flatMap { instructions(v.opt(it)) }
        is JSONObject -> {
            val items = v.opt("itemListElement")
            if (items != null) {
                val name = text(v.opt("name"))
                val inner = instructions(items)
                if (isType(v, "HowToSection") && name.isNotEmpty() && inner.isNotEmpty()) listOf("$name:") + inner else inner
            } else {
                listOf(text(v.opt("text") ?: v.opt("name"))).filter { it.isNotEmpty() }
            }
        }
        else -> emptyList()
    }

    private fun isType(o: JSONObject, type: String) = o.optString("@type").substringAfterLast('/') == type

    /** "2024-03-03T10:00:00+00:00" → "2024-03-03". */
    fun isoDate(s: String): String? = Regex("""^(\d{4})(?:-(\d{2}))?(?:-(\d{2}))?""").find(s.trim())?.let { m ->
        listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3]).filter { it.isNotEmpty() }.joinToString("-")
    }

    /** ISO 8601 duration ("PT1H15M") → minutes. */
    fun minutes(iso: String): Int? {
        val m = Regex("""^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""", RegexOption.IGNORE_CASE).find(iso.trim()) ?: return null
        val (d, h, min) = (1..3).map { m.groupValues[it].toIntOrNull() ?: 0 }
        val total = d * 1440 + h * 60 + min
        return total.takeIf { it > 0 }
    }

    fun duration(iso: String): String? = minutes(iso)?.let(::formatMinutes)

    fun formatMinutes(total: Int): String = when {
        total < 60 -> "$total min"
        total % 60 == 0 -> "${total / 60} h"
        else -> "${total / 60} h ${total % 60} min"
    }
}
