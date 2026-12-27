package com.sqftware.gamenight.games.candyland

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of Candy Land, by way of a shortcut, candy cards and a sticky space, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1037, still = 3, "Draw cards, follow their colors, and be the first to reach Home Sweet Home.", listOf(
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann draws a purple square, so her red pawn goes to the first purple space."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Bea's green space is the start of the Rainbow Trail, a shortcut. Her blue pawn takes it."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann draws a card with candy on it. That takes her straight to its picture, far ahead."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Two orange squares take Bea to the second orange space ahead."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann goes to the next purple space."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Bea draws the gumdrop. A candy card can also take a pawn back, and this one does."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann draws two red squares, and gets close to the end of the path."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Bea stops on a space with a black dot. She's stuck there until she draws yellow."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann goes to the next red space."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Bea draws yellow right away. That frees her, and takes her to the next yellow space."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "Ann goes to the last orange space there is."),
    moved(1, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "The peanut brittle takes Bea to its house. But Ann is nearly home."),
    moved(0, """{"type":"flip","from":{"name":"pack"},"to":{"name":"discards"}}""", "There's no orange space left ahead of Ann, so this card takes her home. She wins!"),
))
