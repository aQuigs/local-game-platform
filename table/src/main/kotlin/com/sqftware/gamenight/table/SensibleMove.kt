package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What a match comes to: another [match], once it has been seen for so long, its [wait]. */
class Came<S>(val match: Match<S>, val wait: Duration)

/** This match a step on, with any move made by a seat that has some sense, or null once it is over. */
fun <S> Match<S>.next(random: Random): Match<S>? = come(random)?.match

/** [next], with how long that takes. */
internal fun <S> Match<S>.come(random: Random): Came<S>? =
    settling() ?: sensiblePlay(random)?.let { (seat, move) -> play(seat, move, version)?.let { Came(it, seenBefore(move, MOVE_TAKES)) } } ?: ticked()

internal fun <S> Match<S>.settling(): Came<S>? = onward?.let { Came(it, pause) }

internal fun <S> Match<S>.ticked(): Came<S>? = timer?.let { Came(timeUp(), it) }

/** Whether time goes by in it many times a second, as while balls roll. */
val Match<*>.isTicking: Boolean get() = !goesOnward && !isDeadline && timer.let { it != null && it < 1.seconds }

/** How long the table before a move is seen, for each to be followed. */
val MOVE_TAKES = 1.seconds

/** How long this is seen before [move]: as long as is [usual], unless a hand carries something a little at a time. One made as time ticks takes none of its own, since it shows with the next tick. */
internal fun Match<*>.seenBefore(move: Move, usual: Duration): Duration = if (isTicking) Duration.ZERO else usual

/** The move that a seat with some sense makes, of a seat picked at random of those able to, or null where none is. */
fun Match<*>.sensiblePlay(random: Random): Pair<Seat, Move>? = movers(random).randomOrNull(random)?.let { seat -> seat to checkNotNull(shownTo(seat).sensibleMove(random)) }

/**
 * The move of those offered that a player with some sense makes: three times in four a play of the lowest rank it sees it
 * may, sooner one that breaks up no set, and otherwise any at all. A game of shedding cards may never end if every move is
 * left to chance, nor if the lowest rank is played every time, and one of collecting them goes on and on if sets are broken up.
 * Of numbers to bid, it says a low one: bids left to chance come to more than there is to take. Of dice or tricks it bids few too, or
 * says something else, as to call the last bid, but never bids nil, which it would not keep, and mostly passes if it can. Before any of that, it mostly lays what it can, as many cards at once as it
 * can, in the rows in the middle of the table or where those are to be. Where its cards are said to be of a rank, they mostly are, if it has any. It
 * swaps cards, or turns pieces on a board, about half as often as it could, so as to be done with it. It mostly rolls dice again while it can, and keeps
 * any but all of them. What it writes is a word in a tray of letter dice, or else any letters and signs. On a board it moves while it can, mostly as far forward as it can, and only now and then says anything, which is never to end the game early, but where it could also end its turn it soon does.
 * Where moves are hidden it now and then draws too, or it would never find out that nothing fits.
 * It flicks nearly straight ahead. It shoots nearly at the nearest marble in the ring that is no one's, from where it chooses if it may, and
 * nearly straight ahead where nobody's shot it is, as in a lag. It tilts a board as far as it goes, any way.
 * firmly. It puts a finger down where one is called, and lets go only where it has nothing else to do. At pool it lines up the easiest ball to sink, a little off, and strikes. It pulls half to all the way back, nearly straight ahead.
 * Pieces to arrange it lays beside others from its hand, and then mostly says what that lets it, but may say anything in the end, since it never finds words.
 * Where cards say in words what they do, it mostly lets things happen, and does nearly anything sooner than end its
 * turn or use a card there is a word for, which may be to give something away. What it buys is mostly among the dearest it can. It resigns only late, so that a game that never would ends, or where there is nothing else to do, and gives up a hand only where it has to.
 * It seldom stops the clock, or takes a word it wrote off its paper. With a pen, it mostly draws the line it has aimed.
 * It lays numbered tiles in sets, and then makes the last move there is, which is to be done. With those of Mahjong, it mostly says the first thing it can, or discards the one that goes least with the rest.
 */
fun Snapshot.sensibleMove(random: Random): Move? {
    val fair = (if (version < 2_000) moves.butToResign else moves) - giveUpHand

    return copy(moves = fair.ifEmpty { moves }).sensible(random)
}

