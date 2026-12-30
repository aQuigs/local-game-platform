package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Confidence
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.seats
import kotlinx.coroutines.flow.MutableStateFlow

/** What one seat holds: so many cards in hand, the cards it has laid face up, and so many nobody has seen. */
data class Holding(val hand: Int = 3, val up: String = "", val down: Int = 3)

/**
 * A table of the kind a game with hands deals, laid out by hand as [me] sees it: each seat has a hand only it sees, cards
 * laid face up over cards nobody sees, around a deck, a pile played on and cards burned. No rules stand behind it. A test
 * says what lies where and which moves are legal, which is all a table screen is ever told.
 */
class HandTable(players: Int, val me: Seat = Seat(0)) {
    val seats = seats(players)
    val players = seats.map { Player(it, NAMES[it.index]) }
    val deck = PileId("deck")
    val pile = PileId("pile")
    val burned = PileId("burned")

    fun hand(seat: Seat = me) = PileId("hand", seat)

    fun up(seat: Seat = me) = PileId("up", seat)

    fun down(seat: Seat = me) = PileId("down", seat)

    /** [hand] and [up] are [me]'s cards, written bottom first; [others] says what every other seat holds. */
    fun view(
        hand: String,
        up: String = "4D JC 2S",
        down: Int = 3,
        others: (Seat) -> Holding = { Holding(up = FACE_UP[it.index]) },
        deck: Int = 20,
        pile: String = "9C 5H 6C",
        burned: Int = 0,
        notice: Notice? = null,
    ): TableView {
        val mine = listOf(
            PileView(hand(), "Hand", PileLayout.SPREAD, cards(hand)),
            PileView(up(), "Face up", PileLayout.ROW, cards(up), PilePlace.Over(down())),
            PileView(down(), "Face down", PileLayout.ROW, hidden(down)),
        )
        val theirs = seats.filter { it != me }.flatMap { seat ->
            val holding = others(seat)

            listOf(
                PileView(hand(seat), "Hand", PileLayout.SPREAD, hidden(holding.hand)),
                PileView(up(seat), "Face up", PileLayout.ROW, cards(holding.up), PilePlace.Over(down(seat))),
                PileView(down(seat), "Face down", PileLayout.ROW, hidden(holding.down)),
            )
        }
        val shared = listOf(
            PileView(this.deck, "Deck", PileLayout.STACK, hidden(deck)),
            PileView(this.pile, "Pile", PileLayout.HEAP, cards(pile)),
            PileView(this.burned, "Burned", PileLayout.ASIDE, hidden(burned)),
        )

        return TableView(mine + theirs + shared, notice)
    }

    /** A play of [me]'s cards at [positions] in [from], onto the pile unless told otherwise. */
    fun play(vararg positions: Int, from: PileId = hand(), to: PileId = pile) = Move.Play(from, positions.toList(), to)

    /** Every way of laying [count] of the first [of] cards in hand face up. */
    fun laying(count: Int, of: Int): List<Move> = (0 until of).toList().choose(count).map { Move.Play(hand(), it, up()) }

    val take get() = Move.Take(pile, hand())

    private fun hidden(count: Int) = List<Card?>(count) { null }

    private fun List<Int>.choose(count: Int): List<List<Int>> = when {
        count == 0 -> listOf(emptyList())
        isEmpty() -> emptyList()
        else -> drop(1).choose(count - 1).map { listOf(first()) + it } + drop(1).choose(count)
    }

    companion object {
        val NAMES = listOf("Ann", "Bea", "Cy", "Dee", "Eve", "Fay", "Gus", "Hal", "Ida", "Jon", "Kim", "Lou", "Max", "Ned", "Ola", "Pam")
        private val FACE_UP = listOf("4D JC 2S", "KD 3S 8H", "10C QH 5D", "AS 7C 2D", "6S JH 9S")

        /** As many cards as asked, none of them twice, for a hand long enough to try a screen. */
        fun many(count: Int): String = standardDeck().shuffled(kotlin.random.Random(7)).take(count).joinToString(" ") { card ->
            card.rank.symbol + card.suit.name.first()
        }
    }
}

fun TableView.with(pile: PileId, change: PileView.() -> PileView) = copy(piles = piles.map { if (it.id == pile) it.change() else it })

fun TableView.withGaps(pile: PileId, vararg gaps: Int) = with(pile) { copy(gaps = gaps.toSet()) }

/**
 * [seat]'s link to a table that shows [view] and offers [moves], changed only by a test writing to [snapshots]. What its
 * player plays is kept in [played], since nothing answers it, and what they say in private in [confided], and how often they nudge in [nudged].
 */
class WrittenLink(
    override val seat: Seat,
    view: TableView,
    moves: List<Move> = emptyList(),
    toAct: Set<Seat> = if (moves.isEmpty()) emptySet() else setOf(seat),
    outcome: Outcome? = null,
    results: Results? = null,
) : SeatLink {
    override val snapshots = MutableStateFlow(Snapshot(version = 0, view, moves, offeredSince = 0, toAct, outcome, results = results))
    val played = mutableListOf<Move>()
    val used = mutableListOf<Feature>()
    val confided = mutableListOf<Pair<String, Set<Seat>>>()
    override val confidences = MutableStateFlow<List<Confidence>?>(null)
    override val nudges = MutableStateFlow(emptyMap<Seat, Seat?>())
    var nudged = 0

    override fun nudge() {
        nudged++
    }

    override fun confide(text: String, to: Set<Seat>) {
        confided += text to to
    }

    override fun play(move: Move, seen: Int) {
        played += move
    }

    override fun use(feature: Feature) {
        if (Move.Use(feature) in snapshots.value.moves) used += feature
    }
}
