package com.sqftware.gamenight.table

/** What becomes of a bet: what of it [stays] up, by where, and what is [paid] to its seat. One that is neither is lost. */
data class Settled<P>(val stays: Map<P, Int>, val paid: Int = 0)

/** For a seat to leave with what it has, and to come back while the others still play: a casino's table has no end of its own. */
val cashOut = Move.Say("Cash out")
val buyIn = Move.Say("Buy back in")

/** What each seat that bets against the house has in [chips], besides its [bets], each by the place [P] of a layout that it is on, and those that have [left]. */
data class Stakes<P>(val chips: Map<Seat, Int>, val bets: Map<Seat, Map<P, Int>> = chips.mapValues { emptyMap() }, val left: Set<Seat> = emptySet()) {
    fun on(seat: Seat): Map<P, Int> = bets.getValue(seat)

    fun on(seat: Seat, place: P): Int = on(seat)[place] ?: 0

    /** What all but [seat] have bet, by where. */
    fun besides(seat: Seat): Map<P, Int> = (bets - seat).values.together()

    fun put(seat: Seat, place: P, amount: Int): Stakes<P> = with(seat, -amount, on(seat) + (place to on(seat, place) + amount))

    fun takeBack(seat: Seat, place: P): Stakes<P> = with(seat, on(seat, place), on(seat) - place)

    /** With [up] as all that [seat] has bet. */
    fun replace(seat: Seat, up: Map<P, Int>): Stakes<P> = with(seat, on(seat).values.sum() - up.values.sum(), up)

    /** Once every bet has been [settled]. */
    fun settle(settled: (seat: Seat, place: P, bet: Int) -> Settled<P>): Stakes<P> = bets.keys.fold(this) { stakes, seat ->
        val all = on(seat).map { (place, bet) -> settled(seat, place, bet) }

        stakes.with(seat, all.sumOf { it.paid }, all.map { it.stays }.together())
    }

    /** With every bet taken back. */
    fun allBack(): Stakes<P> = bets.keys.fold(this) { stakes, seat -> stakes.replace(seat, emptyMap()) }

    /** Whether [seat] may [cashOut], which it may once it has no bet up. */
    fun mayLeave(seat: Seat): Boolean = seat !in left && on(seat).isEmpty() && chips.getValue(seat) > 0

    fun leaving(seat: Seat): Stakes<P> = copy(left = left + seat)

    fun back(seat: Seat): Stakes<P> = copy(left = left - seat)

    /** Those who have neither [left] nor lost it all. */
    val playing: Set<Seat> get() = (chips.keys - left).filterTo(mutableSetOf()) { worth(it) > 0 }

    /** What [seat] has in all. */
    fun worth(seat: Seat): Int = chips.getValue(seat) + on(seat).values.sum()

    val worths: Scores get() = chips.keys.associate { setOf(it) to worth(it) }

    /** What each seat comes away with, of the chips that everyone [startedWith]. */
    fun takings(startedWith: Int): Takings = Takings(chips.keys.map(::worth), startedWith)

    /** What each seat has gained since [before], or lost if less than nothing. */
    fun since(before: Stakes<P>): Map<Seat, Int> = chips.keys.associateWith { worth(it) - before.worth(it) }

    /** What there is to say of each seat, which [gained] so much by the last bets. */
    fun facts(gained: Map<Seat, Int>): List<Fact> = chips.keys.flatMap { seat ->
        val whose = setOf(seat)
        val gain = gained[seat] ?: 0

        listOfNotNull(
            Fact("Chips", "${chips.getValue(seat)}", whose),
            on(seat).values.sum().takeIf { it > 0 }?.let { Fact("Bet", "$it", whose) },
            if (gain > 0) Fact("Won", "$gain", whose) else if (gain < 0) Fact("Lost", "${-gain}", whose) else null,
            Fact("Cashed out", seats = whose).takeIf { seat in left },
        )
    }

    private fun with(seat: Seat, more: Int, up: Map<P, Int>) = copy(chips = chips + (seat to chips.getValue(seat) + more), bets = bets + (seat to up))
}

private fun <P> Collection<Map<P, Int>>.together(): Map<P, Int> = flatMap { it.entries }.groupingBy { it.key }.fold(0) { up, (_, bet) -> up + bet }

/** Where chips lie to bet with: one of each worth, of which there are always more. */
val rack = PileId("rack")

private val worths = chipWorths.filter { it <= 100 }.reversed()

fun rackAt(place: PilePlace) = PileView(rack, "Chips", PileLayout.SUPPLY, worths.map(::CasinoChip), place, kind = PieceKind.CASINO_CHIP)

/** To bet any chip that a seat with so many [chips] can afford [on] one of these piles, if there is any. */
fun betting(chips: Int, on: List<PileId>): Move.Arrange? {
    val affordable = worths.indices.filter { worths[it] <= chips }.map { PiecePlace(rack, it) }

    return if (affordable.isEmpty() || on.isEmpty()) null else Move.Arrange(affordable, on)
}

/** What a play of [betting] bets. */
val Move.Play.staked: Int get() = worths[positions.single()]
