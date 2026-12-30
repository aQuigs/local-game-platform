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

/** [names] as a sentence lists them: Ann, Bea, and Cy. */
fun allOf(names: List<String>): String = names.listed("and")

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

/** Who the table waits on, and that they have just been nudged, if all of them have. */
@Composable
internal fun TableUi.waitingWords(): String {
    val waitedOn = seats.filter { it.toAct }

    return if (waitedOn.isNotEmpty() && waitedOn.all { it.seat in nudged }) stringResource(R.string.table_nudged, named(waitedOn)) else waitingWords(waitedOn)
}

@Composable
private fun named(seats: List<SeatUi>): String = if (seats.size > MOST_NAMED) pluralStringResource(R.plurals.home_players_just, seats.size, seats.size) else seats.joinToString { it.name }

@Composable
fun waitingWords(seats: List<SeatUi>): String {
    val (away, slow) = seats.partition { it.away }
    val names = allOf(away.map { it.name })

    return listOfNotNull(
        if (away.isEmpty()) null else pluralStringResource(R.plurals.table_offline, away.size, names),
        if (slow.isEmpty()) null else stringResource(R.string.table_waiting_on, named(slow)),
    ).joinToString(". ")
}
