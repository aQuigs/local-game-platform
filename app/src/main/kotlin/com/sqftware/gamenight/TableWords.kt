package com.sqftware.gamenight

import android.content.res.Resources
import com.sqftware.gamenight.platform.Sign

/**
 * What a table and its host go by in a sentence, decided here for everything that names one. A table found nearby goes
 * by its host's name. One reached by typing where it is has only that to go by until its host answers, and a place is
 * not a person: it is "the table at" the place, and its host is "the host". [startingTable] and [startingHost] are the
 * same where they start a sentence.
 */
class TableWords(val table: String, val host: String, val startingTable: String = table, val startingHost: String = host)

/** A sign with no game is one nobody has answered for yet: it holds where its table was looked for, and no name. */
fun Resources.wordsFor(sign: Sign): TableWords {
    if (sign.game.isNotEmpty()) {
        return TableWords(getString(R.string.table_of, sign.host), sign.host)
    }

    val table = getString(R.string.table_at, sign.host)
    val host = getString(R.string.table_at_host)

    // Only the app's own words take the capital a sentence starts with. A name stays as its player wrote it
    return TableWords(table, host, table.replaceFirstChar(Char::titlecase), host.replaceFirstChar(Char::titlecase))
}
