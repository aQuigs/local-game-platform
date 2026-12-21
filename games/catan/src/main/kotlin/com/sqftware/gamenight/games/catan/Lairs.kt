package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** Once the mover is done with its ships, a lair with enough crews falls, for gold and a step for each who has any there, and then the next, and with no more its turn is over. */
internal fun CatanState.ashore(): CatanState {
    val (hex, lair) = exploring.lairs.entries.firstOrNull { it.value.isBeset } ?: return turnOver()
    val those = inTurnFrom(turn).filter(lair.crews::contains)

    return those.fold(this) { state, seat -> state.gaining(seat, GOLD_FOUND).advanced(Mission.LAIRS, seat) }
        .copy(phase = Overrunning(hex), notice = Notice(if (those.size == 1) "captures a pirate lair" else "${those.map { it.named }.listed()} capture a pirate lair", those.singleOrNull()))
}

/** The lair on this [hex] has fallen, and then its hero is found. */
internal data class Overrunning(val hex: Hex) : Phase.Unfolding

/** It is seen who that is, before anything else. */
internal data object Ashore : Phase.Unfolding

/** Whoever took it alone is the hero, and otherwise each of them rolls for it. */
internal fun CatanState.stormed(storm: Overrunning): CatanState {
    val those = exploring.lairs.getValue(storm.hex).crews.toSet()

    return those.singleOrNull()?.let { heroic(storm.hex, it) } ?: copy(phase = Vying(storm.hex, rolling = those))
}

/** Each who has crews in the lair on this [hex] rolls a die, those still [rolling] in any order, and those tied for the best again: what each last rolled, and so many [times]. */
internal data class Vying(val hex: Hex, val rolling: Set<Seat>, val faces: Map<Seat, Int> = emptyMap(), val times: Int = 1) : Phase.Aside, Phase.Contest {
    override val due get() = rolling

    override val dice get() = 1

    override fun rolled(seat: Seat) = if (seat in rolling || seat in faces) listOfNotNull(faces[seat]) else null

    override fun times(seat: Seat) = times

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = listOf(
        Move.Roll(Piles.dice(seat)).then {
            val now = state.thrown(1)
            val next = copy(rolling = rolling - seat, faces = faces + (seat to now.dice.single()))

            now.copy(dice = state.dice, phase = if (next.rolling.isEmpty()) Judging(next) else next)
        },
    )

    override fun ask(state: CatanState, seat: Seat) = "Roll to be the hero"
}

/** All have rolled for it, and it is seen what. */
internal data class Judging(val vying: Vying) : Phase.Unfolding, Phase.Contest by vying

/** The most by the die and the crews together is the hero, or of those tied whoever has the most crews, and those tied for that too roll again. */
internal fun CatanState.judged(judging: Judging): CatanState {
    val (hex, _, faces, times) = judging.vying
    val crews = exploring.lairs.getValue(hex).crews.groupingBy { it }.eachCount()
    val best = faces.keys.groupBy { faces.getValue(it) + crews.getValue(it) }.maxBy { it.key }.value
    val most = best.groupBy(crews::getValue).maxBy { it.key }.value

    return most.singleOrNull()?.let { heroic(hex, it) } ?: copy(phase = Vying(hex, most.toSet(), times = times + 1), notice = Notice("A tie: ${most.map { it.named }.listed()} roll again"))
}

/** The hero goes a step farther and loses a crew, and the gold field yields by its number from now on. */
private fun CatanState.heroic(hex: Hex, hero: Seat) = advanced(Mission.LAIRS, hero)
    .charted { copy(numbers = numbers.drop(1), lairs = lairs + (hex to lairs.getValue(hex).run { copy(crews = crews - hero, isCaptured = true) })) }
    .copy(island = island.copy(numbers = island.numbers + (hex to exploring.numbers.first())), phase = Ashore, notice = Notice("is the hero of the battle", hero))