private fun Snapshot.sensible(random: Random): Move? {
    if (callTimeOut in moves && moves.size > 1 && random.nextInt(40) > 0) return copy(moves = moves - callTimeOut).sensible(random)

    val (erasing, kept) = moves.partition { it is Move.PointAt && view.pile(it.pile)?.kind == PieceKind.PAPER }
    if (erasing.isNotEmpty() && kept.isNotEmpty() && random.nextInt(8) > 0) return copy(moves = kept).sensible(random)

    val bids = (if (view.hasKeyboard) emptyList() else moves).mapNotNull { (it as? Move.Say)?.word?.takeIf { word -> word.all(Char::isDigit) }?.toIntOrNull() }.sorted().take(3)
    if (bids.isNotEmpty()) {
        return Move.Say("${bids.random(random)}")
    }

    val (counted, others) = moves.partition { it is Move.Say && it.bid != null }
    if (counted.isNotEmpty()) {
        return Move.Say("Pass").takeIf { it in others && random.nextInt(4) > 0 } ?: (counted.take(3) + others - Move.Say("Bid nil")).random(random)
    }

    val roll = moves.firstNotNullOfOrNull { it as? Move.Roll }
    if (roll != null && (moves.size == 1 || random.nextInt(4) > 0)) {
        return roll.copy(kept = roll.kept.shuffled(random).drop(1).filter { random.nextBoolean() }.sorted())
    }

    val seen = view.piles.associate { it.id to it.pieces }
    fun Move.chosen() = if (this is Move.Play && most != null) choosing(seen.getValue(from), random) else this

    val cells = view.piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { pile.id to it.row } }.toMap()
    // One alone draws nothing from chance, or every game that never has another would be played otherwise from the same seed
    val arrange = moves.filterIsInstance<Move.Arrange>().let { it.singleOrNull() ?: it.randomOrNull(random) }
    if (arrange != null) {
        val others = if (random.nextInt(400) == 0) moves.filter { it !is Move.Arrange } else moves.filter { it is Move.Say && it !in endings }

        return others.randomOrNull(random) ?: laying(arrange, random)
    }

    val settled = moves.filterNot { it is Move.Swap || it is Move.Flip && it.from in cells }
    if (settled.isNotEmpty() && settled.size < moves.size && random.nextBoolean()) {
        return settled.random(random)
    }

    moves.filter { it is Move.Touch && it.isDown }.randomOrNull(random)?.let { return it }

    val plays = moves.filterIsInstance<Move.Play>()
    if (view.piles.any { it.kind == PieceKind.MAHJONG_TILE } && random.nextInt(4) > 0) {
        val held = view.piles.firstOrNull { pile -> plays.any { it.from == pile.id } }?.pieces.orEmpty().filterIsInstance<MahjongTile>()

        return moves.firstOrNull().takeIf { it is Move.Say } ?: plays.minByOrNull { play -> held.sumOf { it.fits(held[play.positions.single()]) } }
    }

    val onBoard = plays.filter { it.to in cells }
    if (onBoard.isNotEmpty()) {
        // Among as many lines as a large sheet has, chance alone would seldom come back to one
        val aimed = onBoard.firstOrNull { seen[it.from] == listOf(Pen) && view.pile(it.to)?.run { pieces.isEmpty() && glow.isNotEmpty() } == true }
        if (aimed != null && random.nextInt(4) > 0) return aimed

        if (endTurn in moves) return if (random.nextBoolean()) endTurn else onBoard.random(random)

        val said = moves.filter { (it is Move.Say && it !in endings || it is Move.Flip && view.hidesMoves) && random.nextInt(10) == 0 }
        val forward = onBoard.groupBy { cells[it.from]?.minus(cells.getValue(it.to)) ?: 0 }.maxBy { it.key }.value

        return said.ifEmpty { if (random.nextInt(4) == 0) onBoard else forward }.random(random).chosen()
    }

    val rows = view.piles.filter { it.id.seat == null && (it.layout == PileLayout.ROW || it.layout == PileLayout.STACK && it.pieces.isEmpty()) }.map { it.id }
    val laid = plays.filter { it.to in rows && it.most == null }
    if (laid.isNotEmpty() && random.nextInt(4) > 0) {
        return laid.groupBy { it.positions.size }.maxBy { it.key }.value.random(random)
    }

    // Only cards that share a rank its seat can see have one: several ranks, or a card lying face down, are left to chance
    val byRank = plays.groupBy { play -> play.positions.map { seen[play.from]?.getOrNull(it)?.height }.distinct().singleOrNull() }
    val lowest = byRank.keys.filterNotNull().minWithOrNull(compareBy({ byRank.getValue(it).leftBehind }, { it }))

    val move = (if (lowest == null || random.nextInt(4) == 0) moves else byRank.getValue(lowest)).randomOrNull(random)

    return when (move) {
        is Move.Write -> move.copy(text = List(random.nextInt(move.least, move.most + 1)) { Move.Write.keys(move.signs).filter(move::takes).random(random) }.joinToString(""))
        is Move.Flick -> move.copy(aside = random.nextInt(-300, 300), ahead = random.nextInt(1_000, 4_000))
        is Move.Press -> move.copy(isHard = random.nextBoolean(), after = 0)
        is Move.Shoot -> aiming(move, random)
        is Move.Tilt -> Move.Tilt(move.pile, random.nextInt(-1, 2) * Move.Tilt.MOST, random.nextInt(-1, 2) * Move.Tilt.MOST)
        is Move.Strike -> {
            fun near() = random.nextInt(251)

            move.copy(x = near(), y = near(), fast = random.nextInt(8_000, 16_000))
        }
        is Move.Hold -> move.copy(
            held = when (val toy = view.pile(move.pile)?.pieces?.firstOrNull()) {
                is PoolCue -> when (val table = view.pile(move.pile)?.pieces?.getOrNull(1)) {
                    is PoolTable -> toy.aimed(table, random)
                    is PocketBoard -> toy.aimed(table, random)
                    else -> return null
                }
                else -> null
            },
        )
        is Move.Pull -> move.copy(turn = random.nextInt(-50, 51), far = random.nextInt(Move.Pull.ALL / 2, Move.Pull.ALL + 1))
        else -> move?.chosen()
    }
}

