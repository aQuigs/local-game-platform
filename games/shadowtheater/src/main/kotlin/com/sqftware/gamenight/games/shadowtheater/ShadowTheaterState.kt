package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration

/** Where the night is: the first four for each question, the next three for the act after it, and the last four for each turn of the finale. */
enum class Phase { READING, ANSWERING, LOCKED, JUDGED, SHOWING, ACTING, FATE, DARING, RUNNING, HELD, RAN }

/** How far to run for a right answer to a question of its level. */
enum class Dare(val boards: Int, val word: String) { EASY(2, "Easy"), MEDIUM(3, "Medium"), HARD(4, "Hard") }

data class ShadowTheaterState(
    /** For before each act. */
    val questions: List<Question>,
    /** What comes after each of those. */
    val acts: List<Act>,
    /** For each turn of the finale, by how far they are for. */
    val finale: Map<Dare, List<Question>>,
    /** How many strings each seat hangs by, and is a ghost without. */
    val strings: List<Int>,
    /** How many of the boards to the stage door each has behind it. A ghost is given its first for the acts it passes. */
    val boards: List<Int> = strings.map { 0 },
    /** How many questions each has got right all night. */
    val rights: List<Int> = strings.map { 0 },
    val phase: Phase = Phase.READING,
    /** How many questions, or turns of the finale, came before the one at hand. */
    val asked: Int = 0,
    val replies: Map<Seat, Int> = emptyMap(),
    /** Whose strings the act at hand is for. */
    val onStage: Set<Seat> = emptySet(),
    /** How many of the things have been shown that come before it. */
    val shown: Int = 0,
    /** Whether each has passed it, of those who are done. */
    val passed: Map<Seat, Boolean> = emptyMap(),
    val dares: Map<Seat, Dare> = emptyMap(),
    val isOver: Boolean = false,
) {
    val seats: List<Seat> get() = seats(strings.size)
    val living: List<Seat> get() = seats.filterNot(::isGhost)
    val isFinale: Boolean get() = phase >= Phase.DARING
    val act: Act get() = acts[asked]

    fun isGhost(seat: Seat) = strings[seat.index] == 0

    /** What [seat] is asked, or null in the finale until it has dared. */
    fun question(seat: Seat): Question? = if (isFinale) dares[seat]?.let { finale.getValue(it)[asked] } else questions[asked]

    fun isRight(seat: Seat) = replies[seat]?.let { it == question(seat)?.right } ?: false

    private fun counted() = rights.mapIndexed { index, had -> if (isRight(Seat(index))) had + 1 else had }

    fun replied(seat: Seat, answer: Int): ShadowTheaterState = copy(replies = replies + (seat to answer)).let { if (it.replies.size == seats.size) it.locked() else it }

    fun locked() = copy(phase = if (isFinale) Phase.HELD else Phase.LOCKED)

    /** Once everyone sees the right answer. Where every one of the living had it, they are all on stage. */
    fun judged(): ShadowTheaterState = copy(phase = Phase.JUDGED, rights = counted(), onStage = (living.filterNot(::isRight).ifEmpty { living }).toSet())

    /** [seat] is done with the act, which nobody else hears of until all are, or the time is up. */
    fun performed(seat: Seat, hasPassed: Boolean): ShadowTheaterState = copy(passed = passed + (seat to hasPassed)).let { if (it.passed.size == seats.size) it.fate() else it }

    /** [seat]'s step into the light, now that it is known how long that [took]. */
    fun stepped(seat: Seat, took: Duration): ShadowTheaterState = if (seat !in passed) this else copy(passed = passed + (seat to OnCue.isOnCue(took)))

    fun fate(): ShadowTheaterState = copy(phase = Phase.FATE)

    fun isCut(seat: Seat) = seat in onStage && passed[seat] != true

    /** Whether [seat] is a ghost that this act takes a board nearer to the stage door. */
    fun isHastened(seat: Seat) = isGhost(seat) && passed[seat] == true && boards[seat.index] < MOST_AHEAD

    /** Once the strings are cut: the next question, or the finale. */
    fun fated(): ShadowTheaterState {
        val left = strings.mapIndexed { index, had -> if (isCut(Seat(index))) had - 1 else had }
        val ahead = boards.mapIndexed { index, had -> if (isHastened(Seat(index))) had + 1 else had }
        val next = copy(strings = left, boards = ahead, asked = asked + 1, replies = emptyMap(), onStage = emptySet(), shown = 0, passed = emptyMap(), phase = Phase.READING)

        return if (next.asked < questions.size && next.living.size > 1) next else next.copy(asked = 0, phase = Phase.DARING, boards = seats.map { if (next.isGhost(it)) ahead[it.index] else left[it.index] })
    }

    fun dared(seat: Seat, dare: Dare): ShadowTheaterState = copy(dares = dares + (seat to dare)).let { if (it.dares.size == seats.size) it.running() else it }

    /** Whoever has yet to dare is taken to play it safe. */
    fun running(): ShadowTheaterState = copy(phase = Phase.RUNNING, dares = seats.associateWith { dares[it] ?: Dare.EASY })

    fun ran(): ShadowTheaterState = copy(phase = Phase.RAN, rights = counted(), boards = seats.map { if (isRight(it)) minOf(boards[it.index] + dares.getValue(it).boards, DOOR) else boards[it.index] })

    /** The next turn of the finale, or the end once anyone is out of the stage door. */
    fun nextTurn(): ShadowTheaterState =
        if (boards.any { it == DOOR } || asked == finale.values.first().lastIndex) copy(isOver = true) else copy(asked = asked + 1, phase = Phase.DARING, replies = emptyMap(), dares = emptyMap())

    companion object {
        /** How many boards it is to the stage door. */
        const val DOOR = 10

        /** How many of them a ghost may be given before the finale. */
        const val MOST_AHEAD = 2
    }
}
