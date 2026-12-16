package com.sqftware.gamenight.table

/** The result a test expects, in which seats that share a place tied, unless [tied] says which places did. */
@OptIn(Relayed::class)
fun outcomeOf(places: List<Set<Seat>>, tiebreaks: Map<Int, String> = emptyMap(), tied: Set<Int> = places.indices.filterTo(mutableSetOf()) { places[it].size > 1 }) =
    Outcome.relayed(places, tiebreaks, tied)
