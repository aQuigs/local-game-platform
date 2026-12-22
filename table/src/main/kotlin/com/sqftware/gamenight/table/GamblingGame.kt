package com.sqftware.gamenight.table

private val buyIns = listOf(200, 1_000, 5_000, 10_000, 20_000, 50_000, 100_000, 1_000_000)

/** What everyone buys in for. It is one rule for every game that has it, so a phone keeps one choice for them all. */
val buyInOption = RuleOption.Pick("buyIn", "Buy-in", buyIns, default = 10_000, words = buyIns.associateWith { it.dollars })

/** A game that everyone buys into, for chips to bet with. */
interface GamblingGame<S> : Game<S> {
    /** The fewest dollars that buy a seat enough to bet with. */
    fun leastToPlay(rules: Rules): Int

    /** [state], just dealt, with each seat in turn in for no more than the dollars it [has], which are at least the [leastToPlay]. */
    fun boughtInto(state: S, has: List<Int>): S

    /** Asked all along too, with what each seat has bet and not lost, but not a pot that is won and yet to be taken: a table shows by it who wins. */
    override fun takings(state: S): Takings
}

/** These chips, each [worth] so many dollars, but for no seat more than the dollars it [has] can buy. */
fun Map<Seat, Int>.within(has: List<Int>, worth: Int = 1): Map<Seat, Int> = mapValues { (seat, chips) -> minOf(chips, has[seat.index] / worth) }
