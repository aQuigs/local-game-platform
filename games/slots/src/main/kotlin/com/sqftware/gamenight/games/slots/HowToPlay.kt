package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part

internal fun lessons(slot: Slot, buyIn: Int): List<Lesson> = listOf(
    Lesson("Have the most credits at the end. Everyone buys in for ${buyIn.dollars}, a dollar a credit, and spins a machine of their own whenever they like, so nobody waits for a turn and you can also play alone."),
    Lesson("Set your bet, then press Spin. Press Stop to stop the reels early, which changes nothing about where they stop.", title = "Spinning"),
) + slot.howToPlay { screen -> slot.shown(screen) } + listOf(
    Lesson("The small screens show every machine as it plays. Between spins, tap a free one to move to it. If someone else is on their way there too, one of you is drawn at random.", title = "Changing machines"),
    Lesson(
        "There is no last spin. You can cash out between spins, and buy back in while others still play. ${if (slot.smallestBet == 1) "With no credits left" else "With less than ${slot.smallestBet} credits"} you are out. The game ends when everyone has cashed out or is out.",
        title = "Cashing out",
    ),
)

/** The [screen] of its cabinet, looked at closely. */
private fun Slot.shown(screen: Prop): TableView = with(screenCell) {
    TableView(listOf(PileView(Cabinet.screen(Seat(0)), "Screen", PileLayout.STACK, listOf(screen), this, kind = PieceKind.PROP)), board = cabinet)
        .part(column until column + columns, row until row + rows)
}
