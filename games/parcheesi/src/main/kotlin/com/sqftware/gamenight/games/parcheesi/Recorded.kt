package com.sqftware.gamenight.games.parcheesi

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of a game of Parcheesi, up to a pawn that is sent back and the 20 spaces that earns, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1307, still = 30, "Whoever gets all four pawns around the board and HOME first wins.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann goes first. She rolls two dice, and each one is a move of its own."),
    moved(0, """{"type":"play","from":{"name":"greenstart"},"positions":[0],"to":{"name":"space1"}}""", "Only a five gets a pawn out of START, so the 5 enters one of her green pawns."),
    moved(0, """{"type":"play","from":{"name":"space1"},"positions":[0],"to":{"name":"space2"}}""", "Then it goes 1 for the other die."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls a 5 as well."),
    moved(1, """{"type":"play","from":{"name":"bluestart"},"positions":[0],"to":{"name":"space35"}}""", "She enters a blue pawn on her own side of the board."),
    moved(1, """{"type":"play","from":{"name":"space35"},"positions":[0],"to":{"name":"space37"}}""", "It goes 2, the same way around as Ann's."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Another 5 for Ann. If a five can enter a pawn, it has to."),
    moved(0, """{"type":"play","from":{"name":"greenstart"},"positions":[0],"to":{"name":"space1"}}""", "So she gets a second pawn out."),
    moved(0, """{"type":"play","from":{"name":"space2"},"positions":[0],"to":{"name":"space6"}}""", "Her first one goes 4."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls the same as before."),
    moved(1, """{"type":"play","from":{"name":"bluestart"},"positions":[0],"to":{"name":"space35"}}""", "She enters a second pawn too."),
    moved(1, """{"type":"play","from":{"name":"space35"},"positions":[0],"to":{"name":"space37"}}""", "It joins the first. Two pawns on a space make a blockade, which nobody can pass."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 2 and 6."),
    moved(0, """{"type":"play","from":{"name":"space6"},"positions":[0],"to":{"name":"space8"}}""", "The 2 takes a pawn to a blue space, where nobody can send it back."),
    moved(0, """{"type":"play","from":{"name":"space1"},"positions":[0],"to":{"name":"space7"}}""", "The 6 moves the other one."),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 1 and 3, and has to play both if she can."),
    moved(1, """{"type":"play","from":{"name":"space37"},"positions":[0],"to":{"name":"space38"}}""", "That breaks up her blockade. One pawn goes on alone."),
    moved(1, """{"type":"play","from":{"name":"space38"},"positions":[0],"to":{"name":"space41"}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls 6 and 3."),
    moved(0, """{"type":"play","from":{"name":"space8"},"positions":[0],"to":{"name":"space14"}}""", "She moves the same pawn with both."),
    moved(0, """{"type":"play","from":{"name":"space14"},"positions":[0],"to":{"name":"space17"}}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls 1 and 4, which make a five together."),
    moved(1, """{"type":"play","from":{"name":"bluestart"},"positions":[0],"to":{"name":"space35"}}""", "So she can enter a third pawn."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls a doublet, two 6s. Once she has played them, she rolls again."),
    moved(0, """{"type":"play","from":{"name":"space17"},"positions":[0],"to":{"name":"space23"}}""", "Her front pawn goes 12 in all."),
    moved(0, """{"type":"play","from":{"name":"space23"},"positions":[0],"to":{"name":"space29"}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Another doublet. But a third in a row would send her front pawn back to START."),
    moved(0, """{"type":"play","from":{"name":"space29"},"positions":[0],"to":{"name":"space31"}}""", "It goes 2 and 2, and then Ann has to roll again."),
    moved(0, """{"type":"play","from":{"name":"space31"},"positions":[0],"to":{"name":"space33"}}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "It's no doublet, and one of Bea's pawns is exactly 4 ahead."),
    moved(0, """{"type":"play","from":{"name":"space33"},"positions":[0],"to":{"name":"space37"}}""", "Ann lands on it and sends it back to START. That earns her 20 more spaces."),
    moved(0, """{"type":"play","from":{"name":"space7"},"positions":[0],"to":{"name":"space10"}}""", "First, she has to play the 3 she rolled."),
    moved(0, """{"type":"play","from":{"name":"space37"},"positions":[0],"to":{"name":"space57"}}""", "Then the 20 takes her front pawn far away from the rest of Bea's."),
))
