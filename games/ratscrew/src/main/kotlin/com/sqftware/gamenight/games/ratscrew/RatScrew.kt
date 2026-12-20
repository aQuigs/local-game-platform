package com.sqftware.gamenight.games.ratscrew

import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapTable
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import kotlin.random.Random

/** [by] turned a face card or an ace, and the seat in turn has [chances] cards left to turn another. */
data class Challenge(val by: Seat, val chances: Int)

/** Once nobody is in turn, whoever made the [challenge] has won it, and the pile is theirs to take unless it is slapped first. */
data class RatScrewState(val slaps: SlapTable, val rules: Rules, val challenge: Challenge? = null)

/**
 * Egyptian Rat Screw: seats turn cards onto one pile. A face card or an ace challenges the next seat to turn another within
 * a few cards, or lose the pile. Anyone may slap a double and take it whoever's turn it is. The seat with every card wins.
 */
object RatScrew : SlapGame<RatScrewState>() {
    val sandwiches = RuleOption.Switch("ratscrew.sandwiches", "Slap sandwiches too", default = true)
    val marriages = RuleOption.Switch("ratscrew.marriages", "Slap a king and queen", default = false)
    val tens = RuleOption.Switch("ratscrew.tens", "Slap two that add up to 10", default = false)
    val runs = RuleOption.Switch("ratscrew.runs", "Slap runs of three", default = false)
    val penalty = penaltyOption("ratscrew")

    /** Something to slap besides a double: [said] is when, and [isOn] tells it by the pile's ranks, from the top down. */
    private class Slap(val option: RuleOption.Switch, val said: String, val isOn: (List<Rank>) -> Boolean)

    private val houseSlaps = listOf(
        Slap(sandwiches, "with one card between them") { it[0] == it.getOrNull(2) },
        Slap(marriages, "when a king and a queen land in a row") { it.take(2).toSet() == setOf(Rank.KING, Rank.QUEEN) },
        Slap(tens, "when two in a row add up to 10, with aces as 1") { it.size > 1 && it[0].aceLow + it[1].aceLow == 10 },
        Slap(runs, "when three land in order, like 4-5-6 or 3-2-A") { ranks ->
            val steps = ranks.take(3).zipWithNext { upper, lower -> upper.aceLow - lower.aceLow }

            steps == listOf(1, 1) || steps == listOf(-1, -1)
        },
    )

    override val name = "Egyptian Rat Screw"
    override val players = 2..5
    override val options = houseSlaps.map { it.option } + penalty
    override val inPlay = MidGame(40, deal = 1)

    private val chances = mapOf(Rank.JACK to 1, Rank.QUEEN to 2, Rank.KING to 3, Rank.ACE to 4)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Win all the cards. The whole pack is dealt out face down, and nobody looks at their cards. " +
            "Take turns turning over your top card onto the pile in the middle.",
        "A face card or an ace is a challenge: the next player has to turn over another one. " +
            "They get one card to do it after a jack, two after a queen, three after a king and four after an ace. " +
            "If they do, the player after them is challenged. If they don't, the challenger touches the pile to take it.",
        "Anyone can slap the pile when two cards of the same rank land in a row" +
            houseSlaps.filter { rules[it.option] }.joinToString("") { ", or ${it.said}" } +
            ". The first to slap takes the pile. Slap wrong and ${howPenaltyIsPaid(rules[penalty])}",
        "Out of cards? You can still slap your way back in, but slap wrong and you're out. The player who wins every card wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) =
        RatScrewState(deal(standardDeck().shuffled(Random(seed)).dealtOut(players), penalty = rules[penalty]), rules)

    override fun slaps(state: RatScrewState) = state.slaps

    override fun withSlaps(state: RatScrewState, slaps: SlapTable) = state.copy(slaps = slaps)

    override val stats: Stats<RatScrewState> = slapStats(
        count("Challenges won") { seat -> before.challenge?.by == seat && starts { it.slaps.pile.isEmpty() } && after.slaps.times == null },
    )

    override fun inTurn(state: RatScrewState) = state.slaps.turn ?: state.challenge?.by

    override fun view(state: RatScrewState, seat: Seat): TableView =
        super.view(state, seat).copy(ask = if (state.slaps.turn == null && seat == state.challenge?.by) "Touch the pile" else "")

    override fun facts(state: RatScrewState, seat: Seat): List<Fact> {
        val challenged = state.slaps.turn?.takeIf { outcome(state) == null }
        val chances = state.challenge?.let { challenge -> challenged?.let { Fact("Chances", challenge.chances.toString(), setOf(it)) } }

        return listOfNotNull(chances) + super.facts(state, seat)
    }

    override fun flipped(state: RatScrewState, seat: Seat): RatScrewState {
        val turned = state.slaps.flipped(seat)
        val challenge = state.challenge
        val chances = chances[turned.pile.last().rank]

        return when {
            chances != null -> state.copy(slaps = turned, challenge = Challenge(seat, chances)).wonIf(turned.turn == seat || turned.turn == null)

            challenge != null -> state.copy(slaps = turned.copy(turn = seat), challenge = challenge.copy(chances = challenge.chances - 1))
                .wonIf(challenge.chances == 1 || !turned.hasCards(seat))

            else -> state.copy(slaps = turned).wonIfSpent(seat)
        }
    }

    override fun slapped(state: RatScrewState, seat: Seat): RatScrewState = when {
        isSlappable(state) -> state.taken(seat, "slaps the pile", bySlap = true)
        state.slaps.turn == null && seat == state.challenge?.by -> state.taken(seat, "takes the pile", bySlap = false)
        else -> state.slappedWrong(seat)
    }

    override fun isSlappable(state: RatScrewState): Boolean {
        val ranks = state.slaps.pile.map { it.rank }.reversed()

        return ranks[0] == ranks.getOrNull(1) || houseSlaps.any { state.rules[it.option] && it.isOn(ranks) }
    }

    private fun RatScrewState.wonIf(unanswered: Boolean) =
        if (unanswered) copy(slaps = slaps.copy(turn = null, notice = Notice("wins the pile", challenge?.by))) else this

    private fun RatScrewState.taken(seat: Seat, said: String, bySlap: Boolean): RatScrewState {
        val taken = slaps.taken(seat, said, bySlap)
        val hasEveryCard = taken.cardless == taken.contenders.stillIn - seat

        return copy(slaps = if (hasEveryCard) taken.dropping(taken.cardless) else taken, challenge = null)
    }

    private fun RatScrewState.slappedWrong(seat: Seat): RatScrewState {
        val after = copy(slaps = slaps.slappedWrong(seat))

        return when {
            challenge == null -> after.wonIfSpent(seat)
            // A challenger who is out can win nothing, and nobody else could take the pile for them
            challenge.by !in after.slaps.contenders.stillIn -> after.copy(challenge = null)
            slaps.turn == null && slaps.hasCards(seat) -> after.copy(slaps = after.slaps.copy(notice = Notice("slaps ${challenge.by.named}'s pile!", seat)))
            // The seat challenged has lost the last card it could have answered with
            else -> after.wonIf(after.slaps.turn != slaps.turn)
        }
    }

    /** When every card is in the pile and there is nothing to slap, they all go to [last], who had the last card. */
    private fun RatScrewState.wonIfSpent(last: Seat) = if (slaps.turn == null && !isSlappable(this)) taken(last, "takes every card", bySlap = false) else this
}
