package com.sqftware.gamenight.games.bunco

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first round of Bunco, won by a Bunco, and the start of the second, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 3971, still = 9, "Round 1 is for 1s, round 2 for 2s, and so on. The first to 21 points wins the round.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls no 1s, so her turn is over at once."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls a 1. That's a point, and whoever scores rolls again."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "No 1s this time, so it's Cy's turn. Bea keeps her point."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Cy scores a point too."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Three alike of any other number are a baby bunco, for 5 points. Cy now has 6."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "No 1s, so Cy's turn is over."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "No 1s for Ann again. Bunco is all luck, with nothing to decide."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Two 1s are worth 2 points."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Three 1s! In round 1, that's a Bunco, for 21 points. It wins Bea the round at once."),
    moved(1, """{"type":"say","word":"Ring the bell"}""", "She rings the bell, and gets the fuzzy die until someone else rolls a Bunco."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "Round 2 is for 2s, and everyone starts from 0 again. Cy rolls two of them."),
    moved(2, """{"type":"roll","pile":{"name":"dice"}}""", "But then none."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann scores at last, with a 2."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "And another."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "That's it for her turn. Whoever has won the most rounds after all six wins the game."),
))
