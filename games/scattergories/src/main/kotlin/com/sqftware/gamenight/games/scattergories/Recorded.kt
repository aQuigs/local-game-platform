package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private fun filled(seat: Int, line: Int, text: String, said: String = "") =
    Recorded(Seat(seat), Move.Fill(PileId("sheet0", Seat(seat)), Category.PER_LIST, Scattergories.LONGEST, line, text), said)

private fun made(seat: Int, move: Move, said: String = "") = Recorded(Seat(seat), move, said)

/** The start of a round of Scattergories, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 40, still = 7, "Find something for each category that starts with the letter, and that nobody else has.", listOf(
    made(0, Scattergories.roll, "Ann rolls a B, and time starts. Everyone has the same twelve categories."),
    filled(0, 0, "BIKE", "Ann writes “bike” for something in a garage. She can't see what the others write."),
    filled(1, 0, "BEAR"),
    filled(0, 2, "BURRITO", "You can fill in the lines in any order, so she goes on to something messy to eat."),
    filled(2, 0, "BIKE"),
    filled(0, 3, "BANG"),
    filled(0, 11, "BANANA PEEL", "Nothing comes to mind for some of them. She skips to the last."),
    made(0, Scattergories.stop, "Time ends early once everyone is done."),
    made(1, Scattergories.stop),
    made(2, Scattergories.stop, "Now all the answers are read out. Ann and Cy both have “bike,” so neither gets a point."),
    made(2, Scattergories.doubt(line = 0, place = 1), "Bea has “bear.” Is that something in a garage? Cy taps it, and everyone votes."),
    made(0, Scattergories.fails, "Ann says that it doesn't count."),
    made(1, Scattergories.counts, "Bea has a vote too."),
    made(2, Scattergories.counts, "Two say that it counts, so Bea gets her point."),
))
