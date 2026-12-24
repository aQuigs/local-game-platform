package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.bank
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.bought
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.buy
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.done
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.gems
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.hand
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.pass
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.patron
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.reserve
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.shown
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.targetOption
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.visitors
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JewelersRowContractTest : DeckGameContract<JewelersRowState, Piece>(JewelersRow) {
    override fun pack(players: Int, rules: Rules) = Shop.entries.flatMap { it.jewels }.map { it.piece } + Gem.entries.flatMap { JewelersRow.stock(it, players) }

    /** Which patrons come is up to the deal. */
    override fun added(state: JewelersRowState) = state.table.cards.filter { piece -> Patron.entries.any { it.token == piece } }

    override fun asOnTable(pile: PileView) = pile.copy(counters = emptyMap(), deck = null, playsAtTouch = false)

    /** Buys whenever it can, or the game may never end. */
    override fun choose(snapshot: Snapshot, random: Random): Move? =
        snapshot.moves.filter { it is Move.PointAt && it.word == "Buy" }.randomOrNull(random)?.takeIf { random.nextInt(8) > 0 } ?: snapshot.moves.randomOrNull(random)
}

class JewelersRowTest {
    private val pair = seats(2)
    private val ann = pair[0]
    private val bea = pair[1]

    /** Of two players, with the decks in the order they are made in, and no patrons that anyone is near to but those named. */
    private fun game(come: List<Patron> = listOf(Patron.CAPTAIN, Patron.CHEF, Patron.BOTANIST), rules: Rules = Rules.DEFAULT) =
        JewelersRow.laidOut(2, Shop.entries.associateWith { it.jewels.reversed() }, come, rules)

    private fun JewelersRowState.makes(move: Move) = JewelersRow.making(this, turn, move)
    private fun JewelersRowState.moves() = JewelersRow.legalMoves(this, turn)
    private fun JewelersRowState.takes(vararg gems: Gem) = gems.fold(this) { game, gem -> game.makes(JewelersRow.take(game.turn, gem, game.held(bank(gem)))) }
    private fun JewelersRowState.givesBack(gem: Gem) = makes(JewelersRow.give(turn, gem, held(gems(turn, gem))))
    private fun JewelersRowState.takeable() = Gem.entries.filter { JewelersRow.take(turn, it, held(bank(it))) in moves() }
    private fun JewelersRowState.returnable() = Gem.entries.filter { JewelersRow.give(turn, it, held(gems(turn, it))) in moves() }
    private fun JewelersRowState.worded(word: String) = moves().filterIsInstance<Move.PointAt>().filter { it.word == word }
    private fun JewelersRowState.buyable() = worded("Buy").map { it.pile }
    private fun JewelersRowState.held(seat: Seat) = Gem.entries.associateWith { held(gems(seat, it)) }.filterValues { it > 0 }

    /** With so many gems from the bank in front of [seat]. */
    private fun JewelersRowState.with(seat: Seat, vararg gems: Pair<Gem, Int>) = copy(table = gems.fold(table) { table, (gem, count) -> table.moveTop(bank(gem), count, gems(seat, gem)) })

    /** With so many cards of a stone bought by [seat], from the bottom of the first deck that has them. */
    private fun JewelersRowState.owning(seat: Seat, vararg jewels: Pair<Gem, Int>) = copy(
        table = jewels.fold(table) { table, (gem, count) ->
            val deck = JewelersRow.deck(Shop.STALL)

            table.move(deck, table[deck].indices.filter { (table[deck][it] as ScannedCard).jewel.gem == gem }.take(count), bought(seat, gem))
        },
    )

    /** With so many cards reserved by [seat] from the first places of the stall, which are filled again. */
    private fun JewelersRowState.reserving(seat: Seat, count: Int) = JewelersRow.settled(copy(table = (1..count).fold(table) { table, place -> table.moveTop(ring(place), 1, hand(seat)) }))

