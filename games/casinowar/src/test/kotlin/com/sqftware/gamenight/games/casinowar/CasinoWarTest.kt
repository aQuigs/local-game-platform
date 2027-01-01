package com.sqftware.gamenight.games.casinowar

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.casinowar.CasinoWar.deal
import com.sqftware.gamenight.games.casinowar.CasinoWar.goToWar
import com.sqftware.gamenight.games.casinowar.CasinoWar.sitOut
import com.sqftware.gamenight.games.casinowar.CasinoWar.surrender
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.sameBets
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CasinoWarContractTest : CardGameContract<CasinoWarState>(CasinoWar) {
    override fun pack(players: Int, rules: Rules) = pack(rules[CasinoWar.decksOption])

    /** A seat's own cards lie on the felt, and the bets of the others on theirs. */
    override fun asOnTable(pile: PileView) = if (pile.id.seat == null) pile else pile.copy(layout = PileLayout.ROW, place = PilePlace.AtSeat, chips = emptyList())

    /** A tie in a war seldom ties again, in a few random games out of sixty. */
    override val beyondRandomPlay = setOf("casinowar.bonus=false")

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)

        return deal.takeIf { it in snapshot.moves && random.nextBoolean() } ?: (move as? Move.Arrange)?.plays?.random(random) ?: move
    }

    override fun checks(playthrough: Playthrough<CasinoWarState>) = super.checks(playthrough) + ::onlySeatsThatHaveBetAreDealtCards

    private fun onlySeatsThatHaveBetAreDealtCards(match: Match<CasinoWarState>, told: String) {
        val state = match.state

        assertTrue(told, !state.isPlaying || match.seats.all { state.stakes.on(it).isNotEmpty() || state.table[CasinoWar.cards(it)].isEmpty() })
    }
}

/** Cards are written in the order they are dealt: one to each seat and the dealer, the three that are burned, and one more each. */
class CasinoWarTest {
    private val low = CasinoWar.limits.lowStakes
    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun game(cards: String, players: Int = 1, rules: Rules = low) = CasinoWar.laidOut(players, cards(cards).reversed(), rules)

    private fun CasinoWarState.offered(seat: Seat = ann) = CasinoWar.legalMoves(this, seat)

    private fun CasinoWarState.saying(word: Move, seat: Seat = ann): CasinoWarState {
        assertTrue("$seat may not $word", word in offered(seat))

        return generateSequence(CasinoWar.making(this, seat, word), CasinoWar::onward).last()
    }

    /** With 5 more [on] a circle. */
    private fun CasinoWarState.betting(on: String = "card", seat: Seat = ann) = CasinoWar.making(this, seat, Move.Play(rack, listOf(1), PileId(on), most = 1))

    private fun CasinoWarState.gained(seat: Seat = ann) = stakes.gained(seat)

    private fun CasinoWarState.heard(seat: Seat = ann) = CasinoWar.view(this, seat).notice?.sound

    @Test
    fun theHigherCardWinsAsMuchAsIsBetAndAcesAreHigh() {
        assertEquals(listOf(5, -5, 5), listOf("9C 8D", "2S 3S", "AC KC").map { game(it).betting().saying(deal).gained() })
        assertEquals("The dealer has a king", CasinoWar.view(game("AC KC").betting().saying(deal), ann).notice?.text)
    }

    @Test
    fun inAWarOnlyTheSecondBetWinsAndBothAreLost() {
        val tie = game("9C 9D 2C 3C 4C QC JC").betting().saying(deal)
        assertEquals(setOf(surrender, goToWar), tie.offered().toSet())

        val won = tie.saying(goToWar)
        assertEquals(5, won.gained())
        assertEquals(Sound.CHEER, won.heard())
        assertEquals("the second bet comes down", mapOf(Bet.CARD to 5), won.stakes.on(ann))
        assertEquals(cards("2C 3C 4C"), won.table[CasinoWar.discard])

        assertEquals(-10, game("9C 9D 2C 3C 4C JC QC").betting().saying(deal).saying(goToWar).gained())
    }

