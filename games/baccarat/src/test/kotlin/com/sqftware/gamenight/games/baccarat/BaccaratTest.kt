package com.sqftware.gamenight.games.baccarat

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.baccarat.Baccarat.banker
import com.sqftware.gamenight.games.baccarat.Baccarat.deal
import com.sqftware.gamenight.games.baccarat.Baccarat.player
import com.sqftware.gamenight.games.baccarat.Baccarat.sitOut
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.rack
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaccaratContractTest : CardGameContract<BaccaratState>(Baccarat) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Baccarat.decksOption])

    /** Its house rules are many, the least bets among them. */
    override fun sizes(rules: Rules) = super.sizes(rules).filter { it in listOf(1, 4, 8, 12, 16) }

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)

        return deal.takeIf { it in snapshot.moves && random.nextBoolean() } ?: (move as? Move.Arrange)?.plays?.random(random) ?: move
    }
}

/** Cards are written in the order they are dealt: to the Player, the Banker, the Player and the Banker, then any third cards. */
class BaccaratTest {
    private val low = Baccarat.limits.lowStakes
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val commission = low.with(Baccarat.commissionOption, 5)

    private fun game(cards: String, players: Int = 1, rules: Rules = low) = Baccarat.laidOut(players, cards(cards).reversed(), rules)

    private fun BaccaratState.offered(seat: Seat = ann) = Baccarat.legalMoves(this, seat)

    private fun BaccaratState.saying(word: Move, seat: Seat = ann): BaccaratState {
        assertTrue("$seat may not $word", word in offered(seat))

        return Baccarat.making(this, seat, word)
    }

    /** With a chip more on [bet]: the second smallest, of 5. */
    private fun BaccaratState.betting(bet: Bet, seat: Seat = ann, chip: Int = 1) = Baccarat.making(this, seat, Move.Play(rack, listOf(chip), Baccarat.pileOf(bet), most = 1))

    private fun won(bet: Bet, cards: String, rules: Rules = low) = game(cards, rules = rules).betting(bet).saying(deal).stakes.gained(ann)

    private fun BaccaratState.told(seat: Seat = ann) = Baccarat.view(this, seat).notice

    /** How many cards each hand ends with, and a tens card for each that is drawn and not given. */
    private fun drawn(cards: String) = game("$cards KS KH").betting(Bet.PLAYER).saying(deal).run { table[player].size to table[banker].size }

    @Test
    fun theHandCloserToNineWins() {
        val player = "9C 7D KC KD"
        assertEquals(listOf(5, -5, -5), listOf(Bet.PLAYER, Bet.BANKER, Bet.TIE).map { won(it, player) })
        assertEquals("The Player wins, 9 to 7", game(player).betting(Bet.PLAYER).saying(deal).told()?.text)

        val banker = "7C 5D 9C 3D"
        assertEquals("16 is worth 6", listOf(-5, 5, -5), listOf(Bet.PLAYER, Bet.BANKER, Bet.TIE).map { won(it, banker) })
        assertEquals("The Banker wins, 8 to 6", game(banker).betting(Bet.PLAYER).saying(deal).told()?.text)
    }

    @Test
    fun aTiePaysEightAndLeavesTheOtherBetsAsTheyAre() {
        val tie = "9C 8D 7C 8H"
        assertEquals(listOf(0, 0, 40), listOf(Bet.PLAYER, Bet.BANKER, Bet.TIE).map { won(it, tie) })

        val over = game(tie).betting(Bet.PLAYER).betting(Bet.TIE).saying(deal)
        assertEquals(mapOf(Bet.PLAYER to 5, Bet.TIE to 5), over.stakes.on(ann))
        assertEquals("A tie at 6", over.told()?.text)
        assertEquals(Sound.CHEER, over.told()?.sound)
    }

    @Test
    fun aNaturalEndsTheHand() {
        assertEquals(2 to 2, drawn("8C 2D KC KD"))
        assertEquals(2 to 2, drawn("2C 9D KC KD"))
    }

    @Test
    fun thePlayerDrawsWithFiveOrLessAndTheBankerLikewiseIfItStood() {
        assertEquals(listOf(3, 2), listOf("5C 7D KC KD", "6C 7D KC KD").map { drawn(it).first })
        assertEquals(listOf(3, 2), listOf("6C 5D KC KD", "6C 6D KC KD").map { drawn(it).second })
    }

    @Test
    fun theBankerDrawsByThePlayersThirdCard() {
        // By the Banker's points, the third cards that it draws after, as the casinos' table has them
        val table = mapOf(0 to 0..9, 1 to 0..9, 2 to 0..9, 3 to (0..9) - 8, 4 to 2..7, 5 to 4..7, 6 to 6..7, 7 to emptyList())
        val ranks = listOf("K", "A", "2", "3", "4", "5", "6", "7", "8", "9")

        for ((points, third) in table) {
            assertEquals("the Banker with $points", third.toList(), (0..9).filter { drawn("KC ${ranks[points]}D QC KD ${ranks[it]}C").second == 3 })
        }
    }

    @Test
    fun aPairIsOfTheFirstTwoCardsOfOneRank() {
        assertEquals(55, won(Bet.PLAYER_PAIR, "4C 9D 4D KD"))
        assertEquals(55, won(Bet.BANKER_PAIR, "9C KD KC KH"))
        assertEquals("both worth nothing, but not alike", -5, won(Bet.BANKER_PAIR, "9C KD KC QH"))
        assertEquals("with its third card", -5, won(Bet.PLAYER_PAIR, "2C 7D 3C KD 3D"))
    }

