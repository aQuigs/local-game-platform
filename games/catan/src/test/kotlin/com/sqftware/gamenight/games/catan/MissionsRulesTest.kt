package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Explorers & Pirates has to do for the Council of Catan: fish, and spices. */
class MissionsRulesTest {
    private fun voyage(scenario: Scenario, players: Int = 3, seed: Long = 1) = tale(scenario, players, seed, ExplorersPirates.rules.with(ExplorersPirates.scenario, scenario.number))

    private val open = voyage(Scenario.MISSIONS)
    private val council = open.island.council!!
    private val dock = open.island.docks.first()

    /** Out at sea with one end at a dock. */
    private val berth = open.island.sidesAt(dock).first { it !in council.sides }

    /** Where a hex lies hidden, and a ship by it. */
    private val hex = open.island.fog.first { hex -> hex.beside.any { it in open.island.sea } }
    private val by = hex.sides.first { side -> side.hexes.any(open.island.sea::contains) }

    /** With all of what is hidden turned up as open sea, but for that hex. */
    private fun CatanState.known(terrain: Terrain) = copy(island = island.copy(terrain = island.terrain.mapValues { (at, it) -> if (at == hex) terrain else if (it == Terrain.FOG) Terrain.SEA else it }, hidden = emptyMap()))

    private fun shoal(hasHaul: Boolean = true) = open.known(Terrain.SHOAL).charted { copy(shoals = mapOf(hex to Shoal(4, hasHaul))) }

    private fun village(boon: Boon = Boon.VOYAGE, friend: Seat? = null) = open.known(Terrain.JUNGLE).charted { copy(villages = mapOf(hex to SpiceVillage(boon, setOfNotNull(friend)))) }

    private fun CatanState.ship(at: Side, vararg hold: Cargo, seat: Seat = me) = launched(at, hold.toList(), seat)

    private fun CatanState.ship(id: Int = 1) = exploring.ships.getValue(id)

    private fun CatanState.move(to: PileId, id: Int = 1) = exploring.along(ship(id).at).indexOf(id).let { Move.Play(Piles.ship(ship(id).at), listOf(it), to) }

    private fun CatanState.sets() = plays(Say.sail)

    private fun CatanState.steps(mission: Mission) = exploring.missions.getValue(mission).steps

    /** How many sides of a hex the ship numbered 1 may go. */
    private fun CatanState.reaches(): Int {
        val seaways = island.seaways.associateBy(Piles::ship)
        val far = within(island.seaways.size, setOf(ship().at)) { side -> side.ends.flatMap(island::sidesAt).filter { it in island.seaways } }

        return moves().filterIsInstance<Move.Play>().filter { it.from == Piles.ship(ship().at) }.mapNotNull { seaways[it.to] }.maxOfOrNull(far::getValue) ?: 0
    }

    /** The die for fish, once it lies still. */
    private fun CatanState.casts(die: Int) = Catan.onward(plays(Move.Roll(Piles.dice)).copy(dice = listOf(die)))!!

    @Test
    fun whatIsHiddenIsAsTheBookCountsIt() {
        val all = listOf(
            Triple(Scenario.FISH, 4, "aaafghiimmp" to "aafgghiiimp"), Triple(Scenario.SPICES, 4, "fghiiijjjmmps" to "fgghiiijjjmps"), Triple(Scenario.MISSIONS, 4, "aaafghiiijjjmmps" to "aaafgghiiijjjmps"),
            Triple(Scenario.FISH, 6, "aaaaffgghiiimmmp" to "aaaafgghhiiimmpp"), Triple(Scenario.SPICES, 6, "ffgghiiijjjmmmps" to "fgghhiiijjjmmpps"), Triple(Scenario.MISSIONS, 6, "aaaaffgghiiijjjmmmps" to "aaaafgghhiiijjjmmpps"),
        )

        for ((scenario, players, hides) in all) for (seed in 1L..5L) {
            val island = voyage(scenario, players, seed).island
            val (north, south) = island.hidden.entries.partition { it.key.down < 0 }.toList().map { area -> area.map { it.value } }
            fun List<Pair<Terrain, Int?>>.of(terrain: Terrain) = filter { it.first == terrain }.map { it.second!! }.sorted()

            assertEquals("$scenario with $players", hides, listOf(north, south).map { area -> area.map { it.first.letter }.sorted().joinToString("") }.let { it[0] to it[1] })
            assertTrue("each shoal has a number of its own", (north.of(Terrain.SHOAL) - setOf(1, 2, 3)).isEmpty() && south.of(Terrain.SHOAL) == listOf(4, 5, 6))
            if (scenario != Scenario.FISH) assertEquals("a village of each kind", listOf(Boon.FIVE, Boon.FOUR).map { listOf(Boon.VOYAGE, Boon.GOLD, it).map { boon -> boon.ordinal } }, listOf(north, south).map { it.of(Terrain.JUNGLE) })
            assertEquals("the council is off the coast, with a dock at each end", listOf(true, 2), listOf(island.council!!.beside.any(island.start::contains), island.docks.size))
        }
    }

