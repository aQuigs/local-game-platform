package com.sqftware.gamenight.platform

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What becomes of the move that a player sets aside for their next turn. */
@OptIn(ExperimentalCoroutinesApi::class)
class PremovingTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val hand = PileId("hand", bea)
    private val trick = PileId("trick")
    private val seven = Move.Play(hand, listOf(0), trick)
    private val king = Move.Play(hand, listOf(1), trick)
    private val pass = Move.Say("Pass")
    private val go = Move.Say("Go")

    /** The seven, and then to go out with it. */
    private val run = Premove(listOf(seven, go))

    /** Bea's line to a table that only a test changes, which keeps what she [played] against which version. */
    private inner class Line : SeatLink {
        override val seat = bea
        override val snapshots = MutableStateFlow(showing(version = 1, premoves = listOf(seven, king)))
        val played = mutableListOf<Pair<Move, Int>>()

        override fun play(move: Move, seen: Int) {
            played += move to seen
        }
    }

    /** What Bea is shown while she holds [held], with Ann to play unless it is her [turn]. */
    private fun showing(version: Int, premoves: List<Move> = emptyList(), moves: List<Move> = emptyList(), held: String = "7H KS", raced: Boolean = false, turn: Boolean = moves.isNotEmpty(), runs: List<Premove> = emptyList()) = Snapshot(
        version,
        TableView(listOf(PileView(hand, "Hand", PileLayout.SPREAD, cards(held)))),
        moves,
        offeredSince = version,
        toAct = setOf(if (turn) bea else ann),
        outcome = null,
        promptedSince = if (raced) moves.map { version } else emptyList(),
        premoves = premoves.map { Premove(it) } + runs,
    )

    private val line = Line()

    /** Runs [test] with Bea's line as she [premoving] has it, once it shows her the table. */
    private fun premoving(test: suspend TestScope.(premoving: Premoving) -> Unit) = runTest {
        val premoving = Premoving(line, backgroundScope)

        runCurrent()
        test(premoving)
    }

    /** Shows Bea [snapshot], and lets a moment pass that is as long as she is given to see her turn come. */
    private fun TestScope.show(snapshot: Snapshot, wait: Long = 500) {
        line.snapshots.value = snapshot
        advanceTimeBy(wait)
        runCurrent()
    }

    private fun Premoving.premove(move: Move) = premove(Premove(move))

    /** What starts the premove she has set aside. */
    private suspend fun Premoving.queued() = snapshots.first().queued?.first

    @Test
    fun aMoveSetAsideIsMadeOnceItsSeatHasSeenItsTurnComeForAMoment() = premoving { premoving ->
        premoving.premove(seven)
        assertEquals(seven, premoving.queued())

        show(showing(version = 2, moves = listOf(seven, king)), wait = 499)
        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
        assertEquals("for its player to take back yet", seven, premoving.queued())

        advanceTimeBy(2)
        assertEquals(listOf(seven to 2), line.played)
        assertNull(premoving.queued())

        show(showing(version = 3, moves = listOf(seven)))
        assertEquals("only the once", listOf(seven to 2), line.played)
    }

    @Test
    fun onlyAMoveThatIsListedIsKeptAndItIsTakenBackByAskingAgainOrForNone() = premoving { premoving ->
        premoving.premove(pass)
        premoving.premove(run)
        assertNull(premoving.queued())

        premoving.premove(seven)
        premoving.premove(king)
        assertEquals("the last one asked for", king, premoving.queued())

        premoving.premove(king)
        assertNull(premoving.queued())

        premoving.premove(king)
        premoving.premove(null)
        assertNull(premoving.queued())

        show(showing(version = 2, moves = listOf(seven, king)))
        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
    }

    @Test
    fun anotherMoveMadeOnTheTurnItWasForTakesBackTheOneSetAside() = premoving { premoving ->
        premoving.premove(seven)
        show(showing(version = 2, moves = listOf(seven, king)), wait = 450)

        premoving.play(king, seen = 2)
        advanceTimeBy(500)

        assertEquals(listOf(king to 2), line.played)
        assertNull(premoving.queued())
    }

    @Test
    fun aMoveMadeWhileItsPlayerStillWaitsLeavesWhatIsSetAside() = premoving { premoving ->
        show(showing(version = 2, premoves = listOf(seven), moves = listOf(pass), turn = false))
        premoving.premove(seven)

        premoving.play(pass, seen = 2)
        assertEquals(seven, premoving.queued())

        show(showing(version = 3, moves = listOf(seven, king)))
        assertEquals(listOf(pass to 2, seven to 3), line.played)
    }

    @Test
    fun itIsNotMadeOnceItIsTakenBackEvenAsItsTurnHasCome() = premoving { premoving ->
        premoving.premove(seven)
        show(showing(version = 2, moves = listOf(seven, king)), wait = 450)

        premoving.premove(null)
        advanceTimeBy(500)

        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
    }

    @Test
    fun itIsDroppedOnceThePieceItNamesIsAnother() = premoving { premoving ->
        premoving.premove(king)

        show(showing(version = 2, premoves = listOf(seven, king), held = "7H 9D KS"))
        assertNull(premoving.queued())

        show(showing(version = 3, moves = listOf(seven, king), held = "7H 9D KS"))
        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
    }

    @Test
    fun itIsKeptWhileItIsListedAndDroppedOnceItIsNot() = premoving { premoving ->
        premoving.premove(seven)

        show(showing(version = 2, premoves = listOf(seven), moves = listOf(pass), turn = false))
        assertEquals("beside a move that waits for no turn", seven, premoving.queued())

        show(showing(version = 3, turn = true))
        assertEquals("on a turn that has yet to offer anything", seven, premoving.queued())

        show(showing(version = 4, premoves = listOf(king)))
        assertNull(premoving.queued())
    }

    @Test
    fun itIsDroppedWhereItsTurnOffersNothingThatCoversIt() = premoving { premoving ->
        premoving.premove(seven)

        show(showing(version = 2, moves = listOf(king)))

        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
        assertNull(premoving.queued())
    }

    @Test
    fun itIsNeverMadeIntoARace() = premoving { premoving ->
        premoving.premove(seven)

        show(showing(version = 2, moves = listOf(seven), raced = true))

        assertEquals(emptyList<Pair<Move, Int>>(), line.played)
        assertNull(premoving.queued())
    }

    @Test
    fun aNewerSnapshotHasItAnswerThatOneAfterAsLong() = premoving { premoving ->
        premoving.premove(seven)

        show(showing(version = 2, moves = listOf(seven, king)), wait = 400)
        show(showing(version = 3, moves = listOf(seven)), wait = 400)
        assertEquals(emptyList<Pair<Move, Int>>(), line.played)

        advanceTimeBy(101)
        assertEquals(listOf(seven to 3), line.played)
    }

    @Test
    fun theMovesOfARunAreMadeOneAfterAnotherEachOnceItIsOfferedAndSeenForAMoment() = premoving { premoving ->
        show(showing(version = 2, runs = listOf(run)))
        premoving.premove(run)

        show(showing(version = 3, moves = listOf(seven, king)))
        assertEquals(listOf(seven to 3), line.played)
        assertEquals("until all of it is made", run, premoving.snapshots.first().queued)

        show(showing(version = 4, moves = listOf(king, go)), wait = 499)
        assertEquals(listOf(seven to 3), line.played)

        advanceTimeBy(2)
        assertEquals(listOf(seven to 3, go to 4), line.played)
        assertNull(premoving.queued())
    }

    @Test
    fun theRestOfARunWaitsWhileNothingComesOfItsLastMoveAndIsDroppedOnceWhatDoesOffersNoneOfIt() = premoving { premoving ->
        show(showing(version = 2, runs = listOf(run)))
        premoving.premove(run)
        show(showing(version = 3, moves = listOf(seven, king)))

        show(showing(version = 4, moves = listOf(seven, king)))
        assertEquals("while its seat can do only what it could", run, premoving.snapshots.first().queued)

        show(showing(version = 5, moves = listOf(king)))
        assertNull(premoving.queued())

        show(showing(version = 6, moves = listOf(go)))
        assertEquals(listOf(seven to 3), line.played)
    }

    @Test
    fun whatIsShownAheadOfTheHostNeitherMakesTheRestOfARunNorDropsIt() = premoving { premoving ->
        show(showing(version = 2, runs = listOf(run)))
        premoving.premove(run)
        val turn = showing(version = 3, moves = listOf(seven, go))
        show(turn)

        show(showing(version = 3, moves = listOf(go), held = "KS").copy(unsure = setOf(PiecePlace(trick, 0))))
        assertEquals("not against a guess, though it offers the next", listOf(seven to 3), line.played)
        assertEquals(run, premoving.snapshots.first().queued)

        show(turn)
        assertEquals("nor once that goes back unanswered, to what the seven was made of", listOf(seven to 3), line.played)

        show(showing(version = 4, moves = listOf(king, go), held = "KS"))
        assertEquals(listOf(seven to 3, go to 4), line.played)
    }

    @Test
    fun aMoveItsPlayerMakesWithARunUnderWayDropsTheRest() = premoving { premoving ->
        show(showing(version = 2, runs = listOf(run)))
        premoving.premove(run)
        show(showing(version = 3, moves = listOf(seven, king)))

        premoving.play(king, seen = 3)
        show(showing(version = 4, moves = listOf(go)))

        assertEquals(listOf(seven to 3, king to 3), line.played)
        assertNull(premoving.queued())
    }

    @Test
    fun aMoveMadeWithSomeOfWhatIsListedIsKeptToo() = premoving { premoving ->
        val any = Move.Roll(PileId("dice"), kept = listOf(0, 1))
        val all = Move.Roll(PileId("dice"))

        show(showing(version = 2, premoves = listOf(any)))
        premoving.premove(all)
        assertEquals(all, premoving.queued())

        show(showing(version = 3, moves = listOf(any)))
        assertEquals(listOf(all to 3), line.played)
    }
}
