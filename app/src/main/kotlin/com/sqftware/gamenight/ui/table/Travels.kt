package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.pieces.bills
import com.sqftware.gamenight.ui.pieces.pennies
import com.sqftware.gamenight.ui.pieces.look
import kotlin.math.abs

private val TableView.travelPiles: List<PileView> get() = piles.filterNot { it.kind.isRolled }

/** [before] and [now] without what lies on their boards, where one has taken the other's place, as another player's may, or what there is to choose from: none of that has moved, but for what one of them has off the board. */
fun comparable(before: TableView, now: TableView): Pair<TableView, TableView> = if (before.sharesBoardWith(now)) before to now else before.offBoard(now) to now.offBoard(before)

private fun TableView.sharesBoardWith(other: TableView): Boolean {
    val (these, those) = listOf(this, other).map { view -> view.piles.filter { it.place is PilePlace.Cell }.map { it.id } }

    return these == those || these.any(those::contains)
}

/** Without what is only said meanwhile, as the time or how others get on, which drops no pick. */
internal val TableView.withoutFacts: TableView get() = copy(facts = emptyList())

/** Without what is only marked on it, which may change while something is on its way, as when the host answers a move made here, or the way a piece glides there, which it may still be on when that is dropped. */
internal val PileView.unmarked: PileView get() = copy(glow = emptyMap(), tags = emptyMap(), tally = "", faded = emptySet(), paid = 0, via = emptyList())

private fun TableView.offBoard(other: TableView) = copy(piles = piles.filter { pile -> pile.place !is PilePlace.Cell || other.piles.any { it.id == pile.id } })

/** The dice that have been rolled since [before]. */
fun rolled(before: TableView, now: TableView): Set<PiecePlace> {
    val were = before.piles.associate { it.id to it.rolls }

    return now.piles.flatMapTo(mutableSetOf()) { pile ->
        pile.rolls.indices.filter { pile.rolls[it] != (were[pile.id]?.getOrNull(it) ?: 0) }.map { PiecePlace(pile.id, it) }
    }
}

/** What is new on the board in ink since [before], which is drawn where it lies, never flown there. */
fun newInk(before: TableView, now: TableView): Set<PiecePlace> = now.piles.filter { it.kind == PieceKind.INK && it.place is PilePlace.Cell }
    .flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }
    .filterTo(mutableSetOf()) { before[it] == null }

val TableView.hasBoard: Boolean get() = piles.any { it.place is PilePlace.Cell }

fun TableView.isOnBoard(pile: PileId): Boolean = piles.any { it.id == pile && it.place is PilePlace.Cell }

/** Whether what comes to [pile] is dropped into it. */
fun TableView.isUpright(pile: PileId): Boolean = piles.any { it.id == pile && (it.place as? PilePlace.Cell)?.isUpright == true }

/** Whether what comes to [pile] is thrown up, to land there. A card is not, for it to be grabbed at once. */
fun TableView.isThrownTo(pile: PileId): Boolean = piles.any { it.id == pile && !it.kind.isCard && ((it.place as? PilePlace.Cell)?.turn ?: 0) != 0 }

/** How many cells [pile] is from where the last move went. */
fun TableView.cellsFromMove(pile: PileId): Int {
    fun cells(those: (PileView) -> Boolean) = piles.filter(those).mapNotNull { it.place as? PilePlace.Cell }
    val here = cells { it.id == pile }.firstOrNull() ?: return 0

    return cells { it.glow[0] == Glow.MOVED }.minOfOrNull { maxOf(abs(it.column - here.column), abs(it.row - here.row)) } ?: 0
}

/** Whether it is a hollow in a board, with whatever is strewn over it. */
val PileView.isHollow: Boolean get() = place is PilePlace.Cell && layout == PileLayout.HEAP

/** Whether a piece that has come [to] a place [from] another was taken off a board, where a card is only drawn, what is in a hollow only picked up and what goes on a rack only taken back. */
fun isTaken(before: TableView, from: PiecePlace, now: TableView, to: PiecePlace): Boolean = before.isOnBoard(from.pile) && !now.isOnBoard(to.pile) && before.kindOf(from)?.run { !isCard && look.rack == null } == true && before.piles.none { it.id == from.pile && it.isHollow }

