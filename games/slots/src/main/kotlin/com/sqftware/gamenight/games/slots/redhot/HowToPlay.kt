package com.sqftware.gamenight.games.slots.redhot

import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.grouped

/** What three of each symbol along a line pay at the smallest bet, which is a credit on each line. */
internal fun redHotWorths(): List<Worth> = (
    listOf("Three wilds" to TOP) + listOf("Three red 777s", "Three red 77s", "Three red 7s", "Three blue 7s", "Three white 7s").zip(SEVENS.values) +
        listOf("Any three 7s" to ANY, "Two wilds" to WILDS[2], "One wild" to WILDS[1])
    ).map { (name, pays) -> Worth(name, pays.grouped, PieceKind.PROP, pieces = emptyList()) }

/** The machine once its reels have stopped with these letters on their middle row, in one of its [free] games or not. */
private fun stopped(middle: String, free: FreeGames? = null): MoneyReels {
    val at = middle.mapIndexed { reel, letter -> TripleRedHot.rings[reel].let { ring -> (ring.indexOf(letter) - 1).mod(ring.length) } }
    val spun = TripleRedHot.spun(at, TripleRedHot.standing(TripleRedHot.bets.first(), at, credits = 100).copy(free = free))

    return spun.copy(spins = spun.spins.map { spin -> spin.copy(stops = spin.stops.map { ReelSpin.STANDS }, from = 0) })
}

internal fun redHotLessons(shown: Shown): List<Lesson> = listOf(
    Lesson(
        "There are five lines across the reels, and every spin plays all of them: the three rows, and both ways from corner to corner. Three alike along one win. Any three 7s win too, but less.",
        title = "Winning",
        shows = listOf(Scene(shown(stopped("222")), "Three red 77s along the middle pay ${stopped("222").lines.first().pays}.")).captioned(),
    ),
    Lesson(
        "The Triple Red Hot symbol is wild: it stands for any 7 and triples the win. Two wilds triple it twice. A wild with no win along its line still pays a little by itself.",
        title = "The wild",
        shows = listOf(Scene(shown(stopped("T22")), "With a wild beside them, two red 77s pay ${stopped("T22").lines.first().pays}.")).captioned(),
    ),
    Lesson(
        "A Bonus anywhere on each of the three reels pays your bet back and wins $FREE free games, and in those it wins $FREE more. Every free game pays from 2 to 7 times as much, but for three wilds, which always pay the same.",
        title = "Free games",
        shows = listOf(
            Scene(shown(stopped("***")), "Three Bonus symbols win $FREE free games."),
            Scene(shown(stopped("222", FreeGames(played = 1, of = FREE, times = 3))), "In a free game at 3x, three red 77s pay ${stopped("222", FreeGames(1, FREE, times = 3)).lines.first().pays}."),
        ).captioned(inOrder = true),
    ),
)
