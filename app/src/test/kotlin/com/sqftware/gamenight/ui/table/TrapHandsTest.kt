package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Standing
import com.sqftware.gamenight.table.Way
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The trap in a player's hands, a frame at a time, with a host that takes whatever it is told. */
class TrapHandsTest {
    private val plan = ContraptionPlan.drawn
    private val whole = Contraption(Contraption.PARTS)
    private val set = whole.copy(lies = LoosePiece.entries.associateWith { it.set })
    private var large = Size(400f, 560f)
    private val palm get() = Offset(large.width / 2, large.height - 84)

    private var trap = whole
    private var answers = true
    private var isOffered = true
    private var now = 0f
    private val told = mutableListOf<Contraption>()
    private val heard = mutableListOf<Heard>()
    private val kept = mutableListOf<Pair<Cue, Float>>()
    private lateinit var sight: SolidSight

    private val hands = TrapHands({
        assertTrue("What is told is of the trap alone", it.beside.isEmpty())
        told += it
        if (answers) trap = it
    }, { heard += it }, { cue, part -> kept += cue to part }, {})

    private fun frame(seconds: Float = 1 / 60f) {
        now += seconds
        hands.show(trap.copy(beside = mapOf(0 to Standing(2_000, 4_600))), null, isOffered, now)
        sight = hands.sight(large, now)
    }

    private fun after(seconds: Float) = repeat((seconds * 60).toInt()) { frame() }

    private fun show(shown: Contraption) {
        trap = shown
        after(2f)
    }

    private fun down(at: Offset) {
        hands.down(1, at)
        frame()
    }

    /** Moves a finger there in so many frames. */
    private fun move(from: Offset, to: Offset, frames: Int = 20) = repeat(frames) {
        hands.move(1, from + (to - from) * ((it + 1f) / frames), 1 / 60f)
        frame()
    }

    private fun up() {
        hands.up(1)
        frame()
    }

    private fun scene() = TrapScene(Stance(trap))

    private fun middle(piece: LoosePiece) = plan.loose.getValue(piece).run { home.aloft + plan.solid.parts.getValue("$hand").middle.aloft }

    /** Takes a piece out of the hand to its place, and there on to about where it is set well: what slopes toward the eye goes a little less than the finger. */
    private fun put(piece: LoosePiece, isTaken: Boolean = true) {
        val one = plan.loose.getValue(piece)

        down(palm)
        after(1.5f)
        val place = sight.camera.see(middle(piece)) + Offset(0f, 54f)
        move(palm, place)
        after(0.5f)
        if (isTaken) assertEquals("$piece comes to its place", piece, trap.held)

        val at = if (piece == LoosePiece.CAGE) plan.rests.getValue(MovingPart.POST).aloft + Aloft(0f, 0f, 19.4f) else scene().at.getValue(one.number).at
        val by = piece.set.offset - one.first.offset
        val way = one.drags.map { sight.camera.see(at + it.aloft) - sight.camera.see(at) }
        move(place, place + way[0] * by.x + way[1] * by.y)
        after(0.2f)
        up()
        after(1.5f)
    }

    private fun onCrank(turns: Double): Offset {
        val (x, _, z) = plan.turns.CRANK.aloft

        return sight.camera.see(Aloft(x + 4 * sin(turns * 2 * PI).toFloat(), -plan.turns.near, z + 4 * cos(turns * 2 * PI).toFloat()))
    }

    /** Turns the crank so many times around, at so many turns a second. */
    private fun crank(turns: Double, pace: Double) {
        down(onCrank(0.0))
        for (step in 1..(turns / abs(pace) * 60).toInt()) {
            hands.move(1, onCrank(step * pace / 60), 1 / 60f)
            frame()
        }
        up()
        after(0.3f)
    }