/** Whether one that changes where it lies is turned over, where dice tumble, what is hinged falls by itself, and a card is another, or what goes on a rack or fills its place, which is drawn there anew. */
private val PieceKind.isTurnedOver get() = !isRolled && !isHinged && !isCard && look.rack == null && !look.isFilling

/** The pieces of a board that lie where others did [before] without having come from anywhere, with what each was. Those that are spread out close up as one leaves, and one that is hidden is so at once. A die is turned by what is added to it. */
fun turnedOver(before: TableView, now: TableView, came: Set<PiecePlace> = travels(before, now).keys): Map<PiecePlace, Piece> =
    now.piles.filter { it.place is PilePlace.Cell && it.layout != PileLayout.SPREAD && (it.kind.isTurnedOver || it.kind.isRolled && it.sources.isNotEmpty()) }.flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }
        .filter { it !in came && before[it]?.seenAlsoAs(now[it]) != now[it] }
        .let { it - rolled(before, now) }
        .mapNotNull { place -> before[place]?.let { place to it } }
        .toMap()

/** The goals that have come to be lit where they lay [before], as won or as lost. The browser's page works out the same in `fly.js`. */
fun lit(before: TableView, now: TableView): Map<PiecePlace, Glow> = now.piles.filter { it.deck == Deck.GOALS }
    .flatMap { pile -> pile.glow.filterValues { it != Glow.MOVED }.map { (position, glow) -> PiecePlace(pile.id, position) to glow } }
    .filter { (place, glow) -> now[place] != null && now[place] == before[place] && glow != before.pile(place.pile)?.glow?.get(place.position) }
    .toMap()

/**
 * Where each card that has come to another pile lay before, by where it lies now. One seen both times is known by its
 * face. Of the rest there is only how many each pile has lost, from where there is now a gap or else off its top, and
 * gained onto it. Of several alike, those [played] have left. Where hands change seats whole, nothing else goes anywhere.
 */
fun travels(before: TableView, now: TableView, played: Set<PiecePlace> = emptySet()): Map<PiecePlace, PiecePlace> {
    val handedOn = handedOn(before, now)
    if (handedOn.isNotEmpty()) return handedOn

    // In each pile, where there is a gap now comes last, so that cards which may have stayed are found elsewhere first
    val lay = before.travelPiles.flatMap { pile ->
        val gaps = now.piles.firstOrNull { it.id == pile.id }?.gaps.orEmpty()
        val places = pile.places

        pile.pieces.indices.sortedBy { places[it] in gaps }.map { PiecePlace(pile.id, it) }.sortedBy { it in played }
    }
    val were = before.seen(lay)
    val are = now.seen(now.places())
    val known = are.flatMap { (card, places) -> paired(places, were[card].orEmpty()) }

    val left = (lay - known.map { it.second }.toSet()).groupBy { it.pile }
    val come = (now.places() - known.map { it.first }.toSet()).groupBy { it.pile }
    // As many as a pile has of both have only stayed there, some of them turned over where they lie
    val gone = left.flatMap { (pile, places) -> places.drop(come[pile].orEmpty().size).asReversed() }
    val arrived = come.flatMap { (pile, places) -> places.drop(left[pile].orEmpty().size) }

    // A face seen for the first time can only have come from where none was seen
    val unknown = arrived.sortedBy { now[it] == null }.groupBy { now.sortOf(it) }.flatMap { (sort, places) -> places.zip(gone.filter { before.sortOf(it) == sort }.sortedBy { before[it] != null }) }

    // In a line of dominoes, one that stays may still lie elsewhere, where the line now goes out from another
    val chains = now.piles.filter { it.isChained }.map { it.id }
    val moved = (known + unknown).filter { (to, from) -> to.pile != from.pile || to != from && to.pile in chains }.toMap()
    return moved + copied(before, now).filterKeys { it !in moved }
}

/** The dominoes that stay in their chain but were laid another way there [before], to make room for what comes after them. */
fun relaid(before: TableView, now: TableView): Set<PiecePlace> {
    fun TableView.lying() = chains.values.flatten().flatMap { chain -> chain.laid.mapIndexed { position, laid -> PiecePlace(chain.pile.id, position) to laid } }.toMap()
    val lay = before.lying()

    return now.lying().filter { (place, laid) -> before[place] == now[place] && lay[place] != laid }.keys
}

