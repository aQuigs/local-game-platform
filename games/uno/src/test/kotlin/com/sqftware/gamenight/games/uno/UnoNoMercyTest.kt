package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.scanOf
import com.sqftware.gamenight.games.uno.UnoNoMercy.deck
import com.sqftware.gamenight.games.uno.UnoNoMercy.discard
import com.sqftware.gamenight.games.uno.UnoNoMercy.hand
import com.sqftware.gamenight.games.uno.UnoNoMercy.turnedUp
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnoNoMercyContractTest : UnoGameContract(UnoNoMercy) {
    /** Mostly holds back what makes others draw: that comes to more cards than are in the deck, so without the mercy rule hands would hardly ever run out. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val mild = snapshot.moves.filterIsInstance<Move.Play>().filter { play ->
            val card = snapshot.view.pile(play.from)?.pieces?.get(play.positions.single()) as ColorCard

            card.draws == 0 && card.sign != CardSign.WILD_ROULETTE
        }

        return mild.takeIf { random.nextInt(8) > 0 }?.randomOrNull(random) ?: super.choose(snapshot, random)
    }

    @Test
    fun everyWildIsPicturedInEachColorItCanBeNamed() {
        val scans = UnoNoMercy.cards.filter { it.color == null }.distinct().flatMap { wild -> CardColor.entries.map { UnoNoMercy.playedWith.scanOf(wild.copy(color = it))!! } }

        assertEquals(emptyList<Any>(), scans.filter { javaClass.getResource("/${it.set.picture(it.card)}") == null })
    }
}

class UnoNoMercyTest : UnoGameTest(UnoNoMercy) {
    /** One step at a time, so that each can be looked at. */
    override fun UnoState.making(seat: Seat, move: Move) = UnoNoMercy.play(this, seat, move)

    private fun UnoState.onward() = checkNotNull(UnoNoMercy.onward(this))

    private val toPoints = Rules.DEFAULT.with(UnoNoMercy.target, 500)

    private fun UnoState.isShown(pile: PileId) = UnoNoMercy.view(this, a).piles.any { it.id == pile }

    /** So many cards that fit nothing here. */
    private fun junk(count: Int) = List(count) { "Y${it % 5}" }.joinToString(" ")

    @Test
    fun theDeckHas168Cards() {
        val signs = mapOf(
            CardSign.NUMBER to 80, CardSign.PLUS to 20, CardSign.SKIP to 12, CardSign.SKIP_ALL to 8, CardSign.REVERSE to 12, CardSign.DISCARD_ALL to 12,
            CardSign.WILD_REVERSE_DRAW to 8, CardSign.WILD_ROULETTE to 8, CardSign.WILD_DRAW to 8,
        )

        assertEquals(signs, UnoNoMercy.cards.groupingBy { it.sign }.eachCount())
        assertEquals(mapOf(2 to 12, 4 to 8, 6 to 4, 10 to 4), UnoNoMercy.cards.filter { it.sign == CardSign.PLUS || it.sign == CardSign.WILD_DRAW }.groupingBy { it.number }.eachCount())
    }

    @Test
    fun aSeatDrawsUntilItPlays() {
        val drew = game("B6 B7 B8", "R2 R3", deck = "G2 R9 G1").saying("Draw")
        assertEquals(a to listOf("Draw"), drew.turn to drew.words())

        assertEquals(cards("R9") to listOf("Draw"), drew.saying("Draw").run { playable() to words() })
    }

    @Test
    fun aDrawCardIsAnsweredByAnyThatDrawsAsMuchOrMore() {
        val hit = game("R+4 B1 B2", "B+2 G+4 WR4 W6 R3", "W10 G+2 R7").playing("R+4")
        assertEquals(cards("G+4 WR4 W6") to listOf("Draw (4 to go)"), hit.playable() to hit.words())
        assertTrue(Fact("+4", seats = setOf(b)) in UnoNoMercy.facts(hit, a))

        val ten = hit.playing("W6").saying("Blue")
        assertEquals(c to (cards("W10") to listOf("Draw (10 to go)")), ten.turn to (ten.playable() to ten.words()))
        ten.assertTold("has to draw 10", c)

        val twenty = ten.playing("W10").saying("Red")
        assertEquals("a wild +10 is only answered by its like", emptyList<ColorCard>() to listOf("Draw (20 to go)"), twenty.playable() to twenty.words())
    }

    @Test
    fun aWildReverseDrawHitsWhoeverIsNextTheOtherWay() {
        val hit = game("WR4 B1 B2", "R2 R3 R4", "R6 R7 R8").playing("WR4").saying("Blue")
        assertEquals(c to false, hit.turn to hit.clockwise)
        hit.assertTold("has to draw 4", c)

        assertEquals(b, hit.drawing(4, c).turn)
    }

    @Test
    fun withTwoItsOwnPlayerDrawsUnlessThatIsStacked() {
        val hit = game("WR4 B+4 B2 B3", "R2 R3 W6").playing("WR4").saying("Blue")
        assertEquals(a to (cards("B+4") to listOf("Draw (4 to go)")), hit.turn to (hit.playable() to hit.words()))
        assertEquals(b to 7, hit.drawing(4, a).run { turn to held(a).size })

        val back = hit.playing("B+4")
        assertEquals(b to listOf("Draw (8 to go)"), back.turn to back.words())
    }

    @Test
    fun skipEveryoneGivesItsPlayerAnotherTurn() {
        val again = game("RA R1 B2", "R2 R3", "R6 R7").playing("RA")

        assertEquals(a to cards("R1"), again.turn to again.playable())
        again.assertTold("skips everyone", a)
    }

    @Test
    fun discardAllTakesTheRestOfItsColorAlongUnderIt() {
        val laid = game("R1 RD B2 RS B3", "R2 R3", "R6 R7").playing("RD")
        assertEquals("one is seen to go first", cards("R1 B2 RS B3"), laid.held(a))
        laid.assertTold("discards every red card", a)

        val swept = laid.onward()
        assertEquals(cards("B2 B3") to cards("R5 R1 RS RD"), swept.held(a) to swept.table[discard])
        assertEquals(b, swept.turn)
        assertNull(swept.silent)

        assertEquals("with none of its color", b, game("RD B2 B3", "R2 R3").playing("RD").turn)
    }

    @Test
    fun discardAllCanLeaveOneCardOrNone() {
        val start = game("R1 RD B2", "R2 R3", "R6 R7")
        assertTrue("Uno!" in start.words())
        assertEquals(a, start.playing("RD").onward().silent)
        assertNull(start.saying("Uno!").playing("RD").onward().silent)

        val out = game("R1 RD R2", "R2 R3").playing("RD").onward()
        out.assertTold("is out of cards!", a, Sound.CHEER)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), UnoNoMercy.outcome(out.onward()))
    }

    @Test
    fun rouletteTurnsCardsUpUntilOneOfTheColorTheNextSeatNamesComes() {
        val called = game("W? B1 B2", "R2 R3", "R6 R7", deck = "G1 B4 W6 Y1").playing("W?")
        assertEquals(b to listOf("Red", "Yellow", "Green", "Blue"), called.turn to called.words())
        assertEquals(listOf("", "Draw until…", ""), seats(3).map { UnoNoMercy.view(called, it).ask })
        assertFalse(called.isShown(turnedUp))

        val one = called.saying("Blue").saying("Turn one over")
        assertEquals(b to listOf("Turn one over"), one.turn to one.words())
        assertTrue(one.isShown(turnedUp))
        one.assertTold("turns over a yellow 1", b)

        val all = one.saying("Turn one over").saying("Turn one over")
        assertEquals("a wild is no blue", cards("Y1 W6 B4"), all.table[turnedUp])

        val took = all.onward()
        assertEquals(cards("R2 R3 Y1 W6 B4") to c, took.held(b) to took.turn)
        assertEquals("play goes on in that color", Fact("Blue"), UnoNoMercy.facts(took, a).first())
        took.assertTold("takes those 3 cards", b)

        called.saying("Yellow").saying("Turn one over").onward().assertTold("takes that card", b)
    }

    @Test
    fun aSeatWithTwentyFiveCardsIsOutAndTheRestIsForgotten() {
        val hit = game("W10 B1 B2", junk(20), "B6 R7", deck = "$eight $eight").playing("W10").saying("Blue")
        val full = hit.drawing(10, b, cards = 5)
        assertNull("not with one less", UnoNoMercy.onward(hit.drawing(10, b, cards = 4)))

        val out = full.onward()
        out.assertTold("has 25 cards and is out!", b, Sound.BUST)
        assertEquals("under the discards until they are shuffled in", listOf(0, 27) to card("W10"), listOf(hand(b), discard).map { out.table[it].size } to out.table[discard].last())
        assertFalse(out.isShown(hand(b)))
        assertEquals(c to setOf(a, c), out.turn to out.contenders.stillIn)
        assertTrue(Fact("Out", seats = setOf(b)) in UnoNoMercy.facts(out, a))
        assertEquals("nothing is left to draw", emptyList<Move>(), out.moves(b))
        assertEquals("and turns go past it", a, out.playing("B6").turn)
    }

    @Test
    fun itIsOutWhileItLooksForACardToPlayToo() {
        val out = game(junk(24), "R2 R3", "R6 R7").saying("Draw").onward()

        assertEquals(b to setOf(b, c), out.turn to out.contenders.stillIn)
    }

    @Test
    fun rouletteStopsAtTwentyFive() {
        val hit = game("W? B1 B2", junk(23), "R6 R7").playing("W?").saying("Blue").saying("Turn one over").saying("Turn one over")
        val out = hit.onward().onward()

        assertEquals(c to setOf(a, c), out.turn to out.contenders.stillIn)
    }

    @Test
    fun withoutTheMercyRuleAHandGoesOnGrowing() {
        val endless = Rules.DEFAULT.with(UnoNoMercy.mercy, false)
        val drew = game("W10 B1 B2", junk(20), "B6 R7", deck = "$eight $eight", rules = endless).playing("W10").saying("Blue").drawing(10, b)
        assertEquals(30 to c, drew.held(b).size to drew.turn)
        assertNull(UnoNoMercy.onward(drew))

        val turning = game("W? B1 B2", junk(24), "R6 R7", rules = endless).playing("W?").saying("Blue").saying("Turn one over").saying("Turn one over")
        assertNull(UnoNoMercy.onward(turning))
        assertEquals(listOf("Turn one over"), turning.words())
    }

    @Test
    fun theLastSeatLeftWins() {
        val out = game("W10 B1 B2", junk(24)).playing("W10").saying("Blue").drawing(10, b, cards = 1).onward()
        assertEquals(a, out.turn)

        val won = out.onward()
        won.copy(rules = toPoints).assertTold("is the last one left and scores 250", a)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), UnoNoMercy.outcome(won))
    }

    @Test
    fun aSeatThatIsOutPlacesBehindThoseStillInAndIsWorth250() {
        val out = game("W10 R1", junk(24), "R6 R7", "R8 R9", rules = toPoints).playing("W10").saying("Uno!").saying("Red").drawing(10, b, cards = 1).onward()
        val won = out.playing("R6").playing("R8").playing("R1").onward()

        won.assertTold("goes out and scores ${7 + 9 + 250}", a)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(c), setOf(Seat(3)), setOf(b))), UnoNoMercy.outcome(won.copy(rules = Rules.DEFAULT)))
        assertEquals("everyone is dealt in again", seats(4).toSet(), won.saying("Next hand", b).contenders.stillIn)
    }

    @Test
    fun theCardsOfWhoeverIsOutAreShuffledIn() {
        val out = game("W10 B1 B2", junk(24), "R6 R7", deck = "G1").playing("W10").saying("Blue").drawing(10, b, cards = 1).onward()
        val shuffled = out.onward()

        assertEquals(26 to cards("W10"), shuffled.table[deck].size to shuffled.table[discard])
    }

    @Test
    fun aSevenSwapsHandsAndAZeroPassesThemPastWhoeverIsOut() {
        val three = without("R0 R7 B1", "R2 R3", "R6 R8 R9")

        val passed = three.playing("R0").onward()
        assertEquals(listOf(cards("R6 R8 R9"), emptyList(), cards("R7 B1"), cards("R2 R3")), seats(4).map { passed.held(it) })
        assertEquals(listOf(c, Seat(3)).map { Move.Take(hand(it), hand(a)) }, three.playing("R7").moves())
    }

    /** A game that seat b has already been put out of. */
    private fun without(vararg hands: String) = game(hands[0], "", *hands.drop(1).toTypedArray()).run { copy(contenders = contenders.without(setOf(Seat(1)))) }

    @Test
    fun turnsGoPastWhoeverIsOutEitherWay() {
        val d = Seat(3)
        val hands = arrayOf("RS RR R1 R2 WR4 B1", "R3 R4", "R6 R8")

        assertEquals("a skip", d, without(*hands).playing("RS").turn)
        assertEquals("a reverse", d, without(*hands).playing("RR").turn)
        assertEquals("the other way", d, without(*hands).copy(clockwise = false).playing("R1").turn)
        assertEquals("a wild reverse", d, without(*hands).playing("WR4").saying("Red").turn)
        assertEquals("on to c after d", c, without(*hands).copy(turn = d, clockwise = false).playing("R6").turn)
    }

    @Test
    fun theLastTwoOfMorePlayAsTwoDo() {
        val hands = arrayOf("RR R7 WR4 B1", "R3 R4")

        assertEquals("a reverse is a skip", a, without(*hands).playing("RR").turn)
        assertEquals("a wild reverse hits its player", a to listOf("Draw (4 to go)"), without(*hands).playing("WR4").saying("Blue").run { turn to words() })
        assertEquals("a 7 swaps with the other", cards("R3 R4"), without(*hands).playing("R7").onward().held(a))
    }

    @Test
    fun aSeatCanBeCaughtOnlyUntilTheNextOneNamesTheColorOfARoulette() {
        val laid = game("W? B1", "R2 R3", "R6 R7").playing("W?")
        assertEquals(a, laid.silent)

        assertNull(laid.saying("Blue").silent)
    }

    @Test
    fun aSeatThatGoesOnAndDrawsHasToSayUnoAgain() {
        val drew = game("RA B1", "R2 R3", "R6 R7", deck = "G1 R9").playing("RA").saying("Uno!").saying("Draw")

        assertEquals(cards("R9") to listOf("Uno!", "Draw"), drew.playable() to drew.words())
        assertEquals(a, drew.playing("R9").silent)
    }

    @Test
    fun rouletteStopsOnceThereIsNothingLeftToTurnOver() {
        val turned = game("W? B1 B2", "R2 R3", "R6 R7", deck = "G1", pile = "R5").playing("W?").saying("Blue").saying("Turn one over")
        assertEquals("the red 5 is shuffled in", cards("R5"), turned.onward().table[deck])

        val all = turned.onward().saying("Turn one over").onward()
        assertEquals(cards("R2 R3 G1 R5") to c, all.held(b) to all.turn)
    }

    @Test
    fun aLastCardThatPutsTheNextSeatOutIsWorthThatToo() {
        val won = game("W10", junk(20), "R6 R7", deck = "$eight $eight", rules = toPoints).playing("W10").onward().onward()

        won.assertTold("goes out and scores ${6 + 7 + 250}", a)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(c), setOf(b))), UnoNoMercy.outcome(won.copy(rules = Rules.DEFAULT)))
    }

    @Test
    fun goingOutOnADrawCardStillHitsTheNextSeatButNeverItsPlayer() {
        assertEquals(12, game("W10", "R2 R3", "R6", deck = "$eight $eight").playing("W10").held(b).size)
        assertEquals("the other way", listOf(2, 5), game("WR4", "R2 R3", "R6").playing("WR4").run { listOf(b, c).map { held(it).size } })
        assertEquals("nobody, with two", listOf(0, 2), game("WR4", "R2 R3").playing("WR4").run { listOf(a, b).map { held(it).size } })
    }
}
