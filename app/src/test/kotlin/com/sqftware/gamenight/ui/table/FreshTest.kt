package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.transport.lan.node
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FreshTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val ann = Seat(0)

    /** What Ann is shown, after a move of hers if it [isHers], or where it [isAgain] as a last move is played again once all has faded. */
    private class Shown(val view: TableView, val isHers: Boolean, val isAgain: Boolean = false)

    private fun shown(hand: List<Piece?>, isHers: Boolean = false, said: String? = null, laid: Int = 0, kind: PieceKind = PieceKind.CARD, isRefused: Boolean = false) =
        Shown(TableView(listOf(PileView(PileId("hand", ann), "Hand", PileLayout.SPREAD, hand, kind = kind, gaps = List(laid) { hand.size + it }.toSet())), said?.let { Notice(it) }, hidesMoves = isRefused), isHers)

    private fun shown(hand: String, isHers: Boolean = false, said: String? = null, laid: Int = 0, isRefused: Boolean = false) = shown(cards(hand), isHers, said, laid, isRefused = isRefused)

    private fun again(hand: String, laid: Int = 0) = Shown(shown(hand, laid = laid).view, isHers = false, isAgain = true)

    /** Which places of the hand are marked once all that is listed has been shown. */
    private fun assertMarked(vararg cases: Pair<String, List<Shown>>) {
        val inTheApp = cases.map { (_, steps) ->
            val fresh = steps.fold(Fresh()) { fresh, step -> if (step.isAgain) fresh.fading().again(step.view, ann) else (if (step.isHers) fresh.copy(hasMoved = true) else fresh).seeing(step.view, ann) }

            steps.last().view.marking(fresh.pieces, ann).piles.single().glow.keys.sorted().joinToString(" ")
        }
        val script = """
            import { again, fading, marking, seeing } from './fresh.mjs';
            const cases = ${Json.encodeToString(cases.map { (_, steps) -> steps.map { it.view } })};
            const areHers = ${cases.map { (_, steps) -> steps.map { it.isHers } }};
            const areAgain = ${cases.map { (_, steps) -> steps.map { it.isAgain } }};
            cases.forEach((views, each) => {
                const fresh = views.reduce((before, now, at) => areAgain[each][at] ? again(fading(before), now, 0) : seeing(areHers[each][at] ? { ...before, hasMoved: true } : before, now, 0), {});
                console.log(Object.keys(marking(views.at(-1), fresh, 0).piles[0].glow ?? {}).join(' '));
            });
        """
        val onThePage = folder.node(mapOf("fresh.mjs" to "/browser/fresh.js", "offer.js" to "/browser/offer.js", "told.js" to "/browser/told.js"), "--input-type=module", "--eval", script).inputStream.reader().readLines()

        assertEquals(cases.map { it.first }, inTheApp)
        assertEquals(cases.map { it.first }, onThePage)
    }

    @Test
    fun whatIsGivenIsMarkedWhereverItLiesUntilItsSeatMoves() {
        val given = listOf(shown("2C 4C 6C"), shown("2C 4C 6C 3C"), shown("5C 2C 3C 4C 6C"))

        assertMarked("0 2" to given, "" to given + shown("5C 2C 3C 4C", isHers = true))
    }

    @Test
    fun whatTheGameItselfMarksInAHandStaysMarked() {
        val lit = shown("2C 4C 6C").view.run { Shown(copy(piles = piles.map { it.copy(glow = mapOf(1 to Glow.MOVED)) }), isHers = false) }

        assertMarked("1" to listOf(shown("2C 4C 6C"), lit))
    }

    @Test
    fun whatAMoveDrawsIsMarkedInsteadOfWhatCameBefore() =
        assertMarked("4" to listOf(shown("2C 3C 4C"), shown("2C 3C 4C 5C"), shown("2C 3C 4C 5C 6C", isHers = true), shown("2C 3C 4C 5C 6C", said = "Bea's turn")))

    @Test
    fun aTryThatIsRefusedIsNoMoveButOneThatOnlySaysSomethingIs() {
        fun tried(isRefused: Boolean) = listOf(shown("2C 3C 4C"), shown("2C 3C 4C 5C", isRefused = isRefused), shown("2C 3C 4C 5C", isHers = true, said = "Said", isRefused = isRefused), shown("2C 3C 4C 5C", laid = 1))

        assertMarked("3" to tried(isRefused = true), "" to tried(isRefused = false))
    }

    @Test
    fun whatASeatIsDealtOnABoardIsNotMarked() {
        val dealt = listOf("2C", "2C 3C").map { shown(it).run { Shown(view.copy(piles = view.piles.map { pile -> pile.copy(place = PilePlace.Cell(0, 0)) }), isHers) } }

        assertMarked("" to dealt)
    }

    @Test
    fun aNewDealIsNotMarked() = assertMarked(
        "" to listOf(shown("2C 3C 4C")),
        "" to listOf(shown("2C 3C 4C"), shown("5C 6C 7C")),
        "" to listOf(shown("2C"), shown("2C 3C 4C 5C 6C 7C 8C")),
    )

    @Test
    fun onlyTheNewOneOfSeveralAlikeIsMarked() = assertMarked("3" to listOf(shown("2C 2C 3C"), shown("2C 3C 2C 2C")))

    @Test
    fun whatIsTakenBackIsNotNewButWhatReplacesItIs() {
        val laying = listOf(shown("2C 3C 4C"), shown("2C 3C", isHers = true, laid = 1))

        assertMarked("" to laying + shown("2C 3C 4C", isHers = true), "2" to laying + shown("2C 3C 5C", isHers = true))
    }

    @Test
    fun whatIsDrawnIsMarkedThoughItIsLikeWhatWasLaid() = assertMarked(
        "3 4" to listOf(shown("2C 3C 4C 6C 7C"), shown("2C 3C 4C", isHers = true, laid = 2), shown("2C 3C 4C 6C 9C", isHers = true)),
    )

    @Test
    fun onlyWhatALastMoveBringsIsMarkedAgainAsItIsPlayedAgain() {
        val drawn = listOf(shown("2C 3C 4C"), shown("2C 3C 4C 5C"), shown("2C 3C 4C 5C 6C"))
        val laying = listOf(shown("2C 3C 4C"), shown("2C 3C 4C 5C"), shown("2C 3C 4C", isHers = true, laid = 1))
        val alike = listOf(shown("2C 3C 4C"), shown("2C 3C 4C 2C"))

        assertMarked(
            "" to drawn + again("2C 3C 4C 5C"),
            "4" to drawn + again("2C 3C 4C 5C") + drawn.last(),
            "4" to drawn + again("2C 3C 4C 5C") + again("2C 3C 4C 5C") + drawn.last(),
            "4 5" to drawn + again("2C 3C 4C 5C") + shown("2C 3C 4C 5C 6C 7C"),
            "3" to alike + again("2C 3C 4C") + alike.last(),
            "" to laying + again("2C 3C 4C 5C") + shown("2C 3C 4C 5C", isHers = true),
            "" to laying + shown("2C 3C 4C 5C") + again("2C 3C 4C", laid = 1) + shown("2C 3C 4C 5C"),
        )
    }

    @Test
    fun aDeedIsNotNewOnceItIsMortgaged() =
        assertMarked("" to listOf(false, true).map { shown(listOf(Deed(Property.BALTIC), Deed(Property.BOARDWALK, isMortgaged = it), Deed(Property.READING))) })

    @Test
    fun aNewGameStartsWithNothingMarked() {
        val hands = FreshHands()
        fun marked(version: Int, hand: String) = hands.see(ann, Snapshot(version, shown(hand).view, moves = emptyList(), offeredSince = 0, toAct = emptySet(), outcome = null)).size

        assertEquals(listOf(0, 1, 0), listOf(marked(8, "2C 3C 4C 5C 6C"), marked(9, "2C 3C 4C 5C 6C 7C"), marked(0, "2C 3C 9C")))
    }

    @Test
    fun whatLiesFaceDownOrIsRolledIsNotMarked() = assertMarked(
        "" to listOf(3, 4).map { cards -> shown(List(cards) { null }) },
        "" to listOf(listOf(1, 2, 3), listOf(1, 2, 4)).map { dice -> shown(dice.map(::Die), kind = PieceKind.DIE) },
    )
}
