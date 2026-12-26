package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Duty
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.TrickGame
import com.sqftware.gamenight.cards.TrickState
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.takenInHand
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlinx.serialization.Serializable

@Serializable
data class GermanWhistState(
    override val tricks: Tricks,
    val rules: Rules,
    override val seed: Long,
    val dealer: Seat,
    /** The suit of the first card turned up in this hand. */
    val trump: Suit,
    /** How many hands each seat has won. */
    val won: Scores,
) : TrickState

/** German Whist, for two: the first 13 tricks win cards from the deck, and the last 13 win the hand. */
object GermanWhist : TrickGame<GermanWhistState>() {
    val handsOption = RuleOption.Pick("germanwhist.hands", "Hands to win", choices = listOf(1, 2, 3), default = 2)
    val followOption = RuleOption.Switch("germanwhist.follow", "Follow suit from the start", default = true)
    val allCountOption = RuleOption.Switch("germanwhist.allCount", "All 26 tricks count", default = false)

    override val name = "German Whist"
    override val overview = "Whist for two. In the first half you fight over the cards from the deck, and in the second you play the hand you've won."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = GermanWhistState.serializer()
    override val players = 2..2
    override val options = listOf(handsOption, followOption, allCountOption)
    override val inPlay = MidGame(13)

    private const val HAND = 13

    private val everyone = seats(2)

    /** Where the cards of tricks that don't count go. */
    private val aside = PileId("aside")

    override fun howToPlay(rules: Rules) = germanLessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): GermanWhistState =
        deal(List(players) { emptyList() }, standardDeck(), turnedUp = emptyList(), rules, seed).dealtBy(Seat(0))

    /** A game with hands as given, [turnedUp] on a deck of the [undealt], and the first seat to lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card>, turnedUp: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): GermanWhistState {
        val others = mapOf(Tricks.turnedUpPile(turnedUp), aside to Pile(emptyList(), Faces.DOWN, "Set aside", PileLayout.ASIDE))
        val tricks = Tricks(Tricks.table(hands, undealt, "Deck", others), everyone, leader = everyone.first())

        return GermanWhistState(tricks, rules, seed, dealer = everyone.last(), trump = turnedUp.firstOrNull()?.suit ?: Suit.CLUBS, won = everyone.associate { setOf(it) to 0 })
    }

    override fun GermanWhistState.handWord() =
        handWinner?.let { Notice("wins the hand, ${tricks.taken(it)} tricks to ${tricks.taken(it.other)}", it) } ?: Notice("Both take $HAND tricks, so nobody wins the hand")

    override fun GermanWhistState.trickWord(winner: Seat) = if (isDrawing) "wins the ${tricks.table[Tricks.turnedUp].single()}" else "wins the trick"

    override fun GermanWhistState.prompt(seat: Seat) =
        listOfNotNull("the tricks count".takeIf { !rules[allCountOption] }, "you have to follow suit".takeIf { !rules[followOption] })
            .takeIf { isDeckJustGone && it.any() }?.let { Notice("The deck is gone. Now ${it.joinToString(" and ")}") }

    override fun facts(state: GermanWhistState, seat: Seat): List<Fact> = with(state) {
        buildList {
            add(Fact("Trump", trump.word))
            addAll(won.facts("Hands won"))
            if (!isDrawing || rules[allCountOption]) tricks.playing.mapTo(this) { Fact("Tricks", "${tricks.taken(it)}", setOf(it)) }
            add(Fact("Dealer", seats = setOf(dealer)))
        }
    }

    override fun choices(state: GermanWhistState, seat: Seat): List<Choice<GermanWhistState>> = with(state) {
        when {
            tricks.over -> listOf(nextHand.together { dealtBy(dealer.other) })
            isDrawing && tricks.winner != null -> if (seat == tricks.winner) listOf(take(seat).then { drawn(seat) }) else emptyList()
            else -> tricks.choices(seat, order) { after(it) }
        }
    }

    override fun premoves(state: GermanWhistState, seat: Seat): List<Premove> = state.tricks.premoves(seat, state.order)

    override fun outcome(state: GermanWhistState): Outcome? = state.won.outcomeAt(state.rules[handsOption])

    override val stats: Stats<GermanWhistState> = Stats(
        sum("Tricks taken") { seat -> takenInHand(seat) { it.tricks } },
        most("Most in one hand") { seat -> takenInHand(seat) { it.tricks } },
        rounds = Rounds("hand", points = GermanWhistState::won) { isHandOver },
    )

    private val GermanWhistState.order get() = CardOrder(trump, duty = if (isDrawing && !rules[followOption]) Duty.NONE else Duty.FOLLOW)

    /** Whether tricks still win cards from the deck. */
    private val GermanWhistState.isDrawing get() = tricks.table[Tricks.turnedUp].isNotEmpty()

    /** Whether the first trick after the deck is gone is yet to be led. */
    private val GermanWhistState.isDeckJustGone get() = !isDrawing && tricks.table[Tricks.hand(tricks.leader)].size == HAND

    private val GermanWhistState.handWinner: Seat? get() = everyone.firstOrNull { tricks.taken(it) > tricks.taken(it.other) }

    private fun GermanWhistState.dealtBy(dealer: Seat) = dealt(HAND, leader = dealer.other) { hands, next ->
        val dealt = hands.turningUp()

        copy(tricks = dealt, seed = next, dealer = dealer, trump = dealt.table[Tricks.turnedUp].single().suit)
    }

    internal fun take(seat: Seat) = Move.Take(Tricks.turnedUp, Tricks.hand(seat), word = "Take it")

    /** The [winner] of a trick takes the card turned up, the other seat the one under it, and the next is turned up. */
    private fun GermanWhistState.drawn(winner: Seat): GermanWhistState {
        val swept = if (rules[allCountOption]) tricks.collected() else tricks.collected(into = aside)
        val table = swept.table.moveAll(Tricks.turnedUp, Tricks.hand(winner)).moveTop(Tricks.undealt, 1, Tricks.hand(winner.other))

        return copy(tricks = swept.copy(table = table).turningUp())
    }

    private fun GermanWhistState.after(tricks: Tricks) = copy(tricks = tricks).run { if (tricks.over) copy(won = won.adding { if (handWinner in it) 1 else 0 }) else this }
}
