package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.TrickGame
import com.sqftware.gamenight.cards.TrickState
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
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
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.together
import kotlinx.serialization.Serializable

@Serializable
data class ClassicWhistState(
    override val tricks: Tricks,
    val rules: Rules,
    override val seed: Long,
    val dealer: Seat,
    /** The suit of the last card dealt, which lies turned up until the dealer's first turn. */
    val trump: Suit,
    val scores: Scores,
) : TrickState

/** Whist: partners take tricks, and score those past the first six. The dealer's last card sets the trump suit. */
object ClassicWhist : TrickGame<ClassicWhistState>(partnered = true) {
    val targetOption = RuleOption.Pick("classicwhist.target", "Points that win the game", choices = listOf(5, 7, 10), default = 5)

    override val name = "Classic Whist"
    override val overview = "The trick-taking game that bridge grew out of, without any bidding. Follow suit or play a trump, and take more tricks than the other side."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = ClassicWhistState.serializer()
    override val players = 4..4
    override val options = listOf(targetOption)
    override val inPlay = MidGame(23)

    private const val HAND = 13

    /** How many tricks a side takes before any score. */
    internal const val BOOK = 6

    private val everyone = seats(4)

    override fun howToPlay(rules: Rules) = classicLessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): ClassicWhistState =
        deal(List(players) { emptyList() }, standardDeck(), turnedUp = emptyList(), rules, seed).dealtBy(Seat(0))

    /** A game with hands as given, of which the dealer's is short of the card [turnedUp], and the first seat to lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card>, turnedUp: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): ClassicWhistState {
        val tricks = Tricks(Tricks.table(hands, undealt, "Out of play", mapOf(Tricks.turnedUpPile(turnedUp))), everyone, leader = everyone.first())

        return ClassicWhistState(tricks, rules, seed, dealer = everyone.last(), trump = turnedUp.firstOrNull()?.suit ?: Suit.CLUBS, scores = partners.associateWith { 0 })
    }

    override fun ClassicWhistState.handWord() = partners.first { points(it) > 0 }.let { side -> Notice("and partner score ${points(side)}", side.first()) }

    override fun facts(state: ClassicWhistState, seat: Seat): List<Fact> =
        listOf(Fact("Trump", state.trump.word)) + state.scores.facts() + partners.map { Fact("Tricks", "${state.tricks.taken(it)}", it) } + Fact("Dealer", seats = setOf(state.dealer))

    override fun choices(state: ClassicWhistState, seat: Seat): List<Choice<ClassicWhistState>> =
        if (state.tricks.over) listOf(nextHand.together { state.dealtBy(state.dealer.after(everyone.size)) }) else state.tricks.choices(seat, state.order) { state.after(it) }

    override fun premoves(state: ClassicWhistState, seat: Seat): List<Premove> = if (state.tricks.table[Tricks.turnedUp].any() && seat == state.dealer) emptyList() else state.tricks.premoves(seat, state.order)

    override fun outcome(state: ClassicWhistState): Outcome? = state.scores.outcomeAt(state.rules[targetOption])

    override val stats: Stats<ClassicWhistState> = Stats(
        handsWon(ClassicWhistState::scores),
        tricksTaken { it.tricks },
        mostScored("Best hand", scores = ClassicWhistState::scores),
        rounds = Rounds("hand", points = ClassicWhistState::scores) { isHandOver },
    )

    private val ClassicWhistState.order get() = CardOrder(trump)

    private fun ClassicWhistState.points(side: Set<Seat>) = pointsFor(tricks.taken(side))

    internal fun pointsFor(taken: Int) = (taken - BOOK).coerceAtLeast(0)

    private fun ClassicWhistState.dealtBy(dealer: Seat) = dealt(HAND, leader = dealer.after(everyone.size)) { hands, next ->
        val dealt = hands.turningUp(from = Tricks.hand(dealer))

        copy(tricks = dealt, seed = next, dealer = dealer, trump = dealt.table[Tricks.turnedUp].single().suit)
    }

    /** The dealer takes up the card that was turned as their first turn comes. */
    private fun ClassicWhistState.after(played: Tricks): ClassicWhistState {
        val tricks = if (played.turn == dealer) played.copy(table = played.table.moveAll(Tricks.turnedUp, Tricks.hand(dealer))) else played

        return copy(tricks = tricks).run { if (tricks.over) copy(scores = scores.adding { points(it) }) else this }
    }
}
