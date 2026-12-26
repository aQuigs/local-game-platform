package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.TableView
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A tower under a real finger. How it moves is for `StackingTest`. */
@RunWith(AndroidJUnit4::class)
class BlockTowerTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val pile = PileId("tower")
    private val built = Stacking.built(Random(1))

    /** What the host shows, which is what it is told, and what it has been told and this phone's player has heard. */
    private var tower by mutableStateOf(built)
    private var isOffered by mutableStateOf(true)
    private var isShown by mutableStateOf(true)
    private val told = mutableListOf<BlockTower>()
    private val heard = mutableListOf<Heard>()

    /** How loud wood was kept heard to slide each time that changed, and how quick. */
    private val slides = mutableListOf(0f to 1f)
    private val board get() = compose.onNodeWithTag(pileTag(pile))

    private fun view(tower: BlockTower) = TableView(listOf(PileView(pile, "A tower", PileLayout.STACK, listOf(tower), kind = PieceKind.BLOCK_TOWER)), holdsTaps = false)

    private fun show() {
        val newest = derivedStateOf<Snapshot?> { Snapshot(0, view(tower), emptyList(), 0, setOf(ann), null) }

        compose.mainClock.autoAdvance = false
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }, LocalKept provides { _, part, pace -> slides += part to pace }) {
                if (isShown) GameTable(TableUi(view(built), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), if (isOffered) mapOf(ann to listOf(Move.Hold(pile))) else emptyMap(), newest = newest), onMove = { _, move ->
                    told += (move as Move.Hold).held as BlockTower
                    tower = checkNotNull(tower.after(told.last()))
                })
            }
        }
        after(1_000)
    }

    private fun after(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    private fun touch(does: TouchInjectionScope.() -> Unit) = board.performTouchInput(does)

    private fun TouchInjectionScope.at(place: Offset) = Offset(place.x * width, place.y * height)

    /** Where a block near the front left edge of the tower is, of all the board, that gives when it is tapped. */
    private fun loose(): Offset = (0..30).map { Offset(0.32f, 0.3f + it * 0.02f) }.first { place ->
        heard.clear()
        slides.clear()
        touch { down(at(place)) }
        after(50)
        touch { up() }
        after(1_000)
        assertTrue("a tap is heard", heard.size == 1 || slides.maxOf { it.first } > 0.15f)
        heard.isEmpty()
    }

    /** Has a finger go so much of the board, and rest there. */
    private fun drag(from: Offset, by: Offset) {
        touch { down(at(from)) }
        repeat(40) {
            touch { moveTo(at(from + by * ((it + 1) / 40f))) }
            after(32)
        }
        after(700)
    }

    /** Has a block in hand, whose finger has lifted. */
    private fun take() {
        drag(loose(), Offset(-0.34f, 0.02f))
        touch { up() }
        after(1_500)
        assertEquals(Stage.LAY, tower.stage)
    }

    /** How much of the board a finger has to go for what is in hand to come over the middle of the top, seen from its front edge and above. */
    private fun home(): Offset {
        val (x, y) = tower.lies[checkNotNull(tower.held)].map { -it / BlockTower.FINE }
        val size = board.fetchSemanticsNode().size
        val scale = minOf(size.width, size.height) * 0.56 / 106

        return Offset(((x * cos(0.72) + y * sin(0.72)) * scale / size.width).toFloat(), ((x * sin(0.72) - y * cos(0.72)) * sin(0.72) * scale / size.height).toFloat())
    }

    @Test
    fun aTapIsHeardAndNothingIsTakenByIt() {
        show()
        loose()
        after(3_000)
        val all = told.size

        assertEquals(Stage.TAKE, tower.stage)
        assertTrue("$told", told.maxOf { it.rubs } > 10 && told.last().rubs == 0)
        after(3_000)
        assertEquals("nothing more is told of a tower that stands still", all, told.size)
    }

    @Test
    fun aBlockIsHeardToSlideWhileAFingerMovesItAndNotWhileThatRestsAndNothingOnceTheTableIsGone() {
        show()
        val place = loose()
        var far = 0f
        fun pull(by: Float) = repeat(12) {
            far += by
            touch { moveTo(at(place - Offset(far, 0f))) }
            after(32)
        }

        touch { down(at(place)) }
        val (slow, quick) = listOf(0.004f, 0.012f).map { by ->
            pull(by)
            val pulled = slides.last()

            after(400)
            assertEquals("while the finger rests", 0f, slides.last().first)
            pulled
        }
        assertTrue("$slow, then $quick", slow.first > 0.1f && quick.first > 1.1f * slow.first && quick.second > slow.second)
        assertEquals("nothing else is heard of it", emptyList<Heard>(), heard)

        pull(0.004f)
        assertTrue(slides.last().first > 0)
        compose.change { isShown = false }
        after(100)
        assertEquals(0f, slides.last().first)
    }

    @Test
    fun aBlockDraggedOutIsInHandUntilAFingerLetsGoOfItOverTheTop() {
        show()
        take()
        val by = home()

        // Taken away, as by another app
        drag(Offset(0.5f, 0.7f), by)
        touch { cancel() }
        after(500)
        assertEquals(Stage.LAY, tower.stage)

        touch { down(at(Offset(0.5f, 0.7f))) }
        after(100)
        touch { up() }
        after(4_000)
        assertEquals("$tower", Stage.STOOD, tower.stage)
        assertTrue(Softly(Cue.BLOCK_KNOCKED, tower.knocked) in heard || tower.knocked > 100)
    }

    @Test
    fun aSecondFingerDoesNothingWhileOneIsDown() {
        show()
        val place = loose()
        after(3_000)

        touch { down(0, at(place)) }
        after(100)
        val all = told.size
        touch { down(1, at(Offset(0.7f, 0.6f))) }
        touch { moveTo(1, at(Offset(0.95f, 0.6f))) }
        after(500)
        touch { up(1) }
        after(1_000)
        assertEquals(all, told.size)

        touch { up(0) }
        after(1_000)
        assertTrue("the first still taps", told.size > all)
    }

    @Test
    fun aFallIsHeardHitByHitAsThisScreenHasItFall() {
        isOffered = false
        show()
        compose.change { tower = built.toppled(built.spare.first()) }
        after(8_000)

        val falls = Stacking(tower)
        val hits = generateSequence { falls.takeUnless { it.isSettled(tower) }?.apply { tick() }?.hits }.flatten().toList()
        assertEquals(hits.map { Softly(Cue.BLOCK_KNOCKED, it) }, heard)
        assertTrue("$heard", heard.size > 20)
    }

    @Test
    fun whoeverWaitsMayLookAroundItButNotTouchIt() {
        isOffered = false
        show()
        for (by in listOf(-0.3f, 0.3f)) {
            drag(Offset(0.5f, 0.5f), Offset(by, by / 3))
            touch { up() }
        }
        after(1_000)
        assertEquals(emptyList<BlockTower>(), told)
        assertEquals(emptyList<Heard>(), heard)

        compose.change { isOffered = true }
        after(1_000)
        loose()
        assertTrue(told.isNotEmpty())
    }
}
