package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Property.ATLANTIC
import com.sqftware.gamenight.table.Property.BALTIC
import com.sqftware.gamenight.table.Property.BOARDWALK
import com.sqftware.gamenight.table.Property.ELECTRIC
import com.sqftware.gamenight.table.Property.MEDITERRANEAN
import com.sqftware.gamenight.table.Property.ORIENTAL
import com.sqftware.gamenight.table.Property.PARK_PLACE
import com.sqftware.gamenight.table.Property.READING
import com.sqftware.gamenight.table.Property.SHORT_LINE
import com.sqftware.gamenight.table.Property.VERMONT
import com.sqftware.gamenight.table.Property.WATER_WORKS
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.results
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonopolyRulesTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    private val browns = listOf(MEDITERRANEAN, BALTIC)

    /** All the others that can be built on. */
    private val streets = Property.entries.filter { it.isStreet } - browns.toSet()
    private val blues = listOf(PARK_PLACE, BOARDWALK)
    private val roll = Move.Roll(Piles.dice)
    private val chance = 7

    /** Ann's turn. The cards are yet to be shuffled. */
    private val start = MonopolyState(Rules.DEFAULT, List(3) { Player() }, DrawPile.entries.associateWith { it.cards }, seed = 1, turn = ann)

    private fun MonopolyState.withoutCy() = copy(contenders = contenders.without(setOf(cy)))

    private fun MonopolyState.rich(seat: Seat, cash: Int) = changed(seat) { copy(cash = cash) }

    private fun MonopolyState.owning(seat: Seat, vararg properties: Property, houses: Int = 0, isMortgaged: Boolean = false) =
        copy(holdings = holdings + properties.associateWith { Holding(seat, houses, isMortgaged) })

    private fun MonopolyState.owning(seat: Seat, properties: List<Property>, houses: Int = 0, isMortgaged: Boolean = false) =
        owning(seat, *properties.toTypedArray(), houses = houses, isMortgaged = isMortgaged)

    /** Once all that comes of it has. A deed to pick may be picked already. */
    private fun MonopolyState.after(vararg moves: Move) = moves.fold(this) { state, move -> if (move == (state.desk as? Desk.Managing)?.picked?.let(::picking)) state else Monopoly.making(state, state.actor, move) }

    private fun MonopolyState.moves() = Monopoly.legalMoves(this, actor)

    private fun MonopolyState.rolling(vararg dice: Int): MonopolyState {
        val seed = generateSequence(0L) { it + 1 }.first { seed -> Random(seed).let { random -> dice.all { it == Die.faces.random(random) } } }

        return copy(seed = seed).after(roll)
    }

    private fun MonopolyState.landing(spot: Int, seat: Seat = turn) = changed(seat) { copy(spot = spot) }.copy(turn = seat, phase = Phase.Moved()).let { generateSequence(it, Monopoly::onward).last() }

    private fun MonopolyState.landing(property: Property) = landing(Board.spot(Space.Lot(property)))

    private fun MonopolyState.drawing(card: MonopolyCard, at: Int = chance) =
        copy(piles = DrawPile.entries.associateWith { listOf(card, MonopolyCard.Gain(1, "Luck")) }).landing(at)

    private fun MonopolyState.spaceOf(seat: Seat) = Board.spaces[player(seat).spot]

    private val deeds = Say.deeds(ann)

    private fun picking(property: Property) = Move.Take(Piles.of(property), Piles.picked)

    private fun touching(property: Property) = Move.Flip(Piles.of(property), Piles.of(property))

    private fun adding(amount: Int) = Move.Flip(Piles.cash(amount), Piles.cash(amount))

    private fun mortgaging(property: Property, seat: Seat = ann) = arrayOf(Say.deeds(seat), picking(property), Say.mortgage(property), Say.done)

    /** What [property] can have done to it. */
    private fun MonopolyState.work(property: Property) = after(deeds, picking(property)).moves().filterIsInstance<Move.Say>() - Say.done

    // The board and the cards

    @Test
    fun everyPropertyIsOnTheBoardOnceAndEveryPileHasSixteenCards() {
        assertEquals(40, Board.spaces.size)
        assertEquals(Property.entries.toSet(), Board.spaces.filterIsInstance<Space.Lot>().map { it.property }.toSet())
        assertEquals(listOf(5, 10, 12, 24, 39), listOf(Space.Lot(READING), Space.Corner.JAIL, Space.Lot(ELECTRIC), Space.Lot(Property.ILLINOIS), Space.Lot(BOARDWALK)).map(Board::spot))
        assertEquals(listOf(16, 16), DrawPile.entries.map { it.cards.size })
    }

    // Moving

    @Test
    fun passingOrLandingOnGoPaysButMovingBackPastItDoesNot() {
        assertEquals(1700, start.changed(ann) { copy(spot = 38) }.owning(ann, VERMONT).rolling(4, 6).cash(ann))
        assertEquals(1700, start.drawing(MonopolyCard.GoTo(0)).cash(ann))
        assertEquals(1300, start.drawing(MonopolyCard.Back(3)).cash(ann))
    }

    @Test
    fun landingOnGoPaysDoubleOnlyAsAHouseRule() {
        val doubled = start.copy(rules = Rules.DEFAULT.with(Monopoly.doubleGo, true)).changed(ann) { copy(spot = 38) }

        assertEquals(1900, doubled.rolling(1, 1).cash(ann))
        assertEquals("lands on GO and collects $400" to ann, doubled.rolling(1, 1).told())
        assertEquals("only landing on it", 1700, doubled.owning(ann, VERMONT).rolling(4, 6).cash(ann))
        assertEquals("by a card too", 1900, start.copy(rules = doubled.rules).drawing(MonopolyCard.GoTo(0)).cash(ann))
        assertEquals(1700, start.changed(ann) { copy(spot = 38) }.rolling(1, 1).cash(ann))
    }

    @Test
    fun doublesGoAgainButTheThirdGoesToJail() {
        val once = start.owning(ann, ORIENTAL).rolling(3, 3)
        assertEquals(Phase.Starting, once.phase)
        assertEquals(ann, once.actor)

        val thrice = once.copy(doubles = 2).rolling(2, 2)
        assertEquals(Player(1500, Board.jail, jailed = 0), thrice.player(ann))
        assertEquals(Phase.Ending, thrice.phase)
        assertEquals(bea, thrice.after(endTurn).turn)
    }

    @Test
    fun theCornerThatSendsToJailPaysNothingForGoAndEndsARunOfDoubles() {
        val jailed = start.copy(doubles = 1).landing(30)

        assertEquals(Player(1500, Board.jail, jailed = 0), jailed.player(ann))
        assertEquals(Phase.Ending, jailed.phase)
    }

    // Jail

    private val jailed = start.changed(ann) { copy(spot = Board.jail, jailed = 0) }

    @Test
    fun doublesLeaveJailWithNoExtraRoll() {
        val free = jailed.owning(ann, Property.ST_JAMES).rolling(3, 3)

        assertEquals(Player(1500, 16), free.player(ann))
        assertEquals(Phase.Ending, free.phase)
    }

    @Test
    fun theThirdRollThatFailsPaysAndMoves() {
        val failed = jailed.rolling(1, 2)
        assertEquals(Player(1500, Board.jail, jailed = 1), failed.player(ann))
        assertEquals(Phase.Ending, failed.phase)

        val third = jailed.changed(ann) { copy(jailed = 2) }.rolling(1, 2)
        assertEquals(Player(1450, 13), third.player(ann))
        assertEquals(Phase.Buying(Property.STATES), third.phase)
    }

    @Test
    fun whoeverCannotPayAfterTheThirdRollRaisesItFirst() {
        val stuck = jailed.changed(ann) { copy(cash = 10, jailed = 2) }.owning(ann, READING).rolling(1, 2)
        assertEquals(listOf(deeds, Say.trade), stuck.moves())

        val paid = stuck.after(*mortgaging(READING), Say.pay(50))
        assertEquals(Player(60, 13), paid.player(ann))
    }

    @Test
    fun nobodyIsWaitedOnOnceThatHasEndedTheGame() {
        val broke = jailed.changed(ann) { copy(cash = 10, jailed = 2) }.rolling(1, 2)
        val over = broke.withoutCy().after(Say.bankrupt)

        assertEquals(setOf(bea), over.outcome?.places?.first())
        assertNull(Monopoly.onward(over))
        assertEquals(emptySet<Seat>(), Monopoly.waitingOn(over, able = emptySet()))
    }

    @Test
    fun bailOrACardComesBeforeTheRoll() {
        assertEquals(Player(1450, Board.jail), jailed.after(Say.bail).player(ann))
        assertFalse(Say.bail in jailed.rich(ann, 49).moves())

        val carded = jailed.owning(ann, READING).copy(pardons = mapOf(DrawPile.CHEST to ann), piles = start.piles + (DrawPile.CHEST to listOf(MonopolyCard.Arrest)))
        assertEquals(listOf(Say.deedsTouched(ann), Say.trade, Say.bail, Say.useCard, roll), carded.moves())
        assertEquals(1575, jailed.owning(ann, ELECTRIC).copy(pardons = mapOf(DrawPile.CHEST to ann)).after(Say.deedsTouched(ann), Say.mortgage(ELECTRIC)).cash(ann))

        val free = carded.after(Say.useCard)
        assertEquals(Player(1500, Board.jail), free.player(ann))
        assertEquals(listOf(MonopolyCard.Arrest, MonopolyCard.Pardon), free.piles[DrawPile.CHEST])
        assertEquals(listOf(deeds, Say.trade, roll), free.moves())
    }

    @Test
    fun rentIsCollectedInJail() = assertEquals(1502, start.owning(bea, MEDITERRANEAN).changed(bea) { copy(jailed = 1) }.landing(MEDITERRANEAN).cash(bea))

    // Rent

    @Test
    fun rentFollowsWhatItsOwnerHas() {
        fun MonopolyState.paidOn(property: Property) = 1500 - landing(property).cash(ann)

        assertEquals(50, start.owning(bea, BOARDWALK).paidOn(BOARDWALK))
        assertEquals(100, start.owning(bea, blues).paidOn(BOARDWALK))
        assertEquals(100, start.owning(bea, BOARDWALK).owning(bea, PARK_PLACE, isMortgaged = true).paidOn(BOARDWALK))
        assertEquals(200, start.owning(bea, blues, houses = 1).paidOn(BOARDWALK))
        assertEquals(0, start.owning(bea, BOARDWALK, isMortgaged = true).paidOn(BOARDWALK))
        assertEquals(0, start.owning(ann, BOARDWALK).paidOn(BOARDWALK))
        assertEquals(listOf(25, 50, 100, 200), (1..4).map { start.owning(bea, DeedGroup.RAILROAD.properties.take(it)).paidOn(READING) })
        assertEquals(4 * 7, start.copy(dice = listOf(3, 4)).owning(bea, ELECTRIC).paidOn(ELECTRIC))
        assertEquals(10 * 7, start.copy(dice = listOf(3, 4)).owning(bea, ELECTRIC, WATER_WORKS).paidOn(ELECTRIC))
    }

    // Cards

    @Test
    fun theNearestRailroadIsAheadAndItsOwnerIsPaidDouble() {
        val card = MonopolyCard.Nearest(DeedGroup.RAILROAD)
        val paid = start.owning(bea, READING).drawing(card, at = 36)
        assertEquals(Space.Lot(READING), paid.spaceOf(ann))
        assertEquals(1500 + 200 - 50, paid.cash(ann))
        assertEquals(1550, paid.cash(bea))

        assertEquals(Phase.Buying(Property.PENNSYLVANIA_RAILROAD), start.owning(bea, READING).drawing(card).phase)
        assertEquals(1500, start.owning(ann, Property.PENNSYLVANIA_RAILROAD).drawing(card).cash(ann))
    }

    @Test
    fun theOwnerOfTheNearestUtilityIsPaidTenTimesANewRoll() {
        val paid = start.owning(bea, WATER_WORKS).drawing(MonopolyCard.Nearest(DeedGroup.UTILITY), at = 22)

        assertEquals(1, paid.rolls)
        assertEquals(1500 - 10 * paid.dice.sum(), paid.cash(ann))
        assertEquals(Phase.Ending, paid.phase)
    }

    @Test
    fun threeBackFromTheLastChanceDrawsFromTheChest() {
        val drawn = start.copy(piles = mapOf(DrawPile.CHANCE to listOf(MonopolyCard.Back(3)), DrawPile.CHEST to listOf(MonopolyCard.Gain(20, "Luck")))).landing(36)

        assertEquals(Player(1520, 33), drawn.player(ann))
    }

    @Test
    fun aCardGoesUnderItsPileUnlessItIsKept() {
        assertEquals(listOf(MonopolyCard.Gain(1, "Luck"), MonopolyCard.Fine(15, "Speeding")), start.drawing(MonopolyCard.Fine(15, "Speeding")).piles[DrawPile.CHANCE])

        val kept = start.drawing(MonopolyCard.Pardon)
        assertEquals(listOf(MonopolyCard.Gain(1, "Luck")), kept.piles[DrawPile.CHANCE])
        assertEquals(mapOf(DrawPile.CHANCE to ann), kept.pardons)
    }

    @Test
    fun everyoneStillInPaysOrIsPaid() {
        assertEquals(listOf(1400, 1550, 1550), start.drawing(MonopolyCard.Treat(50)).players.map { it.cash })
        assertEquals(listOf(1510, 1490, 1500), start.withoutCy().drawing(MonopolyCard.Collect(10)).players.map { it.cash })
    }

    @Test
    fun severalWhoCannotPayEachSeeToItInTurn() {
        val owed = start.rich(bea, 5).rich(cy, 5).owning(bea, READING).owning(cy, SHORT_LINE).drawing(MonopolyCard.Collect(10))
        assertEquals(bea, owed.actor)

        val next = owed.after(*mortgaging(READING, bea), Say.pay(10))
        assertEquals(cy, next.actor)
        assertEquals(1510, next.cash(ann))

        val last = next.after(*mortgaging(SHORT_LINE, cy), Say.pay(10))
        assertEquals(ann, last.actor)
        assertEquals(1520, last.cash(ann))
    }

    @Test
    fun repairsAreCountedByTheBuilding() {
        val built = start.owning(ann, browns, houses = 3).owning(ann, blues, houses = 5)

        assertEquals(1500 - 6 * 25 - 2 * 100, built.drawing(MonopolyCard.Repairs(25, 100, "Repairs")).cash(ann))
    }

    @Test
    fun freeParkingPaysOutOnlyAsAHouseRule() {
        val taxed = start.copy(rules = Rules.DEFAULT.with(Monopoly.parkingPot, true)).landing(4).landing(20, bea)
        assertEquals(listOf(1300, 1700, 1500), taxed.players.map { it.cash })
        assertEquals(0, taxed.pot)

        assertEquals(1500, start.landing(4).landing(20, bea).cash(bea))
    }

    // Buying and auctions

    private val buying = start.landing(BALTIC)

    @Test
    fun whoeverLandsOnAPropertyMayBuyIt() {
        val bought = buying.after(Say.buy(BALTIC))

        assertEquals(1440, bought.cash(ann))
        assertEquals(Holding(ann), bought.holdings[BALTIC])
        assertFalse(Say.buy(BALTIC) in start.rich(ann, 59).landing(BALTIC).moves())
    }

    @Test
    fun anAuctionGoesAroundFromTheLeftUntilOneIsLeft() {
        val opened = buying.after(Say.auction)
        assertEquals(bea, opened.actor)
        assertEquals(listOf(Say.bid(1), Say.bid(10), Say.bid(100), Say.pass), opened.moves())

        val raised = opened.after(Say.bid(10), Say.pass, Say.bid(20))
        assertEquals(bea, raised.actor)
        assertEquals(listOf(Say.bid(21), Say.bid(30), Say.bid(120), Say.pass), raised.moves())

        val sold = raised.after(Say.pass)
        assertEquals(Holding(ann), sold.holdings[BALTIC])
        assertEquals(1480, sold.cash(ann))
        assertEquals(ann, sold.actor)
    }

    @Test
    fun theLastLeftIsAskedBeforeItBuysWhatNobodyBidOn() {
        val last = buying.after(Say.auction, Say.pass, Say.pass)
        assertEquals(ann, last.actor)

        assertEquals(1499, last.after(Say.bid(1)).cash(ann))
        assertEquals(emptyMap<Property, Holding>(), last.after(Say.pass).holdings)
    }

    @Test
    fun whoeverCannotBeatTheBidIsOutOfTheAuction() {
        val opened = buying.rich(cy, 50).rich(bea, 105).after(Say.auction)
        assertEquals(listOf(Say.bid(1), Say.bid(10), Say.bid(100), Say.pass), opened.moves())

        assertEquals(ann, opened.after(Say.bid(100)).actor)
        assertEquals(Holding(bea), opened.after(Say.bid(100), Say.pass).holdings[BALTIC])
        assertEquals(listOf(Say.bid(101), Say.pass), opened.after(Say.bid(100)).rich(ann, 105).moves())
    }

    @Test
    fun withoutAuctionsWhatIsNotBoughtStaysTheBanks() {
        val left = start.copy(rules = Rules.DEFAULT.with(Monopoly.auctions, false)).landing(BALTIC)

        assertEquals(listOf(Say.leave, Say.buy(BALTIC)), left.moves())
        assertEquals(listOf(endTurn), left.after(Say.leave).moves())
    }

    // Building and mortgages

    @Test
    fun onlyAWholeColorIsBuiltOnAndEvenly() {
        assertFalse(Say.build(BALTIC) in start.owning(ann, BALTIC).work(BALTIC))
        assertFalse(Say.build(BALTIC) in start.owning(ann, BALTIC).owning(ann, MEDITERRANEAN, isMortgaged = true).work(BALTIC))
        assertFalse(start.owning(ann, DeedGroup.RAILROAD.properties).work(READING).any { it.word.startsWith("Build") })

        assertEquals(Desk.Managing(MEDITERRANEAN), start.owning(ann, listOf(MEDITERRANEAN, ORIENTAL)).after(deeds).desk)
        assertEquals(Desk.Managing(PARK_PLACE), start.owning(ann, blues + ORIENTAL).after(deeds).desk)

        val built = start.owning(ann, browns).after(deeds, picking(BALTIC), Say.build(BALTIC))
        assertEquals(1450, built.cash(ann))
        assertEquals(1, built.houses(BALTIC))
        assertFalse(Say.build(BALTIC) in built.after(picking(BALTIC)).moves())
    }

    @Test
    fun theNextOfAColorToBuildOnIsPickedByItself() {
        val oranges = DeedGroup.ORANGE.properties
        val managing = start.owning(ann, oranges).rich(ann, 750).after(deeds, picking(oranges[1]))
        val built = (1..7).runningFold(managing) { state, _ -> state.after(Say.build(oranges[1])) }

        assertEquals(listOf(1, 2, 0, 1, 2, 0, 1).map { Desk.Managing(oranges[it]) } + Desk.Managing(), built.map { it.desk })
        assertEquals(listOf(2, 3, 2), oranges.map(built.last()::houses))
    }

    @Test
    fun buildingsAreSoldEvenlyAtHalfPrice() {
        val uneven = start.owning(ann, MEDITERRANEAN, houses = 1).owning(ann, BALTIC, houses = 2)
        assertEquals(listOf(Say.build(MEDITERRANEAN)), uneven.work(MEDITERRANEAN))

        val sold = uneven.after(deeds, picking(BALTIC), Say.sell("house", 25))
        assertEquals(1525, sold.cash(ann))
        assertEquals(1, sold.houses(BALTIC))
    }

    @Test
    fun thereAreOnlySoManyHousesAndHotels() {
        val houseless = start.owning(bea, streets.take(8), houses = 4).owning(ann, browns)
        assertEquals(0, houseless.housesLeft)
        assertFalse(Say.build(BALTIC) in houseless.work(BALTIC))

        val hotels = start.owning(bea, streets.take(11), houses = 5).owning(ann, browns, houses = 4)
        assertTrue(Say.build(BALTIC) in hotels.work(BALTIC))
        assertFalse(Say.build(BALTIC) in hotels.owning(bea, streets.take(12), houses = 5).work(BALTIC))
    }

    @Test
    fun aHotelTakesItsHousesBackAndNeedsThemToBeSoldAlone() {
        val hotel = start.owning(ann, browns, houses = 4).after(deeds, picking(BALTIC), Say.build(BALTIC))
        assertEquals(28, hotel.housesLeft)
        assertEquals(11, hotel.hotelsLeft)
        assertEquals(4, hotel.after(picking(BALTIC), Say.sell("hotel", 25)).houses(BALTIC))

        val short = hotel.owning(bea, Property.entries.filter { it.isStreet }.drop(2).take(7), houses = 4)
        val cleared = short.after(picking(BALTIC), Say.sell("all", 9 * 25))
        assertEquals(0, cleared.houses(BALTIC) + cleared.houses(MEDITERRANEAN))
        assertEquals(hotel.cash(ann) + 9 * 25, cleared.cash(ann))
        assertEquals(short.raisable(ann), cleared.raisable(ann))
    }

    @Test
    fun aMortgageIsLiftedForATenthMore() {
        val mortgaged = start.owning(ann, ELECTRIC).after(deeds, picking(ELECTRIC), Say.mortgage(ELECTRIC))
        assertEquals(1575, mortgaged.cash(ann))
        assertEquals(listOf(Deed(ELECTRIC, isMortgaged = true)), Monopoly.view(mortgaged, bea).piles.single { it.id == Piles.deeds(ann) }.pieces)

        val lifted = mortgaged.after(Say.lift(83))
        assertEquals(1492, lifted.cash(ann))
        assertFalse(lifted.isMortgaged(ELECTRIC))
        assertFalse(Say.mortgage(BALTIC) in start.owning(ann, BALTIC).owning(ann, MEDITERRANEAN, houses = 1).work(BALTIC))
    }

    // What is shown, and to whom

    @Test
    fun everyoneSeesWhatCashEachHas() {
        val paid = start.owning(bea, BOARDWALK).landing(BOARDWALK)

        for (seat in listOf(ann, bea)) assertEquals(listOf(1450, 1550), Monopoly.view(paid, seat).cash.take(2))
    }

    private fun MonopolyState.seesADesk() = contenders.seats.filter { seat -> Monopoly.view(this, seat).piles.any { (it.place as? PilePlace.Cell)?.shade == Shade.CHOICE } }

    private fun MonopolyState.told() = notice?.let { it.text to it.seat }

    @Test
    fun onlyThoseItConcernsSeeADesk() {
        val managing = traders.after(deeds)
        assertEquals(listOf(ann), managing.seesADesk())

        val picked = trading.after(touching(BALTIC))
        assertEquals(listOf(ann), picked.seesADesk())
        assertEquals(listOf(ann, bea), picked.after(Say.offer).seesADesk())
        assertEquals(listOf(ann), picked.after(Say.offer, Say.decline).seesADesk())
    }

    @Test
    fun theTermsOfATradeAreForEveryoneOnceItIsOffered() {
        fun MonopolyState.seesTerms() = contenders.seats.filter { seat -> Monopoly.view(this, seat).facts.any { it.label == "{0} gives" && it.value == "Baltic Ave." } }
        val picked = trading.after(touching(BALTIC))

        assertEquals(listOf(listOf(ann), listOf(ann, bea, cy), listOf(ann)), listOf(picked, picked.after(Say.offer), picked.after(Say.offer, Say.decline)).map { it.seesTerms() })
    }

    @Test
    fun theTokenThatMovedLastGlowsUntilAnotherMoves() {
        fun MonopolyState.glowing() = Monopoly.view(this, cy).piles.filter { it.glow.isNotEmpty() }.map { it.label }
        val moved = start.owning(ann, BALTIC).rolling(1, 2)

        assertEquals(emptyList<String>(), start.glowing())
        assertEquals(listOf("Baltic Ave."), moved.glowing())
        assertEquals(listOf("Baltic Ave."), moved.after(endTurn).glowing())
        assertEquals(listOf("Jail"), start.landing(30).glowing())
    }

    @Test
    fun whatIsForSaleIsToldWithItsPriceAndRentWithWhatItIsFor() {
        assertEquals("lands on Baltic Ave., for sale at $60" to ann, start.rolling(1, 2).told())
        assertEquals("pays {1} $50 rent for Boardwalk" to ann, start.owning(bea, BOARDWALK).landing(BOARDWALK).told())
    }

    @Test
    fun everyoneIsToldOfATrade() {
        val offered = trading.after(touching(BALTIC), Say.offer)

        assertEquals("offers {1} a trade" to ann, offered.told())
        assertEquals("declines" to bea, offered.after(Say.decline).told())
        assertEquals("takes it back" to ann, Monopoly.making(offered, ann, Say.cancel).told())
        assertEquals("gives {1} Baltic Ave. for nothing" to ann, offered.after(Say.accept).told())
    }

    @Test
    fun aTradeOfManyDeedsIsToldOnOneLine() {
        val rails = DeedGroup.RAILROAD.properties
        val trade = Desk.Trading(bea, rails.toSet() + BOARDWALK, cash = -200)

        assertEquals("gives {1} 4 deeds for $200 and Boardwalk" to ann, start.owning(ann, *rails.toTypedArray()).owning(bea, BOARDWALK).traded(trade).told())
    }

    @Test
    fun everyoneIsToldOfAnAuction() {
        val moves = listOf(Say.auction, Say.bid(10), Say.pass, Say.bid(20), Say.pass)
        val told = moves.runningFold(buying) { state, move -> state.after(move) }.drop(1).map { it.told() }

        assertEquals(listOf("puts Baltic Ave. up for auction" to ann, "bids $10" to bea, "passes" to cy, "bids $20" to ann, "buys Baltic Ave. for $20" to ann), told)
    }

    @Test
    fun everyoneIsToldOfADebt() {
        assertEquals("owes {1} $100 rent for Boardwalk" to ann, owing.landing(BOARDWALK).told())
        assertEquals("owes the bank $200" to ann, owing.landing(4).told())
        assertEquals("owes Free Parking $200" to ann, owing.copy(rules = Rules.DEFAULT.with(Monopoly.parkingPot, true)).landing(4).told())

        val both = start.rich(bea, 5).rich(cy, 5).owning(bea, READING).drawing(MonopolyCard.Collect(10))
        assertEquals("owes {0} $10" to bea, both.told())
        assertEquals("owes {0} $10" to cy, both.after(*mortgaging(READING, bea), Say.pay(10)).told())
    }

    @Test
    fun whoeverLandsIsToldWhyNothingIsPaid() = assertEquals("lands on Boardwalk, which is mortgaged" to ann, start.owning(bea, BOARDWALK, isMortgaged = true).landing(BOARDWALK).told())

    @Test
    fun anOwnerInJailCollectsNoRentOnlyAsAHouseRule() {
        val inJail = start.owning(bea, BOARDWALK).changed(bea) { copy(spot = Board.jail, jailed = 0) }
        val free = inJail.copy(rules = Rules.DEFAULT.with(Monopoly.noJailRent, true)).landing(BOARDWALK)

        assertEquals(listOf(1500, 1500), free.players.take(2).map { it.cash })
        assertEquals("lands on Boardwalk, whose owner is in jail" to ann, free.told())
        assertEquals("pays {1} $50 rent for Boardwalk" to ann, inJail.landing(BOARDWALK).told())
        assertEquals("just visiting", "pays {1} $50 rent for Boardwalk" to ann, start.owning(bea, BOARDWALK).changed(bea) { copy(spot = Board.jail) }.copy(rules = free.rules).landing(BOARDWALK).told())
    }

    // Debts and bankruptcy

    /** Ann owes Bea $100 for Boardwalk, and has $10. */
    private val owing = start.rich(ann, 10).owning(bea, blues)

    @Test
    fun whoeverCannotPayOnlyRaisesMoneyUntilTheyPay() {
        val owed = owing.owning(ann, browns, houses = 2).owning(ann, READING).owning(ann, SHORT_LINE, isMortgaged = true).landing(BOARDWALK)
        assertEquals(listOf(deeds, Say.trade), owed.moves())
        assertEquals(listOf(Say.sell("house", 25)), owed.work(BALTIC))
        assertEquals(emptyList<Move>(), owed.rich(ann, 2000).work(SHORT_LINE))

        val raised = owed.after(*mortgaging(READING))
        assertEquals(listOf(deeds, Say.trade, Say.pay(100)), raised.moves())

        val paid = raised.after(Say.pay(100))
        assertEquals(listOf(10, 1600), listOf(ann, bea).map(paid::cash))
        assertTrue(endTurn in paid.moves())
    }

    @Test
    fun onlyWhoeverCouldNotRaiseEnoughCanGoBankrupt() {
        fun canGo(cash: Int) = Say.bankrupt in owing.rich(ann, cash).owning(ann, MEDITERRANEAN, BALTIC).owning(ann, READING, isMortgaged = true).landing(BOARDWALK).moves()

        assertFalse(canGo(40))
        assertTrue(canGo(39))
    }

    @Test
    fun allOfABankruptPlayersThingsGoToWhoeverTheyOweWithATenthOfAnyMortgage() {
        val broke = owing.owning(bea, blues, houses = 5).owning(ann, browns, houses = 1).owning(ann, READING, isMortgaged = true).copy(pardons = mapOf(DrawPile.CHEST to ann))
        val end = broke.landing(BOARDWALK).after(Say.bankrupt)

        assertEquals(setOf(bea, cy), end.stillIn)
        assertEquals(listOf(0, 1500 + 10 + 2 * 25 - 10), listOf(ann, bea).map(end::cash))
        assertEquals(listOf(Holding(bea), Holding(bea), Holding(bea, isMortgaged = true, hasPaidInterest = true)), (browns + READING).map(end.holdings::get))
        assertEquals(mapOf(DrawPile.CHEST to bea), end.pardons)
        assertEquals(bea, end.turn)
        assertEquals(Phase.Starting, end.phase)
    }

    @Test
    fun whatTheBankIsLeftIsAuctionedUnmortgaged() {
        val broke = start.rich(ann, 10).owning(ann, READING, SHORT_LINE, isMortgaged = true).copy(pardons = mapOf(DrawPile.CHEST to ann), piles = start.piles + (DrawPile.CHEST to emptyList()))
        val first = broke.landing(4).after(Say.bankrupt)
        assertEquals(READING, first.auction?.property)
        assertEquals(listOf(bea, cy), first.auction?.bidders)
        assertEquals(listOf(MonopolyCard.Pardon), first.piles[DrawPile.CHEST])

        val second = first.after(Say.bid(10), Say.pass)
        assertEquals(Holding(bea), second.holdings[READING])
        assertEquals(SHORT_LINE, second.auction?.property)

        val over = second.after(Say.pass, Say.pass)
        assertNull(over.holdings[SHORT_LINE])
        assertEquals(bea, over.actor)
        assertEquals(listOf(Say.deeds(bea), Say.trade, roll), over.moves())
    }

    @Test
    fun withoutAuctionsWhatTheBankIsLeftCanBeBoughtAgain() {
        val broke = start.copy(rules = Rules.DEFAULT.with(Monopoly.auctions, false)).rich(ann, 10).owning(ann, READING, isMortgaged = true)
        val end = broke.landing(4).after(Say.bankrupt)

        assertEquals(emptyMap<Property, Holding>(), end.holdings)
        assertEquals(bea, end.actor)
    }

    @Test
    fun nothingIsOwedToWhoeverIsOut() {
        val end = start.rich(ann, 0).rich(bea, 5).copy(debts = listOf(Debt(ann, null, 50), Debt(bea, ann, 10)), phase = Phase.Ending).after(Say.bankrupt)

        assertEquals(emptyList<Debt>(), end.debts)
        assertEquals(bea, end.actor)
        assertEquals(5, end.cash(bea))
    }

    @Test
    fun theLastOneInWins() {
        val end = owing.withoutCy().landing(BOARDWALK).after(Say.bankrupt)

        assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann), setOf(cy))), Monopoly.outcome(end))
    }

    private val short = Rules.DEFAULT.with(Monopoly.shortGame, true)

    @Test
    fun aShortGameStartsWithTwoPropertiesEachAndEndsWithTheFirstOut() {
        val dealt = Monopoly.start(8, short, seed = 1)
        assertEquals(List(8) { 2 }, dealt.contenders.seats.map { dealt.ownedBy(it).size })

        val end = owing.copy(rules = short).owning(bea, READING, isMortgaged = true).rich(cy, 2300).landing(BOARDWALK).after(Say.bankrupt)
        assertEquals(1510 + 750 + 100, end.worth(bea))
        assertEquals(outcomeOf(listOf(setOf(bea), setOf(cy), setOf(ann))), Monopoly.outcome(end))
    }

    @Test
    fun aShortGameHasHotelsAfterThreeHouses() {
        val built = start.copy(rules = short).owning(ann, browns, houses = 3)
        val hotel = built.after(deeds, picking(BALTIC), Say.build(BALTIC))

        assertEquals(listOf(HOTEL, 29, 11), listOf(hotel.houses(BALTIC), hotel.housesLeft, hotel.hotelsLeft))
        assertEquals(built.worth(ann), hotel.worth(ann))
        assertEquals(3, hotel.after(picking(BALTIC), Say.sell("hotel", 25)).houses(BALTIC))

        val stuck = hotel.owning(bea, streets.take(9), houses = 3).owning(bea, streets[9], houses = 2)
        assertEquals(0, stuck.housesLeft)
        assertEquals(hotel.cash(ann) + 7 * 25, stuck.after(picking(BALTIC), Say.sell("all", 7 * 25)).cash(ann))
    }

    @Test
    fun aShortGameHasOneTryToRollOutOfJail() {
        assertEquals(Player(1450, 13), jailed.copy(rules = short).rolling(1, 2).player(ann))
        assertEquals(Player(1500, 16), jailed.copy(rules = short).owning(ann, Property.ST_JAMES).rolling(3, 3).player(ann))
    }

    // Trades

    /** Ann has Baltic, and Bea has Mediterranean and a mortgaged railroad. */
    private val traders = start.owning(ann, BALTIC).owning(bea, MEDITERRANEAN).owning(bea, READING, isMortgaged = true)
    private val trading = traders.after(Say.trade, Move.Point(bea))

    @Test
    fun aTradeIsOfferedToOneWhoTakesItOrLeavesIt() {
        val offered = trading.after(touching(BALTIC), touching(MEDITERRANEAN), touching(READING), adding(100), adding(100), adding(-10), Say.offer)
        assertEquals(bea, offered.actor)
        assertEquals(listOf(Say.accept, Say.decline), offered.moves())

        val accepted = offered.after(Say.accept)
        assertEquals(listOf(bea, ann, ann), listOf(BALTIC, MEDITERRANEAN, READING).map { accepted.holdings.getValue(it).owner })
        assertTrue(accepted.isMortgaged(READING))
        assertEquals(listOf(1500 - 190 - 10, 1690), listOf(ann, bea).map(accepted::cash))
        assertEquals(listOf(deeds, Say.trade, roll), accepted.moves())

        assertEquals(offered.desk, offered.after(Say.decline, Say.offer).desk)
        assertEquals(traders, offered.after(Say.decline, Say.cancel).copy(notice = null))
    }

    @Test
    fun theTenthPaidForAMortgageIsNotPaidAgainByTheEndOfTheTurn() {
        fun MonopolyState.next(turn: Seat) = copy(phase = Phase.Ending).after(endTurn).copy(turn = turn)

        val taken = trading.after(touching(BALTIC), touching(READING), Say.offer, Say.accept)
        assertEquals(1490, taken.cash(ann))
        assertEquals(1390, taken.after(deeds, picking(READING), Say.lift(100)).cash(ann))
        assertTrue(Say.lift(110) in taken.next(ann).work(READING))

        // Whoever is given one on another's turn has until the end of their own
        val given = start.owning(ann, READING, isMortgaged = true).after(Say.trade, Move.Point(bea), touching(READING), Say.offer, Say.accept)
        assertTrue(Say.lift(100) in given.next(bea).after(Say.deeds(bea), picking(READING)).moves())
    }

    @Test
    fun anOfferCanBeWithdrawnWhileTheOtherIsWaitedOn() {
        val offered = start.owning(ann, READING).copy(desk = Desk.Trading(bea, setOf(READING), isOffered = true))

        assertEquals(setOf(bea), Monopoly.waitingOn(offered, able = setOf(ann, bea)))
        assertEquals(listOf(Say.cancel), Monopoly.legalMoves(offered, ann))
        assertNull(Monopoly.making(offered, ann, Say.cancel).desk)
    }

    @Test
    fun aTradeIsOfMoreThanMoneyAndOfNoMoreThanThereIs() {
        assertFalse(Say.offer in trading.after(adding(100)).moves())
        assertFalse(Say.offer in trading.after(touching(BALTIC), touching(BALTIC)).moves())

        val poor = traders.rich(ann, 15).rich(bea, 5).after(Say.trade, Move.Point(bea), adding(10))
        assertEquals(listOf(-10).map(::adding), poor.moves().filterIsInstance<Move.Flip>().filter { it.from.name.startsWith("cash") })
    }

    @Test
    fun whatIsPaidInATradeIsTakenBackAtATouch() {
        fun takingBack(seat: Seat) = Piles.paid(seat).let { Move.Flip(it, it) }
        fun MonopolyState.takenBack() = listOf(ann, bea).map(::takingBack).filter { it in moves() }

        assertEquals(emptyList<Move>(), trading.takenBack())
        assertEquals(listOf(takingBack(ann)), trading.after(adding(100)).takenBack())
        assertEquals(listOf(takingBack(bea)), trading.after(adding(10), adding(-100)).takenBack())
        assertEquals(trading, trading.after(adding(100), adding(10), takingBack(ann)))
    }

    @Test
    fun nothingOfAColorWithBuildingsIsTraded() {
        val built = start.owning(ann, MEDITERRANEAN).owning(ann, BALTIC, houses = 1).owning(bea, READING).after(Say.trade, Move.Point(bea))

        assertEquals(listOf(touching(READING)), built.moves().filterIsInstance<Move.Flip>().filterNot { it.from.name.startsWith("cash") })
    }

    @Test
    fun jailCardsAreTraded() {
        val card = Piles.of(DrawPile.CHANCE)
        val traded = start.copy(pardons = mapOf(DrawPile.CHANCE to bea)).after(Say.trade, Move.Point(bea), Move.Flip(card, card), adding(10), Say.offer, Say.accept)

        assertEquals(mapOf(DrawPile.CHANCE to ann), traded.pardons)
        assertEquals(1490, traded.cash(ann))
    }

    @Test
    fun withTwoLeftThereIsNobodyToChoose() =
        assertTrue(touching(BALTIC) in traders.withoutCy().after(Say.trade).moves())

    @Test
    fun aDebtCanBeRaisedByATradeWhoseTakerMayThenOweForAMortgage() {
        val owed = owing.owning(ann, ATLANTIC, isMortgaged = true).rich(cy, 100).landing(BOARDWALK)
        val traded = owed.after(Say.trade, Move.Point(cy), touching(ATLANTIC), adding(-100), Say.offer, Say.accept)
        assertEquals(listOf(Debt(ann, bea, 100, on = BOARDWALK), Debt(cy, null, 13)), traded.debts)

        val paid = traded.after(Say.pay(100))
        assertEquals(cy, paid.actor)
        assertEquals(listOf(Say.bankrupt, Say.deeds(cy), Say.trade), paid.moves())
    }

    // Its numbers

    @Test
    fun aRentCountsOnceItIsPaid() {
        val fined = start.rich(ann, 20).owning(ann, READING).owning(bea, BOARDWALK).withoutCy().copy(debts = listOf(Debt(ann, bea, 50, on = BOARDWALK), Debt(ann, null, 1000)))
        val paying = listOf(deeds, Say.mortgage(READING), Say.done, Say.pay(50), Say.bankrupt).map { ann to it }
        val paid = Monopoly.results(fined, players = 3, *paying.toTypedArray())

        assertEquals(listOf(0, 50, 0), paid.line("Rent collected"))
        assertEquals(listOf(50, 0, 0), paid.line("Rent paid"))
        assertEquals(listOf(null, 50, null), paid.line("Highest rent"))

        // What is left to whoever it was owed to is no rent
        val ruined = Monopoly.results(fined.copy(holdings = fined.holdings - READING), players = 3, ann to Say.bankrupt)
        assertNull(ruined.line("Rent collected"))
    }

    @Test
    fun aSeatResignsBeforeItRollsButNotInJailWhereItsButtonsFillTheLine() {
        assertEquals(listOf(ann), Monopoly.matchFrom(start, players = 3).mayResign)
        assertEquals(emptyList<Seat>(), Monopoly.matchFrom(jailed, players = 3).mayResign)
        assertEquals(emptyList<Seat>(), Monopoly.matchFrom(buying, players = 3).mayResign)
    }

    @Test
    fun onceAllButOneResignTheOthersPlaceByWhatTheyAreWorthInAShortGameToo() {
        val richer = start.rich(ann, 10).owning(ann, blues)

        for (rules in listOf(Rules.DEFAULT, short)) {
            assertEquals(listOf(setOf(bea), setOf(cy), setOf(ann)), Monopoly.matchFrom(richer.copy(rules = rules), players = 3).resigning(listOf(ann, cy)).outcome?.places)
        }
    }
}
