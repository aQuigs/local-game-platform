package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.nextRound
import kotlin.random.Random

/**
 * A player of [game] with some sense, from what its seat sees: it takes the discards with a play that says [pickUp] when it can, lays every book it
 * can with a wild card only to make or finish one, and discards what it needs least. Its team's first books it starts only with the minimum in hand, and
 * it lays down to as few cards as [keeping]. Where it may not discard, as once told to go out, it lays any card it can, and then starts over. Now and then it does anything at all. Cards played at random seldom make a book, and nobody would ever go out.
 */
class BookPlay(private val game: BookGame<*>, private val pickUp: String, private val bookOf: (List<Card>) -> Book, private val keeping: Snapshot.(Seat) -> Int = { 1 }) {
    fun choose(snapshot: Snapshot, random: Random): Move = with(snapshot) {
        val any = moves.random(random).let { if (it is Move.Play && it.most != null) it.copy(positions = it.positions.shuffled(random).take(random.nextInt(1, it.most!! + 1)).sorted()) else it }
        val plays = moves.filterIsInstance<Move.Play>()
        val (discards, lays) = plays.filter { it.word == null }.partition { it.to == game.discard }
        val seat = plays.firstNotNullOfOrNull { it.from.seat }
        val held = seat?.let { cardsOf(game.hand(it)) }.orEmpty()
        val minimum = view.facts.firstOrNull { it.label == "Lay down" && seat in it.seats }?.value?.toInt()

        /** Whether the cards [used] and those at hand make the minimum, if it still has one to meet, with [top] among them. */
        fun canLayDown(used: List<Int> = emptyList(), top: Card? = null): Boolean {
            if (minimum == null) return true

            val rest = held.filterIndexed { at, _ -> at !in used }
            val planned = rest.planned().flatten()

            return bookOf(used.map(held::get) + listOfNotNull(top) + planned).cardPoints >= minimum && planned.size <= rest.size - 2
        }

        when {
            random.nextInt(20) == 0 -> any
            game.yes in moves -> if (random.nextInt(4) > 0) game.yes else game.no
            game.canIGoOut in moves && random.nextInt(3) == 0 -> game.canIGoOut
            else -> plays.firstOrNull { it.word == pickUp && canLayDown(it.positions, cardsOf(game.discard).last()) }
                ?: moves.firstOrNull { it is Move.Flip || it == nextRound || it == nextHand }
                ?: lays.firstOrNull { it.most == null }
                ?: lays.mapNotNull { it.sensible(held, cardsOf(it.to), most = minOf(checkNotNull(it.most), held.size - keeping(checkNotNull(seat)))) }.maxByOrNull { it.positions.size }?.takeIf { game.startOver in moves || canLayDown() }
                ?: discards.minByOrNull { held.need(held[it.positions.single()]) }
                ?: lays.randomOrNull(random)?.let { it.copy(positions = listOf(it.positions.random(random))) }
                ?: game.startOver.takeIf { it in moves }
                ?: any
        }
    }

    private fun Snapshot.cardsOf(pile: PileId) = view.pile(pile)?.pieces.orEmpty().filterIsInstance<Card>()

    /** The books in a hand: every rank of three naturals or more, or two and a wild. */
    private fun List<Card>.planned(): List<List<Card>> {
        val wilds = filter { it.isWild }.iterator()

        return filterNot { it.isWild || it.rank == Rank.THREE }.groupBy { it.rank }.values.filter { it.size >= 2 }.mapNotNull { if (it.size >= 3) it else if (wilds.hasNext()) it + wilds.next() else null }
    }

    /** What of [held] it plays to a book of [there]: a new one from its plan, or every natural, with wilds where they close it and no pair needs them. */
    private fun Move.Play.sensible(held: List<Card>, there: List<Card>, most: Int): Move.Play? {
        val chosen = if (there.isEmpty()) {
            held.positionsOf(positions.map(held::get).planned().firstOrNull().orEmpty()).takeIf { it.size in 3..most }.orEmpty()
        } else {
            val (wilds, naturals) = positions.partition { held[it].isWild }
            val closing = wilds.take((Book.CLOSED - there.size - naturals.size).coerceAtLeast(0))
            val pairs = held.filterNot { it.isWild || it.rank == Rank.THREE }.groupBy { it.rank }.count { it.value.size == 2 }
            val closes = wilds.size - closing.size >= pairs && bookOf(there + (naturals + closing).map(held::get)).run { isClosed && fault(there) == null }

            (if (closes) naturals + closing else naturals).take(most.coerceAtLeast(0)).sorted()
        }

        return copy(positions = chosen).takeIf { chosen.isNotEmpty() }
    }

    /** Threes it needs least, red ones before black, then a card it holds fewest of, and a wild most. */
    private fun List<Card>.need(card: Card) = when {
        card.rank == Rank.THREE -> if (card.suit.isRed) -2 else -1
        card.isWild -> 1_000
        else -> count { it.rank == card.rank } * 10 + bookOf(listOf(card)).cardPoints / 10
    }
}
