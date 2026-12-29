package com.sqftware.gamenight.games.jiujitsu

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.collect
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class JiuJitsuState(val table: Table, val rules: Rules, val players: Int)

/** Psychological Jiu-Jitsu: everyone holds the same thirteen cards, and bids one of them for each prize. */
object PsychologicalJiuJitsu : CardGame<JiuJitsuState> {
    val cancel = RuleOption.Switch("jiujitsu.cancel", "Tied bids cancel out", default = true)

    override val name = "Psychological Jiu-Jitsu"
    override val overview = "Everyone bids in secret for each prize, with the same thirteen cards. There's no luck in your hand, only guessing what the others will do."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = JiuJitsuState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 7
    override val options = listOf(cancel)
    override val inPlay get() = recorded
    override val hasHands = true

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")
    val prize = PileId("turnedUp")

    fun hand(seat: Seat) = PileId("hand", seat)
    fun bid(seat: Seat) = PileId("bid", seat)
    fun spent(seat: Seat) = PileId("discard", seat)
    fun won(seat: Seat) = PileId("winnings", seat)

    internal val prizes = suit(Suit.DIAMONDS)

    /** A suit for each seat, from as many packs as that takes. */
    internal fun hands(players: Int) = listOf(Suit.SPADES, Suit.CLUBS, Suit.HEARTS).let { suits -> List(players) { suit(suits[it % suits.size]) } }

    private fun suit(suit: Suit) = Rank.inSuit.map { Card(it, suit) }

    override fun start(players: Int, rules: Rules, seed: Long) = deal(hands(players), prizes.shuffled(Random(seed)), rules)

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, prizes: List<Card>, rules: Rules): JiuJitsuState {
        val piles = buildMap {
            put(deck, Pile(prizes, Faces.DOWN, "Prizes"))
            put(prize, Pile(emptyList(), Faces.UP, "Prize", PileLayout.ROW))
            for (seat in seats(hands.size)) {
                put(won(seat), Pile(emptyList(), Faces.UP, "Won", place = PilePlace.InMiddle))
                put(bid(seat), Pile(emptyList(), Faces.OWNER, "Bid", place = PilePlace.InMiddle))
                put(spent(seat), Pile(emptyList(), Faces.UP, "Spent", PileLayout.ROW))
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
        }

        return JiuJitsuState(Table(piles), rules, hands.size)
    }

    override fun table(state: JiuJitsuState) = state.table

    override fun hasLowAces(state: JiuJitsuState) = true

    override fun notice(state: JiuJitsuState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: with(state) {
        val winner = winner
        val points = points(prize)

        when {
            winner != null -> Notice("wins the bid", winner)
            isShown -> Notice(if (table[deck].isEmpty()) "A tie! Nobody wins" else "A tie! It stays for the next round")
            isPrizeDue -> null
            else -> Notice(if (points == 1) "Bid for 1 point" else "Bid for $points points")
        }
    }

    override fun facts(state: JiuJitsuState, seat: Seat) = state.everyone.map { Fact("Score", "${state.points(won(it))}", setOf(it)) }

    override fun choices(state: JiuJitsuState, seat: Seat): List<Choice<JiuJitsuState>> = with(state) {
        when {
            seat == winner -> listOf(collect(listOf(prize)).then { copy(table = table.moveAll(prize, won(seat))).cleared() })
            table[bid(seat)].isNotEmpty() -> emptyList()
            else -> table[hand(seat)].indices.map { at ->
                Move.Play(hand(seat), listOf(at), bid(seat), word = "Bid").then { copy(table = table.move(it.from, it.positions, it.to)) }
            }
        }
    }

    override fun onward(state: JiuJitsuState): JiuJitsuState? = with(state) {
        when {
            isPrizeDue -> copy(table = table.moveTop(deck, 1, prize))
            everyone.any { table[bid(it)].isEmpty() } -> null
            !isShown -> copy(table = everyone.fold(table) { table, seat -> table.turned(bid(seat), Faces.UP) })
            winner == null -> cleared()
            else -> null
        }
    }

    override fun outcome(state: JiuJitsuState): Outcome? = if (state.roundsLeft == 0) placedByHighest(state.players) { state.points(won(it)) } else null

    override val stats: Stats<JiuJitsuState> = Stats(
        count("Bids won") { seat -> isTurnedUp && after.winner == seat },
        count("Bids tied") { seat -> isTurnedUp && after.everyone.count { after.points(bid(it)) == after.points(bid(seat)) } > 1 },
        most("Best prize") { seat -> if (isTurnedUp && after.winner == seat) after.points(prize) else null },
        fewest("Lowest bid to win") { seat -> if (isTurnedUp && after.winner == seat) after.points(bid(seat)) else null },
        most("Highest bid lost") { seat -> if (isTurnedUp && after.winner != seat) after.points(bid(seat)) else null },
        rounds = Rounds("round", points = { state -> state.everyone.associate { setOf(it) to state.points(won(it)) } }) { before.isShown && !after.isShown },
    )

    private val Change<JiuJitsuState>.isTurnedUp get() = starts { it.isShown }

    private val JiuJitsuState.everyone get() = seats(players)

    /** With this one, until its bids are spent. */
    private val JiuJitsuState.roundsLeft get() = Seat(0).let { table[hand(it)].size + table[bid(it)].size }

    private val JiuJitsuState.isPrizeDue get() = roundsLeft == table[deck].size

    private val JiuJitsuState.isShown get() = table.faces(bid(Seat(0))) == Faces.UP

    private fun JiuJitsuState.points(pile: PileId) = table[pile].sumOf { it.rank.aceLow }

    /** Whose bid wins, once all are shown. */
    private val JiuJitsuState.winner: Seat? get() = if (isShown) rules.winning(everyone.map { table[bid(it)].single() })?.let(::Seat) else null

    /** Which of these [bids] wins, if any does. */
    internal fun Rules.winning(bids: List<Card>): Int? = bids.indices.groupBy { bids[it].rank.aceLow }.filterValues { it.size == 1 || !this[cancel] }.maxByOrNull { it.key }?.value?.singleOrNull()

    private fun JiuJitsuState.cleared() =
        copy(table = everyone.fold(table) { table, seat -> table.moveAll(bid(seat), spent(seat)).turned(bid(seat), Faces.OWNER) })
}
