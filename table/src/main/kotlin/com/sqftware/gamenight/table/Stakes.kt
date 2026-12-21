package com.sqftware.gamenight.table

/** What becomes of a bet: what of it [stays] up, by where, and what is [paid] to its seat. One that is neither is lost. */
data class Settled<P>(val stays: Map<P, Int>, val paid: Int = 0)

/** What the last bets came to: what each seat [gained], or lost if less than nothing, and what each of its bets that won was [paid], by where. */
data class Settlement<P>(val gained: Map<Seat, Int>, val paid: Map<Seat, Map<P, Int>>)

/** For a seat to leave with what it has, and to come back while the others still play: a casino's table has no end of its own. */
val cashOut = Move.Say("Cash out")
val buyIn = Move.Say("Buy back in")

/** To bet just as the last time. */
val sameBets = Move.Say("Same bets")

/** To take back every bet that may come back. */
val clearBets = Move.Say("Clear bets")

/** The most chips that a table lays out to bet with, for each to be as wide as a finger, and the most that a seat may have up at once, for no win to be past counting. */
private const val MOST_WORTHS = 5
private const val MOST_UP = 5_000_000

/** How many of the smallest bets a seat starts with at least. */
private const val FEWEST_BETS = 10

/** What a [game] against the house is played for, which its players choose: the [smallest] bets are those that there is a chip for, unless it says how much to bet in words. */
class Limits(game: String, fewest: Int = 200, smallest: List<Int> = listOf(1, 5, 25, 100, 1_000, 5_000)) {
    private val stacks = listOf(fewest, 500, 1_000, 10_000, 100_000, 1_000_000)

    val chipsOption = RuleOption.Pick("$game.chips", "Chips to start with, at least", stacks, default = stacks.first(), words = stacks.associateWith { it.short })
    val smallestBetOption = RuleOption.Pick("$game.smallestBet", "Smallest bet", smallest, default = smallest.first(), words = smallest.associateWith { it.short })

    val options = listOf(chipsOption, smallestBetOption)

    /** What each seat starts with, which is enough to play for a while. */
    fun stack(rules: Rules): Int = maxOf(rules[chipsOption], FEWEST_BETS * rules[smallestBetOption])

    fun <P> stakes(players: Int, rules: Rules): Stakes<P> {
        val smallest = rules[smallestBetOption]
        val larger = chipWorths.filter { it > smallest && it <= stack(rules) / 2 }.take(MOST_WORTHS - 1)

        return Stakes(seats(players).associateWith { stack(rules) }, worths = (larger + smallest).reversed())
    }

    /** What a seat with so many [chips] may bet where it says how much: the smallest, or a share of what all started with. With too few for any, it may still bet those. */
    fun bets(rules: Rules, chips: Int): List<Int> {
        val smallest = rules[smallestBetOption]

        return (listOf(smallest) + listOf(20, 10, 5).map { stack(rules) / it }.filter { it > smallest }).filter { it <= chips }.ifEmpty { listOf(chips) }
    }

    /** How to play at a layout that chips are put on, for one [round] after another, as a spin. */
    fun howToPlay(rules: Rules, round: String): List<Lesson> = paragraphs(
        "Have the most chips at the end. Everyone starts with ${stack(rules).grouped} and bets against the house, not each other, so you can also play alone.",
        "There is no last $round. Once no bet of yours is on the table, you can cash out with what you have, and buy back in while others still play. The game ends when everyone has cashed out.",
        "No bet is smaller than ${rules[smallestBetOption].grouped}. With less than that left, you are out.",
        "Tap a chip, then tap where to bet it. It stays picked, so tap again to bet more. To take a bet back, tap your chip to put it down, then tap the bet. Clear bets takes back every bet you can.",
    )
}

/**
 * What each seat that bets against the house has in [chips], besides its [bets], each by the place [P] of a layout that it is on, and those that have [left].
 * [worths] are of the chips that there are to bet with, of which the first is the smallest bet. [last] is kept until there are no more bets to make.
 * Where everyone bets at once, [ready] are those who are done, and [before] is what each bet the last time that it did.
 */
