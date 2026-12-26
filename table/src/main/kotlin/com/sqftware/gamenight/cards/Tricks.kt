package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What a seat owes a trick that another led, as far as its cards allow, from the least to the most. */
enum class Duty {
    /** Nothing: any card will do. */
    NONE,

    /** To play a card of the suit led. */
    FOLLOW,

    /** To play a trump for want of the suit led, and to beat the best card so far where trump was led. */
    TRUMP,

    /** To play a trump for want of the suit led, and either way to beat the best card so far. */
    WIN,
}

/** How a game reads the cards of a trick: the suit that beats the others, the suit a card counts as, how high it stands in it, and the [duty] of those who follow. */
class CardOrder(val trump: Suit? = null, val suit: (Card) -> Suit = Card::suit, val height: (Card) -> Int = { it.rank.ordinal }, val duty: Duty = Duty.FOLLOW) {
    /** Whether [card] would take a trick from [best], which led it or has taken it so far. */
    fun beats(card: Card, best: Card): Boolean = if (suit(card) == suit(best)) height(card) > height(best) else suit(card) == trump
}

/**
 * A hand being played for tricks by the seats [playing]: each plays a card that its [Duty] allows, and the
 * highest trump wins, or failing any the highest card of that suit, of two alike the first. A finished trick has a [winner], and lies on the table until
 * that seat collects it, and then leads the next. The last of a hand is left for the next deal to gather. The hand of the seat
 * [exposed], if any, lies face up for another to play from.
 */
@Serializable
data class Tricks(val table: Table, val playing: List<Seat>, val leader: Seat, val winner: Seat? = null, val exposed: Seat? = null) {
    /** The card to follow, or null when the next card played leads a trick. */
    val led: Card? get() = if (winner == null) table[played(leader)].firstOrNull() else null

    val over: Boolean get() = winner != null && playing.all { table[held(it)].isEmpty() }

    val turn: Seat? get() = if (over) null else winner ?: (listOf(leader) + playing.inTurnAfter(leader)).first { table[played(it)].isEmpty() }

    val firstTrick: Boolean get() = winner == null && playing.all { table[won(it)].isEmpty() }

    /** Whether any card that [breaks] a suit has been played, which in some games lets that suit lead. */
    fun isBroken(breaks: (Card) -> Boolean): Boolean = playing.any { seat -> (table[won(seat)] + table[played(seat)]).any(breaks) }

    /** Every card [seat] has won, with those of a trick still on the table. */
    fun captured(seat: Seat): List<Card> = table[won(seat)] + if (seat == winner) playing.flatMap { table[played(it)] } else emptyList()

    fun taken(seat: Seat): Int = captured(seat).size / playing.size

    fun taken(side: Set<Seat>): Int = side.sumOf { taken(it) }

    /** What the [winner] of a trick says to take it. */
    val collecting: Move get() = collect(playing.map(::played))

    /** A card that is [barred] may be played only by a seat that has no other to play. [after] is the game's state once its tricks stand as given. */
    fun <S> choices(seat: Seat, order: CardOrder, barred: (Card) -> Boolean = { false }, after: (Tricks) -> S): List<Choice<S>> {
        if (seat != turn) {
            return emptyList()
        }

        if (winner != null) {
            // Never the last trick, so [after] sees a hand end only as its last card is played
            return listOf(collecting.then { after(collected()) })
        }

        return plays(seat, order, barred).map { it.then { play -> after(played(play, order)) } }
    }

    /**
     * The cards [seat] may set aside for its turn in this trick while others play to it first: those that follow the suit led, once it is, and
     * are not [barred] to a seat that follows. Never the [exposed] hand.
     */
    fun premoves(seat: Seat, order: CardOrder, barred: (Card) -> Boolean = { false }): List<Premove> =
        if (winner != null || seat == turn || seat == exposed || seat !in playing || table[played(seat)].isNotEmpty()) emptyList() else plays(seat, order, barred).map { Premove(it) }

    private fun plays(seat: Seat, order: CardOrder, barred: (Card) -> Boolean): List<Move.Play> {
        val held = table[held(seat)]
        val following = following(seat, order)

        return following.filterNot { barred(held[it]) }.ifEmpty { following }.map { Move.Play(held(seat), listOf(it), played(seat)) }
    }

    /** Whether [seat] is to play, and holds a card that it could but for its being [barred]. */
    fun holdsBack(seat: Seat, order: CardOrder, barred: (Card) -> Boolean): Boolean =
        seat == turn && winner == null && following(seat, order).map { barred(table[held(seat)][it]) }.distinct().size > 1