    @Test
    fun aDragonAndAPandaWinWithThreeCards() {
        val dragon = "KC AD QC 2D KH 4H"
        assertEquals(listOf(200, -5, -5), listOf(Bet.DRAGON, Bet.PANDA, Bet.PLAYER).map { won(it, dragon) })
        assertEquals("with two cards", -5, won(Bet.DRAGON, "6C 7D KC KD"))

        val panda = "KC 7D 5C KD 3H"
        assertEquals(listOf(125, -5, 5), listOf(Bet.PANDA, Bet.DRAGON, Bet.PLAYER).map { won(it, panda) })
        assertEquals("with two cards", -5, won(Bet.PANDA, "8C 7D KC KD"))
    }

    @Test
    fun aWinOnTheBankerPaysInFullButForADragon() {
        assertEquals(listOf(5, 0), listOf("6C 7D KC KD", "KC AD QC 2D KH 4H").map { won(Bet.BANKER, it) })
    }

    @Test
    fun aCommissionIsTakenOnceItComesToAWholeChip() {
        val hands = generateSequence(game(List(12) { "6C 7D KC KD" }.joinToString(" "), rules = commission).betting(Bet.BANKER)) { it.saying(deal) }.drop(1)

        assertEquals("a quarter of a chip each time", listOf(5, 5, 5, 4, 5), hands.take(5).map { it.stakes.gained(ann) }.toList())
        assertEquals("in full for a dragon", 5, won(Bet.BANKER, "KC AD QC 2D KH 4H", commission))
        assertEquals("none of it for a loss", mapOf(ann to 0), game("7C 6D KC KD", rules = commission).betting(Bet.BANKER).saying(deal).owed)
    }

    @Test
    fun theDealerDealsOneCardAtATimeAndSaysWhoDraws() {
        val steps = game("KC AD QC 2D KH 4H").betting(Bet.PLAYER).let { generateSequence(Baccarat.play(it, ann, deal), Baccarat::onward).toList() }

        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 6), steps.map { it.table[player].size + it.table[banker].size })
        assertEquals(listOf("No more bets", "The Player draws", "The Banker draws", "Player 0, Banker 7", "The Banker wins with a Dragon 7"), steps.map { it.told()?.text }.distinct())
    }

    @Test
    fun everyoneSeesTheBetsOfAll() {
        val dealt = game("9C 7D KC KD", players = 2).betting(Bet.PLAYER).betting(Bet.PLAYER, bob).betting(Bet.BANKER, bob).saying(deal).saying(deal, bob)
        fun seen(bet: Bet) = Baccarat.view(dealt, ann).piles.single { it.id == Baccarat.pileOf(bet) }

        assertEquals(listOf(5) to listOf(5), seen(Bet.PLAYER).run { chips to theirs })
        assertEquals(5, seen(Bet.PLAYER).paid)
        assertEquals("lost", emptyList<Int>(), seen(Bet.BANKER).theirs)
    }

    @Test
    fun theHouseMayLeaveOutTheSideBets() {
        fun places(rules: Rules) = Baccarat.view(game("9C", rules = rules), ann).piles.map { it.label }.toSet() intersect Bet.entries.map { it.label }.toSet()
        val all = Bet.entries.map { it.label }.toSet()

        assertEquals(all, places(low))
        assertEquals(all - "Player pair" - "Banker pair", places(low.with(Baccarat.pairsOption, false)))
        assertEquals(all - "Dragon 7" - "Panda 8", places(low.with(Baccarat.threesOption, false)))
    }

    @Test
    fun theBoardShowsTheLastResultsInWholeRowsUntilAShuffle() {
        fun beads(results: List<Bet>) = Baccarat.view(game("9C").copy(results = results), ann).piles.single { it.label == "Results" }.pieces

        assertEquals(listOf(Orb(Dye.BLUE), Orb(Dye.RED), Orb(Dye.GREEN)), beads(listOf(Bet.PLAYER, Bet.BANKER, Bet.TIE)))
        assertEquals(listOf(36, 25, 36, 25), listOf(36, 37, 48, 49).map { beads(List(it) { Bet.TIE }).size })

        val shuffled = game("9C 7D KC KD 2H 3H").betting(Bet.PLAYER).saying(deal).saying(deal)
        assertEquals(2, shuffled.hands)
        assertEquals(1, shuffled.results.size)
        assertEquals(emptyList<Any>(), shuffled.table[Baccarat.discard])
    }

    @Test
    fun aHandIsSatOutOnlyWhileOthersPlayAndItLastsUntilAllHaveCashedOut() {
        assertFalse(game("9C").offered().any { it == deal || it == sitOut })

        val start = game("9C 7D KC KD", players = 2)
        assertFalse("with no bets there is nothing to deal", start.saying(sitOut).saying(sitOut, bob).isPlaying)
        assertEquals(1, start.betting(Bet.PLAYER).saying(sitOut, bob).saying(deal).hands)

        val left = start.saying(cashOut, bob)
        assertNull(Baccarat.outcome(left))
        assertNotNull(Baccarat.outcome(left.saying(cashOut)))
    }
}
