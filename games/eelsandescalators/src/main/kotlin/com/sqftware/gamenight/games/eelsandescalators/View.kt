package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.clearOf
import kotlin.math.abs

internal const val HAND = "hand"
internal const val CHARACTER = "character"

/** How many of what [middle] counts in are a cell of the board. */
internal const val TENTHS = 10

/** How large a square is, a pawn, and the place of an eel or an escalator, which it turns in the middle of. */
private const val SQUARE = 20
private const val PAWN = 20
private const val RIDE = 84
private const val LONG_RIDE = 116

/** Under the board, a row of the packs, the card that was played last and the dice. */
private const val UNDER = 243
private const val TALL = 33
private const val WIDE = 50
private const val DIE = 20

internal val DICE = PileId("dice")
internal val SHOWN = PileId("played")
private val yellow = PileId("yellow die")

internal fun spacePile(space: Int) = PileId(if (space == START) "START" else if (space == FINISH) "FINISH" else "$space")
internal fun packPile(pack: Pack) = PileId("${pack.called} deck")
internal fun handPile(seat: Seat) = PileId(HAND, seat)
internal fun characterPile(seat: Seat) = PileId(CHARACTER, seat)
private fun inForcePile(seat: Seat) = PileId("played", seat)

internal fun EelsState.ridePile(ride: Ride): PileId = rideTokens().getValue(ride).id
internal fun EelsState.pawnPile(seat: Seat): PileId = pawns().getValue(seat).id

internal val Card.face: Phrase get() = Phrase(words, timing.note, when (pack) { Pack.BIKINI_BOTTOM -> Paper.FLOWERED; Pack.ESCALATORS -> Paper.SCALES; Pack.EELS -> Paper.KELP })
internal val Sailor.card: ScannedCard get() = ScannedCard(CardSet.BIKINI_BOTTOMITES, name.lowercase(), title)
internal val Pack.deck: Deck get() = when (this) { Pack.BIKINI_BOTTOM -> Deck.BIKINI_BOTTOM; Pack.ESCALATORS -> Deck.ESCALATORS; Pack.EELS -> Deck.EELS }

/** What [by] is shown. */
internal fun EelsState.seen(by: Seat): TableView {
    val waiting = toLay.firstOrNull() ?: unlaid
    val inMiddle = spaces + rideTokens().values + pawns().entries.map { (seat, pile) -> if (seat == active && turn.phase == Phase.ROLLED) pile.copy(picked = setOf(0)) else pile }

    return TableView(
        inMiddle + (if (waiting == null) under() else emptyList()) + listOfNotNull(heldUp()) + around(by).flatMap { at(it, by) },
        notice = told,
        facts = PAWNS.facts(around(by)) + around(by).flatMap(::facts),
        board = PrintedBoard.EELS,
        deck = Deck.BIKINI_BOTTOM,
        ask = asking(by),
        silence = (asked?.question?.takeIf { it.hurries }?.asks?.get(by)?.silence as? Act.Says)?.word.orEmpty(),
    )
}

// The board

private val spaces: List<PileView> = (START..FINISH).map(::spacePile).map { id ->
    val (wide, high) = if (id.name.all { it.isDigit() }) SQUARE to SQUARE else 24 to 46

    PileView(id, id.name, PileLayout.STACK, emptyList(), PrintedBoard.EELS.cellAt(id.name, wide, high).copy(shade = Shade.OUTLINED), kind = PieceKind.TOKEN)
}

/** The one that is to be laid though it is not on the board, as one that comes back to it. */
private val EelsState.unlaid: Ride? get() = asked?.question?.asks?.values?.flatMap { it.acts }?.firstNotNullOfOrNull { (it as? Act.Lays)?.ride }?.takeIf { ride -> laid.none { it.ride == ride } }

