package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Part of the set of a show, which takes up all of its place on a [PrintedBoard.THEATER]: the [words] on it, after what may [lead] up to
 * them in smaller print. With neither it is blank.
 */
@Serializable
@SerialName("panel")
data class Panel(val make: PanelMake, val words: String = "", val lead: String = "") : Piece

/** What a panel is made of, and how it is lit and lettered. */
enum class PanelMake {
    /** Words straight on the set. */
    PLAIN,

    /** A round clock, with the seconds that are left of the table's timer on it in place of any words. */
    CLOCK,

    /** Strips of tape in gold and in blue, written on with a marker. */
    GOLD_TAPE,
    BLUE_TAPE,

    /** Cream paper with torn edges, the same in amber once it is picked, and as bright as if a lamp were behind it. */
    TORN_PAPER,
    PICKED_PAPER,
    LIT_PAPER,
}

/** This as a pile at [place], which [label] names for whoever cannot see it. */
fun Panel.at(place: PilePlace.Cell, id: PileId, label: String = "", isFaded: Boolean = false) =
    PileView(id, label, PileLayout.STACK, listOf(this), place, kind = PieceKind.PANEL, faded = if (isFaded) setOf(0) else emptySet())
