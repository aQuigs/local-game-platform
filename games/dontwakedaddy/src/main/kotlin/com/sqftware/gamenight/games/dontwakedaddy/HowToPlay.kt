package com.sqftware.gamenight.games.dontwakedaddy

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal val lessons get() = listOf(
    Lesson("Tiptoe from your bed to the refrigerator, and don't wake Daddy! The first one there wins."),
    Lesson(
        "Spin on your turn. If the arrow stops on a color, go ahead to the next space of that color that nobody is on. When there are none left, you're at the refrigerator. The star takes you to the space just ahead of the leader, and a leader who gets it spins again.",
        title = "Your turn",
    ),
    Lesson(
        "Most spaces are noisy. If the card of that noise is in front of you, you're safe. Plain spaces are safe for everyone, and so is the noise of a card that's on the table. " +
            "Otherwise, press the alarm clock beside Daddy's bed as many times as the space says.",
        title = "Noises",
        shows = noises,
    ),
    Lesson(
        "Everyone's presses add up, and nobody knows how many it takes to wake him. If he wakes up, run back to bed! You also take the card of the noise that woke him, so it's safe for you from now on. Daddy goes back to sleep, and the next player spins.",
        title = "Waking Daddy",
        shows = waking,
    ),
)

private val you = Seat(0)

/** You have spun your way from bed to the television, with only the card of that [noise] in front of you. */
private fun atTheTelevision(noise: Print): DontWakeDaddyState {
    val hue = PATH.first { it.noise == Print.TELEVISION }.hue
    val spun = DontWakeDaddy.start(players = 2, Rules.DEFAULT, seed = 1).copy(turn = you, owners = mapOf(Print.TELEVISION to Seat(1)) + (noise to you), arrow = SPINS.entries.first { it.value == hue }.key, isSpinning = true)

    return checkNotNull(DontWakeDaddy.onward(spun))
}

private val noises: Illustration get() {
    val (has, hasNot) = listOf(Print.TELEVISION, Print.DOG).map(::atTheTelevision)

    return Illustration(
        listOf(has to "You have the card of the television, so you're safe.", hasNot to "You don't have the card of the television, so press the clock ${hasNot.presses} times!").map { (state, caption) ->
            val view = DontWakeDaddy.view(state, you)
            val near = view.part(0..31, 26..57)

            Scene(near.copy(piles = near.piles + view.piles.first { it.id == DontWakeDaddy.cards(you) }), caption)
        },
        "Your pawn is on the space with the television. With the card of the television in front of you, you're safe. With only the card of the dog, you have to press the clock ${hasNot.presses} times.",
    )
}

private val waking: Illustration get() {
    val asleep = atTheTelevision(Print.DOG).copy(fuse = 1)
    val awake = DontWakeDaddy.choices(asleep, you).single().run { effect(move) }

    return Illustration(
        listOf(asleep to "One more press", awake to "Daddy wakes up").map { (state, caption) -> Scene(DontWakeDaddy.view(state, you).part(34..94, 15..67), caption) },
        "Daddy lies asleep in his bed. After one press too many, he sits up, wide awake.",
        inOrder = true,
    )
}
