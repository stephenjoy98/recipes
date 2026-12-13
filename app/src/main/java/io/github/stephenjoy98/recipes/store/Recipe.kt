package io.github.stephenjoy98.recipes.store

import org.json.JSONArray
import org.json.JSONObject

/** Where a recipe came from. */
enum class SourceKind { LINK, PHOTOS, PDF, TEXT, TYPED }

/**
 * One recipe. [pictures] and [originals] name files in the recipe's own folder (see [RecipeStore.filesDir]); the
 * first picture is the cover. A file can be both a picture and part of the original (a screenshot, say).
 */
data class Recipe(
    val id: String,
    val title: String = "",
    val author: String = "",
    /** When the recipe was published, as yyyy-MM-dd (or just yyyy-MM / yyyy), if known. */
    val published: String? = null,
    val savedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = savedAt,
    val sourceUrl: String? = null,
    val sourceKind: SourceKind = SourceKind.TYPED,
    /** "4", "4 to 6", "12 muffins": as written. */
    val servings: String = "",
    val totalTime: String = "",
    val tags: List<String> = emptyList(),
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val notes: String = "",
    val favourite: Boolean = false,
    val pictures: List<String> = emptyList(),
    val originals: List<String> = emptyList(),
) {
    val cover: String? get() = pictures.firstOrNull()

    /** Every file the recipe uses, once. */
    val files: List<String> get() = (pictures + originals).distinct()

    /** Host of the source link without "www.", for cards and the recipe page. */
    val sourceHost: String?
        get() = sourceUrl?.let { Regex("""^[a-z]+://(?:www\.)?([^/?#:]+)""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }

    fun toJson(): JSONObject = JSONObject()
        .put("v", 1)
        .put("id", id)
        .put("title", title)
        .put("author", author)
        .put("published", published ?: JSONObject.NULL)
        .put("savedAt", savedAt)
        .put("updatedAt", updatedAt)
        .put("sourceUrl", sourceUrl ?: JSONObject.NULL)
        .put("sourceKind", sourceKind.name)
        .put("servings", servings)
        .put("totalTime", totalTime)
        .put("tags", JSONArray(tags))
        .put("ingredients", JSONArray(ingredients))
        .put("steps", JSONArray(steps))
        .put("notes", notes)
        .put("favourite", favourite)
        .put("pictures", JSONArray(pictures))
        .put("originals", JSONArray(originals))

    companion object {
        fun fromJson(o: JSONObject): Recipe = Recipe(
            id = o.getString("id"),
            title = o.optString("title"),
            author = o.optString("author"),
            published = o.optStringOrNull("published"),
            savedAt = o.optLong("savedAt"),
            updatedAt = o.optLong("updatedAt", o.optLong("savedAt")),
            sourceUrl = o.optStringOrNull("sourceUrl"),
            sourceKind = SourceKind.entries.firstOrNull { it.name == o.optString("sourceKind") } ?: SourceKind.TYPED,
            servings = o.optString("servings"),
            totalTime = o.optString("totalTime"),
            tags = o.optStrings("tags"),
            ingredients = o.optStrings("ingredients"),
            steps = o.optStrings("steps"),
            notes = o.optString("notes"),
            favourite = o.optBoolean("favourite"),
            pictures = o.optStrings("pictures"),
            originals = o.optStrings("originals"),
        )

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key)) null else optString(key).ifEmpty { null }

        private fun JSONObject.optStrings(key: String): List<String> {
            val a = optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotEmpty() }
        }
    }
}
