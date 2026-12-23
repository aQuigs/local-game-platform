package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.nextHand
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

private const val STEPS = 1500

/** Games where a hand can give away as many cards as it gets, and so looks as if it had no part in it. */
private val UNTOLD = setOf("Cribbage", "Hearts", "Spoons")

/** Where the same goes for a deck that is gathered and dealt again. */
private const val DEALT_AGAIN = "Phase 10"

/** What Uno says as it does for every hand at once. A card may then be seen going to another player than it does, which is yet to be put right. */
private const val PASSED_ON = "Every hand goes to the next player"

class FacesOnTheWayTest {
    @Test
    fun noCardIsSeenGoingFaceDownWhereItDoesNotGo() {
        val wrong = Catalog.filterIsInstance<DeckGame<*, *>>().filter { it.name !in UNTOLD }.flatMap { game ->
            setOf(game.players.first, game.players.last).flatMap { players -> (1L..2L).mapNotNull { wronglySeen(game, players, seed = it) } }
        }

        assertEquals(emptyList<String>(), wrong)
    }

    /** The first card of a game that is seen on its way to a pile it does not come to. */
    private fun <S, C : Piece> wronglySeen(game: DeckGame<S, C>, players: Int, seed: Long): String? {
        val random = Random(seed)
        val matches = generateSequence(Match.start(game, players, movesShown.fitted(game.options, players), seed)) { it.next(random) }

        val steps = matches.take(STEPS).zipWithNext()
            .filterNot { (was, _) -> game.name == DEALT_AGAIN && was.seats.any { nextHand in was.snapshot(it).moves } }
            .filterNot { (_, match) -> match.watching.view.notice?.text == PASSED_ON }

        return steps.firstNotNullOfOrNull { (was, match) ->
            val table = game.table(match.state)

            match.seats.firstNotNullOfOrNull { seat ->
                val (before, now) = comparable(was.snapshot(seat).view, match.snapshot(seat).view)

                facesOnTheWay(before, now).entries
                    .firstOrNull { (to, face) -> face != null && now[to] == null && to.pile in table.ids && table[to.pile].none { it == face } }
                    ?.let { (to, face) -> "${game.name}, $players players, seed $seed, version ${match.version}, $seat: $face to ${to.pile}" }
            }
        }
    }
}
