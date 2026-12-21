package com.sqftware.gamenight.games.shithead

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShitheadContractTest : CardGameContract<ShitheadState>(Shithead) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Shithead.decks], rules[Shithead.jokers])

    /** Left to chance alone, a seat plays a king as readily as a 3, and about 1% of games run past the contract's bound. */
    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** There are more tables to try than in any other game, and several decks take long to play out. */
    override val seeds = 1L..1L

    @Test
    fun onceTheGameHasStartedOnlyTheSeatWhoseTurnItIsActsAndItMayAlwaysTakeThePile() = everyMatch { match, told ->
        val turn = match.state.turn ?: return@everyMatch

        if (match.outcome == null && match.onward == null) {
            assertEquals(told, setOf(turn), match.toAct)
            assertEquals(told, match.state.table[Shithead.pile].isNotEmpty(), match.snapshot(turn).moves.any { it is Move.Take })
        }
    }

    @Test
    fun noHandIsShortOfThreeWhileTheDeckLasts() = everyMatch { match, told ->
        val table = match.state.table

        if (table[Shithead.deck].isNotEmpty()) {
            assertEquals(told, emptyList<Seat>(), match.seats.filter { table[Shithead.hand(it)].size < 3 })
        }
    }
}

/** Cards are written bottom first, so the top of the pile is the last card written. */
class ShitheadTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** The default rules without the swapping, so that a test's seats play straight from the cards it deals them. */
    private val plain = Rules.DEFAULT.with(Shithead.chooseFaceUp, false)

    private fun seat(hand: String = "", faceUp: String = "", blind: String = "") = Dealt(cards(blind), cards(faceUp), cards(hand))

    /** A game under way with [turn] to play, whoever would have started it. */
    private fun game(vararg seats: Dealt, pile: String = "", deck: String = "", rules: Rules = plain, turn: Seat = a) =
        Shithead.deal(seats.toList(), cards(deck), cards(pile), rules).copy(turn = turn)

    private fun take(seat: Seat) = Move.Take(Shithead.pile, Shithead.hand(seat))

    private fun ShitheadState.making(seat: Seat, move: Move) = Shithead.making(this, seat, move)

    private fun handPlay(seat: Seat, positions: List<Int>, most: Int) = Move.Play(Shithead.hand(seat), positions, Shithead.pile, most)

    /** [seat] plays the cards written, from its hand or failing one from its face-up cards. */
    private fun ShitheadState.playing(seat: Seat, text: String): ShitheadState {
        val from = listOf(Shithead.hand(seat), Shithead.faceUp(seat)).first { table[it].isNotEmpty() }
        val written = cards(text)
        val positions = written.map { table[from].indexOf(it) }.sorted()
        val held = table[from].count { it.rank == written.first().rank }

        return making(seat, if (from == Shithead.hand(seat)) handPlay(seat, positions, held) else Move.Play(from, positions, Shithead.pile))
    }

    private fun ShitheadState.readying(seats: List<Seat>) = seats.fold(this) { state, seat -> state.making(seat, Move.Say("Ready")) }

    /** The seats that may start the game. */
    private val ShitheadState.racing get() = seats(players).filter { Shithead.legalMoves(this, it).isNotEmpty() }

    private fun ShitheadState.places(pile: PileId) = table.viewFor(a).single { it.id == pile }.places

    private fun ShitheadState.turningBlind(seat: Seat, position: Int) = making(seat, Move.Play(Shithead.blind(seat), listOf(position), Shithead.pile))

    private fun ShitheadState.taking(seat: Seat) = making(seat, take(seat))

    /** The plays [seat] is offered, each as all the cards it may be made with. */
    private fun ShitheadState.offered(seat: Seat): Set<List<Card>> = Shithead.legalMoves(this, seat).filterIsInstance<Move.Play>().map { move ->
        move.positions.map { table[move.from][it] }
    }.toSet()

    private fun plays(vararg written: String) = written.map(::cards).toSet()

    private fun ShitheadState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    @Test
    fun eachSeatIsDealtThreeBlindThreeFaceUpAndThreeInHand() {
        val dealt = Shithead.start(players = 4, Rules.DEFAULT, seed = 1)

        for (seat in seats(4)) {
            assertEquals(listOf(3, 3, 3), listOf(Shithead.blind(seat), Shithead.faceUp(seat), Shithead.hand(seat)).map { dealt.table[it].size })
        }
        assertEquals(16, dealt.table[Shithead.deck].size)
        assertNull(dealt.turn)
    }

    @Test
    fun moreThanFivePlayersOrAHouseRuleBringMoreDecks() {
        fun cards(players: Int, rules: Rules = Rules.DEFAULT) = Match.start(Shithead, players, rules, seed = 1).state.table.cards.size

        assertEquals(52, cards(players = 5))
        assertEquals(listOf(104, 104, 156, 156, 208, 208), listOf(6, 10, 11, 13, 14, 16).map { cards(it) })
        assertEquals(listOf(52, 104, 156, 208), (1..4).map { cards(players = 2, Rules.DEFAULT.with(Shithead.decks, it)) })
        assertEquals(listOf(104, 104, 156, 208), (1..4).map { cards(players = 6, Rules.DEFAULT.with(Shithead.decks, it)) })
        assertEquals(108, cards(players = 8, Rules.DEFAULT.with(Shithead.jokers, true)))
    }

    @Test
    fun everySeatSwapsCardsOfItsHandForItsFaceUpOnesUntilItIsReady() {
        val dealt = Shithead.deal(listOf(seat("3C 4C KC", faceUp = "5C 6C AC"), seat("4D 5D 6D", faceUp = "9D JD QD")))
        val swap = Move.Swap(Shithead.hand(a), 2, Shithead.faceUp(a), 0)

        val swapped = dealt.making(a, swap)

        swapped.assertPile("3C 4C 5C", Shithead.hand(a))
        swapped.assertPile("KC 6C AC", Shithead.faceUp(a))
        assertEquals(dealt, swapped.making(a, swap))
        assertEquals(10, Shithead.legalMoves(swapped, a).size)

        val oneReady = swapped.readying(listOf(b))

        assertEquals(emptyList<Move>(), Shithead.legalMoves(oneReady, b))
        assertEquals(10, Shithead.legalMoves(oneReady, a).size)
    }

    @Test
    fun onlyASeatThatIsNotReadyIsToldToSwapAndOnceAllAreEverySeatIsToldWhatStarts() {
        val dealt = Shithead.deal(listOf(seat("3C 4C KC", faceUp = "5C 6C AC"), seat("4D 5D 6D", faceUp = "9D JD QD")))
        fun ShitheadState.told() = listOf(a, b).map { Shithead.view(this, it).notice }
        val swap = Notice("Swap cards, then tap Ready")

        assertEquals(listOf(swap, swap), dealt.told())
        assertEquals(listOf(swap, null), dealt.readying(listOf(b)).told())
        assertEquals(List(2) { Notice("First to play a 3 starts") }, dealt.readying(listOf(b, a)).told())
        assertEquals(List(2) { Notice("plays a 3", a) }, dealt.readying(listOf(b, a)).playing(a, "3C").told())
    }

    @Test
    fun seatsThatAreReadyAtTheSameMomentAllAre() {
        val start = Match.start(Shithead, players = 3, Rules.DEFAULT, seed = 1)

        // Everyone answers the first snapshot, as when three phones are tapped together
        val allReady = seats(3).fold(start) { match, seat -> match.play(seat, Move.Say("Ready"), seen = 0)!! }

        assertEquals(seats(3).toSet(), allReady.state.ready)
    }

    @Test
    fun theFirstOfSeveralSeatsToPlayTheLowestCardStartsAndTheOthersAreTooLate() {
        val dealt = Match.start(Shithead, players = 5, plain, seed = generateSequence(1L) { it + 1 }.first { seed -> Shithead.start(5, plain, seed).racing.size > 1 })
        val (slower, faster) = dealt.able.toList()

        val lowest = dealt.snapshot(faster).moves.single() as Move.Play
        val started = dealt.play(faster, lowest, seen = 0)!!

        assertNull(started.play(slower, dealt.snapshot(slower).moves.first(), seen = 0))
        assertEquals(lowest.positions.size, started.state.table[Shithead.pile].size)
    }

    @Test
    fun aNewcomerIsToldOfEachHouseRuleOnlyWhereItIsOn() {
        val phrases = mapOf(
            Shithead.chooseFaceUp to "Before play, you can swap",
            Shithead.twoResets to "A 2 can go on anything",
            Shithead.tenBurns to "A 10 can go on anything",
            Shithead.fourOfAKindBurns to "Four of a kind",
            Shithead.underOnAnything to "A 7 can go on anything",
            Shithead.eightSkips to "An 8 skips",
            Shithead.jokers to "A joker can go on anything",
        )
        assertEquals(Shithead.options.filterIsInstance<RuleOption.Switch>(), phrases.keys.toList())

        for ((option, phrase) in phrases) {
            val told = listOf(true, false).filter { on -> phrase in Shithead.howToPlay(Rules.DEFAULT.with(Shithead.playUnder, 7).with(option, on)).joinToString() }
            assertEquals(option.label, listOf(true), told)
        }
    }

    @Test
    fun aNewcomerIsToldOnceWhatBurningIsAndNothingOfSpecialCardsWhereThereAreNone() {
        fun told(vararg off: RuleOption.Switch) = Shithead.howToPlay(off.fold(Rules.DEFAULT) { rules, option -> rules.with(option, false) })
        fun List<Lesson>.sayWhatBurningIs() = joinToString().split("out of the game").size - 1

        assertEquals(1, told().sayWhatBurningIs())
        assertEquals(1, told(Shithead.tenBurns).sayWhatBurningIs())
        assertEquals(told().size - 1, told(Shithead.twoResets, Shithead.tenBurns, Shithead.fourOfAKindBurns).size)
    }

    @Test
    fun everySeatWithTheLowestCardInAnyHandMayStartAndOnlyWithThatRank() {
        val dealt = Shithead.deal(listOf(seat("9H KS 5D", faceUp = "3D"), seat("4C 4S QD"), seat("4D AS AD")), rules = plain)

        assertEquals(listOf(b, c), dealt.racing)
        assertEquals(plays("4C 4S"), dealt.offered(b))
        assertEquals(plays("4D"), dealt.offered(c))

        val started = dealt.playing(c, "4D")

        assertEquals(a, started.turn)
        assertEquals(emptyList<Move>(), Shithead.legalMoves(started, b))
    }

    @Test
    fun aRankAHouseRuleGivesAPowerIsNoLowCardToStartWith() {
        val seats = listOf(seat("2C 10D KS"), seat("7C JD QS"), seat("8C QD AS"))
        fun starters(rules: Rules, dealt: List<Dealt> = seats) = Shithead.deal(dealt, rules = rules).racing

        assertEquals(listOf(b), starters(plain))
        assertEquals(listOf(a), starters(plain.with(Shithead.twoResets, false)))
        assertEquals(listOf(c), starters(plain.with(Shithead.playUnder, 7)))
        assertEquals(listOf(b), starters(plain.with(Shithead.playUnder, 7).with(Shithead.eightSkips, true)))

        val withATen = listOf(seat("JC QD KS"), seat("10C KD AS"))
        assertEquals(listOf(a), starters(plain, withATen))
        assertEquals(listOf(b), starters(plain.with(Shithead.tenBurns, false), withATen))
    }

    @Test
    fun theFirstSeatStartsWithAnythingWhereEveryCardInHandHasAPower() {
        val dealt = Shithead.deal(listOf(seat("2C 10D 2D"), seat("2H 10H 10S")), rules = plain)

        assertEquals(a, dealt.turn)
        assertEquals(plays("2C 2D", "10D"), dealt.offered(a))
    }

    @Test
    fun aSeatPlaysOneOrMoreCardsOfOneRankThatMatchOrBeatTheTopOfThePile() {
        val game = game(seat("9S 5C 9D KD"), seat("3C"), pile = "9H")

        assertEquals(plays("9S 9D", "KD"), game.offered(a))
        assertEquals(emptyList<Move>(), Shithead.legalMoves(game, b))

        val played = game.playing(a, "9S 9D")

        played.assertPile("9H 9S 9D", Shithead.pile)
        played.assertPile("5C KD", Shithead.hand(a))
        assertEquals(b, played.turn)
    }

    @Test
    fun theTableIsToldWhatEachPlayWasAsAPlayerWouldSayIt() {
        val rules = plain.with(Shithead.tenBurns, false).with(Shithead.fourOfAKindBurns, false)
        fun told(hand: String, played: String = hand) = Shithead.notice(game(seat("$hand 3H"), seat("3C"), rules = rules).playing(a, played), a)

        assertEquals(Notice("plays a 4", a), told("4C"))
        assertEquals(Notice("plays an 8", a), told("8C"))
        assertEquals(Notice("plays a 10", a), told("10C"))
        assertEquals(Notice("plays a jack", a), told("JC"))
        assertEquals(Notice("plays a queen", a), told("QC"))
        assertEquals(Notice("plays a king", a), told("KC"))
        assertEquals(Notice("plays an ace", a), told("AC"))
        assertEquals(Notice("plays an ace", a), told("AC AD", played = "AD"))
        assertEquals(Notice("plays two 8s", a), told("8C 8D"))
        assertEquals(Notice("plays three aces", a), told("AC AD AH"))
        assertEquals(Notice("plays four kings", a), told("KC KD KH KS"))
        assertEquals(Notice("plays a 9", a), Shithead.notice(game(seat(faceUp = "9S KD"), seat("3C")).playing(a, "9S"), a))
    }

    @Test
    fun anyNumberOfTheCardsHeldOfOneRankArePlayedTogether() {
        val game = game(seat("9C 9D 9H KS"), seat("3C"))

        assertEquals(plays("9C 9D 9H", "KS"), game.offered(a))
        game.playing(a, "9D").assertPile("9D", Shithead.pile)
        game.playing(a, "9C 9H").assertPile("9C 9H", Shithead.pile)
        game.playing(a, "9C 9D 9H").assertPile("9C 9D 9H", Shithead.pile)
    }

    @Test
    fun everyCardOfARankInFourDecksIsOfferedAsOnePlay() {
        val nines = List(4) { "9C 9D 9H 9S" }.joinToString(" ")
        val game = game(seat(nines), seat("3C"))

        assertEquals(listOf(handPlay(a, (0..15).toList(), most = 16)), Shithead.legalMoves(game, a))
        assertEquals(11, game.making(a, handPlay(a, (0..4).toList(), most = 16)).table[Shithead.hand(a)].size)
    }

    @Test
    fun anEmptyPileTakesAnything() {
        assertEquals(plays("3C", "KD"), game(seat("3C KD"), seat("4C")).offered(a))
    }

    @Test
    fun aHandIsDrawnBackUpToThreeAfterAPlayFromItWhileTheDeckLasts() {
        val drewTwo = game(seat("5C 5D 9S"), seat("4C"), deck = "JC QC KC").playing(a, "5C 5D")

        drewTwo.assertPile("9S KC QC", Shithead.hand(a))
        drewTwo.assertPile("JC", Shithead.deck)

        val drewTheLast = drewTwo.copy(turn = a).playing(a, "9S")

        drewTheLast.assertPile("KC QC JC", Shithead.hand(a))
        drewTheLast.assertPile("", Shithead.deck)
        drewTheLast.copy(turn = a).playing(a, "JC").assertPile("KC QC", Shithead.hand(a))
    }

    @Test
    fun aHandOfThreeOrMoreDrawsNothing() {
        val played = game(seat("5C 6C 7C 9S"), seat("4C"), deck = "JC QC KC").playing(a, "5C")

        played.assertPile("6C 7C 9S", Shithead.hand(a))
        played.assertPile("JC QC KC", Shithead.deck)
    }

    @Test
    fun aSeatThatCanPlayNothingMustTakeThePileAndOneThatCanMay() {
        val stuck = game(seat("4C 9D"), seat("3C"), pile = "5C KH")

        assertEquals(listOf(take(a)), Shithead.legalMoves(stuck, a))

        val took = stuck.taking(a)

        took.assertPile("4C 9D 5C KH", Shithead.hand(a))
        took.assertPile("", Shithead.pile)
        assertEquals(b, took.turn)
        assertEquals(Notice("takes the pile", a), Shithead.notice(took, a))

        game(seat("4C AD"), seat("3C"), pile = "5C KH").taking(a).assertPile("4C AD 5C KH", Shithead.hand(a))
        game(seat(faceUp = "AD"), seat("3C"), pile = "KH").taking(a).assertPile("KH", Shithead.hand(a))
        game(seat(blind = "AD"), seat("3C"), pile = "KH").taking(a).assertPile("KH", Shithead.hand(a))
    }

    @Test
    fun aSeatPlaysFromItsHandThenOneFaceUpCardAtATimeThenOneBlindCardAtATime() {
        val holding = game(seat(hand = "5C", faceUp = "6D 9S 6H", blind = "KC QC JC"), seat("3C"))

        assertEquals(plays("5C"), holding.offered(a))

        val onFaceUp = holding.playing(a, "5C").copy(turn = a)

        assertEquals(plays("6D", "6H", "9S"), onFaceUp.offered(a))

        val onBlind = onFaceUp.playing(a, "6D").copy(turn = a).playing(a, "6H").copy(turn = a).playing(a, "9S").copy(turn = a)

        onBlind.assertPile("5C 6D 6H 9S", Shithead.pile)
        assertEquals(List(3) { Move.Play(Shithead.blind(a), listOf(it), Shithead.pile) } + take(a), Shithead.legalMoves(onBlind, a))
    }

    @Test
    fun theCardsOnTheTableStayInTheirPlacesAsOthersArePlayed() {
        val faceUp = game(seat(faceUp = "6D 9S 6H", blind = "KC QC JC"), seat("3C")).playing(a, "9S")
        val blind = game(seat(blind = "KC QC JC"), seat("3C")).turningBlind(a, 0).copy(turn = a).turningBlind(a, 0).taking(a)

        assertEquals(listOf(0, 2), faceUp.places(Shithead.faceUp(a)))
        assertEquals(listOf(0, 1, 2), faceUp.places(Shithead.blind(a)))
        // The queen did not go on the king, so it was taken with the pile
        assertEquals(listOf(2), blind.places(Shithead.blind(a)))
    }

    @Test
    fun aSeatThatTakesThePileWithFaceUpCardsLeftPlaysOutItsHandBeforeThem() {
        val stuck = game(seat(faceUp = "4C 6C", blind = "KC"), seat("3C"), pile = "9H 9S")

        assertEquals(listOf(take(a)), Shithead.legalMoves(stuck, a))

        val took = stuck.taking(a).copy(turn = a)

        took.assertPile("4C 6C", Shithead.faceUp(a))
        assertEquals(plays("9H 9S"), took.offered(a))
    }

    @Test
    fun aSeatWithOnlyBlindCardsSetsAsideWhichItTurnsOverNext() {
        fun premoves(waiting: Dealt) = Shithead.premoves(game(seat("5C 6C"), waiting, pile = "4H"), b)

        assertEquals(List(2) { Premove(Move.Play(Shithead.blind(b), listOf(it), Shithead.pile)) }, premoves(seat(blind = "KC 4D")))
        assertEquals("with cards to choose from", emptyList<Premove>(), premoves(seat(faceUp = "9C", blind = "KC 4D")))
        assertEquals("out", emptyList<Premove>(), premoves(seat()))
    }

    @Test
    fun aBlindCardThatGoesOnThePileIsPlayedAndTheTableIsToldWhatItWas() {
        val turned = game(seat(blind = "KC 4D"), seat("3C"), pile = "9H").turningBlind(a, 0)

        turned.assertPile("9H KC", Shithead.pile)
        turned.assertPile("4D", Shithead.blind(a))
        turned.assertPile("", Shithead.hand(a))
        assertEquals(b, turned.turn)
        assertEquals(Notice("turns over K♣", a), Shithead.notice(turned, a))
    }

    @Test
    fun aBlindCardThatDoesNotGoOnThePileLiesThereUntilItsSeatTakesThemAll() {
        for (blind in listOf("4D KC", "4D")) {
            val turned = game(seat(blind = blind), seat("3C"), pile = "5S 9H").turningBlind(a, 0)

            turned.assertPile("5S 9H 4D", Shithead.pile)
            assertEquals(Notice("turns over 4♦ and has to take the pile", a), Shithead.notice(turned, a))
            assertEquals(listOf(listOf(take(a)), emptyList()), listOf(a, b).map { Shithead.legalMoves(turned, it) })
            assertNull(Shithead.outcome(turned))

            val took = turned.taking(a)

            took.assertPile("5S 9H 4D", Shithead.hand(a))
            took.assertPile("", Shithead.pile)
            assertEquals(b, took.turn)
            assertEquals(listOf(Move.Play(Shithead.hand(b), listOf(0), Shithead.pile, most = 1)), Shithead.legalMoves(took, b))
        }
    }

    @Test
    fun aBlindCardAndABurnAreSeenBeforeAnythingComesOfThem() {
        val blind = Shithead.play(game(seat(blind = "10C 4D"), seat("3C"), pile = "9H"), a, Move.Play(Shithead.blind(a), listOf(0), Shithead.pile))

        blind.assertPile("9H 10C", Shithead.pile)
        assertEquals(Notice("turns over 10♣", a), Shithead.notice(blind, b))

        val burning = Shithead.onward(blind)!!

        burning.assertPile("9H 10C", Shithead.pile)
        assertEquals(Notice("burns the pile with 10♣", a), Shithead.notice(burning, b))

        val burned = Shithead.onward(burning)!!

        burned.assertPile("9H 10C", Shithead.burned)
        assertNull(Shithead.onward(burned))
    }

    @Test
    fun aBlindCardThatBurnsThePileIsNamedAsItGoes() {
        val burned = game(seat(blind = "10S 4D"), seat("3C"), pile = "KH").turningBlind(a, 0)

        burned.assertPile("KH 10S", Shithead.burned)
        assertEquals(a, burned.turn)
        assertEquals(Notice("burns the pile with 10♠", a), Shithead.notice(burned, a))
    }

    @Test
    fun aBlindCardWithAPowerIsNamedWithWhatItDid() {
        val rules = plain.with(Shithead.playUnder, 7).with(Shithead.eightSkips, true)

        val skipped = game(seat(blind = "8C 4D"), seat("3C"), seat("4C"), pile = "5H", rules = rules).turningBlind(a, 0)
        val limited = game(seat(blind = "7C 4D"), seat("3C"), pile = "5H", rules = rules).turningBlind(a, 0)

        assertEquals(c, skipped.turn)
        assertEquals(Notice("is skipped by 8♣", b), Shithead.notice(skipped, a))
        assertEquals(Notice("turns over 7♣: next must be 7 or lower", a), Shithead.notice(limited, a))
    }

    @Test
    fun aTwoGoesOnAnythingAndAnythingGoesOnIt() {
        val game = game(seat("2C 5D"), seat("3C"), pile = "KH")

        assertEquals(plays("2C"), game.offered(a))
        assertEquals(plays("3C"), game.playing(a, "2C").offered(b))
    }

    @Test
    fun withTwoResetsOffATwoIsTheLowestCard() {
        val game = game(seat("2C 5D"), seat("3C"), pile = "KH", rules = plain.with(Shithead.twoResets, false))

        assertEquals(listOf(take(a)), Shithead.legalMoves(game, a))
    }

    @Test
    fun aTenGoesOnAnythingBurnsThePileAndItsSeatPlaysAgain() {
        val burned = game(seat("10C 5D"), seat("3C"), pile = "KH AS").playing(a, "10C")

        burned.assertPile("", Shithead.pile)
        burned.assertPile("KH AS 10C", Shithead.burned)
        assertEquals(a, burned.turn)
        assertEquals(plays("5D"), burned.offered(a))
        assertEquals(Notice("burns the pile with a 10", a), Shithead.notice(burned, a))
    }

    @Test
    fun withTenBurnsOffATenIsAnOrdinaryCard() {
        val rules = plain.with(Shithead.tenBurns, false)

        assertEquals(listOf(take(a)), Shithead.legalMoves(game(seat("10C 5D"), seat("3C"), pile = "KH", rules = rules), a))

        val played = game(seat("10C 5D"), seat("3C"), pile = "9H", rules = rules).playing(a, "10C")

        played.assertPile("9H 10C", Shithead.pile)
        assertEquals(b, played.turn)
        assertEquals(Notice("plays a 10", a), Shithead.notice(played, a))
    }

    @Test
    fun fourOfAKindOnTopBurnsThePileHoweverTheyGotThere() {
        val completed = game(seat("9C KD"), seat("3C"), pile = "5C 9H 9S 9D").playing(a, "9C")

        completed.assertPile("", Shithead.pile)
        completed.assertPile("5C 9H 9S 9D 9C", Shithead.burned)
        assertEquals(a, completed.turn)
        assertEquals(Notice("burns the pile with a 9", a), Shithead.notice(completed, a))

        val atOnce = game(seat("9C 9H 9S 9D KD"), seat("3C"), pile = "5C").playing(a, "9C 9H 9S 9D")
        val blind = game(seat(blind = "9C KD"), seat("3C"), pile = "9H 9S 9D").turningBlind(a, 0)

        assertEquals(5, atOnce.table[Shithead.burned].size)
        assertEquals(a, atOnce.turn)
        assertEquals(Notice("burns the pile with four 9s", a), Shithead.notice(atOnce, a))
        assertEquals(a, blind.turn)
        assertEquals(Notice("burns the pile with 9♣", a), Shithead.notice(blind, a))
    }

    @Test
    fun threeOfAKindOrFourWithAnotherCardAmongThemBurnNothing() {
        val three = game(seat("9C KD"), seat("3C"), pile = "9H 9S").playing(a, "9C")
        val parted = game(seat("9C KD"), seat("3C"), pile = "9H 9S 9D 2C").playing(a, "9C")

        three.assertPile("9H 9S 9C", Shithead.pile)
        assertEquals(b, three.turn)
        parted.assertPile("9H 9S 9D 2C 9C", Shithead.pile)
        assertEquals(b, parted.turn)
    }

    @Test
    fun withFourOfAKindBurnsOffFourOnTopStayOnThePile() {
        val played = game(seat("9C KD"), seat("3C"), pile = "9H 9S 9D", rules = plain.with(Shithead.fourOfAKindBurns, false)).playing(a, "9C")

        played.assertPile("9H 9S 9D 9C", Shithead.pile)
        assertEquals(b, played.turn)
        assertEquals(Notice("plays a 9", a), Shithead.notice(played, a))
    }

    @Test
    fun withSevenOrLowerASevenOnTopTakesOnlySevenOrLowerAndTheCardsThatGoOnAnything() {
        val rules = plain.with(Shithead.playUnder, 7)
        val seats = arrayOf(seat("5C 7D 9D 2S 10S"), seat("3C"))

        assertEquals(plays("5C", "7D", "2S", "10S"), game(*seats, pile = "7H", rules = rules).offered(a))
        assertEquals(plays("5C", "7D", "2S"), game(*seats, pile = "7H", rules = rules.with(Shithead.tenBurns, false)).offered(a))
        assertEquals(plays("5C", "7D", "9D", "2S", "10S"), game(*seats, pile = "7H 5S", rules = rules).offered(a))
        assertEquals(
            Notice("plays a 7: next must be 7 or lower", a),
            Shithead.notice(game(*seats, pile = "5S", rules = rules).playing(a, "7D"), a),
        )
        assertEquals(
            Notice("plays two 7s: next must be 7 or lower", a),
            Shithead.notice(game(seat("7C 7D KD"), seat("3C"), rules = rules).playing(a, "7C 7D"), a),
        )
    }

    @Test
    fun theCardToPlayUnderMayBeAFiveAndMayGoOnAnything() {
        val five = plain.with(Shithead.playUnder, 5)
        val seats = arrayOf(seat("4C 5D 7D KD"), seat("3C"))

        assertEquals(plays("4C", "5D"), game(*seats, pile = "5H", rules = five).offered(a))
        assertEquals(plays("KD"), game(*seats, pile = "QH", rules = five).offered(a))
        assertEquals(plays("5D", "KD"), game(*seats, pile = "QH", rules = five.with(Shithead.underOnAnything, true)).offered(a))
        assertEquals(Notice("plays a 5: next must be 5 or lower", a), Shithead.notice(game(*seats, pile = "4H", rules = five).playing(a, "5D"), a))
    }

    @Test
    fun fourSevensBurnThePileAndSoLimitNothing() {
        val burned = game(seat("7C KD"), seat("3C"), pile = "7H 7S 7D", rules = plain.with(Shithead.playUnder, 7)).playing(a, "7C")

        assertEquals(a, burned.turn)
        assertEquals(plays("KD"), burned.offered(a))
        assertEquals(Notice("burns the pile with a 7", a), Shithead.notice(burned, a))
    }

    @Test
    fun withSevenOrLowerOffASevenIsAnOrdinaryCard() {
        val game = game(seat("5C 7D 9D 2S 10S"), seat("3C"), pile = "7H")

        assertEquals(plays("7D", "9D", "2S", "10S"), game.offered(a))
        assertEquals(Notice("plays a 7", a), Shithead.notice(game.playing(a, "7D"), a))
    }

    @Test
    fun anEightThatSkipsStillDoesNotGoOnASevenThatAsksForLower() {
        val rules = plain.with(Shithead.playUnder, 7).with(Shithead.eightSkips, true)

        assertEquals(plays("5C"), game(seat("8C 5C"), seat("3C"), pile = "7H", rules = rules).offered(a))
    }

    @Test
    fun withEightSkipsAPlayOfEightsPassesOverTheNextSeatOnceHoweverManyEights() {
        val seats = arrayOf(seat("8C 8D KD"), seat("3C"), seat("4C"), seat("5C"))

        val skipped = game(*seats, rules = plain.with(Shithead.eightSkips, true)).playing(a, "8C 8D")
        val notSkipped = game(*seats).playing(a, "8C 8D")

        assertEquals(c, skipped.turn)
        assertEquals(Notice("is skipped by two 8s", b), Shithead.notice(skipped, a))
        assertEquals(b, notSkipped.turn)
        assertEquals(Notice("plays two 8s", a), Shithead.notice(notSkipped, a))
    }

    @Test
    fun withTwoSeatsLeftASeatThatCanFollowItsEightPlaysAgain() {
        val rules = plain.with(Shithead.eightSkips, true)

        val fromHand = game(seat("8C KD"), seat("3C"), rules = rules).playing(a, "8C")
        val fromFaceUp = game(seat("8C", faceUp = "KD"), seat("3C"), rules = rules).playing(a, "8C")
        val withTheCardDrawn = game(seat("8C"), seat("3C"), deck = "KD", rules = rules).playing(a, "8C")

        for (played in listOf(fromHand, fromFaceUp, withTheCardDrawn)) {
            assertEquals(a, played.turn)
            assertEquals(Notice("is skipped by an 8", b), Shithead.notice(played, a))
            assertEquals(plays("KD"), played.offered(a))
        }

        val pastTheSeatOut = game(seat("8C KD"), seat(), seat("4C"), rules = rules).copy(out = listOf(b)).playing(a, "8C")

        assertEquals(a, pastTheSeatOut.turn)
        assertEquals(Notice("is skipped by an 8", c), Shithead.notice(pastTheSeatOut, a))
    }

    @Test
    fun withTwoSeatsLeftAnEightItsSeatCannotFollowSkipsNobody() {
        val rules = plain.with(Shithead.eightSkips, true)

        val fromHand = game(seat("8C 4D"), seat("3C"), rules = rules).playing(a, "8C")
        val fromFaceUp = game(seat("8C", faceUp = "4D", blind = "KD"), seat("3C"), rules = rules).playing(a, "8C")
        val withTheCardDrawn = game(seat("8C"), seat("3C"), deck = "4D", rules = rules).playing(a, "8C")

        for (played in listOf(fromHand, fromFaceUp, withTheCardDrawn)) {
            assertEquals(b, played.turn)
            assertEquals(Notice("plays an 8", a), Shithead.notice(played, a))
        }
    }

    @Test
    fun withTwoSeatsLeftABlindCardFollowsAnEightWhateverItIs() {
        val rules = plain.with(Shithead.eightSkips, true)

        val played = game(seat("8C", blind = "4D"), seat("3C"), rules = rules).playing(a, "8C")
        val turnedOver = game(seat(blind = "8C 4D"), seat("3C"), rules = rules).turningBlind(a, 0)

        assertEquals(Notice("is skipped by an 8", b), Shithead.notice(played, a))
        assertEquals(Notice("is skipped by 8♣", b), Shithead.notice(turnedOver, a))
        for (again in listOf(played, turnedOver)) {
            assertEquals(a, again.turn)
            again.turningBlind(a, 0).taking(a).assertPile("8C 4D", Shithead.hand(a))
        }
    }

    @Test
    fun anEightThatIsTheLastCardOfItsSeatStillSkipsTheNext() {
        val rules = plain.with(Shithead.eightSkips, true)

        val twoLeft = game(seat("8C"), seat("3C"), seat("4C"), rules = rules).playing(a, "8C")
        val oneLeft = game(seat("8C"), seat("3C"), rules = rules).playing(a, "8C")

        assertEquals(listOf(a), twoLeft.out)
        assertEquals(c, twoLeft.turn)
        assertEquals(Notice("is out first! {1} is skipped", a, Sound.CHEER), Shithead.notice(twoLeft, a))
        assertEquals(Notice("is the Shithead", b), Shithead.notice(oneLeft, a))
    }

    @Test
    fun twoSeatsWithAnEightEachAndNothingToFollowItAreNotCaughtTakingItBackForever() {
        var state = game(
            seat(hand = "8C", faceUp = "3D", blind = "AH"),
            seat(hand = "8H", faceUp = "3H", blind = "AD"),
            rules = plain.with(Shithead.eightSkips, true),
        )

        // Were an 8 always another turn, neither seat would ever have a second move to choose from
        repeat(20) {
            val turn = state.turn!!
            Shithead.legalMoves(state, turn).firstOrNull()?.let { state = state.making(turn, it) }
        }

        assertNotNull(Shithead.outcome(state))
    }

    @Test
    fun threeSeatsWithTwoSevensAnEightAndNothingElseThatGoesOnASevenCanNeverEndTheGame() {
        val rules = plain.with(Shithead.playUnder, 7).with(Shithead.eightSkips, true)
        val reached = mutableSetOf(game(seat("7C", faceUp = "8C"), seat("8H", faceUp = "8D"), seat("7D", faceUp = "8S"), rules = rules))
        val toPlayOn = ArrayDeque(reached)

        while (toPlayOn.isNotEmpty()) {
            val state = toPlayOn.removeFirst()
            val turn = state.turn!!

            toPlayOn += Shithead.legalMoves(state, turn).map { Shithead.play(state, turn, it) }.filter(reached::add)
        }

        assertEquals(emptyList<Outcome>(), reached.mapNotNull(Shithead::outcome))
    }

    @Test
    fun aSkipPassesOverTheNextSeatStillInEvenFromASeatThatGoesOutWithIt() {
        val rules = plain.with(Shithead.eightSkips, true)

        val pastTheSeatOut = game(seat("8C KD"), seat(), seat("4C"), seat("5C"), rules = rules).copy(out = listOf(b)).playing(a, "8C")
        val goingOut = game(seat("8C"), seat("3C"), seat("4C"), seat("5C"), rules = rules).playing(a, "8C")

        assertEquals(d, pastTheSeatOut.turn)
        assertEquals(Notice("is skipped by an 8", c), Shithead.notice(pastTheSeatOut, a))
        assertEquals(listOf(a), goingOut.out)
        assertEquals(c, goingOut.turn)
    }

    @Test
    fun eightsThatBurnThePileSkipNobody() {
        val rules = plain.with(Shithead.eightSkips, true)

        val burned = game(seat("8C KD"), seat("3C"), seat("4C"), pile = "8H 8S 8D", rules = rules).playing(a, "8C")
        val goingOut = game(seat("8C"), seat("3C"), seat("4C"), pile = "8H 8S 8D", rules = rules).playing(a, "8C")

        assertEquals(a, burned.turn)
        assertEquals(Notice("burns the pile with an 8", a), Shithead.notice(burned, a))
        assertEquals(b, goingOut.turn)
        assertEquals(Notice("is out first!", a, Sound.CHEER), Shithead.notice(goingOut, a))
    }

    @Test
    fun aJokerGoesOnAnythingAndTheNextPlayGoesOnTheCardBeneathIt() {
        val joker = game(seat("*H 5D"), seat("QC KC"), pile = "KH").playing(a, "*H")

        joker.assertPile("KH *H", Shithead.pile)
        assertEquals(plays("KC"), joker.offered(b))
        assertEquals(Notice("plays a joker on a king", a), Shithead.notice(joker, a))
        assertEquals(plays("KC"), game(seat("QC KC"), seat("3C"), pile = "KH *H *S").offered(a))
    }

    @Test
    fun aPileOfOnlyJokersTakesAnything() {
        val jokers = game(seat("*H *S 5D"), seat("3C KC")).playing(a, "*H *S")

        assertEquals(plays("3C", "KC"), jokers.offered(b))
        assertEquals(Notice("plays two jokers", a), Shithead.notice(jokers, a))
    }

    @Test
    fun jokersArePlayedTogetherButWithNoOtherRank() {
        assertEquals(plays("*H *S", "AC"), game(seat("*H AC *S"), seat("3C"), pile = "KH").offered(a))
    }

    @Test
    fun aSevenUnderAJokerStillAsksForSevenOrLowerAndTakesAnotherJoker() {
        val joker = game(seat("*H 5D"), seat("5C 9C *S"), pile = "7H", rules = plain.with(Shithead.playUnder, 7)).playing(a, "*H")

        assertEquals(plays("5C", "*S"), joker.offered(b))
        assertEquals(Notice("plays a joker: next must be 7 or lower", a), Shithead.notice(joker, a))
    }

    @Test
    fun aJokerNeitherCountsTowardFourOfAKindNorBreaksOne() {
        val around = game(seat("9C KD"), seat("3C"), pile = "9H 9S *H 9D").playing(a, "9C")
        val counted = game(seat("*S KD"), seat("3C"), pile = "9H 9S 9D").playing(a, "*S")

        around.assertPile("9H 9S *H 9D 9C", Shithead.burned)
        assertEquals(a, around.turn)
        counted.assertPile("9H 9S 9D *S", Shithead.pile)
        assertEquals(b, counted.turn)
    }

    @Test
    fun aJokerOnAnEightSkipsNobody() {
        assertEquals(b, game(seat("*H KD"), seat("3C"), seat("4C"), pile = "8H", rules = plain.with(Shithead.eightSkips, true)).playing(a, "*H").turn)
    }

    @Test
    fun aBlindJokerIsAlwaysPlayed() {
        val turned = game(seat(blind = "*S 4D"), seat("3C"), pile = "AH").turningBlind(a, 0)

        turned.assertPile("AH *S", Shithead.pile)
        assertEquals(Notice("turns over black joker on an ace", a), Shithead.notice(turned, a))
    }

    @Test
    fun aJokerIsNoLowCardToStartWith() {
        assertEquals(listOf(b), Shithead.deal(listOf(seat("*H *S AC"), seat("KD KH KS")), rules = plain).racing)
        assertEquals(listOf(b), Shithead.deal(listOf(seat("*H 2C *S"), seat("AD AH AS")), rules = plain).racing)
    }

    @Test
    fun aSeatWithNoCardLeftIsOutAndTheTurnPassesOverIt() {
        val under = game(seat("7C"), seat("3C"), seat("4C"), rules = plain.with(Shithead.playUnder, 7)).playing(a, "7C")
        assertEquals(Notice("is out first! Next: 7 or lower", a, Sound.CHEER), Shithead.notice(under, b))

        val out = game(seat("KC"), seat("3C 4C"), seat("5C 6C")).playing(a, "KC")

        assertEquals(listOf(a), out.out)
        assertEquals(Notice("is out first!", a, Sound.CHEER), Shithead.notice(out, b))
        assertEquals(b, out.turn)
        assertNull(Shithead.outcome(out))

        val around = out.taking(b).playing(c, "5C")

        assertEquals(b, around.turn)
        assertEquals(emptyList<Move>(), Shithead.legalMoves(around, a))
    }

    @Test
    fun aSeatIsStillInWhileItHasACardFaceUpOrBlindOrOneToDraw() {
        val others = arrayOf(seat("3C"), seat("4C"))

        assertEquals(emptyList<Seat>(), game(seat("KC", faceUp = "5D"), *others).playing(a, "KC").out)
        assertEquals(emptyList<Seat>(), game(seat("KC", blind = "5D"), *others).playing(a, "KC").out)
        assertEquals(emptyList<Seat>(), game(seat("KC"), *others, deck = "5D").playing(a, "KC").out)
    }

    @Test
    fun aSeatThatGoesOutByBurningThePileDoesNotPlayAgain() {
        val out = game(seat("10C"), seat("3C 4C"), seat("5C 6C"), pile = "KH").playing(a, "10C")

        assertEquals(listOf(a), out.out)
        assertEquals(b, out.turn)
        assertEquals(Notice("is out first!", a, Sound.CHEER), Shithead.notice(out, a))
    }

    @Test
    fun theGameEndsWhenOneSeatStillHoldsCardsAndSeatsPlaceInTheOrderTheyWentOut() {
        val oneOut = game(seat("KC"), seat("AC"), seat("5C 6C"), turn = b).playing(b, "AC")

        assertNull(Shithead.outcome(oneOut))

        val over = oneOut.taking(c).playing(a, "KC")

        assertEquals(outcomeOf(listOf(setOf(b), setOf(a), setOf(c))), Shithead.outcome(over))
        assertEquals(Notice("is the Shithead", c), Shithead.notice(over, a))
        for (seat in listOf(a, b, c)) {
            assertEquals(emptyList<Move>(), Shithead.legalMoves(over, seat))
        }
    }

    @Test
    fun aSeatSeesItsOwnHandEveryFaceUpCardAndThePileButNoBlindCardAndNoOtherHand() {
        val game = game(seat("5C 6C", faceUp = "7C", blind = "8C"), seat("5D 10D", faceUp = "7D", blind = "8D"), pile = "4S", deck = "2S 3S")
        val view = Shithead.view(game, a)
        val seen = view.piles.associate { it.id to it.pieces }
        val afterABurn = Shithead.view(game.copy(turn = b).playing(b, "10D"), a).piles.associate { it.id to it.pieces }

        assertEquals(cards("5C 6C"), seen[Shithead.hand(a)])
        assertEquals(listOf(null, null), seen[Shithead.hand(b)])
        assertEquals(cards("7C"), seen[Shithead.faceUp(a)])
        assertEquals(cards("7D"), seen[Shithead.faceUp(b)])
        assertEquals(listOf(null), seen[Shithead.blind(a)])
        assertEquals(listOf(null), seen[Shithead.blind(b)])
        assertEquals(cards("4S"), seen[Shithead.pile])
        assertEquals(listOf(null, null), seen[Shithead.deck])
        assertEquals(listOf(null, null), afterABurn[Shithead.burned])
        assertEquals(listOf("Hand", "Face up", "Face down"), view.piles.filter { it.id.seat == a }.map { it.label })
        assertEquals(listOf(Shithead.hand(a), Shithead.hand(b)), view.piles.filter { it.layout == PileLayout.SPREAD }.map { it.id })
        assertEquals(PilePlace.Over(Shithead.blind(a)), view.piles.single { it.id == Shithead.faceUp(a) }.place)
    }
}
