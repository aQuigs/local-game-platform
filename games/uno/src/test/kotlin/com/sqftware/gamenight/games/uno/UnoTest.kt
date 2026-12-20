package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.uno.Uno.deck
import com.sqftware.gamenight.games.uno.Uno.discard
import com.sqftware.gamenight.games.uno.Uno.hand
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.prompt
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnoContractTest : DeckGameContract<UnoState, ColorCard>(Uno) {
    override val seeds = 1L..2L

    /** One that draws as often as it plays takes far too long to be rid of its cards. */
    override fun choose(snapshot: Snapshot, random: Random): Move =
        snapshot.moves.filterIsInstance<Move.Play>().takeIf { random.nextInt(4) > 0 }?.randomOrNull(random) ?: snapshot.moves.random(random)

    override fun pack(players: Int, rules: Rules) = Uno.cards

    override fun unmarked(card: Piece?) = if (card is ColorCard && card.isWild) card.copy(color = null) else card

    @Test
    fun seatsRaceOnlyWhileOneCanBeCaught() = everyMatch { match, told -> assertEquals(told, match.state.silent != null && match.able.isNotEmpty(), match.isRace) }
}

private val ColorCard.isWild get() = sign == CardSign.WILD || sign == CardSign.WILD_DRAW

/** As `R7`, `YS` for a skip, `GR` for a reverse, `B+` for a draw two, `W` for a wild and `W4`, bottom of the pile first. */
private fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map(::card)

private fun card(text: String): ColorCard {
    val color = CardColor.entries.firstOrNull { it.name.first() == text.first() }

    return when (val sign = text.drop(1)) {
        "" -> ColorCard(CardSign.WILD)
        "S" -> ColorCard(CardSign.SKIP, color = color)
        "R" -> ColorCard(CardSign.REVERSE, color = color)
        "+" -> ColorCard(CardSign.PLUS, 2, color)
        else -> if (color == null) ColorCard(CardSign.WILD_DRAW, 4) else ColorCard(CardSign.NUMBER, sign.toInt(), color)
    }
}

