package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.Cueing
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.later

internal fun howToPlayCouronne(rules: Rules): List<Lesson> = with(Couronne) {
    val each = rules[ringsOption]

    listOfNotNull(
        Lesson("Sink all $each rings of your color in the corner pockets before the other team sinks theirs.", shows = Illustration(later { listOf(shown(start(2, rules, seed = 1))) }, "$each rings of each color lie in circles in the middle of a square board, with a pocket in each corner. The cue ring is on the line of whoever shoots.")),
        Cueing.yourShot(
            "Slide the cue ring along your line to where you like" + (if (rules[leftOption]) ", or with two players, along the one on your left" else "") + ". Drag anywhere else to aim, slowly to aim finely, and always forward" + (if (rules[straightOption]) ", no flatter than 45° to your line" else "") + ".",
            struck = "ring", rules[strayOption], rules[lineOption],
        ),
        Lesson(
            "Sink a ring of yours and you shoot again. A ring of theirs stays down too, and your turn ends" +
                (if (rules[costOption]) ": if you sank one of yours with it, one of yours also comes back to the middle." else ", whatever else you sank."),
            title = "Going on",
        ),
        Lesson(
            "If the cue ring falls in a pocket, your turn ends, and one of the rings that you have sunk comes back to the middle.",
            title = "The cue ring",
            shows = Illustration(
                later { scratched().let { state -> listOf(shown(state, "The cue ring falls"), shown(rolls(state).last(), "A ring comes back")) } },
                "On the left, the cue ring drops into a corner pocket. On the right, a ring is back in the middle of the board, and the cue ring is on the other player's line.",
                inOrder = true,
            ),
        ),
        Lesson(
            "You can't shoot backward. A ring behind your own line has to be hit from the other side of the board, by a cue ring that comes back from there. So it is worth sending theirs behind their line.",
            title = "Behind the line",
            shows = Illustration(
                later { banked().let { rolls -> listOf(shown(rolls.first(), "Shot at the far side"), shown(rolls.last { it.under != null }, "And back")) } },
                "On the left, the cue ring is aimed past the middle at the far side of the board, and a ring lies behind the line it is shot from. On the right, the cue ring has come back and knocked that ring away.",
                inOrder = true,
            ),
        ),
        Lesson("When a ring of yours hangs over a pocket so far that you see down through its hole, you may blow on it once a turn, instead of a shot. It may fall or not.", title = "Blowing").takeIf { rules[blowOption] },
        Lesson("Partners sit across from each other, and the teams take turns around the board. With three, one plays alone and shoots by turns from the two sides between the others.", title = "Three or four"),
        Lesson("Whoever sinks their last ring wins. But if they shot first, the other team gets one more turn, and it is a tie if that team sinks all of theirs in it. A ring sunk for the others counts for them, even their last.", title = "The end"),
    )
}

internal fun rolls(state: CouronneState) = generateSequence(state) { Couronne.onward(it) }

/** With these rings on the board, by their numbers, of which the first team has the odd ones, and those sunk, before that turn. */
internal fun lying(vararg rings: Pair<Int, Vector>, sunk: List<Int> = emptyList(), rules: Rules = Rules.DEFAULT, turn: Int = 0): CouronneState {
    val start = Couronne.start(2, rules, seed = 1).copy(isBreak = false, turn = turn)
    val places = rings.toMap()

    return start.copy(
        cue = start.cue.copy(seat = start.seat),
        rings = start.rings.mapNotNull { ring ->
            places[ring.number]?.let { ring.copy(at = it) }
                ?: ring.takeIf { it.number in sunk }?.copy(pocket = 1, at = PocketBoard.POCKETS[1] + Vector(0.022, 0.0).spun(sunk.indexOf(ring.number) * 2.1), down = PocketBoard.DEEP)
        },
    )
}

internal fun CouronneState.shot(from: Vector, to: Vector, fast: Int) =
    Couronne.choices(this, seat).last().effect(Move.Hold(Couronne.board, cue.sent(from, to).copy(fast = fast)))

/** As the cue ring falls. */
private fun scratched(): CouronneState {
    val lies = lying(1 to Vector(-0.18, 0.12), 2 to Vector(0.02, 0.2), 4 to Vector(-0.05, -0.12), 7 to Vector(0.2, -0.05), sunk = listOf(3, 5, 9))

    return rolls(lies.shot(PocketBoard.onLine(0, -0.1), PocketBoard.POCKETS[2], fast = 2_300)).first { state -> state.rings.any { it.number == 0 && it.pocket != null } }
}

/** A shot off the far side at a ring behind the line that it is shot from, from its start to its end. */
private fun banked(): List<CouronneState> {
    val lies = lying(1 to Vector(0.1, -0.33), 2 to Vector(-0.2, 0.15), 6 to Vector(0.24, 0.1), 3 to Vector(-0.12, 0.3), sunk = listOf(5, 9, 11))

    return rolls(lies.shot(PocketBoard.onLine(0, -0.1), Vector(0.0, 0.386), fast = 4_200)).toList()
}

private fun shown(state: CouronneState, caption: String = "") = Scene(TableView(Couronne.view(state, state.seat).piles), caption)
