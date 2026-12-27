package com.sqftware.gamenight.games.canasta

import com.sqftware.gamenight.cards.BookPlay
import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.isWild
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.games.canasta.Canasta.TAKE
import com.sqftware.gamenight.games.canasta.Canasta.alwaysFrozen
import com.sqftware.gamenight.games.canasta.Canasta.canIGoOut
import com.sqftware.gamenight.games.canasta.Canasta.deck
import com.sqftware.gamenight.games.canasta.Canasta.discard
import com.sqftware.gamenight.games.canasta.Canasta.endHand
import com.sqftware.gamenight.games.canasta.Canasta.hand
import com.sqftware.gamenight.games.canasta.Canasta.no
import com.sqftware.gamenight.games.canasta.Canasta.startOver
import com.sqftware.gamenight.games.canasta.Canasta.threes
import com.sqftware.gamenight.games.canasta.Canasta.yes
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.sizes
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanastaContractTest : CardGameContract<CanastaState>(Canasta) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = pack(Canasta.setup(players).packs, jokers = true)

    override fun asOnTable(pile: PileView) = when {
        pile.id == discard -> pile.copy(label = "Discards", sideways = emptySet())
        pile.id.name.startsWith("meld") -> pile.copy(label = "Meld", layout = PileLayout.ROW)
        else -> pile
    }

    /** It keeps two cards until its side has a canasta, or it could not end its turn. */
    override fun choose(snapshot: Snapshot, random: Random): Move =
        BookPlay(Canasta, TAKE, ::Meld) { seat -> if (view.facts.any { it.label == "Canastas" && seat in it.seats && it.value != "0" }) 1 else 2 }.choose(snapshot, random)
}

