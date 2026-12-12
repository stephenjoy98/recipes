package io.github.stephenjoy98.recipes.store

import kotlin.math.abs
import kotlin.math.roundToInt

/** Scales the amounts in ingredient lines for the servings stepper: "1 ½ cups flour" × 2 → "3 cups flour". */
object Quantities {
    private val VULGAR = mapOf(
        '½' to 0.5, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '¼' to 0.25, '¾' to 0.75, '⅛' to 0.125, '⅜' to 0.375,
        '⅝' to 0.625, '⅞' to 0.875, '⅕' to 0.2, '⅖' to 0.4, '⅗' to 0.6, '⅘' to 0.8, '⅙' to 1.0 / 6, '⅚' to 5.0 / 6,
    )
    private const val V = "½⅓⅔¼¾⅛⅜⅝⅞⅕⅖⅗⅘⅙⅚"

    /** One amount: "1 1/2", "1½", "1 ½", "3/4", "½", "2.5", "2,5", "2". */
    private const val NUM = """(?:\d+\s*[$V]|\d+\s+\d+\s*/\s*\d+|\d+\s*/\s*\d+|\d+\s+[$V]|[$V]|\d+(?:[.,]\d+)?)"""
    private val LEADING = Regex("""^(\s*(?:[•·\-*]\s*)?)($NUM)(?:(\s*(?:-|–|to)\s*)($NUM))?""")

    fun parse(s: String): Double? {
        val t = s.trim()
        Regex("""^(\d+)\s*([$V])$""").matchEntire(t)?.let { return it.groupValues[1].toDouble() + VULGAR.getValue(it.groupValues[2][0]) }
        Regex("""^(\d+)\s+(\d+)\s*/\s*(\d+)$""").matchEntire(t)?.let {
            val d = it.groupValues[3].toDouble(); if (d == 0.0) return null
            return it.groupValues[1].toDouble() + it.groupValues[2].toDouble() / d
        }
        Regex("""^(\d+)\s*/\s*(\d+)$""").matchEntire(t)?.let {
            val d = it.groupValues[2].toDouble(); if (d == 0.0) return null
            return it.groupValues[1].toDouble() / d
        }
        if (t.length == 1 && t[0] in VULGAR) return VULGAR.getValue(t[0])
        return t.replace(',', '.').toDoubleOrNull()
    }

    /** "2", "1 ½", "⅓", "0.4": nice fractions where they fit, else one decimal. */
    fun format(x: Double): String {
        if (x <= 0) return "0"
        val whole = x.toInt()
        val frac = x - whole
        val nice = listOf(0.0 to "", 0.25 to "¼", 1.0 / 3 to "⅓", 0.5 to "½", 2.0 / 3 to "⅔", 0.75 to "¾", 1.0 to "", 0.125 to "⅛")
        val (value, sym) = nice.minBy { abs(it.first - frac) }
        if (abs(value - frac) < 0.03) {
            val w = if (value == 1.0) whole + 1 else whole
            return when {
                sym.isEmpty() -> "$w"
                w == 0 -> sym
                else -> "$w $sym"
            }
        }
        val r = (x * 10).roundToInt() / 10.0
        return if (r == r.toInt().toDouble()) r.toInt().toString() else r.toString()
    }

    /** The line with its leading amount (or range) multiplied by [factor]; unchanged if it has none. */
    fun scale(line: String, factor: Double): String {
        if (abs(factor - 1.0) < 1e-9) return line
        val m = LEADING.find(line) ?: return line
        val a = parse(m.groupValues[2]) ?: return line
        val first = format(a * factor)
        val range = m.groupValues[4].takeIf { it.isNotEmpty() }?.let { parse(it) }?.let { m.groupValues[3] + format(it * factor) }.orEmpty()
        return m.groupValues[1] + first + range + line.substring(m.range.last + 1)
    }

    /** The first whole number in a servings text ("4 to 6 people" → 4), or null. */
    fun baseServings(servings: String): Int? = Regex("""\d+""").find(servings)?.value?.toIntOrNull()?.takeIf { it in 1..200 }
}
