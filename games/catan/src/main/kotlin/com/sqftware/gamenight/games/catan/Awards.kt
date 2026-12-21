package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat

/** Those that are played for by these [rules], each worth 2 points. */
internal fun Scenario.awards(rules: Rules) = awards + listOfNotNull(Print.HARBORMASTER.takeIf { rules[Catan.harbormaster] })

/** How many points win, one more where the [awards] have another to bring some. */
internal fun Scenario.winning(awards: List<Print>) = winning + if (Print.HARBORMASTER in awards) 1 else 0

/** Whoever has the most of something, all of them where several do, or nobody where there is none. */
internal fun CatanState.foremost(count: (Seat) -> Int): Set<Seat> {
    val counts = seats.associateWith(count)
    val most = counts.values.max()

    return if (most == 0) emptySet() else counts.filterValues(most::equals).keys
}

/**
 * Who an award for the most of something goes to: its [holder] while nobody has more, or else whoever alone has the most, with at [least] so much. Where
 * nobody does, it is set aside.
 */
private fun CatanState.awarded(holder: Seat?, least: Int, count: (Seat) -> Int): Seat? {
    val first = foremost(count)

    return (holder?.takeIf(first::contains) ?: first.singleOrNull())?.takeIf { count(it) >= least }
}

/** With the Longest Road where the rules leave it after roads and ships are built, moved or broken. */
fun CatanState.withLongestRoad() = if (Print.LONGEST_ROAD in awards) copy(longest = awarded(longest, least = 5, ::longestRoad)) else this

/** With the Largest Army likewise after a knight is played. */
internal fun CatanState.withLargestArmy() = if (Print.LARGEST_ARMY in awards) copy(largest = awarded(largest, least = 3) { knights[it.index] }) else this

/** With the Harbormaster likewise after anything is built or lost. */
internal fun CatanState.withHarbormaster() = if (Print.HARBORMASTER in awards) copy(harbormaster = awarded(harbormaster, least = 3, ::harborPoints)) else this

/** What everyone may trade by at a harbor of [seat]'s, by where that is. */
internal fun CatanState.harbors(seat: Seat): Map<Side, Resource?> = island.harbors.filterKeys { side -> side.ends.any { buildings[it]?.seat == seat && !isConquered(it) } }

/** A settlement at a harbor counts once, and a city twice. */
internal fun CatanState.harborPoints(seat: Seat): Int =
    harbors(seat).keys.flatMap { it.ends }.distinct().filter { buildings[it]?.seat == seat && !isConquered(it) }.sumOf { corner -> if (buildings.getValue(corner).isCity) 2 else 1 }
