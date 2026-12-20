package com.sqftware.gamenight.games.mao

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack as decks
import com.sqftware.gamenight.games.mao.Mao.DELAY
import com.sqftware.gamenight.games.mao.Mao.END_ORDER
import com.sqftware.gamenight.games.mao.Mao.MAO
import com.sqftware.gamenight.games.mao.Mao.NAME
import com.sqftware.gamenight.games.mao.Mao.NICE
import com.sqftware.gamenight.games.mao.Mao.ORDER
import com.sqftware.gamenight.games.mao.Mao.THANKS
import com.sqftware.gamenight.games.mao.Mao.VERY_NICE
import com.sqftware.gamenight.games.mao.Mao.WINDOW
import com.sqftware.gamenight.games.mao.Mao.hand
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.prompt
import com.sqftware.gamenight.table.results
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaoContractTest : CardGameContract<MaoState>(Mao) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = Mao.packFor(players)

    /** As many whole decks as the table holds cards past its pack, so that any card lost or doubled still shows. */
    override fun added(state: MaoState) = decks((state.table.cards.size - Mao.packFor(state.everyone.size).size) / decks().size)

    /**
     * One who knows whose turn it is and every rule, as nobody at a real table does: it mostly says what it has to and plays a card that fits,
     * or else draws, but now and then does anything at all, and at times waits for time to pass.
     */
    override fun next(match: Match<MaoState>, random: Random): Pair<Seat, Move>? = with(match.state) {
        val owing = due.firstOrNull()
        val held = table[hand(turn)]

        when {
            stage == Stage.MAKING -> dealer to match.snapshot(dealer).moves.filter { it !is Move.Use }.random(random)
            random.nextInt(40) == 0 -> match.able.random(random).let { it to match.snapshot(it).moves.random(random) }
            inOrder -> everyone.random(random) to Move.Say(END_ORDER)
            owing != null && random.nextInt(8) > 0 -> owing.seat to Move.Say(owing.phrase)
            out != null || random.nextInt(10) == 0 -> null
            else -> turn to (held.indices.firstOrNull { fits(held[it]) }?.let { Move.Play(hand(turn), listOf(it), Mao.pile) } ?: Mao.draw)
        }
    }
}