    /** The positions of the cards [seat] holds of the suit led, or of all of them where it has none or leads, less those that its [Duty] rules out. */
    private fun following(seat: Seat, order: CardOrder): List<Int> {
        val held = table[held(seat)]
        val all = held.indices.toList()
        val led = led?.let(order.suit) ?: return all
        val best = table[played(best(order))].single()

        fun List<Int>.owing(duty: Duty, isOwed: (Card) -> Boolean) = if (order.duty < duty) this else filter { isOwed(held[it]) }.ifEmpty { this }

        return all.owing(Duty.FOLLOW) { order.suit(it) == led }
            .owing(Duty.TRUMP) { order.suit(it) == order.trump }
            .owing(if (led == order.trump) Duty.TRUMP else Duty.WIN) { order.beats(it, best) }
    }

    fun played(move: Move.Play, order: CardOrder): Tricks {
        val laid = copy(table = table.move(move.from, move.positions, move.to))

        return if (playing.any { laid.table[played(it)].isEmpty() }) laid else laid.copy(winner = laid.best(order))
    }

    /** With the top card of [from] turned up, if any is left. */
    fun turningUp(from: PileId = undealt): Tricks = copy(table = table.moveTop(from, minOf(1, table[from].size), turnedUp))

    private fun held(seat: Seat) = if (seat == exposed) laid else hand(seat)

    /** With the trick on the table put on [into], for its winner to lead the next. */
    fun collected(into: PileId = won(checkNotNull(winner))): Tricks =
        copy(table = playing.fold(table) { table, seat -> table.moveAll(played(seat), into) }, leader = checkNotNull(winner), winner = null)

    /** Whose card of those played wins so far. */
    private fun best(order: CardOrder): Seat {
        fun card(seat: Seat) = table[played(seat)].single()

        return playing.inTurnAfter(leader).filter { table[played(it)].isNotEmpty() }.fold(leader) { best, seat -> if (order.beats(card(seat), card(best))) seat else best }
    }

    companion object {
        fun hand(seat: Seat) = PileId("hand", seat)

        /** The card a seat has played to the trick on the table. */
        fun played(seat: Seat) = PileId("played", seat)

        fun won(seat: Seat) = PileId("won", seat)

        /** Where the hand that is [exposed] lies. */
        val laid = PileId("laid")

        /** The cards nobody was dealt. */
        val undealt = PileId("undealt")

        /** A card turned up to offer or set the trump suit, in a game that has one. */
        val turnedUp = PileId("turnedUp")

        fun turnedUpPile(cards: List<Card> = emptyList()) = turnedUp to Pile(cards, Faces.UP, "Turned up", place = PilePlace.InMiddle)

        /** The cards a seat is about to pass, which only it sees, until it has picked them all. */
        fun passed(seat: Seat) = PileId("passed", seat)

        fun passedPiles(seats: List<Seat>) = seats.associate { passed(it) to Pile(emptyList(), Faces.OWNER, "To pass", PileLayout.ROW, PilePlace.InMiddle) }

        /** A table with [hands] on it and whatever piles a game has besides. [label] is what it calls the cards [undealt]. */
        fun table(hands: List<List<Card>>, undealt: List<Card>, label: String, others: Map<PileId, Pile> = emptyMap()): Table {
            val piles = buildMap {
                hands.forEachIndexed { index, cards ->
                    put(hand(Seat(index)), Pile(cards, Faces.OWNER, "Hand", PileLayout.SPREAD))
                    put(played(Seat(index)), Pile(emptyList(), Faces.UP, "Card", PileLayout.ROW, PilePlace.InMiddle))
                    put(won(Seat(index)), Pile(emptyList(), Faces.DOWN, "Won"))
                }
                put(Tricks.undealt, Pile(undealt, Faces.DOWN, label, PileLayout.ASIDE))
            }

            return Table(piles + others)
        }

        /** Gathers and shuffles the pack, less the cards a game plays [without], and deals [each] of it to every seat of [to]. */
        fun dealt(table: Table, to: List<Seat>, each: Int, leader: Seat, random: Random, without: Set<Card> = emptySet()): Tricks {
            val stack = won(leader)
            val gathered = table.gathered(stack)
            val inPlay = gathered.move(stack, gathered[stack].indices.filter { gathered[stack][it] in without }, undealt)

            return Tricks(inPlay.shuffle(stack, random).dealt(stack, to.map(::hand), each).moveAll(stack, undealt), to, leader)
        }
    }
}
