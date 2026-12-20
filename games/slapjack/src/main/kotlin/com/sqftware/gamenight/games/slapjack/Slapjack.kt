package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapTable
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.paragraphs
import kotlin.random.Random

/**
 * Slapjack: seats turn cards onto one pile, and the first to slap a jack takes it. A seat with no cards can slap its way
 * back in, until another slaps the next jack. The last seat in has every card.
 */
object Slapjack : SlapGame<SlapTable>() {
    val jokers = RuleOption.Switch("slapjack.jokers", "Slap jokers too", default = false)
    val penalty = penaltyOption("slapjack")

    override val name = "Slapjack"
    override val players = 2..5
    override val options = listOf(jokers, penalty)
    override val inPlay = MidGame(26, deal = 6)

    override fun howToPlay(rules: Rules) = howToPlay(if (rules[jokers]) "jack or joker" else "jack", rules)

    private fun howToPlay(target: String, rules: Rules) = paragraphs(
        "Win all the cards. The whole pack is dealt out face down, and nobody looks at their cards.",
        "Take turns turning over your top card onto the pile in the middle.",
        "When the card on top is a $target, slap the pile! The first to slap it takes the pile, and the player after them turns the next card.",
        "Slap anything else and ${howPenaltyIsPaid(rules[penalty], "to whoever turned that card, or under the pile if you did")}",
        "Out of cards? You can still slap the next $target to get back in. If someone beats you to it, or you slap wrong, you're out. " +
            "The last player in wins, or the last one with a card to turn if nobody slaps back in.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) =
        deal(pack(jokers = rules[jokers]).shuffled(Random(seed)).dealtOut(players), penalty = rules[penalty])

    override fun slaps(state: SlapTable) = state

    override fun withSlaps(state: SlapTable, slaps: SlapTable) = slaps

    override val stats: Stats<SlapTable> = slapStats()

    override fun flipped(state: SlapTable, seat: Seat) = state.flipped(seat).wonIfSpent(seat)

    override fun slapped(state: SlapTable, seat: Seat): SlapTable {
        if (!isSlappable(state)) {
            return state.slappedWrong(seat, to = state.payee(seat)).wonIfSpent(seat)
        }

        return state.takenAlone(seat, "slaps the ${if (state.pile.last().isJoker) "joker" else "jack"}", bySlap = true)
    }

    override fun isSlappable(state: SlapTable) = state.pile.last().run { rank == Rank.JACK || isJoker }

    private fun SlapTable.payee(seat: Seat) = turner?.takeIf { it != seat && it in contenders.stillIn }?.let { deck(it) } ?: SlapGame.pile

    /** [seat] takes the pile, and the seats still with no cards are out. */
    private fun SlapTable.takenAlone(seat: Seat, said: String, bySlap: Boolean) = taken(seat, said, bySlap).run { dropping(cardless) }.passedFrom(seat)

    /** When every card is in the pile and there is nothing to slap, they all go to [last], who had the last card. */
    private fun SlapTable.wonIfSpent(last: Seat) = if (turn == null && !isSlappable(this)) takenAlone(last, "takes every card", bySlap = false) else this
}