    /** With three necklaces reserved by each, and none on show anywhere that either could buy. */
    private fun JewelersRowState.reservingNecklaces(): JewelersRowState {
        val shops = listOf(Shop.STALL, Shop.PARLOR).flatMap { shop -> (1..4).map { shown(shop, it) } + JewelersRow.deck(shop) }
        val deck = JewelersRow.deck(Shop.SALON)
        val bare = shops.fold(table) { table, pile -> table.moveTop(pile, table[pile].size, deck) }

        return copy(table = pair.fold(bare) { table, seat -> (1..3).fold(table) { left, _ -> left.move(deck, listOf(left[deck].indexOfFirst { it is ScannedCard && it.jewel.points >= 4 }), hand(seat)) } })
    }

    private fun ring(place: Int) = shown(Shop.STALL, place)

    @Test
    fun eachShopSellsAsManyOfEachStoneAndEachIsPricedAlike() {
        for ((shop, each) in listOf(Shop.STALL to 8, Shop.PARLOR to 6, Shop.SALON to 4)) {
            assertEquals(List(5) { each }, Gem.stones.map { gem -> shop.jewels.count { it.gem == gem } })
            assertEquals(1, Gem.stones.map { gem -> shop.jewels.filter { it.gem == gem }.map { it.points to it.price.values.sorted() } }.distinct().size)
            assertEquals("${shop.title} needs one stone more than another", 1, Gem.stones.map { gem -> shop.jewels.sumOf { it.price[gem] ?: 0 } }.distinct().size)
        }
        assertEquals(90, Shop.entries.flatMap { it.jewels }.map { it.piece }.distinct().size)
    }

    @Test
    fun gemsAndPatronsGoByHowManyPlay() {
        val tables = (2..4).map { JewelersRow.start(it, Rules.DEFAULT, 1) }

        assertEquals(listOf(4, 5, 7), tables.map { it.held(bank(Gem.JADE)) })
        assertEquals(listOf(5, 5, 5), tables.map { it.held(bank(Gem.SEAL)) })
        assertEquals(listOf(3, 4, 5), tables.map { game -> (0 until Patron.entries.size).count { place -> patron(place) in game.table.ids } })
    }

    @Test
    fun threeDifferentGemsAreTakenOneAtATimeAndTheTurnEndsWithDone() {
        val two = game().takes(Gem.GARNET, Gem.JADE)
        assertEquals(listOf(Gem.AMBER, Gem.LAPIS, Gem.PEARL), two.takeable())
        assertFalse(done in two.moves())

        val three = two.takes(Gem.PEARL)
        assertEquals(emptyList<Gem>(), three.takeable())
        assertEquals("takes 1 garnet, 1 jade and 1 pearl", three.said?.text)
        assertEquals(ann, three.turn)

        assertEquals(bea, three.makes(done).turn)
    }

    @Test
    fun twoAlikeAreTakenOnlyWhileThereWereFour() {
        val twice = game().takes(Gem.JADE, Gem.JADE)
        assertEquals(emptyList<Gem>(), twice.takeable())
        assertTrue(done in twice.moves())

        assertFalse(Gem.JADE in game().with(bea, Gem.JADE to 1).takes(Gem.JADE).takeable())
    }

    @Test
    fun aGemJustTakenGoesBackForAnother() {
        val back = game().takes(Gem.JADE).givesBack(Gem.JADE)

        assertEquals(emptyMap<Gem, Int>(), back.held(ann))
        assertNull(back.said)
        assertTrue("may buy or reserve again", back.worded("Reserve").isNotEmpty())
    }

    @Test
    fun fewerAreTakenWhereThereAreNoMoreToTake() {
        val short = game().with(bea, Gem.GARNET to 4, Gem.AMBER to 4, Gem.JADE to 4).takes(Gem.LAPIS)
        assertFalse(done in short.moves())
        assertTrue(done in short.takes(Gem.PEARL).moves())
    }

    @Test
    fun aSingleGemIsEnoughWhereOnlyOneKindIsLeft() {
        val last = game().with(bea, Gem.GARNET to 4, Gem.AMBER to 4, Gem.JADE to 4, Gem.PEARL to 4).takes(Gem.LAPIS)

        assertTrue(done in last.moves())
        assertEquals(listOf(Gem.LAPIS), last.takeable())
        assertEquals("Take another gem, or tap Done", JewelersRow.view(last, ann).ask)
    }

