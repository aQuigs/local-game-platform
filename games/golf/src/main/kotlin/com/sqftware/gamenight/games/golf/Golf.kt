package com.sqftware.gamenight.games.golf

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.placedByLowest
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class GolfState(
    val table: Table,
    /** How many holes the game lasts, and which of them is on the table. */
    val holes: Int,
    val hole: Int,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** Whose turn it is: nobody's while the seats turn over their first cards, nor once the hole is over. */
    val turn: Seat?,
    /** Whether the card last drawn came from the deck, and so may be discarded again. */
    val fromDeck: Boolean,
    /** The first seat with all its cards face up. Every other has one more turn after its. */
    val out: Seat?,
    /** What each seat has scored on the holes that are over. */
    val scores: Map<Seat, Int>,
) {
    val players: Int get() = scores.size

    val isHoleOver: Boolean get() = out != null && turn == null
}

/**
 * Golf: each seat has six cards, most of them face down, and swaps them one at a time for lower ones. The lowest total
 * over all the holes wins.
 */
object Golf : CardGame<GolfState> {
    val holesOption = RuleOption.Pick("golf.holes", "Holes", choices = listOf(3, 6, 9), default = 9)

    override val name = "Golf"
    override val players = 2..5
    override val options = listOf(holesOption)
    override val hasHands = false

    private const val COLUMNS = 3
    private const val TURNED_AT_FIRST = 2

    override fun howToPlay(rules: Rules) = listOf(
        "Have the lowest score after ${rules[holesOption]} holes. Each hole, you get six cards face down in three columns of two. " +
            "Turn over any two to begin.",
        "On your turn, draw a card from the deck or the discard pile. Swap it for any of your six, face up or face down, " +
            "and that card is discarded. If you drew from the deck, you can discard the card you drew instead.",
        "Once someone's cards are all face up, everyone else gets one more turn. Then all the cards are turned over and scored.",
        "An ace scores 1, a 2 takes away 2, and a king scores nothing. Jacks and queens score 10, and other cards what they say. " +
            "Two of the same rank in a column score nothing.",
    )

    val nextHole = CardMove.Say("Next hole")

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun drawn(seat: Seat) = PileId("drawn", seat)

    /** A seat's six cards, a pile each, with the two of a column together. */
    fun spots(seat: Seat): List<PileId> = columns(seat).flatMap { it.toList() }

    private fun columns(seat: Seat) = (1..COLUMNS).map { PileId("lower$it", seat) to PileId("upper$it", seat) }

    override fun start(players: Int, rules: Rules, seed: Long): GolfState = laidOut(players, standardDeck(), rules, seed).shuffled().dealt()

