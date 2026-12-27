package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sideOf
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tryAny
import kotlinx.serialization.Serializable

/** Where "Can I go out?" stands this turn. */
enum class Asked { ASKING, YES, NO }

/** The table and each team's book places as the seat in turn began its plays, once it [drew] or before it picked up. Start over goes back to it. */
@Serializable
data class Laying(val table: Table, val books: Map<Set<Seat>, List<PileId>>, val drew: Boolean)

/** Where a round of a [BookGame] stands. */
interface BookState {
    val table: Table

    /** Each team's, of one seat or partners. */
    val scores: Scores

    /** Each team's book places, of which the last is empty for its next book. */
    val books: Map<Set<Seat>, List<PileId>>
    val turn: Seat
    val began: Laying

    /** Whether the seat in turn has drawn or picked up. */
    val drawn: Boolean
    val asked: Asked?

    /** The teams that have met the minimum to lay down. */
    val laidDown: Set<Set<Seat>>
    val notice: Notice?

    val teams: List<Set<Seat>> get() = scores.keys.toList()
    val everyone: List<Seat> get() = seats(teams.sumOf { it.size })

    fun next(seat: Seat): Seat = seat.after(everyone.size)
    fun teamOf(seat: Seat): Set<Seat> = scores.sideOf(seat)
    fun partner(seat: Seat): Seat? = teamOf(seat).singleOrNull { it != seat }
}

/**
 * A game of laying cards in [Book]s, which partners share. A turn draws or picks up from the discards, lays any number of cards, each book right
 * by the end of it, and then discards. A team's first books have to come to a minimum, all in one turn. What a book is worth, how the discards are
 * picked up and what lets a seat go out is each game's own.
 */
abstract class BookGame<S : BookState>(private val words: BookWords) : CardGame<S> {
    final override val hasHands = true

    private val bookLabel = capitalized(words.book)

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun place(number: Int) = PileId("meld$number")

    val startOver = Move.Say("Start over")
    val canIGoOut = Move.Say("Can I go out?")
    val yes = Move.Say("Yes")
    val no = Move.Say("No")

    protected abstract fun S.having(
        table: Table = this.table,
        books: Map<Set<Seat>, List<PileId>> = this.books,
        began: Laying = this.began,
        drawn: Boolean = this.drawn,
        asked: Asked? = this.asked,
        laidDown: Set<Set<Seat>> = this.laidDown,
        notice: Notice? = this.notice,
    ): S

    protected abstract fun bookOf(cards: List<Card>): Book

    /** What the first books of [team] have to come to. */
    protected abstract fun S.minimum(team: Set<Seat>): Int

    /** The piles that [seat] sees even with no cards in them, as one that its next move goes to, but for the [deck]. */
    protected abstract fun S.kept(seat: Seat): List<PileId>

    /** What a turn may start with in place of a pickup, if anything. */
    protected abstract fun S.draw(seat: Seat): Choice<S>?

    protected abstract fun S.pickups(seat: Seat): List<Choice<S>>

    /** The [pickups] as they may be tried. */
    protected abstract fun S.pickupTries(seat: Seat): List<Try>

    protected abstract fun S.mayAsk(seat: Seat): Boolean

    /** As few cards as [seat] may be left with in any case, once it has laid some. */
    protected abstract fun S.fewest(seat: Seat): Int

    /** Why [seat] may not be left with the cards it holds now, fewer than [fewest], if it may not. */
    protected abstract fun S.whyNotSoFew(seat: Seat): String?

    /** Why a [card] that fits book [id] by itself may not go there for what else lies on the table. */
    protected open fun S.whyNotThere(id: PileId, card: Card): String? = null

    protected abstract fun S.whyNotDiscard(seat: Seat): String?

    /** What comes of [seat] having laid cards. */
    protected abstract fun S.laid(seat: Seat): S

    /** What else goes back as the seat in turn starts over. */
    protected open fun S.startedOver(): S = this

    protected abstract fun S.discarding(seat: Seat, at: Int): S

    protected fun worth(name: String, worth: String, vararg cards: Card) = Worth(name, worth, PieceKind.CARD, cards.asList())

