package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.games.coup.Coup.examined
import com.sqftware.gamenight.games.coup.Coup.hand
import com.sqftware.gamenight.games.coup.Coup.lost
import com.sqftware.gamenight.games.coup.Coup.purse
import com.sqftware.gamenight.table.Coin
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoupContractTest : DeckGameContract<CoupState, Piece>(Coup) {
    override fun pack(players: Int, rules: Rules) = Coup.court(players, rules) + List(Coup.coinsFor(players)) { Coin }

    /** The same game, but for which of the cards that lie face down is which. */
    private fun CoupState.dealtOtherwise(players: List<Seat>): CoupState {
        val hidden = players.flatMap { listOf(hand(it), examined(it)) }.filter { it in table.ids && table.faces(it) == Faces.DOWN }
        val gathered = hidden.fold(table) { table, hand -> table.moveAll(hand, Coup.deck) }.shuffle(Coup.deck, Random(1))

        return copy(table = hidden.fold(gathered) { table, hand -> table.moveTop(Coup.deck, this.table[hand].size, hand) })
    }

    @Test
    fun whatASeatHoldsChangesNothingThatShowsWithoutAPeek() = everyMatch { match, told -> assertAlikeWithoutAPeek(match, match.state.dealtOtherwise(match.seats), told) }
}

