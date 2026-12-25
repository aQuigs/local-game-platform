package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.games.dominion.Card.*
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each card does, with what the rulebook notes of it. */
class CardsTest {
    @Test
    fun cellarDrawsOnlyOnceAllIsDiscardedWhichMayBeDrawnAgain() {
        val asked = realm(listOf(CELLAR, ESTATE, ESTATE, COPPER), deck = listOf(GOLD)).plays(CELLAR)
        assertEquals(1, asked.turn.actions)
        val after = asked.picks(ESTATE, ESTATE)

        assertEquals(listOf(COPPER, GOLD, ESTATE).sorted(), after.current.hand.sorted())
        assertEquals(listOf(ESTATE), after.current.deck)
        assertEquals(listOf(ESTATE, ESTATE, COPPER), asked.says("Discard none").current.hand.sortedByDescending { it.name })
    }

    @Test
    fun chapelTrashesUpToFour() {
        val asked = realm(listOf(CHAPEL, COPPER, COPPER, ESTATE, ESTATE, GOLD)).plays(CHAPEL)

        assertEquals(listOf(COPPER, COPPER, ESTATE, ESTATE), asked.picks(COPPER, COPPER, ESTATE, ESTATE).trash)
        assertEquals(emptyList<Card>(), asked.says("Trash none").trash)
        assertTrue(runCatching { asked.picks(COPPER, COPPER, ESTATE, ESTATE, GOLD) }.isFailure)
    }

    @Test
    fun moatDrawsTwoAndKeepsAnAttackFromWhoeverShowsIt() {
        assertEquals(listOf(GOLD, SILVER).sorted(), realm(listOf(MOAT), deck = listOf(SILVER, GOLD)).plays(MOAT).current.hand.sorted())

        val attacked = realm(listOf(WITCH), deck = listOf(SILVER, GOLD), others = listOf(Player(hand = listOf(MOAT)), Player())).plays(WITCH)
        assertEquals("nothing happens before it is shown", emptyList<Card>(), attacked.current.hand)
        val shown = attacked.says("Reveal Moat", by = YOU)
        assertEquals(listOf(emptyList(), listOf(CURSE)), shown.players.drop(1).map { it.discard })
        assertEquals("the attacker still draws", 2, shown.current.hand.size)
        assertEquals("it stays in hand", listOf(MOAT), shown[YOU].hand)
        assertEquals(listOf(CURSE), attacked.says("Don't reveal", by = YOU)[YOU].discard)
    }

    @Test
    fun harbingerPutsADiscardOntoTheDeck() {
        val asked = realm(listOf(HARBINGER), deck = listOf(ESTATE, COPPER), discard = listOf(GOLD, SILVER, GOLD)).plays(HARBINGER)
        val after = asked.lays(GOLD, "Put on deck")

        assertEquals(listOf(COPPER), after.current.hand)
        assertEquals(listOf(ESTATE, GOLD), after.current.deck)
        assertEquals(listOf(SILVER, GOLD), after.current.discard.sortedBy { it.cost })
        assertEquals(1, after.turn.actions)
        assertEquals(3, asked.says("Leave them").current.discard.size)
        assertNull(realm(listOf(HARBINGER), deck = listOf(COPPER)).plays(HARBINGER).asked)
    }

    @Test
    fun eachMerchantAddsOneToTheFirstSilverAlone() {
        val merchants = realm(listOf(MERCHANT, MERCHANT, SILVER, SILVER, SILVER)).plays(MERCHANT).plays(MERCHANT).does(Deed.GoesToBuy)
        val one = merchants.does(Deed.PlaysTreasures(listOf(0)))

        assertEquals(4, one.turn.coins)
        assertEquals(6, one.does(Deed.PlaysTreasures(listOf(0))).turn.coins)
        assertEquals(8, merchants.does(Deed.PlaysTreasures(listOf(0, 1, 2))).turn.coins)
    }

    @Test
    fun vassalMayPlayAnActionItDiscardsWithoutUsingOne() {
        val asked = realm(listOf(VASSAL), deck = listOf(GOLD, SILVER, FESTIVAL)).plays(VASSAL)
        assertEquals(listOf(FESTIVAL), asked.current.discard)
        val played = asked.says("Play Festival")

        assertEquals(listOf(VASSAL, FESTIVAL), played.current.inPlay)
        assertEquals(4 to 2, played.turn.run { coins to actions })
        assertEquals(emptyList<Card>(), played.current.discard)
        assertEquals(listOf(FESTIVAL), asked.says("Don't").current.discard)
        assertNull("a Treasure is only discarded", realm(listOf(VASSAL), deck = listOf(GOLD)).plays(VASSAL).asked)
    }

