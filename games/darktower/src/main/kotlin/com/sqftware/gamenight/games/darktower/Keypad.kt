package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare

/** How many keys are in a row, and how many rows there are. */
private const val ACROSS = 3
private const val DOWN = 4

private fun placeOf(key: Int) = with(PrintedBoard.TOWERPAD) { (columns / ACROSS to rows / DOWN).let { (wide, tall) -> bare(key % ACROSS * wide, key / ACROSS * tall, wide, tall) } }

/** The tower's keys as they are [printed]. */
internal enum class Keypad(private val printed: String) {
    YES("Yes/Buy"),
    REPEAT("Repeat"),
    NO("No/End"),
    HAGGLE("Haggle"),
    BAZAAR("Bazaar"),
    CLEAR("Clear"),
    TOMB("Tomb/Ruin"),
    MOVE("Move"),
    SANCTUARY("Sanctuary/Citadel"),
    DARKTOWER("Dark Tower"),
    FRONTIER("Frontier"),
    INVENTORY("Inventory"),
    ;

    private val id = PileId(printed)
    private val token = Token(TokenSheet.TOWERKEYS.picture(ordinal), printed)

    /** Its place on the tower, where it is dark and nothing to a screen reader. */
    val pile = PileView(id, "", PileLayout.STACK, emptyList(), placeOf(ordinal), kind = PieceKind.PANEL)

    /** It lit there, to say [word]. */
    fun says(word: String) = Move.Say(word, listOf(id), token = token)

    companion object {
        /** The one for a [place], by itself. */
        fun of(place: Place) = Move.Say(place.key, token = entries.first { place.key in it.printed.split('/') }.token)
    }
}
