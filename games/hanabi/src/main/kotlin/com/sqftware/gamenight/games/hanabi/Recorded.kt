package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.seats

private val pair = seats(2)
private val ann = pair.first()
private val bea = pair.last()

/** Two who play only what they were told enough of, dealt what lets every clue point out just one card. */
internal val recorded = Recording(seats = 2, seed = 260, still = 10, "Ann sees Bea's cards and Bea sees Ann's, but neither sees their own.", listOf(
    annMakes(Hanabi.clue(bea, 4, Clue.OfNumber(1)), "Ann uses a clue token to tell Bea which card is a 1. There's only one."),
    beaMakes(Hanabi.play(bea, 4), "Every firework starts with a 1, so Bea plays it. It turns out to be yellow."),
    annMakes(Hanabi.discard(ann, 0), "Ann discards a card nobody has said anything about, to get the token back."),
    beaMakes(Hanabi.clue(ann, 0, Clue.OfColor(FireworkColor.BLUE)), "Bea tells Ann which card is blue. Why say so now? It must be the next one."),
    annMakes(Hanabi.play(ann, 0), "So Ann plays it, and it's the blue 1."),
    beaMakes(Hanabi.clue(ann, 0, Clue.OfColor(FireworkColor.GREEN)), "Bea points out a green card in the same way."),
    annMakes(Hanabi.play(ann, 0), "It's the green 1, so three fireworks are started."),
    beaMakes(Hanabi.clue(ann, 1, Clue.OfColor(FireworkColor.RED)), "Now a red one."),
    annMakes(Hanabi.play(ann, 1), "It's the red 1, so only white is left to start."),
    beaMakes(Hanabi.clue(ann, 1, Clue.OfNumber(2)), "Bea tells Ann which card is a 2. Four fireworks are waiting for one."),
    annMakes(Hanabi.play(ann, 1), "It fits: it's the yellow 2."),
    beaMakes(Hanabi.clue(ann, 4, Clue.OfColor(FireworkColor.WHITE)), "Bea tells Ann which card is white."),
    annMakes(Hanabi.play(ann, 4), "It's the white 1. All five are started, for 6 points so far."),
))

private fun annMakes(move: Move, said: String) = Recorded(ann, move, said)

private fun beaMakes(move: Move, said: String) = Recorded(bea, move, said)
