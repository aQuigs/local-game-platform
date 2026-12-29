package com.sqftware.gamenight.games.backgammon

import com.sqftware.gamenight.games.backgammon.Backgammon.pile
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val points = rules[Backgammon.pointsOption]

    return listOfNotNull(
        Lesson("Be the first to move all 15 of your checkers around the board and off it."),
        Lesson(
            "Your checkers go along the other player's side of the board, away from the tray, then back along your side to your home, which is the six points by the tray. The other player's checkers go the opposite way. " +
                "Points are numbered from each player's own tray, 1 to 24.",
            title = "The way around",
            shows = wayAround,
        ),
        Lesson(
            "Roll one die each to see who goes first. Whoever rolls higher plays both dice. After that, take turns rolling two dice. Each die moves a checker as many points as it shows, and both dice can move the same checker. " +
                "If the two dice show the same number, you get four moves of that number instead of two. " +
                "Tap a checker, then where it goes, or drag it there. You have to use every die you can. You can take your moves back until you tap Done.",
            title = "Rolling and moving",
        ),
        Lesson("You can't land on a point where the other player has two or more checkers. If they have only one there, you hit it. Here, white has rolled a 3.", title = "Where you can land", shows = landings),
        Lesson(
            "A checker that is hit goes to the bar, in the middle of the board. It starts over from the other player's home. If you have a checker on the bar, you can't move any other until it is back in.",
            title = "Hitting a checker",
            shows = hit,
        ),
        Lesson(
            "Once all your checkers are home, you can move them off the board, into the tray. A die that shows more than you need works only for the checkers with the farthest to go.",
            title = "Moving off the board",
            shows = bearingOff,
        ),
        Lesson(
            "Play until someone has $points points. A game is worth 1. It is worth 2 if the loser has no checker off the board yet, which is a gammon, " +
                "and 3 if the loser also has a checker on the bar or in the winner's home, which is a backgammon. If you resign a game, the other player can play on for one of those.",
            title = "Points",
        ).takeIf { points > 1 },
        Lesson(
            "Before you roll, you can offer to double what the game is worth. The other player accepts, or gives up the game for what it was worth. Whoever accepted last is the only one who can double next. " +
                "Once someone is a point short of winning, the next game has no doubling.",
            title = "The doubling cube",
        ).takeIf { points > 1 && rules[Backgammon.cubeOption] },
    )
}

private val white = Seat(0)
private val black = Seat(1)

/** All of the board, by the columns and rows of its points, and then from the bar to the last of white's home. */
private val everywhere = 0..13 to 0..1
private val barAndHome = 6..12 to 0..1

private val wayAround get() = Illustration(
    listOf(Scene(position(mapOf(24 to 1)).part(everywhere), goes = (OFF until 24).map { pile(white, it) }.toSet())),
    "The board has 12 points along each side, and a tray at its right end. A checker of yours starts beside the tray on the far side, goes left along that side, then right along your side, and into the tray.",
)

private val landings: Illustration get() {
    fun landing(caption: String, theirs: Int): Scene {
        val position = position(mapOf(6 to 1), mapOf(across(3) to theirs))
        val isOpen = position.steps(white, listOf(3)).any { it.to == 3 }

        return Scene(position.part(7..11 to 1..1), caption, goes = if (isOpen) setOf(pile(white, 3)) else emptySet(), isAllowed = isOpen)
    }

    return Illustration(
        listOf(landing("Empty", theirs = 0), landing("One: a hit", theirs = 1), landing("Two: blocked", theirs = 2)),
        "White rolls a 3. A white checker can go to the point three ahead if it is empty, or if there is one black checker on it, but not if there are two.",
    )
}

private val hit: Illustration get() {
    val before = position(mapOf(6 to 1), mapOf(across(3) to 1))
    val after = before.then(white, 3)

    return Illustration(
        listOf(Scene(before.part(barAndHome), "1. White moves"), Scene(after.part(barAndHome), "2. A hit"), Scene(after.then(black, 5).part(barAndHome), "3. Back in")),
        "White moves a checker onto a black one, which goes to the bar. On black's turn, that checker comes back into white's home, where black has the farthest to go.",
    )
}

private val bearingOff: Illustration get() {
    val columns = 9..13 to 1..1
    val before = position(mapOf(4 to 1, 2 to 2))
    val dice = laid(listOf(Die(6)), kind = PieceKind.DIE).piles

    return Illustration(
        listOf(Scene(before.part(columns).run { copy(piles = piles + dice) }, next = before.then(white, 6).part(columns))),
        "White has a checker 4 points from the tray and two that are 2 points from it. A 6 is more than any of them needs, so it takes only the farthest one into the tray.",
    )
}

/** Each player's checkers, as how many are on which of their own points. */
private fun position(whites: Map<Int, Int>, blacks: Map<Int, Int> = emptyMap()) = Position(listOf(whites, blacks).map { placed -> List(BAR + 1) { placed[it] ?: 0 } })

/** After the only move that [die] lets [seat] make. */
private fun Position.then(seat: Seat, die: Int) = after(seat, steps(seat, listOf(die)).single())

/** As white sees these columns and rows. */
private fun Position.part(of: Pair<IntRange, IntRange>): TableView =
    Backgammon.view(BackgammonState(seed = 0, scores = emptyMap(), target = 1, hasCube = false, position = this), white).part(of.first, of.second)
