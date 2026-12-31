package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.regicide.Regicide.castle
import com.sqftware.gamenight.games.regicide.Regicide.discards
import com.sqftware.gamenight.games.regicide.Regicide.hand
import com.sqftware.gamenight.games.regicide.Regicide.jesters
import com.sqftware.gamenight.games.regicide.Regicide.played
import com.sqftware.gamenight.games.regicide.Regicide.refilling
import com.sqftware.gamenight.games.regicide.Regicide.tavern
import com.sqftware.gamenight.games.regicide.Regicide.yielding
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegicideContractTest : CardGameContract<RegicideState>(Regicide) {
    override fun pack(players: Int, rules: Rules) = Regicide.pack(players)
}

class RegicideTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** Against [foe], where [tavern] is written in the order that it comes up. */
    private fun game(foe: String, vararg hands: String, tavern: String = "2C 3C 4C 5C 6C 7C 8C 9C", discarded: String = "", castle: String = "KS KH", aside: String = ""): RegicideState {
        val state = Regicide.laidOut(cards("$castle $foe"), cards(tavern).reversed() + cards(discarded).reversed(), hands.map(::cards), cards(aside))

        return state.copy(table = state.table.moveTop(Regicide.tavern, cards(discarded).size, discards))
    }

    private fun RegicideState.move(cards: String, to: PileId) = Regicide.legalMoves(this, turn).filterIsInstance<Move.Play>().single { move -> move.to == to && move.positions.map(hand::get) == cards(cards) }
    private fun RegicideState.plays(cards: String) = Regicide.making(this, turn, move(cards, played))
    private fun RegicideState.covers(cards: String) = Regicide.making(this, turn, move(cards, discards))
    private fun RegicideState.yields() = Regicide.making(this, turn, yielding)
    private fun RegicideState.refills() = Regicide.making(this, turn, refilling)
    private fun RegicideState.may(move: Move) = move in Regicide.legalMoves(this, turn)
    private fun RegicideState.held(seat: Seat) = table[hand(seat)]

    /** Each set of cards that may go to [to]. */
    private fun RegicideState.sets(to: PileId) = Regicide.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.to == to }.map { it.positions.map(hand::get) }.toSet()

    @Test
    fun theFewerPlayTheMoreCardsAndTheFewerJestersTheyGet() {
        val dealt = (1..4).map { Regicide.start(it, Rules.DEFAULT, seed = 3) }

        assertEquals(listOf(8, 7, 6, 5), dealt.map { it.held(a).size })
        assertEquals(listOf(2, 0, 1, 2), dealt.map { state -> state.table.cards.count { it.isJoker } })
        assertEquals("only alone are they set aside", listOf(2, 0, 0, 0), dealt.map { state -> if (jesters in state.table.ids) state.table[jesters].size else 0 })
    }

    @Test
    fun theJacksComeFirstThenTheQueensThenTheKings() {
        val dealt = Regicide.start(2, Rules.DEFAULT, seed = 3)

        assertEquals(List(4) { Rank.JACK } + List(4) { Rank.QUEEN } + List(4) { Rank.KING }, listOf(dealt.foe.rank) + dealt.table[castle].reversed().map { it.rank })
        assertEquals(listOf(10 to 20, 15 to 30, 20 to 40), cards("JC QC KC").map { it.value to it.health })
    }

    @Test
    fun anAttackIsOneCardAnAceWithAnyOtherOrAFewOfANumberThatComeToTen() {
        fun together(hand: String) = game("JC", hand, "9H").sets(played).filter { it.size > 1 }.toSet()

        assertEquals(setOf(cards("AC 7H"), cards("AC KD")), together("AC 7H KD"))
        assertEquals(setOf(cards("AC AD")), together("AC AD"))
        assertEquals(setOf(cards("5C 5D")), together("5C 5D 6H 6S"))
        assertEquals("three 4s come to 12", setOf(cards("4C 4D"), cards("4C 4H"), cards("4D 4H")), together("4C 4D 4H"))
        assertEquals("four 2s come to 8", 6 + 4 + 1, together("2C 2D 2H 2S").size)
        assertEquals("four 3s come to 12", 6 + 4, together("3C 3D 3H 3S").size)
        assertEquals("a Jester goes alone", emptySet<List<Card>>(), together("AC *H"))
    }

    @Test
    fun clubsDealDoubleAndTheEnemyHitsBack() {
        val hit = game("JS", "8C 10H", "9H").plays("8C")

        assertEquals(16, hit.damage)
        assertEquals(Stage.DEFEND, hit.stage)
        assertEquals(a, hit.turn)
        assertEquals(b, hit.covers("10H").turn)
    }

    @Test
    fun heartsPutRandomCardsFromTheDiscardsUnderTheTavern() {
        val before = game("JS", "3H 10D", "9H", discarded = "2S 3S 4S 5S 6S")
        val healed = before.plays("3H")

        assertEquals(2, healed.table[discards].size)
        assertEquals(before.table[tavern], healed.table[tavern].drop(3))
        assertEquals(cards("2S 3S 4S 5S 6S").toSet(), (healed.table[discards] + healed.table[tavern].take(3)).toSet())
        assertEquals("all there are", 0, game("JS", "9H 10D", "9H", discarded = "2S 3S").plays("9H").table[discards].size)
    }

    @Test
    fun nobodySeesWhichDiscardsGoUnderTheTavern() {
        val before = game("JS", "3H 10D", "9H", discarded = "2S 3S 4S 5S 6S")
        val hidden = Regicide.play(before, a, before.move("3H", played))

        assertEquals(List(5) { null }, Regicide.view(hidden, a).pile(discards)?.pieces)
        assertEquals(1, Regicide.view(checkNotNull(Regicide.onward(hidden)), a).pile(discards)?.pieces?.count { it != null })
    }

    @Test
    fun diamondsDrawAroundTheTableFromTheAttackerOnPastFullHands() {
        val drawn = game("JS", "10H 10C 2S 3S", "4D 10S", "2H 3H 4H 5H 6H 7H").copy(turn = b).plays("4D")

        assertEquals("b, a, then b again, as c has six", cards("10S 2C 4C"), drawn.held(b))
        assertEquals(cards("10H 10C 2S 3S 3C 5C"), drawn.held(a))
        assertEquals(6, drawn.held(c).size)
        assertEquals("no more than there are", cards("10S 2C"), game("JS", "10H", "4D 10S", tavern = "2C 3C").copy(turn = b).plays("4D").held(b))
    }

    @Test
    fun spadesTakeOffEveryHitUntilTheEnemyFalls() {
        val first = game("JH", "4S 10D", "3S 8D 2D").plays("4S")
        assertEquals(6, first.threat)

        val second = first.covers("10D").plays("3S")
        assertEquals(3, second.threat)

        val heldOff = game("JH", "10S 2D", "9H").plays("10S")
        assertEquals("a hit of nothing needs no cover", b to Stage.ATTACK, heldOff.turn to heldOff.stage)
        assertEquals(cards("2D"), heldOff.held(a))
    }

    @Test
    fun cardsPlayedTogetherHaveEachPowerForAllTheyComeTo() {
        val hit = game("QH", "3C 3D 3S 9S", "9H").plays("3C 3D 3S")

        assertEquals(18, hit.damage)
        assertEquals(15 - 9, hit.threat)
        assertEquals("nine for two who had one each, but only eight to draw", 1 + 1 + 8, hit.held(a).size + hit.held(b).size)
        assertEquals("one suit twice counts once", 18, game("JH", "8C AC 10D", "9H").plays("8C AC").damage)
    }

    @Test
    fun heartsComeBeforeDiamonds() {
        val hit = game("JS", "AH 6D 10S", "9H", tavern = "", discarded = "2S 3S").plays("AH 6D")

        assertEquals(cards("2S 3S 9H 10S").toSet(), (hit.held(a) + hit.held(b)).toSet())
    }

    @Test
    fun anEnemyIsImmuneToThePowerOfItsOwnSuitButNotToItsDamage() {
        assertEquals(8, game("JC", "8C 10H", "9H").plays("8C").damage)
        assertEquals(10, game("JS", "8S 10H", "9H").plays("8S").threat)
        assertEquals(cards("10H"), game("JD", "8D 10H", "9H").plays("8D").held(a))
        assertEquals(2, game("JH", "8H 10D", "9H", discarded = "2S 3S").plays("8H").table[discards].size)
    }

    @Test
    fun aHitIsCoveredWithNoCardMoreThanItTakes() {
        val hit = game("JH", "2C 3D 4D 6S 10C", "9H").plays("2C")

        assertEquals(setOf(cards("10C"), cards("4D 6S"), cards("3D 10C"), cards("4D 10C"), cards("6S 10C"), cards("3D 4D 6S"), cards("3D 6S 10C"), cards("3D 4D 10C")), hit.sets(discards))
    }

    @Test
    fun allLoseOnceOneCannotCoverAHit() {
        val lost = game("JH", "2C 3D 4D", "9H 10D").plays("2C")

        assertEquals(Stage.LOST, lost.stage)
        assertEquals(drawn(2), Regicide.outcome(lost))
        assertEquals("nothing is left to hide", cards("9H 10D"), Regicide.view(lost, a).pile(hand(b))?.pieces)
    }

    @Test
    fun whoeverDefeatsAnEnemyIsNotHitAndGoesOn() {
        val beaten = game("JH", "10S 2S", "9H", castle = "KS QD").copy(damage = 14).plays("10S")

        assertEquals(a to Stage.ATTACK, beaten.turn to beaten.stage)
        assertEquals(card("QD"), beaten.foe)
        assertEquals("on what was played against it", cards("10S JH"), beaten.table[discards])
        assertEquals(30 to 15, beaten.health to beaten.threat)
    }

    @Test
    fun anEnemyDefeatedExactlyIsTheNextCardToDraw() {
        val beaten = game("JH", "10C 2S", "9H", castle = "KS QD").plays("10C")

        assertEquals(card("JH"), beaten.table[tavern].last())
        assertEquals(cards("10C"), beaten.table[discards])
        assertEquals("and hits for its own value", 10, game("QD", "JH 10S 5H", "9H").plays("JH").damage)
    }

    @Test
    fun aJesterEndsImmunityAndItsPlayerNamesWhoGoesNext() {
        val jesting = game("JS", "*H 2D", "9H", "8S 10H").copy(spades = 4, damage = 4).plays("*H")
        assertEquals(6, jesting.threat)
        assertEquals("may be themselves", listOf(a, b, c).map(Move::Point), Regicide.legalMoves(jesting, a))

        val named = Regicide.making(jesting, a, Move.Point(c))
        assertEquals(c to Stage.ATTACK, named.turn to named.stage)
        assertEquals("fully held off", a, named.plays("8S").turn)
        assertEquals("what clubs dealt before is not doubled", 8, game("JC", "*H 2D", "8H 9H", "2H").copy(damage = 8).plays("*H").damage)
    }

    @Test
    fun oneMayYieldUnlessEveryoneElseJustDid() {
        val first = game("JH", "10C 9C", "10D 9D", "10S 9S")
        assertTrue(first.may(yielding))

        val hit = first.yields()
        assertEquals("still hit", 10 to 0, hit.threat to hit.damage)

        val third = hit.covers("10C").yields().covers("10D")
        assertEquals(c, third.turn)
        assertFalse(third.may(yielding))
        assertTrue("once someone has attacked", third.plays("10S").may(yielding))
    }

    @Test
    fun whoeverCanNeitherAttackNorYieldLosesForAll() {
        val yielded = game("JH", "10C", "").yields().covers("10C")

        assertEquals(Stage.LOST, yielded.stage)
        assertEquals("one with no cards may still yield", Stage.ATTACK, game("JH", "10S 2C", "").copy(yielders = setOf(b)).plays("10S").stage)
    }

    @Test
    fun aloneAJesterGetsANewHandBeforeAnAttackOrAHit() {
        val before = game("JD", "2C 3D", aside = "*H *S")
        assertFalse(before.may(yielding))

        val refilled = before.refills()
        assertEquals("as many as there are, though a diamond would draw none", 8, refilled.held(a).size)
        assertEquals(cards("2C 3D"), refilled.table[discards])
        assertTrue("it is still immune", refilled.isImmune)

        val hit = before.plays("2C")
        assertEquals("what is left can't cover it", listOf(refilling), Regicide.legalMoves(hit, a))
        assertEquals(Stage.DEFEND, hit.refills().stage)
    }

    @Test
    fun aVictoryAloneIsGoldSilverOrBronzeByTheJestersUsed() {
        val last = game("KH", "10C 2C", tavern = "2S 3S 4S 5S 6S 7S 8S 9S 2D 3D 4D 5D 6D 7D 8D 9D", castle = "", aside = "*H *S").copy(damage = 39)
        val won = listOf(last, last.refills(), last.refills().refills()).map { Regicide.making(it, a, Regicide.legalMoves(it, a).first { move -> move is Move.Play }) }

        assertEquals(listOf("Gold", "Silver", "Bronze"), won.map { it.said?.text?.substringBefore(" ") })
    }

    @Test
    fun theLastKingWinsItForAll() {
        val won = game("KH", "10C 2S", "9H", castle = "").copy(damage = 30).plays("10C")

        assertEquals(Stage.WON, won.stage)
        assertEquals(drawn(2), Regicide.outcome(won))
        assertEquals("12 of 12", Regicide.view(won, b).facts.single().value)
    }

    @Test
    fun nobodySeesTheDecksOrMoreThanTheTopOfTheDiscards() {
        val shown = Regicide.view(game("JS", "3H 10D", "9H", discarded = "2S 3S 4S"), a)

        assertEquals(listOf(null, null, card("4S")), shown.pile(discards)?.pieces)
        assertTrue(listOf(castle, tavern, hand(b)).flatMap { shown.pile(it)?.pieces.orEmpty() }.all { it == null })
        assertNull(shown.pile(jesters))
    }

    @Test
    fun theWordsAskOnlyForWhatCanBeDone() {
        assertEquals("Attack, or yield", game("JH", "10C", "9H").ask)
        assertEquals("Yield", game("JH", "", "9H").ask)
        assertEquals("Attack", game("JH", "10C").ask)
        assertEquals("Use a Jester", game("JH", "", aside = "*H *S").ask)
        assertEquals("Use a Jester", game("JH", "2C 3D", aside = "*H *S").plays("2C").ask)
    }

    @Test
    fun theStatsTellWhoDealtAndTookWhat() {
        val start = game("KH", "10C 10D JD", "10H 2S 5D", castle = "").copy(damage = 10)
        val hit = start.plays("10C")
        val next = hit.covers("10D JD")
        val told = Regicide.results(start, 2, a to start.move("10C", played), a to hit.move("10D JD", discards), b to next.move("10H", played))

        assertEquals(listOf(20, 10), told.line("Damage dealt"))
        assertEquals(listOf(20, 0), told.line("Damage taken"))
        assertEquals(listOf(0, 1), told.line("Final blows"))
        assertEquals(listOf(0, 1), told.line("Defeated exactly"))
        assertEquals("1 enemy defeated", told.totals.last().toString())
    }
}
