package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.seats

/** What is won, in the order of their pictures. */
enum class Chip(val points: Int) {
    GOLD_3(3), GOLD_4(4), GOLD_5(5),
    SILVER_1(1), SILVER_2(2), SILVER_3(3),
    BRONZE_1(1), BRONZE_3(3),
    ;

    val token get() = Token(TokenSheet.MAGICALCHIPS.picture(ordinal), "${name.substringBefore('_').lowercase()} $points")
}

/** What the first and the second of each race win, which grows. */
internal val PRIZES = listOf(Chip.GOLD_3 to Chip.SILVER_1, Chip.GOLD_4 to Chip.SILVER_2, Chip.GOLD_4 to Chip.SILVER_2, Chip.GOLD_5 to Chip.SILVER_3)

sealed interface Phase {
    /** Each of those [rolling] rolls once, and the highest number that only one of them has goes first: in the draft while there is a line, or in the next race. */
    data class RollingOff(val rolling: Set<Seat>, val faces: Map<Seat, Int> = emptyMap()) : Phase

    /** The seats take a racer from the line in this [order]. [first] had the first of it. */
    data class Drafting(val first: Seat, val order: List<Seat>) : Phase

    /** Each seat picks who is to race, face down until everyone has. [first] will start. */
    data class Picking(val first: Seat, val picked: List<List<Racer>>) : Phase

    data class Racing(val race: Race) : Phase

    /** The race is over, and its prizes are given. */
    data class Raced(val race: Race) : Phase
}

data class MagicalAthleteState(
    val seed: Long,
    val rules: Rules,
    val phase: Phase,
    val deck: List<Racer>,
    /** The racers that each seat has yet to run. */
    val teams: List<List<Racer>>,
    /** Those to draft from, with a gap where one was taken. */
    val line: List<Racer?> = emptyList(),
    val trophies: List<List<Chip>> = teams.map { emptyList() },
    /** How many points each seat has in bronze, but for the race that is on. */
    val bronze: List<Int> = teams.map { 0 },
    val races: Int = 0,
    val champions: List<Racer> = emptyList(),
) {
    val seats get() = seats(teams.size)

    /** How many racers each player runs at once. */
    val each get() = if (teams.size <= rules[MagicalAthlete.double]) 2 else 1

    /** The race that is on, or has just been. */
    val race get() = when (phase) {
        is Phase.Racing -> phase.race
        is Phase.Raced -> phase.race
        else -> null
    }

    val track get() = when (rules[MagicalAthlete.tracks]) {
        MILD -> Track.MILD_MILE
        WILD -> Track.WILD_WILDS
        else -> Track.entries[number % 2]
    }

    /** Which race it is, from 0: the one that has just been until the next is picked for. */
    val number get() = if (phase is Phase.Raced) races - 1 else races

    fun bronzeOf(seat: Seat) = (race?.bronze ?: bronze)[seat.index]

    fun points(seat: Seat) = trophies[seat.index].sumOf { it.points } + bronzeOf(seat)

    /** What it has won, as few bronze chips as come to that among it. */
    fun chips(seat: Seat) = trophies[seat.index] + bronzeOf(seat).let { bronze -> List(bronze / 3) { Chip.BRONZE_3 } + List(bronze % 3) { Chip.BRONZE_1 } }
}

internal const val MILD_AND_WILD = 0
internal const val MILD = 1
internal const val WILD = 2