    @Test
    fun whoeverHasMoreThanTenGivesAnyBackBeforeTheirTurnEnds() {
        val full = game().with(ann, Gem.GARNET to 3, Gem.AMBER to 3, Gem.LAPIS to 3).takes(Gem.JADE, Gem.PEARL).makes(done)
        assertEquals(ann, full.turn)
        assertFalse(done in full.moves())
        assertEquals(listOf(Gem.GARNET, Gem.AMBER, Gem.JADE, Gem.LAPIS, Gem.PEARL), full.returnable())
        assertEquals("Give back 1: you can keep 10", JewelersRow.view(full, ann).ask)

        val even = full.givesBack(Gem.GARNET)
        assertEquals("takes 1 jade and 1 pearl and gives back 1 garnet", even.said?.text)
        assertEquals(10, even.gemsOf(ann))
        assertEquals(bea, even.makes(done).turn)

        // Which they may think better of
        val again = even.takes(Gem.GARNET)
        assertEquals(full.held(ann), again.held(ann))
        assertEquals(full.returnable(), again.returnable())
    }

    @Test
    fun whoeverHasTenAlreadyMayGiveBackTheVeryGemTheyTook() {
        val same = game().with(ann, Gem.GARNET to 4, Gem.AMBER to 4, Gem.LAPIS to 2).takes(Gem.JADE).makes(done).givesBack(Gem.JADE)

        assertEquals(mapOf(Gem.GARNET to 4, Gem.AMBER to 4, Gem.LAPIS to 2), same.held(ann))
        assertEquals(bea, same.makes(done).turn)
    }

    @Test
    fun aCardIsPaidForWithGemsLessWhatWasBoughtBeforeAndItsPlaceIsFilled() {
        // A garnet ring, for an amber, a jade and a pearl
        val before = game().owning(ann, Gem.PEARL to 1).with(ann, Gem.AMBER to 2, Gem.JADE to 1)
        val after = before.makes(buy(ring(1)))

        assertEquals(mapOf(Gem.AMBER to 1), after.held(ann))
        assertEquals(1, after.held(bought(ann, Gem.GARNET)))
        assertEquals(1, after.held(ring(1)))
        assertEquals("buys the garnet ring for 1 amber and 1 jade", after.said?.text)
        assertEquals(bea, after.turn)
    }

    @Test
    fun aCardThatCanBeBothBoughtAndReservedHasAButtonForEach() {
        val game = game().with(ann, Gem.AMBER to 1, Gem.JADE to 1, Gem.PEARL to 1)

        assertEquals(listOf("Buy", "Reserve"), game.moves().filterIsInstance<Move.PointAt>().filter { it.pile == ring(1) }.mapNotNull { it.word }.sorted())
    }

    @Test
    fun aSealPaysForAnyStoneThatIsMissing() {
        val short = game().with(ann, Gem.AMBER to 1, Gem.JADE to 1)
        assertFalse(ring(1) in short.buyable())

        val sealed = short.with(ann, Gem.SEAL to 2)
        val after = sealed.makes(buy(ring(1)))
        assertEquals(mapOf(Gem.SEAL to 1), after.held(ann))
        assertEquals("buys the garnet ring for 1 amber, 1 jade and 1 seal", after.said?.text)
    }

    @Test
    fun aReservedCardComesWithASealWhileThereAreAnyAndOnlyItsPlayerSeesIt() {
        val after = game().makes(reserve(ring(1)))

        assertEquals(mapOf(Gem.SEAL to 1), after.held(ann))
        assertEquals(listOf(null), JewelersRow.view(after, bea).piles.first { it.id == hand(ann) }.pieces)
        assertEquals("garnet ring", (JewelersRow.view(after, ann).piles.first { it.id == hand(ann) }.pieces.single() as ScannedCard).jewel.name)
        assertEquals(bea, after.turn)

        val none = game().with(bea, Gem.SEAL to 5).makes(reserve(ring(1)))
        assertEquals(1, none.held(hand(ann)))
        assertEquals(emptyMap<Gem, Int>(), none.held(ann))
    }

