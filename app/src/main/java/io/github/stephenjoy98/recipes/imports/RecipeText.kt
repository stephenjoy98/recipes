package io.github.stephenjoy98.recipes.imports

/**
 * Turns loose text (from a photo, screenshot, PDF or a web page without recipe data) into a recipe: the title,
 * ingredients and steps by their headings ("Ingredients", "Method", "Directions"…), servings and times by their
 * words. When there are no headings, short lines that start with an amount are taken as ingredients and the
 * rest as steps. Whatever it gets wrong is fixed on the review screen before saving.
 */
object RecipeText {
    private enum class Section { NONE, INGREDIENTS, STEPS, NOTES, SKIP }

    private val INGREDIENT_HEADING = Regex(
        """^(?:ingredients?|ingredient list|what you(?:'|’)?ll need|you(?:'|’)?ll need|you will need|shopping list)\b.{0,30}$""",
        RegexOption.IGNORE_CASE,
    )
    private val STEP_HEADING = Regex(
        """^(?:method|directions?|instructions?|steps|preparation|how to make(?: it)?|procedure|to make|cooking instructions|make it)\b.{0,30}$""",
        RegexOption.IGNORE_CASE,
    )
    private val NOTES_HEADING = Regex("""^(?:notes?|tips?|recipe notes?|cook(?:'|’)?s notes?|variations?)\b.{0,20}$""", RegexOption.IGNORE_CASE)
    private val SKIP_HEADING = Regex(
        """^(?:nutrition(?:al)?(?: info(?:rmation)?| facts)?|comments?|reviews?|related recipes|you may also like|share this|equipment)\b.{0,30}$""",
        RegexOption.IGNORE_CASE,
    )
    private val SERVINGS = Regex("""\b(?:serves|servings?|yield|yields|makes|portions?)\s*[:\-]?\s*(\d[^\n.;|·•,(]{0,24})""", RegexOption.IGNORE_CASE)
    private val TOTAL_TIME = Regex("""\b(?:total(?: time)?|ready in)\s*[:\-]?\s*(\d[^\n;|]{0,20}?(?:min(?:ute)?s?|hours?|hrs?|h)\b)""", RegexOption.IGNORE_CASE)
    private val PREP = Regex("""\bprep(?:aration)?(?: time)?\s*[:\-]?\s*(\d[^\n;|]{0,20}?(?:min(?:ute)?s?|hours?|hrs?|h)\b)""", RegexOption.IGNORE_CASE)
    private val COOK = Regex("""\bcook(?:ing)?(?: time)?\s*[:\-]?\s*(\d[^\n;|]{0,20}?(?:min(?:ute)?s?|hours?|hrs?|h)\b)""", RegexOption.IGNORE_CASE)
    private val BY_LINE = Regex("""^(?:by|recipe by|from|author)\s*[:\-]?\s+(.{2,60})$""", RegexOption.IGNORE_CASE)