    /** A game with all its [cards] in the deck, bottom card first, ready for its first hole to be [dealt]. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): GolfState {
        val piles = buildMap {
            for (seat in seats(players)) {
                for ((lower, upper) in columns(seat)) {
                    put(lower, Pile(emptyList(), Faces.DOWN, label = ""))
                    put(upper, Pile(emptyList(), Faces.DOWN, label = "", place = PilePlace.Over(lower)))
                }
                put(drawn(seat), Pile(emptyList(), Faces.UP, "Drawn"))
            }
            put(deck, Pile(cards, Faces.DOWN, "Deck"))
            put(discard, Pile(emptyList(), Faces.UP, "Discard"))
        }
        val scores = seats(players).associateWith { 0 }

        return GolfState(Table(piles), rules[holesOption], hole = 1, seed, turn = null, fromDeck = false, out = null, scores)
    }

    override fun table(state: GolfState) = state.table

    override fun notice(state: GolfState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.isHoleOver -> state.holeWinner?.let { Notice("wins the hole", it) } ?: Notice("The hole is tied")
        // To seats that have, too: one phone for everyone shows only what the first seat is told
        state.turn == null -> Notice("Everyone turns over two cards")
        else -> state.out?.let { Notice("is out: one more turn for everyone else", it) }
    }

    override fun facts(state: GolfState, seat: Seat): List<Fact> = buildList {
        add(Fact("Hole", "${state.hole} of ${state.holes}"))
        for ((owner, score) in state.scores) {
            add(Fact("Score", "$score", setOf(owner)))
            if (state.isHoleOver) {
                add(Fact("This hole", "${state.holeScore(owner)}", setOf(owner)))
            }
        }
    }

    override fun legalMoves(state: GolfState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.isHoleOver -> listOf(nextHole)
        state.hasToTurn(seat) -> state.faceDown(seat).map { CardMove.Flip(it, it) }
        seat != state.turn -> emptyList()
        state.table[drawn(seat)].isEmpty() -> listOf(deck, discard).map { CardMove.Flip(it, drawn(seat)) }
        else -> (spots(seat) + listOf(discard).filter { state.fromDeck }).map { CardMove.Play(drawn(seat), listOf(0), it) }
    }

    override fun play(state: GolfState, seat: Seat, move: CardMove): GolfState = when (move) {
        is CardMove.Say -> state.copy(hole = state.hole + 1).shuffled().dealt()
        is CardMove.Flip -> if (move.from == move.to) state.turning(move.from) else state.drawing(move)
        is CardMove.Play -> state.placing(seat, move.to)
        is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Golf has no $move")
    }

    override fun outcome(state: GolfState): Outcome? =
        if (state.isHoleOver && state.hole == state.holes) placedByLowest(state.players, state.scores::getValue) else null

    private val GolfState.everySpot get() = scores.keys.flatMap(::spots)

    private fun GolfState.allTurned(faces: Faces) = everySpot.fold(table) { table, spot -> table.turned(spot, faces) }

    private fun GolfState.faceDown(seat: Seat) = spots(seat).filter { table.faces(it) == Faces.DOWN }

    private fun GolfState.hasToTurn(seat: Seat) = turn == null && spots(seat).size - faceDown(seat).size < TURNED_AT_FIRST

    private fun GolfState.holeScore(seat: Seat): Int = columns(seat).sumOf { (lower, upper) ->
        val ranks = (table[lower] + table[upper]).map { it.rank }

        if (ranks.distinct().size == 1) 0 else ranks.sumOf(::points)
    }

    private val GolfState.holeWinner: Seat? get() = placedByLowest(players) { holeScore(it) }.places.first().singleOrNull()

    private fun points(rank: Rank) = when (rank) {
        Rank.TWO -> -2
        Rank.KING -> 0
        else -> rank.aceLow.coerceAtMost(10)
    }

    private fun GolfState.turning(spot: PileId): GolfState {
        val turned = copy(table = table.turned(spot, Faces.UP))

        // Another seat starts each hole
        return if (scores.keys.any { turned.hasToTurn(it) }) turned else turned.copy(turn = Seat((hole - 1) % players))
    }

    private fun GolfState.drawing(move: CardMove.Flip) = copy(table = table.moveTop(move.from, 1, move.to), fromDeck = move.from == deck)

    private fun GolfState.placing(seat: Seat, to: PileId): GolfState {
        val placed = if (to == discard) table.moveAll(drawn(seat), discard) else table.moveAll(to, discard).moveAll(drawn(seat), to).turned(to, Faces.UP)
        val after = copy(table = placed)
        val out = out ?: seat.takeIf { after.faceDown(it).isEmpty() }
        val next = scores.keys.inTurnAfter(seat).first().takeIf { it != out }

        return after.copy(out = out, turn = next).run { if (isHoleOver) scored() else restocked() }
    }

    private fun GolfState.scored() = copy(table = allTurned(Faces.UP), scores = scores.mapValues { (seat, score) -> score + holeScore(seat) })

    /** A deck that runs out is made again of the discards, all but the one on top. */
    private fun GolfState.restocked(): GolfState =
        if (table[deck].isEmpty()) copy(table = table.move(discard, table[discard].indices.toList().dropLast(1), deck)).withDeckShuffled() else this

    private fun GolfState.shuffled() = copy(table = table.gathered(deck)).withDeckShuffled()

    private fun GolfState.withDeckShuffled(): GolfState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    internal fun GolfState.dealt(): GolfState =
        copy(table = allTurned(Faces.DOWN).dealt(deck, everySpot + discard, each = 1), turn = null, out = null)
}
