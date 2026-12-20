package com.sqftware.gamenight.games.golf

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

data class GolfState(
    val table: Table,
    val rules: Rules,
    /** Which hole is on the table. */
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
 * Golf: each seat has six cards or four, most of them face down, and swaps them one at a time for lower ones. The lowest total
 * over all the holes wins.
 */
object Golf : CardGame<GolfState> {
    val holesOption = RuleOption.Pick("golf.holes", "Holes", choices = listOf(3, 6, 9), default = 9)
    val cardsOption = RuleOption.Pick("golf.cards", "Cards each", choices = listOf(4, 6), default = 6)
    val twos = RuleOption.Switch("golf.twos", "A 2 takes away 2", default = true)
    val jokers = RuleOption.Switch("golf.jokers", "Jokers take away 5", default = false)

    override val name = "Golf"
    override val players = 2..5
    override val options = listOf(holesOption, cardsOption, twos, jokers)
    override val inPlay = MidGame(50, deal = 2)
    override val hasHands = false

    private const val COLUMN = 2
    private const val TURNED_AT_FIRST = 2

    override fun howToPlay(rules: Rules) = paragraphs(
        "Have the lowest score after ${rules[holesOption]} holes. Each hole, you get " +
            "${if (rules[cardsOption] == 6) "six cards face down in three" else "four cards face down in two"} columns of two. Turn over any two to begin.",
        "On your turn, draw a card from the deck or the discard pile. Swap it for any of yours, face up or face down, " +
            "and that card is discarded. If you drew from the deck, you can discard the card you drew instead.",
        "Once someone's cards are all face up, everyone else gets one more turn. Then all the cards are turned over and scored.",
        listOfNotNull("An ace scores 1", "a 2 takes away 2".takeIf { rules[twos] }, "a joker takes away 5".takeIf { rules[jokers] }).joinToString() +
            ", and a king scores nothing. Jacks and queens score 10, and other cards what they say. " +
            "Two of the same rank in a column score nothing${if (rules[jokers]) ", unless they're jokers" else ""}.",
    )

    val nextHole = Move.Say("Next hole")

    val deck = PileId("deck")
    val discard = PileId("discard")

    fun drawn(seat: Seat) = PileId("drawn", seat)

    /** A seat's cards, a pile each, with the two of a column together. */
    fun spots(seat: Seat, rules: Rules): List<PileId> = columns(seat, rules).flatMap { it.toList() }

    private fun columns(seat: Seat, rules: Rules) = (1..rules[cardsOption] / COLUMN).map { PileId("lower$it", seat) to PileId("upper$it", seat) }

    override fun start(players: Int, rules: Rules, seed: Long): GolfState = laidOut(players, pack(jokers = rules[jokers]), rules, seed).shuffled().dealt()

    /** A game with all its [cards] in the deck, bottom card first, ready for its first hole to be [dealt]. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): GolfState {
        val piles = buildMap {
            for (seat in seats(players)) {
                for ((lower, upper) in columns(seat, rules)) {
                    put(lower, Pile(emptyList(), Faces.DOWN, label = ""))
                    put(upper, Pile(emptyList(), Faces.DOWN, label = "", place = PilePlace.Over(lower)))
                }
                put(drawn(seat), Pile(emptyList(), Faces.UP, "Drawn"))
            }
            put(deck, Pile(cards, Faces.DOWN, "Deck"))
            put(discard, Pile(emptyList(), Faces.UP, "Discard"))
        }
        val scores = seats(players).associateWith { 0 }

        return GolfState(Table(piles), rules, hole = 1, seed, turn = null, fromDeck = false, out = null, scores)
    }

    override fun table(state: GolfState) = state.table

    override fun notice(state: GolfState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.isHoleOver -> state.holeWinner?.let { Notice("wins the hole", it) } ?: Notice("The hole is tied")
        // To seats that have, too: one phone for everyone shows only what the first seat is told
        state.turn == null -> Notice("Everyone turns over two cards")
        else -> state.out?.let { Notice("is out: one more turn for everyone else", it) }
    }

    override fun facts(state: GolfState, seat: Seat): List<Fact> = buildList {
        add(Fact("Hole", "${state.hole} of ${state.rules[holesOption]}"))
        for ((owner, score) in state.scores) {
            val hole = state.holeScore(owner)

            if (state.isHoleOver) {
                add(Fact("Score", "$score", setOf(owner)))
                add(Fact("This hole", "$hole", setOf(owner)))
            } else {
                add(Fact("Score", "$score (${if (hole < 0) "" else "+"}$hole)", setOf(owner)))
            }
        }
    }

    override fun view(state: GolfState, seat: Seat): TableView = super.view(state, seat).copy(ask = if (state.turn == null && !state.isHoleOver) "Turn over any two cards" else "")

    override fun choices(state: GolfState, seat: Seat): List<Choice<GolfState>> = when {
        state.isHoleOver -> listOf(nextHole.together { state.copy(hole = state.hole + 1).shuffled().dealt() })
        state.hasToTurn(seat) -> state.faceDown(seat).map { spot -> Move.Flip(spot, spot).then { state.turning(spot) } }
        seat != state.turn -> emptyList()
        state.table[drawn(seat)].isEmpty() -> listOf(deck, discard).map { from -> Move.Flip(from, drawn(seat)).then { state.drawing(seat, from) } }
        else -> state.swaps(seat) + state.discards(seat)
    }

    override fun outcome(state: GolfState): Outcome? =
        if (state.isHoleOver && state.hole == state.rules[holesOption]) placedByLowest(state.players, score = state.scores::getValue) else null

    override val stats: Stats<GolfState> = Stats(
        count("Holes won") { seat -> isHoleDone && after.holeWinner == seat },
        count("First out") { seat -> isHoleDone && after.out == seat },
        fewest("Best hole") { seat -> if (isHoleDone) after.holeScore(seat) else null },
        most("Worst hole") { seat -> if (isHoleDone) after.holeScore(seat) else null },
        drawsFrom(discard, "Discards taken"),
        rounds = Rounds("hole", points = { state -> state.scores.mapKeys { setOf(it.key) } }) { isHoleDone },
    )

    private val Change<GolfState>.isHoleDone get() = starts { it.isHoleOver }

    private val GolfState.everySpot get() = scores.keys.flatMap { spots(it, rules) }

    private fun GolfState.allTurned(faces: Faces) = everySpot.fold(table) { table, spot -> table.turned(spot, faces) }

    private fun GolfState.faceDown(seat: Seat) = spots(seat, rules).filter { table.faces(it) == Faces.DOWN }

    private fun GolfState.hasToTurn(seat: Seat) = turn == null && rules[cardsOption] - faceDown(seat).size < TURNED_AT_FIRST

    /** What the cards of [seat] that are face up score. */
    private fun GolfState.holeScore(seat: Seat): Int = columns(seat, rules).sumOf { column ->
        val ranks = column.toList().filter { table.faces(it) == Faces.UP }.flatMap { table[it] }.map { it.rank }
        val isPair = ranks.size == COLUMN && ranks.distinct().size == 1

        if (isPair && Rank.JOKER !in ranks) 0 else ranks.sumOf { points(it) }
    }

    private val GolfState.holeWinner: Seat? get() = placedByLowest(players) { holeScore(it) }.places.first().singleOrNull()

    private fun GolfState.points(rank: Rank) = when (rank) {
        Rank.TWO -> if (rules[twos]) -2 else 2
        Rank.KING -> 0
        Rank.JOKER -> -5
        else -> rank.aceLow.coerceAtMost(10)
    }

    private fun GolfState.turning(spot: PileId): GolfState {
        val turned = copy(table = table.turned(spot, Faces.UP))

        // Another seat starts each hole
        return if (scores.keys.any { turned.hasToTurn(it) }) turned else turned.copy(turn = Seat((hole - 1) % players))
    }

    private fun GolfState.drawing(seat: Seat, from: PileId) = copy(table = table.moveTop(from, 1, drawn(seat)), fromDeck = from == deck)

    private fun GolfState.swaps(seat: Seat) = spots(seat, rules).map { spot ->
        Move.Play(drawn(seat), listOf(0), spot).then { placed(seat, table.moveAll(spot, discard).moveAll(drawn(seat), spot).turned(spot, Faces.UP)) }
    }

    private fun GolfState.discards(seat: Seat) =
        listOf(Move.Play(drawn(seat), listOf(0), discard).then { placed(seat, table.moveAll(drawn(seat), discard)) }).filter { fromDeck }

    /** [seat] has put the card it drew somewhere, which leaves the table as [placed]. */
    private fun GolfState.placed(seat: Seat, placed: Table): GolfState {
        val after = copy(table = placed)
        val out = out ?: seat.takeIf { after.faceDown(it).isEmpty() }
        val next = scores.keys.inTurnAfter(seat).first().takeIf { it != out }

        return after.copy(out = out, turn = next).run { if (isHoleOver) scored() else restocked() }
    }

    private fun GolfState.scored() = copy(table = allTurned(Faces.UP)).run { copy(scores = scores.mapValues { (seat, score) -> score + holeScore(seat) }) }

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