    @Test
    fun workshopGainsUpToFour() {
        val asked = realm(listOf(WORKSHOP)).plays(WORKSHOP)

        assertTrue(asked.gainable.containsAll(listOf(GARDENS, SILVER, CURSE)) && asked.gainable.all { it.cost <= 4 })
        assertEquals(listOf(GARDENS), asked.gains(GARDENS).current.discard)
    }

    @Test
    fun bureaucratHasEachOtherReturnAVictoryCardOrShowAHandWithoutAny() {
        val others = listOf(Player(listOf(COPPER, ESTATE, ESTATE)), Player(listOf(DUCHY, ESTATE)), Player(listOf(COPPER)))
        val asked = realm(listOf(BUREAUCRAT), others = others).plays(BUREAUCRAT)

        assertEquals("whoever has one kind has no choice", setOf(Seat(2)), asked.asked?.question?.asks?.keys)
        val after = asked.picks(DUCHY, by = Seat(2))
        assertEquals(listOf(SILVER), after.current.deck)
        assertEquals(listOf(listOf(ESTATE), listOf(DUCHY), emptyList()), after.players.drop(1).map { it.deck })
        assertEquals(listOf(listOf(COPPER, ESTATE), listOf(ESTATE), listOf(COPPER)), after.players.drop(1).map { it.hand })
    }

    @Test
    fun militiaLeavesTheOthersThreeWhicheverOfThemIsFirst() {
        val five = Player(listOf(COPPER, COPPER, COPPER, ESTATE, ESTATE))
        val asked = realm(listOf(MILITIA), others = listOf(five, five, Player(listOf(GOLD, GOLD, GOLD)))).plays(MILITIA)

        assertEquals(2, asked.turn.coins)
        assertEquals(setOf(Seat(1), Seat(2)), asked.asked?.question?.asks?.keys)
        val after = asked.picks(ESTATE, by = Seat(2)).picks(ESTATE, ESTATE, by = Seat(1)).picks(ESTATE, by = Seat(2))
        assertNull(after.asked)
        assertEquals(listOf(3, 3, 3), after.players.drop(1).map { it.hand.size })
    }

    @Test
    fun moneylenderPaysThreeOnlyForACopper() {
        val asked = realm(listOf(MONEYLENDER, COPPER)).plays(MONEYLENDER)

        assertEquals(3 to listOf(COPPER), asked.says("Trash a Copper").run { turn.coins to trash })
        assertEquals(0, asked.says("Don't").turn.coins)
        assertNull(realm(listOf(MONEYLENDER, SILVER)).plays(MONEYLENDER).asked)
    }

    @Test
    fun poacherDiscardsForEachEmptyPile() {
        val start = realm(listOf(POACHER, ESTATE, COPPER), deck = listOf(GOLD))
        assertNull(start.plays(POACHER).asked)

        val poor = start.copy(supply = start.supply + mapOf(CURSE to 0, MOAT to 0)).plays(POACHER)
        assertEquals(listOf(GOLD), poor.picks(ESTATE, COPPER).current.hand)
        val poorer = start.copy(supply = start.supply + mapOf(CURSE to 0, MOAT to 0, CELLAR to 0, VILLAGE to 0)).plays(POACHER)
        assertEquals("as many as there are", emptyList<Card>(), poorer.current.hand)
    }

    @Test
    fun remodelGainsWhatCostsUpToTwoMore() {
        val asked = realm(listOf(REMODEL, GOLD)).plays(REMODEL)

        assertTrue(PROVINCE in asked.gainable)
        assertEquals(listOf(PROVINCE), asked.gains(PROVINCE).current.discard)
        assertNull("with nothing to trash there is nothing to gain", realm(listOf(REMODEL)).plays(REMODEL).asked)
    }

    @Test
    fun throneRoomPlaysAnActionTwiceAndOnAnotherTwoTwiceEach() {
        val twice = realm(listOf(THRONE_ROOM, SMITHY), deck = List(6) { COPPER }).plays(THRONE_ROOM).picks(SMITHY)
        assertEquals(6, twice.current.hand.size)
        assertEquals(listOf(THRONE_ROOM, SMITHY), twice.current.inPlay)

        val throned = realm(listOf(THRONE_ROOM, THRONE_ROOM, MARKET, FESTIVAL)).plays(THRONE_ROOM).picks(THRONE_ROOM).picks(MARKET).picks(FESTIVAL)
        assertEquals(Turn(ME, actions = 6, buys = 5, coins = 6, isBuying = true), throned.turn)
        assertEquals(listOf(THRONE_ROOM, THRONE_ROOM, MARKET, FESTIVAL), throned.current.inPlay)
        assertNull("it may be played on nothing", realm(listOf(THRONE_ROOM, MOAT)).plays(THRONE_ROOM).says("Don't").asked)
    }