    @Test
    fun theTopOfADeckIsReservedUnseenAndNobodyIsToldWhatItWas() {
        val after = game().makes(reserve(JewelersRow.deck(Shop.SALON), position = 15))

        assertEquals("reserves a card from the Salon deck", after.said?.text)
        assertEquals(Shop.SALON, (after.table[hand(ann)].single() as ScannedCard).jewel.shop)
    }

    @Test
    fun aSealTooManyIsGivenBackOrAnotherGemIs() {
        val full = game().with(ann, Gem.GARNET to 4, Gem.AMBER to 4, Gem.JADE to 2).makes(reserve(ring(1)))
        assertEquals(ann, full.turn)
        assertEquals(listOf(Gem.GARNET, Gem.AMBER, Gem.JADE, Gem.SEAL), full.returnable())

        for (gem in full.returnable()) {
            val even = full.givesBack(gem)

            assertEquals(listOf(gem), even.takeable())
            assertEquals(full.held(ann), even.takes(gem).held(ann))
            assertEquals(bea, even.makes(done).turn)
        }
    }

    @Test
    fun nobodyReservesAFourthCardButTheyBuyThoseTheyHave() {
        val three = game().reserving(ann, 3)
        assertTrue(three.moves().none { it is Move.PointAt })

        // For the second of them
        val rich = three.with(ann, Gem.JADE to 2, Gem.PEARL to 1, Gem.AMBER to 2, Gem.LAPIS to 1)
        assertTrue(hand(ann) in rich.buyable())
        assertEquals(2, rich.makes(buy(hand(ann), 1)).held(hand(ann)))
    }

    @Test
    fun aPatronComesByThemselvesToWhoeverHasWhatTheyLike() {
        val near = game().owning(ann, Gem.GARNET to 3, Gem.JADE to 4, Gem.PEARL to 1).with(ann, Gem.AMBER to 1)
        val after = near.makes(buy(ring(1)))

        assertEquals(listOf(Patron.CAPTAIN.token), after.table[visitors(ann)])
        assertEquals("is visited by the Captain, for 3 points", after.said?.text)
        assertEquals(near.points(ann) + 3, after.points(ann))
        assertEquals(bea, after.turn)
    }

    @Test
    fun whoeverPleasesTwoPatronsPicksOneAndTheOtherComesAtTheirNextTurn() {
        val near = game(listOf(Patron.CAPTAIN, Patron.DIVER, Patron.CHEF)).owning(ann, Gem.GARNET to 3, Gem.JADE to 4, Gem.LAPIS to 4, Gem.PEARL to 1).with(ann, Gem.AMBER to 1)
        val asked = near.makes(buy(ring(1)))
        assertEquals(ann, asked.turn)
        assertEquals("Pick a patron", JewelersRow.view(asked, ann).ask)
        assertEquals(listOf(patron(0), patron(1)), asked.moves().map { (it as Move.Play).from })

        val picked = asked.makes(Move.Play(patron(1), listOf(0), visitors(ann)))
        assertEquals(listOf(Patron.DIVER.token), picked.table[visitors(ann)])
        assertEquals(bea, picked.turn)

        val next = picked.takes(Gem.JADE, Gem.JADE).makes(done).takes(Gem.PEARL, Gem.PEARL).makes(done)
        assertEquals(listOf(Patron.DIVER.token, Patron.CAPTAIN.token), next.table[visitors(ann)])
    }

    @Test
    fun aPatronLeftWaitingComesAfterGemsAreGivenBack() {
        val waited = game(listOf(Patron.CAPTAIN, Patron.CHEF, Patron.BOTANIST)).owning(ann, Gem.GARNET to 4, Gem.JADE to 4).with(ann, Gem.AMBER to 4, Gem.LAPIS to 4, Gem.PEARL to 2)
        val even = waited.makes(reserve(ring(1))).givesBack(Gem.AMBER)
        assertTrue(done in even.moves())

        val after = even.makes(done)
        assertEquals(listOf(Patron.CAPTAIN.token), after.table[visitors(ann)])
        assertEquals(bea, after.turn)
    }

