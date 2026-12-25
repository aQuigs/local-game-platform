package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Eat the most marbles. The game ends when they are all eaten." + if (rules[Hippos.golden]) " The golden marble counts for two." else ""),
    Lesson(
        "Your hippo is the one nearest you. Once the count is down to Go, tap anywhere on the pond to chomp. Your hippo's head shoots out, slaps down and eats whatever is under it. " +
            "Everyone chomps at once, as fast as they like. Each chomp shakes the pond, which keeps the marbles rolling.",
        title = "Chomping",
        shows = chomp(rules),
    ),
)

/** Of the chomps that the nearest hippo could make as the marbles first roll in, the one that eats the most. */
private fun chomp(rules: Rules) = Illustration(
    later {
        val you = Seat(0)
        val rolling = generateSequence(Hippos.start(4, rules, seed = 1), Hippos::timeUp).dropWhile { Hippos.onward(it) != null }.take(60)
        val best = rolling.map { state -> generateSequence(Hippos.choices(state, you).single().run { effect(move) }, Hippos::timeUp).takeWhile { it.feeding.eaters[you.index].isOut }.toList() }.maxBy { it.last().feeding.eaters[you.index].mouth.size }

        listOf(Scene(TableView(Hippos.view(best[1], you).piles), "Tap to chomp"), Scene(TableView(Hippos.view(Hippos.timeUp(best.last()), you).piles), "You ate ${best.last().feeding.eaters[you.index].mouth.size}"))
    },
    "Four hippos sit around a pond full of marbles. The one nearest you stretches its neck out over the marbles. Once its head is back, the marbles that it has eaten lie beside it.",
    inOrder = true,
)
