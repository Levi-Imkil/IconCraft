package com.iconcraft.studio.engine

object MonogramExtractor {
    private val words = Regex("[\\p{L}\\p{N}]+")
    private val digits = Regex("\\p{Nd}+")

    fun extract(label: String, customText: String? = null): String {
        if (!customText.isNullOrBlank()) return customText.trim().prefix(4)
        val matches = words.findAll(label).iterator()
        if (!matches.hasNext()) return "?"
        val first = matches.next().value
        val initial = first.codePointAt(0)
        if (Character.isDigit(initial)) return digits.find(first)!!.value.prefix(2)
        if (Character.UnicodeScript.of(initial) != Character.UnicodeScript.LATIN) {
            return first.prefix(1)
        }
        if (matches.hasNext()) {
            return (first.prefix(1) + matches.next().value.prefix(1)).uppercase()
        }
        return first.prefix(2).replaceFirstChar { it.uppercase() }
    }

    // Count Unicode code points so supplementary characters are never cut in half.
    private fun String.prefix(limit: Int): String =
        substring(0, offsetByCodePoints(0, minOf(limit, codePointCount(0, length))))
}