data class Stakes<P>(
    val chips: Map<Seat, Int>,
    val bets: Map<Seat, Map<P, Int>> = chips.mapValues { emptyMap() },
    val left: Set<Seat> = emptySet(),
    val worths: List<Int> = listOf(1),
    val last: Settlement<P>? = null,
    val ready: Set<Seat> = emptySet(),
    val before: Map<Seat, Map<P, Int>> = emptyMap(),
) {
    fun on(seat: Seat): Map<P, Int> = bets.getValue(seat)

    fun on(seat: Seat, place: P): Int = on(seat)[place] ?: 0

    fun put(seat: Seat, place: P, amount: Int): Stakes<P> = with(seat, -amount, on(seat) + (place to on(seat, place) + amount))

    fun takeBack(seat: Seat, place: P): Stakes<P> = with(seat, on(seat, place), on(seat) - place)

    /** With [up] as all that [seat] has bet. */
    fun replace(seat: Seat, up: Map<P, Int>): Stakes<P> = with(seat, on(seat).values.sum() - up.values.sum(), up)

    /** With all that [seat] bet lost, and so much [paid] to it, where it plays at its own pace rather than in rounds. */
    fun paying(seat: Seat, paid: Int): Stakes<P> = with(seat, paid, emptyMap())

    /** Once every bet has been [settled]. */
    fun settle(settled: (seat: Seat, place: P, bet: Int) -> Settled<P>): Stakes<P> {
        val all = bets.mapValues { (seat, up) -> up.mapValues { (place, bet) -> settled(seat, place, bet) } }
        val after = all.entries.fold(this) { stakes, (seat, up) -> stakes.with(seat, up.values.sumOf { it.paid }, up.values.map { it.stays }.together()) }
        val paid = all.mapValues { (seat, up) -> up.mapValues { (place, it) -> it.paid + it.stays.values.sum() - on(seat, place) }.filterValues { it > 0 } }

        return after.copy(last = Settlement(gained = chips.keys.associateWith { after.worth(it) - worth(it) }, paid))
    }

    /** Once there are no more bets to make, until these are [settle]d. */
    fun closed(): Stakes<P> = copy(last = null, ready = emptySet(), before = before + bets.filterValues { it.isNotEmpty() })

    /** With every bet taken back. */
    fun allBack(): Stakes<P> = bets.keys.fold(this) { stakes, seat -> stakes.replace(seat, emptyMap()) }

    /** Whether [seat] may [cashOut], which it may once it has no bet up. */
    fun mayLeave(seat: Seat): Boolean = seat !in left && on(seat).isEmpty() && chips.getValue(seat) > 0

    fun leaving(seat: Seat): Stakes<P> = copy(left = left + seat)

    fun back(seat: Seat): Stakes<P> = copy(left = left - seat, ready = ready - seat)

    /** Those who have neither [left] nor less than the smallest bet. */
    val playing: Set<Seat> get() = (chips.keys - left).filterTo(mutableSetOf()) { worth(it) >= worths.first() }

    /** Those who are yet to say that they are done betting. */
    val awaited: Set<Seat> get() = playing - ready

    /** Those of the seats [able] to do something that a table waits on where everyone bets at once. While a round [isPlaying] it is still one who plays alone, or it would be their turn again after each. */
    fun waitedOn(isPlaying: Boolean, able: Set<Seat>): Set<Seat> = if (isPlaying) playing.takeIf { it.size == 1 }.orEmpty() else awaited intersect able

    /** What [seat] can do while everyone bets on [spots] at once, until each has said to be [done], and what each comes to for a game [having] its stakes so. It can bet the same again only where that [leavesEnough]. */
    fun <S> round(seat: Seat, spots: Map<PileId, P>, done: Move.Say?, leavesEnough: (Stakes<P>) -> Boolean = { true }, having: (Stakes<P>) -> S): List<Choice<S>> {
        if (seat in left) return listOf(buyIn.then { having(back(seat)) })

        val again = before[seat]?.takeIf { it != on(seat) && it.values.sum() <= worth(seat) }?.let { replace(seat, it) }?.takeIf(leavesEnough)

        val saying = listOfNotNull(again?.let { same -> sameBets.then { having(same) } }, done?.takeIf { seat in awaited }?.then { having(copy(ready = ready + seat)) })
            // With nothing bet yet, betting the same is what most do, and then to be done, which so lies where they touched
            .run { if (on(seat).isEmpty()) asReversed() else this }

        return listOfNotNull(
            betting(seat, spots.keys.toList())?.thenPlayed { made -> having(put(seat, spots.getValue(made.to), staked(made))) },
            cashOut.then { having(leaving(seat)) }.takeIf { mayLeave(seat) },
            // Waited on again, for the round not to go on before new bets take their place
            clearBets.then { having(replace(seat, emptyMap()).copy(ready = ready - seat)) }.takeIf { on(seat).isNotEmpty() },
        ) + saying + spots.filterValues { on(seat, it) > 0 }.map { (pile, place) -> Move.Take(pile, rack).then { having(takeBack(seat, place)) } }
    }

    private fun most(seat: Seat) = minOf(chips.getValue(seat), MOST_UP - on(seat).values.sum())

    fun canBet(seat: Seat): Boolean = most(seat) >= worths.first()

    /** To bet any chip that [seat] can afford [on] one of these piles, if there is any. */
    fun betting(seat: Seat, on: List<PileId>): Move.Arrange? {
        val affordable = worths.indices.filter { worths[it] <= most(seat) }.map { PiecePlace(rack, it) }

        return if (affordable.isEmpty() || on.isEmpty()) null else Move.Arrange(affordable, on)
    }

    /** What a [play] of [betting] bets. */
    fun staked(play: Move.Play): Int = worths[play.positions.single()]

    /** A place to bet as [seat] sees it, with all that is bet on what it [shows]. */
    fun spot(seat: Seat, id: PileId, label: String, place: PilePlace, shows: List<P>): PileView {
        fun on(up: Map<P, Int>?) = shows.sumOf { up?.get(it) ?: 0 }

        return PileView(
            id, label, PileLayout.STACK, emptyList(), place, kind = PieceKind.CASINO_CHIP,
            chips = chips(on(bets[seat])), theirs = chips((bets - seat).values.sumOf(::on)), paid = paid(seat, shows),
        )
    }

    /** What the bets of [seat] on these [places] have just won. */
    fun paid(seat: Seat, places: Collection<P>): Int = places.sumOf { last?.paid?.get(seat)?.get(it) ?: 0 }

    fun rackAt(place: PilePlace) = PileView(rack, "Chips", PileLayout.SUPPLY, worths.map(::CasinoChip), place, kind = PieceKind.CASINO_CHIP)

    /** What [seat] has in all. */
    fun worth(seat: Seat): Int = chips.getValue(seat) + on(seat).values.sum()

    val scores: Scores get() = chips.keys.associate { setOf(it) to worth(it) }

    /** What each seat comes away with, of the chips that everyone [startedWith]. */
    fun takings(startedWith: Int): Takings = Takings(chips.keys.map(::worth), startedWith)

    /** What [seat] gained by the last bets, or lost if less than nothing. */
    fun gained(seat: Seat): Int = last?.gained?.get(seat) ?: 0

    /** Whether [seat] gained by the last bets, and one of those it won [isSo]. */
    fun hasGainedBy(seat: Seat, isSo: (P) -> Boolean): Boolean = gained(seat) > 0 && last?.paid?.get(seat).orEmpty().keys.any(isSo)

    /** That [seat] has so many [chips], to the last one once it has left, since the result goes by them. */
    fun holding(seat: Seat, chips: Int, label: String = "Chips"): Fact = Fact(label, if (seat in left) chips.grouped else chips.short, setOf(seat))

    /** What there is to say of each seat. */
    val facts: List<Fact> get() = chips.keys.flatMap { seat ->
        val whose = setOf(seat)
        val gain = gained(seat)

        listOfNotNull(
            holding(seat, chips.getValue(seat)),
            on(seat).values.sum().takeIf { it > 0 }?.let { Fact("Bet", it.short, whose) },
            if (gain > 0) Fact("Won", gain.short, whose) else if (gain < 0) Fact("Lost", (-gain).short, whose) else null,
            Fact("Cashed out", seats = whose).takeIf { seat in left },
        )
    }

    private fun with(seat: Seat, more: Int, up: Map<P, Int>) = copy(chips = chips + (seat to chips.getValue(seat) + more), bets = bets + (seat to up))
}

private fun <P> Collection<Map<P, Int>>.together(): Map<P, Int> = flatMap { it.entries }.groupingBy { it.key }.fold(0) { up, (_, bet) -> up + bet }

/** Where chips lie to bet with: one of each worth, of which there are always more. */
val rack = PileId("rack")
