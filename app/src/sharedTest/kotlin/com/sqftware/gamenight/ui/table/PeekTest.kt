package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Frame as Stand
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.ui.pieces.spoken
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A hand on a phone that others see too. */
@RunWith(AndroidJUnit4::class)
class PeekTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private val ann = WrittenLink(Seat(0), table.view("7H KS 3C"), listOf(table.play(0), table.play(1)))
    private val bea = WrittenLink(Seat(1), HandTable(players = 2, me = Seat(1)).view("QD 9H", up = "KD 3S 8H"), toAct = setOf(Seat(0)))
    private val hand = cards("7H KS 3C")
    private val laid = cards("4D JC 2S")

    private fun isSeen(card: Card) = compose.onAllNodes(hasContentDescription(card.spoken()), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private val button get() = compose.onNode(hasContentDescription("Show hand") or hasContentDescription("Hide hand"))

    private fun play(onlookers: List<WrittenLink> = listOf(bea)) {
        compose.show { TableScreen(table.players, listOf(ann), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}), onlookers = onlookers) }
        compose.settle()
    }

    private fun assertHidden() {
        compose.waitForIdle()
        assertTrue("the hand is seen", hand.none(::isSeen))
        assertTrue("what lies open to everyone is hidden", laid.all(::isSeen))
    }

    private fun assertShown() {
        compose.waitForIdle()
        assertTrue("the hand is hidden", hand.all(::isSeen))
    }

    @Test
    fun aHandShowsWhileTheButtonIsHeldAndCanBePlayedMeanwhile() {
        play()
        assertHidden()

        button.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_000)
        assertShown()

        for (touched in listOf(pieceTag(table.hand(), 1), buttonTag(table.play(1)))) {
            compose.onNode(hasTestTag(touched)).performTouchInput {
                down(pointerId = 1, center)
                up(pointerId = 1)
            }
            assertShown()
        }
        assertEquals(listOf(table.play(1)), ann.played)

        button.performTouchInput { up() }
        assertHidden()
    }

    @Test
    fun aCardIsLargeWhileItIsHeldWithOneFingerAndThePeekWithAnother() {
        play()
        val card = compose.onNode(hasTestTag(pieceTag(table.hand(), 1)), useUnmergedTree = true)

        button.performTouchInput { down(center) }
        compose.waitForIdle()
        card.performTouchInput { down(pointerId = 1, center) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertTrue(compose.shows(hasTestTag(CLOSEUP_TAG)))

        button.performTouchInput { up() }
        compose.waitForIdle()
        assertFalse(compose.shows(hasTestTag(CLOSEUP_TAG)))
        card.performTouchInput { up(pointerId = 1) }
    }

    @Test
    fun theButtonStaysUnderTheFingerThatHoldsIt() {
        for (words in listOf(2, 14)) {
            ann.snapshots.value = ann.snapshots.value.let { it.copy(version = it.version + 1, moves = List(words) { word -> Move.Say("Bid $word") }) }
            if (words == 2) play() else compose.settle()
            val before = button.fetchSemanticsNode().boundsInRoot

            button.performTouchInput { down(center) }
            compose.waitForIdle()
            assertTrue(compose.shows("Bid 1"))
            assertEquals(before, button.fetchSemanticsNode().boundsInRoot)

            button.performTouchInput { moveBy(Offset(1f, 1f)) }
            compose.mainClock.advanceTimeBy(1_000)
            assertShown()
            button.performTouchInput { up() }
            assertHidden()
        }
    }

    @Test
    fun aTapShowsAHandUntilTheNext() {
        play()
        button.performClick()
        compose.mainClock.advanceTimeBy(5_000)
        assertShown()

        button.performClick()
        assertHidden()
    }

    /** By then everyone looks at the screen, and whoever is then dealt a hand has not asked to see it there. */
    @Test
    fun aLookKeptOpenEndsOnceNothingIsHiddenSoWhatIsDealtNextLiesFaceDown() {
        val dealt = ann.snapshots.value
        play()
        button.performClick()
        assertShown()

        ann.snapshots.value = dealt.copy(version = 1, view = table.view(hand = ""))
        compose.waitForIdle()
        ann.snapshots.value = dealt.copy(version = 2)
        assertHidden()
    }

    @Test
    fun aCardThatAllButItsPlayerMaySeeIsHiddenOnceThePhoneIsTheirs() {
        fun held(card: Card?) = PileView(PileId("held", Seat(1)), "Card", PileLayout.ROW, listOf(card))
        val king = cards("KH").single()
        ann.snapshots.value = ann.snapshots.value.run { copy(view = view.copy(piles = view.piles + held(king))) }
        bea.snapshots.value = bea.snapshots.value.run { copy(view = view.copy(piles = view.piles + held(null))) }
        play()
        button.performClick()
        assertShown()
        assertTrue(isSeen(king))

        ann.snapshots.value = ann.snapshots.value.copy(version = 1, moves = emptyList(), toAct = setOf(Seat(1)))
        assertShown()
        assertFalse(isSeen(king))
    }

    @Test
    fun nothingCanBePlayedFromAHiddenHand() {
        play()
        compose.onNode(hasTestTag(pieceTag(table.hand(), 1)), useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertFalse(compose.shows(hasTestTag(buttonTag(table.play(1)))))
    }

    @Test
    fun theNextHandIsHiddenWhenThePhoneIsPassedOn() {
        var links by mutableStateOf(ann to bea)
        compose.show { TableScreen(table.players, listOf(links.first), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}), onlookers = listOf(links.second)) }
        compose.settle()
        button.performClick()
        assertShown()

        links = bea to ann
        compose.waitForIdle()
        assertTrue((hand + cards("QD 9H")).none(::isSeen))
    }

    @Test
    fun aHandIsHiddenAtOnceByTheWordsThatEndItsTurnThoughAnythingElseLeavesALastLook() {
        val done = Move.Say("Done")
        fun waitingOn(seat: Seat) = ann.snapshots.update { it.copy(version = it.version + 1, moves = listOf(done), offeredSince = it.version + 1, toAct = setOf(seat)) }

        play()
        button.performClick()
        compose.makeByTouch(table.play(1))
        waitingOn(Seat(1))
        assertShown()

        waitingOn(Seat(0))
        compose.settle()
        compose.onNode(hasTestTag(buttonTag(done))).performClick()
        assertShown()

        waitingOn(Seat(1))
        assertHidden()
    }

    @Test
    fun whatIsHiddenBesideABoardIsSoAsSoonAsItsTurnIsOver() {
        val square = PileView(PileId("square"), "", PileLayout.STACK, emptyList(), PilePlace.Cell(0, 0), kind = PieceKind.CHECKER)
        ann.snapshots.update { it.copy(view = it.view.copy(piles = it.view.piles + square)) }

        play()
        button.performClick()
        assertShown()

        ann.snapshots.update { it.copy(version = it.version + 1, toAct = emptySet()) }
        assertHidden()
    }

    @Test
    fun aTapAlreadyOnItsWayAsTheTableTurnsShowsNothing() {
        compose.mainClock.autoAdvance = false
        compose.show { TableScreen(table.players, listOf(ann), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}), onlookers = listOf(bea)) }
        compose.mainClock.advanceTimeBy(200)
        button.performClick()
        compose.mainClock.advanceTimeBy(200)
        assertTrue(hand.none(::isSeen))
    }

    @Test
    fun aSecretIsHiddenFromOnlookersAlone() {
        val score = Fact("Score", "45", setOf(Seat(0), Seat(2)))
        val view = TableView(emptyList(), facts = listOf(score, Fact("Unmatched", "8", setOf(Seat(0)), isSecret = true)))

        assertEquals(listOf(score), view.seenAlsoBy(listOf(TableView(emptyList()))).facts)
        assertEquals(view, view.seenAlsoBy(emptyList()))
    }

    @Test
    fun aNotebookIsBlankToOnlookers() {
        fun noting(vararg marks: String) = TableView(emptyList(), notebook = Sheet(listOf(SheetLine("Rope", marks.toList()))))

        assertEquals(noting(), noting("✓", "").seenAlsoBy(listOf(noting("", ""))))
        assertEquals(noting("✓", ""), noting("✓", "").seenAlsoBy(emptyList()))
    }

    @Test
    fun aSecretWaitsForAPeekWhereThereIsOneToTake() {
        val pile = PileView(table.hand(), "", PileLayout.SPREAD, listOf(null), secret = hand.take(1))
        val view = TableView(listOf(pile), facts = listOf(Fact("Spy", seats = setOf(Seat(1)), isSecret = true)))

        assertEquals(emptyList<Fact>(), view.seenAlsoBy(emptyList()).facts)
    }

    @Test
    fun whatAPeekTellsOfItsPlayerTakesThePlaceOfWhatTheyAreToDo() {
        val fact = Fact("You're the seer", isSecret = true)
        ann.snapshots.value = ann.snapshots.value.let { it.copy(view = it.view.copy(ask = "Peek, then pick someone", facts = listOf(fact))) }
        play()
        assertFalse(compose.shows(fact.label))

        button.performClick()
        compose.waitForIdle()
        assertEquals(listOf(false, true), listOf("Peek, then pick someone", fact.label).map(compose::shows))
        // Or a screen reader would say it to the room
        compose.onNodeWithText(fact.label).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun howManyAreAlikeIsHiddenWithTheHandItTellsOf() {
        fun view(vararg hand: Card?) = TableView(listOf(PileView(table.hand(), "", PileLayout.SPREAD, hand.toList(), counts = listOf(1, 2))))
        val mine = view(hand[0], hand[1])

        assertEquals(emptyList<Int>(), mine.seenAlsoBy(listOf(view(null, null))).piles.single().counts)
        assertEquals(mine, mine.seenAlsoBy(listOf(mine)))
    }

    @Test
    fun aCardThatIsHiddenLosesWhatMarksIt() {
        fun view(vararg hand: Card?, marked: Set<Int>) =
            TableView(listOf(PileView(table.hand(), "", PileLayout.SPREAD, hand.toList(), faded = marked, glow = marked.associateWith { Glow.MOVED })))
        val mine = view(hand[0], hand[1], marked = setOf(0, 1))
        val theirs = view(null, hand[1], marked = emptySet())
        val shared = view(null, hand[1], marked = setOf(1))

        assertEquals(shared, mine.seenAlsoBy(listOf(theirs)))
        assertEquals(shared, mine.keptFrom(mapOf(Seat(0) to theirs)))
        assertEquals(mine, mine.seenAlsoBy(emptyList()))
    }

    @Test
    fun aPileKeepsOnlyAHeadingThatEveryoneIsShown() {
        fun view(heading: String) = TableView(listOf(PileView(table.hand(), "", PileLayout.ROW, listOf(null), heading = heading)))

        assertEquals(view("Goals"), view("Goals").seenAlsoBy(listOf(view("Goals"))))
        assertEquals(view(""), view("The king can't be first").seenAlsoBy(listOf(view(""), view("The king can't be first"))))
    }

    @Test
    fun aCardThatIsHiddenKeepsOnlyWhatEveryoneHasBeenToldOfIt() {
        fun view(vararg hand: Card?, told: Map<Int, Tag>) = TableView(listOf(PileView(table.hand(), "", PileLayout.SPREAD, hand.toList(), tags = told)))
        val everyone = mapOf(0 to Tag("5"))
        val mine = view(hand[0], hand[1], told = everyone + (1 to Tag("Picked")))

        assertEquals(view(null, null, told = everyone), mine.seenAlsoBy(listOf(view(null, null, told = everyone))))
        assertEquals(TableView(listOf(PileView(table.hand(), "", PileLayout.SPREAD, listOf(null, null)))), mine.seenAlsoBy(listOf(TableView(emptyList()))))
        assertEquals(mine, mine.seenAlsoBy(emptyList()))
    }

    @Test
    fun anEmptyPlaceShowsOnlyThatAnotherSeesSomethingThereAndNeverWhat() {
        fun view(vararg there: Card?) = TableView(listOf(PileView(PileId("slot"), "", PileLayout.STACK, there.toList(), PilePlace.Cell(0, 0))))

        assertEquals(view(null), view().seenAlsoBy(listOf(view(), view(null))))
        assertEquals(view(), view().seenAlsoBy(listOf(view(), view(hand[0]))))
    }

    @Test
    fun aPhoneOfOnesOwnHidesNothing() {
        play(onlookers = emptyList())
        assertShown()
        assertFalse(compose.shows(hasContentDescription("Hide hand")))
    }

    @Test
    fun aTableWithNothingToHideIsPlayedAtOnce() {
        ann.snapshots.value = ann.snapshots.value.copy(view = table.view(hand = "", down = 3), moves = listOf(table.take))
        play()
        assertFalse(compose.shows(hasContentDescription("Show hand")))
        assertTrue(compose.shows(hasTestTag(buttonTag(table.take))))
    }

    /** It is in no view of its own player's, who sees the same tray from the front. */
    @Test
    fun whatIsSeenFromBehindIsNeverHidden() {
        val behind = TableView(listOf(PileView(PileId("tray", Seat(1)), "", PileLayout.ROW, listOf(Portrait(person = null, Stand.BLUE), Portrait(person = null, Stand.BLUE, isUp = false)), kind = PieceKind.TRAY)))
        val front = TableView(emptyList())

        assertEquals(behind, behind.seenAlsoBy(listOf(front)))
        assertEquals(behind, behind.keptFrom(mapOf(Seat(1) to front)))
    }
}
