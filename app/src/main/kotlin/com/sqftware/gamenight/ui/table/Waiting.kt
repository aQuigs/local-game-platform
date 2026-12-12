package com.sqftware.gamenight.ui.table

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R

/** What no move at the table can mend, or a result put aside, with a [wayOut]. With no [words] of its own, the table's usual ones say it. */
class Holdup(val words: String?, val wayOut: String, val onWayOut: () -> Unit)

@Composable
fun waitingWords(seats: List<SeatUi>): String {
    val (away, slow) = seats.partition { it.away }
    val names = ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(away.map { it.name })

    return listOfNotNull(
        if (away.isEmpty()) null else pluralStringResource(R.plurals.table_offline, away.size, names),
        if (slow.isEmpty()) null else stringResource(R.string.table_waiting_on, slow.joinToString { it.name }),
    ).joinToString(". ")
}
