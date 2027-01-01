package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome

/** Where a [HouseGame] stands, with bets on places [P] of its felt. */
interface HouseState<P> {
    val table: Table
    val rules: Rules
    val stakes: Stakes<P>

    /** How many hands have been dealt, and whether the last of them is yet to be settled. */
    val hands: Int
    val isPlaying: Boolean

    /** Those with a bet on the hand, or on the next. */
    val bettors: List<Seat> get() = stakes.bets.filterValues { it.isNotEmpty() }.keys.toList()

    val isOver: Boolean get() = !isPlaying && stakes.playing.isEmpty()
}

/**
 * A casino's card game in which everyone bets on a printed felt at once, and then the rules deal for the house. The cards of a hand lie there until
 * the next, for all to see how it ended. The chips are play money, and whoever has the most once all have cashed out wins.
 */
abstract class HouseGame<P, S : HouseState<P>> : CardGame<S>, GamblingGame<S> {
    abstract val limits: Limits

    /** With a rail at its foot, for the chips to bet with. */
    protected abstract val felt: PrintedBoard

    final override val category = GameCategory.GAMBLING
    override val hasHands = false
    final override val takesTurns = false

    val deal = Move.Say("Deal")
    val sitOut = Move.Say("Sit out")

    /** Where [seat] can bet while no hand is played. */
    protected abstract fun spots(rules: Rules, seat: Seat): Map<PileId, P>

    protected abstract fun S.having(stakes: Stakes<P>): S

    /** With the next hand to deal, and the cards of the last put away. */
    protected abstract fun S.dealing(): S

    /** Whether [seat] has enough left for what may come of its bets. */
    protected open fun hasEnough(stakes: Stakes<P>, seat: Seat): Boolean = true

    final override fun table(state: S): Table = state.table

    override fun choices(state: S, seat: Seat): List<Choice<S>> = with(state) {
        if (isPlaying) return emptyList()

        // There is no hand to sit out for one who is alone
        val done = if (stakes.on(seat).isEmpty()) sitOut.takeIf { stakes.playing.size > 1 } else deal.takeIf { hasEnough(stakes, seat) }

        // One who bets more after saying so may not be done after all
        return stakes.round(seat, spots(rules, seat), done, leavesEnough = { hasEnough(it, seat) }) { having(if (hasEnough(it, seat)) it else it.copy(ready = it.ready - seat)).dealtOnceReady() }
    }

    override fun waitingOn(state: S, able: Set<Seat>): Set<Seat> = state.stakes.waitedOn(state.isPlaying, able)

    final override fun outcome(state: S): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun leastToPlay(rules: Rules): Int = rules[limits.smallestBetOption]

    final override fun boughtInto(state: S, has: List<Int>): S = with(state) { having(stakes.within(has)) }

    final override fun takings(state: S): Takings = state.stakes.takings

    protected fun S.dealtOnceReady(): S = when {
        stakes.awaited.isNotEmpty() || isOver -> this
        bettors.isEmpty() -> having(stakes.copy(ready = emptySet()))
        else -> having(stakes.closed()).dealing()
    }

    /** These [piles] with the hand of [seat], if they are for one, [at] its place on the felt, and what each other has bet by theirs. */
    protected fun S.laidFor(seat: Seat?, piles: List<PileView>, at: PilePlace): List<PileView> = piles.map { pile ->
        when (val owner = pile.id.seat) {
            null -> pile
            seat -> pile.copy(layout = PileLayout.SPREAD, place = at)
            else -> pile.copy(chips = chips(stakes.on(owner).values.sum()), paid = stakes.last?.paid?.get(owner).orEmpty().values.sum())
        }
    }

    /** What became of each bet of [seat], until the next hand, where its chips alone don't tell. */
    protected open fun S.results(seat: Seat): List<Fact> = emptyList()

    override fun facts(state: S, seat: Seat): List<Fact> = with(state) {
        results(seat).ifEmpty { listOf(Fact("Hand", "${if (isPlaying || isOver) hands else hands + 1}")) } + stakes.facts
    }

    override fun view(state: S, seat: Seat): TableView {
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles + state.stakes.rackAt(bare(8, 131, 104, 15)), board = felt, ask = if (!state.isPlaying && seat in state.stakes.awaited) "Place your bets" else "")
    }

    protected fun S.lastWord(seat: Seat): Notice? = outcome(this)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips")

    protected val Change<S>.isSettled: Boolean get() = before.isPlaying && !after.isPlaying

    /** What [seat] won, or lost, in the hand that this settles, if it bet on one. */
    protected fun Change<S>.won(seat: Seat): Int? = if (isSettled && seat in before.bettors) after.stakes.gained(seat) else null

    /** What every such game has to tell, with what is each game's [own]. */
    protected fun houseStats(vararg own: Stat<S>, totals: List<Total<S>> = emptyList()): Stats<S> = Stats(
        count("Hands won") { seat -> won(seat)?.let { it > 0 } },
        *own,
        mostScored("Biggest win") { it.stakes.scores },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("hand", label = "Bankroll after each hand", points = { it.stakes.scores }) { isSettled },
        totals = totals,
    )
}