/** Seat a is in turn, with a Duke and a Captain. */
class CoupTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val cards = Print.sheets.getValue(Deck.COURT).associateBy { it.name.take(2) }

    private val reformed = Rules.DEFAULT.with(Coup.reformation, true)
    private val inquired = Rules.DEFAULT.with(Coup.inquisitor, true)

    /** As `"DU CA"`, each card by the first two letters of it. */
    private fun cards(text: String) = text.split(" ").map { PrintedCard(cards.getValue(it)) }

    /** In a [Coup.reformation], c alone is for reform at first. */
    private fun game(a: String = "DU CA", b: String = "CO CO", c: String = "AM AS", coins: List<Int> = listOf(2, 2, 2), rules: Rules = Rules.DEFAULT) =
        Coup.deal(listOf(a, b, c).filter { it.isNotEmpty() }.map(::cards), deck = cards("DU DU CO"), coins, rules = rules, loyalists = if (rules[Coup.reformation]) setOf(this.a, this.b) else emptySet())

    private fun reformedGame(b: String = "CO CO", coins: List<Int> = listOf(2, 2, 2)) = game(b = b, coins = coins, rules = reformed)

    private fun inquiredGame(b: String = "CO DU") = Coup.deal(listOf("IN CA", b, "CA AS").map(::cards), deck = cards("AS AS AS"), rules = inquired)

    private fun CoupState.targets() = Coup.legalMoves(this, turn).filterIsInstance<Move.Point>().map { it.seat }

    private fun CoupState.onward() = checkNotNull(Coup.onward(this))

    private fun CoupState.words(seat: Seat) = Coup.legalMoves(this, seat).filterIsInstance<Move.Say>().map { it.word }

    private fun CoupState.saying(seat: Seat, word: String) = Coup.making(this, seat, Coup.legalMoves(this, seat).single { it is Move.Say && it.word.startsWith(word) })

    private fun CoupState.aiming(word: String, at: Seat) = Coup.making(saying(a, word), a, Move.Point(at))

    private fun CoupState.believing(by: Seat, then: Seat? = null) = listOfNotNull(by, then).fold(this) { state, seat -> state.saying(seat, "Believe") }

    /** Turns up a card, or gives it up. */
    private fun CoupState.giving(seat: Seat, text: String): CoupState {
        val position = table[hand(seat)].indexOf(cards(text).single())

        return Coup.making(this, seat, Coup.legalMoves(this, seat).single { it is Move.Play && it.positions == listOf(position) })
    }

    private fun CoupState.coins() = contenders.seats.map { table[purse(it)].size }

    private fun CoupState.assertCoins(vararg coins: Int) = assertEquals(coins.toList(), coins())

    private fun CoupState.assertLost(seat: Seat, text: String) = assertEquals(cards(text), table[lost(seat)])

    private fun CoupState.assertTurn(seat: Seat) = assertEquals(seat to Stage.Choosing, turn to stage)

    @Test
    fun everyoneIsDealtTwoCardsAndTwoCoinsButTheFirstOfTwoPlayersOne() {
        for (players in Coup.players) {
            val state = Coup.start(players, Rules.DEFAULT, seed = 1)
            val expected = seats(players).map { if (players == 2 && it == state.turn) 1 else 2 }

            assertEquals(expected, state.coins())
            assertTrue(seats(players).all { state.table[hand(it)].size == 2 })
        }
    }

    @Test
    fun moreThanSixPlayersHaveMoreOfEachCard() =
        assertEquals(listOf(15, 15, 20, 20, 25, 25, 30), (5..11).map { Coup.court(it, Rules.DEFAULT).size })

    @Test
    fun theInquisitorsTakeThePlaceOfAsManyAmbassadors() {
        for ((players, each) in mapOf(6 to 3, 8 to 4, 10 to 5)) {
            val court = Coup.court(players, inquired).groupingBy { it.print }.eachCount()

            assertEquals(listOf(Print.DUKE, Print.ASSASSIN, Print.CAPTAIN, Print.INQUISITOR, Print.CONTESSA).associateWith { each }, court)
        }
    }

    @Test
    fun sidesGoByTurnsAroundTheTableFromWhoeverStarts() {
        val sides = (1L..20L).map { seed -> Coup.start(5, reformed, seed).run { (0..4).map { turn.after(5, steps = it) in loyalists } } }.toSet()

        assertEquals(setOf(listOf(true, false, true, false, true), listOf(false, true, false, true, false)), sides)
    }

    @Test
    fun onesOwnSideIsNoTargetUntilOnlyThatIsLeft() {
        val rich = game(coins = listOf(7, 2, 2), rules = reformed.with(Coup.inquisitor, true))

        for (action in listOf("Inquisitor", "Assassin", "Coup")) assertEquals(action, listOf(c), rich.saying(a, action).targets())
        assertEquals(c, rich.saying(a, "Captain").target)
        val united = rich.aiming("Convert", c).copy(turn = a)
        assertEquals(listOf(b, c), united.saying(a, "Captain").targets())
    }

    @Test
    fun onlyTheOtherSideMayBlockForeignAidButAnyoneMayChallengeThat() {
        val asked = reformedGame().saying(a, "Foreign")

        assertEquals(emptyList<String>(), asked.words(b))
        assertEquals(listOf("Challenge", "Believe"), asked.saying(c, "Block").words(b))
    }

    @Test
    fun whatIsPaidToConvertGoesToTheReserve() {
        val asked = reformedGame().saying(a, "Convert")
        assertEquals(listOf(b, c), asked.targets())

        asked.saying(a, "Yourself").run {
            assertEquals(setOf(b), loyalists)
            assertCoins(1, 2, 2)
            assertEquals(1, table[Coup.reserve].size)
            assertTurn(b)
        }
        Coup.making(asked, a, Move.Point(b)).run {
            assertEquals(setOf(a), loyalists)
            assertCoins(0, 2, 2)
            assertEquals(2, table[Coup.reserve].size)
        }
        assertEquals(emptyList<Seat>(), reformedGame(coins = listOf(1, 2, 2)).saying(a, "Convert").targets())
    }

    /** With 2 coins in the reserve, for [b] to take. */
    private fun embezzled(b: String) = reformedGame(b = b).aiming("Convert", c).saying(this.b, "Embezzle")

    @Test
    fun whoeverIsBelievedToHaveNoDukeTakesTheReserve() {
        assertTrue(reformedGame().words(a).none { it.startsWith("Embezzle") })

        embezzled("DU CO").believing(a, c).run {
            assertCoins(0, 4, 2)
            assertEquals(0, table[Coup.reserve].size)
        }
    }

    @Test
    fun oneWhoShowsNoDukeGetsNewCardsAndTheReserve() {
        val shown = Coup.play(embezzled("CO AS").saying(a, "Challenge"), b, Move.Say("Show my cards"))
        shown.assertLost(b, "CO AS")

        val replaced = shown.onward().onward()
        assertEquals(0 to 2, replaced.table[lost(b)].size to replaced.table[hand(b)].size)
        replaced.giving(a, "CA").run {
            assertLost(a, "CA")
            assertCoins(0, 4, 2)
            assertTurn(c)
        }
    }

    @Test
    fun oneWhoShowsADukeLosesItAndOneWhoGivesInLosesEither() {
        val challenged = embezzled("CO DU").saying(a, "Challenge")

        challenged.saying(b, "Show my cards").run {
            assertLost(b, "DU")
            assertEquals(cards("CO"), table[hand(b)])
            assertCoins(0, 2, 2)
            assertEquals(2, table[Coup.reserve].size)
        }
        challenged.giving(b, "CO").assertLost(b, "CO")
        assertEquals(challenged.words(b), embezzled("CO AS").saying(a, "Challenge").words(b))
    }

    @Test
    fun anInquisitorSwapsOneCard() {
        val drawn = inquiredGame().saying(a, "Inquisitor").saying(a, "Swap").believing(b, c)

        assertEquals(3, drawn.table[hand(a)].size)
        drawn.giving(a, "IN").run {
            assertEquals(cards("CA AS"), table[hand(a)])
            assertTurn(b)
        }
    }

    @Test
    fun anInquisitorSeesTheCardThatItsTargetPicks() {
        val shown = inquiredGame().aiming("Inquisitor", b).believing(b, c).giving(b, "DU")

        assertEquals(listOf(cards("DU"), emptyList(), emptyList()), listOf(a, b, c).map { seat -> Coup.view(shown, seat).piles.single { it.id == examined(a) }.secret })
        shown.saying(a, "Hand it back").run {
            assertEquals(cards("CO DU"), table[hand(b)])
            assertTurn(b)
        }
        shown.saying(a, "Have it swapped").run {
            assertEquals(cards("CO AS"), table[hand(b)])
            assertTrue(cards("DU").single() in table[Coup.deck])
        }
    }

    @Test
    fun theOnlyCardOfATargetIsShownByItself() = assertEquals(cards("CO"), inquiredGame(b = "CO").aiming("Inquisitor", b).believing(b, c).table[examined(a)])

    @Test
    fun anInquisitorBlocksATheft() =
        assertEquals(listOf("Block as Captain", "Block as Inquisitor", "Allow"), inquiredGame().aiming("Captain", b).believing(b, c).words(b))

    @Test
    fun incomeIsTakenAtOnce() = game().saying(a, "Income").run {
        assertCoins(3, 2, 2)
        assertTurn(b)
    }

    @Test
    fun whatIsClaimedHappensOnceEveryoneElseBelievesIt() {
        val claimed = game().saying(a, "Duke")

        assertEquals(listOf("Challenge", "Believe"), claimed.words(b))
        assertEquals(emptyList<String>(), claimed.words(a))
        claimed.believing(b).assertCoins(2, 2, 2)
        claimed.believing(b, c).run {
            assertCoins(5, 2, 2)
            assertTurn(b)
        }
    }

    @Test
    fun anyoneMayBlockForeignAidWhichCannotBeChallengedButTheBlockCan() {
        val asked = game().saying(a, "Foreign")

        assertEquals(listOf("Block as Duke", "Allow"), asked.words(c))
        asked.saying(b, "Allow").saying(c, "Allow").assertCoins(4, 2, 2)
        val blocked = asked.saying(c, "Block")
        assertEquals(listOf("Challenge", "Believe"), blocked.words(a))
        blocked.believing(a, b).run {
            assertCoins(2, 2, 2)
            assertTurn(b)
        }
        blocked.saying(a, "Challenge").giving(c, "AM").run {
            assertLost(c, "AM")
            assertCoins(4, 2, 2)
            assertTurn(b)
        }
    }

    @Test
    fun oneCaughtBluffingLosesTheCardTheyTurnUp() = game(a = "CO CA").saying(a, "Duke").saying(b, "Challenge").giving(a, "CA").run {
        assertLost(a, "CA")
        assertCoins(2, 2, 2)
        assertTurn(b)
    }

    @Test
    fun oneWhoHasTheCardMayStillLoseAnother() = game().saying(a, "Duke").saying(b, "Challenge").giving(a, "CA").assertLost(a, "CA")

    @Test
    fun oneWhoHasTheCardSwapsItAndTheChallengerLosesOne() {
        val claimed = game().saying(a, "Duke").saying(b, "Challenge")
        val shown = Coup.play(claimed, a, Move.Play(hand(a), listOf(0), lost(a), word = "Turn up"))

        shown.assertLost(a, "DU")
        val buried = shown.onward()
        assertEquals(0 to 1, buried.table[lost(a)].size to buried.table[hand(a)].size)
        buried.onward().run {
            assertEquals(2, table[hand(a)].size)
            giving(b, "CO").run {
                assertLost(b, "CO")
                assertCoins(5, 2, 2)
                assertTurn(b)
            }
        }
    }

    @Test
    fun onlyTheTargetMayBlockATheftAndOnlyOnceNobodyChallengesIt() {
        val claimed = game().aiming("Captain", b)
        assertEquals(listOf("Challenge", "Believe"), claimed.words(b))

        val believed = claimed.believing(b, c)
        assertEquals(listOf("Block as Captain", "Block as Ambassador", "Allow"), believed.words(b))
        assertEquals(emptyList<String>(), believed.words(c))
        believed.saying(b, "Allow").assertCoins(4, 0, 2)
        believed.saying(b, "Block as Captain").believing(a, c).assertCoins(2, 2, 2)
    }

    @Test
    fun aTheftTakesNoMoreThanThereIs() {
        game(coins = listOf(2, 1, 2)).aiming("Captain", b).believing(b, c).saying(b, "Allow").assertCoins(3, 0, 2)
        // With only one to steal from, there is nobody else to point at
        game(coins = listOf(2, 0, 2)).saying(a, "Captain").believing(b, c).saying(c, "Allow").assertCoins(4, 0, 0)
        assertTrue(game(coins = listOf(2, 0, 0)).words(a).none { it.startsWith("Captain") })
    }

    @Test
    fun oneWhoGoesOutByBlockingATheftIsStolenFromFirst() = game(b = "CO").aiming("Captain", b).believing(b, c).saying(b, "Block as Captain").saying(a, "Challenge").giving(b, "CO").run {
        assertLost(b, "CO")
        assertCoins(4, 0, 2)
        assertTurn(c)
    }

    @Test
    fun anAssassinIsPaidForUnlessCaughtBluffing() {
        val claimed = game(a = "DU AS", coins = listOf(3, 2, 2)).aiming("Assassin", c)

        claimed.assertCoins(0, 2, 2)
        claimed.believing(b, c).saying(c, "Block as Contessa").believing(a, b).assertCoins(0, 2, 2)
        game(coins = listOf(3, 2, 2)).aiming("Assassin", c).saying(b, "Challenge").giving(a, "DU").assertCoins(3, 2, 2)
    }

    @Test
    fun anAssassinationCanCostBothCards() {
        val claimed = game(a = "DU AS", coins = listOf(3, 2, 2)).aiming("Assassin", c)

        claimed.believing(b, c).saying(c, "Block as Contessa").saying(b, "Challenge").giving(c, "AM").run {
            assertLost(c, "AM AS")
            assertEquals(setOf(a, b), contenders.stillIn)
            assertCoins(0, 2, 0)
        }
        // One who was wrong to challenge it may still claim the Contessa
        val challenged = claimed.saying(c, "Challenge").giving(a, "AS").giving(c, "AM")
        assertEquals(listOf("Block as Contessa", "Allow"), challenged.words(c))
        assertEquals(emptyList<String>(), challenged.words(b))
        challenged.saying(c, "Allow").assertLost(c, "AM AS")
    }

    @Test
    fun aCoupCannotBeAnsweredAndWithTenCoinsThereIsNoOtherChoice() {
        val rich = game(coins = listOf(10, 2, 2))

        assertEquals(listOf("Coup −7"), rich.words(a))
        assertEquals(listOf("Coup −7"), reformedGame(coins = listOf(2, 10, 2)).aiming("Convert", c).words(b))
        rich.aiming("Coup", b).giving(b, "CO").run {
            assertLost(b, "CO")
            assertCoins(3, 2, 2)
            assertTurn(b)
        }
    }

    @Test
    fun whoeverIsToActIsAskedWhatFor() {
        val claimed = game(coins = listOf(3, 2, 2)).aiming("Assassin", c)

        assertEquals("Believe {0}?", Coup.view(claimed, b).ask)
        assertEquals("Believe {0}? You can still block", Coup.view(claimed, c).ask)
        assertEquals("Block it?", Coup.view(claimed.believing(b, c), c).ask)
        assertEquals("Show the Assassin, or lose a card", Coup.view(claimed.saying(b, "Challenge"), a).ask)
    }

    @Test
    fun oneMayThinkAgainBeforePointing() = assertEquals(game().words(a), game().saying(a, "Captain").saying(a, "Never mind").words(a))

    @Test
    fun anExchangeDrawsTwoAndPutsTwoBack() {
        val drawn = game(a = "AM").saying(a, "Ambassador").believing(b, c)

        assertEquals(3, drawn.table[hand(a)].size)
        assertEquals(3, Coup.legalMoves(drawn, a).size)
        Coup.making(drawn, a, Coup.legalMoves(drawn, a).first()).run {
            assertEquals(1, table[hand(a)].size)
            assertTurn(b)
        }
    }

    @Test
    fun noMoreCoinsAreTakenThanTheTreasuryHas() = game(coins = listOf(9, 20, 20)).saying(a, "Duke").believing(b, c).assertCoins(10, 20, 20)

    @Test
    fun theLastWithACardWinsAndShowsIt() = game(b = "CO", c = "", coins = listOf(7, 2)).saying(a, "Coup").run {
        assertEquals(Faces.UP, table.faces(hand(a)))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Coup.outcome(this))
    }

    private fun turningUp(seat: Seat, position: Int) = seat to Move.Play(hand(seat), listOf(position), lost(seat), word = "Turn up")

    @Test
    fun whatWhoeverIsOutGivesUpWasNotStolenAndEveryIncomeIsATurn() {
        val income = Move.Say(Action.INCOME.button)
        val results = Coup.results(
            game(a = "AM", b = "CO", c = "DU", coins = listOf(2, 7, 0)),
            players = 3,
            a to income, b to income, c to income,
            a to Move.Say(Action.STEAL.button), a to Move.Point(b), c to Move.Say("Challenge"), turningUp(a, 0),
            b to Move.Say(Action.COUP.button),
        )

        assertNull(results.line("Coins stolen"))
        assertEquals(listOf("5 turns"), results.totals.map { "$it" })
    }

    @Test
    fun aBluffCountsCaughtOrNotAndWhatAWrongChallengeCostsIsNotKnockedOut() {
        val (challenge, believe, allow) = listOf("Challenge", "Believe", "Allow").map { Move.Say(it) }

        val results = Coup.results(
            game(b = "CO CO AM", c = "", coins = listOf(3, 3)),
            players = 2,
            a to Move.Say(Action.STEAL.button), b to challenge, turningUp(a, 1), b to Move.Play(hand(b), listOf(0), lost(b), word = "Lose this card"), b to allow,
            b to Move.Say(Action.TAX.button), a to challenge, turningUp(b, 0),
            a to Move.Say(Action.ASSASSINATE.button), b to believe, b to allow,
        )

        assertEquals(listOf(1, 1), results.line("Bluffs"))
        assertEquals(listOf(0, 1), results.line("Caught bluffing"))
        assertEquals(listOf(1, 0), results.line("Challenges won"))
        assertEquals(listOf(0, 1), results.line("Challenges lost"))
        assertEquals(listOf(2, 0), results.line("Coins stolen"))
        assertEquals(listOf(1, 0), results.line("Cards knocked out"))
        assertEquals(listOf("3 turns"), results.totals.map { "$it" })
    }
}
