package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.bare

/** Where everything lies on the cabinet of any [Slot], as tools/slots.html draws it, but for the keys of its own. */
internal object Cabinet {
    val screenCell = bare(4, 34, 232, 146)

    /** Only its player's own, for nobody to look at a large one of somebody else's. */
    fun screen(seat: Seat) = PileId("screen", seat)

    fun machine(at: Int) = PileId("machine${at + 1}")
    fun name(at: Int) = PileId("name${at + 1}")

    // Under the deck, for all machines side by side
    private const val STRIP = 284
    private const val WIDE = 240
    private const val TALL = 62
    private const val NAME = 10

    /** Where each of so many [machines] stands, and its name under it, as large as they can be. */
    fun cells(machines: Int): List<Pair<PilePlace.Cell, PilePlace.Cell>> {
        val (across, wide) = (1..machines).map { across ->
            val rows = (machines + across - 1) / across

            across to minOf(WIDE / across, (TALL / rows - NAME) * screenCell.columns / screenCell.rows)
        }.maxBy { (_, wide) -> wide }
        val tall = wide * screenCell.rows / screenCell.columns

        return List(machines) { at ->
            val inRow = minOf(across, machines - at / across * across)
            val left = (WIDE - inRow * WIDE / across) / 2 + at % across * WIDE / across + (WIDE / across - wide) / 2
            val top = STRIP + at / across * (tall + NAME)

            bare(left + 1, top, wide - 2, tall) to bare(left + 1, top + tall, wide - 2, NAME)
        }
    }

    /** The keys that are printed on the deck of [slot], where one does nothing until it can be pressed, but for the one that a machine is [set] to. */
    fun deck(slot: Slot, set: Key): List<PileView> = slot.deck.entries.groupBy { (_, key) -> key.cell }.map { (cell, keys) ->
        val lit = keys.firstNotNullOfOrNull { (key, printed) -> printed.lit?.takeIf { key == set }?.let { Token(it, printed.word) } }

        PileView(id(cell), if (lit == null) "" else "Your bet", PileLayout.STACK, listOfNotNull(lit), cell, kind = PieceKind.KEY)
    }

    /** To press [key] of [slot] on the deck or on the screen of [seat]. */
    fun press(slot: Slot, key: Key, seat: Seat): Move =
        slot.deck[key]?.run { Move.Say(word, listOf(id(cell)), token = Token(picture, word)) } ?: Move.PointAt(screen(seat), 0)

    private fun id(key: PilePlace.Cell) = PileId("key${key.column}.${key.row}")
}
