package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.games.millionaire.Millionaire.clock
import com.sqftware.gamenight.games.millionaire.Millionaire.safe
import com.sqftware.gamenight.games.millionaire.Millionaire.sums
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Everyone answers the same ${sums.size} questions at the same time, each for their own money. Every question is harder than the last and worth more, from ${sums.first().dollars} to ${sums.last().dollars}. The most money wins.",
    ),
    Lesson(
        "Tap an answer, and make it final. Nobody sees it until everyone still in has answered. If you're right, you go on. If you're wrong, you're out with nothing, " +
            "but with ${safe.joinToString(" or ") { sums[it - 1].dollars }} once you've got that far. You can also walk away with what you have, instead of answering." +
            if (rules[Millionaire.timedOption]) " You have ${clock(1).inWholeSeconds} seconds for each of the first questions, then ${clock(6).inWholeSeconds}, and ${clock(11).inWholeSeconds} for the last. When your time is up, you walk away." else "",
        title = "Answering",
    ),
    Lesson(
        "You have three lifelines, each for one use, and only you see what they show. If the friend you phone is still thinking, wait for them, or answer anyway.",
        title = "Lifelines",
        shows = lifelines,
    ),
    Lesson("Once you're out, you're the audience. Keep answering: it wins you nothing, but the others may ask what you say. Help them, or bluff!", title = "The audience"),
    Lesson(
        "A tie for first place goes to the fastest finger: tap four answers in the order you're asked for, and lock them in. Tap one again to take it back, and any after it.",
        title = "A tie",
    ),
)

private val lifelines: Illustration get() {
    val you = Seat(0)
    val apple = Question("Which of these grows on a tree?", listOf("A carrot", "An apple", "A potato", "An onion"), right = 1, decoy = 2)
    val others = mapOf(Seat(1) to 1, Seat(2) to 1, Seat(3) to 1, Seat(4) to 2)
    val asked = MillionaireState(List(sums.size) { apple }, orders = emptyList(), isTimed = false, won = List(others.size + 1) { null }, phase = Phase.ANSWERING, replies = others, friends = mapOf(you to Seat(1)))

    fun using(lifeline: Lifeline, columns: IntRange, rows: IntRange, caption: String) = Scene(asked.copy(used = mapOf((you to lifeline) to asked.asked)).view(you).part(columns, rows), caption)

    val scenes = listOf(
        using(Lifeline.HALVES, 0..83, 55..91, "${Lifeline.HALVES.word} takes away two wrong answers."),
        using(Lifeline.AUDIENCE, 0..45, 24..53, "${Lifeline.AUDIENCE.word} shows how everyone else's answers split."),
        using(Lifeline.PHONE, 0..45, 24..33, "${Lifeline.PHONE.word} shows what one of the others answers."),
    )

    return scenes.captioned()
}
