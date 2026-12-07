package com.sqftware.gamenight

import android.content.res.Resources
import com.sqftware.gamenight.platform.OpenTable

/**
 * What a table and its host go by in a sentence, decided here for everything that names one. [startingTable] and
 * [startingHost] are the same where they start a sentence.
 */
class TableWords(val table: String, val host: String, val startingTable: String = table, val startingHost: String = host)

fun Resources.wordsFor(table: OpenTable): TableWords {
    table.sign?.let { return TableWords(getString(R.string.table_of, it.host), it.host) }

    val place = getString(R.string.table_at, table.id)
    val host = getString(R.string.table_at_host)

    // Only the app's own words take the capital a sentence starts with. A name stays as its player wrote it
    return TableWords(place, host, place.replaceFirstChar(Char::titlecase), host.replaceFirstChar(Char::titlecase))
}
