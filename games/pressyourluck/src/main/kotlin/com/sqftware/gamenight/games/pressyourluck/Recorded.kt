package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** The first questions of Press Your Luck, and the Big Board after them up to a Whammy, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 3621, still = 20, "First come four questions. Right answers earn spins on the Big Board, where the money is.", listOf(
    moved(0, """{"type":"say","word":"Buzz in","at":[{"name":"question"}]}""", "Ann knows it, and buzzes in first."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":34,"spaced":true,"signs":"1234567890","text":"SATURN"}""", "She types Saturn. Bea isn't told if that's right, and gets three answers to pick from."),
    moved(1, """{"type":"flip","from":{"name":"answer0"},"to":{"name":"answer0"}}""", "Bea picks Saturn too, and it's right. That's 3 spins for Ann, and 1 for Bea."),
    moved(1, """{"type":"say","word":"Buzz in","at":[{"name":"question"}]}""", "This time Bea is first."),
    moved(1, """{"type":"write","word":"Answer","least":1,"most":34,"spaced":true,"signs":"1234567890","text":"6"}""", "She says 6, but Ann doesn't believe it."),
    moved(0, """{"type":"flip","from":{"name":"answer2"},"to":{"name":"answer2"}}""", "Ann picks 7, and that's right, for 1 more spin. Bea's wrong answer earns nothing."),
    waited(1, "Nobody is sure, and the time to buzz in runs out. Now both get to pick."),
    moved(0, """{"type":"flip","from":{"name":"answer0"},"to":{"name":"answer0"}}""", "Ann picks 3."),
    moved(1, """{"type":"flip","from":{"name":"answer2"},"to":{"name":"answer2"}}""", "It's 3, for another spin. Bea picked 8, which is how many arms it has."),
    moved(0, """{"type":"say","word":"Buzz in","at":[{"name":"question"}]}""", "This is the last question of the round. Ann is first."),
    moved(0, """{"type":"write","word":"Answer","least":1,"most":34,"spaced":true,"signs":"1234567890","text":"BEEF"}""", "She says beef."),
    moved(1, """{"type":"flip","from":{"name":"answer1"},"to":{"name":"answer1"}}""", "Bea trusts her, but it's lamb, so neither gets a spin. Now to the Big Board."),
    moved(1, """{"type":"say","word":"Press your luck"}""", "Bea goes first, with fewer spins. A light jumps around the board until she stops it."),
    moved(1, """{"type":"press","pile":{"name":"board"},"after":3114}""", "She gets what the light is on: \$1,500."),
    moved(0, """{"type":"say","word":"Press your luck"}""", "Ann has 5 spins, and hopes to miss the Whammies, the creatures that take all her money."),
    moved(0, """{"type":"press","pile":{"name":"board"},"after":3380}""", "Ann stops on a sewing machine. It's worth \$449, which counts as money."),
    moved(0, """{"type":"say","word":"Press your luck"}""", "That's not enough to beat Bea's \$1,500, so she presses her luck again."),
    moved(0, """{"type":"press","pile":{"name":"board"},"after":1250}""", "\$1,500! With \$1,949, she's ahead now."),
    moved(0, """{"type":"say","word":"Pass 3 spins to {1}"}""", "A Whammy would take all of that, so Ann stops, and passes her last 3 spins to Bea."),
    moved(1, """{"type":"say","word":"Press your luck"}""", "Bea has to use them. What she wins is hers, but so is a Whammy."),
    moved(1, """{"type":"press","pile":{"name":"board"},"after":2900}""", "A Whammy! Bea loses her \$1,500. But she has 2 spins left, and there's a second round."),
))
