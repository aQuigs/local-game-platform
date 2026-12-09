package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

// Several times the games there are, and little enough to scroll through
private const val MOST_CANDIDATES = 100

/** A game that a table may play next, and the seats whose players voted for it. */
@Serializable
data class Candidate(val game: String, val votes: Set<Seat> = emptySet())

/** Those with the most votes: several where they tie, and none before the first vote. */
val List<Candidate>.leaders: List<Candidate>
    get() = filter { it.votes.isNotEmpty() && it.votes.size == maxOf { most -> most.votes.size } }

/** Candidates sent by another device, made fit for a screen. */
internal fun List<Candidate>.shown() = take(MOST_CANDIDATES).map { it.copy(game = it.game.shown()) }