/** A pile for each eel and escalator as it lies, which is another wherever it lies another way, for it to be seen to go there, and under the board for the one to be laid next. */
private fun EelsState.rideTokens(): Map<Ride, PileView> {
    val waiting = (toLay.firstOrNull() ?: unlaid)?.takeIf { ride -> laid.none { it.ride == ride } }
    val placed = laid.fold(emptyList<PileView>()) { before, laid ->
        val size = laid.ride.size
        val (from, to) = laid.ends
        // Two may cross in the middle of both
        val cell = PrintedBoard.EELS.clearOf(before.map { it.place }, cellAround((from + to) * .5, size))

        before + laid.ride.pile(cell, (to - from).degrees.mod(360), "${laid.ride.title} from ${laid.entry}" + (laid.exit?.let { " to $it" } ?: ""), isIdle = !runs(laid))
    }

    return laid.map { it.ride }.zip(placed).toMap() + listOfNotNull(waiting?.let { it to it.pile(bare((PrintedBoard.EELS.columns - it.size) / 2, PrintedBoard.EELS.rows - it.size, it.size, it.size).copy(shade = Shade.SPACE), 0, it.title, isIdle = false) })
}

private val Ride.size get() = if (this == Ride.LONG_EEL) LONG_RIDE else RIDE

private fun cellAround(middle: Vector, size: Int) = bare(middle.x.toInt() / TENTHS - size / 2, middle.y.toInt() / TENTHS - size / 2, size, size).copy(shade = Shade.SPACE)

private fun Ride.pile(cell: PilePlace.Cell, turn: Int, label: String, isIdle: Boolean) = PileView(
    PileId("$title ${ordinal + 1} at ${cell.column}, ${cell.row}, $turn"), label, PileLayout.STACK,
    listOf(Token(TokenSheet.EELSANDESCALATORS.picture(if (!isEel) 0 else if (this == Ride.YOU_LOSE) 2 else if (this == Ride.LONG_EEL) 3 else 1), title, turn)),
    cell, kind = PieceKind.TOKEN, tags = if (isIdle && isEel) mapOf(0 to Tag("zzz")) else emptyMap(), faded = if (isIdle) setOf(0) else emptySet(),
)

/** Where the low end of it is and the high one: an eel's tail and its mouth, or an escalator's foot and its top. The mouth of the “You Lose” Eel is in the blue over its row, toward the middle of the board. */
private val Laid.ends: Pair<Vector, Vector> get() {
    val at = middle(entry)
    val to = exit?.let(::middle) ?: return at to at + Vector(if (at.x < PrintedBoard.EELS.columns * TENTHS / 2) 652.0 else -652.0, -194.0)

    return if (ride.isEel) to to at else at to to
}

/** Those of ten players that share a square stand around its middle. */
private val PAWNS = Pawns(PrintedBoard.EELS, TokenSheet.SAILORPAWNS, PAWN, listOf(-4 to 0, 4 to 0, 0 to -6, -6 to -8, 6 to -8, 0 to 4, -8 to 3, 8 to 3, -2 to -11, 3 to -13))

private fun foot(space: Int, seat: Seat): Foot = when (space) {
    // In two rows of five beside one another
    START -> 21.0 + 13 * (seat.index % 2) to 184.0 + 9 * (seat.index / 2)
    else -> middle(space).let { it.x / TENTHS to it.y / TENTHS + 7 }
}

private fun EelsState.pawns(): Map<Seat, PileView> {
    val there = playing(Seat(0))
    val piles = PAWNS.piles(there.map(PAWNS::pawn), there.map { foot(this[it].space, it) }, via = { at -> gone?.takeIf { it.seat == there[at] }?.by.orEmpty().map { standing(it, there[at]) } }) { at -> this[there[at]].space.let { if (it in SQUARES) "square $it" else spacePile(it).name } }

    return there.zip(piles).toMap()
}

private fun standing(space: Int, seat: Seat): PilePlace.Cell = PAWNS.place(foot(space, seat))

/** The places that the pawn of [seat] has just come by, and where it is now. */
internal fun EelsState.wayOf(seat: Seat): Pair<List<PilePlace.Cell>, PilePlace.Cell> = gone?.by.orEmpty().map { standing(it, seat) } to standing(this[seat].space, seat)

// Under it

