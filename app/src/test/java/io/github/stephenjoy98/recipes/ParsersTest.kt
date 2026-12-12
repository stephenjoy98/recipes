package io.github.stephenjoy98.recipes

import io.github.stephenjoy98.recipes.imports.HtmlText
import io.github.stephenjoy98.recipes.imports.RecipeText
import io.github.stephenjoy98.recipes.imports.WebRecipe
import io.github.stephenjoy98.recipes.store.Quantities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersTest {
    private val page = """
        <html><head><title>Tikka masala | Site</title>
        <meta property="og:image" content="/img/hero.jpg">
        <script type="application/ld+json">
        {"@context":"https://schema.org","@graph":[{"@type":"WebPage","name":"x"},
         {"@type":["Recipe"],"name":"Chicken tikka masala","author":[{"@type":"Person","name":"Nagi Maehashi"}],
          "datePublished":"2024-03-03T10:00:00+00:00","recipeYield":["4","4 servings"],"prepTime":"PT20M","cookTime":"PT25M",
          "recipeCategory":"Dinner","recipeCuisine":["Indian"],"image":[{"@type":"ImageObject","url":"https://x.com/a.jpg"}],
          "recipeIngredient":["800 g chicken thighs","1 cup plain yoghurt &amp; spices"],
          "recipeInstructions":[{"@type":"HowToSection","name":"Marinade","itemListElement":[{"@type":"HowToStep","text":"Mix the chicken."}]},
            {"@type":"HowToStep","text":"Cook it <b>well</b>."}]}]}
        </script></head><body><p>Hello</p></body></html>
    """.trimIndent()

    @Test fun jsonLd() {
        val r = WebRecipe.parse(page, "https://x.com/recipes/tikka")
        assertTrue(r.fromRecipeData)
        val p = r.parsed
        assertEquals("Chicken tikka masala", p.title)
        assertEquals("Nagi Maehashi", p.author)
        assertEquals("2024-03-03", p.published)
        assertEquals("4 servings", p.servings)
        assertEquals("45 min", p.totalTime)
        assertEquals(listOf("Dinner", "Indian"), p.tags)
        assertEquals(listOf("800 g chicken thighs", "1 cup plain yoghurt & spices"), p.ingredients)
        assertEquals(listOf("Marinade:", "Mix the chicken.", "Cook it well ."), p.steps)
        assertEquals(listOf("https://x.com/a.jpg", "https://x.com/img/hero.jpg"), p.imageUrls)
    }

    @Test fun pageWithoutData() {
        val html = "<html><head><title>Banana bread</title></head><body><nav>Home</nav><h1>Banana bread</h1>" +
            "<h2>Ingredients</h2><ul><li>3 ripe bananas</li><li>2 cups flour</li></ul>" +
            "<h2>Method</h2><ol><li>Mash the bananas.</li><li>Bake for 1 hour.</li></ol></body></html>"
        val r = WebRecipe.parse(html, "https://example.com/b")
        assertEquals(false, r.fromRecipeData)
        assertEquals("Banana bread", r.parsed.title)
        assertEquals(listOf("3 ripe bananas", "2 cups flour"), r.parsed.ingredients)
        assertEquals(listOf("Mash the bananas.", "Bake for 1 hour."), r.parsed.steps)
    }

    @Test fun ocrText() {
        val text = """
            Grandma's Banana Bread
            Serves 8 · Prep 15 min · Cook 1 hour
            Ingredients
            • 3 ripe bananas
            • 1 ½ cups flour
            • ½ tsp salt
            Method
            1. Heat the oven to 180°C and grease
            a loaf tin.
            2. Mash the bananas and mix everything.
            3. Bake for an hour.
            Notes
            Freezes well.
        """.trimIndent()
        val p = RecipeText.parse(text)
        assertEquals("Grandma's Banana Bread", p.title)
        assertEquals("8", p.servings)
        assertEquals("1 h 15 min", p.totalTime)
        assertEquals(listOf("3 ripe bananas", "1 ½ cups flour", "½ tsp salt"), p.ingredients)
        assertEquals(3, p.steps.size)
        assertEquals("Heat the oven to 180°C and grease a loaf tin.", p.steps[0])
        assertEquals("Freezes well.", p.notes)
    }

    @Test fun textWithoutHeadings() {
        val p = RecipeText.parse("Quick pancakes\n1 cup flour\n2 eggs\n1 cup milk\nWhisk everything together until smooth and leave it for ten minutes.\nCook in a hot pan.")
        assertEquals("Quick pancakes", p.title)
        assertEquals(listOf("1 cup flour", "2 eggs", "1 cup milk"), p.ingredients)
        assertTrue(p.steps.first().startsWith("Whisk"))
    }

    @Test fun quantities() {
        assertEquals("3 cups flour", Quantities.scale("1 ½ cups flour", 2.0))
        assertEquals("1 cup milk", Quantities.scale("½ cup milk", 2.0))
        assertEquals("400 g chicken", Quantities.scale("800 g chicken", 0.5))
        assertEquals("3-4 ½ eggs", Quantities.scale("2-3 eggs", 1.5))
        assertEquals("Salt to taste", Quantities.scale("Salt to taste", 3.0))
        assertEquals("¾ tsp salt", Quantities.scale("1/4 tsp salt", 3.0))
        assertEquals(4, Quantities.baseServings("4 to 6 people"))
    }

    @Test fun entities() {
        assertEquals("Mac & cheese ½", HtmlText.decode("Mac &amp; cheese &frac12;"))
        assertEquals("it’s", HtmlText.decode("it&#8217;s"))
    }
}