    @Test
    fun theGameEndsOnceNobodyCanDoAnythingEverAgain() {
        // All the stones but those that are spent on nothing, and every place to reserve
        val near = game().with(ann, Gem.GARNET to 4, Gem.AMBER to 4, Gem.JADE to 1).with(bea, Gem.JADE to 3, Gem.LAPIS to 4, Gem.PEARL to 3).reservingNecklaces()
        assertNull(JewelersRow.outcome(near))
        assertTrue(near.worded("Buy").isEmpty())

        val stuck = near.takes(Gem.PEARL).makes(done)
        assertEquals(listOf(pass), JewelersRow.legalMoves(stuck.copy(isOver = false), stuck.turn))
        assertTrue(JewelersRow.outcome(stuck) != null)
    }

    @Test
    fun theRoundIsPlayedOutOnceSomeoneHasEnoughAndFewerCardsBreakATie() {
        // Three patrons are 9 points, and one ring of the last kind is another
        val ready = game(rules = Rules.DEFAULT.with(targetOption, 10)).run { copy(table = (0..2).fold(table) { table, place -> table.moveTop(patron(place), 1, visitors(ann)) }) }
        val point = Shop.STALL.jewels.first { it.points == 1 }
        val deck = JewelersRow.deck(Shop.STALL)
        val ahead = ready.copy(table = ready.table.move(deck, listOf(ready.table[deck].indexOf(point.piece)), bought(ann, point.gem)))
        assertEquals(10, ahead.points(ann))

        val last = ahead.takes(Gem.JADE, Gem.JADE).makes(done)
        assertNull("Bea has yet to have as many turns", JewelersRow.outcome(last))

        val over = last.takes(Gem.LAPIS, Gem.LAPIS).makes(done)
        assertEquals(listOf(setOf(ann), setOf(bea)), JewelersRow.outcome(over)?.places)

        // A ring worth nothing
        val tie = game().run { copy(table = table.moveTop(ring(1), 1, bought(ann, Gem.GARNET)), isOver = true) }
        assertEquals(tie.points(ann), tie.points(bea))
        assertEquals(listOf(setOf(bea), setOf(ann)), JewelersRow.outcome(tie)?.places)
        assertEquals(mapOf(0 to "fewer cards bought"), JewelersRow.outcome(tie)?.tiebreaks)
    }

    @Test
    fun aTurnThatGivesGemsBackCountsAsOneOfTakingThem() {
        // Bea has enough to end it with this round
        val rich = game(rules = Rules.DEFAULT.with(targetOption, 10)).run { copy(table = (0..2).fold(table) { table, place -> table.moveTop(patron(place), 1, visitors(bea)) }) }
        val point = Shop.STALL.jewels.first { it.points == 1 }
        val deck = JewelersRow.deck(Shop.STALL)
        val last = rich.copy(table = rich.table.move(deck, listOf(rich.table[deck].indexOf(point.piece)), bought(bea, point.gem))).with(ann, Gem.GARNET to 4, Gem.AMBER to 4, Gem.LAPIS to 2)
        val results = JewelersRow.results(
            last, 2,
            ann to JewelersRow.take(ann, Gem.JADE, 4), ann to done, ann to JewelersRow.give(ann, Gem.GARNET, 4), ann to done,
            bea to JewelersRow.take(bea, Gem.JADE, 3), bea to JewelersRow.take(bea, Gem.PEARL, 4), bea to JewelersRow.take(bea, Gem.LAPIS, 2), bea to done,
        )

        assertEquals(listOf(1, 1), results.line("Turns taking gems"))
    }

    @Test
    fun whoeverCanDoNothingPasses() {
        val stuck = game().with(bea, *Gem.stones.map { it to 4 }.toTypedArray()).reserving(ann, 3)
        assertEquals(listOf(pass), stuck.moves())
        assertEquals(bea, stuck.makes(pass).turn)
    }
}
