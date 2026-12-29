package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.ChipDrop
import com.sqftware.gamenight.table.Climb
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.LitSum
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Sleeper
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerTune

/** So many dice sound like one that is rolled, and more like a handful. */
private const val A_FEW = 2

/** What may be heard at any table: a timer, bets, what becomes of pieces of most kinds, and what is told of, as a move refused. */
val ANYWHERE: List<Heard> = listOf(Cue.TICK, Cue.CHIPS_MOVED, Cue.COIN_MOVED, Cue.HANDFUL_TAKEN, Cue.PIECE_TAKEN, Cue.PIECE_TURNED, Cue.PIECE_DROPPED) +
    Sound.entries.map { it.cue }

/**
 * All that may be heard at this table by what is on it, its own first. `HeardAlikeTest` fails a game that is heard with anything else,
 * which may not be loaded by then, but for what a board plays itself as it is touched.
 */
val TableView.sounds: List<Heard> get() =
    (piles.map { it.kind }.distinct().flatMap { it.sounds } + piles.flatMap { it.pieces }.filterIsInstance<Prop>().flatMap { it.sounds } + ANYWHERE).distinct()

/** What pieces of this kind and their boards may be heard with, but for a prop. */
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
    PieceKind.CARD, PieceKind.WIDE_CARD, PieceKind.DEED, PieceKind.HEADSHOT, PieceKind.PHRASE, PieceKind.SLIP, PieceKind.STRIP, PieceKind.WORD_CARD, PieceKind.PICTURE_CARD, PieceKind.BADGE -> Sounding(Cue.CARD_MOVED)
    PieceKind.CHECKER, PieceKind.MARK, PieceKind.CHESSMAN, PieceKind.BLOCK, PieceKind.PEG, PieceKind.SOLDIER, PieceKind.TOKEN, PieceKind.CAR -> Sounding(Cue.CHECKER_MOVED)
    PieceKind.FLAP, PieceKind.PORTRAIT, PieceKind.TRAY -> Sounding(Cue.FLAP_MOVED)
    PieceKind.DOMINO, PieceKind.NUMBER_TILE, PieceKind.MAHJONG_TILE, PieceKind.LETTER_TILE, PieceKind.IVORY_TILE, PieceKind.TRIOMINO, PieceKind.SECTION, PieceKind.SQUARE_TILE, PieceKind.HEX_TILE -> Sounding(Cue.TILE_MOVED)
    PieceKind.PANEL -> Sounding(Cue.TILE_MOVED, listOf(Cue.CLOCKWORK))
    PieceKind.BAG, PieceKind.POUCH -> Sounding(Cue.BAG_USED)
    PieceKind.COIN, PieceKind.SPOON -> Sounding(Cue.COIN_MOVED)
    PieceKind.GEM -> Sounding(Cue.GEM_MOVED)
    PieceKind.PIN, PieceKind.MODEL, PieceKind.BALL -> Sounding(Cue.PIN_MOVED)
    PieceKind.PAPER, PieceKind.PAD, PieceKind.INK -> Sounding(Cue.PEN_USED)
    PieceKind.STONE -> Sounding(Cue.STONE_MOVED)
    PieceKind.PART -> Sounding(Cue.PART_SET)
    PieceKind.MARBLE, PieceKind.OPAQUE_MARBLE -> Sounding(Cue.MARBLE_MOVED)
    PieceKind.CHIP, PieceKind.CASINO_CHIP -> Sounding(Cue.CHIPS_MOVED)
    PieceKind.DIE -> Sounding(Cue.DIE_ROLLED, many = Cue.DICE_ROLLED)
    PieceKind.PIG -> Sounding(Cue.PIGS_ROLLED)
    PieceKind.LETTER_DIE -> Sounding(Cue.TRAY_SHAKEN)
    PieceKind.FILINGS -> Sounding(Cue.FILINGS_SHAKEN, listOf(Cue.FILINGS_DRAGGED))
    PieceKind.SPINNER, PieceKind.MAT -> Sounding(Cue.WHEEL_SPUN)
    PieceKind.POND -> board(Cue.HEAD_SENT, Cue.DROP, Cue.MARBLES_MET)
    PieceKind.TUBE -> board(Cue.MARBLE_STRUCK)
    PieceKind.SPRING_TRAY -> board(Cue.BAR_JUMPED, Cue.HELD_ONE_TAKEN, Cue.LOOSE_ONE_TAKEN)
    PieceKind.DESK -> board(Cue.PAPER_SLIDING)
    PieceKind.YARD -> board(Cue.PRESS, Cue.FLIP)
    PieceKind.RING -> board(Cue.MARBLE_ROLLING, Cue.GLASS_CLICKED, Cue.BORDER_KNOCKED, Cue.MARBLES_PICKED_UP)
    PieceKind.MAZE -> board(Cue.ROLLING, Cue.WALL_HIT, Cue.HOLE_DROP)
    PieceKind.ALLEY -> board(Cue.PUCK_ROLLING, Cue.BORDER_KNOCKED, Cue.WALL_HIT, Cue.DROP)
    PieceKind.ICE_TRAY -> board(Cue.ICE_STRUCK, Cue.ICE_LANDED, Cue.FIGURE_FELL)
    PieceKind.MONKEYS -> board(Cue.HOOK_CAUGHT, Cue.MONKEY_LANDED, Cue.MONKEYS_POURED)
    PieceKind.BLOCK_TOWER -> board(Cue.BLOCK_SLIDING, Cue.BLOCK_STUCK, Cue.BLOCK_KNOCKED)
    PieceKind.LENSES -> board(*LensTone.entries.toTypedArray(), Cue.RAZZ)
    PieceKind.HOOPS -> board(Cue.LEVER_SNAPPED, Cue.RIM_HIT, Cue.CAGE_HIT, Cue.BALL_BOUNCED, Cue.TRAY_KNOCKED, Cue.CHUTE_ROLLING)
    PieceKind.LANE -> board(Cue.WEIGHT_SLIDING, Cue.WEIGHTS_MET, Cue.WEIGHT_FELL, Cue.DISC_SLIDING, Cue.DISCS_MET, Cue.DISC_FELL)
    PieceKind.POOL_TABLE -> board(Cue.CUE_STRUCK, Cue.RACK_SCATTERED, Cue.BALLS_CLICKED, Cue.CUSHION_HIT, Cue.BALL_POCKETED)
    PieceKind.POCKET_BOARD -> board(Cue.RING_STRUCK, Cue.RING_SLIDING, Cue.RINGS_MET, Cue.RIM_KNOCKED, Cue.RING_POCKETED)
    PieceKind.TILING -> board(Cue.TILE_MOVED)
    PieceKind.QUILTING -> board(Cue.TILE_MOVED, Cue.CHECKER_MOVED)
    PieceKind.TISSUE_HOOP -> board(Cue.TWEEZERS_GRIPPED, Cue.MARBLES_MET, Cue.TISSUE_TORE, Cue.MARBLE_LANDED, Cue.MARBLE_ROLLING)
    PieceKind.CONTRAPTION -> board(Cue.PART_SET, Cue.PART_FELL, Cue.CRANK_TURNING, Cue.SIGN_SNAPPED, Cue.BUCKET_KICKED, Cue.BUCKET_TIPPED, Cue.STAIR_KNOCKED, Cue.GUTTER_ROLLING, Cue.BATHTUB_HIT, Cue.BOARD_SLAPPED, Cue.DIVER_LANDED, Cue.TOOTH_CAUGHT, Cue.CAGE_LANDED)
    // A prop says for itself, and the rest are never heard
    PieceKind.PROP, PieceKind.FINGER_SPOTS, PieceKind.DISC, PieceKind.FORM, PieceKind.KEY, PieceKind.WHEEL -> board()
}

