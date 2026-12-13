package io.github.stephenjoy98.recipes.imports

/** What an importer found: any field may be empty. Plain data so the parsers can be tested off the phone. */
data class Parsed(
    val title: String = "",
    val author: String = "",
    /** yyyy-MM-dd (or yyyy-MM, yyyy). */
    val published: String? = null,
    val servings: String = "",
    val totalTime: String = "",
    val tags: List<String> = emptyList(),
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val notes: String = "",
    val imageUrls: List<String> = emptyList(),
) {
    /** Whether it looks like a recipe: something to cook with and something to do. */
    val isRecipe: Boolean get() = ingredients.isNotEmpty() || steps.isNotEmpty()

    /** Fills empty fields from [other]. */
    fun orElse(other: Parsed) = Parsed(
        title = title.ifBlank { other.title },
        author = author.ifBlank { other.author },
        published = published ?: other.published,
        servings = servings.ifBlank { other.servings },
        totalTime = totalTime.ifBlank { other.totalTime },
        tags = tags.ifEmpty { other.tags },
        ingredients = ingredients.ifEmpty { other.ingredients },
        steps = steps.ifEmpty { other.steps },
        notes = notes.ifBlank { other.notes },
        imageUrls = (imageUrls + other.imageUrls).distinct(),
    )
}
