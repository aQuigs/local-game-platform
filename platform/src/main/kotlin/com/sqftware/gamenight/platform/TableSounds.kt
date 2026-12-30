package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView

/** So many dice sound like one that is rolled, and more like a handful. */
private const val A_FEW = 2

/** What may be heard at any table: a timer, markers, what becomes of pieces of most kinds, and what is told of, as a move refused. */
val ANYWHERE: List<Heard> = listOf(Cue.TICK, Cue.CHIPS_MOVED, Cue.COIN_MOVED, Cue.HANDFUL_TAKEN, Cue.PIECE_TAKEN, Cue.PIECE_TURNED, Cue.PIECE_DROPPED) +
    Sound.entries.map { it.cue }

/**
 * All that may be heard at this table by what is on it, its own first. `HeardAlikeTest` fails a game that is heard with anything else,
 * which may not be loaded by then, but for what a board plays itself as it is touched.
 */
val TableView.sounds: List<Heard> get() =
    (piles.map { it.kind }.distinct().flatMap { it.sounds } + ANYWHERE).distinct()

/** What pieces of this kind and their boards may be heard with. */
val PieceKind.sounds: List<Heard> get() = SOUNDINGS.getValue(this).all

/** What is heard as a piece comes to another pile, or so many [dice] are rolled. */
fun PieceKind.heard(dice: Int): Cue? = with(SOUNDINGS.getValue(this)) { if (dice > A_FEW) many else moved }

/** What a piece is heard as when it has [moved] to another pile, or when [many] are rolled, and what [else][others] a board of its kind may be heard with. */
private class Sounding(val moved: Cue?, val others: List<Heard> = emptyList(), val many: Cue? = moved) {
    val all: List<Heard> = listOfNotNull(moved, many) + others
}

// Worked out once, since every kind is asked of at every view
private val SOUNDINGS = PieceKind.entries.associateWith { it.sounding }

private fun board(vararg heard: Heard) = Sounding(moved = null, heard.toList())

private val PieceKind.sounding: Sounding get() = when (this) {
    PieceKind.CARD, PieceKind.PHRASE, PieceKind.STRIP -> Sounding(Cue.CARD_MOVED)
    PieceKind.CHECKER, PieceKind.MARK, PieceKind.CHESSMAN, PieceKind.BLOCK, PieceKind.PEG, PieceKind.TOKEN -> Sounding(Cue.CHECKER_MOVED)
    PieceKind.FLAP -> Sounding(Cue.FLAP_MOVED)
    PieceKind.DOMINO, PieceKind.MAHJONG_TILE, PieceKind.PANEL -> Sounding(Cue.TILE_MOVED)
    PieceKind.SPOON -> Sounding(Cue.COIN_MOVED)
    PieceKind.GEM -> Sounding(Cue.GEM_MOVED)
    PieceKind.MODEL -> Sounding(Cue.PIN_MOVED)
    PieceKind.PAPER, PieceKind.PAD, PieceKind.INK -> Sounding(Cue.PEN_USED)
    PieceKind.STONE -> Sounding(Cue.STONE_MOVED)
    PieceKind.MARBLE -> Sounding(Cue.MARBLE_MOVED)
    PieceKind.DIE -> Sounding(Cue.DIE_ROLLED, many = Cue.DICE_ROLLED)
    PieceKind.DESK -> board(Cue.PAPER_SLIDING)
    PieceKind.RING -> board(Cue.MARBLE_ROLLING, Cue.GLASS_CLICKED, Cue.BORDER_KNOCKED, Cue.MARBLES_PICKED_UP)
    PieceKind.LANE -> board(Cue.WEIGHT_SLIDING, Cue.WEIGHTS_MET, Cue.WEIGHT_FELL, Cue.DISC_SLIDING, Cue.DISCS_MET, Cue.DISC_FELL)
    PieceKind.POOL_TABLE -> board(Cue.CUE_STRUCK, Cue.RACK_SCATTERED, Cue.BALLS_CLICKED, Cue.CUSHION_HIT, Cue.BALL_POCKETED)
    PieceKind.POCKET_BOARD -> board(Cue.RING_STRUCK, Cue.RING_SLIDING, Cue.RINGS_MET, Cue.RIM_KNOCKED, Cue.RING_POCKETED)
}

val Sound.cue: Cue get() = when (this) {
    Sound.KNOCK -> Cue.KNOCK
    Sound.BUST -> Cue.BUST
    Sound.CHEER -> Cue.CHEER
    Sound.NIGHTFALL -> Cue.NIGHTFALL
    Sound.DAWN -> Cue.DAWN
    Sound.TIME_UP -> Cue.TIME_UP
    Sound.TWANG -> Cue.TWANG
    Sound.FLICK -> Cue.FLICK
    Sound.LAND -> Cue.LAND
    Sound.SHOT -> Cue.SHOT
}