/** Seat a is in turn. */
class CanastaTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val nines = "9S 9H 9D 9C 9S 9H 9D"
    private val tens = "10S 10H 10D 10C 2C 2D *S"

    /** Seat a's turn, against b alone unless more hands are given, with the melds and red threes laid by a's side and by the next. */
    private fun game(
        vararg hands: String,
        deck: String = "5C 6C 7C 8C 9C 10C",
        pile: String = "",
        melds: List<String> = emptyList(),
        others: List<String> = emptyList(),
        threes: List<String> = emptyList(),
        rules: Rules = Rules.DEFAULT,
    ): CanastaState {
        val all = if (hands.size == 1) listOf(hands[0], "KS KH QD") else hands.toList()

        return Canasta.deal(all.map(::cards), cards(deck), cards(pile), listOf(melds.map(::cards), others.map(::cards)), threes.map(::cards), rules)
    }

    /** Seat a's turn with four players, where one canasta is enough, drawn already and holding [held]. */
    private fun partners(held: String, melds: List<String> = listOf(nines), others: List<String> = emptyList(), threes: List<String> = emptyList()) =
        game(held, "KS", "QD", "4H", melds = melds, others = others, threes = threes).copy(drawn = true)

    private val CanastaState.next get() = books.getValue(teams.first { turn in it }).last()

    private fun CanastaState.meld(rank: Rank) = books.values.flatten().first { id -> table[id].any { it.rank == rank } }

    private fun CanastaState.moves(seat: Seat = turn) = Canasta.legalMoves(this, seat)

    private fun CanastaState.make(move: Move, seat: Seat = turn) = Canasta.making(this, seat, move)

    private fun CanastaState.drawing() = make(moves().first { it is Move.Flip })

    private fun CanastaState.play(text: String, to: PileId, word: String? = null) = Move.Play(hand(turn), table[hand(turn)].positionsOf(cards(text)), to, word = word)

    private fun CanastaState.laying(text: String, to: PileId = next) = make(play(text, to))

    private fun CanastaState.discarding(text: String) = laying(text, discard)

    private fun CanastaState.taking(text: String, to: PileId = next) = make(play(text, to, TAKE))

    private fun CanastaState.alone(to: PileId) = Move.Play(discard, listOf(table[discard].lastIndex), to, word = TAKE)

    private fun CanastaState.offers(move: Move, seat: Seat = turn) = moves(seat).any { it.covers(move) }

    /** What the seat in turn is told of trying [move] while the table hides which moves are legal. */
    private fun CanastaState.refusal(move: Move) = Canasta.tries(this, turn).first { it.move.covers(move) }.refusal(move)

    private fun CanastaState.refusalToTake(text: String, to: PileId = next) = refusal(play(text, to, TAKE))

    private val CanastaState.mayDiscard get() = moves().any { it is Move.Play && it.to == discard }

    private val CanastaState.told get() = Canasta.notice(this, turn)?.text

    private fun CanastaState.held(seat: Seat = a) = table[hand(seat)]

    private fun CanastaState.fact(label: String, seat: Seat = a) = Canasta.view(this, seat).facts.firstOrNull { it.label == label && seat in it.seats }?.value

    private fun CanastaState.scored(score: Int) = copy(scores = scores.mapValues { score })

    @Test
    fun aHandIsDealtByHowManyPlay() {
        for ((players, cards) in mapOf(2 to 15, 3 to 13, 4 to 11, 6 to 13)) for (seed in 1L..20L) {
            val dealt = Canasta.settled(Canasta.start(players, Rules.DEFAULT, seed))
            val pile = dealt.table[discard]

            for (seat in seats(players)) assertEquals("$players", cards, dealt.held(seat).size)
            assertTrue(seats(players).none { seat -> dealt.held(seat).any { it.isRedThree } })
            assertFalse(pile.last().isWild || pile.last().isRedThree)
            assertTrue(pile.dropLast(1).all { it.isWild || it.isRedThree })
            assertEquals(b, dealt.turn)
            assertEquals(cards + Canasta.setup(players).draws, dealt.drawing().held(b).size)
        }
    }

    @Test
    fun aMeldIsOfOneRankWithTwoNaturalsAndAtMostThreeWilds() {
        fun fault(text: String) = Meld(cards(text)).fault(emptyList())

        assertNull(fault("KS KH KD"))
        assertNull(fault("KS KH 2D"))
        assertNull(fault("KS KH 2D 2C *S"))
        assertNull(fault("KS KH KS KD KC KH KD KS 2D *S"))
        assertEquals("A meld needs 3 cards, 2 of them natural", fault("KS KH"))
        assertEquals("A meld needs 3 cards, 2 of them natural", fault("KS 2H 2D"))
        assertEquals("A meld takes 3 wild cards at most", fault("KS KH KC KD 2D 2C *S *H"))
        assertEquals("A meld can't mix kings and queens", fault("KS KH QD"))
        assertEquals("Black threes take no wild cards", fault("3S 3C 2D"))
    }

    @Test
    fun aSideHasOneMeldOfARank() {
        val state = game("KS KH KD KC 4S 5S", melds = listOf("KS KH KD")).copy(drawn = true)

        assertEquals("Your kings all go in one meld", state.refusal(state.play("KS KH KD", state.next)))
        assertTrue(state.offers(state.play("KS KH", state.meld(Rank.KING))))
    }

    @Test
    fun theFirstMeldsComeToAMinimumThatFollowsTheScore() {
        for ((score, minimum) in mapOf(-5 to 15, 0 to 50, 1_495 to 50, 1_500 to 90, 2_995 to 90, 3_000 to 120)) assertEquals("$minimum", game("4S 4H").scored(score).fact("Lay down"))

        val short = game("4S 4H 4D KS KH KD 5S 7S").copy(drawn = true).laying("4S 4H 4D")

        assertEquals("15 of the 50 points to lay down", short.told)
        assertFalse(short.mayDiscard)
        assertTrue(short.scored(-5).mayDiscard)
        assertFalse(short.laying("KS KH KD").mayDiscard)
        assertTrue(game("KS KH KD AS AH AD 5S 7S").copy(drawn = true).laying("KS KH KD").laying("AS AH AD").mayDiscard)
    }

    @Test
    fun beforeItsFirstMeldsASideTakesThePileOnlyWithAPairAndEarnsTheRestFirst() {
        val state = game("KS KH AS AH 2C 5S 7S", pile = "4D 6D KD")

        assertEquals("Until you lay down, take the pile with two natural kings", state.refusalToTake("KS 2C"))

        val taken = state.taking("KS KH")

        assertEquals(cards("4D 6D"), taken.table[discard])
        assertEquals("30 of the 50 points to lay down", taken.told)
        assertFalse(taken.mayDiscard)
        assertEquals("Start over puts it back", state.table, taken.make(startOver).table)

        val earned = taken.laying("AS AH 2C")

        assertTrue(earned.table[discard].isEmpty())
        assertEquals(cards("5S 7S 4D 6D").toSet(), earned.held().toSet())
        assertFalse("What it took is not given back", startOver in earned.moves())
        assertTrue(earned.mayDiscard)
    }

    @Test
    fun withItsWholeHandLaidForThePileASideCanOnlyStartOver() {
        val taken = game("KS KH", pile = "4D 6D KD").taking("KS KH")

        assertTrue(taken.held().isEmpty())
        assertEquals(listOf(startOver), taken.moves())
        assertTrue(Canasta.tries(taken, a).isEmpty())
    }

    @Test
    fun aPilePutBackIsNotOneTaken() {
        fun last(held: String, deck: String) = game(held, "QS", "QD", "4H", deck = deck, pile = "KD", melds = listOf("7S 7H 7D")).scored(5_000)

        val stuck = last("KS KH 4S", deck = "3H")
        val back = Canasta.results(stuck, 4, a to stuck.play("KS KH", stuck.next, TAKE), a to startOver, a to stuck.moves().first { it is Move.Flip })
        val kept = last("KS KH 4S 5S", deck = "")
        val taken = Canasta.results(kept, 4, a to kept.play("KS KH", kept.next, TAKE), a to kept.taking("KS KH").play("4S", discard))

        assertNull(back.line("Piles taken"))
        assertEquals(listOf(1, 0, 0, 0), taken.line("Piles taken"))
    }

    @Test
    fun aRedThreeIsToldWithTheCardsDrawnForIt() {
        assertEquals("lays a red three and draws another card", game("4S 5S", deck = "6C 7C 3H 8C").drawing().notice?.text)
        assertEquals("lays 2 red threes and draws 2 more cards", game("4S 5S", deck = "6C 7C 3H 3D").drawing().notice?.text)
        assertEquals("lays a red three", game("4S 5S", deck = "8C 3H").drawing().notice?.text)
    }

    @Test
    fun onceASideHasLaidDownAWildOrAMeldTakesThePile() {
        val state = game("8S 2C 5S 7S", pile = "4D 6D 8D", melds = listOf("9S 9H 9D"))

        assertEquals(cards("5S 7S 4D 6D").toSet(), state.taking("8S 2C").held().toSet())
        assertEquals("Take the pile with two 8s, or one and a wild card", state.refusalToTake("5S 7S"))
        assertEquals("Take the pile onto a meld of 8s, or with cards from your hand", state.refusal(state.alone(state.meld(Rank.NINE))))

        val fitting = game("5S 7S", pile = "4D 6D 9C", melds = listOf("9S 9H 9D"))

        assertEquals(cards("5S 7S 4D 6D").toSet(), fitting.make(fitting.alone(fitting.meld(Rank.NINE))).held().toSet())
    }

    @Test
    fun aWildCardFreezesThePile() {
        val melds = listOf("8S 8H 8D")
        val state = game("8S 8C 2C 5S 7S", pile = "4D 2D 6D 8D", melds = melds)

        assertEquals("Frozen", Canasta.view(state, b).pile(discard)?.label)
        assertEquals("The pile is frozen, so take it with two natural 8s", state.refusalToTake("8S 2C", state.meld(Rank.EIGHT)))
        assertEquals("The pile is frozen, so take it with two natural 8s", state.refusal(state.alone(state.meld(Rank.EIGHT))))
        assertTrue(state.offers(state.play("8S 8C", state.meld(Rank.EIGHT), TAKE)))

        val always = game("8S 2C 5S 7S", pile = "4D 8D", melds = melds, rules = Rules.DEFAULT.with(alwaysFrozen, true))

        assertEquals("Frozen", Canasta.view(always, a).pile(discard)?.label)
        assertEquals("The pile is frozen, so take it with two natural 8s", always.refusal(always.alone(always.meld(Rank.EIGHT))))
        assertEquals("discards the 2♣ and freezes the pile", game("8S 2C 5S", pile = "4D").copy(drawn = true).discarding("2C").told)
    }

    @Test
    fun aThreeOrAWildOnTopCannotBeTaken() {
        assertEquals("A black three blocks the pile", game("3S 3C 4S", pile = "4D 3S").refusalToTake("3S 3C"))
        assertEquals("A wild card can't be taken", game("2S 2C 4S", pile = "4D 2D").refusalToTake("2S 2C"))
        assertEquals("With one card left, you can't take a pile of one", game("4S", pile = "9C", melds = listOf(nines)).run { refusal(alone(meld(Rank.NINE))) })
    }

    @Test
    fun redThreesGoDownByThemselves() {
        val drawn = game("4S 5S", deck = "6C 7C 3H 8C").drawing()

        assertEquals(cards("4S 5S 8C 7C").toSet(), drawn.held().toSet())
        assertEquals(cards("3H"), drawn.table[threes(setOf(a))])

        val taken = game("KS KH 5S 7S", pile = "3D 4D KD", melds = listOf(nines)).taking("KS KH")

        assertEquals(cards("5S 7S 4D").toSet(), taken.held().toSet())
        assertEquals("No card is drawn for one from the pile", 6, taken.table[deck].size)
        assertEquals(cards("3D"), taken.table[threes(setOf(a))])
    }

    @Test
    fun aRedThreeAsTheLastCardEndsTheHand() {
        val over = game("4S 5S", "KS", "QD", "4H", deck = "3H").drawing()

        assertTrue(over.isOver)
        assertNull(over.wentOut)
        assertFalse(game("4S 5S", "KS", "QD", "4H", deck = "9C 3H").drawing().isOver)
    }

    @Test
    fun goingOutTakesACanastaOrTwo() {
        val one = game("KS KH KD", melds = listOf(nines)).copy(drawn = true)

        assertEquals("You need two canastas to go out", one.refusal(one.play("KS KH KD", one.next)))
        assertEquals("You need a canasta to go out", partners("4S", melds = listOf("9S 9H 9D")).told)
        assertEquals(a, partners("KS KH KD 4S").laying("KS KH KD").discarding("4S").wentOut)
        assertEquals(a, partners("9C").discarding("9C").wentOut)
        assertEquals("100", partners("9C").laying("9C", partners("9C").meld(Rank.NINE)).fact("Going out"))
    }

    @Test
    fun blackThreesAreLaidOnlyToGoOut() {
        val state = partners("3S 3C 3S 4S 5S").laying("3S 3C 3S")

        assertEquals("Black threes are only laid to go out", state.told)
        assertFalse(state.mayDiscard)
        assertEquals(a, partners("3S 3C 3S 4S").laying("3S 3C 3S").discarding("4S").wentOut)
    }

    @Test
    fun aWholeHandInOneTurnIsConcealed() {
        val held = "KS KH KD KC KS KH KD 4S"

        assertEquals("200", partners(held, melds = emptyList()).laying("KS KH KD KC KS KH KD").discarding("4S").fact("Going out"))
        assertEquals("With a partner's melds, but nothing on them", "200", partners(held).laying("KS KH KD KC KS KH KD").discarding("4S").fact("Going out"))
        assertEquals("100", partners("$held 9C").run { laying("9C", meld(Rank.NINE)) }.laying("KS KH KD KC KS KH KD").discarding("4S").fact("Going out"))
        assertEquals("100", partners(held).copy(melded = setOf(a)).laying("KS KH KD KC KS KH KD").discarding("4S").fact("Going out"))
        assertEquals("With no canasta in it", "100", partners("KS KH KD 4S").laying("KS KH KD").discarding("4S").fact("Going out"))

        val fours = partners("4S 4H 4D 4C 4S 4H 4D 5S 6S", melds = emptyList()).laying("4S 4H 4D 4C 4S 4H 4D")

        assertEquals("35 of the 50 points to lay down, or go out", fours.told)
        assertEquals("It needs no minimum", a, partners("4S 4H 4D 4C 4S 4H 4D 5S", melds = emptyList()).laying("4S 4H 4D 4C 4S 4H 4D").discarding("5S").wentOut)
    }

    @Test
    fun aPartnersAnswerBinds() {
        val state = partners("KS KH KD 4S")
        val asked = state.make(canIGoOut)

        assertEquals(emptyList<Move>(), asked.moves())
        assertEquals(listOf(yes, no), asked.moves(c))

        val refused = asked.make(no, c)

        assertEquals("Your partner said no", refused.laying("KS KH KD").told)
        assertTrue(refused.mayDiscard)

        val agreed = asked.make(yes, c)

        assertFalse(agreed.mayDiscard)
        assertEquals("Your partner said yes, so go out", agreed.told)
        assertEquals(a, agreed.laying("KS KH KD").discarding("4S").wentOut)
    }

    @Test
    fun onlyAHandThatCanGoOutAsks() {
        assertFalse(partners("KS KH KD 4S 5S").offers(canIGoOut))
        assertEquals("You can't go out with these cards", partners("KS KH KD 4S 5S").refusal(canIGoOut))
        assertTrue(partners("KS KH 2D 4S").offers(canIGoOut))
        assertFalse(partners("KS KH 5S 5H 2D 4S").offers(canIGoOut))
        assertTrue(partners("9C 2D 2H 2S 4S").offers(canIGoOut))
        assertFalse(partners("KS KH KD 4S", melds = listOf("9S 9H 9D")).offers(canIGoOut))
        assertTrue("Its cards make the canasta", partners("9C 9S 9H 9D 4S", melds = listOf("9S 9H 9D")).offers(canIGoOut))
        assertTrue("With a wild card for the kings and two for the nines", partners("KS KH 2D 2C *S 4S", melds = listOf("9S 9H 9D 9C 9S")).offers(canIGoOut))
        assertFalse("With one too few", partners("KS KH 2D 2C 4S", melds = listOf("9S 9H 9D 9C 9S")).offers(canIGoOut))
        assertFalse("A no would leave it nothing to do", partners("4S").offers(canIGoOut))
    }

    @Test
    fun withNoCardsLeftToDrawPlayGoesOnWhileThePileIsTaken() {
        val none = game("4S 5S", "KS KH", deck = "", pile = "6D").copy(drawn = true)

        assertTrue("b can't take it", none.discarding("5S").isOver)

        val goesOn = game("8C 9D 5S", "4C KH QD", deck = "", pile = "6D 9C", others = listOf("8S 8H 8D")).copy(drawn = true).discarding("8C")

        assertEquals(b, goesOn.turn)
        assertFalse(goesOn.isOver)

        val choice = game("QC QH 5S 6S", deck = "", pile = "6D QS", melds = listOf(nines))

        assertTrue(choice.offers(endHand))
        assertFalse("which would have two buttons where moves are shown", Canasta.tries(choice, a).any { it.always && it.move == endHand })
        assertTrue(choice.make(endHand).isOver)
        assertFalse(choice.taking("QC QH").isOver)

        val forced = game("5S 6S", deck = "", pile = "6D 9C", melds = listOf(nines))

        assertFalse(forced.offers(endHand))
        assertEquals("The draw pile is out, and the top discard fits your melds, so take the pile", forced.told)
    }

    @Test
    fun aHandScoresItsMeldsAndThreesLessWhatIsLeft() {
        val over = partners("KS KH KD", melds = listOf(nines, tens), others = listOf("5S 5H 2D"), threes = listOf("3H 3D", "3D")).laying("KS KH KD")

        // Two canastas; seven 9s, four 10s with 90 in wilds, and three kings; two red threes; out; and the partner's queen
        assertEquals(500 + 300 + 70 + 130 + 30 + 200 + 100 - 10, over.scores.getValue(setOf(a, c)))
        assertEquals("${500 + 300 + 70 + 130 + 30 + 200 + 100 - 10}", over.fact("This hand"))
        assertEquals("800", over.fact("Canastas"))
        assertEquals("-10", over.fact("Cards left"))

        // Two 5s and a two, a red three, and a king and a 4 left
        assertEquals(30 + 100 - 15, over.scores.getValue(setOf(b, Seat(3))))
    }

    @Test
    fun redThreesCountDoubleTogetherAndAgainstASideWithoutMelds() {
        assertEquals(listOf(100, 200, 300, 800), (1..4).map { Canasta.redThrees(it, packs = 2) })
        assertEquals(listOf(100, 200, 300, 400, 1_000, 1_200), (1..6).map { Canasta.redThrees(it, packs = 3) })
        assertEquals("-800", partners("9C", threes = listOf("", "3H 3D 3H 3D")).discarding("9C").fact("Red threes", b))
    }

    @Test
    fun theGameEndsPastTheTargetButNotOnATie() {
        fun over(scores: List<Int>) = partners("9C").discarding("9C").run { copy(scores = this.scores.keys.zip(scores).toMap()) }

        assertNull(Canasta.outcome(over(listOf(4_995, 4_000))))
        assertNotNull(Canasta.outcome(over(listOf(5_005, 5_100))))
        assertNull(Canasta.outcome(over(listOf(5_100, 5_100))))

        val again = over(listOf(4_995, 4_000)).make(nextHand)

        assertEquals(listOf(4_995, 4_000), again.scores.values.toList())
        assertEquals(b, again.turn)
        assertFalse(again.isOver)
    }

}