    override fun table(state: S) = state.table

    override fun teams(state: S) = state.teams.filter { it.size > 1 }

    /** Places for so many books of each of [teams], with [laid] in them, and those that each team has, of which the last is empty. */
    protected fun placed(teams: List<Set<Seat>>, laid: List<List<List<Card>>>, perTeam: Int): Pair<Map<PileId, Pile>, Map<Set<Seat>, List<PileId>>> {
        val taken = teams.flatMapIndexed { index, team -> (laid.getOrElse(index) { emptyList() } + listOf(emptyList())).map { team to it } }
        val piles = (1..perTeam * teams.size).associate { number ->
            val (team, cards) = taken.getOrNull(number - 1) ?: (null to emptyList())

            place(number) to Pile(cards, Faces.UP, bookLabel, PileLayout.ROW, team?.let { PilePlace.Owned(it.first()) } ?: PilePlace.AtSeat)
        }

        return piles to taken.mapIndexed { index, (team, _) -> team to place(index + 1) }.groupBy({ it.first }, { it.second })
    }

    /** Only the piles that hold cards or are [kept], and each closed book squared up, which says its kind only where its top card can't. */
    override fun view(state: S, seat: Seat): TableView {
        val kept = state.kept(seat) + deck
        val view = super.view(state, seat)

        return view.copy(
            piles = view.piles.filter { it.pieces.isNotEmpty() || it.id in kept }.map { pile ->
                val book = if (pile.label == bookLabel) state.book(pile.id) else null

                if (book?.isClosed == true) pile.copy(label = if (book.isToldByTop) "" else capitalized(book.kind), layout = PileLayout.STACK) else pile
            },
        )
    }

    /** What [seat] may do while a round is played. */
    protected fun S.playing(seat: Seat): List<Choice<S>> = when {
        asked == Asked.ASKING -> if (seat == partner(turn)) listOf(yes.then { answered(Asked.YES) }, no.then { answered(Asked.NO) }) else emptyList()
        seat != turn -> emptyList()
        !drawn -> listOfNotNull(draw(seat), asking(seat)) + pickups(seat)
        else -> plays(seat) + listOfNotNull(asking(seat), startOver.then { startingOver() }.takeIf { table != began.table }) + discards(seat)
    }

    /** Where to pick up, which book to lay in and what to discard is the seat's to find. */
    protected fun S.trying(seat: Seat): List<Try> {
        if (seat != turn) return emptyList()
        if (!drawn) return listOfNotNull(draw(seat)?.let { Try(it.move, always = it.move is Move.Flip) }) + pickupTries(seat)

        val held = table[hand(seat)].size
        if (held == 0) return emptyList()

        return books.getValue(teamOf(seat)).map { id -> tryAny(hand(seat), held, id, most = held, always = true) { whyNotLay(seat, it, id).orEmpty() } } + tryAny(hand(seat), held, discard, always = true) { whyNotDiscard(seat).orEmpty() }
    }

    protected fun S.book(id: PileId): Book = bookOf(table[id])

    /** The books that [team] has closed. */
    protected fun S.closed(team: Set<Seat>): List<Book> = books.getValue(team).map { book(it) }.filter { it.isClosed }

    /** What is wrong with a book of the team in turn, if anything. */
    protected val S.bookFault: String? get() = books.getValue(teamOf(turn)).firstNotNullOfOrNull { book(it).fault(began.table[it]) }

    /** Why the seat in turn may not end its turn yet, if it may not: a book is wrong, or its team's first play is short of the minimum. */
    protected val S.fault: String? get() {
        val team = teamOf(turn)
        val played = books.getValue(team).sumOf { book(it).cardPoints }

        return bookFault ?: "$played of the ${minimum(team)} points to lay down".takeIf { team !in laidDown && played in 1 until minimum(team) }
    }

    /** Why [card] may not go in book [id], if it never could be right there. */
    protected fun S.refusal(id: PileId, card: Card): String? = book(id).refusal(card) ?: whyNotThere(id, card)

