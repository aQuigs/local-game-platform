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

    /** A round clock, with the seconds that are left of the table's timer on it in place of any words. */
    CLOCK,

    /** Tiles of a puzzle board: one that this puzzle has no use for, one for a letter, and one where a letter is about to be turned. */
    SPARE_TILE,
    LETTER_TILE,
    LIT_TILE,

    /** A lit strip that says what is beside it. */
    CAPTION,

    /** A screen in a wall of them, with words on it, or what stands out from those, as a price. */
    SCREEN,
    PRICE,

    /** A strip of light, which shrinks to its middle as the table's timer runs out. */
    LIGHT,

    /** Dark with a point at each end: a question, and an answer after its letter, which is lit once it is final, or in another color if it is right. */
    QUESTION,
    ANSWER,
    FINAL_ANSWER,
    RIGHT_ANSWER,

    /** As long, with a sum between two lights. */
    WINNINGS,

    /** A line of a list, with what leads up to its words at the other end: one that is safe is white, and the one it has come to is lit. */
    RUNG,
    SAFE_RUNG,
    LIT_RUNG,

    /** Of a chart, as tall as its place. */
    BAR,

    /** Ovals to ask for help with: one for its words, and those with people and a telephone on them. */
    HELP,
    AUDIENCE,
    PHONE,

    /** Red, over what is used up. */
    CROSS,

    /** Blue glass with a number in an oval, and the same once it has turned to what leads up to nothing else, and a brighter piece of it for a count. */
    SLOT,
    OPEN_SLOT,
    COUNT,

    /** Amber and set with light bulbs, around what is in front of it. */
    FRAME,

    /** A red sign for something that went wrong, lit up. */
    STRIKE,

    /** A shiny gold ball on a clear tube, and one that stands open, with its words on a yellow disc in it or across a red one. */
    BALL,
    YELLOW_BALL,
    RED_BALL,

    /** An oval of silver with a name on it. */
    PLATE,

    /** A shallow red dish, seen from its side. */
    DISH,

    /** The stage, lit up for what may be won, and the doors it is behind until then. */
    STAGE,
    DOORS,

    /** The front of a lectern, with what its player says in lit numbers on its screen. */
    RED_LECTERN,
    GREEN_LECTERN,
    GOLD_LECTERN,
    BLUE_LECTERN,

    /** A price tag of yellow card, with a hole for its string. */
    TAG,

    /** The front of a shelf, where something stands to be bought. */
    SHELF,

    /** The chip of a [ChipDrop], held where it can be let go. */
    CHIP,

    /** A black screen, and one that is lit up in a color. */
    DARK_SCREEN,
    GREEN_SCREEN,
    RED_SCREEN,
    YELLOW_SCREEN,

    /** A thumbprint in green lines, and one in black lines, for a screen to show through. */
    PRINT,
    DARK_PRINT,

    /** A wooden trapdoor with words painted on it. */
    TRAPDOOR,

    /** A black notebook that is closed, and a page of one. */
    JOURNAL,
    PAGE,

    /** Of a [PrintedBoard.DISC], with a word behind its glass. */
    WINDOW,

    /** A button as large as a hand, which lights up each time that the table's timer ticks. */
    TIMER,

    /** Of a timer that is wound up by hand: it turns as the table's runs, for a minute, and otherwise stands at as many seconds as its words say. */
    DIAL,

    /** Of a [PrintedBoard.HORSE_RACING]: the name of a horse in its row, and what a bet pays. */
    ENTRY,
    ODDS,

    /** Strips of tape in gold and in blue, written on with a marker. */
    GOLD_TAPE,
    BLUE_TAPE,

    /** Digits that count the seconds, which make no sound. */
    STOPWATCH,

    /** Cream paper with torn edges, the same in amber once it is picked, and as bright as if a lamp were behind it. */
    TORN_PAPER,
    PICKED_PAPER,
    LIT_PAPER,
}

/** This as a pile at [place], which [label] names for whoever cannot see it. */
fun Panel.at(place: PilePlace.Cell, id: PileId, label: String = "", isFaded: Boolean = false) =
    PileView(id, label, PileLayout.STACK, listOf(this), place, kind = PieceKind.PANEL, faded = if (isFaded) setOf(0) else emptySet())
