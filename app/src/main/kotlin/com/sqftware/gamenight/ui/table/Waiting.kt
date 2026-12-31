package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.listed

// More names than that would take lines of their own, and nobody reads them
private const val MOST_NAMED = 6

/** What no move at the table can mend, or a result put aside, with a [wayOut]. With no [words] of its own, the table's usual ones say it. */
class Holdup(val words: String?, val wayOut: String, val onWayOut: () -> Unit)

/** [names] as a sentence lists them: Ann, Bea, and Cy. Of more than [most], it says half as many and how many others there are. */
fun allOf(names: List<String>, most: Int = MOST_NAMED): String {
    val said = if (names.size > most) names.take(most / 2) + "${names.size - most / 2} others" else names

    return said.listed("and")
}

/** How a result names this [place], counted from none: 1st, 2nd. */
internal fun nth(place: Int): String {
    val count = place + 1
    val ending = if (count % 100 in 11..13) "th" else when (count % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }

    return "$count$ending"
}

/** What holds the table up, or nothing if nothing does. */
@Composable
internal fun TableUi.holdupWords(): String = holdup?.words ?: waitingWords(seats.filter { it.toAct && it.away })

/** That the table waits on [seats], or that they [areNudged]. */
@Composable
fun waitingWords(seats: List<SeatUi>, areNudged: Boolean = false): String {
    val (away, slow) = seats.partition { it.away }
    val names = allOf(away.map { it.name })
    val waiting = if (areNudged) R.string.table_nudged else R.string.table_waiting_on

    return listOfNotNull(
        if (away.isEmpty()) null else pluralStringResource(R.plurals.table_offline, away.size, names),
        when {
            slow.isEmpty() -> null
            slow.size > MOST_NAMED -> stringResource(waiting, pluralStringResource(R.plurals.home_players_just, slow.size, slow.size))
            else -> stringResource(waiting, slow.joinToString { it.name })
        },
    ).joinToString(". ")
}
