package com.sqftware.gamenight.games.mastermind

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A code at Mastermind, from its hiding to the fourth guess, which cracks it, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 20, "Ann hides a code of four pegs, and Bea has ten guesses to crack it.", listOf(
    moved(0, """{"type":"take","from":{"name":"blue"},"to":{"name":"0-1"}}""", "Ann picks the pegs for her code, where Bea can't see them."),
    moved(0, """{"type":"take","from":{"name":"blue"},"to":{"name":"0-2"}}""", "A color can be in it more than once."),
    moved(0, """{"type":"take","from":{"name":"red"},"to":{"name":"0-3"}}""", ""),
    moved(0, """{"type":"take","from":{"name":"green"},"to":{"name":"0-4"}}""", ""),
    moved(0, """{"type":"say","word":"Hide code"}""", "Now Bea has to work out which colors they are, and in which holes."),
    moved(1, """{"type":"take","from":{"name":"white"},"to":{"name":"1-1"}}""", "With nothing to go by yet, Bea tries two pegs each of two colors."),
    moved(1, """{"type":"take","from":{"name":"white"},"to":{"name":"1-2"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"black"},"to":{"name":"1-3"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"black"},"to":{"name":"1-4"}}""", ""),
    moved(1, """{"type":"say","word":"Guess"}""", "It scores nothing. So there's no white and no black in the code."),
    moved(1, """{"type":"take","from":{"name":"green"},"to":{"name":"2-1"}}""", "She goes on with two of the four colors that are left."),
    moved(1, """{"type":"take","from":{"name":"green"},"to":{"name":"2-2"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"2-3"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"2-4"}}""", ""),
    moved(1, """{"type":"say","word":"Guess"}""", "Three little white pegs. Three of hers have a right color, each in the wrong hole."),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"3-1"}}""", "So any blue in the code is on the left, and any green is on the right."),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"3-2"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"green"},"to":{"name":"3-3"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"red"},"to":{"name":"3-4"}}""", "For the last hole, she tries a new color."),
    moved(1, """{"type":"say","word":"Guess"}""", "All four colors are right. The two black pegs mean that two are in the right hole."),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"4-1"}}""", "Blue can't be on the right, so these two have to be in the right holes."),
    moved(1, """{"type":"take","from":{"name":"blue"},"to":{"name":"4-2"}}""", ""),
    moved(1, """{"type":"take","from":{"name":"red"},"to":{"name":"4-3"}}""", "Then red and green are in each other's holes, and she switches them."),
    moved(1, """{"type":"take","from":{"name":"green"},"to":{"name":"4-4"}}""", ""),
    moved(1, """{"type":"say","word":"Guess"}""", "Four black pegs! Bea cracks it in 4. To win, Ann has to crack Bea's code in fewer."),
))
