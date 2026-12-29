package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.isFor
import kotlinx.serialization.Serializable

/**
 * Which games of a list are shown: those for so many [playing], of any of these [difficulties] and [lengths], and with [sharing] only those that
 * can be passed around on one phone. What is null or empty narrows nothing. [sharing] is null at a table, where everyone has a phone already.
 */
@Serializable
data class GameFilter(
    val playing: Int? = null,
    val difficulties: Set<Difficulty> = emptySet(),
    val lengths: Set<Length> = emptySet(),
    val sharing: Boolean? = null,
) {
    val isOn: Boolean get() = this != cleared

    val cleared: GameFilter get() = GameFilter(sharing = sharing?.let { false })

    fun shows(game: Game<*>): Boolean = game.isFor(playing) && lengths.allows(game.traits.length) && difficulties.allows(game.traits.difficulty) && (sharing != true || game.takesTurns)

    fun shows(candidate: Candidate): Boolean = candidate.isFor(playing) && lengths.allows(candidate.length) && difficulties.allows(candidate.difficulty)

    /** [one] is null where an older host does not say. */
    private fun <T : Any> Set<T>.allows(one: T?) = isEmpty() || one == null || one in this
}
