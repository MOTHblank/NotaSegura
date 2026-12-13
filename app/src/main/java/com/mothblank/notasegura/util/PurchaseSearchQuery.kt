package com.mothblank.notasegura.util

/** Converts user text into literal FTS4 prefix terms, never raw MATCH syntax. */
object PurchaseSearchQuery {
    private val token = Regex("""[\p{L}\p{N}\p{M}]+""")

    fun toMatchQuery(input: String): String? {
        if (input.isBlank()) return null
        val terms = token.findAll(input).map { it.value }.filter {
            it.any { char -> char.isLetterOrDigit() }
        }.toList()
        // An empty quoted phrase is valid FTS4 syntax and matches no records.
        return if (terms.isEmpty()) "\"\"" else terms.joinToString(" ") { "\"$it*\"" }
    }
}
