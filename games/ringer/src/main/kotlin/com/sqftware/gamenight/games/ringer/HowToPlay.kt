package com.sqftware.gamenight.games.ringer

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.seats

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "Knock the most marbles out of the ring. $TARGETS lie in an X in the middle, and everyone has a shooter, a larger marble, of their own." +
            if (rules[Ringer.killing]) "" else " The game ends once nobody can catch whoever has the most, which with two players is the first to ${TARGETS / 2 + 1}.",
    ),
    Lesson(
        "First everyone lags: flick your shooter across the ring toward the far line. Whoever stops nearest the line, on either side of it, shoots first, " +
            "then the next nearest. A shooter that touches a marble or the border shoots last. Then everyone picks theirs up.",
        title = "The lag",
    ),
    Lesson(
        "To shoot, drag your shooter anywhere around the ring's line, drag the court to aim, and flick the shooter away from you. It goes the way you flick it, and the faster the flick, the harder the shot. " +
            "Knock a marble out of the ring and you shoot again, from where your shooter stopped. A miss ends your turn, and so does a shooter that rolls " +
            "out of the ring. You pick up the marbles you knocked out as your turn ends.",
        title = "Shooting",
        shows = shot,
    ),
    Lesson(
        "After a miss your shooter stays where it stopped, and your next turn starts from there. Hit someone's shooter for a point, " +
            "or knock it out of the ring to take all their marbles and put them out of the game. The game ends when the last marble is out, or one player is left.",
        title = "Shooters stay in the ring",
    ).takeIf { rules[Ringer.killing] },
)

private val shot = Illustration(
    later {
        val you = Seat(0)
        val aiming = Ringer.start(2, Rules.DEFAULT, seed = 1).run { copy(step = Step.AIM, marbles = marbles.take(TARGETS).map { it?.copy(isHeld = false) } + List(players) { null }, order = seats(players), turn = you) }
        val shooting = generateSequence(Ringer.choices(aiming, you).single().effect(Move.Shoot(Ringer.ring, fast = 3_000, from = Move.Shoot.ALONG / 2)), Ringer::onward)

        fun RingerState.shown(caption: String) = Scene(TableView(Ringer.view(this, you).piles), caption)

        // As the shot begins, which is seen straight along its way, where one yet to be made is seen toward the nearest marble
        listOf(shooting.first().shown("Aim, and flick"), shooting.first { it.lyingOut > 0 }.shown("Knock one out"))
    },
    "A shooter lies on the line around the ring, with small marbles in an X ahead of it. Once it has been shot, one of those marbles has rolled over the line on the far side.",
    inOrder = true,
)
