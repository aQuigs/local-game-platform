package com.sqftware.gamenight.games.blokus

import com.sqftware.gamenight.games.blokus.Blokus.board
import com.sqftware.gamenight.games.blokus.Blokus.scores
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Polyomino.F
import com.sqftware.gamenight.table.Polyomino.I1
import com.sqftware.gamenight.table.Polyomino.I2
import com.sqftware.gamenight.table.Polyomino.I3
import com.sqftware.gamenight.table.Polyomino.I4
import com.sqftware.gamenight.table.Polyomino.I5
import com.sqftware.gamenight.table.Polyomino.L5
import com.sqftware.gamenight.table.Polyomino.T5
import com.sqftware.gamenight.table.Polyomino.V3
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.placed
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.showMoves
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLUE = 0
private const val YELLOW = 1
private const val RED = 2
private const val GREEN = 3

class BlokusTest : GameContract<BlokusState>(Blokus) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    private val advanced = Rules.DEFAULT.with(Blokus.advanced, true)
    private val teams = Rules.DEFAULT.with(Blokus.teamsOption, true)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** Ann has blue. */
    private fun game(vararg laid: Laid, turn: Int? = BLUE, players: Int = 4, rules: Rules = Rules.DEFAULT, out: Set<Int> = emptySet()) = BlokusState(rules, players, ann, laid.toList(), turn, out)

    /** Why [piece] can't go there, or null where it can. */
    private fun BlokusState.refused(piece: Laid): String? {
        val seat = seatOf(piece.set)
        val made = Move.Lay(board, piece.set, laid = piece)

        return if (Blokus.legalMoves(this, seat).any { it.covers(made) }) null else Blokus.tries(this, seat).single { it.move.covers(made) }.refusal(made)
    }

    private fun BlokusState.lays(piece: Laid) = Blokus.play(this, seatOf(piece.set), Move.Lay(board, piece.set, laid = piece))

    private fun BlokusState.passes() = Blokus.play(this, seatOf(checkNotNull(turn)), Blokus.pass)

    /** Goes on with any piece that fits. */
    private fun BlokusState.goesOn() = lays(shapes.first().placed(checkNotNull(turn), room).first())

    private fun view(state: BlokusState, seat: Seat = ann) = Blokus.view(state, seat)

    @Test
    fun theFirstPieceOfAColorCoversAnyFreeCorner() {
        val start = game()

        assertEquals(listOf(null, null, null, null), listOf(Laid(BLUE, I5), Laid(BLUE, I5, x = 15), Laid(BLUE, I5, 1, 0, 15), Laid(BLUE, I5, 1, 19, 15)).map { start.refused(it) })
        assertEquals("The first blue piece goes in a corner", start.refused(Laid(BLUE, I5, x = 1)))
        assertEquals("That's off the board", start.refused(Laid(BLUE, I5, x = 16)))

        val next = start.lays(Laid(BLUE, I5))
        assertEquals("Another piece is there", next.refused(Laid(YELLOW, I5)))
        assertEquals("The first yellow piece goes in a corner", next.refused(Laid(YELLOW, I2, x = 5)))
        assertNull(next.refused(Laid(YELLOW, I2, x = 18)))
    }

    @Test
    fun piecesOfAColorMeetOnlyCornerToCorner() {
        // It covers a1 to e1, as if from the top left
        val state = game(Laid(BLUE, I5))

        assertNull(state.refused(Laid(BLUE, I2, x = 5, y = 1)))
        assertEquals("beside its end", "Blue pieces can't touch along a side", state.refused(Laid(BLUE, I2, x = 5, y = 0)))
        assertEquals("under it", "Blue pieces can't touch along a side", state.refused(Laid(BLUE, I2, x = 2, y = 1)))
        assertEquals("under it, though it touches a corner too", "Blue pieces can't touch along a side", state.refused(Laid(BLUE, I2, x = 4, y = 1)))
        assertEquals("a square away", "Blue pieces have to touch at a corner", state.refused(Laid(BLUE, I2, x = 6, y = 1)))
        assertEquals("in another corner", "Blue pieces have to touch at a corner", state.refused(Laid(BLUE, I2, x = 18, y = 19)))
    }

    @Test
    fun piecesOfOtherColorsMayTouchAnyWayButNotOverlap() {
        val state = game(Laid(BLUE, I5), Laid(YELLOW, I3, 1, 6, 0))

        assertNull("between the two", state.refused(Laid(BLUE, I1, x = 5, y = 1)))
        assertEquals("Another piece is there", state.refused(Laid(BLUE, I2, x = 5, y = 1)))
        assertNull("down along the yellow one", state.refused(Laid(BLUE, I4, 1, 5, 1)))
    }

    @Test
    fun theRoomForAColorIsCornerToCornerWithItsOwnAndAnywhereWithOthers() {
        assertEquals("the first in a corner", listOf("*..*", "....", "....", "*..*"), emptyList<Laid>().room(BLUE, 4))
        assertEquals("of those left", listOf("##.*", "....", "....", "*..*"), listOf(Laid(YELLOW, I2)).room(BLUE, 4))
        assertEquals(listOf("####", "####", ".###", ".*#*"), listOf(Laid(BLUE, I2), Laid(BLUE, V3, 1, 2, 1), Laid(YELLOW, I1, 0, 3, 0)).room(BLUE, 4))
    }

    @Test
    fun aPieceIsLaidOnce() {
        val state = game(Laid(BLUE, I5))

        assertEquals(false, I5 in (Blokus.legalMoves(state, ann).first() as Move.Lay).shapes)
        assertEquals(false, I5 in (Blokus.tries(state, ann).single().move as Move.Lay).shapes)
        assertEquals(20, (view(state).piles.single().pieces.single() as Tiling).sets[BLUE].left.size)
    }

    @Test
    fun colorsPlayInOrderWhoeverHasThem() {
        fun turns(players: Int, first: Seat = ann, count: Int = 12) = generateSequence(game(players = players).copy(first = first)) { it.goesOn() }.take(count).joinToString("") { "${it.seatOf(checkNotNull(it.turn)).index}" }

        assertEquals("012301230123", turns(4))
        assertEquals("from whoever has blue", "230123012301", turns(4, first = cy))
        assertEquals("two have two colors each", "010101010101", turns(2))
        assertEquals("three take turns with green", "012001210122", turns(3))
    }

    @Test
    fun aColorWithNoRoomIsPassedOverForGoodAndTheTableHearsIt() {
        // Red covers the only square that yellow's could go on from
        val before = game(Laid(BLUE, I1), Laid(YELLOW, I1, x = 19), Laid(RED, I1, x = 19, y = 19), Laid(GREEN, I1, y = 19), Laid(RED, I2, x = 17, y = 1))
        val after = before.lays(Laid(BLUE, I2, x = 1, y = 1))

        assertEquals(RED to setOf(YELLOW), after.turn to after.out)
        assertEquals(Notice("can't go with yellow", bea, Sound.KNOCK), view(after).notice)

        val round = after.goesOn().goesOn().goesOn()
        assertEquals("it is not said again", RED to null, round.turn to round.said)
    }

    @Test
    fun colorsPassedOverTogetherAreAllNamed() {
        val before = game(Laid(BLUE, I1), Laid(YELLOW, I1, x = 19), Laid(RED, I1, x = 19, y = 19), Laid(GREEN, I1, y = 19), Laid(GREEN, I2, x = 17, y = 1), Laid(GREEN, I3, x = 16, y = 18))

        assertEquals("can't go with yellow, nor {2} with red", before.lays(Laid(BLUE, I2, x = 1, y = 1)).said?.text)
    }

    @Test
    fun aPlayerWhoFindsNoPlacePassesThatTurnAlone() {
        val passed = game().goesOn().passes()

        assertEquals(Triple(RED, emptySet<Int>(), Notice("passes", bea)), Triple(passed.turn, passed.out, view(passed).notice))
        assertEquals("it is asked again", YELLOW to null, passed.goesOn().goesOn().goesOn().run { turn to said })
        assertEquals("where moves are shown, a place is in sight", 1, Blokus.legalMoves(game(rules = Rules.DEFAULT.with(showMoves, true)), ann).size)

        val green = game(players = 3).goesOn().goesOn().goesOn()
        assertEquals("the shared color goes on to the next all the same", listOf(ann, bea), listOf(green, green.passes().goesOn().goesOn().goesOn()).map { it.seatOf(GREEN) })
    }

    @Test
    fun theGameIsOverOnceEveryColorThatStillCanHasPassedInARow() {
        val three = game().passes().passes().passes()

        assertEquals(GREEN, three.turn)
        assertEquals("a piece laid starts the count again", BLUE, three.goesOn().turn)
        assertNull(three.passes().turn)
        assertEquals("a color that is out is not waited for", null, game(out = setOf(YELLOW, GREEN)).passes().passes().turn)

        // Yellow finds out only as it is asked after blue's pass
        val stuck = game(Laid(BLUE, I1), Laid(YELLOW, I1, x = 19), Laid(RED, I1, x = 19, y = 19), Laid(GREEN, I1, y = 19), Laid(RED, I2, x = 17, y = 1)).passes()
        assertEquals(Notice("passes, and {1} can't go with yellow", ann, Sound.KNOCK), stuck.said)
        assertNull(stuck.passes().passes().turn)
    }

    /** Every piece of [set] but those [left], wherever they lie, with [last] on top. */
    private fun allBut(set: Int, vararg left: Polyomino, last: Polyomino = I2) = (Polyomino.entries - left.toSet() - last + last).map { Laid(set, it) }

    private val booklet = allBut(BLUE, last = I1) + allBut(YELLOW, I5, I3) + allBut(RED, I5, L5, F, T5, I4) + allBut(GREEN, I5, L5, F, T5)

    @Test
    fun theGameIsOverOnceNoColorCanGoAndTheFewestSquaresLeftWin() {
        val last = game(*allBut(BLUE, I1, last = I2).toTypedArray(), out = setOf(YELLOW, RED, GREEN))
        assertNull(Blokus.outcome(last))

        val over = last.goesOn()
        assertEquals(null to setOf(BLUE, YELLOW, RED, GREEN), over.turn to over.out)
        assertEquals(listOf(ann), Blokus.outcome(over)?.places?.first()?.toList())

        val state = game(*booklet.toTypedArray(), turn = null)
        assertEquals(listOf(0, 8, 24, 20), state.scores.values.toList())
        assertEquals(listOf(ann, bea, Seat(3), cy), Blokus.outcome(state)?.places?.flatten())
        assertEquals(Notice("wins the game", ann) to Fact("Yellow", "8 left", setOf(bea)), view(state).run { notice to facts[1] })
    }

    @Test
    fun advancedScoringTakesAPointForEachSquareLeftAndGives15ForNoneAnd5MoreForTheSingleSquareLast() {
        val state = game(*booklet.toTypedArray(), turn = null, rules = advanced)

        assertEquals("the booklet's own example", listOf(20, -8, -24, -20), state.scores.values.toList())
        assertEquals(15, game(*allBut(BLUE, last = V3).toTypedArray(), turn = null, rules = advanced).scores.values.first())
        assertEquals(listOf("Blue 20 points", "Yellow -8 points", "Red -24 points", "Green -20 points"), view(state).facts.map { it.words })
        assertEquals("Blue -1 point", view(game(*allBut(BLUE, I1).toTypedArray(), turn = null, rules = advanced)).facts.first().words)
        assertEquals("only at the end", "Blue 0 left", view(state.copy(turn = RED)).facts.first().words)
    }

    @Test
    fun twoPlayersCountBothTheirColorsAndPartnersCountTogether() {
        for (state in listOf(game(*booklet.toTypedArray(), turn = null, players = 2), game(*booklet.toTypedArray(), turn = null, rules = teams))) {
            assertEquals(listOf(24, 28), state.scores.values.toList())
            assertEquals("Blue and red 24 left", view(state).facts.first().words)
        }
        assertEquals(listOf(setOf(ann, cy), setOf(bea, Seat(3))), Blokus.outcome(game(*booklet.toTypedArray(), turn = null, rules = teams))?.places)
        assertEquals("each has a color until then", listOf("Blue 0 left", "Yellow 8 left", "Red 24 left", "Green 20 left"), view(game(*booklet.toTypedArray(), rules = teams)).facts.map { it.words })
    }

    @Test
    fun theFourthColorOfThreePlayersCountsForNobody() {
        val state = game(*booklet.toTypedArray(), turn = null, players = 3)

        assertEquals(mapOf(setOf(ann) to 0, setOf(bea) to 8, setOf(cy) to 24), state.scores)
    }

    @Test
    fun nothingTellsAPlayerWhereThereIsRoom() {
        assertEquals("Lay a blue piece", view(game()).ask)
        assertEquals(Move.Lay(board, BLUE, Polyomino.entries), Blokus.tries(game(), ann).single().move)
    }

    @Test
    fun howToPlayShowsWhatItsCaptionsSay() {
        val shown = Blokus.howToPlay(Rules.DEFAULT).flatMap { it.shows?.scenes.orEmpty() }.associate { it.caption to it.table.piles.single().pieces.single() as Tiling }
        val (blue, yellow) = shown.getValue("Side by side").laid.partition { it.set == BLUE }.toList().map { of -> of.flatMap { it.squares } }

        assertTrue(blue.any { square -> square.beside.any(yellow::contains) })
        assertTrue(shown.getValue("Blue is stuck").run { I1.placed(BLUE, laid.room(BLUE, size)).none() })
    }

    @Test
    fun whatEachLaidIsCounted() {
        val last = game(*(allBut(BLUE, I1) + allBut(YELLOW, I5, I3)).toTypedArray(), players = 2, out = setOf(YELLOW, RED, GREEN))
        val results = Blokus.results(last, players = 2, ann to Move.Lay(board, BLUE, laid = I1.placed(BLUE, last.room).first()))

        assertEquals(listOf(21, 19), results.line("Pieces laid"))
        assertEquals(listOf(89, 81), results.line("Squares covered"))
    }
}