    /** An amount at the start: 2, 1/2, 1 ½, ½, 2-3, 0.5. */
    private val AMOUNT = Regex("""^(?:\d+(?:[.,]\d+)?(?:\s*/\s*\d+)?|[½⅓⅔¼¾⅛⅜⅝⅞⅕⅖⅗⅘⅙⅚])""")
    private val UNIT_WORD = Regex(
        """\b(?:cups?|tbsps?|tsps?|tablespoons?|teaspoons?|g|grams?|kg|ml|l|litres?|liters?|oz|ounces?|lbs?|pounds?|pinch|handful|cloves?|cans?|tins?|bunch|sticks?|slices?|sprigs?|pieces?|packets?|dash)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val BULLET = Regex("""^\s*(?:[•·\-–—*▪●○◦✓☐□]|\[\s?]|\(\s?\))\s*""")
    private val NUMBERED = Regex("""^\s*(?:step\s*)?(\d{1,2})\s*[.):\-]\s*|^\s*step\s*(\d{1,2})\s*""", RegexOption.IGNORE_CASE)

    fun parse(text: String): Parsed {
        val lines = text.replace("\r", "").lines().map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return Parsed()

        val servings = SERVINGS.find(text)?.groupValues?.get(1)?.trim()?.trimEnd(',', ')')?.trim().orEmpty()
        val total = TOTAL_TIME.find(text)?.groupValues?.get(1)?.trim()
            ?: run {
                val p = PREP.find(text)?.groupValues?.get(1)?.let(::toMinutes)
                val c = COOK.find(text)?.groupValues?.get(1)?.let(::toMinutes)
                if (p == null && c == null) null else WebRecipe.formatMinutes((p ?: 0) + (c ?: 0))
            }
        val author = lines.take(12).firstNotNullOfOrNull { BY_LINE.find(it)?.groupValues?.get(1)?.trim() }.orEmpty()

        val ingredients = mutableListOf<String>()
        val steps = mutableListOf<String>()
        val notes = mutableListOf<String>()
        val before = mutableListOf<String>()
        var section = Section.NONE
        var sawHeading = false
        for (line in lines) {
            val bare = line.trimEnd(':').trim()
            val heading = when {
                bare.length <= 40 && INGREDIENT_HEADING.matches(bare) -> Section.INGREDIENTS
                bare.length <= 40 && STEP_HEADING.matches(bare) -> Section.STEPS
                bare.length <= 30 && NOTES_HEADING.matches(bare) -> Section.NOTES
                bare.length <= 40 && SKIP_HEADING.matches(bare) -> Section.SKIP
                else -> null
            }
            if (heading != null) {
                section = heading
                sawHeading = true
                continue
            }
            when (section) {
                Section.NONE -> before += line
                Section.INGREDIENTS -> ingredients += line
                Section.STEPS -> steps += line
                Section.NOTES -> notes += line
                Section.SKIP -> {}
            }
        }

        var titleSource = before
        if (!sawHeading || (ingredients.isEmpty() && steps.isEmpty())) {
            // No headings: amounts make ingredients; numbered or long lines make steps.
            ingredients.clear(); steps.clear()
            val rest = mutableListOf<String>()
            for (line in lines) {
                when {
                    looksLikeIngredient(line) -> ingredients += line
                    NUMBERED.containsMatchIn(line) || line.length > 60 -> steps += line
                    else -> rest += line
                }
            }
            titleSource = rest
        }

        val title = titleSource.firstOrNull { isTitleLike(it) }.orEmpty()
        return Parsed(
            title = title,
            author = author,
            servings = servings,
            totalTime = total.orEmpty(),
            ingredients = ingredients.map(::cleanIngredient).filter { it.isNotEmpty() && !isMeta(it) },
            steps = joinSteps(steps.filter { !isMeta(it) }),
            notes = notes.joinToString("\n"),
        )
    }

    /** Splits a block of instructions into steps: by numbers if it has them, else by line. */
    fun splitSteps(text: String): List<String> = joinSteps(text.lines().map { it.trim() }.filter { it.isNotEmpty() })

    /**
     * Steps: numbered lines start a new step and following unnumbered lines continue it (OCR breaks lines in the
     * middle of sentences); without numbers, a line that doesn't end a sentence runs on into the next.
     */
    private fun joinSteps(lines: List<String>): List<String> {
        val numbered = lines.count { NUMBERED.containsMatchIn(it) } >= 2
        val out = mutableListOf<String>()
        for (raw in lines) {
            val isNew = NUMBERED.containsMatchIn(raw)
            val line = raw.replace(NUMBERED, "").replace(BULLET, "").trim()
            if (line.isEmpty()) continue
            val prev = out.lastOrNull()
            val continues = prev != null && if (numbered) !isNew else
                (!prev.trimEnd().endsWith('.') && !prev.trimEnd().endsWith('!') && !prev.endsWith(':') && line.first().isLowerCase())
            if (continues) out[out.lastIndex] = "$prev $line" else out += line
        }
        return out
    }

    private fun looksLikeIngredient(line: String): Boolean {
        val l = line.replace(BULLET, "")
        if (l.length > 80) return false
        if (NUMBERED.find(line)?.let { line.drop(it.value.length).length > 50 } == true) return false
        return AMOUNT.containsMatchIn(l) && (UNIT_WORD.containsMatchIn(l) || l.length < 45) || BULLET.containsMatchIn(line) && l.length < 60
    }

    private fun cleanIngredient(s: String) = s.replace(BULLET, "").trim()

    private fun isTitleLike(s: String): Boolean =
        s.length in 3..80 && !AMOUNT.containsMatchIn(s) && !SERVINGS.containsMatchIn(s) && !BY_LINE.matches(s) &&
            !TOTAL_TIME.containsMatchIn(s) && !PREP.containsMatchIn(s) && s.any { it.isLetter() } &&
            !s.startsWith("http") && !Regex("""^\d{1,2}:\d{2}""").containsMatchIn(s)

    /** Servings and time lines that sit inside a list. */
    private fun isMeta(s: String) = s.length < 40 && (SERVINGS.matches(s) || PREP.containsMatchIn(s) && s.length < 25)

    private fun toMinutes(s: String): Int? {
        val n = Regex("""(\d+(?:[.,]\d+)?)""").find(s)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() ?: return null
        return if (Regex("""\b(?:hours?|hrs?|h)\b""", RegexOption.IGNORE_CASE).containsMatchIn(s)) (n * 60).toInt() else n.toInt()
    }
}