    @Test
    fun banditTrashesATreasureButNoCopper() {
        val others = listOf(Player(deck = listOf(SILVER, GOLD)), Player(deck = listOf(COPPER, SILVER)), Player(deck = listOf(COPPER, ESTATE)), Player(discard = listOf(GOLD)))
        val asked = realm(listOf(BANDIT), others = others).plays(BANDIT)

        assertEquals("only whoever turned up two kinds picks", setOf(Seat(1)), asked.asked?.question?.asks?.keys)
        val after = asked.says("Trash Silver", by = Seat(1))
        assertEquals(listOf(GOLD), after.current.discard)
        assertEquals(listOf(listOf(GOLD), listOf(COPPER), listOf(ESTATE, COPPER), emptyList()), after.players.drop(1).map { it.discard })
        assertEquals(listOf(SILVER, SILVER, GOLD), after.trash.sortedBy { it.cost })
    }

    @Test
    fun councilRoomHasEveryoneElseDrawOne() {
        val after = realm(listOf(COUNCIL_ROOM), deck = List(5) { COPPER }, others = List(2) { Player(deck = listOf(GOLD)) }).plays(COUNCIL_ROOM)

        assertEquals(listOf(4, 1, 1), after.players.map { it.hand.size })
        assertEquals(2, after.turn.buys)
    }

    @Test
    fun libraryDrawsToSevenPastTheActionsSetAsideWhichAreNotShuffledIn() {
        val asked = realm(listOf(LIBRARY, COPPER, COPPER, COPPER, COPPER, COPPER), deck = listOf(MOAT, VILLAGE), discard = listOf(GOLD)).plays(LIBRARY)
        assertEquals(listOf(VILLAGE), asked.asked?.question?.asks?.getValue(ME)?.laid)
        val after = asked.says("Set aside").says("Keep")

        assertEquals(listOf(MOAT, GOLD), after.current.hand.let { hand -> listOf(MOAT, GOLD).filter(hand::contains) })
        assertEquals(listOf(VILLAGE), after.current.discard)
        assertEquals("it stops where there is nothing left to draw", listOf(COPPER), realm(listOf(LIBRARY), deck = listOf(COPPER)).plays(LIBRARY).current.hand)
        assertNull("a full hand draws nothing", realm(listOf(LIBRARY) + List(7) { COPPER }, deck = listOf(GOLD)).plays(LIBRARY).asked)
    }

    @Test
    fun mineTurnsATreasureIntoOneCostingThreeMoreInHand() {
        val asked = realm(listOf(MINE, SILVER, ESTATE)).plays(MINE).picks(SILVER)

        assertEquals(setOf(COPPER, SILVER, GOLD), asked.gainable)
        assertEquals(listOf(ESTATE, GOLD).sorted(), asked.gains(GOLD).current.hand.sorted())
        assertNull(realm(listOf(MINE, SILVER)).plays(MINE).says("Don't").asked)
    }

    @Test
    fun sentryTrashesDiscardsOrPutsBackEachOfTwoTheLastOnTop() {
        val asked = realm(listOf(SENTRY), deck = listOf(ESTATE, GOLD, COPPER, SILVER)).plays(SENTRY)
        assertEquals(listOf(SILVER), asked.current.hand)

        assertEquals(listOf(ESTATE, COPPER, GOLD), asked.lays(COPPER, "Put back").lays(GOLD, "Put back").current.deck)
        val split = asked.lays(COPPER, "Trash").lays(GOLD, "Discard")
        assertEquals(listOf(COPPER) to listOf(GOLD), split.trash to split.current.discard)
    }

    @Test
    fun witchHandsOutCursesInTurnUntilTheyAreGone() {
        val start = realm(listOf(WITCH), others = List(3) { Player() })
        val after = start.copy(supply = start.supply + (CURSE to 2)).plays(WITCH)

        assertEquals(listOf(1, 1, 0), after.players.drop(1).map { it.discard.size })
    }

    @Test
    fun artisanGainsToTheHandAndPutsAnyCardOnTheDeck() {
        val asked = realm(listOf(ARTISAN, COPPER)).plays(ARTISAN).gains(DUCHY)

        assertEquals(listOf(COPPER, DUCHY).sorted(), asked.current.hand.sorted())
        assertEquals(listOf(DUCHY), asked.picks(DUCHY).current.deck)
    }

    @Test
    fun aDeckThatRunsOutHasTheDiscardsUnderWhatIsLeft() {
        val after = realm(listOf(SMITHY), deck = listOf(GOLD), discard = listOf(ESTATE, ESTATE)).plays(SMITHY)

        assertEquals(listOf(GOLD, ESTATE, ESTATE).sorted(), after.current.hand.sorted())
    }
}
