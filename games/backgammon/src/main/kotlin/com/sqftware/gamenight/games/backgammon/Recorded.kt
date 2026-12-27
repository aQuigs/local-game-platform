package com.sqftware.gamenight.games.backgammon

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Backgammon, up to a hit and the way back in from the bar, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 94023815, still = 10, "The first to bring all 15 of their checkers around the board and off it wins.", listOf(
    moved(0, """{"type":"roll","pile":{"name":"die1"}}""", "Each rolls one die to see who goes first. Ann gets a 3."),
    moved(1, """{"type":"roll","pile":{"name":"die2"}}""", "Bea gets a 1. So Ann goes first, and plays both dice: the 3 and the 1."),
    moved(0, """{"type":"play","from":{"name":"point8"},"positions":[2],"to":{"name":"point5"}}""", "The 3 takes a white checker three points, as the triangles are called, into her home."),
    moved(0, """{"type":"play","from":{"name":"point6"},"positions":[4],"to":{"name":"point5"}}""", "The 1 puts another beside it. Bea can't land on a point with two or more."),
    moved(0, """{"type":"say","word":"Done","at":[{"name":"dice"}]}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls a 6 and a 2. Her black checkers go the opposite way around."),
    moved(1, """{"type":"play","from":{"name":"point1"},"positions":[1],"to":{"name":"point7"}}""", "The 6 gets one out of Ann's home. But it's alone on its point, which is a risk."),
    moved(1, """{"type":"play","from":{"name":"point12"},"positions":[4],"to":{"name":"point14"}}""", "The 2 brings another closer to Bea's home, at the upper right."),
    moved(1, """{"type":"say","word":"Done","at":[{"name":"dice"}]}""", ""),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "Ann rolls a 6 and a 1. Either could land on that lone black checker."),
    moved(0, """{"type":"play","from":{"name":"point13"},"positions":[4],"to":{"name":"point7"}}""", "The 6 does, and hits it. It goes to the bar, in the middle of the board."),
    moved(0, """{"type":"play","from":{"name":"point8"},"positions":[1],"to":{"name":"point7"}}""", "The 1 joins it. Now Ann holds three points in a row."),
    moved(0, """{"type":"say","word":"Done","at":[{"name":"dice"}]}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea's checker can only come back in on Ann's point 6 or 5. Ann holds both."),
    moved(0, """{"type":"roll","pile":{"name":"dice"}}""", "So it's Ann's turn again. She rolls a double, which gives her four moves of 2."),
    moved(0, """{"type":"play","from":{"name":"point6"},"positions":[3],"to":{"name":"point4"}}""", "Two of them make her another point."),
    moved(0, """{"type":"play","from":{"name":"point6"},"positions":[2],"to":{"name":"point4"}}""", "That's four in a row now, which is hard to get past."),
    moved(0, """{"type":"play","from":{"name":"point13"},"positions":[3],"to":{"name":"point11"}}""", "With the other two, a pair comes closer to home."),
    moved(0, """{"type":"play","from":{"name":"point13"},"positions":[2],"to":{"name":"point11"}}""", "They go together, so that neither is left alone."),
    moved(0, """{"type":"say","word":"Done","at":[{"name":"dice"}]}""", ""),
    moved(1, """{"type":"roll","pile":{"name":"dice"}}""", "Bea rolls a 3 and a 2. Ann holds neither of those points."),
    moved(1, """{"type":"play","from":{"name":"bar","seat":1},"positions":[0],"to":{"name":"point3"}}""", "So the 3 brings Bea's checker back in. It has to go all the way around again."),
    moved(1, """{"type":"play","from":{"name":"point1"},"positions":[0],"to":{"name":"point3"}}""", "The 2 puts another beside it, and now neither can be hit."),
    moved(1, """{"type":"say","word":"Done","at":[{"name":"dice"}]}""", "On it goes. Once all 15 are home, a player's checkers can move off the board."),
))
