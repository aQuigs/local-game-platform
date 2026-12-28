package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)

private fun jumped(from: Int, to: Int, said: String) = Recorded(ann, PegGame.jumping(ann, from, to), said)

/** Down to one tee, as hardly any game by guessing gets. */
internal val recorded = Recording(seats = 1, seed = 1, still = 7, "Ann has a board with 15 holes, and 14 golf tees beside it.", listOf(
    Recorded(ann, PegGame.emptying(ann, 0), "She leaves the top hole empty. A tee goes into each of the others."),
    jumped(holeAt(3, 1), holeAt(1, 1), "A tee jumps up over the one beside it, into the empty hole. The blue one comes off."),
    jumped(holeAt(3, 3), holeAt(3, 1), "Tees can jump sideways too. This one takes another off from its own row."),
    jumped(holeAt(1, 1), holeAt(3, 3), "The tee at the top jumps back down. In a corner, it could get left behind."),
    jumped(holeAt(4, 1), holeAt(2, 1), "A yellow tee jumps up the left side."),
    jumped(holeAt(4, 4), holeAt(2, 2), "Another does the same on the right. Nine tees are left."),
    jumped(holeAt(5, 2), holeAt(3, 2), "Now the bottom row. This tee jumps up into the middle."),
    jumped(holeAt(5, 4), holeAt(5, 2), "One jumps along the row, to land beside the tee in the corner."),
    jumped(holeAt(5, 1), holeAt(5, 3), "So the corner tee has one to jump over, and gets out."),
    jumped(holeAt(5, 3), holeAt(3, 3), "The same tee jumps again, up over a yellow one. Five are left."),
    jumped(holeAt(2, 2), holeAt(4, 4), "This one jumps down, to land beside the last corner tee."),
    jumped(holeAt(5, 5), holeAt(3, 3), "That tee jumps out over it. Three are left, close together."),
    jumped(holeAt(3, 3), holeAt(3, 1), "It jumps again, and lands beside the only other tee."),
    jumped(holeAt(3, 1), holeAt(1, 1), "One more jump, and one tee is left. Ann is genius."),
))
