package com.sqftware.gamenight.games.woolywilly

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.drew
import com.sqftware.gamenight.table.moved

private const val SEED = 1L

private val card = WoolyWilly.start(players = 3, Rules.DEFAULT, SEED).card

private val hair = listOf(
    stroke(0, 12.0 to 99.0, 5.0 to 74.0, 7.0 to 48.0, 12.0 to 36.0, 16.0 to 27.0, 21.0 to 20.0),
    stroke(0, 65.0 to 99.0, 73.0 to 74.0, 70.0 to 48.0, 66.0 to 36.0, 62.0 to 27.0, 56.0 to 19.0),
    stroke(0, 20.0 to 100.0, 4.0 to 78.0, 6.0 to 44.0, 14.0 to 24.0, 24.0 to 17.0, 31.0 to 15.0),
    stroke(0, 57.0 to 100.0, 74.0 to 78.0, 71.0 to 44.0, 62.0 to 24.0, 52.0 to 16.0, 46.0 to 14.0),
    stroke(0, 30.0 to 101.0, 4.0 to 84.0, 6.0 to 40.0, 18.0 to 19.0, 30.0 to 14.0, 39.0 to 13.0),
)
private val brows = stroke(1, 34.0 to 101.0, 8.0 to 84.0, 10.0 to 50.0, 21.0 to 30.0, 27.0 to 28.5) + stroke(1, 46.0 to 101.0, 74.0 to 80.0, 66.0 to 44.0, 53.0 to 28.0, 46.0 to 27.5)
private val mustache = stroke(1, 27.0 to 100.0, 8.0 to 88.0, 17.0 to 66.0, 25.0 to 64.0, 35.0 to 61.0) + stroke(1, 51.0 to 100.0, 70.0 to 88.0, 61.0 to 63.0, 52.0 to 63.0, 42.0 to 60.5)
private val beard = stroke(2, 38.0 to 101.0, 40.0 to 92.0, 44.0 to 84.0, 40.0 to 81.0) + stroke(2, 42.0 to 101.0, 44.0 to 91.0, 38.0 to 85.0, 42.0 to 84.0)

/** What each of these seats did with the magnets by then, [said] of the first of them that is new, one after another. */
private fun List<Triple<Int, String, List<Int>>>.drawn(): List<Recorded> = runningFold(emptyList<Int>()) { before, (_, _, more) -> before + more }.drop(1).zip(this) { all, (seat, said) -> drew(seat, said, mapOf(card to Drawing(all))) }

/** Three friends give him hair, a mustache and a beard. */
internal val recorded = Recording(
    seats = 3, seed = SEED, still = 6, "All of Willy's hair lies under his chin. Everyone has a magnet to give him some.",
    listOf(
        Triple(0, "Ann drags a tuft of it up to his head and lets go.", hair[0]),
        Triple(0, "One tuft at a time, he gets a full head of hair.", hair[1] + hair[2]),
        Triple(0, "", hair[3] + hair[4]),
        Triple(1, "Bea works on him at the same time: first his eyebrows.", brows),
        Triple(1, "Then a mustache. Hair on him can still be moved.", mustache),
        Triple(2, "Cy adds a beard.", beard),
    ).drawn() + listOf(
        moved(0, """{"type":"say","word":"I'm done"}""", "Everyone taps I'm done once they like how he looks."),
        moved(1, """{"type":"say","word":"I'm done"}""", ""),
        moved(2, """{"type":"say","word":"I'm done"}""", "Say hello to Wooly Willy!"),
    ),
)
