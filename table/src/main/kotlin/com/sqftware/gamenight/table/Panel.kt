package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Part of the set of a game show, which takes up all of its place on a [PrintedBoard.STUDIO]: the [words] on it, after what may [lead] up to
 * them in smaller print. With neither it is blank.
 */
@Serializable
@SerialName("panel")
data class Panel(val make: PanelMake, val words: String = "", val lead: String = "") : Piece

/** What a panel is made of, and how it is lit and lettered. */
enum class PanelMake {
    /** Words straight on the set. */
    PLAIN,

    /** A silver briefcase with its number on it, and one that stands open with a card in its lid. */
    CASE,
    OPEN_CASE,

    /** A gold bar with a sum on it, whose sign is at its other end. */
    SUM,
}

/** This as a pile at [place], which [label] names for whoever cannot see it. */
fun Panel.at(place: PilePlace.Cell, id: PileId, label: String = "", isFaded: Boolean = false) =
    PileView(id, label, PileLayout.STACK, listOf(this), place, kind = PieceKind.PANEL, faded = if (isFaded) setOf(0) else emptySet())