    @Test
    fun eachPieceInTurnGoesFromTheHandToWhereItIsSet() {
        show(whole)

        for (piece in LoosePiece.entries) {
            put(piece)
            val lies = trap.lies.getValue(piece)
            assertTrue("$piece at $lies", abs(lies.along - piece.set.along) < 120 && abs(lies.aside - piece.set.aside) < 120)
            assertEquals(null, trap.held)
        }
        assertTrue(trap.isSet)
        assertEquals("the last of them turns to the crank", Step.Crank, hands.step)
    }

    @Test
    fun thePieceThatWaitsComesUpInItsTrayFromTheFirstFrameOn() {
        trap = whole
        frame()
        val (right, up, near) = sight.before.last().place.slice(12..14)

        assertTrue((sight.camera.see(Aloft(right, -near, up)) - palm).getDistance() < 20)
    }

    @Test
    fun theLastPieceTurnsToTheCrankHoweverLateTheHostAnswers() {
        show(set.copy(lies = set.lies - LoosePiece.CAGE))
        answers = false
        put(LoosePiece.CAGE, isTaken = false)
        trap = told.last()
        after(0.5f)

        assertEquals(Step.Crank, hands.step)
    }

    @Test
    fun aPieceLetGoNearItsPlaceGoesThereAndAnyOtherBackToTheHand() {
        show(whole)

        down(palm)
        move(palm, Offset(20f, 540f))
        up()
        after(1f)
        assertEquals(emptyList<Contraption>(), told)

        down(palm)
        move(palm, sight.camera.see(middle(LoosePiece.BOOT)) + Offset(0f, 180f))
        up()
        after(2f)
        assertEquals(setOf(LoosePiece.BOOT), trap.lies.keys)
        assertEquals(null, trap.held)
    }

    @Test
    fun whatTheHostDoesNotTakeIsAsItShowsItAgain() {
        show(set.copy(lies = set.lies - LoosePiece.MARBLE))
        answers = false
        down(palm)
        after(1.5f)
        move(palm, sight.camera.see(middle(LoosePiece.MARBLE)) + Offset(0f, 54f))
        up()
        assertTrue(LoosePiece.MARBLE in told.last().lies)
        after(2f)

        answers = true
        put(LoosePiece.MARBLE)
        assertTrue("it was back in the hand", trap.isSet)
    }

    /** Drags the next part, of that [number], to its place. */
    private fun build(number: Int) {
        down(palm)
        after(0.5f)
        val home = TrapScene(Stance(0f, plan.loose.mapValues { (_, one) -> one.first.offset })).at[number]?.at ?: Aloft(0f, 0f, 0f)
        move(palm, sight.camera.see(home + plan.solid.parts.getValue("$number").middle.aloft) + Offset(0f, 54f))
        up()
    }

    private val isInHand get() = sight.before.isNotEmpty()

    @Test
    fun aPartIsPutOnByHandAndLookedAtBeforeTheNext() {
        show(Contraption(11))
        build(12)
        isOffered = false
        after(0.3f)
        assertEquals(12, told.single().built)
        assertEquals(Step.Part(12), hands.step)
        assertTrue(Cue.PART_SET in heard.map { if (it is Softly) it.what else it })

        after(1f)
        assertEquals(Step.Part(13), hands.step)
    }

    @Test
    fun thereIsNoNextPartUntilTheHostHasTheLast() {
        show(Contraption(11))
        answers = false
        build(12)
        after(0.8f)
        assertTrue("nothing yet", !isInHand && sight.things.any { it.part == "12" })

        after(0.6f)
        assertTrue("the same again, as the host did not take it", isInHand && sight.before.last().part == "12")
        answers = true
        build(12)
        assertEquals(12, trap.built)
    }

    @Test
    fun theLastPartTakesNoneOfTheOthersAway() {
        fun gone() = LoosePiece.entries.filter { piece -> sight.things.none { it.part == "${plan.loose.getValue(piece).number}" } }

        show(Contraption(23))
        answers = false
        build(24)
        after(0.5f)
        assertEquals(emptyList<LoosePiece>(), gone())

        trap = whole
        isOffered = false
        after(0.5f)
        assertEquals(emptyList<LoosePiece>(), gone())

        isOffered = true
        after(0.5f)
        assertTrue("to be set", LoosePiece.CAGE in gone())
    }

