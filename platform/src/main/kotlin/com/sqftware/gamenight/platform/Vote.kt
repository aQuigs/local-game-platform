package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.LONGEST_GAME_NAME
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

// Several times the games there are, and little enough to scroll through
private const val MOST_CANDIDATES = 500

/**
 * A game that a table may play next, the seats whose players voted for it, the [medium] that its [category] goes by, the [fewest] and the
 * [most] players it takes, any number where an older host does not say, whether it [isNiche], as [com.sqftware.gamenight.table.Game.isNiche],
 * and its [length] and [difficulty], null where such a host does not say those.
 */
@Serializable
data class Candidate(
    val game: String,
    val votes: Set<Seat> = emptySet(),
    val medium: PieceKind = PieceKind.CARD,
    val fewest: Int = 1,
    val most: Int = Int.MAX_VALUE,
    val isNiche: Boolean = false,
    val length: Length? = null,
    val difficulty: Difficulty? = null,
) {
    val category: GameCategory get() = GameCategory.entries.find { it.medium == medium } ?: GameCategory.CARDS

    /** As [com.sqftware.gamenight.table.isFor]. */
    fun isFor(players: Int?): Boolean = players == null || players in fewest..most
}

/** Those with the most votes: several where they tie, and none before the first vote. */
val List<Candidate>.leaders: List<Candidate>
    get() = filter { it.votes.isNotEmpty() && it.votes.size == maxOf { most -> most.votes.size } }

/** Candidates sent by another device, made fit for a screen. */
internal fun List<Candidate>.shown() = take(MOST_CANDIDATES).map { it.copy(game = it.game.shown(LONGEST_GAME_NAME)) }