/** Where the pieces lay [before] that stay in their pile but go to another place there, where places are numbered. Once they are, or no longer are, all of them do. */
fun reordered(before: TableView, now: TableView): Map<PiecePlace, PiecePlace> = now.piles.flatMap { pile ->
    val was = before.pile(pile.id) ?: return@flatMap emptyList()
    if (!pile.isNumbered && !was.isNumbered) return@flatMap emptyList()

    pile.pieces.mapIndexedNotNull { at, piece ->
        val from = if (piece == null) -1 else was.pieces.indexOf(piece)

        if (from < 0 || from == at && pile.isNumbered == was.isNumbered) null else PiecePlace(pile.id, at) to PiecePlace(pile.id, from)
    }
}.toMap()

/** Where each card of a hand that has just come whole from another seat lay there. */
private fun handedOn(before: TableView, now: TableView): Map<PiecePlace, PiecePlace> = now.piles
    .mapNotNull { pile -> pile.cameFrom?.takeIf { it != before.pile(pile.id)?.cameFrom }?.let(before::pile)?.let { pile to it } }
    .flatMap { (pile, from) -> pile.pieces.indices.take(from.pieces.size).map { PiecePlace(pile.id, it) to PiecePlace(from.id, it) } }
    .toMap()

/** Whether nothing to be seen lay there, as where a die is yet to be thrown. */
private fun TableView.isBlank(place: PiecePlace) = this[place].let { it == null || it is OddDie && it.face.isEmpty() }

/** Where a piece like each that has come to a pile lies in one of its sources, which keeps that. */
private fun copied(before: TableView, now: TableView): Map<PiecePlace, PiecePlace> = now.piles.filter { it.sources.isNotEmpty() }
    .flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) }.filter { now[it] != null && before.isBlank(it) }.map { it to pile.sources } }
    .mapNotNull { (to, sources) -> sources.firstNotNullOfOrNull { id -> before.pile(id)?.pieces?.indexOf(now[to])?.takeIf { it >= 0 }?.let { PiecePlace(id, it) } }?.let { to to it } }
    .toMap() - rolled(before, now)

/** That what the pile [from] says, in [words] such as "+1", goes on [to] another's die. */
data class Adding(val words: String, val from: PileId, val to: PileId)

/** All that has been added to dice since [before], which lay there already. The browser's page works out the same in `heard.js`. */
fun addings(before: TableView, now: TableView): List<Adding> = now.piles.filter { pile -> pile.kind.isRolled && before.pile(pile.id)?.run { pieces.isNotEmpty() && sources != pile.sources } == true }
    .flatMap { pile -> pile.sources.mapNotNull { from -> now.pile(from)?.tally?.takeIf { it.isNotEmpty() }?.let { Adding(it, from, pile.id) } } }

/**
 * What each piece that [travels] is seen as on its way: what it is, or where it ends up hidden, what it was. But where more than one
 * pile hides more than it did, as when a deck that runs out is made anew, nobody can tell which went where, and only their backs are seen, unless a hand is known to have gone whole.
 */
fun facesOnTheWay(before: TableView, now: TableView, travels: Map<PiecePlace, PiecePlace> = travels(before, now)): Map<PiecePlace, Piece?> {
    val hid = before.piles.associate { it.id to it.hidden }
    val isPlain = now.piles.count { it.hidden > (hid[it.id] ?: 0) } <= 1

    return travels.mapValues { (to, from) -> now[to] ?: before.inSight(from).takeIf { isPlain || now.pile(to.pile)?.cameFrom == from.pile } }
}

private val PileView.hidden: Int get() = pieces.count { it == null }

enum class Money { CHIPS, BILLS, PENNIES }

/** So much [money] of such [worths] that goes [from] one place for it [to] another. */
data class Payment(val from: PileId, val to: PileId, val worths: List<Int>, val money: Money = Money.CHIPS)

/** Where the cash of [seat] is, or with none the bank's. */
fun purse(seat: Seat?): PileId = PileId("$", seat)

/** More than sit at any table: another one's host could send any number. */
private const val SEATS = 32

private val TableView.stakes get() = piles.filter { it.isForChips }.associate { it.id to it.chips }

private val TableView.purses get() = if (cash.isEmpty()) emptyMap() else cash.take(SEATS).withIndex().associate { (seat, amount) -> purse(Seat(seat)) to amount } + (purse(null) to -cash.sum())

