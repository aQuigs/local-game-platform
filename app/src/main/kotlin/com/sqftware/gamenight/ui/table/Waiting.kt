package com.sqftware.gamenight.ui.table

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R

/**
 * What holds a table up that no move at it can mend: the [words] for it, if they are not those the table has anyway, and
 * a [wayOut] for the player here to take.
 */
class Holdup(val words: String?, val wayOut: String, val onWayOut: () -> Unit)

/** Whom a table is waiting on, telling the [seats] that may be a while from those that have only to move. */
@Composable
fun waitingWords(seats: List<SeatUi>): String {
    val (away, slow) = seats.partition { it.away }
    val lost = ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(away.map { it.name })
    val slowly = slow.joinToString { it.name }

    return when {
        away.isEmpty() -> stringResource(R.string.table_waiting_on, slowly)
        slow.isEmpty() -> stringResource(R.string.table_lost, lost)
        else -> stringResource(R.string.table_lost_and_waiting, lost, slowly)
    }
}
