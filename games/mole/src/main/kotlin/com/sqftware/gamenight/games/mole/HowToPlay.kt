package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.games.mole.TheMole.QUESTIONS
import com.sqftware.gamenight.games.mole.TheMole.TRAITS
import com.sqftware.gamenight.games.mole.TheMole.inWords
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats

internal val howToPlay = listOf(
    Lesson("One of you is the Mole, who secretly ruins the challenges. Everyone else tries to work out who that is, and to be the last one standing. Peek at your journal to see whether you're the Mole, and never show it to anyone."),
    Lesson(
        "First, answer ${TRAITS.inWords} quick questions about yourself before the time is up. The quizzes ask what the Mole answered, so find out what everyone said. You may lie about yours out loud.",
        title = "About you",
    ),
    Lesson(
        "Then come the challenges. Each can put ${WORTH.dollars} in the pot, and every mistake gives some of that to the Mole. The table tells you what to do, and what a mistake costs, before each one starts. Each has a time limit. In Order shows no clock, but it ends after 2 minutes. " +
            "Anyone can make a mistake, so it may have been the Mole, or not. After each challenge, talk about who went wrong. The game goes on once more than half of those still in are ready.",
        title = "The challenges",
    ),
    Lesson(
        "From the second challenge on, a quiz follows: ${QUESTIONS.inWords} questions about the Mole. Answer them for whoever you think it is. Any that you don't answer in time are guessed for you. Then your thumbprints come up one by one. " +
            "Green is safe, and red goes home. That's whoever knew the least, and if that's a tie, whoever finished later. With more than seven players, two go home at a time at first. The Mole takes the quiz too, but never goes home.",
        title = "The quiz",
        shows = round,
    ),
    Lesson("If you've gone home, you still play the challenges. Everyone knows that you aren't the Mole, and you come out ahead of the Mole if the pot wins."),
    Lesson(
        "Once only one player is left with the Mole, the Mole is unmasked, and you see what was right in the last quiz. Each quiz in which more than half of the others named the Mole adds ${BONUS.dollars} to the pot. " +
            "If the pot is then more than what the Mole has, the last one standing wins. If not, the Mole wins.",
        title = "The end",
    ),
)

private val round: Illustration get() {
    val everyone = seats(4)
    val (ann, bea, cy, dee) = everyone
    val challenge = InOrder(mistakeAmong(everyone.size), hands = mapOf(ann to listOf(77), bea to listOf(64), cy to listOf(48), dee to listOf(57, 90)), down = listOf(Down(12, ann), Down(20, cy, isPassed = true), Down(31, bea)))
    val questions = List(QUESTIONS) { Question.who("Who is the Mole?", everyone).copy(about = "Last question") }
    val playing = MoleState(seed = 0, players = everyone.size, mole = bea, traits = emptyList(), kinds = Kind.entries, challenges = listOf(challenge.copy(hands = emptyMap()), challenge), quizzes = listOf(Quiz(questions, everyone.associateWith { List(QUESTIONS - 1) { 0 } })))
    val printed = playing.copy(phase = Phase.PRINTS, prints = listOf(ann, cy), leaving = listOf(cy))

    fun MoleState.shown(caption: String) = Scene(view(Seat(0)).unpeeked.part(0 until PrintedBoard.STUDIO.columns, 0 until PrintedBoard.STUDIO.rows), caption)

    return Illustration(
        listOf(
            playing.copy(phase = Phase.CHALLENGE).shown("1. Challenge"),
            playing.copy(phase = Phase.QUIZ).shown("2. Quiz"),
            printed.copy(shown = 1).shown("3. Safe"),
            printed.copy(shown = 3).shown("4. Going home"),
        ),
        "In a challenge, one number has turned red, which is a mistake, and nobody knows whether the Mole made it. A quiz then asks who the Mole is. One player's screen turns green, so that player is safe. Another's turns red, so that player goes home.",
    )
}