    @Test
    fun onAPhoneTurnedSidewaysNothingGoesOnByATap() {
        large = Size(330f, 250f)
        show(Contraption(11))
        down(palm)
        after(0.5f)
        up()
        after(1.5f)
        assertEquals(emptyList<Contraption>(), told)

        down(palm)
        move(palm, Offset(165f, 107f))
        up()
        after(1f)
        assertEquals(12, told.single().built)
    }

    @Test
    fun theCrankTurnsWithTheFingerAndSnaps() {
        show(set)
        crank(turns = 0.5, pace = 1.0)
        assertTrue("${trap.turned}", trap.turned in 170..180)
        assertEquals(0, trap.jolt)

        crank(turns = 1.1, pace = 1.0)
        assertTrue("it is heavy at last, so not yet at ${trap.turned}", trap.turned in 505..530)
        crank(turns = 0.5, pace = 1.0)
        assertTrue(trap.hasSnapped)
        assertEquals("steadily", 0, trap.jolt)

        val crank = kept.filter { (cue) -> cue == Cue.CRANK_TURNING }.map { (_, part) -> part }
        assertTrue("as loud as ${crank.max()}", crank.max() > 0.9f)
        assertEquals("silent once it has", 0f, crank.last())
    }

    @Test
    fun aScreenThatHangsForAMomentJoltsNothing() {
        show(set)
        down(onCrank(0.0))
        for (step in 1..30) {
            hands.move(1, onCrank(step / 60.0), 1 / 60f)
            frame()
        }
        hands.move(1, onCrank(0.8), 0.3f)
        frame(0.3f)
        up()

        assertTrue("${trap.turned}", trap.turned in 280..290)
        assertEquals(0, trap.jolt)
    }

    @Test
    fun anotherFingerThatRestsOnItChangesNothing() {
        show(set)
        down(onCrank(0.0))
        for (step in 1..45) {
            if (step == 10) hands.down(2, Offset(40f, 40f))
            if (step == 30) hands.up(2)
            hands.move(1, onCrank(step / 60.0), 1 / 60f)
            frame()
        }
        hands.down(2, Offset(40f, 40f))
        up()
        after(0.3f)
        hands.up(2)

        assertTrue("${trap.turned}", trap.turned in 260..270)
        assertEquals(0, trap.jolt)
    }

    @Test
    fun aFingerThatIsStillTurnsNoCrankAsTheViewComesToIt() {
        show(set)
        hands.turnTo(Step.Loose(LoosePiece.BOOT))
        after(2f)
        hands.turnTo(Step.Crank)
        after(0.3f)
        down(onCrank(0.0))
        after(1f)
        up()

        assertEquals(0 to 0, trap.turned to trap.jolt)
    }

    @Test
    fun aCrankThatIsNoLongerItsPlayersToTurnIsSilent() {
        show(set)
        down(onCrank(0.0))
        for (step in 1..20) {
            hands.move(1, onCrank(step / 60.0), 1 / 60f)
            frame()
        }
        assertTrue(kept.last().second > 0)
        isOffered = false
        frame()

        assertEquals(Cue.CRANK_TURNING to 0f, kept.last())
    }

    @Test
    fun aCrankTurnedTooFastJoltsTheBoardAndOneTurnedBackDoesNothing() {
        show(set)
        crank(turns = 0.5, pace = -1.0)
        assertEquals(0, trap.turned)

        crank(turns = 1.0, pace = 2.5)
        assertTrue("${trap.jolt}", trap.jolt > 500)
    }

    @Test
    fun theCrankIsAsQuickHoweverOftenAScreenIsDrawn() {
        val paces = listOf(60, 90, 120).map { often -> (1..often / 2).fold(0f) { pace, _ -> evened(pace, 4f / often, 1f / often) } }

        for (pace in paces) assertEquals("$paces", 4f, pace, 0.02f)
    }