// In `wanted.js` too: a change to one is a change to both, as `HeardAlikeTest` makes sure
private val Prop.sounds: List<Heard> get() = when (this) {
    is RouletteWheel -> listOf(Cue.BALL_ROLLED, Cue.BALL_STRUCK, Cue.BALL_RATTLED)
    is PrizeWheel -> listOf(Cue.PIN_PASSED)
    is PopDie -> listOf(Cue.DIE_POPPED)
    is Tower -> listOf(Cue.MOTOR_TURNED, Cue.MOTOR_STOPPED, Cue.MOTOR_STOPPED_SOON) + TowerTune.entries.map(::Tune)
    is SlotScreen -> if (isAside) emptyList() else OceanCue.entries
    is MoneyReels -> if (isAside) emptyList() else cabinet.sounds
    is HorseRace -> listOf(Cue.BUGLE_BLOWN, Cue.GATE_OPENED, Cue.HORSES_GALLOPED, Cue.HORSES_SLOWED, Cue.CROWD_ROARED)
    is ChipDrop, is Climb, is LitSum, is Sleeper, is SlideBoard -> listOf(Cue.PROP_HIT)
}

/** All that a machine may be heard with, whose names start with what it is called, and a press of its buttons. */
private val PrintedBoard.sounds: List<Heard> get() {
    val called = when (this) {
        PrintedBoard.CASH_MACHINE -> "CASH"
        PrintedBoard.GREEN_MACHINE -> "GREEN"
        else -> "REDHOT"
    }

    return MoneyCue.entries.filter { it.name.startsWith(called) } + OceanCue.PRESSED
}

val Sound.cue: Cue get() = when (this) {
    Sound.KNOCK -> Cue.KNOCK
    Sound.BUST -> Cue.BUST
    Sound.JEER -> Cue.JEER
    Sound.BLAST -> Cue.BLAST
    Sound.CHEER -> Cue.CHEER
    Sound.NIGHTFALL -> Cue.NIGHTFALL
    Sound.DAWN -> Cue.DAWN
    Sound.TIME_UP -> Cue.TIME_UP
    Sound.BUZZER -> Cue.BUZZER
    Sound.CLICK -> Cue.CLICK
    Sound.TWANG -> Cue.TWANG
    Sound.PULL -> Cue.PULL
    Sound.DROP -> Cue.DROP
    Sound.POUR -> Cue.POUR
    Sound.FLICK -> Cue.FLICK
    Sound.SLIDE -> Cue.SLIDE
    Sound.LAND -> Cue.LAND
    Sound.SHOT -> Cue.SHOT
}
