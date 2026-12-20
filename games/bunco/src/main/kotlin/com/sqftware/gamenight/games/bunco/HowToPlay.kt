package com.sqftware.gamenight.games.bunco

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

/** The round that the rolls are shown in. */
private const val ROUND = 3

internal val howToPlay = listOf(
    Lesson("Win the most of the ${Bunco.ROUNDS} rounds. In round 1 everyone rolls for 1s, in round 2 for 2s, and so on, up to 6s in round 6."),
    Lesson("Roll the three dice. For as long as you score, you roll again. When a roll scores nothing, your turn is over, and the dice go to the next player.", title = "Your turn"),
    Lesson(
        "Each die that shows the round's number scores a point. The rolls here are from round $ROUND, so they are for ${ROUND}s. When you roll a Bunco, you also take the fuzzy die.",
        title = "What a roll scores",
        shows = rolls,
    ),
    Lesson(
        "The first player to reach ${Bunco.TARGET} points wins the round, and rings the bell. Whoever has won the most rounds wins the game. A tie goes to whoever rolled more Buncos, and then to whoever scored more points.",
        title = "Winning",
    ),
)

private val rolls: Illustration get() {
    val scenes = listOf(
        rolled(3, 5, 1) { "One 3 scores $it point." },
        rolled(3, 6, 3) { "Two 3s score $it." },
        rolled(3, 3, 3) { "Three 3s are a Bunco, worth $it." },
        rolled(5, 5, 5) { "Three of any other number are a baby bunco, worth $it." },
        rolled(2, 4, 6) { "With no 3s, your turn is over." },
    )

    return Illustration(scenes, "When you roll for 3s: ${scenes.joinToString(" ") { it.caption }}")
}

/** What a turn that starts with this roll [says] of its points, with the dice that count for nothing dimmed. */
private fun rolled(vararg dice: Int, says: (points: Int) -> String): Scene {
    val rolling = Bunco.start(2, Rules.DEFAULT, seed = 0).copy(won = List(ROUND - 1) { Seat(0) }, dice = dice.asList(), isRolling = true)
    val counted = checkNotNull(Bunco.onward(rolling))

    return Scene(TableView(Bunco.view(counted, Seat(0)).piles.map { it.copy(tally = "") }), says(counted.turnPoints))
}