private fun Snapshot.aiming(shoot: Move.Shoot, random: Random): Move.Shoot {
    val ring = view.pile(shoot.pile)?.pieces?.firstOrNull() as? Ring
    val from = shoot.from?.let { random.nextInt(Move.Shoot.ALONG) }
    val start = from?.let(Ring::onLine) ?: ring?.marbles?.firstOrNull { it.seat != null && it.seat == ring.shooting }?.at
    val way = start?.let { ring?.nearestTo(it)?.at?.minus(it) }
    val toward = way?.let { Move.Shoot.toward(atan2(it.x, it.y)) } ?: 0

    val behind = shoot.behind?.let { random.nextInt(Move.Shoot.ALONG) }

    return shoot.copy(toward = (toward + random.nextInt(-20, 21)).mod(Move.Shoot.AROUND), fast = random.nextInt(1_500, 4_000), from = from, behind = behind)
}
/** How far off a shot with a cue a hand is, in thousandths of a degree, how far it draws the cue to sink a ball or a ring and for any other shot, and in how many places it tries a ball in hand. */
private const val OFF = 500.0
private val DRAWN = 130..290
private val SLID = 280..450
private val HARD = 830..PoolCue.ALL
private const val TRIED = 12

/** A cue as a hand lines it up with the easiest ball to sink, then strikes with it, or only strikes hard at the nearest where none can be sunk, as at a break. */
private fun PoolCue.aimed(table: PoolTable, random: Random): PoolCue {
    if (drawn > 0) return copy(fast = drawn * PoolCue.FASTEST / PoolCue.ALL)

    val balls = table.balls.filter { it.number != 0 }
    val legal = balls.filter { if (table.first == null) it.number in table.calls else it.number == table.first }.ifEmpty { balls }
    val places = listOf(at) + if (table.inHand == null) emptyList() else List(TRIED) {
        table.holding(Vector(random.nextDouble(-PoolTable.WIDE, PoolTable.WIDE) / 2, random.nextDouble(-PoolTable.LONG, PoolTable.LONG) / 2))
    }
    val easiest = lined(places, legal.map { it.at }, balls.map { it.at }, PoolTable.Pocket.entries.map { it.mouth }, 2 * PoolTable.BALL, 2 * PoolTable.BALL).firstOrNull()
    val shot = easiest?.let { sent(it.from, it.to).copy(ball = legal[it.target].number.takeIf { ball -> ball in table.calls }, pocket = it.pocket) } ?: sent(at, legal.minBy { (it.at - at).length }.at)

    return shot.off(random).copy(drawn = (if (easiest == null) HARD else DRAWN).random(random))
}

/** As the other, from the best place on its line that a hand tries for a ring of its own, or at one off the far side, as those behind that line are hit. */
private fun PoolCue.aimed(board: PocketBoard, random: Random): PoolCue {
    if (drawn > 0) return copy(fast = drawn * PoolCue.FASTEST / PoolCue.ALL)

    val rings = board.rings.filter { it.number != 0 && !it.isSunk }
    val own = rings.filter { it.team != null && seat in board.teams[it.team] }.ifEmpty { rings }.map { it.at }
    val places = listOf(at) + List(TRIED) { board.holding(PocketBoard.onLine(board.from.random(random), random.nextDouble(-PocketBoard.ASIDE, PocketBoard.ASIDE))) }
    val easiest = lined(places, own, rings.map { it.at }, PocketBoard.POCKETS, PocketBoard.CUE_RING + PocketBoard.RING, 2 * PocketBoard.RING)
        .firstOrNull { board.isHeldRight(sent(it.from, it.to)) }
    val shot = easiest?.let { sent(it.from, it.to) } ?: places.last().let { from ->
        val ahead = own.filter { board.isHeldRight(sent(from, it)) }
        if (ahead.isNotEmpty() && random.nextInt(3) > 0) sent(from, ahead.minBy { (it - from).length }) else sent(from, board.mirrored(own.random(random), from))
    }

    return shot.off(random).let { board.turned(it, it) }.copy(drawn = (if (easiest == null) HARD else SLID).random(random))
}

