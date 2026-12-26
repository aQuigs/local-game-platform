package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlinx.serialization.Serializable

/** Once the mover is done with its ships, a lair with enough crews falls, for gold and a step for each who has any there, and then the next, and with no more its turn is over. */
internal fun CatanState.ashore(): CatanState {
    val (hex, lair) = exploring.lairs.entries.firstOrNull { it.value.isBeset } ?: return turnOver()
    val those = inTurnFrom(turn).filter(lair.crews::contains)

    return those.fold(this) { state, seat -> state.gaining(seat, GOLD_FOUND).advanced(Mission.LAIRS, seat) }
        .copy(phase = Overrunning(hex), notice = Notice(if (those.size == 1) "captures a pirate lair" else "${those.map { it.named }.listed()} capture a pirate lair", those.singleOrNull()))
}

/** The lair on this [hex] has fallen, and then whoever took it alone is its hero, or else each of them rolls for it. */
@Serializable
internal data class Overrunning(val hex: Hex) : Phase.Unfolding {
    override fun next(state: CatanState): CatanState {
        val those = state.exploring.lairs.getValue(hex).crews.toSet()

        // Those of the turn are done with, or they would be seen to roll once more when these are gone
        return those.singleOrNull()?.let { state.heroic(hex, it) } ?: state.copy(dice = emptyList(), phase = Vying(hex, rolling = those))
    }
}

/** It is seen who that is, before anything else. */
@Serializable
internal data object Ashore : Phase.Unfolding {
    override fun next(state: CatanState) = state.ashore()
}

/** Each who has crews in the lair on this [hex] rolls a die, those still [rolling] in any order, and those tied for the best again: what each last rolled, and so many [times]. */
@Serializable
internal data class Vying(val hex: Hex, val rolling: Set<Seat>, val faces: Map<Seat, Int> = emptyMap(), val times: Int = 1) : Phase.Aside, Phase.Contest {
    override val due get() = rolling

    override val dice get() = 1

    override fun rolled(seat: Seat) = if (seat in rolling || seat in faces) listOfNotNull(faces[seat]) else null

    override fun times(seat: Seat) = times

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = listOf(
        Move.Roll(Piles.dice(seat)).then {
            val (now, rolled) = state.faces(1)
            val next = copy(rolling = rolling - seat, faces = faces + (seat to rolled.single()))

            now.copy(phase = if (next.rolling.isEmpty()) Judging(next) else next)
        },
    )

    override fun ask(state: CatanState, seat: Seat) = "Roll to be the hero"
}

/** All have rolled for it, and it is seen what. The most by the die and the crews together is the hero, or of those tied whoever has the most crews, and those tied for that too roll again. */
@Serializable
internal data class Judging(val vying: Vying) : Phase.Unfolding, Phase.Contest by vying {
    override fun next(state: CatanState): CatanState {
        val (hex, _, faces, times) = vying
        val crews = state.exploring.lairs.getValue(hex).crews.groupingBy { it }.eachCount()
        val best = faces.keys.groupBy { faces.getValue(it) + crews.getValue(it) }.maxBy { it.key }.value
        val most = best.groupBy(crews::getValue).maxBy { it.key }.value

        return most.singleOrNull()?.let { state.heroic(hex, it) } ?: state.copy(phase = Vying(hex, most.toSet(), times = times + 1), notice = Notice("A tie: ${most.map { it.named }.listed()} roll again"))
    }
}

/** The hero goes a step farther and loses a crew, and the gold field yields by its number from now on. */
private fun CatanState.heroic(hex: Hex, hero: Seat) = advanced(Mission.LAIRS, hero)
    .charted { copy(numbers = numbers.drop(1), lairs = lairs + (hex to lairs.getValue(hex).run { copy(crews = crews - hero, isCaptured = true) })) }
    .copy(island = island.copy(numbers = island.numbers + (hex to exploring.numbers.first())), phase = Ashore, notice = Notice("is the hero of the battle", hero))
