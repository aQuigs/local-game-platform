package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.games.shadowtheater.ShadowTheaterState.Companion.DOOR
import com.sqftware.gamenight.games.shadowtheater.ShadowTheaterState.Companion.MOST_AHEAD
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first out of the stage door, alive or as a ghost."),
    Lesson("Everyone answers the same question at the same time. Whoever is wrong is on stage for the act that follows. If everyone is right, everyone is on stage.", title = "Questions"),
    Lesson(
        "Everyone plays each act, but only those on stage are in danger. Fail one there, and a string of your puppet is cut. " +
            (if (rules[ShadowTheater.stringsOption] == 1) "You have just one" else "You have two") + ", and with none left you're a ghost. " +
            "A ghost goes on playing, and each act it passes puts it a board ahead in the finale, up to $MOST_AHEAD.",
        title = "Strings and ghosts",
        shows = strings,
    ),
    Lesson(
        "After ${ShadowTheater.ACTS} questions, or once no more than one of you is alive, everyone runs for the stage door, $DOOR boards away. The living start a board ahead for each string. " +
            "Each turn, choose how far to run: ${Dare.entries.joinToString { "${it.boards} boards for ${if (it == Dare.EASY) "an" else "a"} ${it.word.lowercase()} question" }}. You go that far if you're right, and stay if you're wrong. " +
            "If nobody is out after ${ShadowTheater.TURNS} turns, the farthest wins. Of those equally far, the one with the most right answers all night wins.",
        title = "The finale",
        shows = race,
    ),
)

/** A puppet each with two strings, with one and with none, as they hang on the stage. */
private val strings: Illustration get() {
    val table = ShadowTheater.start(players = 3, Rules.DEFAULT, seed = 1).copy(strings = listOf(2, 1, 0)).view(Seat(0))
    val captions = listOf("Both strings hold.", "One has been cut, and an arm hangs limp.", "With none left, it's a ghost.")

    return captions.mapIndexed { at, caption -> Scene(table.part((26 + at * WIDE)..(48 + at * WIDE), 36..73), caption) }.captioned(inOrder = true)
}

/** One turn of the finale, on the stage alone. */
private val race: Illustration get() {
    val running = ShadowTheater.start(players = 3, Rules.DEFAULT, seed = 1).copy(strings = listOf(2, 0, 1), boards = listOf(2, 5, 3), phase = Phase.RUNNING, dares = seats(3).associateWith { Dare.HARD })
    val ran = running.copy(replies = mapOf(Seat(0) to checkNotNull(running.question(Seat(0))).right)).ran()
    fun ShadowTheaterState.stage() = view(Seat(0)).part(0..119, 26..79)

    return listOf(Scene(running.stage(), "You dare a ${Dare.HARD.word.lowercase()} question and get it right, so you run ${Dare.HARD.boards} boards. The others miss theirs, and stay.", next = ran.stage())).captioned()
}
