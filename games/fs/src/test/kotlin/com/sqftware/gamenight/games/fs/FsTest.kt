package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.making
import com.sqftware.gamenight.cards.sensibleMove
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FsContractTest : CardGameContract<FsState>(Fs) {
    /** One that plays at random gives all it is asked for or nothing, where this one also gives some. */
    override fun choose(snapshot: Snapshot<CardMove, TableView>, random: Random) = checkNotNull(snapshot.sensibleMove(random))
}

class FsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val layingOwn = Rules.DEFAULT.with(Fs.laysItself, false)

    /** The deck is written bottom first, so the last card written is drawn first. */
    private fun game(vararg hands: String, deck: String = "2C 3C 4C 5C", rules: Rules = Rules.DEFAULT) = Fs.deal(hands.map(::cards), cards(deck), rules)

    private fun three(deck: String = "2C 3C 4C 5C") = game("7C KC", "7D 7H 9C", "QC JC", deck = deck)

    private fun FsState.making(seat: Seat, move: CardMove) = Fs.making(this, seat, move)

    private fun FsState.saying(seat: Seat, word: String) = making(seat, CardMove.Say(word))

    /** [what] is the ask, the answer or the draw. */
    private fun FsState.calling(seat: Seat, what: String) = saying(seat, "FS on the $what")

    private fun askOf(other: Seat) = CardMove.Take(Fs.hand(other), Fs.hand(a))

    /** [a] asks, at a table of three. */
    private fun FsState.asking(other: Seat, ranks: String) = saying(a, ranks).making(a, askOf(other))

    private fun FsState.giving(seat: Seat, text: String): FsState {
        val offer = Fs.legalMoves(this, seat).filterIsInstance<CardMove.Play>().single()

        return making(seat, offer.copy(positions = cards(text).map { table[Fs.hand(seat)].indexOf(it) }))
    }

    /** [a] takes [b]'s word that it has none, and draws. */
    private fun FsState.fishing() = saying(b, "Go fish").saying(a, "Go fish")

    /** [a], who has a king, asks [b] for kings in vain and draws. */
    private fun fishedForKings(deck: String = "2C 3C 4C 5C") = three(deck).asking(b, "kings").fishing()

    private fun FsState.asksOffered() = Fs.legalMoves(this, a).filterIsInstance<CardMove.Take>()

    private fun FsState.words(seat: Seat) = Fs.legalMoves(this, seat).filterIsInstance<CardMove.Say>().map { it.word }

    private fun FsState.mayCall(what: String) = seats(players).filter { "FS on the $what" in words(it) }

    private fun FsState.points() = Fs.facts(this, a).filter { it.label == "Points" }.map { it.value }

    private fun FsState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun FsState.assertTurn(seat: Seat) {
        assertEquals(seat, turn)
        assertTrue("$step", step is Step.Asking)
    }

    @Test
    fun aSeatAsksAnyOtherForAnyRankEvenOneItDoesNotHold() {
        assertEquals(Rank.inSuit.map { it.plural }, three().words(a))

        val settled = three().saying(a, "7s").saying(a, "aces")
        assertEquals(listOf(askOf(b), askOf(c)), settled.asksOffered())
        assertEquals(Step.Answering(Ask(c, Rank.ACE)), settled.making(a, askOf(c)).step)
    }

    @Test
    fun ofTwoPlayersTheOtherIsAskedAtOnce() {
        assertEquals(listOf("Go fish", "FS on the ask"), game("7C", "9C").saying(a, "7s").words(b))
    }

    @Test
    fun theSeatAskedIsToldSo() {
        val asked = three().asking(b, "7s")

        assertEquals(Notice("asks you for 7s", a), Fs.notice(asked, b))
        assertEquals(Notice("asks for 7s", a), Fs.notice(asked, c))
    }

    @Test
    fun nobodyAsksTheSameSeatForTheSameRankTwiceInARow() {
        val again = three().asking(b, "7s").giving(b, "7D").saying(a, "Keep")
        assertEquals(listOf(askOf(c)), again.saying(a, "7s").asksOffered())

        val since = again.asking(b, "9s").fishing().saying(a, "I drew a 9")
        assertEquals(listOf(askOf(b), askOf(c)), since.saying(a, "7s").asksOffered())

        assertFalse("7s" in game("7C KC", "7D 7H 9C").saying(a, "7s").giving(b, "7D").saying(a, "Keep").words(a))
    }

    @Test
    fun anAskForWhatItsSeatDoesNotHoldPaysTheSeatThatCallsIt() {
        val called = three().asking(b, "9s").calling(b, "ask")

        called.assertPile("7C KC", Fs.hand(a))
        called.assertPile("7D 7H 9C 5C 4C", Fs.hand(b))
        called.assertTurn(b)
    }

    @Test
    fun anHonestAskThatIsCalledPaysTheAskerAndIsStillAnswered() {
        val called = three().asking(b, "7s").calling(b, "ask")

        called.assertPile("7C KC 5C 4C", Fs.hand(a))
        assertEquals(listOf("Go fish"), called.words(b))
        called.giving(b, "7D 7H").saying(a, "Keep").assertTurn(a)
    }

    @Test
    fun onlyTheTwoPlayersConcernedCallAnAskOrItsAnswer() {
        val asked = three().asking(b, "7s")

        assertEquals(listOf(b), asked.mayCall("ask"))
        assertEquals(listOf(a), asked.giving(b, "7D").mayCall("answer"))
    }

    @Test
    fun aSeatCaughtKeepingCardsBackLosesThemAllAndTheAskerDrawsOneForEach() {
        val some = three().asking(b, "7s").giving(b, "7D").calling(a, "answer")
        some.assertPile("7C KC 7D 7H 5C", Fs.hand(a))
        some.assertPile("9C", Fs.hand(b))
        some.assertTurn(a)

        val none = three().asking(b, "7s").saying(b, "Go fish").calling(a, "answer")
        none.assertPile("7C KC 7D 7H 5C 4C", Fs.hand(a))
        none.assertTurn(a)
    }

    @Test
    fun aSeatThatGaveAllItHadGetsItBackWhenCalledAndDrawsTwo() {
        val all = three().asking(b, "7s").giving(b, "7D 7H").calling(a, "answer")
        all.assertPile("7C KC", Fs.hand(a))
        all.assertPile("9C 7D 7H 5C 4C", Fs.hand(b))
        all.assertTurn(b)

        val nothing = three().asking(c, "7s").saying(c, "Go fish").calling(a, "answer")
        nothing.assertPile("7C KC", Fs.hand(a))
        nothing.assertPile("QC JC 5C 4C", Fs.hand(c))
        nothing.assertTurn(b)
    }

    @Test
    fun onlyTheSeatThatFishedIsToldWhatItDrew() {
        val fished = fishedForKings(deck = "2C KD")

        assertEquals(Notice("drew K♦", a), Fs.notice(fished, a))
        assertEquals(Notice("goes fishing", a), Fs.notice(fished, b))
        assertEquals(listOf("I drew a king", "I didn't"), fished.words(a))
        assertEquals(emptyList<Seat>(), fished.mayCall("draw"))
    }

    @Test
    fun anyOtherSeatMayCallADrawUntilTheNextSeatAsks() {
        val denied = fishedForKings(deck = "2C KD").saying(a, "I didn't")
        denied.assertTurn(b)
        assertEquals(listOf(b, c), denied.saying(b, "9s").mayCall("draw"))

        assertEquals(emptyList<Seat>(), denied.saying(b, "9s").making(b, CardMove.Take(Fs.hand(c), Fs.hand(b))).mayCall("draw"))
    }

    @Test
    fun aDrawThatLetsItsSeatGoAgainMayBeCalledUntilThatIsAnswered() {
        val claimed = fishedForKings().saying(a, "I drew a king")
        claimed.assertTurn(a)

        val asked = claimed.asking(b, "7s")
        assertEquals(listOf(b, c), asked.mayCall("draw"))
        assertEquals(listOf(b), asked.mayCall("ask"))
        assertEquals(emptyList<Seat>(), asked.giving(b, "7D").mayCall("draw"))
        assertEquals(emptyList<Seat>(), asked.calling(b, "ask").mayCall("draw"))

        val called = asked.calling(c, "draw")
        called.assertTurn(b)
        called.assertPile("7D 7H 9C", Fs.hand(b))
    }

    @Test
    fun aSeatThatLiedThatItFishedItLosesItsTurnAndTheCallerDrawsTwo() {
        val called = fishedForKings().saying(a, "I drew a king").saying(a, "9s").calling(c, "draw")

        called.assertPile("7C KC 5C", Fs.hand(a))
        called.assertPile("QC JC 4C 3C", Fs.hand(c))
        called.assertTurn(b)
        assertEquals(emptyList<Seat>(), called.mayCall("draw"))
    }

    @Test
    fun aSeatThatHidWhatItFishedLosesItToTheCaller() {
        val called = fishedForKings(deck = "2C KD").saying(a, "I didn't").calling(c, "draw")

        called.assertPile("7C KC", Fs.hand(a))
        called.assertPile("QC JC KD", Fs.hand(c))
        called.assertTurn(b)
    }

    @Test
    fun aSeatCalledOnTheTruthOfWhatItFishedDrawsTwo() {
        val caught = fishedForKings(deck = "2C 3C KD").saying(a, "I drew a king").calling(b, "draw")
        caught.assertPile("7C KC KD 3C 2C", Fs.hand(a))
        caught.assertTurn(a)

        val missed = fishedForKings(deck = "2C 3C 4C").saying(a, "I didn't").calling(b, "draw")
        missed.assertPile("7C KC 4C 3C 2C", Fs.hand(a))
        missed.assertTurn(b)
    }

    @Test
    fun aSetIsLaidByItselfAtAPointACardOnceItCannotBeTakenBack() {
        val given = game("7C 7S KC", "7D 7H 9C").saying(a, "7s").giving(b, "7D 7H")
        assertEquals(listOf("0", "0"), given.points())

        val kept = given.saying(a, "Keep")
        kept.assertPile("KC", Fs.hand(a))
        assertEquals(listOf("4", "0"), kept.points())
    }

    @Test
    fun aSeatWhoseDrawCanBeCalledLaysNoSetUntilItCannot() {
        val fished = game("7C 7S 7D KC", "9C QC", deck = "2C 3C 4C 5C 7H").saying(a, "7s").fishing()

        val told = fished.saying(a, "I drew a 7")
        assertEquals(listOf("0", "0"), told.points())
        assertEquals(listOf("4", "0"), told.calling(b, "draw").points())

        val hidden = fished.saying(a, "I didn't")
        assertEquals(listOf("0", "0"), hidden.points())
        assertEquals("before they can be asked for", listOf("4", "0"), hidden.saying(b, "7s").points())
    }

    @Test
    fun theGameEndsWhenASetThatWaitedLeavesAHandEmpty() {
        val hidden = game("7C 7S 7D", "9C QC", deck = "2C 7H").saying(a, "7s").fishing().saying(a, "I didn't")

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Fs.outcome(hidden.saying(b, "kings")))
    }

    @Test
    fun aTableCanHaveSetsOfTwo() {
        assertEquals(listOf("2", "0"), game("7C 7S KC", "7D 9C", rules = Rules.DEFAULT.with(Fs.setOption, 2)).points())
    }

    @Test
    fun aTableCanLayItsOwnSets() {
        val held = game("7C 7S 7D 7H KC", "9C", rules = layingOwn)
        assertEquals(listOf("0", "0"), held.points())

        val laid = held.making(a, CardMove.Play(Fs.hand(a), listOf(0, 1, 2, 3), Fs.sets(a)))
        assertEquals(listOf("4", "0"), laid.points())
        laid.assertTurn(a)
    }

    @Test
    fun setsStillHeldAtTheEndAreLaid() {
        val over = game("7C 7S 7D KC", "7H", rules = layingOwn).saying(a, "7s").giving(b, "7H").saying(a, "Keep")

        assertNotNull(Fs.outcome(over))
        assertEquals(listOf("4", "0"), over.points())
    }

    @Test
    fun aTableThatLaysItsOwnSetsAlsoWaitsOnADraw() {
        val claimed = game("7C 7S 7D", "9C QC", deck = "2C 7H", rules = layingOwn).saying(a, "kings").fishing().saying(a, "I drew a king")

        assertEquals(emptyList<CardMove>(), Fs.legalMoves(claimed, a).filterIsInstance<CardMove.Play>())
    }

    @Test
    fun onceTheDeckRunsOutEachCardDueIsHalfAPoint() {
        val called = three(deck = "2C").asking(b, "9s").calling(b, "ask")
        called.assertPile("7D 7H 9C 2C", Fs.hand(b))
        assertEquals(listOf("0", "½", "0"), called.points())

        assertEquals(listOf("1", "0", "0"), three(deck = "").asking(b, "7s").saying(b, "Go fish").calling(a, "answer").points())
    }

    @Test
    fun aBonusIsToldApartFromWhatIsLaid() {
        val dealt = game("7C 7S 7D 7H KC", "9C QC", deck = "")
        assertEquals(listOf(Fact("Points", "4", setOf(a)), Fact("Points", "0", setOf(b))), Fs.facts(dealt.saying(a, "kings"), b))

        val fished = dealt.saying(a, "kings").fishing()
        assertEquals(listOf(Fact("Points", "4½", setOf(a)), Fact("4 + ½ bonus", seats = setOf(a)), Fact("Points", "0", setOf(b))), Fs.facts(fished, b))
    }

    @Test
    fun goingFishingWithNoDeckIsHalfAPointUnlessTheTableSaysNot() {
        fun fished(rules: Rules) = game("7C KC", "9C", deck = "", rules = rules).saying(a, "7s").fishing()

        fished(Rules.DEFAULT).assertTurn(b)
        assertEquals(listOf("½", "0"), fished(Rules.DEFAULT).points())
        assertEquals(listOf("0", "0"), fished(Rules.DEFAULT.with(Fs.fishingScores, false)).points())
    }

    @Test
    fun theGameEndsWhenAnyHandIsEmptyForGood() {
        val given = game("7C KC", "7D").saying(a, "7s").giving(b, "7D")

        assertNull(Fs.outcome(given))
        assertNull(Fs.outcome(given.calling(a, "answer")))
        assertNotNull(Fs.outcome(given.saying(a, "Keep")))
    }

    @Test
    fun theMostPointsWin() {
        val won = game("7C 7S 7D", "7H 9C").saying(a, "7s").giving(b, "7H").saying(a, "Keep")

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Fs.outcome(won))
        assertEquals(emptyList<CardMove>(), seats(2).flatMap { Fs.legalMoves(won, it) })
    }
}