    @Test
    fun nothingIsBuiltOutAlongTheCouncilsIslandAndNoPirateGoesThere() {
        val coast = council.corners.filter { corner -> corner.hexes.any(open.island.start::contains) }
        val sides = council.sides.filter { it.hexes.any(open.island.start::contains) }

        assertEquals("of its corners, only those of the starting island are built on", coast.toSet(), council.corners.filter(open.island.corners::contains).toSet())
        assertEquals("and of its sides", sides.toSet(), council.sides.filter { it in open.island.sides(Build.ROAD) }.toSet())

        val harbored = open.copy(buildings = open.buildings + coast.associateWith { Building(me, isCity = true) })
        assertEquals(sides.toSet(), council.sides.filter(harbored.berths()::contains).toSet())
        assertTrue(open.rolls(3, 4).last().moves().none { (it as Move.Play).to == Piles.number(council) })
    }

    @Test
    fun aShoalOrAVillageIsWorthTwoGoldToWhoeverFindsIt() {
        for ((terrain, which) in listOf(Terrain.SHOAL to 4, Terrain.JUNGLE to 1)) {
            val near = open.island.seaways.first { side -> side.around.none(open.island.fog::contains) && side.ends.flatMap(open.island::sidesAt).any { it.around.any(open.island.fog::contains) } }
            val state = open.copy(island = open.island.copy(hidden = open.island.fog.associateWith { terrain to which })).ship(near).sets()
            val on = near.ends.flatMap(open.island::sidesAt).first { side -> side.around.any(open.island.fog::contains) }
            val found = state.plays(state.move(Piles.ship(on)))

            assertEquals("$terrain", 4, found.gold[0])
            assertEquals(listOf(4).filter { terrain == Terrain.SHOAL }, found.exploring.shoals.values.map { it.number })
            assertEquals(listOf(Boon.GOLD).filter { terrain == Terrain.JUNGLE }, found.exploring.villages.values.map { it.boon })
        }
    }

    @Test
    fun aDieBringsFishToTheShoalOfItsNumberOnceATurn() {
        val state = shoal(hasHaul = false).ship(by).sets()

        assertTrue(state.casts(4).exploring.shoals.getValue(hex).hasHaul)
        assertFalse("for no other", state.casts(3).exploring.shoals.getValue(hex).hasHaul)
        assertFalse("once", Move.Roll(Piles.dice) in state.casts(3).moves())
        assertFalse("not while it has some", Move.Roll(Piles.dice) in shoal().ship(by).sets().moves())
        assertFalse("nor with none left", Move.Roll(Piles.dice) in state.charted { copy(hauls = 0) }.moves())
        assertFalse("nor by pirates", Move.Roll(Piles.dice) in state.charted { copy(raider = Raider(other, hex)) }.moves())
    }

    @Test
    fun aShipThatHasMovedIsDoneOnceTheDieIsRolled() {
        val state = shoal(hasHaul = false).ship(berth).ship(by).sets()
        val next = berth.other(dock).let { end -> state.island.sidesAt(end).first { it != berth } }
        val cast = state.plays(state.move(Piles.ship(next))).casts(4)

        assertEquals(0, cast.reaches())
        assertTrue("but not one that has yet to", cast.moves().any { it is Move.Play && it.from == Piles.ship(by) })
    }

    @Test
    fun anEmptyShipCatchesFishForTheCouncil() {
        val caught = shoal().ship(by).sets().run { plays(move(Piles.number(hex))) }
        assertEquals(listOf(Cargo.HAUL) to false, caught.ship().hold to caught.exploring.shoals.getValue(hex).hasHaul)
        assertFalse("nothing else fits", shoal().ship(by, Cargo.CREW).sets().run { move(Piles.number(hex)) in moves() })

        val state = open.ship(berth, Cargo.HAUL).sets()
        val delivered = state.plays(state.move(Piles.number(council)))
        assertEquals(emptyList<Cargo>() to listOf(1, 0, 0), delivered.ship().hold to delivered.steps(Mission.FISH))
        assertEquals("a point, and one for being ahead", state.points(me) + 2, delivered.points(me))
        assertTrue("and it goes on", delivered.reaches() > 0)
        assertFalse("not off its docks", open.ship(council.sides.first { side -> side.ends.none(open.island.docks::contains) }, Cargo.HAUL).sets().run { move(Piles.number(council)) in moves() })
    }

    @Test
    fun aPirateShipScaresTheFishAway() {
        val rolled = shoal().rolls(3, 4).last()
        val placed = rolled.plays(rolled.moves().first { (it as Move.Play).to == Piles.number(hex) })

        assertEquals(Raider(me, hex), placed.exploring.raider)
        assertFalse(placed.exploring.shoals.getValue(hex).hasHaul)
    }

