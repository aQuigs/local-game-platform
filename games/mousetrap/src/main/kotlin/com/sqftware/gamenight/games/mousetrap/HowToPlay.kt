package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part

internal val howToPlay: List<Lesson> get() = listOf(
    Lesson("Be the last mouse left. Build a trap together, then catch the others under its cage."),
    Lesson(
        "Roll the die, move your mouse that far, and do what the space says. If it sends you to another space, you just go there, and don't do what that one says.",
        title = "Your turn",
        shows = spaces,
    ),
    Lesson(
        "A space with numbers on it builds, if one of them is the number of players. Drag the next part to where its outline is on the trap, and take 1 cheese for it. Build 2 is two parts and 2 cheeses. " +
            "Once the pile of cheese is gone, you take yours from whoever has the most.",
        title = "Building the trap",
    ),
    Lesson(
        "At the end of the track, every mouse keeps going around the loop. With the trap finished, stop on Turn Crank to set it off over every mouse on the Cheese Wheel. " +
            "To get one there, pay 1 cheese, pick a rival, and roll to move their mouse. You can do that as often as you have cheese. A mouse on Safe can't be moved.",
        title = "The loop",
        shows = loop,
    ),
    Lesson(
        "First, drag every loose piece to its place, and on to how it is to lie: the boot, the marble in its bucket, the other marble, the diver and the cage. How you set them decides if the trap works. " +
            "Set a piece too loosely and it falls. Set it too firmly and nothing knocks it over: hang the cage a little to one side of the tip of its post, since it won't shake off if it's centered. " +
            "Then drag the crank around, slowly, since a jerk shakes everything. It gets heavy just before it lets go. Drag anywhere else to turn the trap.",
        title = "Setting the trap",
        shows = setting,
    ),
    Lesson(
        "Each mouse you catch is out of the game, and you get its cheese. If the trap stalls, everyone on the Cheese Wheel runs to Safe.",
        title = "Setting it off",
        shows = caught,
    ),
)

private val you = Seat(0)
private val rival = Seat(1)

/** You are on Turn Crank with the trap finished, and your rival's mouse is on the Cheese Wheel. */
private fun cranking(trap: Contraption = Contraption(Contraption.PARTS, LoosePiece.entries.associateWith { it.set })) =
    MouseTrapState(seed = 0, you, Contenders(2), listOf(CRANK, WHEEL), listOf(5, 5), trap, Phase.Cranking(), said = Notice("sets the trap", you))

/** Without a mouse on them, for all of what they say to be read, and on the near side of the board, where that is upright. */
private val spaces: Illustration get() {
    val board = cranking().copy(trap = Contraption(), phase = Phase.Roll).view(you).run { copy(piles = piles.filter { it.id == MouseTrap.trap }) }

    return listOf(17, 7, 10).map { Scene(board.around(it), TRACK[it].does) }.captioned("Three spaces, each with what it does printed on it.")
}

private val Space.does get() = when (this) {
    is Space.Build -> "Build"
    is Space.Cheese -> "Take cheese"
    is Space.Go -> "Move"
    else -> ""
}

private fun TableView.around(space: Int): TableView {
    val left = (foot(space).first.toInt() - AROUND / 2).coerceAtLeast(0)

    return part(left until left + AROUND, SIDE - AROUND until SIDE).copy(piles = piles)
}

/** How many cells across and down of the board show a space with those beside it. */
private const val AROUND = 20

private val loop: Illustration get() {
    val board = cranking().copy(phase = Phase.Roll).view(you)

    return Illustration(listOf(Scene(board.part(0..34, 0..40))), "The loop in the corner of the board: Safe, Build 2, Turn Crank, Build 2, Take 2 pieces of cheese, and the Cheese Wheel under the cage. Your mouse is on Turn Crank, and your rival's is on the Cheese Wheel.")
}

/** What comes of a bucket that hangs so, by the rules of the trap itself. One that is tipped forward too far falls as soon as it is let go. */
private val setting: Illustration get() = Illustration(
    later {
        listOf("Tipped back" to -350, "Level" to LoosePiece.BUCKET.set.along).map { (caption, along) ->
            val trap = cranking().trap.run { copy(lies = lies + (LoosePiece.BUCKET to Placement(along)), held = LoosePiece.BUCKET) }

            Scene(cranking(trap).view(you).toy, caption, isAllowed = launch(trap.setting(), jolt = STEADY).stalled == null)
        }
    },
    "A bucket that is tipped back is too firm for the boot to knock over. One that hangs level tips over when the boot kicks it, and pours out its marble.",
)

/** How a careful hand on the crank jolts the board, in centimeters a second. */
private const val STEADY = 3.0

private val caught: Illustration get() = Illustration(
    later {
        val set = cranking()
        val caught = Phase.Caught(launch(set.trap.setting(), jolt = 0.0).reaction)

        listOf(Scene(set.copy(phase = caught).view(you).toy))
    },
    "The cage has come down over a red mouse on the Cheese Wheel.",
)

private val TableView.toy get() = TableView(piles.filter { it.id == MouseTrap.trap })
