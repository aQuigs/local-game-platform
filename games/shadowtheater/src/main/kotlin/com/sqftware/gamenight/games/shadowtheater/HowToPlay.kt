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
    Lesson("There are four acts, and everyone plays each on their own screen.", title = "The acts", shows = acts),
    Lesson(
        "After ${ShadowTheater.ACTS} questions, or once no more than one of you is alive, everyone runs for the stage door, $DOOR boards away. The living start a board ahead for each string. " +
            "Each turn, choose how far to run: ${Dare.entries.joinToString { "${it.boards} boards for ${if (it == Dare.EASY) "an" else "a"} ${it.word.lowercase()} question" }}. You go that far if you're right, and stay if you're wrong. " +
            "If nobody is out after ${ShadowTheater.TURNS} turns, the farthest wins. Of those equally far, the one with the most right answers all night wins.",
        title = "The finale",
        shows = race,
    ),
)

/** A puppet with two strings, one with one and one with none, as they hang on the stage. */
private val strings: Illustration get() {
    val table = ShadowTheater.start(players = 3, Rules.DEFAULT, seed = 1).copy(strings = listOf(2, 1, 0)).view(Seat(0))

    return listOf(Scene(table.part(25..94, 34..73), "With both strings, with one cut, and with none: a ghost.")).captioned()
}

/** Each act where it is passed, on the stage alone. */
private val acts: Illustration get() {
    fun performed(act: Act, phase: Phase, shown: Int = 0, pick: Int? = null) = ShadowTheater.start(players = 2, Rules.DEFAULT, seed = 1)
        .copy(acts = listOf(act), phase = phase, shown = shown).performed(Seat(0), hasPassed = true, pick).view(Seat(0)).part(0..119, 14..117)
    val ropes = LooseEnds(tangle = 0, LooseEnds.SLIPPING.first())
    val lines = LearnYourLines(listOf(3, 1, 5, 0, 2))
    val change = QuickChange((0 until QuickChange.PLACES).toList(), changed = 4, into = 12)

    return listOf(
        Scene(performed(ropes, Phase.FATE, pick = ropes.slipping), "${ropes.title}: find the one rope that holds the sandbag, and grab it."),
        Scene(performed(lines, Phase.SHOWING, shown = 1), "${lines.title}: ${LearnYourLines.LINES} props light up, one at a time. Tap them in the same order."),
        Scene(performed(OnCue, Phase.FATE), "${OnCue.title}: the lamp goes out. Count to ${OnCue.CUE.inWholeSeconds} in your head and step into the light, at most ${OnCue.CLOSE.inWholeSeconds} second early or late."),
        Scene(performed(change, Phase.FATE, pick = change.changed), "${change.title}: remember all ${QuickChange.PLACES} props. The lights go out, and when they're back, tap the one that changed."),
    ).captioned()
}

/** One turn of the finale, on the stage alone. */
private val race: Illustration get() {
    val running = ShadowTheater.start(players = 3, Rules.DEFAULT, seed = 1).copy(strings = listOf(2, 0, 1), boards = listOf(2, 5, 3), phase = Phase.RUNNING, dares = seats(3).associateWith { Dare.HARD })
    val ran = running.copy(replies = mapOf(Seat(0) to checkNotNull(running.question(Seat(0))).right)).ran()
    fun ShadowTheaterState.stage() = view(Seat(0)).part(22..119, 32..79)

    return listOf(
        Scene(running.stage(), "You choose a ${Dare.HARD.word.lowercase()} question, and get it right."),
        Scene(ran.stage(), "So you run ${Dare.HARD.boards} boards. The others were wrong, and stay."),
    ).captioned(inOrder = true)
}