/** Where something there is seen in the far side of the board from a line that the cue ring lies on, which is what it is shot at to come back to that. */
private fun PocketBoard.mirrored(there: Vector, from: Vector): Vector = PocketBoard.ahead(side(from)).let { there + it * (2 * (PocketBoard.INNER - PocketBoard.CUE_RING - (there dot it))) }

/** Held as a hand holds it, a little off. */
private fun PoolCue.off(random: Random) = copy(toward = (toward + (OFF * (random.nextDouble(-1.0, 1.0) + random.nextDouble(-1.0, 1.0))).roundToInt()).mod(2 * PoolCue.HALF_TURN))

/** A shot from one place to another that sends one of its targets into a pocket, each by its place among them. */
private class Lined(val from: Vector, val to: Vector, val target: Int, val pocket: Int)

/**
 * The shots from these [places] that sink one of the [targets] with none of what is [lying] there in the way, the easiest first: the straightest and shortest. What is shot
 * is [struck] so far from the middle of what it hits, and the others are so far [apart] as they touch.
 */
private fun lined(places: List<Vector>, targets: List<Vector>, lying: List<Vector>, pockets: List<Vector>, struck: Double, apart: Double): List<Lined> {
    fun isClear(from: Vector, to: Vector, but: Vector, near: Double) = lying.none { it != but && (nearest(from, to, it).first - it).length < near }

    return places.flatMap { from -> targets.indices.flatMap { target -> pockets.indices.map { Triple(from, target, it) } } }.mapNotNull { (from, target, pocket) ->
        val at = targets[target]
        val sends = pockets[pocket] - at
        val ghost = at - sends.to(struck)
        val square = (ghost - from).to(1.0) dot sends.to(1.0)
        if (square < 0.3 || !isClear(from, ghost, at, struck) || !isClear(at, pockets[pocket], at, apart)) return@mapNotNull null

        square / (sends.length * (ghost - from).length + 0.1) to Lined(from, ghost, target, pocket)
    }.sortedByDescending { (ease) -> ease }.map { it.second }
}

/** Mostly a piece of its hand, beside one that lies on the table if any does, and now and then one to a pile off the table. */
private fun Snapshot.laying(arrange: Move.Arrange, random: Random): Move.Play {
    val cells = view.piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { pile.id to it } }.toMap()
    val filled = view.piles.filter { it.pieces.isNotEmpty() }.mapNotNull { cells[it.id] }
    val plays = arrange.plays
    val laid = plays.filter { it.from !in cells && cells[it.to]?.let { to -> filled.any { abs(it.column - to.column) + abs(it.row - to.row) == 1 } } == true }

    return (if (random.nextInt(20) == 0) plays.filter { it.to !in cells } else laid).ifEmpty { plays }.random(random)
}

private val endings = EarlyEnd.entries.flatMap { listOf(it.ask, it.yes) }

private fun Move.Play.choosing(cards: List<Piece?>, random: Random): Move.Play {
    val most = checkNotNull(most)
    val asSaid = positions.filter { position -> (cards[position] as? Card)?.rank?.let { word.orEmpty().endsWith(it.plural) } == true }
    val chosen = if (asSaid.isEmpty() || random.nextInt(4) == 0) positions.shuffled(random).take(random.nextInt(fewest, most + 1)) else asSaid.take(most)

    return copy(positions = chosen.sorted())
}

/** How near these two are to a set. */
private fun MahjongTile.fits(other: MahjongTile): Int = when {
    this == other -> 3
    suit != other.suit || !suit.isNumbered -> 0
    else -> maxOf(0, 3 - abs(number - other.number))
}

private val Piece.height: Int? get() = when (this) {
    is Card -> rank.ordinal
    else -> null
}

/** How many cards of the one rank these are plays of stay where they are after the largest: none, where all may be played together. */
private val List<Move.Play>.leftBehind get() = flatMap { it.positions }.distinct().size - maxOf { it.positions.size }
