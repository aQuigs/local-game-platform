package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.ui.LocalWording
import kotlinx.coroutines.delay

private const val LAST_LOOK_MILLIS = 1_500L

/**
 * Who is to see a phone passed around, after [last] if anyone has yet: whom the table waits on, one at a time in turn. A
 * seat it still waits on keeps the phone, and so does the last to see it once the game is over.
 */
fun looker(last: Seat?, toAct: Set<Seat>): Seat? = when {
    toAct.isEmpty() || last in toAct -> last
    last == null -> toAct.minBy { it.index }
    else -> toAct.inTurnAfter(last).first()
}

/**
 * A phone passed between the seats of a game with hands. Each in turn has the [table] turned to them, with the other seats
 * looking on. It is turned a moment after the [last] one's move, time to see what came of it, or where several seats race to
 * move, to whoever wins a [Race].
 */
@Composable
fun PassedAround(
    players: List<Player>,
    links: List<SeatLink<CardMove, TableView>>,
    role: Role,
    last: Seat?,
    onLook: (Seat) -> Unit,
    table: @Composable (link: SeatLink<CardMove, TableView>, onlookers: List<SeatLink<CardMove, TableView>>) -> Unit,
) {
    val snapshots = links.associateWith { it.snapshots.collectAsState(initial = null).value ?: return }
    val link = links.firstOrNull { it.seat == last } ?: links.first()
    val now = snapshots.getValue(link)
    val next = looker(last, now.toAct)

    val racing = snapshots.filterValues { it.raced.isNotEmpty() }.keys.map { it.seat }
    var won by rememberSaveable(links, racing.isEmpty()) { mutableStateOf(false) }

    if (racing.size > 1 && !won) {
        val said = now.view.notice

        Race(players.filter { it.seat in racing }, said?.about(players.firstOrNull { it.seat == said.seat }?.name, LocalWording.current), role) {
            won = true
            onLook(it.seat)
        }
        return
    }

    LaunchedEffect(last, next) {
        if (next != null && next != last) {
            if (last != null) {
                delay(LAST_LOOK_MILLIS)
            }
            onLook(next)
        }
    }

    table(link, links - link)
}
