package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.games.mahjong.Mahjong.hand
import com.sqftware.gamenight.games.mahjong.Mahjong.layFlowers
import com.sqftware.gamenight.games.mahjong.Mahjong.mahjong
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MahjongTest : GameContract<MahjongState>(Mahjong) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cal = Seat(2)
    private val dee = Seat(3)

    override val seeds = 1L..3L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val pung = Move.Say("Pung")
    private val kong = Move.Say("Kong")
    private val chow = Move.Say("Chow")

    /** Ann's turn, with a tile to discard. */
    private fun turn(ann: String, bob: String = "", cal: String = "", dee: String = "", wall: String = "w1 w2 w3 w4", rules: Rules = Rules.DEFAULT) = Mahjong.deal(listOf(ann, bob, cal, dee).map(::tiles), tiles(wall), rules)

    private fun MahjongState.discarding(seat: Seat, tile: String) = making(seat, Move.Play(hand(seat), listOf(hands.getValue(seat).indexOf(tiles(tile).single())), middlePile, word = "Discard"))

    private fun MahjongState.making(seat: Seat, move: Move) = Mahjong.making(this, seat, move)

    /** What [seat] can say, without where it can touch for it. */
    private fun MahjongState.said(seat: Seat) = Mahjong.legalMoves(this, seat).filterIsInstance<Move.Say>().map { it.word }

    private fun MahjongState.drawing(seat: Seat) = making(seat, Mahjong.legalMoves(this, seat).single { it is Move.Say && it.word == "Draw" })

    private fun MahjongState.timeUp() = Mahjong.timeUp(this)

    private fun MahjongState.pieces(pile: PileId, seat: Seat = ann) = Mahjong.view(this, seat).piles.single { it.id == pile }.pieces

    private val MahjongState.points get() = scores.values.toList()

    private fun faan(held: String, vararg laid: String, flowers: String? = null, own: Int = 2, round: Int = 1, isSelfDrawn: Boolean = false) =
        Hand(tiles(held), laid.map(::tiles), flowers?.let(::tiles), own, round, isSelfDrawn).faan?.associate { it.title to it.worth }

    @Test
    fun fourSetsAndAPairWin() {
        assertEquals(emptyMap<String, Int>(), faan("c1 c2 c3 b4 b5 b6 o7 o7 o7 o2 o3 o4 w1 w1"))
        assertNull(faan("c1 c2 c4 b4 b5 b6 o7 o7 o7 o2 o3 o4 w1 w1"))
        assertNull(faan("w1 w2 w3 b4 b5 b6 o7 o7 o7 o2 o3 o4 w1 w1"))
        assertNotNull(faan("w1 w1", "c1 c2 c3", "b4 b4 b4 b4", "o7 o7 o7", "o2 o3 o4"))
    }

    @Test
    fun aHandScoresForAllItHas() {
        assertEquals(mapOf("All chows" to 1, "Self-drawn" to 1), faan("c1 c2 c3 b4 b5 b6 o7 o8 o9 o2 o3 o4 w3 w3", isSelfDrawn = true))
        assertEquals(mapOf("All pungs" to 3), faan("c1 c1 c1 b4 b4 b4 o7 o7 o7 o2 o2 o2 w3 w3"))
        assertEquals(mapOf("One suit" to 6), faan("c1 c2 c3 c3 c3 c3 c5 c6 c7 c8 c8 c8 c9 c9"))
        assertEquals(mapOf("One suit and honors" to 3, "Set of dragons" to 1), faan("c1 c2 c3 c3 c3 c3 c5 c6 c7 d1 d1 d1 c9 c9"))
        assertEquals(mapOf("Own wind" to 1, "Round's wind" to 1), faan("c1 c2 c3 b3 b3 b3 w1 w1 w1 o2 o2 o2 c9 c9", own = 1))
        assertEquals(mapOf("Seven pairs" to 4), faan("c1 c1 b4 b4 o7 o7 o2 o2 w3 w3 d1 d1 b9 b9"))
        assertEquals(mapOf("Own flower" to 1), faan("c1 c2 c3 b4 b5 b6 o7 o7 o7 o2 o3 o4 w1 w1", flowers = "f6 f1"))
        assertEquals(mapOf("No flowers" to 1), faan("c1 c2 c3 b4 b5 b6 o7 o7 o7 o2 o3 o4 w1 w1", flowers = ""))
    }

    @Test
    fun aHandThatCanBeReadTwoWaysScoresForTheBetter() {
        assertEquals(mapOf("All pungs" to 3), faan("c1 c1 c1 c2 c2 c2 c3 c3 c3 b5 b5 b5 w3 w3"))
        assertEquals(mapOf("All chows" to 1), faan("c1 c1 c1 c2 c2 c2 c3 c3 c3 b5 b6 b7 w3 w3"))
    }

    @Test
    fun rareHandsScoreTheMost() {
        val rare = listOf(
            "c1 c9 b1 b9 o1 o9 w1 w2 w3 w4 d1 d2 d3 d3" to "Thirteen orphans",
            "w1 w1 w1 w2 w2 w2 d1 d1 d1 d2 d2 d2 w3 w3" to "All honors",
            "c1 c1 c1 c9 c9 c9 b1 b1 b1 b9 b9 b9 o1 o1" to "All ones and nines",
            "d1 d1 d1 d2 d2 d2 d3 d3 d3 c1 c2 c3 b5 b5" to "Three dragons",
            "w1 w1 w1 w2 w2 w2 w3 w3 w3 c1 c2 c3 w4 w4" to "Four winds",
            "o1 o1 o1 o2 o3 o4 o5 o6 o7 o8 o9 o9 o9 o5" to "Nine gates",
        )

        for ((held, name) in rare) assertEquals(held, mapOf(name to MOST_FAAN), faan(held))
        assertEquals(mapOf("Four kongs" to MOST_FAAN), faan("w1 w1", "c1 c1 c1 c1", "b4 b4 b4 b4", "o7 o7 o7 o7", "o2 o2 o2 o2"))
    }

    @Test
    fun onlyTheNextPlayerCanCallChowButAnyoneCanCallPung() {
        val thrown = turn("c3 w4", bob = "c1 c2 c4 c5", cal = "b1 b9 c3 c3").discarding(ann, "c3")

        assertEquals(listOf("Chow 1-2-3", "Chow 2-3-4", "Chow 3-4-5", "Draw"), thrown.said(bob))
        assertEquals(listOf("Pung"), thrown.said(cal))
        assertEquals(emptyList<String>(), thrown.said(dee))
        assertEquals(setOf(bob), Mahjong.waitingOn(thrown, setOf(bob, cal)))
    }

    @Test
    fun theBestCallHasTheTile() {
        val thrown = turn("c3 w4", bob = "c1 c2", cal = "c3 c3", dee = "c3 c4 c4 c4").discarding(ann, "c3")
        val called = thrown.making(bob, chow).making(cal, pung)

        assertEquals(listOf("Mahjong"), called.said(dee))
        assertEquals(emptyList<String>(), thrown.making(cal, pung).said(bob))
        assertEquals(tiles("c3 c3 c3"), called.timeUp().pieces(setsPile(cal)))
        assertEquals(Stage.Playing(cal, hasDrawn = false), called.timeUp().stage)
        assertEquals(dee, (called.making(dee, mahjong).timeUp().stage as Stage.Over).winner)
    }

    @Test
    fun aTileCanBeCalledForAWhileHoweverSoonTheNextPlayerReachesForTheWall() {
        val reached = turn("c3 w4", cal = "c3 c3 b1").discarding(ann, "c3").drawing(bob)

        assertEquals(emptyList<String>(), reached.said(bob))
        assertEquals(tiles("w1"), reached.timeUp().hands[bob])
        assertEquals(cal, (reached.making(cal, pung).timeUp().stage as Stage.Playing).seat)
    }

    @Test
    fun onceItHasLainForAWhileTheNextPlayerDrawsAtOnce() {
        val drew = turn("c3 w4", cal = "c3 c3").discarding(ann, "c3").timeUp().drawing(bob)

        assertEquals(tiles("w1"), drew.hands[bob])
        assertEquals(tiles("c3"), drew.discards)
        assertNull(Mahjong.timer(drew))
    }

    @Test
    fun theDiscarderPaysDoubleOrEveryoneDoesForATileDrawn() {
        val plain = Rules.DEFAULT.with(Mahjong.flowersOption, false)

        assertEquals(listOf(-2, -1, 4, -1), turn("c3 w4", cal = "c3 b1 b2 b3", rules = plain).discarding(ann, "c3").making(cal, mahjong).timeUp().points)
        assertEquals(listOf(6, -2, -2, -2), turn("w1 w1 w1 w2 w2 b1 b1 b1 c3 c3 c3 o1 o2 o3", rules = plain).making(ann, mahjong).points.map { it / POINTS[3] })
    }

    @Test
    fun theHandThatWonIsShownInItsSets() {
        val won = turn("c3 w4", cal = "b3 c5 b1 c4 b2 w2 w2").discarding(ann, "c3").making(cal, mahjong).timeUp()

        assertEquals(listOf("b1 b2 b3", "c3 c4 c5", "w2 w2").map(::tiles), (won.stage as Stage.Over).sets.sortedBy { it.first().suit != tiles("b1").single().suit })
    }

    @Test
    fun everySeatDrawsTheWindThatItHas() {
        val start = Mahjong.start(4, Rules.DEFAULT, seed = 3)
        val drew = start.making(start.dealer, Mahjong.legalMoves(start, start.dealer).single())

        assertEquals(tiles("w1"), drew.pieces(PileId("drawn", start.dealer)))
    }

    @Test
    fun aHandNeedsTheFaanThatTheRulesSay() {
        val three = Rules.DEFAULT.with(Mahjong.leastOption, 3).with(Mahjong.flowersOption, false)
        val thrown = turn("c3 w4", bob = "c3 b1 b2 b3", cal = "d1 d1 d1 c1 c1 c1 c9 c9 c9 c5 c5 c5 c3", rules = three).discarding(ann, "c3")

        assertTrue("Mahjong" !in thrown.said(bob))
        assertTrue("Mahjong" in thrown.said(cal))
    }

    @Test
    fun aKongIsReplacedFromTheBackOfTheWallAndIfHiddenItsEndsAre() {
        val hidden = turn("c3 c3 c3 c3 w4").making(ann, kong)

        assertEquals(listOf(null) + tiles("c3 c3") + null, hidden.pieces(setsPile(ann), bob))
        assertEquals(tiles("w4 w4"), hidden.drawing(ann).hands[ann])

        val called = turn("c3 w4", cal = "c3 c3 c3 b1").discarding(ann, "c3").making(cal, kong).timeUp()

        assertEquals(tiles("b1 w4"), called.drawing(cal).hands[cal])
    }

    @Test
    fun aFourthTileAddedToAPungCanBeCalledToWin() {
        val punged = turn("c3 w4", bob = "c4 c5", cal = "c3 c3 b1", wall = "o1 w2 c3 w4").discarding(ann, "c3").making(cal, pung).timeUp().discarding(cal, "b1")
        val konged = punged.copy(stage = Stage.Playing(cal, hasDrawn = true), hands = punged.hands + (cal to tiles("c3 b2")) + (bob to tiles("c4 c5 w1 w1"))).making(cal, kong)

        assertEquals(listOf("Mahjong"), konged.said(bob))

        val robbed = konged.making(bob, mahjong).timeUp()

        assertEquals(bob, (robbed.stage as Stage.Over).winner)
        assertEquals(tiles("c3 c3 c3"), robbed.pieces(setsPile(cal)))
        assertTrue(robbed.points[cal.index] < robbed.points[ann.index])
        assertEquals(tiles("b2 w4"), konged.drawing(cal).timeUp().hands[cal])
    }

    @Test
    fun theLastDiscardIsOnlyThereToWinWith() {
        val last = turn("c3 w4", cal = "c3 c3", dee = "c3", wall = "").discarding(ann, "c3")

        assertEquals(emptyList<String>(), last.said(bob) + last.said(cal))
        assertEquals(listOf("Mahjong"), last.said(dee))
        assertEquals(emptySet<Seat>(), Mahjong.waitingOn(last, setOf(dee)))
        assertEquals(Stage.Over(winner = null), last.timeUp().stage)
    }

    @Test
    fun flowersAreLaidAndReplacedBeforeAnythingElse() {
        val drew = turn("f1 f5 w4")
        val laid = drew.making(ann, layFlowers)

        assertEquals(listOf<Move>(layFlowers), Mahjong.legalMoves(drew, ann))
        assertEquals(tiles("w4 w3 w4"), laid.hands[ann])
        assertEquals(tiles("f1 f5"), laid.pieces(flowersPile(ann)))
        assertNotNull((turn("f1", wall = "").making(ann, layFlowers).stage as? Stage.Over))
    }

    @Test
    fun theDealPassesUnlessTheDealerWinsOrNobodyDoes() {
        fun after(winner: Seat?, rules: Rules = Rules.DEFAULT) = turn("", rules = rules).copy(stage = Stage.Over(winner)).making(ann, nextHand).dealer

        assertEquals(listOf(bob, ann, ann), listOf(after(cal), after(ann), after(null)))
        assertEquals(bob, after(null, Rules.DEFAULT.with(Mahjong.staysOption, false)))
        assertNotNull(Mahjong.outcome(turn("").copy(dealer = dee, stage = Stage.Over(ann))))
        assertNull(Mahjong.outcome(turn("").copy(dealer = dee, stage = Stage.Over(dee))))
    }
}