    @Test
    fun oneWhoSurrendersGetsHalfBackButNotTheOddChip() {
        val over = game("9C 9D").betting().saying(deal).saying(surrender)

        assertEquals(-3, over.gained())
        assertEquals(emptyMap<Bet, Int>(), over.stakes.on(ann))
    }

    @Test
    fun aSecondTieWinsWithABonusWhereThereIsOne() {
        fun twice(rules: Rules) = game("9C 9D 2C 3C 4C JC JD", rules = rules).betting().saying(deal).saying(goToWar).gained()

        assertEquals(10, twice(low))
        assertEquals(5, twice(low.with(CasinoWar.bonusOption, false)))
    }

    @Test
    fun aBetOnATiePaysWhateverIsDoneAboutItOrWithNoOther() {
        val tie = game("9C 9D 2C 3C 4C JC QC").betting().betting("tie").saying(deal)
        assertEquals(50 - 3, tie.saying(surrender).gained())
        assertEquals(50 - 10, tie.saying(goToWar).gained())

        val alone = game("9C 9D", rules = low.with(CasinoWar.tieOption, 11)).betting("tie").saying(deal)
        assertEquals("nothing to go to war with", 55, alone.gained())
        assertEquals(5 - 5, game("9C 8D").betting().betting("tie").saying(deal).gained())
    }

    @Test
    fun onlyThoseWhoTiedGoToWarAndTheOthersAreHeldToTheFirstCards() {
        val tied = game("9C 10C 9D 2C 3C 4C KC QC", players = 2).betting().betting(seat = bob).saying(deal, bob).saying(deal)
        assertTrue("not yet", tied.isPlaying)
        assertEquals(setOf(ann), CasinoWar.waitingOn(tied, setOf(ann, bob)))
        assertEquals(emptyList<Move>(), tied.offered(bob))

        val over = tied.saying(goToWar)
        assertEquals(listOf(5, 5), listOf(over.gained(ann), over.gained(bob)))
        assertEquals(listOf(Sound.CHEER, null), listOf(over.heard(ann), over.heard(bob)))
        assertEquals(1, over.table[CasinoWar.cards(bob)].size)

        fun CasinoWarState.told(seat: Seat) = CasinoWar.notice(this, seat)
        assertEquals(listOf("It's a tie with the dealer", "ties the dealer"), listOf(tied.told(ann), tied.told(bob)).map { it?.text })
        assertEquals(ann, tied.told(bob)?.seat)
        assertEquals("the card each was up against", listOf("The dealer has a queen", "The dealer has a 9"), listOf(over.told(ann), over.told(bob)).map { it?.text })
    }

    @Test
    fun cardsAreDealtOneAtATimeAndToTheDealerLast() {
        fun CasinoWarState.steps() = generateSequence(this, CasinoWar::onward).map { state -> listOf(CasinoWar.cards(ann), CasinoWar.cards(bob), CasinoWar.dealer).joinToString("") { "${state.table[it].size}" } }.distinct().toList()

        val ready = game("9C 9H 9D 2C 3C 4C KC QC JC", players = 2).betting().betting(seat = bob).saying(deal)
        assertEquals(listOf("000", "100", "110", "111"), CasinoWar.play(ready, bob, deal).steps())

        val answered = ready.saying(deal, bob).saying(goToWar)
        assertEquals(listOf("111", "211", "221", "222"), CasinoWar.play(answered, bob, goToWar).steps())

        val alone = CasinoWar.play(answered, bob, surrender)
        assertEquals("three are burned though the last to answer does not fight", 3, alone.table[CasinoWar.discard].size)
        assertEquals(listOf("111", "211", "212"), alone.steps())
    }

    @Test
    fun aSeatThatCannotMatchItsBetCannotGoToWar() {
        val poor = game("9C 9D").run { copy(stakes = stakes.copy(chips = mapOf(ann to 8))) }.betting().saying(deal)

        assertEquals(listOf(surrender), poor.offered())
    }

