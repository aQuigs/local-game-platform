package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat

/** Those that are played for by these [rules], each worth 2 points. */
internal fun Scenario.awards(rules: Rules) = awards + listOfNotNull(Print.HARBORMASTER.takeIf { rules.has(Catan.harbormaster) })

/** How many points win, one more where the [awards] have another to bring some. */
internal fun Scenario.winning(awards: List<Print>) = winning + if (Print.HARBORMASTER in awards) 1 else 0

/** Whoever has the most of something, all of them where several do, or nobody where none has at [least] so much. */
internal fun CatanState.foremost(least: Int = 1, those: List<Seat> = seats, count: (Seat) -> Int): Set<Seat> {
    val counts = those.associateWith(count)
    val most = counts.values.max()

    return if (most < least) emptySet() else counts.filterValues(most::equals).keys
}

/**
 * Who of [those] an [award] that is played for goes to: its [holder] while nobody has more of something, or else whoever alone has the most, with at [least] so much.
 * Where nobody does, it is set aside.
 */
private fun CatanState.awarded(award: Print, holder: Seat?, least: Int, those: List<Seat> = seats, count: (Seat) -> Int): Seat? {
    val first = if (award in awards) foremost(least, those, count) else emptySet()

    return holder?.takeIf(first::contains) ?: first.singleOrNull()
}

/** With the Longest Road where the rules leave it after roads and ships are built, moved or broken. It alone may go to a color that nobody plays. */
fun CatanState.withLongestRoad() = copy(longest = awarded(Print.LONGEST_ROAD, longest, least = 5, seats + neutrals, ::longestRoad))

/** With the Largest Army likewise after a knight is played. */
internal fun CatanState.withLargestArmy() = copy(largest = awarded(Print.LARGEST_ARMY, largest, least = 3) { knights[it.index] })

/** With the Harbormaster likewise after anything is built or lost. */
internal fun CatanState.withHarbormaster() = awarded(Print.HARBORMASTER, harbormaster, least = 3, count = ::harborPoints).let { if (it == harbormaster) this else copy(harbormaster = it) }

/** What everyone may trade by at a harbor of [seat]'s, by where that is. */
internal fun CatanState.harbors(seat: Seat): Map<Side, Resource?> = counting(seat).keys.let { built -> island.harbors.filterKeys { it.ends.any(built::contains) } }

/** A settlement at a harbor counts once, and a city twice. */
internal fun CatanState.harborPoints(seat: Seat): Int = counting(seat).filterKeys { corner -> island.harbors.keys.any { corner in it.ends } }.values.sumOf { if (it.isCity) 2 else 1 }