    @Test
    fun aVillageTradesASackForACrewOnceASeat() {
        val state = village().ship(by, Cargo.CREW, Cargo.CREW).sets()
        val friends = state.plays(state.move(Piles.number(hex)))

        assertEquals(listOf(Cargo.CREW, Cargo.SACK) to setOf(me), friends.ship().hold to friends.exploring.villages.getValue(hex).friends)
        assertFalse("once", friends.move(Piles.number(hex)) in friends.moves())
        assertEquals("the crew stays for good", 2, friends.exploring.used(friends, me, Build.CREW))
        assertTrue("another may still", village(Boon.VOYAGE, me).copy(turn = other).ship(by, Cargo.CREW, seat = other).sets().run { move(Piles.number(hex)) in moves() })

        val laden = open.ship(berth, Cargo.SACK, Cargo.SACK).sets()
        val delivered = laden.plays(laden.move(Piles.number(council)))
        assertEquals("both at once, but nothing that the council has no use for", listOf(2, 0, 0), delivered.steps(Mission.SPICES))
        assertEquals(listOf(Cargo.CREW), open.ship(berth, Cargo.CREW, Cargo.SACK).sets().run { plays(move(Piles.number(council))) }.ship().hold)
    }

    @Test
    fun onlyFriendsBuildByAVillage() {
        val corner = by.ends.first()
        val road = hex.sides.first { corner in it.ends }
        fun CatanState.mayRoad(seat: Seat) = road in with(corner to seat).openSides(seat, Build.ROAD)
        val state = village(Boon.GOLD, me)

        assertTrue(state.mayRoad(me) && !state.mayRoad(other))
        assertTrue("nor lands a settler", state.ship(by, Cargo.SETTLER).sets().run { move(Piles.corner(corner)) in moves() })
        assertFalse(village(Boon.GOLD, other).ship(by, Cargo.SETTLER).sets().run { move(Piles.corner(corner)) in moves() })
    }

    @Test
    fun aSwiftVoyageIsAPointMoreAtOnce() {
        val state = village().holding(me, emptyList()).ship(by, Cargo.CREW).sets()

        assertEquals(listOf(4, 5), listOf(state, state.plays(state.move(Piles.number(hex)))).map { it.reaches() })
    }

    @Test
    fun fastGoldBuysACardATurn() {
        val state = village(Boon.GOLD, me).holds(me, "ore wool")
        fun CatanState.offers(vararg positions: Int) = plays(Move.Play(Piles.hand(me), positions.toList(), Piles.setOut(me), most = hand(me).cards.size).copy(most = null)).run { positions.fold(this) { asked, _ -> asked.plays(Piles.stack(GOLD).touched) } }
        val sold = state.offers(0).plays(Say.bank)

        assertEquals(listOf(1, 1), listOf(sold.hand(me).cards.size, sold.gold[0]))
        assertFalse("once", Say.bank in sold.offers(0).moves())
        assertFalse("not two", Say.bank in state.offers(0, 1).moves())
        assertFalse("nor for whoever is no friend", Say.bank in village(Boon.GOLD, other).holds(me, "ore wool").offers(0).moves())
        assertEquals("and again the next turn", 0, sold.turnOver().sales)
    }

    @Test
    fun aPirateBonusDrivesThePirateShipOffByAnotherNumberToo() {
        val sea = by.hexes.single { it != hex }
        fun CatanState.after(die: Int) = charted { copy(raider = Raider(other, sea)) }.ship(by).sets().run { Catan.onward(plays(Piles.number(sea).touched).copy(dice = listOf(die)))!!.exploring.raider }

        assertNull(village(Boon.FIVE, me).after(5))
        assertNull("besides a 6", village(Boon.FIVE, me).after(6))
        assertEquals(sea, village(Boon.FIVE, me).after(4)?.at)
        assertEquals("only its friends", sea, village(Boon.FIVE, other).after(5)?.at)
        assertNull(village(Boon.FOUR, me).after(4))
    }

    @Test
    fun whatTheCouncilWantsIsNeverGivenUpForSomethingNew() {
        val quay = open.island.start.filter { it.down == 0 }.maxBy { it.right }.corners[1]
        val coast = open.island.sidesAt(quay).first { it in open.island.seaways && it.around.none(open.island.fog::contains) }
        fun CatanState.builds(build: Build) = spots.filter { it.build == build }.map { it.to }
        val state = open.copy(buildings = open.buildings + (quay to Building(me, isCity = true))).charted { copy(basins = mapOf(quay to listOf(Cargo.HAUL))) }.holds(me, "brick lumber wool grain wool ore")

        assertEquals(emptyList<PileId>(), state.ship(coast, Cargo.CREW, Cargo.SACK).run { builds(Build.SETTLER) + builds(Build.CREW) })
        assertEquals("but it goes with a crew", listOf(Piles.ship(coast)), state.ship(coast, Cargo.SACK).builds(Build.CREW))
    }

    @Test
    fun aShipThatIsDoneStillLoadsWhereItLies() {
        val state = shoal().ship(by).ship(berth).sets()
        val away = state.plays(state.move(Piles.ship(berth.other(dock).let { end -> state.island.sidesAt(end).first { it != berth } }), id = 2))

        assertTrue(away.move(Piles.number(hex)) in away.moves())
        assertTrue(endTurn in away.moves())
    }
}