    @Test
    fun cardsLieUntilTheNextHandAndBetsThatWonStayUp() {
        val won = game("9C 8D 2C 3C 4C 5C 6C 7C 8C").betting().betting("tie").saying(deal)
        assertEquals(cards("9C"), won.table[CasinoWar.cards(ann)])
        assertEquals(mapOf(Bet.CARD to 5), won.stakes.on(ann))

        val next = won.saying(sameBets).saying(deal)
        assertEquals(2, next.hands)
        assertEquals(-10, next.gained())
        assertEquals(cards("9C 8D"), next.table[CasinoWar.discard])
    }

    @Test
    fun aHandIsSatOutOnlyWhileOthersPlay() {
        assertFalse(game("9C 8D").offered().any { it == deal || it == sitOut })

        val start = game("9C 8D", players = 2)
        assertFalse("with no bets there is nothing to deal", start.saying(sitOut).saying(sitOut, bob).isPlaying)

        val dealt = start.betting().saying(sitOut, bob).saying(deal)
        assertEquals(1, dealt.hands)
        assertEquals(0, dealt.table[CasinoWar.cards(bob)].size)
    }

    @Test
    fun aSeatSeesItsOwnBetsInTheCirclesAndThoseOfTheOthersOnTheirCards() {
        val dealt = game("9C 2C 8D", players = 2).betting().betting(seat = bob).betting("tie", bob).saying(deal).saying(deal, bob)
        fun seen(seat: Seat, pile: PileId) = CasinoWar.view(dealt, seat).piles.single { it.id == pile }

        assertEquals(listOf(5), seen(ann, PileId("card")).run { chips + theirs })
        assertEquals(5, seen(ann, PileId("card")).paid)
        assertEquals(5, seen(bob, CasinoWar.cards(ann)).paid)
        assertEquals(listOf(5), seen(bob, CasinoWar.cards(ann)).chips)
        assertEquals(emptyList<Int>(), seen(ann, CasinoWar.cards(bob)).chips)
    }

    @Test
    fun whoeverWatchesSeesEveryCardWithWhatIsBetOnIt() {
        val dealt = game("9C 2C 8D", players = 2).betting().betting(seat = bob).betting("tie", bob).saying(deal).saying(deal, bob)
        val watched = CasinoWar.matchFrom(dealt, 2).watching.view

        assertEquals(listOf(cards("9C"), cards("2C"), cards("8D")), listOf(CasinoWar.cards(ann), CasinoWar.cards(bob), CasinoWar.dealer).map { watched.pile(it)?.pieces })
        assertEquals(listOf(5, 0), listOf(ann, bob).map { watched.pile(CasinoWar.cards(it))?.chips?.sum() })

        val alone = CasinoWar.matchFrom(game("9C 8D").betting(), 1).watching.view
        assertEquals("a lone player's bet, where they put it", listOf(5), alone.pile(PileId("card"))?.theirs)
    }

    @Test
    fun theCardsAreShuffledBeforeAHandThatTheyMightNotLastFor() {
        val late = game("9C 8D 7C 6D").betting().saying(deal).saying(deal)

        assertEquals(2, late.hands)
        assertEquals(emptyList<Any>(), late.table[CasinoWar.discard])
    }

    @Test
    fun itLastsUntilEverySeatHasCashedOutOrLostItAll() {
        val left = game("9C 8D", players = 2).saying(cashOut, bob)
        assertEquals(listOf<Move>(buyIn), left.offered(bob))
        assertEquals(setOf(ann), CasinoWar.waitingOn(left, setOf(ann)))
        assertNull(CasinoWar.outcome(left))
        assertNotNull(CasinoWar.outcome(left.saying(cashOut)))

        val broke = game("2C 8D").run { copy(stakes = stakes.copy(chips = mapOf(ann to 5))) }.betting().saying(deal)
        assertNotNull(CasinoWar.outcome(broke))
    }
}