private fun EelsState.under(): List<PileView> {
    val dice = listOf(
        PileView(DICE, "Dice", PileLayout.SPREAD, dice?.pieces ?: listOf(Dye.GREEN, Dye.ORANGE).map { OddDie(DieShape.ROUNDED, it) }, bare(196, UNDER, 44, TALL).copy(shade = Shade.SPACE), kind = PieceKind.DIE, rolls = listOf(rolls, rolls)),
    )
    if (!hasCards) return dice

    return Pack.entries.mapIndexed { at, pack ->
        PileView(packPile(pack), pack.called, PileLayout.STACK, packs.getValue(pack).map { null }, bare(at * 47, UNDER, 46, TALL), kind = PieceKind.SLIP, deck = pack.deck)
    } + PileView(SHOWN, "Played last", PileLayout.STACK, listOfNotNull(shown?.takeIf { !isRead }?.card?.face), bare(142, UNDER, WIDE, TALL), kind = PieceKind.SLIP) +
        listOfNotNull(sponge?.let { PileView(yellow, "Yellow die", PileLayout.STACK, listOf(OddDie(DieShape.MEDIUM, Dye.YELLOW, "$it")), bare(142 + (WIDE - DIE) / 2, UNDER + (TALL - DIE) / 2, DIE, DIE).onTop(12), kind = PieceKind.DIE, rolls = listOf(spongeRolls)) }) + dice
}

internal val Throw.pieces: List<OddDie> get() = listOf(green.die(Dye.GREEN, Dye.RED), orange.die(Dye.ORANGE, if (orange.number == 0) Dye.GREEN else Dye.RED))

private fun Face.die(color: Dye, ink: Dye) = OddDie(DieShape.ROUNDED, color, when (this) { Face.EEL -> OddDie.EEL; Face.ESCALATOR -> OddDie.STAIRS; else -> "$number" }, ink)

/** As it landed or is held, over all else on the board, as what is turned at all lies. */
private fun PilePlace.Cell.onTop(turn: Int) = copy(shade = Shade.SPACE, turn = turn)

/** The card that everyone is to read, large on top of the board. */
private fun EelsState.heldUp(): PileView? = if (isRead) PileView(PileId("read"), "", PileLayout.STACK, listOfNotNull(shown?.card?.face), bare(30, 66, 180, 108).onTop(3), kind = PieceKind.SLIP) else null

// Before the players

private fun EelsState.at(seat: Seat, by: Seat): List<PileView> = if (!hasCards) emptyList() else this[seat].run {
    val mine = inForce.filter { it.by == seat }

    listOf(
        PileView(characterPile(seat), "", PileLayout.ROW, listOfNotNull(sailor?.card), deck = Deck.BIKINI_BOTTOMITES, faded = if (hasUsed) setOf(0) else emptySet()),
        PileView(inForcePile(seat), "", PileLayout.ROW, mine.map { it.copy.card.face }, kind = PieceKind.SLIP),
        PileView(handPile(seat), "", if (seat == by) PileLayout.SPREAD else PileLayout.STACK, hand.map { it.card.face.takeIf { seat == by } }, kind = PieceKind.SLIP),
    )
}

private fun EelsState.facts(seat: Seat): List<Fact> = this[seat].run {
    listOfNotNull(
        "Out".takeIf { isOut },
        if (misses > 0) "Loses ${Count(misses, "turn", "turns")}" else null,
        if (extra != 0) "Next roll ${if (extra > 0) "+" else "−"}${abs(extra)}" else null,
        "Draws one of each next".takeIf { drawsEach },
        if (climbs > 0 && rules[EelsAndEscalators.threes]) Count(climbs, "escalator", "escalators").toString() + " in a row" else null,
    ).map { Fact(it, seats = setOf(seat)) }
}

private fun EelsState.asking(by: Seat): String = when {
    asked != null -> asked.question.asks[by]?.says.orEmpty()
    by != active || isOver -> ""
    isLaying -> toLay.first().run { "Lay ${if (this == Ride.YOU_LOSE) "the $title" else if (isEel) "an Eel" else "an Escalator"}: where does its $entrance go?" }
    turn.phase == Phase.ROLLED -> "Where to?"
    else -> ""
}