/** Seat a plays first, on the 5♥, and the 9♣ tops the deck. */
class MaoTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val chat = Move.Use(Feature.CHAT)
    private val guide = Move.Use(Feature.GUIDE)

    private fun game(vararg hands: String, pile: String = "5H", made: List<SecretRule> = emptyList(), rules: Rules = Rules.DEFAULT, deck: List<Card> = cards("2C 3C 4C 6C 9C")) =
        Mao.laidOut(hands.map(::cards), deck, cards(pile), rules).copy(made = made)

    private val start = game("9H 2D 7H", "5C 6S", "6D 3H")

    private fun MaoState.playing(seat: Seat, text: String) = Mao.play(this, seat, Move.Play(hand(seat), listOf(table[hand(seat)].indexOf(card(text))), Mao.pile))

    private fun MaoState.saying(seat: Seat, word: String) = Mao.play(this, seat, Move.Say(word))

    private fun MaoState.using(seat: Seat, move: Move) = Mao.play(this, seat, move)

    private fun MaoState.ticked(times: Int = 1) = (1..times).fold(this) { state, _ -> Mao.timeUp(state) }

    private fun MaoState.held(seat: Seat) = table[hand(seat)]

    private fun MaoState.told() = Mao.notice(this, a)

    private fun penalty(seat: Seat, offense: String) = Notice("draws a card: $offense", seat, Sound.BUST)

    private fun MaoState.saidBy(seat: Seat) = Mao.facts(this, a).single { seat in it.seats && it.label.startsWith("“") }.label

    @Test
    fun aCardOfTheRankOrSuitOnTopPassesTheTurnAndAnyOtherComesBackWithOneMore() {
        val played = start.playing(a, "9H")
        assertEquals(b to cards("5H 9H"), played.turn to played.table[Mao.pile])
        assertNull(played.told())

        val bad = start.playing(a, "2D")
        assertEquals(a to cards("9H 2D 7H 9C"), bad.turn to bad.held(a))
        assertEquals(Notice("plays the 2♦: Bad card", a, Sound.BUST), bad.told())
    }

    @Test
    fun onlyTheSeatInTurnPlaysOrDrawsThoughEveryoneMayTouchAnyCard() {
        assertTrue(listOf(a, b, c).all { seat -> Mao.legalMoves(start, seat).containsAll(start.held(seat).indices.map { Move.Play(hand(seat), listOf(it), Mao.pile) } + Mao.draw) })
        assertEquals(Notice("plays the 5♣: Playing out of turn", b, Sound.BUST), start.playing(b, "5C").told())
        assertEquals(penalty(c, "Playing out of turn"), start.using(c, Mao.draw).told())

        val drawn = start.using(a, Mao.draw)
        assertEquals(b to cards("9H 2D 7H 9C"), drawn.turn to drawn.held(a))
    }

    @Test
    fun aPenaltyIsThankedForInTimeOrItCostsAnotherAndOneThanksCoversAll() {
        val twice = start.playing(a, "2D").playing(a, "2D")

        assertEquals(emptyList<Due>(), twice.saying(a, THANKS).due)
        assertEquals(5, twice.saying(a, THANKS).ticked(WINDOW).held(a).size)
        assertEquals(penalty(a, "Failure to say “Thank you”"), twice.ticked(WINDOW).told())
        assertEquals(penalty(a, "Talking"), start.saying(a, THANKS).told())
    }

    @Test
    fun thanksJustAfterAnyPenaltyAreNeverTalkingTheChatsAndTheGuidesIncluded() {
        val unthanked = start.playing(a, "2D").ticked(WINDOW)
        assertEquals(penalty(a, "Failure to say “Thank you”"), unthanked.told())
        assertEquals(unthanked.held(a), unthanked.saying(a, THANKS).held(a))

        for (feature in listOf(chat, guide)) {
            val used = start.using(b, feature).ticked(WINDOW - 1)
            assertEquals(listOf(Due(b, THANKS, WINDOW)), used.due)
            assertEquals(used.held(b) to emptyList<Due>(), used.saying(b, THANKS).run { held(b) to due })
        }
    }

    @Test
    fun aSevenWantsANiceDayAndASevenOnASevenAVeryNiceOne() {
        val seven = start.playing(a, "7H")
        assertEquals("“Have a nice day”", seven.saying(a, NICE).saidBy(a))
        assertEquals(emptyList<Due>(), seven.saying(a, NICE).due)
        assertEquals(penalty(a, "Failure to say “Have a nice day”"), seven.ticked(WINDOW).told())
        assertEquals("not yet", seven.due, seven.ticked(WINDOW - 1).due)
        assertEquals(penalty(b, "Talking"), start.saying(b, NICE).told())

        val again = game("7H 6C 6D", "6S", pile = "7C").playing(a, "7H")
        assertEquals(listOf(VERY_NICE), again.due.map { it.phrase })
        assertEquals(penalty(a, "Talking"), again.saying(a, NICE).told())
    }

    @Test
    fun aSpadeIsNamedOutLoud() {
        val spade = game("QS 6C 6H", "6D", pile = "5S").playing(a, "QS")

        assertEquals("“Queen of spades”", spade.saying(a, NAME).saidBy(a))
        assertEquals(penalty(a, "Failure to name the card"), spade.ticked(WINDOW).told())
        assertEquals(penalty(a, "Talking"), start.saying(a, NAME).told())
    }

    @Test
    fun aPlayerLeftWithOneCardSaysMao() {
        val last = game("6H 6C", "6D").playing(a, "6H")

        assertEquals(listOf(MAO), last.due.map { it.phrase })
        assertEquals(penalty(a, "Failure to say “Mao”"), last.ticked(WINDOW).told())
        assertEquals(penalty(a, "Talking"), start.saying(a, MAO).told())
    }

    @Test
    fun anEightTurnsPlayAroundOrWithTwoComesBackAndAnAceSkipsTheNext() {
        val eight = game("8H 6C", "6D", "6H").playing(a, "8H")
        assertEquals(c, eight.turn)
        assertEquals(Notice("plays the 6♦: Playing out of turn", b, Sound.BUST), eight.playing(b, "6D").told())
        assertEquals(b, eight.playing(c, "6H").turn)

        assertEquals(a, game("8H 6C", "6D").playing(a, "8H").turn)
        assertEquals(c, game("AH 6C", "6D", "6S").playing(a, "AH").turn)
    }

    @Test
    fun theSeatInTurnThatTakesTooLongDrawsAndPassesTheTurn() {
        assertNull(start.ticked(DELAY - 1).told())

        val waited = start.ticked(DELAY)
        assertEquals(penalty(a, "Delay of game"), waited.told())
        assertEquals(b to 4, waited.turn to waited.held(a).size)
    }

    @Test
    fun aPointOfOrderStopsTheClockAndFreesTalkButNotHands() {
        val order = start.saying(b, ORDER)

        assertTrue(Fact(ORDER) in Mao.facts(order, a))
        assertEquals(order, order.ticked(DELAY))
        assertEquals(order.held(c), order.saying(c, "Sorry").using(c, chat).held(c))
        assertEquals(penalty(a, "Touching cards"), order.playing(a, "9H").told())
        assertEquals(penalty(a, "Touching cards"), order.using(a, Mao.draw).told())
        assertFalse(order.saying(c, END_ORDER).inOrder)
        assertEquals(penalty(c, "Talking"), start.saying(c, END_ORDER).told())
    }

    @Test
    fun aRemarkMadeDuringAPointOfOrderCostsNothingAsItEndsButAskingStillDoes() {
        val ended = start.saying(b, ORDER).saying(b, END_ORDER)

        assertEquals(ended, ended.using(c, chat))
        assertEquals(ended.held(c), ended.ticked(WINDOW - 1).using(c, chat).held(c))
        assertEquals(penalty(c, "Talking"), ended.ticked(WINDOW).using(c, chat).told())
        assertEquals(penalty(c, "Asking about the rules"), ended.using(c, guide).told())
    }

    @Test
    fun theChatAndTheGuideCostACardAndBetweenRoundsOneIsOwedForTheNextDeal() {
        assertEquals(penalty(b, "Talking"), start.using(b, chat).told())
        assertEquals(penalty(b, "Asking about the rules"), start.using(b, guide).told())

        val making = game("9H", "6D", "6C", deck = decks()).playing(a, "9H").ticked(WINDOW)
        val owing = making.using(b, chat).using(c, guide)
        assertEquals(Notice("owes a card: Asking about the rules", c, Sound.BUST), owing.told())

        val dealt = listOf("A face card", "Reverse").fold(owing) { state, word -> state.saying(a, word) }
        assertEquals(listOf(7, 8, 8), listOf(a, b, c).map { dealt.held(it).size })
    }

    @Test
    fun aSecretRuleIsForARankASuitAColorAFaceCardOrTheSameRankAsTheCardUnder() {
        val (queen, under) = card("QH") to card("QC")

        assertEquals(listOf(true, false, true, true, true), listOf(When.OfRank(Rank.QUEEN), When.OfSuit(Suit.SPADES), When.OfColor(isRed = true), When.FaceCard, When.SameRank).map { it.matches(queen, under) })
        assertFalse(When.SameRank.matches(queen, null))
        assertFalse(When.FaceCard.matches(card("AH"), under))
    }

    @Test
    fun aSecretRuleAddsWhatItSaysToEveryCardItIsFor() {
        fun after(then: Then, phrase: String? = null) = game("9H 6C 6H", "6D", "6S", made = listOf(SecretRule(When.OfRank(Rank.NINE), then, phrase))).playing(a, "9H")

        assertEquals(listOf(Due(a, "Oops", WINDOW)), after(Then.SAY, "Oops").due)
        assertEquals(c, after(Then.SKIP).turn)
        assertEquals(c to false, after(Then.REVERSE).run { turn to clockwise })
        assertEquals(a, after(Then.AGAIN).turn)
        assertEquals(cards("6D 9C"), after(Then.DRAW).held(b))
        assertEquals(listOf(false, true), listOf(Then.SKIP, Then.WILD).map { after(it).fits(card("2D")) })
        assertEquals(penalty(a, "Talking"), game("8H 6C", "6D", made = listOf(SecretRule(When.OfRank(Rank.NINE), Then.SAY, "Oops"))).playing(a, "8H").saying(a, "Oops").told())
    }

    @Test
    fun aPlayerOutOfCardsWinsTheRoundOnceTheirWordsAreInAndMakesARuleForTheNext() {
        val out = game("9H", "6D 6C", "6S", deck = decks()).playing(a, "9H")
        assertTrue(Mao.legalMoves(out, b).none { it is Move.Play || it == Mao.draw })
        assertEquals(Stage.PLAY, out.ticked(WINDOW - 1).stage)

        val won = out.ticked(WINDOW)
        assertEquals(listOf(1, 0, 0) to a, won.wins.values.toList() to won.dealer)
        assertEquals(Notice("wins the round and is making a rule", a, Sound.CHEER), won.told())

        val asked = listOf("A suit", "Hearts", "Say something", "Oops").runningFold(won) { state, word -> state.saying(a, word) }
        assertEquals(listOf("Your secret rule: when the card played is…", "Which suit?", "Then…", "Say what?", ""), asked.map { Mao.view(it, a).ask })
        assertEquals("", Mao.view(won, b).ask)

        val next = asked.last()
        assertEquals(listOf(SecretRule(When.OfSuit(Suit.HEARTS), Then.SAY, "Oops")), next.made)
        assertEquals(Triple(Stage.PLAY, a, b), Triple(next.stage, next.dealer, next.turn))
        assertEquals(listOf(7, 7, 7), listOf(a, b, c).map { next.held(it).size })
        assertEquals(Notice("deals", a), next.told())
    }

    @Test
    fun aLastCardThatCallsForWordsGoesOutOnlyOnceTheyAreSaid() {
        val seven = game("7H", "6D").playing(a, "7H")

        assertEquals(Stage.PLAY, seven.ticked(WINDOW + 1).stage)
        assertEquals(Stage.MAKING, seven.saying(a, NICE).ticked(WINDOW).stage)
    }

    @Test
    fun theGameIsWonByTheFirstToTheRoundsAndTiesAreBrokenByFewestCardsLeft() {
        val over = game("9H", "6D 6C", "6S", rules = Rules.DEFAULT.with(Mao.rounds, 1)).playing(a, "9H").ticked(WINDOW)

        assertEquals(Stage.OVER, over.stage)
        assertEquals(listOf(setOf(a), setOf(c), setOf(b)), Mao.outcome(over)?.places)
        assertEquals(mapOf(1 to "fewest cards left"), Mao.outcome(over)?.tiebreaks)
        assertEquals(Notice("wins the game", a), Mao.notice(over, a))
    }

    @Test
    fun cardsOwedPastWhatTheDeckHoldsComeAfterTheCardTurnedUp() {
        val making = game("9H", "6D", deck = decks()).playing(a, "9H").ticked(WINDOW)
        val dealt = listOf("A face card", "Reverse").fold(making.copy(owed = listOf(0, 60))) { state, word -> state.saying(a, word) }

        assertEquals(listOf(1, 0), listOf(Mao.pile, Mao.deck).map { dealt.table[it].size })
        assertEquals(listOf(7, 55 - 7 - 1), listOf(a, b).map { dealt.held(it).size })
    }

    @Test
    fun aPointOfOrderMakesWhatWasTouchedBeforeItAndWhatWasSaidDuringItStale() {
        val order = start.saying(b, ORDER)
        val moves = listOf(Move.Play(hand(a), listOf(0), Mao.pile), Mao.draw, Move.Say("Sorry"))

        for (move in moves) assertNotEquals("$move", Mao.prompt(start, a, move), Mao.prompt(order, a, move))
    }

    @Test
    fun everyWordThatIsLateCostsACardAtOnceAndThanksNotGivenCallForNoMore() {
        val late = game("7S 6C 6D", "6H", pile = "5S").playing(a, "7S").ticked(WINDOW)
        assertEquals(4, late.held(a).size)
        assertEquals(listOf(Due(a, THANKS, WINDOW * 2)), late.due)

        val unthanked = late.ticked(WINDOW)
        assertEquals(5 to emptyList<Due>(), unthanked.held(a).size to unthanked.due)
        assertEquals(penalty(a, "Failure to say “Thank you”"), unthanked.told())
    }

    @Test
    fun aSeatThatWentOutIsPlayedToAgainOnceGivenACardOrWinsIfThereIsNoneToGive() {
        val back = game("7H", "6D 6C", "6S").playing(a, "7H").ticked(WINDOW)
        assertEquals(Triple(1, b, WINDOW), Triple(back.held(a).size, back.turn, back.turnSince))

        val bare = Mao.laidOut(listOf(cards("7H"), cards("6D 6C")), deck = emptyList()).playing(a, "7H").ticked(WINDOW)
        assertEquals(Stage.MAKING to a, bare.stage to bare.dealer)
    }

    @Test
    fun penaltiesAreCountedByTheCardsTheyGiveButADrawInTurnOrOneThatASecretRuleCallsForIsNone() {
        val state = game("9H 3H", "5C 6S", "6D 2H", made = listOf(SecretRule(When.OfRank(Rank.NINE), Then.DRAW)), rules = Rules.DEFAULT.with(Mao.rounds, 1))
        fun play(seat: Seat, at: Int) = seat to Move.Play(hand(seat), listOf(at), Mao.pile)
        fun say(seat: Seat, phrase: String) = seat to Move.Say(phrase)
        val ticks = arrayOfNulls<Pair<Seat, Move>>(WINDOW)

        // b draws for a's 9 and then in turn, and talks once; c plays out of turn and never thanks the table for it; then a goes out
        val told = Mao.results(state, 3, play(a, 0), say(a, MAO), say(b, "Sorry"), say(b, THANKS), play(c, 0), b to Mao.draw, *ticks, play(c, 1), play(a, 0), *ticks, rules = state.rules)

        assertEquals(listOf(0, 1, 2), told.line("Penalties"))
    }

    @Test
    fun aFreshDeckIsShuffledInOnceTheTurnComesAroundWithNoCardToDrawOrPlayedSoThatARoundEndsWithASeatAway() {
        assertEquals(cards("2C 9H"), game("2C", "4D", pile = "9H 5H", deck = emptyList()).using(a, Mao.draw).held(a))

        val bare = game("2C 3C", "4D", "6S", deck = emptyList())
        val around = listOf(a, b, c).fold(bare) { state, seat -> state.using(seat, Mao.draw) }
        assertEquals(bare.table, around.table)
        // A card played starts the count again, even once what it covered is drawn
        val replayed = game("2C 3C", "4D", "6S 5S", deck = emptyList()).using(a, Mao.draw).using(b, Mao.draw).playing(c, "5S").saying(b, "Sorry").using(a, Mao.draw)
        assertEquals(cards("2C 3C") to emptyList<Card>(), replayed.held(a) to replayed.table[Mao.deck])

        val fresh = around.using(a, Mao.draw)
        assertEquals(Triple(3, 51, cards("5H")), Triple(fresh.held(a).size, fresh.table[Mao.deck].size, fresh.table[Mao.pile]))
        assertEquals(Notice("A fresh deck is shuffled in"), fresh.told())
        assertEquals(bare.held(b), bare.saying(b, "Sorry").held(b))

        // a and b say all they have to and play what fits, or else draw, while c never moves
        val played = generateSequence(bare) { state ->
            val owing = state.due.firstOrNull { it.seat != c }
            val held = state.held(state.turn)

            when {
                owing != null -> state.saying(owing.seat, owing.phrase)
                state.turn == c || state.out != null -> Mao.timeUp(state)
                else -> held.indices.firstOrNull { state.fits(held[it]) }?.let { Mao.play(state, state.turn, Move.Play(hand(state.turn), listOf(it), Mao.pile)) } ?: state.using(state.turn, Mao.draw)
            }
        }
        assertEquals(Stage.MAKING, played.take(10_000).map { it.stage }.firstOrNull { it != Stage.PLAY })
    }

    @Test
    fun theGuideTellsOneRuleOnly() = assertEquals(
        listOf("The only rule I can tell you is this one: the first to win 3 rounds wins.", "The only rule I can tell you is this one: the first to win a round wins."),
        listOf(Rules.DEFAULT, Rules.DEFAULT.with(Mao.rounds, 1)).map { Mao.howToPlay(it).single().says },
    )
}
