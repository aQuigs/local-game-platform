package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.legalMoves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TribeRulesTest {
    /** The Forgotten Tribe for 3 players with nothing built, and the first to move, with the cards for a ship, after the roll. */
    private val open = start(Scenario.TRIBE).copy(phase = Phase.Playing, hasRolled = true, pirate = null).holds(me, "lumber wool")

    private val CatanState.tribe get() = own as Tribe

    private val CatanState.giftHarbors get() = island.harbors.keys.filter { side -> side.hexes.any(island.barren::contains) }

    private val CatanState.gifts get() = tribe.chits + tribe.cards.keys + giftHarbors

    /** With a ship of the mover's just before the gift on [side], which may be where another gift was. */
    private fun CatanState.near(side: Side) = sailing(listOf(side.ends.flatMap(island::sidesAt).filter { it != side }.minBy { it in gifts }))

    private fun CatanState.comesTo(side: Side) = near(side).run { plays(build(Build.SHIP, Piles.ship(side))) }

    private fun CatanState.puts(side: Side) = plays(build(Build.HARBOR, Piles.harbor(side))).run { plays(build(Build.HARBOR, Piles.harbor(side))) }

    /** A corner of the main island's coast. */
    private val coast = open.startCorners.first { corner -> corner.hexes.count { it in open.island.open } == 1 }

    @Test
    fun theTribeHasPointsAndTheTopCardsOfTheDeck() {
        for ((players, gifts) in mapOf(3 to (8 to 4), 4 to (8 to 4), 5 to (10 to 6), 6 to (10 to 6))) {
            val state = start(Scenario.TRIBE, players)
            val (chits, cards) = gifts

            assertEquals(chits, state.tribe.chits.size)
            assertEquals(cards, state.tribe.cards.size)
            assertEquals(Box.of(players).developments.sorted(), (state.deck + state.tribe.cards.values).sorted())
            assertTrue(state.gifts.all { side -> side in state.island.seaways && side.hexes.any(state.island.barren::contains) })
            assertEquals(state.island.harbors.keys, state.giftHarbors.toSet())
        }
    }

    @Test
    fun aShipThatComesToAPointTakesIt() {
        val chit = open.tribe.chits.first()
        val after = open.with(coast to me).comesTo(chit)

        assertEquals(2, after.publicPoints(me))
        assertEquals(0, after.publicPoints(other))
        assertFalse(chit in after.tribe.chits)
        assertEquals("builds a ship and gets a point", after.notice?.text)
        assertEquals(Phase.Playing, after.phase)
    }

    @Test
    fun aDevelopmentCardIsTakenAsIfJustBought() {
        val (side, card) = open.tribe.cards.entries.first()
        val after = open.comesTo(side)

        assertEquals(listOf(card), after.heldBy(me))
        assertEquals(1, after.bought)
        assertEquals(open.deck, after.deck)
        assertTrue(Seafarers.legalMoves(after, me).none { it is Move.Play && it.from == Piles.held(me) })
        assertTrue(open.seenBy(me).piles.single { it.id == Piles.gift(side) }.pieces.single() == null)
    }

    @Test
    fun aHarborGoesByOneOfItsTakersBuildingsAndTradesAtOnce() {
        val side = open.giftHarbors.first { open.island.harbors[it] != null }
        val resource = open.island.harbors.getValue(side)!!
        val taken = open.with(coast to me).comesTo(side)

        assertEquals(Phase.Harboring(resource, then = Phase.Playing), taken.phase)
        assertEquals(taken.island.sidesAt(coast).filter { it in taken.island.seaways && it in taken.island.sides }.toSet(), taken.harborSides.toSet())
        assertFalse(side in taken.island.harbors)
        assertEquals(4, taken.ratio(me, resource))

        val put = taken.puts(taken.harborSides.first())
        assertEquals(2, put.ratio(me, resource))
        assertEquals(Phase.Playing, put.phase)
        assertEquals(me, put.turn)
        // Never right beside another
        assertTrue(put.harborSides.isEmpty())
    }

    @Test
    fun aHarborWithNoRoomWaitsForASettlementThatGivesItSome() {
        val side = open.giftHarbors.first()
        val taken = open.comesTo(side)

        assertEquals(Phase.Playing, taken.phase)
        assertEquals(listOf(open.island.harbors[side]), taken.tribe.kept[me.index])
        assertEquals("builds a ship and gets a harbor", taken.notice?.text)

        val road = taken.island.sidesAt(coast).first { it in taken.island.sides }
        val settling = taken.laying(Build.ROAD, listOf(road)).holds(me, "brick lumber wool grain")
        val settled = settling.plays(settling.build(Build.SETTLEMENT, Piles.corner(coast)))

        assertEquals(Phase.Harboring(open.island.harbors[side], then = Phase.Playing), settled.phase)
        assertTrue(settled.tribe.kept[me.index].isEmpty())
        assertEquals(Phase.Playing, settled.puts(settled.harborSides.first()).phase)
    }

    @Test
    fun roadBuildingGoesOnOnceItsHarborIsPlaced() {
        val side = open.giftHarbors.first()
        val taken = open.with(coast to me).copy(phase = Phase.RoadBuilding(2)).comesTo(side)

        assertEquals(Phase.RoadBuilding(1), (taken.phase as Phase.Harboring).then)
        assertEquals(Phase.RoadBuilding(1), taken.puts(taken.harborSides.first()).phase)
    }

    @Test
    fun aMovedShipTakesAGiftToo() {
        val chit = open.tribe.chits.first()
        val near = open.near(chit)
        val from = near.routes.keys.single()
        val home = from.other(chit.ends.first { it in from.ends })
        // Another behind it, for there to be one to move from the end of a route
        val behind = near.island.sidesAt(home).filter { it != from && it in near.island.seaways }
        val state = near.sailing(behind)

        assertEquals(1, state.plays(Move.Play(Piles.ship(behind.last()), listOf(0), Piles.ship(chit))).publicPoints(me))
    }

    @Test
    fun nobodySettlesOnTheSmallIslandsAndTheRobberNeverGoesThere() {
        val chit = open.tribe.chits.first()
        val landed = open.comesTo(chit).holds(me, "brick lumber wool grain")

        assertTrue(landed.settlementCorners(me).isEmpty())
        assertTrue(open.robber in open.island.barren)
        assertEquals(open.island.numbers.keys, open.robberTargets().toSet())
        assertNull(open.startCorners.find { corner -> corner.hexes.any(open.island.barren::contains) })
    }

    @Test
    fun aRandomMapLeavesTheSmallIslandsAndPutsNoGoodNumberAtTheNarrowEnd() {
        for ((players, end) in mapOf(3 to listOf(18, 27, 35), 6 to listOf(26, 36, 47))) for (seed in 1L..20L) {
            val book = start(Scenario.TRIBE, players).island
            val island = start(Scenario.TRIBE, players, seed, isVaried = true).island
            val hexes = island.terrain.keys.toList()

            assertTrue(end.none { island.numbers[hexes[it]] in setOf(5, 6, 8, 9) })
            assertEquals(book.terrain.filterKeys(book.barren::contains), island.terrain.filterKeys(island.barren::contains))
            assertEquals(book.numbers.values.sorted(), island.numbers.values.sorted())
        }
    }
}
