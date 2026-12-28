package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)

private fun jumped(from: Hole, to: Hole, said: String) = Recorded(ann, PegGame.jumping(ann, HOLES.indexOf(from), HOLES.indexOf(to)), said)

/** Down to one tee, as hardly any game by guessing gets. */
internal val recorded = Recording(seats = 1, seed = 1, still = 7, "Ann has a board with 15 holes, and 14 golf tees beside it.", listOf(
    Recorded(ann, PegGame.emptying(ann, 0), "She leaves the top hole empty. A tee goes into each of the others."),
    jumped(Hole(2, 0), Hole(0, 0), "A tee jumps up over the one beside it, into the empty hole. The blue one comes off."),
    jumped(Hole(2, 2), Hole(2, 0), "Tees can jump sideways too. This one takes another off from its own row."),
    jumped(Hole(0, 0), Hole(2, 2), "The tee at the top jumps back down. In a corner, it could get left behind."),
    jumped(Hole(3, 0), Hole(1, 0), "A yellow tee jumps up the left side."),
    jumped(Hole(3, 3), Hole(1, 1), "Another does the same on the right. Nine tees are left."),
    jumped(Hole(4, 1), Hole(2, 1), "Now the bottom row. This tee jumps up into the middle."),
    jumped(Hole(4, 3), Hole(4, 1), "One jumps along the row, to land beside the tee in the corner."),
    jumped(Hole(4, 0), Hole(4, 2), "So the corner tee has one to jump over, and gets out."),
    jumped(Hole(4, 2), Hole(2, 2), "The same tee jumps again, up over a yellow one. Five are left."),
    jumped(Hole(1, 1), Hole(3, 3), "This one jumps down, to land beside the last corner tee."),
    jumped(Hole(4, 4), Hole(2, 2), "That tee jumps out over it. Three are left, close together."),
    jumped(Hole(2, 2), Hole(2, 0), "It jumps again, and lands beside the only other tee."),
    jumped(Hole(2, 0), Hole(0, 0), "One more jump, and one tee is left. Ann is genius."),
))
