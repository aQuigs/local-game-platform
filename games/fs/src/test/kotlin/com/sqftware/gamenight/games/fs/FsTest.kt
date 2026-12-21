package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FsContractTest : DeckGameContract<FsState, Piece>(Fs) {
    override fun pack(players: Int, rules: Rules) = rules.pack.cards

    /** One that plays at random gives all it is asked for or nothing, where this one also gives some. */
    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))
}

class FsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** The deck is written bottom first, so the last card written is drawn first. */
    private fun game(vararg hands: String, deck: String = "2C 3C 4C 5C", rules: Rules = Rules.DEFAULT) = Fs.deal(hands.map(::cards), cards(deck), rules)

    private fun three(deck: String = "2C 3C 4C 5C") = game("7C KC", "7D 7H 9C", "QC JC", deck = deck)

    private fun FsState.making(seat: Seat, move: Move) = Fs.making(this, seat, move)

    private fun FsState.saying(seat: Seat, word: String) = making(seat, Move.Say(word))

    /** [what] is the ask, the answer or the draw. */
    private fun FsState.calls(seat: Seat, what: String) = saying(seat, "FS on the $what")

    /** As it is once everyone has given and drawn what they are to by it, too. */
    private fun FsState.calling(seat: Seat, what: String) = generateSequence(calls(seat, what)) { it.settled() }.last()

    private fun FsState.settled() = settling?.dues?.first()?.let { making(it.seat, Fs.legalMoves(this, it.seat).first()) }

    private fun FsState.allWords() = seats(players).associateWith { words(it) }.filterValues { it.isNotEmpty() }

    private fun askOf(other: Seat) = Move.Take(Fs.hand(other), Fs.hand(a))

    /** [a] asks, at a table of three. */
    private fun FsState.asking(other: Seat, ranks: String) = saying(a, ranks).making(a, askOf(other))

    private fun FsState.giving(seat: Seat, text: String): FsState {
        val offer = Fs.legalMoves(this, seat).filterIsInstance<Move.Play>().single()

        return making(seat, offer.copy(positions = cards(text).map { table[Fs.hand(seat)].indexOf(it) }))
    }

    private fun FsState.setsToLay(seat: Seat) = Fs.legalMoves(this, seat).filterIsInstance<Move.Play>().filter { it.to == Fs.sets(seat) }

    /** [seat] plays the cards that [text] names onto [to], all at once. */
    private fun FsState.playing(seat: Seat, text: String, to: PileId) =
        making(seat, Fs.legalMoves(this, seat).filterIsInstance<Move.Play>().single { it.to == to && it.positions == table[it.from].positionsOf(cards(text)) })

    private fun FsState.laying(seat: Seat, text: String) = playing(seat, text, Fs.sets(seat))

    /** [a] takes [b]'s word that it has none, and draws. */
    private fun FsState.fishing() = saying(b, "Go fish").saying(a, "Go fish")

    /** [a], who has a king, asks [b] for kings in vain and draws. */
    private fun fishedForKings(deck: String = "2C 3C 4C 5C") = three(deck).asking(b, "kings").fishing()

    private fun FsState.asksOffered() = Fs.legalMoves(this, a).filterIsInstance<Move.Take>()

    private fun FsState.words(seat: Seat) = Fs.legalMoves(this, seat).filterIsInstance<Move.Say>().map { it.word }

    private fun FsState.maySay(word: String) = seats(players).filter { word in words(it) }

    private fun FsState.mayCall(what: String) = maySay("FS on the $what")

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
        assertEquals(listOf("FS on the ask", "Go fish"), game("7C", "9C").saying(a, "7s").words(b))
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
    fun whatACallTakesIsGivenAndThenWhatItPaysIsDrawnEachByItsPlayer() {
        val caught = three().asking(b, "7s").giving(b, "7D").calls(a, "answer")
        caught.assertPile("7H 9C", Fs.hand(b))
        assertEquals(mapOf(b to listOf("Give a 7")), caught.allWords())
        assertEquals(mapOf(a to listOf("Draw 1 card")), checkNotNull(caught.settled()).allWords())

        val wrong = three().asking(b, "7s").giving(b, "7D 7H").calls(a, "answer")
        wrong.assertPile("9C", Fs.hand(b))
        assertEquals(mapOf(a to listOf("Give two 7s")), wrong.allWords())
        assertEquals(mapOf(b to listOf("Draw 2 cards")), checkNotNull(wrong.settled()).allWords())

        val denied = fishedForKings(deck = "2C KD").saying(a, "I didn't").calls(c, "draw")
        assertEquals(mapOf(a to listOf("Give a king")), denied.allWords())
    }

    @Test
    fun aDrawThatACallPaysComesBeforeTheAskIsAnswered() {
        val called = fishedForKings(deck = "2C 3C KD").saying(a, "I drew a king").asking(b, "7s").calls(c, "draw")

        assertEquals(mapOf(a to listOf("Draw 2 cards")), called.allWords())
        assertEquals(List(3) { Notice("told the truth and draws two", a) }, seats(3).map { Fs.notice(called, it) })
        assertEquals(Notice("asks you for 7s", a), Fs.notice(checkNotNull(called.settled()), b))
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

        assertEquals(emptyList<Seat>(), denied.saying(b, "9s").making(b, Move.Take(Fs.hand(c), Fs.hand(b))).mayCall("draw"))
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
    fun aSetIsLaidOnlyWhenItsSeatSaysAtAPointACard() {
        val held = game("7C 7S 7D 7H KC", "9C")
        assertEquals(listOf("0", "0"), held.points())

        val laid = held.laying(a, "7C 7S 7D 7H")
        laid.assertPile("KC", Fs.hand(a))
        assertEquals(listOf("4", "0"), laid.points())
        assertEquals(Notice("lays down a set of 7s", a), Fs.notice(laid, b))
        laid.assertTurn(a)
        assertEquals(emptyList<Move>(), laid.setsToLay(a))
    }

    @Test
    fun aSetIsLaidOnlyOnItsSeatsTurnAndOnceItCannotBeTakenBack() {
        val given = game("7C 7S KC", "7D 7H 9C 9D 9H 9S").saying(a, "7s").giving(b, "7D 7H")

        assertEquals(0, given.setsToLay(a).size)
        assertEquals(1, given.saying(a, "Keep").setsToLay(a).size)
        assertEquals(0, given.saying(a, "Keep").setsToLay(b).size)
    }

    @Test
    fun aSeatThatHasChosenWhatToAskForMayStillLayASet() {
        val laid = game("7C 7S 7D 7H KC", "9C", "QC").saying(a, "kings").laying(a, "7C 7S 7D 7H")

        assertEquals(listOf(askOf(b), askOf(c)), laid.asksOffered())
    }

    @Test
    fun aSetMayBeLaidOnceItsSeatHasFished() {
        val fished = game("7C 7S 7D KC", "9C QC", deck = "2C 7H").saying(a, "kings").fishing()
        val laid = fished.laying(a, "7C 7S 7D 7H")
        assertEquals(listOf("4", "0"), laid.points())
        assertEquals(Notice("drew 7♥", a), Fs.notice(laid, a))
        laid.saying(a, "I didn't").assertTurn(b)
        laid.saying(a, "I drew a king").calling(b, "draw").assertTurn(b)
    }

    @Test
    fun aSeatThatHasLaidWhatItFishedForCannotDenyIt() {
        val laid = game("7C 7S 7D KC", "9C QC", deck = "2C 7H").saying(a, "7s").fishing().laying(a, "7C 7S 7D 7H")

        assertEquals(listOf("I drew a 7"), laid.words(a))
        laid.saying(a, "I drew a 7").assertTurn(a)
    }

    @Test
    fun aSetMayBeLaidWhileItsSeatsDrawCanBeCalled() {
        val claimed = game("7C 7S 7D 7H KC", "9C QC").saying(a, "kings").fishing().saying(a, "I drew a king").laying(a, "7C 7S 7D 7H")

        assertEquals(listOf(b), claimed.mayCall("draw"))
        assertEquals(Notice("says they drew a king", a), Fs.notice(claimed, b))
        assertEquals(listOf("4", "0"), claimed.calling(b, "draw").points())
    }

    @Test
    fun setsStillHeldAtTheEndScoreNothing() {
        val over = game("7C 7S 7D 7H KC", "KD").saying(a, "kings").giving(b, "KD").saying(a, "Keep")

        assertEquals(listOf("0", "0"), over.points())
        assertEquals(outcomeOf(listOf(setOf(a, b))), Fs.outcome(over))
    }

    private fun FsState.assertOnlyLayingSevensIsLeft(seat: Seat) {
        assertNull(Fs.outcome(this))
        assertEquals(1, seats(players).sumOf { Fs.legalMoves(this, it).size })

        val over = laying(seat, "7C 7S 7D 7H")
        assertEquals("4", over.points()[seat.index])
        assertNotNull(Fs.outcome(over))
    }

    @Test
    fun aSetMadeWithTheLastOfAnothersCardsIsLaidBeforeTheGameEnds() {
        val asked = game("7C 7S 7D 9C 9S 9D 9H", "7H", deck = "2C KC").saying(a, "7s")

        asked.giving(b, "7H").saying(a, "Keep").assertOnlyLayingSevensIsLeft(a)
        asked.saying(b, "Go fish").calling(a, "answer").assertOnlyLayingSevensIsLeft(a)
    }

    @Test
    fun aSetMadeWithTheLastCardThatACallWinsIsLaidBeforeTheGameEnds() {
        val hidden = game("9C 9S 9D 9H", "7C 7S 7D 2D", deck = "2C 7H").saying(a, "7s").fishing().laying(a, "9C 9S 9D 9H").saying(a, "I didn't")

        hidden.calling(b, "draw").assertOnlyLayingSevensIsLeft(b)
    }

    @Test
    fun theLastOfAnothersCardsLayNoSetTheyDoNotComplete() {
        val pairs = Rules.DEFAULT.with(Fs.setOption, 2)

        assertNotNull(Fs.outcome(game("7C 7S KC", "7D", rules = pairs).saying(a, "7s").giving(b, "7D").saying(a, "Keep")))

        val one = game("7C 7S KC", "7D 7H", rules = pairs).saying(a, "7s").giving(b, "7D 7H").saying(a, "Keep").laying(a, "7C 7D")
        assertNotNull(Fs.outcome(one))
        assertEquals(listOf("2", "0"), one.points())
    }

    @Test
    fun aTableCanHaveSetsOfTwo() {
        val three = game("7C 7S 7D KC", "9C", rules = Rules.DEFAULT.with(Fs.setOption, 2))
        assertEquals(3, three.setsToLay(a).size)

        val laid = three.laying(a, "7C 7D")
        laid.assertPile("7S KC", Fs.hand(a))
        assertEquals(listOf("2", "0"), laid.points())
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
        val laid = game("7C 7S 7D 7H KC", "9C QC", deck = "").laying(a, "7C 7S 7D 7H")
        assertEquals(listOf(Fact("Points", "4", setOf(a)), Fact("Points", "0", setOf(b))), Fs.facts(laid, b))

        val fished = laid.saying(a, "kings").fishing()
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
        val won = game("7C 7S 7D", "7H 9C").saying(a, "7s").giving(b, "7H").saying(a, "Keep").laying(a, "7C 7S 7D 7H")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Fs.outcome(won))
        assertEquals(emptyList<Move>(), seats(2).flatMap { Fs.legalMoves(won, it) })
    }

    private val withProperties = Rules.DEFAULT.with(Fs.properties, true)

    private fun deeds(vararg properties: Property) = properties.map(::Deed)

    private fun ofProperties() = Fs.deal(
        listOf(deeds(Property.READING, Property.BALTIC), deeds(Property.VERMONT, Property.STATES), deeds(Property.INDIANA)),
        deeds(Property.VENTNOR, Property.PACIFIC, Property.SHORT_LINE),
        withProperties,
    ).copy(slippery = Deed.all.toSet())

    /** [a] has asked for railroads in vain and drawn one. */
    private fun drewShortLine() = ofProperties().asking(b, "railroads").fishing()

    private fun FsState.saw(seat: Seat) = Fs.facts(this, seat).filter { it.label == "You saw" }

    @Test
    fun propertiesAreAskedForByTheirGroupsAndASetIsAllThereAreOfOne() {
        val held = Fs.deal(listOf(deeds(Property.PARK_PLACE, Property.BOARDWALK, Property.READING, Property.SHORT_LINE), deeds(Property.BALTIC)), rules = withProperties)
        assertEquals(DeedGroup.entries.map { it.plural }, held.words(a))

        val laid = held.making(a, held.setsToLay(a).single())
        assertEquals(deeds(Property.PARK_PLACE, Property.BOARDWALK), laid.table[Fs.sets(a)])
        assertEquals(Notice("lays down a set of dark blues", a), Fs.notice(laid, b))
        assertEquals(listOf("2", "0"), laid.points())
    }

    @Test
    fun onlyTheFirstToPeekAtADrawThatIsNotHiddenSeesIt() {
        val peeked = drewShortLine().saying(c, "Peek at it")

        assertEquals(listOf(Fact("You saw", "Short Line", setOf(a))), peeked.saw(c))
        assertEquals(emptyList<Fact>(), peeked.saw(a) + peeked.saw(b))
        assertEquals(Notice("peeks at what was drawn", c), Fs.notice(peeked, b))
        assertEquals(Notice("drew Short Line, and someone peeked", a), Fs.notice(peeked, a))
        assertEquals(emptyList<Seat>(), peeked.maySay("Peek at it") + peeked.maySay("Hide it"))
        assertEquals(1, peeked.saying(a, "I drew a railroad").asking(b, "browns").saw(c).size)
    }

    @Test
    fun aDrawIsHiddenWithoutTheOthersKnowingAndOneWhoPeeksTooLatePaysForIt() {
        val drew = drewShortLine()
        val hidden = drew.saying(a, "Hide it")
        for (other in listOf(b, c)) {
            assertEquals(Fs.view(drew, other), Fs.view(hidden, other))
            assertEquals(drew.words(other), hidden.words(other))
        }

        val peeked = hidden.saying(b, "Peek at it")
        assertEquals(emptyList<Fact>(), peeked.saw(b))
        assertEquals(Notice("hid it in time and draws one", a), Fs.notice(peeked, b))
        assertEquals(deeds(Property.READING, Property.BALTIC, Property.SHORT_LINE, Property.PACIFIC), peeked.table[Fs.hand(a)])
        assertEquals("what that drew is safe", emptyList<Seat>(), peeked.maySay("Peek at it"))

        val told = hidden.saying(a, "I didn't").saying(b, "Peek at it")
        assertEquals(Notice("says they didn't draw a railroad, hid it in time and draws one", a), Fs.notice(told, c))
    }

    @Test
    fun whatWasSeenIsForgottenOnceItsSeatMayHaveGivenIt() {
        val peeked = drewShortLine().saying(c, "Peek at it").saying(a, "I didn't").saying(b, "railroads").making(b, Move.Take(Fs.hand(a), Fs.hand(b)))
        assertEquals(1, peeked.saying(a, "Go fish").saw(c).size)

        val give = Fs.legalMoves(peeked, a).filterIsInstance<Move.Play>().single()
        for (position in give.positions) {
            assertEquals(emptyList<Fact>(), peeked.making(a, give.copy(positions = listOf(position))).saw(c))
        }
    }

    @Test
    fun aDrawCanBePeekedAtUntilTheNextAskOrAnswer() {
        val told = drewShortLine().saying(a, "I drew a railroad")
        assertEquals(listOf(b, c), told.maySay("Peek at it"))
        assertEquals(emptyList<Seat>(), told.asking(b, "browns").maySay("Peek at it"))

        val called = ofProperties().asking(b, "railroads").calling(b, "ask")
        assertEquals(listOf(b, c), called.maySay("Peek at them"))
        assertEquals(emptyList<Seat>(), called.saying(b, "Go fish").maySay("Peek at them"))
        assertEquals("the ask is still on show", Fs.notice(called, b), Fs.notice(called.saying(c, "Peek at them"), b))
    }

    @Test
    fun onlyASlipperyCardIsGlimpsed() {
        val slippery = three().copy(slippery = cards("4C").toSet())

        val missed = slippery.asking(b, "kings").fishing()
        assertEquals(emptyList<Seat>(), missed.maySay("Hide it"))

        val peeked = slippery.asking(b, "9s").calling(b, "ask").saying(c, "Peek at it")
        assertEquals(listOf(Fact("You saw", "4♣", setOf(b))), peeked.saw(c))
    }

    @Test
    fun everyPropertyIsSlipperyAndFewCardsAreWhereDrawsAreHidden() {
        val hiding = Rules.DEFAULT.with(Fs.hiding, true)

        assertEquals(listOf(0, 0), listOf(Rules.DEFAULT, withProperties).map { Fs.start(3, it, seed = 1).slippery.size })
        assertEquals(listOf(5, 28), listOf(hiding, hiding.with(Fs.properties, true)).map { Fs.start(3, it, seed = 1).slippery.size })
        assertEquals("the cards are dealt as ever", Fs.start(3, Rules.DEFAULT, seed = 1).table, Fs.start(3, hiding, seed = 1).table)
    }

    private val playersChoose = Rules.DEFAULT.with(Fs.buriedCards, Fs.PLAYERS_CHOOSE)
    private val atRandom = Rules.DEFAULT.with(Fs.buriedCards, Fs.RANDOM)

    private fun FsState.burying(seat: Seat, text: String) = playing(seat, text, Fs.buried(seat))

    private fun FsState.seen(seat: Seat, pile: PileId) = checkNotNull(Fs.view(this, seat).pile(pile)).pieces

    @Test
    fun withTwoPlayersEachIsDealtTwoMoreToBuryOrElseSomeOfTheDeckIsBuriedAtRandom() {
        fun sizes(rules: Rules) = Fs.settled(Fs.start(2, rules, seed = 1)).table.let { table -> (listOf(Fs.hand(a), Fs.deck, Fs.buried()) intersect table.ids).map { table[it].size } }

        assertEquals(listOf(listOf(9, 34), listOf(7, 14)), listOf(playersChoose, playersChoose.with(Fs.properties, true)).map(::sizes))
        assertEquals(listOf(listOf(7, 33, 5), listOf(5, 15, 3)), listOf(atRandom, atRandom.with(Fs.properties, true)).map(::sizes))

        for (rules in listOf(playersChoose, atRandom)) {
            assertEquals("only with two", Match.start(Fs, 3, Rules.DEFAULT, seed = 1).state, Match.start(Fs, 3, rules, seed = 1).state)
        }
    }

    @Test
    fun bothBuryAtOnceAndOnlyThenIsAnythingAsked() {
        val dealt = Fs.deal(listOf(cards("7C 7D KC"), cards("9C 9D QC")), rules = playersChoose)
        assertEquals(Notice("Bury 2 of your cards"), Fs.notice(dealt, b))
        assertEquals("any two of three", 3, Fs.legalMoves(dealt, a).size)

        val one = dealt.burying(a, "7D KC")
        assertNull(Fs.notice(one, a))
        assertEquals(listOf(b), seats(2).filter { Fs.legalMoves(one, it).isNotEmpty() })

        val buried = one.burying(b, "9D QC")
        buried.assertPile("9D QC", Fs.buried(b))
        assertEquals(Rank.inSuit.map { it.plural }, buried.words(a))
    }

    @Test
    fun nobodySeesWhatIsBuriedEvenTheirOwnUntilTheGameIsOver() {
        val buried = Fs.deal(listOf(cards("7C KC QH"), cards("7D JH 2S")), rules = playersChoose).burying(a, "KC QH").burying(b, "JH 2S")
        assertEquals(listOf(null, null), buried.seen(b, Fs.buried(a)))
        assertEquals(listOf(null, null), buried.seen(b, Fs.buried(b)))

        val over = buried.saying(a, "7s").giving(b, "7D").saying(a, "Keep")
        assertNotNull(Fs.outcome(over))
        assertEquals(cards("KC QH"), over.seen(b, Fs.buried(a)))
    }

    @Test
    fun cardsBuriedAtRandomGoOneAtATimeBeforeAnyoneAsksAndNobodySeesThemUntilTheGameIsOver() {
        val dealt = game("7C KC", "7D", deck = "2C AS 3S 4S 5S 6S", rules = atRandom)
        val first = checkNotNull(Fs.onward(dealt))
        first.assertPile("6S", Fs.buried())
        assertEquals(emptyList<String>(), first.words(a))

        val buried = Fs.settled(first)
        assertEquals(List(5) { null }, buried.seen(a, Fs.buried()))
        buried.assertPile("2C", Fs.deck)

        assertEquals(cards("6S 5S 4S 3S AS"), buried.saying(a, "7s").giving(b, "7D").saying(a, "Keep").seen(b, Fs.buried()))
    }

    @Test
    fun everyKindOfLieIsToldAsItsTellersAndEachCallAsItsCallers() {
        fun say(seat: Seat, word: String) = seat to Move.Say(word)
        fun draw(seat: Seat, cards: String = "2 cards") = seat to Move.Say("Draw $cards", at = listOf(Fs.deck))

        // b is wrong to doubt the ask, and caught keeping back its 7
        val answers = Fs.results(game("7C", "7D"), players = 2, say(a, "7s"), say(b, "FS on the ask"), draw(a), say(b, "Go fish"), say(a, "FS on the answer"), say(b, "Give a 7"), draw(a, "1 card"))

        assertEquals(listOf(0, 1), answers.line("Lies told"))
        assertEquals(listOf(0, 1), answers.line("Times caught"))
        assertEquals(listOf(1, 0), answers.line("FS called right"))
        assertEquals(listOf(0, 1), answers.line("FS called wrong"))

        // a gets away with its ask and is caught on the draw, and b with its ask for 5s
        val drew = say(a, "I drew ${Rank.KING.counted(1)}")
        val give = a to Move.Play(Fs.hand(a), listOf(0), Fs.hand(b), word = "Give")
        val start = game("7C", "7D", deck = "2C 3C 4C 5C")
        val draws = Fs.results(start, players = 2, say(a, "kings"), say(b, "Go fish"), say(a, "Go fish"), drew, say(b, "FS on the draw"), draw(b), say(b, "7s"), give, say(b, "Keep"), say(b, "5s"), give, say(b, "Keep"))

        assertEquals(listOf(2, 1), draws.line("Lies told"))
        assertEquals(listOf(1, 0), draws.line("Times caught"))
        assertEquals(listOf(0, 1), draws.line("FS called right"))
    }
}
