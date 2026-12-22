package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.iceSeenAt
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.LocalChat
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IceTrayTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("tray")
    private val played = mutableListOf<Move.Strike>()

    /** Six by six, row by row from the near left, but for the big one in the middle, which comes last. */
    private val cells = (0 until 36).filterNot { it % 6 in 2..3 && it / 6 in 2..3 }
    private val blocks = cells.map { IceBlock(500 + 1000 * (it % 6), 500 + 1000 * (it / 6)) } + IceBlock(3000, 3000, isBig = true)

    /** The block in a column and row, as its place in the pile. */
    private fun at(column: Int, row: Int) = cells.indexOf(row * 6 + column) + 1

    private val all = cells.indices.map { it + 1 }

    private fun show(offered: List<Int> = all, target: Int? = null, blocks: List<IceBlock> = this.blocks, chat: ChatState? = null) = compose.show {
        val view = TableView(listOf(PileView(id, "Ice", PileLayout.STACK, listOf(IceTray(target = target)) + blocks, kind = PieceKind.ICE_TRAY)), holdsTaps = false)
        val seats = listOf(ann to "Ann", Seat(1) to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == ann && offered.isNotEmpty(), here = seat == ann) }

        CompositionLocalProvider(LocalChat provides chat) {
            GameTable(TableUi(view, seats, mapOf(ann to offered.map { Move.Strike(id, it) })), onMove = { _, move -> played += move as Move.Strike })
        }
    }

    private fun tap(x: Int, y: Int) = compose.onNodeWithTag(pileTag(id)).performTouchInput { click(iceSeenAt(x, y) * width.toFloat()) }

    /** A finger that is lifted on a point of the ice, or so [deep] under it, after it came down the screen, or [up] it, by so much of the board's width in so many [millis]. */
    private fun swing(x: Int, y: Int, far: Float = 0.3f, deep: Int = 0, up: Boolean = false, millis: Long = 100) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        val to = iceSeenAt(x, y, deep) * width.toFloat()

        swipe(to - Offset(0f, (if (up) -far else far) * width), to, millis)
    }

    /** A finger that stays down where it stops, a third of the board's width from where it came down, down the screen or [up]. */
    private fun swingAndStop(x: Int, y: Int, up: Boolean = false, steps: Int = 5, rests: Int = 3) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        val to = iceSeenAt(x, y) * width.toFloat()
        val from = to - Offset(0f, (if (up) -0.3f else 0.3f) * width)

        down(from)
        for (step in 1..steps) moveTo(from + (to - from) * (step / steps.toFloat()), delayMillis = 20)
        repeat(rests) { move(delayMillis = 20) }
    }

    private fun lift() = compose.onNodeWithTag(pileTag(id)).performTouchInput { up() }

    private fun saysNothing() = assertFalse(compose.shows(isPopup()))

    /** Waits for [words] on why the last swing struck nothing, and pictures them where pictures are asked for. */
    private fun awaitSaid(words: String, name: String) {
        compose.waitUntil(5_000) { compose.shows(words) }
        compose.shoot("ice-$name", moment = 300)
    }

    private fun assertStruck(position: Int, x: Int, y: Int, fast: Int) {
        val strike = played.single()

        assertEquals(position, strike.position)
        assertEquals("$strike", x.toFloat(), strike.x.toFloat(), 60f)
        assertEquals("$strike", y.toFloat(), strike.y.toFloat(), 60f)
        assertEquals("$strike", fast.toFloat(), strike.fast.toFloat(), fast * 0.15f)
    }

    @Test
    fun aSwingStrikesTheBlockItIsForWhereTheFingerEndsAsHardAsItWent() {
        show(target = at(1, 0))
        swing(1600, 700)

        assertStruck(at(1, 0), 1600, 700, fast = 3000)
    }

    @Test
    fun aHardSwingStrikesHard() {
        show(target = at(1, 0))
        swing(1500, 500, far = 0.6f, millis = 50)

        assertStruck(at(1, 0), 1500, 500, fast = 12_000)
    }

    @Test
    fun aFingerThatStopsStrikesAtOnceAndNoMoreOnceItIsLifted() {
        show(target = at(1, 0))
        swingAndStop(1500, 500)
        assertStruck(at(1, 0), 1500, 500, fast = 3000)

        lift()
        assertEquals("$played", 1, played.size)
    }

    @Test
    fun aSwingThatTheSystemTakesForAGestureOfItsOwnStrikesNothing() {
        show(target = at(1, 0))
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val to = iceSeenAt(1500, 500) * width.toFloat()

            down(to - Offset(0f, 0.3f * width))
            moveTo(to, delayMillis = 60)
            cancel()
        }

        assertEquals(emptyList<Move.Strike>(), played)
    }

    /** As on a phone that stutters: the finger is somewhere else each time it is heard of, however long that takes. */
    @Test
    fun aSwingHeardOfOnlyNowAndThenStrikesNowhereOnItsWay() {
        show(target = at(1, 0))
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val to = iceSeenAt(1500, 500) * width.toFloat()

            down(to - Offset(0f, 0.4f * width))
            moveTo(to - Offset(0f, 0.2f * width), delayMillis = 60)
            moveTo(to, delayMillis = 60)
            up()
        }

        assertEquals(at(1, 0), played.single().position)
    }

    /** Many draw a mallet back before they swing it. */
    @Test
    fun aFingerThatStopsOnItsWayUpTheScreenStrikesNothingUntilItIsLifted() {
        show(target = at(1, 2))
        swingAndStop(1500, 2500, up = true)

        assertEquals(emptyList<Move.Strike>(), played)
    }

    @Test
    fun aSwingUpTheScreenStrikesAsHardAsOneDownSinceAPhoneBetweenPlayersIsSwipedFromAcrossIt() {
        show(target = at(4, 4))
        swing(4500, 4500, far = 0.4f, up = true)

        assertStruck(at(4, 4), 4500, 4500, fast = 4000)
    }

    @Test
    fun aTapOrASlowFingerStrikesNothingAndTheSlowOneSaysWhy() {
        show(target = at(1, 0))
        tap(1500, 500)
        saysNothing()

        swing(1500, 500, millis = 600)
        assertEquals(emptyList<Move.Strike>(), played)
        awaitSaid("Too slow: swipe faster", "slow")
    }

    @Test
    fun aFingerThatRestsOnItsBlockBeforeItIsLiftedStrikesNothingAndSaysWhy() {
        show(target = at(1, 0))
        // Too slow to strike as it stops, which a swing twice as fast would
        swingAndStop(1500, 500, steps = 10, rests = 15)
        lift()

        assertEquals(emptyList<Move.Strike>(), played)
        awaitSaid("Don't stop before you lift", "stopped")
    }

    /** As a player does who takes the mallet from the felt over the frame. */
    @Test
    fun aSwingMayStartAboveTheFrame() {
        show(target = at(1, 0))
        swing(1500, 500, far = 0.95f, millis = 150)

        assertEquals(at(1, 0), played.single().position)
    }

    @Test
    fun whatIsAboveTheFrameCanStillBeTouched() {
        val chat = ChatState(Chat(MutableStateFlow(emptyList()), say = {}))
        show(target = at(1, 0), chat = chat)
        compose.onNodeWithContentDescription("Chat").performTouchInput { click(centerRight - Offset(1f, 0f)) }

        compose.runOnIdle { assertTrue(chat.isOpen) }
    }

    /** Had it been taken to lie there until just before it is heard of again, it would seem to have gone the whole way at once. */
    @Test
    fun aSlowFingerHeardOfOnlyNowAndThenStrikesNothing() {
        show(target = at(1, 0))
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            down(iceSeenAt(1500, 5500) * width.toFloat())
            repeat(8) { moveBy(Offset(0f, 0.05f * width), delayMillis = 85) }
            up()
        }

        assertEquals(emptyList<Move.Strike>(), played)
    }

    @Test
    fun aTapThatSlipsOffItsBlockSaysNothing() {
        show(target = at(1, 0))
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            // Over the edge between two
            val from = iceSeenAt(1960, 500) * width.toFloat()

            swipe(from, iceSeenAt(2200, 500) * width.toFloat(), durationMillis = 400)
        }

        assertEquals(emptyList<Move.Strike>(), played)
        saysNothing()
    }

    @Test
    fun aFingerThatOnlyRollsAsItTapsStrikesNothingAndSaysNothing() {
        show(target = at(1, 0))
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val from = iceSeenAt(1500, 500) * width.toFloat()

            // As fast as a swing, but no farther than a tap may slip
            swipe(from, from + Offset(0f, viewConfiguration.touchSlop * 0.8f), durationMillis = 20)
        }

        assertEquals(emptyList<Move.Strike>(), played)
        saysNothing()
    }

    /** Its top is drawn lower, and so nearer the bottom of the screen, than the level of the ice there. */
    @Test
    fun aSwingOntoABlockThatHasSunkLandsWhereTheFingerIsOnItsTop() {
        show(target = at(1, 0), blocks = blocks.mapIndexed { index, block -> if (index + 1 == at(1, 0)) block.copy(down = 400) else block })
        swing(1500, 500, deep = 400)

        assertStruck(at(1, 0), 1500, 500, fast = 3000)
    }

    @Test
    fun aTapPicksTheBlockThatTheNextSwingIsFor() {
        show(target = at(1, 0))
        tap(4500, 500)
        swing(4600, 700)

        assertStruck(at(4, 0), 4600, 700, fast = 3000)
    }

    @Test
    fun aSwingThatEndsOnTheNextBlockIsStillForTheOnePicked() {
        show(target = at(1, 0))
        swing(2300, 500)

        assertStruck(at(1, 0), 2300, 500, fast = 3000)
    }

    @Test
    fun aSwingWithNoBlockPickedStrikesNothingPicksNoneAndSaysWhy() {
        show()
        repeat(2) { swing(1500, 500) }

        assertEquals(emptyList<Move.Strike>(), played)
        awaitSaid("Tap a block first", "unpicked")
    }

    @Test
    fun aSwingThatEndsNowhereNearItsBlockMissesAndSaysWhy() {
        show(target = at(1, 0))
        swing(4500, 1500)

        assertEquals(emptyList<Move.Strike>(), played)
        awaitSaid("Missed: end your swipe on the rings", "wide")
    }

    /** The mallet comes down there all the same, half on it. */
    @Test
    fun aSwingOntoTheEdgeOfTheBigBlockIsForTheSmallOneBesideIt() {
        show(target = at(2, 1))
        swing(2300, 2200)

        assertStruck(at(2, 1), 2300, 2200, fast = 3000)
    }

    @Test
    fun aSeatWithNoTurnStrikesNothingAndIsToldNothing() {
        show(emptyList())
        swing(1500, 500)

        assertEquals(emptyList<Move.Strike>(), played)
        saysNothing()
    }
}
