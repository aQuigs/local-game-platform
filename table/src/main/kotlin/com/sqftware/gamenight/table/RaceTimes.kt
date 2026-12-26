package com.sqftware.gamenight.table

import kotlin.time.Duration
import kotlin.time.DurationUnit

/** How long each seat took over a race that has been won, those beaten to it among them. */
typealias RaceTimes = Map<Seat, Duration>

/** With how long [seat] [took], of which only its first counts. */
fun RaceTimes.clocking(seat: Seat, took: Duration): RaceTimes = if (seat in this) this else this + (seat to took)

/** The time of each of [seats]. Every seat has one from the start, so that the table always keeps room for them. */
fun RaceTimes.facts(label: String, seats: Set<Seat>): List<Fact> = seats.map { Fact(label, get(it)?.inSeconds() ?: "–", setOf(it)) }

/** Tells of a race that its winner [took] so long over. */
fun Notice.timed(took: Duration): Notice = copy(text = "$text in ${took.inSeconds()}")

/** The least that a seat took over any race, by the [times] of the last one won. */
fun <S> fastest(label: String, times: (S) -> RaceTimes?): Stat<S> = fewest(label, Measure.MILLIS) { seat -> times(after)?.get(seat)?.inWholeMilliseconds?.toInt() }

private fun Duration.inSeconds() = toString(DurationUnit.SECONDS, decimals = 2)