/** Seat a is in turn, on a red 5. */
class UnoTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val uno = Move.Say("Uno!")
    private val colors = listOf("Red", "Yellow", "Green", "Blue")

    private fun <T : Any> with(option: RuleOption<T>, choice: T) = Rules.DEFAULT.with(option, choice)

    private fun game(vararg hands: String, deck: String = "G1 G2 G3 G4 G6 G7 G8 G9", pile: String = "R5", rules: Rules = Rules.DEFAULT) =
        Uno.deal(hands.map(::cards), cards(deck), cards(pile), rules)

    private fun UnoState.moves(seat: Seat = turn) = Uno.legalMoves(this, seat)

    private fun UnoState.words(seat: Seat = turn) = moves(seat).filterIsInstance<Move.Say>().map { it.word }

    private fun UnoState.playable() = moves().filterIsInstance<Move.Play>().map { table[hand(turn)][it.positions.single()] }

    private fun UnoState.saying(word: String, seat: Seat = turn) = Uno.making(this, seat, moves(seat).single { it is Move.Say && it.word == word })

    /** Draws the cards that [seat] owes one at a time, all of them or only the so many there are. */
    private fun UnoState.drawing(owed: Int, seat: Seat, cards: Int = owed) =
        (owed downTo owed - cards + 1).fold(this) { state, left -> state.saying("Draw ($left to go)", seat) }

    private fun UnoState.play(text: String) = moves().first { it is Move.Play && table[hand(turn)][it.positions.single()] == card(text) }

    private fun UnoState.playing(text: String) = Uno.making(this, turn, play(text))

    private fun UnoState.held(seat: Seat) = table[hand(seat)]

    private fun UnoState.seen(by: Seat, of: Seat) = Uno.view(this, by).piles.single { it.id == hand(of) }.pieces.filterNotNull()

    private fun UnoState.assertHands(vararg hands: String) = assertEquals(hands.map(::cards), seats(hands.size).map { held(it) })

    private fun UnoState.assertTold(text: String, seat: Seat? = null, sound: Sound? = null) = assertEquals(Notice(text, seat, sound), Uno.notice(this, a))

    @Test
    fun theDeckHas108Cards() {
        val signs = mapOf(CardSign.NUMBER to 76, CardSign.SKIP to 8, CardSign.REVERSE to 8, CardSign.PLUS to 8, CardSign.WILD to 4, CardSign.WILD_DRAW to 4)

        assertEquals(signs, Uno.cards.groupingBy { it.sign }.eachCount())
        assertEquals(listOf(4) + List(9) { 8 }, (0..9).map { number -> Uno.cards.count { it.sign == CardSign.NUMBER && it.number == number } })
    }

    @Test
    fun everyoneIsDealtSevenAndAnyoneMayStartOnANumber() {
        val deals = (1L..40L).map { Uno.start(4, Rules.DEFAULT, it) }

        assertEquals(setOf(List(4) { 7 }), deals.map { deal -> seats(4).map { deal.held(it).size } }.toSet())
        assertEquals(setOf(CardSign.NUMBER), deals.map { it.table[discard].last().sign }.toSet())
        assertEquals(seats(4).toSet(), deals.map { it.turn }.toSet())
    }

    @Test
    fun aCardMatchesByColorNumberOrSymbolAndAWildGoesOnAnything() {
        fun playable(on: String) = game("R1 B5 B6 BS B2 B+ W W4", "R2 R3", pile = on).playable()

        assertEquals(cards("R1 B5 W W4"), playable(on = "R5"))
        assertEquals(cards("R1 BS W W4"), playable(on = "RS"))
        assertEquals("a 2 is no +2", cards("R1 B+ W W4"), playable(on = "R+"))
        assertEquals("a skip is no reverse", cards("R1 W W4"), playable(on = "RR"))
    }

    @Test
    fun onlyTheSeatInTurnPlays() {
        val start = game("R1 B5 B6", "R2 R3", "R6 R7")
        assertEquals(emptyList<Move>(), start.moves(b) + start.moves(c))

        val played = start.playing("R1")
        assertEquals(b to cards("R5 R1"), played.turn to played.table[discard])
        played.assertTold("plays a red 1", a)
    }

    @Test
    fun aDrawnCardThatFitsMayBePlayedAtOnceOrKeptButNoOther() {
        val drew = game("R1 B6 B7", "R2 R3", deck = "G1 R9").saying("Draw")
        assertEquals(cards("R9") to listOf("Keep"), drew.playable() to drew.words())
        assertEquals(b, drew.playing("R9").turn)

        val kept = drew.saying("Keep")
        assertEquals(b to cards("R1 B6 B7 R9"), kept.turn to kept.held(a))
        kept.assertTold("keeps it", a)
    }

    @Test
    fun aDrawnCardThatDoesNotFitEndsTheTurn() {
        val drew = game("R1 B6 B7", "R2 R3", deck = "R9 G1").saying("Draw")

        assertEquals(b to cards("R1 B6 B7 G1"), drew.turn to drew.held(a))
        drew.assertTold("draws a card", a)
    }

    @Test
    fun aSkipMakesTheNextSeatMissATurn() {
        val skipped = game("RS B1 B2", "R2 R3", "R6 R7").playing("RS")

        assertEquals(c, skipped.turn)
        skipped.assertTold("is skipped", b)
        assertEquals("with two, its player goes again", a, game("RS B1 B2", "R2 R3").playing("RS").turn)
    }

    @Test
    fun aReverseTurnsPlayAroundForAllToSee() {
        fun UnoState.assertDirection(words: String, next: Seat) = assertEquals(listOf(Fact(words), Fact("Next", seats = setOf(next))), Uno.facts(this, a).drop(1))

        val start = game("RR B1 B2", "R2 R3 R4", "RR R7 R8")
        start.assertDirection("↻ Clockwise", next = b)

        val reversed = start.playing("RR")
        reversed.assertDirection("↺ Counterclockwise", next = b)
        reversed.assertTold("reverses the direction", a)
        assertEquals(c, reversed.turn)
        assertEquals(b, reversed.playing("R7").turn)

        val again = reversed.playing("RR")
        again.assertDirection("↻ Clockwise", next = b)
        assertEquals(a, again.turn)
    }

    @Test
    fun withTwoAReverseIsASkip() {
        val reversed = game("RR B1 B2", "R2 R3").playing("RR")

        assertEquals(a to true, reversed.turn to reversed.clockwise)
        reversed.assertTold("is skipped", b)
    }

    @Test
    fun aDrawTwoCostsTheNextSeatItsTurn() {
        val hit = game("R+ B1 B2", "R2 R+", "R6 R7").playing("R+")
        assertEquals(b to listOf(Move.Say("Draw (2 to go)", at = listOf(deck))), hit.turn to hit.moves())
        hit.assertTold("has to draw 2", b)

        val one = hit.saying("Draw (2 to go)")
        assertEquals(cards("R2 R+ G9"), one.held(b))
        assertEquals("only the rest of them can follow", listOf(listOf("Draw (1 to go)"), emptyList()), listOf(b, c).map { one.words(it) })
        assertEquals(Fact("Next", seats = setOf(c)), Uno.facts(one, a).last())
        one.assertTold("draws a card, 1 to go", b)

        val drew = one.saying("Draw (1 to go)", b)
        assertEquals(c to cards("R2 R+ G9 G8"), drew.turn to drew.held(b))
        assertEquals(listOf("Draw"), drew.words().takeLast(1))
        drew.assertTold("draws a card", b)
    }

    @Test
    fun aWildIsOfTheColorItsPlayerNames() {
        val laid = game("W B1 B2", "R2 G3 Y4", "R6 R7").playing("W")
        assertEquals(a to colors, laid.turn to laid.words())
        assertEquals(listOf("Name a color", ""), listOf(a, b).map { Uno.view(laid, it).ask })

        val named = laid.saying("Green")
        assertEquals(b to cards("G3"), named.turn to named.playable())
        assertEquals(ColorCard(CardSign.WILD, color = CardColor.GREEN), Uno.view(named, c).piles.single { it.id == discard }.pieces.last())
        assertEquals(Fact("Green"), Uno.facts(named, b).first())
        named.assertTold("says green", a)
    }

    /** Seat a has played a wild +4 and named blue. */
    private fun wildDrawFour(held: String, b: String = "R2 R3", rules: Rules = Rules.DEFAULT) = game("W4 $held", b, "R6 R7", rules = rules).playing("W4").saying("Blue")

    @Test
    fun aWildDrawFourIsTakenOrChallenged() {
        val hit = wildDrawFour("B1 B2")
        assertEquals(b to listOf("Challenge", "Draw (4 to go)"), hit.turn to hit.words())
        hit.assertTold("has to draw 4 or challenge", b)

        val taken = hit.drawing(4, b)
        assertEquals(c to 6, taken.turn to taken.held(b).size)
    }

    @Test
    fun aBluffThatIsChallengedCostsItsPlayerTheFourAndTheChallengerPlays() {
        val exposed = wildDrawFour("R1 B2").saying("Challenge")
        exposed.assertTold("bluffed and has to draw 4", a, Sound.BUST)
        assertEquals("the rest wait", emptyList<Move>() to setOf(a), exposed.moves(b) to Uno.waitingOn(exposed, setOf(a)))

        val paid = exposed.drawing(4, a)
        assertEquals(b to listOf(6, 2), paid.turn to listOf(a, b).map { paid.held(it).size })
        assertEquals("on the color that was named", emptyList<ColorCard>() to listOf("Draw"), paid.playable() to paid.words())
    }

    @Test
    fun aChallengeOfNoBluffCostsTheChallengerSixAndItsTurn() {
        // The 5 and the wild would have fit, but only the color counts
        val wrong = wildDrawFour("B5 W").saying("Challenge")
        wrong.assertTold("was wrong and has to draw 6", b, Sound.BUST)

        assertEquals(c to 8, wrong.drawing(6, b).run { turn to held(b).size })
    }

    @Test
    fun drawCardsStackUnderThatRuleEachOnItsOwnKind() {
        val rules = with(Uno.stack, true)
        val two = game("R+ B1 B2", "B+ W4 R3", "R6 R7", rules = rules).playing("R+")
        assertEquals(cards("B+") to listOf("Draw (2 to go)"), two.playable() to two.words())

        val four = two.playing("B+")
        assertEquals(c to listOf("Draw (4 to go)"), four.turn to four.words())

        val wild = wildDrawFour("R1 B2", b = "W4 B+ B3", rules)
        assertEquals(cards("W4") to listOf("Challenge", "Draw (4 to go)"), wild.playable() to wild.words())
        assertEquals("one added to another cannot be challenged", listOf("Draw (8 to go)"), wild.playing("W4").saying("Red").words())

        val late = game("W4 B1", "W4 B2", "R6 R7", rules = rules).playing("W4").saying("Uno!").saying("Blue")
        assertTrue("one seat's Uno is not the next one's", "Uno!" in late.words())
    }

    @Test
    fun aSeatDrawsUntilItCanPlayUnderThatRuleAndThenPlaysThat() {
        fun start(deck: String, pile: String = "R5") = game("B6 B7 B8", "R2 R3", deck = deck, pile = pile, rules = with(Uno.drawUntil, true))

        val one = start("R1 R9 G1").saying("Draw")
        assertEquals("one at a time", listOf(a to cards("B6 B7 B8 G1"), a to listOf("Draw")), listOf(one.turn to one.held(a), one.turn to one.words()))

        val drew = one.saying("Draw")
        assertEquals(cards("R9") to emptyList<String>(), drew.playable() to drew.words())
        drew.assertTold("draws a card", a)
        assertEquals("from the discards too", cards("R9"), start("G1", pile = "R9 R5").saying("Draw").saying("Draw").playable())
        assertEquals("or until there are none", listOf("Pass"), start("G2 G1").saying("Draw").saying("Draw").words())
        assertEquals("but not with one to play already", emptyList<String>(), start("G1").copy(named = CardColor.BLUE).words())
    }

    @Test
    fun tapsAreHeldButWhereASeatCanOnlyDraw() {
        fun UnoState.holdsTaps(seat: Seat = turn) = Uno.view(this, seat).holdsTaps

        val two = game("R+ B1 B2", "R2 R+", "R6 R7").playing("R+")
        assertFalse("a draw two", two.holdsTaps())
        assertFalse("the rest of it", two.saying("Draw (2 to go)").holdsTaps(b))

        val four = wildDrawFour("B1 B2")
        assertTrue("four that may be challenged", four.holdsTaps())
        assertFalse("the rest of them", four.saying("Draw (4 to go)").holdsTaps(b))
        assertTrue("a draw two that may be stacked", game("R+ B1 B2", "B+ R3", rules = with(Uno.stack, true)).playing("R+").holdsTaps())

        val none = game("B6 B7 B8", "R2 R3", deck = "R9 G1", rules = with(Uno.drawUntil, true))
        assertFalse("nothing to play", none.holdsTaps())
        assertFalse("nor yet", none.saying("Draw").holdsTaps())
        assertTrue("a card that fits", none.saying("Draw").saying("Draw").holdsTaps())
        assertTrue("one to play or keep", game("B6 B7 B8", "R2 R3", deck = "R9").saying("Draw").holdsTaps())

        assertTrue("someone to catch", game("R1 B2", "B3 B4", "R6 R7").playing("R1").holdsTaps())
    }

    @Test
    fun aSevenSwapsHandsWithAnotherSeatUnderThatRule() {
        val rules = with(Uno.sevenZero, true)
        val laid = game("R7 B1 B2", "R2 R3", "R6 Y7 Y8", rules = rules).playing("R7")
        assertEquals(listOf(b, c).map { Move.Take(hand(it), hand(a)) }, laid.moves())

        val swapped = Uno.making(laid, a, Move.Take(hand(c), hand(a)))
        swapped.assertHands("R6 Y7 Y8", "R2 R3", "B1 B2")
        assertEquals(b, swapped.turn)

        game("R7 B1 B2", "R2 R3", rules = rules).playing("R7").assertHands("R2 R3", "B1 B2")
        assertEquals("without it, play goes on", b, game("R7 B1 B2", "R2 R3").playing("R7").turn)
    }

    @Test
    fun aZeroPassesEveryHandOnTheWayPlayGoesUnderThatRule() {
        val start = game("R0 B1 B2", "R2 R3", "R6 Y7 Y8", rules = with(Uno.sevenZero, true))

        start.playing("R0").assertHands("R6 Y7 Y8", "B1 B2", "R2 R3")
        start.copy(clockwise = false).playing("R0").assertHands("R2 R3", "R6 Y7 Y8", "B1 B2")
        assertNull("nobody forgot Uno", game("R0 B1 B2", "R2 R3", "R6", rules = with(Uno.sevenZero, true)).playing("R0").silent)
    }

    @Test
    fun aSeatThatSaysUnoBeforeItPlaysCannotBeCaught() {
        val start = game("R1 B2", "R2 R3 R4", "R6 R7 R8")
        assertEquals(listOf("Uno!", "Draw"), start.words())
        assertNull("there is nothing to race for", Uno.prompt(start, a, uno))
        assertFalse("only with a card to play", "Uno!" in game("B1 B2", "R2 R3").words())
        assertFalse("only with two cards", "Uno!" in game("R1 R2 R3", "R2 R3").words())

        val said = start.saying("Uno!")
        said.assertTold("says Uno!", a, Sound.CHEER)

        val played = said.playing("R1")
        assertNull(played.silent)
        assertEquals(Fact("Uno!", seats = setOf(a)), Uno.facts(played, b).last())
    }

    @Test
    fun aSeatThatForgotRacesTheOthersUntilTheNextOneMoves() {
        val silent = game("R1 B2", "R2 R3 R4", "R6 R7 R8").playing("R1")
        val didNot = Move.Say("Didn't say Uno!", at = listOf(hand(a)))

        assertEquals("before any other word", listOf(uno, didNot, didNot), seats(3).map { silent.moves(it).first() })
        assertEquals(setOf<Any?>(a), setOf(Uno.prompt(silent, a, uno), Uno.prompt(silent, c, didNot)))
        assertEquals("play waits on the turn alone", setOf(b), Uno.waitingOn(silent, seats(3).toSet()))

        val another = game("R1 B2", "R2 R3", "R6 R7 R8").playing("R1")
        assertEquals("not one that the next says for itself", a, Uno.play(another, b, uno).silent)

        val over = listOf(silent.saying("Uno!", a), silent.playing("R2"), silent.saying("Draw"), silent.saying("Didn't say Uno!", c))
        assertEquals(listOf(null, null, null, null), over.map { it.silent })
    }

    @Test
    fun aSeatThatIsCaughtDrawsTwoAndPlayGoesOn() {
        fun caught(last: String) = game("$last B2", "R2 R3 R4", "R6 R7 R8").playing(last).saying("Didn't say Uno!", c)

        val caught = caught("R1")
        caught.assertTold("forgot Uno and has to draw 2", a, Sound.BUST)
        assertFalse(Uno.facts(caught, b).any { it.label == "Uno!" })
        assertEquals(b to 3, caught.drawing(2, a).run { turn to held(a).size })

        assertEquals("a color can wait", "", Uno.view(caught("W"), a).ask)
        assertEquals("it still names one", a to colors, caught("W").drawing(2, a).run { turn to words() })
        assertEquals("and the next still draws", b to listOf("Draw (2 to go)"), caught("R+").drawing(2, a).run { turn to words() })
        assertEquals("or challenges", listOf("Challenge", "Draw (4 to go)"), caught("W4").drawing(2, a).saying("Blue").words())
    }

    @Test
    fun aSeatThatSaidUnoButDrewHasToSayItAgain() {
        val drew = game("R1 B2", "R3 R4", deck = "G1 G2 G3").saying("Uno!").saying("Draw")

        assertFalse(drew.said)
        assertFalse(Uno.facts(drew, b).any { it.label == "Uno!" })
    }

    @Test
    fun oneHandIsTheGameAndTheRestArePlacedByWhatTheyHold() {
        val start = game("R1", "R9 R3", "B1 B2")
        val out = Uno.play(start, a, start.play("R1"))
        out.assertTold("is out of cards!", a, Sound.CHEER)
        assertNull("the last card is seen first", Uno.outcome(out))
        assertEquals(emptySet<Seat>(), Uno.waitingOn(out, emptySet()))

        val won = checkNotNull(Uno.onward(out))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(c), setOf(b))), Uno.outcome(won))
        won.assertTold("wins the game", a)

        assertEquals("even from one who holds nothing that counts", outcomeOf(listOf(setOf(a), setOf(b))), Uno.outcome(game("R1", "B0").playing("R1")))
    }

    @Test
    fun goingOutOnADrawCardStillMakesTheNextSeatDraw() {
        for ((last, count) in mapOf("R+" to 2, "W4" to 4)) {
            val over = game(last, "R9 R3", "B1 B2").playing(last)

            assertEquals(Stage.OVER to 2 + count, over.stage to over.held(b).size)
        }
    }

    @Test
    fun whoeverGoesOutScoresWhatTheOthersHoldUntilOneHasEnough() {
        val start = game("R1", "R9 RS W", "B0 B+ W4", deck = "G1 ".repeat(20), rules = with(Uno.target, 200))
        val won = start.playing("R1")
        won.assertTold("goes out and scores 149", a)
        assertNull(Uno.outcome(won))
        assertEquals("every hand is shown", cards("B0 B+ W4"), won.seen(by = a, of = c))
        assertTrue(Fact("Score", "149", setOf(a)) in Uno.facts(won, b))

        val again = won.copy(starter = a).saying("Next hand", c)
        assertEquals("another seat starts", b, again.turn)
        assertEquals(emptyList<Piece>(), again.seen(by = a, of = c))

        val enough = start.copy(scores = mapOf(setOf(a) to 60, setOf(b) to 70, setOf(c) to 0)).playing("R1")
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b), setOf(c))), Uno.outcome(enough))
    }

    @Test
    fun theDiscardsUnderTheTopMakeANewDeckWhenItRunsOut() {
        val dry = game("R1 B2 B3", "Y2 Y3 Y4", "R6 R7 R8", deck = "G1", pile = "Y1 W R5")
        val drawn = Uno.play(dry, a, dry.moves().last())
        assertEquals("not before it is seen", emptyList<ColorCard>(), drawn.table[deck])

        val shuffled = checkNotNull(Uno.onward(drawn))
        assertEquals(cards("Y1 W").toSet() to cards("R5"), shuffled.table[deck].toSet() to shuffled.table[discard])
    }

    @Test
    fun aWildOnTopKeepsItsColorThroughAShuffle() {
        val dry = game("R1 B2 B3", "Y2 G3 Y4", deck = "B1", pile = "Y1 W").copy(named = CardColor.GREEN)

        assertEquals(cards("G3"), dry.saying("Draw").playable())
    }

    @Test
    fun withNothingLeftToDrawASeatPassesAndIsMadeToDrawNoMore() {
        assertEquals(listOf("Pass"), game("B1 B2 B3", "R2 R3", deck = "").words())

        val taken = game("W4 B1 B2", "R2 R3", "R6 R7", deck = "G1").playing("W4").saying("Blue").drawing(4, b, cards = 2)
        assertEquals("the red 5 was all there was to shuffle", cards("R2 R3 G1 R5"), taken.held(b))
        assertEquals(c, taken.turn)
    }

    @Test
    fun whoeverIsCaughtIsToldToHaveForgottenAndToHaveDrawnEachCard() {
        val start = game("R1 B2", "R2")
        fun draw(owed: Int) = a to Move.Say("Draw ($owed to go)", at = listOf(Uno.deck))

        val told = Uno.results(start, players = 2, a to start.play("R1"), b to Move.Say("Didn't say Uno!", at = listOf(hand(a))), draw(2), draw(1), b to Move.Play(hand(b), listOf(0), Uno.discard, word = "Play"))

        assertEquals(listOf(1, 0), told.line("Forgot Uno"))
        assertEquals(listOf(2, 0), told.line("Cards drawn"))
        assertEquals(listOf(3, 1), told.line("Most cards held"))
    }
}
