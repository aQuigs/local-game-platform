package com.sqftware.gamenight.games.puppyracers

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.later

internal val howToPlay = listOf(
    Lesson("Send your puppy up its track to fetch balls from the yard. Once all ${dyes.size} balls are in the side yards, whoever fetched the most wins."),
    Lesson(
        "Your puppy is on your side: the yellow one on the left, the Dalmatian on the right. On THREE!, press your button as fast as you can. Each press moves your puppy up its track, through the gate and into the yard. " +
            "There it flips over and pushes back down any ball that has rolled in front of it, through the gate and down past the wall, where the ball rolls into your side yard. Then it flips again at the bottom and races back up.",
        title = "Fetching a ball",
        shows = lap,
    ),
    Lesson(
        "Your puppy flips over only if you press your button in the middle. Anywhere else on it, its head starts to flip and falls back. Your button has to come back up before it can be pressed again.",
        title = "Your button",
    ),
)

private val lap get() = Illustration(
    later {
        val you = Seat(0)
        val go = generateSequence(PuppyRacers.start(2, Rules.DEFAULT, seed = 1), PuppyRacers::onward).last()

        fun pressed(state: RacersState) = PuppyRacers.choices(state, you).single().run { effect(move) }.let(PuppyRacers::timeUp).let(PuppyRacers::timeUp)

        // A puppy may run a few times without a ball
        val run = generateSequence(go, ::pressed).takeWhile { it.home(you) == 0 }.toList()

        fun last(caption: String, isIt: (Yard.Racer) -> Boolean) = Scene(TableView(PuppyRacers.view(run.last { isIt(it.racers[you.index]) }, you).piles), caption)

        listOf(
            last("1. Race up") { !it.isComingBack && it.step == Yard.STEPS / 2 },
            last("2. Flip over") { it.isComingBack && it.step == Yard.STEPS },
            Scene(TableView(PuppyRacers.view(run.first { it.fetched(you) > 0 }, you).piles), "3. Push back"),
            Scene(TableView(PuppyRacers.view(pressed(run.last()), you).piles), "4. Ball home"),
        )
    },
    "The yellow puppy races up its track, through the gate and into the yard, flips over to face the other way, and pushes a ball back through the gate and down its track. The ball rolls into the side yard on the left.",
)