    private fun S.whyNotLay(seat: Seat, positions: List<Int>, id: PileId): String? {
        val held = table[hand(seat)]

        return positions.firstNotNullOfOrNull { refusal(id, held[it]) } ?: whyNotLeave(seat, held.size - positions.size) { laidIn(seat, positions, id) }
    }

    /** Why [seat] may not be left [left] cards, with the table as [after] has it, if it may not. */
    protected fun S.whyNotLeave(seat: Seat, left: Int, after: () -> S): String? = if (left >= fewest(seat)) null else after().whyNotSoFew(seat)

    /** Where Start over goes back to from here on. */
    protected fun S.settled(): S = having(began = Laying(table, books, drawn))

    /** With [seat]'s team laid down once its books hold cards, which a turn can leave them holding only with the minimum met. */
    protected fun S.layingDown(seat: Seat): S = teamOf(seat).let { team -> if (books.getValue(team).any { table[it].isNotEmpty() }) having(laidDown = laidDown + listOf(team)) else this }

    /** Once cards go to book [id]: squared up if it is closed, and another place for the team's next book if it was the empty one. */
    protected fun S.filled(seat: Seat, id: PileId): S {
        val team = teamOf(seat)
        val places = books.getValue(team)
        val free = place(books.values.sumOf { it.size } + 1).takeIf { id == places.last() && it in table.ids }
        val squared = book(id).toTop?.let { table.move(id, listOf(it), hand(seat)).moveTop(hand(seat), 1, id) } ?: table

        return if (free == null) having(table = squared) else having(table = squared.owned(free, team.first()), books = books + (team to places + free))
    }

    private fun S.startingOver() = having(table = began.table, books = began.books, drawn = began.drew, notice = Notice("starts over", turn)).startedOver()

    private fun S.asking(seat: Seat): Choice<S>? = canIGoOut.then { having(asked = Asked.ASKING, notice = Notice("asks, \"Can I go out?\"", seat)) }
        .takeIf { partner(seat) != null && asked == null && mayAsk(seat) }

    private fun S.answered(answer: Asked) = having(asked = answer, notice = Notice(if (answer == Asked.YES) "says yes" else "says no", partner(turn)))

    /** Any cards that may be part of each book, keeping [fewest], and the plays that keep fewer where that is allowed. */
    private fun S.plays(seat: Seat): List<Choice<S>> {
        val held = table[hand(seat)]
        val most = held.size - fewest(seat)
        val fewer = (0 until minOf(fewest(seat), held.size)).flatMap { held.indices.toList().choose(it) }.map { kept -> held.indices - kept.toSet() }

        return books.getValue(teamOf(seat)).flatMap { id ->
            val fitting = held.indices.filter { refusal(id, held[it]) == null }
            val some = Move.Play(hand(seat), fitting, id, minOf(most, fitting.size)).takeIf { fitting.isNotEmpty() && most >= 1 }
            val last = fewer.filter { fitting.containsAll(it) && bookOf(table[id] + it.map(held::get)).fault(began.table[id]) == null }
                .map { Move.Play(hand(seat), it, id) }
                .filter { whyNotLay(seat, it.positions, id) == null }

            (listOfNotNull(some) + last).map { play -> play.then { laying(seat, it) } }
        }
    }

    /** [seat]'s cards at [positions] in book [id]. */
    private fun S.laidIn(seat: Seat, positions: List<Int>, id: PileId) = having(table = table.move(hand(seat), positions, id)).filled(seat, id)

    private fun S.laying(seat: Seat, play: Move.Play): S {
        val cards = play.positions.map(table[hand(seat)]::get)
        val laid = laidIn(seat, play.positions, play.to)
        val book = laid.book(play.to)
        val told = if (book.isClosed && !book(play.to).isClosed) "closes a ${book.kind} ${words.closed} of ${checkNotNull(book.rank).plural}" else "lays ${cards.joinToString()}"

        return laid.having(notice = Notice(told, seat)).laid(seat)
    }

    private fun S.discards(seat: Seat): List<Choice<S>> =
        if (whyNotDiscard(seat) != null) emptyList() else table[hand(seat)].indices.map { at -> Move.Play(hand(seat), listOf(at), discard).then { discarding(seat, at) } }
}