/** What has been paid since [before], by whatever has less than it had to whatever has more. */
fun payments(before: TableView, now: TableView): List<Payment> {
    val staked = before.stakes

    return passed(staked.mapValues { it.value.sum() }, now.stakes.mapValues { it.value.sum() }) { from, to, amount -> Payment(from, to, chips(amount, most = staked.getValue(from).max())) } +
        passed(before.purses, now.purses) { from, to, amount -> if (now.inPennies) Payment(from, to, pennies(amount), Money.PENNIES) else Payment(from, to, bills(amount), Money.BILLS) }
}

/** The places whose bets have won since [before], be it as much as the last time. */
fun paid(before: TableView, now: TableView): List<PileView> {
    val were = before.piles.associate { it.id to it.paid }

    return now.piles.filter { it.paid > 0 && (it.paid != were[it.id] || now.bankrolls != before.bankrolls) }
}

/** What [seat] has just won: what its [bets] were paid, by where they lie, and the [sum] of it, which counts nothing that it lost by others. */
data class Win(val seat: Seat, val bets: Map<PileId, Int>, val sum: Int)

/**
 * Who has won since [before], as the table of [own] seat shows it: by the bets that can be told to be theirs, or by how much more they have in all, as from a pot.
 * The browser's page works out the same in `heard.js`.
 */
fun wins(before: TableView, now: TableView, own: Seat?): List<Win> {
    val paid = paid(before, now).groupBy { it.id.seat ?: own }
    val more = now.bankrolls.zip(before.bankrolls) { has, had -> has - had }

    // Over every seat there may be, as an older host tells only what bets were paid
    return seats(SEATS).map { seat ->
        val bets = paid[seat].orEmpty().associate { it.id to it.paid }

        Win(seat, bets, maxOf(bets.values.sum(), more.getOrElse(seat.index) { 0 }))
    }.filter { it.sum > 0 }
}

/** How many pennies more or less each seat has than [before], if not as many. The browser's page works out the same in `heard.js`. */
fun gains(before: TableView, now: TableView): Map<Seat, Int> =
    if (now.inPennies) before.cash.zip(now.cash) { had, has -> has - had }.take(SEATS).withIndex().filter { it.value != 0 }.associate { (seat, more) -> Seat(seat) to more } else emptyMap()

private fun passed(had: Map<PileId, Int>, has: Map<PileId, Int>, payment: (from: PileId, to: PileId, amount: Int) -> Payment): List<Payment> {
    val (gained, lost) = has.filterKeys { it in had }.map { (id, amount) -> id to amount - had.getValue(id) }.filter { it.second != 0 }.partition { it.second > 0 }

    return gained.flatMap { (to, more) -> lost.map { (from, less) -> payment(from, to, minOf(more, -less)) } }
}

/** Cards alike, each with where it lay: first as many as may have stayed in their piles, then the rest in the order they lie. */
private fun paired(now: List<PiecePlace>, before: List<PiecePlace>): List<Pair<PiecePlace, PiecePlace>> {
    val stayed = now.groupBy { it.pile }.flatMap { (pile, places) -> places.zip(before.filter { it.pile == pile }) }

    return stayed + (now - stayed.map { it.first }.toSet()).zip(before - stayed.map { it.second }.toSet())
}

/** What a piece at [place] can be taken for another of. */
private fun TableView.sortOf(place: PiecePlace) = piles.first { it.id == place.pile }.let { it.kind to deckOf(it) }

private fun TableView.kindOf(place: PiecePlace): PieceKind? = piles.firstOrNull { it.id == place.pile }?.kind

/** What anyone could see at [place], even while its player peeked. */
fun TableView.inSight(place: PiecePlace): Piece? = this[place].takeIf { piles.none { it.id == place.pile && it.secret.isNotEmpty() } }

private fun TableView.seen(places: List<PiecePlace>): Map<Piece?, List<PiecePlace>> = places.filter { this[it] != null }.groupBy { this[it].eitherWay }

/** A domino whichever way it is turned, as it is when it joins a line. */
private val Piece?.eitherWay: Piece? get() = if (this is Domino && first > second) turned else this

/** Whether [other] is this domino turned end to end. */
fun Piece?.isTurnedFrom(other: Piece?): Boolean = this is Domino && !isDouble && turned == other

private fun TableView.places(): List<PiecePlace> = travelPiles.flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }
