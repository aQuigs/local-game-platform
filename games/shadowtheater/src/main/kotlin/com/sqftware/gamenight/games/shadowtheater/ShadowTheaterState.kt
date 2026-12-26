package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration
import kotlinx.serialization.Serializable

/** Where the night is: the first four for each question, the next five for the act after it, the next four for each turn of the finale, and then the end. */
enum class Phase { READING, ANSWERING, LOCKED, JUDGED, SHOWING, ACTING, FATE, TRIAL, CUT, DARING, RUNNING, HELD, RAN, OVER }

/** How far to run for a right answer to a question of its level. */
enum class Dare(val boards: Int, val word: String) { EASY(2, "Easy"), MEDIUM(3, "Tough"), HARD(4, "Cruel") }

/** What one did in an act: which rope or prop it took, or how long after the lamp went out it stepped into the light, where the act is to do so. */
@Serializable
data class Done(val hasPassed: Boolean, val pick: Int? = null, val took: Duration? = null)

@Serializable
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
    val done: Map<Seat, Done> = emptyMap(),
    val dares: Map<Seat, Dare> = emptyMap(),
    /** Which of the Stage Manager's lines the night starts with. */
    val firstRemark: Int = 0,
) {
    val seats: List<Seat> get() = seats(strings.size)
    val living: List<Seat> get() = seats.filterNot(::isGhost)
    val isFinale: Boolean get() = phase >= Phase.DARING
    val act: Act get() = acts[asked]

    fun isGhost(seat: Seat) = strings[seat.index] == 0

    /** What [seat] is asked, which it has to have dared in the finale. */
    fun question(seat: Seat): Question = if (isFinale) finale.getValue(dares.getValue(seat))[asked] else questions[asked]

    fun isRight(seat: Seat) = replies[seat] == question(seat).right

    /** What each seat has, with so many [more] for those who [are] something. */
    private fun List<Int>.with(more: Int, are: (Seat) -> Boolean) = mapIndexed { index, had -> if (are(Seat(index))) had + more else had }

    fun replied(seat: Seat, answer: Int): ShadowTheaterState = copy(replies = replies + (seat to answer)).let { if (it.replies.size == seats.size) it.locked() else it }

    fun locked() = copy(phase = if (isFinale) Phase.HELD else Phase.LOCKED)

    /** Once everyone sees the right answer. Where every one of the living had it, they are all on stage. */
    fun judged(): ShadowTheaterState = copy(phase = Phase.JUDGED, rights = rights.with(1, ::isRight), onStage = living.filterNot(::isRight).ifEmpty { living }.toSet())

    /** [seat] is done with the act, which nobody else hears of until all are, or the time is up. */
    fun performed(seat: Seat, did: Done): ShadowTheaterState = copy(done = done + (seat to did)).let { if (it.done.size == seats.size) it.fate() else it }

    /** [seat]'s step into the light, now that it is known how long that [took]. */
    fun stepped(seat: Seat, took: Duration): ShadowTheaterState = copy(done = done + (seat to Done(OnCue.isOnCue(took), took = took)))

    fun fate(): ShadowTheaterState = copy(phase = Phase.FATE)

    fun hasPassed(seat: Seat) = done[seat]?.hasPassed == true
    fun isCut(seat: Seat) = seat in onStage && !hasPassed(seat)

    /** Whether [seat] is a ghost that gets a board nearer to the stage door by passing this act, and whether it has. */
    fun canHasten(seat: Seat) = isGhost(seat) && boards[seat.index] < MOST_AHEAD
    fun isHastened(seat: Seat) = canHasten(seat) && hasPassed(seat)

    fun cut(): ShadowTheaterState = copy(phase = Phase.CUT, strings = strings.with(-1, ::isCut), boards = boards.with(1, ::isHastened))

    /** Once the strings are cut: the next question, or the finale, where each of the living has a board for each string. */
    fun fated(): ShadowTheaterState {
        val next = unplayed().copy(asked = asked + 1, replies = emptyMap(), onStage = emptySet(), phase = Phase.READING)

        return if (next.asked < questions.size && living.size > 1) next else next.copy(asked = 0, phase = Phase.DARING, boards = boards.zip(strings, Int::plus))
    }

    /** With nothing shown of an act yet, nor done in it. */
    fun unplayed() = copy(shown = 0, done = emptyMap())

    /** What the Stage Manager says at this [moment], which is another line each time. */
    fun remark(moment: Moment): String = remarks.getValue(moment).let { it[(firstRemark + asked) % it.size] }

    fun dared(seat: Seat, dare: Dare): ShadowTheaterState = copy(dares = dares + (seat to dare)).let { if (it.dares.size == seats.size) it.running() else it }

    /** Whoever has yet to dare is taken to play it safe. */
    fun running(): ShadowTheaterState = copy(phase = Phase.RUNNING, dares = seats.associateWith { dares[it] ?: Dare.EASY })

    fun ran(): ShadowTheaterState = copy(phase = Phase.RAN, rights = rights.with(1, ::isRight), boards = seats.map { if (isRight(it)) minOf(boards[it.index] + dares.getValue(it).boards, DOOR) else boards[it.index] })

    /** The next turn of the finale, or the end once anyone is out of the stage door. */
    fun nextTurn(): ShadowTheaterState =
        if (boards.any { it == DOOR } || asked == finale.values.first().lastIndex) copy(phase = Phase.OVER) else copy(asked = asked + 1, phase = Phase.DARING, replies = emptyMap(), dares = emptyMap())

    companion object {
        /** How many boards it is to the stage door. */
        const val DOOR = 10

        /** How many of them a ghost may be given before the finale. */
        const val MOST_AHEAD = 2
    }
}