    @Test
    fun theCrankGoesOnFromWhereTheHostShowsIt() {
        show(set)
        trap = trap.copy(turned = 200, told = 9)
        after(0.3f)
        crank(turns = 0.25, pace = 1.0)
        assertTrue("${trap.turned}", trap.turned in 280..292)
    }

    /** The diver falls toward the player. */
    private val diverFalls = ChainReaction(mapOf(MovingPart.DIVER to Way(0, 30, listOf(3_000), List(30) { 465 - it * 12 }, List(30) { 1_200 + it * 6_000 / 29 }, listOf(0), listOf(0))))

    private fun Contraption.losing(piece: LoosePiece, how: ChainReaction? = diverFalls) = copy(lies = lies - piece, told = told + 1, falls = falls + 1, slip = how)

    @Test
    fun aPieceThatDoesNotStayFallsAsItsHostHasItUnlessItsPlayerGoesOn() {
        fun near() = sight.things.filter { it.part == "20" }.map { it.place[14] }
        fun fall() {
            show(set.copy(told = trap.told + 1))
            trap = trap.losing(LoosePiece.DIVER)
            after(0.5f)
        }

        fall()
        assertEquals("half its way", 42f, near().single(), 2.5f)
        after(1f)
        assertTrue("and then is only the ghost of where it goes: ${near()}", near().single() < 16)

        fall()
        down(palm)
        up()
        assertTrue("${near()}", near().none { it > 30 })
        assertTrue("none of it is told", told.all { it.slip == null })
    }

    @Test
    fun whatFellUnseenIsNotTakenForTheCage() {
        isOffered = false
        show(set)
        trap = trap.losing(LoosePiece.DIVER, how = null)
        after(1f)
        assertEquals(emptyList<Heard>(), heard)

        trap = trap.losing(LoosePiece.CAGE, how = null)
        after(1f)
        assertTrue("$heard", Softly(Cue.CAGE_LANDED, 60) in heard)
    }

    @Test
    fun thePieceInHandStaysThereAsTheOneBeforeFalls() {
        show(set.copy(lies = set.lies - LoosePiece.CAGE))
        down(palm)
        trap = trap.losing(LoosePiece.DIVER)
        after(0.3f)
        assertEquals(listOf("24"), sight.before.map { it.part })
    }

    @Test
    fun aCagePulledDownSlidesDownItsPostAndIsLiftedBackUp() {
        show(set)
        hands.turnTo(Step.Loose(LoosePiece.CAGE))
        after(2f)
        val tip = sight.camera.see(plan.rests.getValue(MovingPart.POST).aloft + Aloft(0f, 0f, 19.4f))
        val foot = sight.camera.see(plan.rests.getValue(MovingPart.POST).aloft + Aloft(0f, 0f, 4f))

        down(tip)
        move(tip, foot)
        up()
        after(0.5f)
        assertTrue(LoosePiece.CAGE !in trap.lies)

        down(foot)
        move(foot, tip + (tip - foot) * 0.3f)
        up()
        after(1.5f)
        assertTrue("it hangs again", trap.isSet)
    }

    @Test
    fun anyoneTurnsAndZoomsTheirOwnViewAndTellsNobody() {
        isOffered = false
        show(set)
        val before = sight.camera

        down(Offset(300f, 200f))
        move(Offset(300f, 200f), Offset(100f, 200f))
        after(0.2f)
        up()
        val turned = sight.camera
        assertTrue("from ${before.eye} to ${turned.eye}", (turned.eye - before.eye).run { this dot this } > 100)

        hands.down(1, Offset(180f, 200f))
        hands.down(2, Offset(220f, 200f))
        hands.move(2, Offset(260f, 200f), 1 / 60f)
        frame()
        hands.up(1)
        hands.up(2)
        val axle = Aloft(25f, -25f, 6f)
        assertTrue("twice as near", sight.camera.depth(axle) < turned.depth(axle) * 0.8f)
        assertEquals(emptyList<Contraption>(), told)
    }
}
