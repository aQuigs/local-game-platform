package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/** What a line of a list [asks] for, which may be the name of someone or something, or a title. */
@Serializable
data class Category(val asks: String, val isName: Boolean = false) {
    companion object {
        const val PER_LIST = 12

        private const val NAME = "*"

        /** Written for this game: lists of twelve, with a blank line after each, where a star marks what asks for a name or a title. */
        val lists: List<List<Category>> by lazy {
            stock("scattergories/lists.txt").filter { it.isNotBlank() }.map { Category(it.removePrefix(NAME), it.startsWith(NAME)) }.chunked(PER_LIST)
        }
    }
}
