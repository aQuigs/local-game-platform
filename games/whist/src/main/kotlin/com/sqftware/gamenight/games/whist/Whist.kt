package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.TrickGame
import com.sqftware.gamenight.cards.TrickState
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.takenInHand
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class WhistState(
    override val tricks: Tricks,
    /** Feeds the next deal, and breaks a tie for who names its trump. */
    override val seed: Long,
    /** How many cards each seat was dealt this hand. */
    val cards: Int,
    /** Null until the seat to lead has named it. */
    val trump: Suit?,
    val contenders: Contenders,
    val rules: Rules,
) : TrickState

/** Knockout Whist: each hand is a card shorter than the last, and a seat that takes no trick in one is out. */
object Whist : TrickGame<WhistState>() {
    val cardsOption = RuleOption.Pick("whist.cards", "Cards in the first hand", choices = listOf(5, 7, 10), default = 7, most = mapOf(10 to 5))
    val winnerNames = RuleOption.Switch("whist.winnerNames", "Winner names the next trump", default = true)

    override val name = "Knockout Whist"
    override val overview = "Each hand has one card fewer than the last. Take no tricks and you're knocked out, until only one player is left."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = WhistState.serializer()
    override val players = 2..7
    override val options = listOf(cardsOption, winnerNames)
    override val inPlay = MidGame(50)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): WhistState =
        deal(List(players) { emptyList() }, standardDeck(), seed = seed, rules = rules).dealtTo(to = seats(players), rules[cardsOption], leader = Seat(1)).withTrumpTurnedUp()

    /** A game with hands as given and the first seat to lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card>, trump: Suit? = null, seed: Long = 0, rules: Rules = Rules.DEFAULT): WhistState {
        val tricks = Tricks(Tricks.table(hands, undealt, "Deck", mapOf(Tricks.turnedUpPile())), seats(hands.size), leader = Seat(0))

        return WhistState(tricks, seed, hands.first().size, trump, Contenders(hands.size), rules)
    }

    override fun WhistState.prompt(seat: Seat) = if (trump == null && seat == tricks.leader) Notice("Name the trump suit") else null

    override fun facts(state: WhistState, seat: Seat) = listOfNotNull(state.trump?.let { Fact("Trump", it.word) }) +
        state.tricks.playing.map { Fact("Tricks", "${state.tricks.taken(it)}", setOf(it)) } +
        state.contenders.out.flatten().map { Fact("Out", seats = setOf(it)) }

    override fun choices(state: WhistState, seat: Seat): List<Choice<WhistState>> = when {
        state.tricks.over -> if (seat in state.tricks.playing) listOf(nextHand.together { state.dealtNext() }) else emptyList()
        state.trump == null -> if (seat == state.tricks.leader) state.trumps() else emptyList()
        else -> state.tricks.choices(seat, CardOrder(state.trump)) { state.after(it) }
    }

    override fun premoves(state: WhistState, seat: Seat): List<Premove> = if (state.trump == null) emptyList() else state.tricks.premoves(seat, CardOrder(state.trump))

    override fun outcome(state: WhistState): Outcome? = state.contenders.outcome

    override val stats: Stats<WhistState> = Stats(
        count("Hands won") { seat -> isHandOver && after.best == seat },
        tricksTaken { it.tricks },
        most("Most in one hand") { seat -> takenInHand(seat) { it.tricks } },
        count("Trumps named") { seat -> this.seat == seat && before.trump == null },
        rounds = Rounds("hand") { isHandOver },
    )

    /** The seats that took the most tricks of a hand that is over. */
    private val WhistState.most get() = tricks.playing.groupBy { tricks.taken(it) }.maxBy { it.key }.value

    private val WhistState.best: Seat get() = most.random(Random(seed))

    override fun WhistState.handWord(): Notice {
        val out = tricks.playing - contenders.stillIn
        val next = (if (most.size > 1) "wins the tie at random and " else "") + if (rules[winnerNames]) "picks trump" else "leads"

        if (out.isEmpty()) return Notice("$next next", best)

        return Notice("${if (out.size == 1) "${out.single().named}'s" else "${out.size} are"} out! ${best.named} $next")
    }

    private fun WhistState.trumps() = Suit.entries.map { suit -> Move.Say(suit.word).then { copy(trump = suit) } }

    private fun WhistState.dealtNext() = dealtTo(contenders.stillIn.toList(), cards - 1, leader = best).run { if (rules[winnerNames]) this else withTrumpTurnedUp() }

    private fun WhistState.dealtTo(to: List<Seat>, cards: Int, leader: Seat) = dealt(cards, leader, to) { dealt, next -> copy(tricks = dealt, seed = next, cards = cards, trump = null) }

    private fun WhistState.withTrumpTurnedUp(): WhistState {
        val tricks = tricks.turningUp()

        return copy(tricks = tricks, trump = tricks.table[Tricks.turnedUp].single().suit)
    }

    private fun WhistState.after(tricks: Tricks): WhistState {
        val tookNone = tricks.playing.filterTo(mutableSetOf()) { tricks.taken(it) == 0 }

        return copy(tricks = tricks, contenders = if (tricks.over) contenders.without(tookNone) else contenders)
    }
}
