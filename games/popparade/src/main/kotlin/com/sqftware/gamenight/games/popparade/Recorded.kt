package com.sqftware.gamenight.games.popparade

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of a game of Trouble, up to a peg that is sent home and the first in its Finish, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 2222, still = 18, "Whoever gets all four pegs around the board and into their Finish first wins.", listOf(
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Ann goes first, and pops the die in its bubble. Only a 6 gets a peg out of Home."),
    moved(0, """{"type":"play","from":{"name":"Blue Home 1"},"positions":[0],"to":{"name":"Blue Start"}}""", "It's a 6, so she starts a blue peg. After a 6, she pops again."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"Blue Start"},"positions":[0],"to":{"name":"Space 28"}}""", "Another 6. Her Start is taken, so that peg goes 6 holes on, clockwise."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"Blue Home 2"},"positions":[0],"to":{"name":"Blue Start"}}""", "A third 6. Now her Start is free, so she gets a second peg out."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"Space 28"},"positions":[0],"to":{"name":"Space 2"}}""", "With a 2, she moves the first one on. That wasn't a 6, so her turn is over."),
    moved(1, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "It's Bea's turn. Her pegs are green."),
    moved(1, """{"type":"play","from":{"name":"Green Home 1"},"positions":[0],"to":{"name":"Green Start"}}""", "She gets a 6 too, and starts a peg."),
    moved(1, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", ""),
    moved(1, """{"type":"play","from":{"name":"Green Start"},"positions":[0],"to":{"name":"Space 13"}}""", "It goes 5, which puts it ahead of Ann's."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Ann would like to land on that green peg."),
    moved(0, """{"type":"play","from":{"name":"Space 2"},"positions":[0],"to":{"name":"Space 4"}}""", "But she can only go 2, which isn't enough."),
    moved(1, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Bea's peg has to get away from hers."),
    moved(1, """{"type":"play","from":{"name":"Space 13"},"positions":[0],"to":{"name":"Space 14"}}""", "It only goes 1."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Ann tries again."),
    moved(0, """{"type":"play","from":{"name":"Space 4"},"positions":[0],"to":{"name":"Space 10"}}""", "She goes 6. Now she's exactly 4 behind Bea's peg, and may pop again."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", ""),
    moved(0, """{"type":"play","from":{"name":"Space 10"},"positions":[0],"to":{"name":"Space 14"}}""", "It's a 4! Any peg that is landed on goes back Home."),
    moved(1, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Bea has no peg on the board now, so nothing but a 6 helps her."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Ann's peg is most of the way around."),
    moved(0, """{"type":"play","from":{"name":"Space 14"},"positions":[0],"to":{"name":"Space 19"}}""", "It goes 5. The blue lane toward the middle, with the numbers, is her Finish."),
    moved(1, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Bea still needs a 6."),
    moved(0, """{"type":"say","word":"Pop","at":[{"name":"bubble"}]}""", "Ann needs at least a 3 to get into her Finish."),
    moved(0, """{"type":"play","from":{"name":"Space 19"},"positions":[0],"to":{"name":"Blue Finish 4"}}""", "A 6 takes her peg all the way in, where nobody can send it back."),
))
