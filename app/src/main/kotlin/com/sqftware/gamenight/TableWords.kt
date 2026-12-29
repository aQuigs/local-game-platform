package com.sqftware.gamenight

import android.content.res.Resources
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Stay

/** What a table and its host go by in a sentence, and where they start one. */
class TableWords(val table: String, val host: String, val startingTable: String = table, val startingHost: String = host)

/** What the phone tells its player that the app is still doing, out of sight. */
fun Resources.wordsFor(stay: Stay): String = when (stay) {
    Stay.Hosting -> getString(R.string.presence_hosting)
    is Stay.Visiting -> getString(R.string.presence_visiting, wordsFor(stay.table).table)
}

fun Resources.wordsFor(table: OpenTable): TableWords {
    table.sign?.let { return TableWords(getString(R.string.table_of, it.host), it.host) }

    val place = getString(R.string.table_at, table.id)
    val host = getString(R.string.table_at_host)

    // Only the app's own words take the capital a sentence starts with. A name stays as its player wrote it
    return TableWords(place, host, place.replaceFirstChar(Char::titlecase), host.replaceFirstChar(Char::titlecase))
}
