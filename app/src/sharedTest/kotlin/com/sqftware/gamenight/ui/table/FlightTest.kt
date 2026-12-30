package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.change
import com.sqftware.gamenight.games.monopoly.Monopoly
import com.sqftware.gamenight.games.roulette.Roulette
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.ExampleStep
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.atOnce
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.faces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards on their way from where they lay, with the clock stopped while they are. */
@RunWith(AndroidJUnit4::class)
class FlightTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private var view by mutableStateOf(table.view(hand = "3C 7H KS"))
    private var moves by mutableStateOf(emptyList<Move>())
    private val made = mutableListOf<Move>()

    /** The 7, once it has been played. */
    private val landing = PiecePlace(table.pile, 3)
    private val flying = hasTestTag(flightTag(landing))

    private fun show(animated: Boolean = true, direction: LayoutDirection = LayoutDirection.Ltr) {
        compose.show {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                GameTable(TableUi(view, table.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == table.me) }, mapOf(table.me to moves)), onMove = { _, move -> made += move }, animated = animated)
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun playTheSeven() {
        compose.runOnUiThread {
            view = table.view(hand = "3C KS", pile = "9C 5H 6C 7H")
            moves = listOf(table.take)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
    }

    private fun PixelMap.within(box: Rect) = (box.left.toInt() until box.right.toInt()).flatMap { x -> (box.top.toInt() until box.bottom.toInt()).map { y -> this[x, y] } }

    /** A piece twice as high as it is wide, on the left where it goes [from], where it may have been [lying], or else on the right. */
    private fun tall(from: Boolean, lying: Boolean = false): TableView {
        fun place(id: String, cell: PilePlace.Cell, isThere: Boolean) = PileView(PileId(id), id, PileLayout.STACK, listOfNotNull(Token(2, "Red peg").takeIf { isThere }), cell, kind = PieceKind.MODEL)

        return TableView(listOf(place("from", if (lying) bare(10, 70, 20, 10) else bare(10, 70, 10, 20), from), place("to", bare(80, 70, 10, 20), !from)), board = PrintedBoard.PERFECTION)
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y

    @Test
    fun aPlayedCardIsBetweenItsTwoPlacesUntilItLands() {
        show()
        val from = top(pieceTag(table.hand(), 1))

        playTheSeven()
        val midway = top(flightTag(landing))
        val to = top(pieceTag(landing.pile, landing.position))
        assertTrue("from $from to $to by $midway", midway < from - 1 && midway > to + 1)

        compose.mainClock.advanceTimeBy(400)
        assertFalse(compose.shows(flying))
    }

    @Test
    fun aCardFliesOnAsAMarkFades() {
        fun marked(hand: TableView) = hand.copy(piles = hand.piles.map { if (it.id == table.hand()) it.copy(glow = mapOf(0 to Glow.MOVED)) else it })
        view = marked(view)
        show()
        compose.runOnUiThread { view = marked(table.view(hand = "3C KS", pile = "9C 5H 6C 7H")) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(50)

        compose.runOnUiThread { view = table.view(hand = "3C KS", pile = "9C 5H 6C 7H") }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(50)
        assertTrue(compose.shows(flying))
    }

    @Test
    fun aCardPlayedHereFliesOnAsTheHostSaysAndMarksMoreOfIt() {
        show()
        val atOnce = checkNotNull(view.atOnce(table.play(1))).view
        compose.change { view = atOnce }
        compose.mainClock.advanceTimeBy(30)

        val marked = atOnce.piles.map { if (it.id == table.pile) it.copy(tally = "15 for 2", faded = setOf(0), paid = 5) else it }
        compose.change { view = atOnce.copy(marked, Notice("played the 7")) }
        compose.mainClock.advanceTimeBy(30)
        assertTrue(compose.shows(flying))
    }

    @Test
    fun whatIsSaidOverABoardIsSeenOnceAPieceFillingItsSpaceHasChangedThere() {
        fun board(peg: Token, said: String? = null) = TableView(listOf(PileView(PileId("C-3"), "C-3", PileLayout.STACK, listOf(peg), bare(10, 10, 10, 10), kind = PieceKind.MODEL)), said?.let(::Notice), board = PrintedBoard.BATTLESHIP)
        val hit = Token(2, "Red peg")
        view = board(Token(1, "White peg"))
        show()
        val unsaid = compose.pixels()
        compose.change { view = board(hit, "A hit") }
        compose.mainClock.advanceTimeBy(1_000)

        compose.change { view = board(hit, "Bea fires at C-3") }
        compose.mainClock.advanceTimeBy(100)
        val said = compose.onNodeWithText("Bea fires at C-3").fetchSemanticsNode().boundsInRoot
        assertNotEquals(unsaid.within(said), compose.pixels().within(said))
    }

    @Test
    fun aPieceIsSeenOverWhatItTakes() {
        val (red, black) = Checker(PieceColor.RED) to Checker(PieceColor.BLACK)
        fun board(from: Checker?, to: Checker, taken: List<Checker>) = TableView(
            listOf(from, to).mapIndexed { at, checker -> PileView(PileId("square $at"), "", PileLayout.STACK, listOfNotNull(checker), PilePlace.Cell(at, 0), kind = PieceKind.CHECKER) } +
                PileView(PileId("taken", table.me), "Taken", PileLayout.ROW, taken, kind = PieceKind.CHECKER),
        )
        fun PixelMap.there() = compose.onNodeWithTag(pileTag(PileId("square 1"))).fetchSemanticsNode().boundsInRoot.center.let { this[it.x.toInt(), it.y.toInt()] }

        view = board(red, black, emptyList())
        show()
        compose.change { view = board(null, red, listOf(black)) }
        compose.mainClock.advanceTimeBy(190)
        assertTrue("red as the black one is about to leave", compose.pixels().there().red > 0.5f)
    }

    @Test
    fun aCardDrawnToALongHandLandsAsLargeAsTheHandNowIs() {
        fun width(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width
        val drawn = PiecePlace(table.hand(), 10)
        view = table.view(HandTable.many(10))
        show()
        val before = width(pieceTag(drawn.pile, 0))

        compose.runOnUiThread { view = table.view(HandTable.many(11), deck = 19) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(190)
        val hand = width(pieceTag(drawn.pile, 0))

        assertTrue("the hand went from $before to $hand", hand < before)
        assertEquals(hand, width(flightTag(drawn)), hand / 20)
    }

    @Test
    fun whatIsThrownOutOverABoardFliesUpLargeAndLandsTurned() {
        fun token(id: String, piece: Token?, column: Int, turn: Int = 0) = PileView(PileId(id), "", PileLayout.STACK, listOfNotNull(piece), bare(column, 40, 12, 12).copy(turn = turn), kind = PieceKind.TOKEN)
        fun board(vararg piles: PileView) = TableView(piles.toList(), board = PrintedBoard.PERFECTION)
        fun width(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().size.width
        val star = Token(41, "Star")
        val thrown = PiecePlace(PileId("landed"), 0)
        view = board(token("hole", star, column = 40))
        show()
        val lying = width(pieceTag(PileId("hole"), 0))

        compose.runOnUiThread { view = board(token("hole", null, column = 40), token("landed", star, column = 70, turn = 90)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(550)
        val high = compose.onNodeWithTag(flightTag(thrown), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width

        assertTrue("$lying grew to $high", high > lying * 2)
        compose.mainClock.advanceTimeBy(700)
        assertFalse(compose.shows(hasTestTag(flightTag(thrown))))
    }

    @Test
    fun aPieceIsSeenOnItsWayAsItIsWhileHeld() {
        val (star, lying) = Token(16, "Star") to Token(41, "Star")
        fun board(vararg pieces: Token?) = TableView(
            pieces.mapIndexed { at, piece -> PileView(PileId("spot $at"), "", PileLayout.STACK, listOfNotNull(piece), bare(10 + at * 60, 40, 12, 12), kind = PieceKind.TOKEN) },
            board = PrintedBoard.PERFECTION,
        )

        fun midway(landing: Token): List<Any> {
            compose.change { view = board(star, null) }
            compose.mainClock.advanceTimeBy(1_000)
            compose.change { view = board(null, landing) }
            compose.mainClock.advanceTimeBy(100)
            val way = compose.onNodeWithTag(flightTag(PiecePlace(PileId("spot 1"), 0)), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            return compose.pixels().within(way)
        }

        view = board(star, null)
        show()
        val held = midway(star)
        assertNotEquals(held, midway(lying))
        assertEquals(held, midway(lying.copy(held = star.picture)))
    }

    @Test
    fun aPieceThatFillsItsPlaceFliesInItsOwnShapeAndIsNotSeenThereUntilItLands() {
        val landing = PiecePlace(PileId("to"), 0)
        fun box(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        view = tall(from = true)
        show()
        val place = box(pileTag(landing.pile))
        val bare = compose.pixels()

        compose.runOnUiThread { view = tall(from = false) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(50)
        val flying = box(flightTag(landing))
        assertEquals("$flying", place.height / place.width, flying.height / flying.width, 0.1f)
        assertEquals(bare.within(place), compose.pixels().within(place))

        compose.mainClock.advanceTimeBy(400)
        assertNotEquals(bare.within(place), compose.pixels().within(place))
    }

    @Test
    fun aPieceThatLayOnItsSideFliesInTheShapeItWillStandIn() {
        fun box(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        view = tall(from = true, lying = true)
        show()

        compose.runOnUiThread { view = tall(from = false, lying = true) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(50)
        val (place, flying) = box(pileTag(PileId("to"))) to box(flightTag(PiecePlace(PileId("to"), 0)))
        assertEquals("$flying", place.height / place.width, flying.height / flying.width, 0.1f)
    }

    @Test
    fun onASmallTableAPieceFliesStraightFromPlaceToPlace() {
        fun rows(one: PixelMap, other: PixelMap) = (0 until one.height).filter { y -> (0 until one.width).any { x -> one[x, y] != other[x, y] } }
        compose.mainClock.autoAdvance = false
        compose.show { GlimpseTable(Example(tall(from = true), listOf("Ann", "Bea"), listOf(ExampleStep(tall(from = false), after = 500)))) }
        compose.mainClock.advanceTimeBy(300)
        val before = compose.pixels()

        compose.mainClock.advanceTimeBy(300)
        val midway = compose.pixels()
        compose.mainClock.advanceTimeBy(400)
        val lying = rows(before, compose.pixels())
        val high = lying.last() - lying.first()

        // As raised by the hand that moves it
        assertTrue("$lying", rows(before, midway).all { it in lying.first() - high / 4..lying.last() + high / 4 })
    }

    @Test
    fun aCardLandsTurnedAsItsPileIs() {
        val beside = PileId("beside")
        fun TableView.with(card: String) = copy(piles = piles + PileView(beside, "", PileLayout.ROW, cards(card), PilePlace.Around(table.deck, Direction.RIGHT)))
        view = view.with("")
        show()

        compose.runOnUiThread { view = table.view(hand = "3C KS").with("7H") }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(190)
        val landing = PiecePlace(beside, 0)
        val (flying, lying) = listOf(flightTag(landing), pieceTag(beside, 0)).map { compose.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }

        assertTrue("$lying", lying.width > lying.height)
        assertEquals(lying.width, flying.width, lying.width / 10)
        assertEquals(lying.height, flying.height, lying.height / 10)
    }

    @Test
    fun aCardFliesBetweenTheSamePlacesWhereTextRunsFromTheRight() {
        show(direction = LayoutDirection.Rtl)
        fun x(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.x
        val from = x(pieceTag(table.hand(), 1))

        playTheSeven()
        val midway = x(flightTag(landing))
        val to = x(pieceTag(landing.pile, landing.position))

        assertTrue("from $from to $to by $midway", midway in minOf(from, to) - 1..maxOf(from, to) + 1)
    }

    @Test
    fun aMoveIsMadeWhileACardIsStillOnItsWay() {
        show()
        playTheSeven()
        assertTrue(compose.shows(flying))

        compose.onNodeWithTag(pileTag(table.pile)).performClick()
        compose.mainClock.advanceTimeByFrame()

        assertEquals(listOf<Move>(table.take), made)
    }

    @Test
    fun cashIsSeenToGoBetweenSeatsAndTheMiddleOfTheBoard() {
        val start = Monopoly.view(Monopoly.start(2, Rules.DEFAULT, seed = 1), table.me)
        val (me, other) = table.seats.map(::purse)

        /** How high the bill on its way [to] someone is, all along it, as they come to have this [cash]. */
        fun heights(to: PileId, vararg cash: Int): List<Float> {
            compose.runOnUiThread { view = start.copy(cash = cash.toList()) }
            compose.waitForIdle()

            return List(3) {
                compose.mainClock.advanceTimeBy(230)
                top(paymentTag(to))
            }.also { compose.mainClock.advanceTimeBy(1000) }
        }
        view = start
        show()

        val rent = heights(to = other, 1450, 1550)
        val wage = heights(to = me, 1500, 1550)

        assertTrue("from near to far: $rent", rent[0] > rent[1] && rent[1] > rent[2])
        assertTrue("from the board to near: $wage", wage[0] < wage[1] && wage[1] < wage[2] && wage[0] in rent[2]..rent[0])
        assertFalse(compose.shows(hasTestTag(paymentTag(me))))
    }

    @Test
    fun cashOnItsWayIsNotCutShortByTheNextMove() {
        val start = Monopoly.view(Monopoly.start(2, Rules.DEFAULT, seed = 1), table.me)
        val paid = start.copy(cash = listOf(1450, 1550))
        view = start
        show()

        for (next in listOf(paid, paid.copy(ask = "What now?"))) {
            compose.runOnUiThread { view = next }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(300)
            assertTrue(next.ask, compose.shows(hasTestTag(paymentTag(purse(table.seats[1])))))
        }
    }

    @Test
    fun aWinComesToItsBetFromOverTheTableAndGoesOnToItsPlayer() {
        val start = Roulette.start(1, Rules.DEFAULT, seed = 1)
        val bet = Roulette.view(start, table.me).piles.first { it.isToBetOn && it.label == "17" }.id

        fun paid(amount: Int, has: Int) = Roulette.view(start, table.me).run { copy(piles = piles.map { if (it.id == bet) it.copy(chips = listOf(5), paid = amount) else it }, bankrolls = listOf(has)) }

        fun topAfter(millis: Long): Float {
            compose.mainClock.advanceTimeBy(millis)

            return top(payoutTag(bet))
        }
        val sum = hasTestTag(payoutTag(purse(table.me)))
        view = paid(0, has = 200)
        show()
        compose.runOnUiThread { view = paid(175, has = 370) }
        compose.waitForIdle()

        val (coming, there, going) = listOf(topAfter(150), topAfter(700), topAfter(900))
        assertEquals("at its bet", top(pileTag(bet)), there, 2f)
        assertTrue("from over it: $coming, $there", coming < there)
        assertTrue("on down: $there, $going", going > there)
        assertTrue(compose.shows(sum))

        compose.mainClock.advanceTimeBy(1000)
        assertFalse(compose.shows(hasTestTag(payoutTag(bet))))

        compose.runOnUiThread { view = paid(175, has = 350) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(700)
        assertTrue("paid as much again", compose.shows(hasTestTag(payoutTag(bet))))
        assertTrue("with less won than lost", compose.shows(sum))
    }

    @Test
    fun aWinThatWasThereBeforeTheTableWasSeenIsNotPaidAgain() {
        val won = Roulette.view(Roulette.start(1, Rules.DEFAULT, seed = 1), table.me).run { copy(piles = piles.map { if (it.isToBetOn) it.copy(chips = listOf(5), paid = 5) else it }, bankrolls = listOf(205)) }
        view = won
        show()
        compose.runOnUiThread { view = won.copy(ask = "Place your bets") }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(700)

        assertFalse(compose.shows(hasTestTag(payoutTag(purse(table.me)))))
    }

    @Test
    fun nothingFliesOnADeviceWithItsAnimationsOff() {
        show(animated = false)
        playTheSeven()

        assertFalse(compose.shows(flying))
    }

    @Test
    fun aGoalThatIsWonTurnsOverToComeUpLitAndOneThatIsLostShakes() {
        fun goals(vararg glow: Pair<Int, Glow>) = TableView(listOf(PileView(PileId("goals"), "", PileLayout.ROW, listOf(Print.FLUSH, Print.STRAIGHT).faces, deck = Deck.GOALS, glow = mapOf(*glow))))
        var turning: Turning? = null
        fun light(glow: Glow) {
            compose.runOnUiThread { view = goals(0 to glow) }
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
        }

        view = goals()
        compose.mainClock.autoAdvance = false
        compose.show { CompositionLocalProvider(LocalFlight provides rememberFlight(view, animated = true)) { turning = rememberTurning(view.piles.single(), 0) } }
        compose.mainClock.advanceTimeBy(100)
        assertNull("not yet", turning)

        light(Glow.WON)
        assertEquals("not lit until its other side is up", null to false, turning?.run { glowOf(Glow.WON) to isDone })
        compose.mainClock.advanceTimeBy(600)
        assertEquals(Glow.WON to true, turning?.run { glowOf(Glow.WON) to isDone })

        light(Glow.THREATENED)
        assertEquals("at once", Glow.THREATENED to false, turning?.run { glowOf(Glow.THREATENED) to isDone })
    }
}
