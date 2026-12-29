package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapTable
import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.dealtOut
import kotlin.random.Random

/**
 * Slapjack: seats turn cards onto one pile, and the first to slap a jack takes it. A seat with no cards can slap its way
 * back in, until another slaps the next jack. The last seat in has every card.
 */
object Slapjack : SlapGame<SlapTable>() {
    val decks = decksOption("slapjack.decks")
    val jokers = RuleOption.Switch("slapjack.jokers", "Slap jokers too", default = false)
    val penalty = penaltyOption("slapjack")

    override val name = "Slapjack"
    override val overview = "Take turns flipping cards onto a pile. When a jack comes up, slap it before anyone else does, and it's all yours."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = SlapTable.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = listOf(decks, jokers, penalty)
    override val inPlay get() = recorded
    override val glimpse get() = glimpsed

    override fun howToPlay(rules: Rules) = lessons(rules, wrongSlap = howPenaltyIsPaid(rules[penalty], "to whoever turned that card, or under the pile if you did"))

    override fun start(players: Int, rules: Rules, seed: Long) =
        deal(pack(rules[decks], rules[jokers]).shuffled(Random(seed)).dealtOut(players), penalty = rules[penalty])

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

    override fun isSlappable(state: SlapTable) = isTarget(state.pile.last())

    internal fun isTarget(card: Card) = card.rank == Rank.JACK || card.isJoker

    private fun SlapTable.payee(seat: Seat) = turner?.takeIf { it != seat && it in contenders.stillIn }?.let { deck(it) } ?: SlapGame.pile

    /** [seat] takes the pile, and the seats still with no cards are out. */
    private fun SlapTable.takenAlone(seat: Seat, said: String, bySlap: Boolean) = taken(seat, said, bySlap).run { dropping(cardless) }.passedFrom(seat)

    /** When every card is in the pile and there is nothing to slap, they all go to [last], who had the last card. */
    private fun SlapTable.wonIfSpent(last: Seat) = if (turn == null && !isSlappable(this)) takenAlone(last, "takes every card", bySlap = false) else this
}
