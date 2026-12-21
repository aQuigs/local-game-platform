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

class ExplorersRulesTest {
    private val Scenario.sought get() = ExplorersPirates.rules.with(ExplorersPirates.scenario, number)

    private fun voyage(scenario: Scenario = Scenario.PIRATE_LAIRS, players: Int = 3, seed: Long = 1) = tale(scenario, players, seed, scenario.sought)

    private val open = voyage()

    /** Where the island goes farthest out: a harbor settlement, and the ways to sea from there. */
    private val quay = open.island.start.filter { it.down == 0 }.maxBy { it.right }.corners[1]
    private val coast = quay.along { it in open.island.seaways }

    private fun Corner.along(on: (Side) -> Boolean) = open.island.sidesAt(this).filter(on)

    /** Down the channel between the island and what is hidden, from one end to the other, each side one more. */
    private val way: List<Side> = farthest(farthest(coast.first()).last())

    /** The way to the side that is farthest from this one, with nothing to find on it. */
    private fun farthest(from: Side): List<Side> {
        fun beside(side: Side) = side.ends.flatMap(open.island::sidesAt).filter { it in open.island.seaways && it.around.none(open.island.fog::contains) }
        val far = within(open.island.seaways.size, setOf(from), ::beside)

        return generateSequence(far.keys.last()) { side -> beside(side).firstOrNull { far[it] == far.getValue(side) - 1 } }.toList().reversed()
    }

    private fun CatanState.harbor(at: Corner, seat: Seat = me) = copy(buildings = buildings + (at to Building(seat, isCity = true)))

    private fun CatanState.ship(at: Side, vararg hold: Cargo, seat: Seat = me) = launched(at, hold.toList(), seat)

    private fun CatanState.ship(id: Int = 1) = exploring.ships.getValue(id)

    private fun CatanState.sets() = plays(Say.sail)

    private fun CatanState.move(id: Int, to: PileId) = exploring.along(ship(id).at).indexOf(id).let { Move.Play(Piles.ship(ship(id).at), listOf(it), to) }

    private fun CatanState.goes(to: Side, id: Int = 1) = plays(move(id, Piles.ship(to)))

    private fun CatanState.ways(id: Int = 1) = moves().filterIsInstance<Move.Play>().filter { it == move(id, it.to) && it.to.isShip }.map { it.to }.toSet()

    private val PileId.isShip get() = name.startsWith("ship")

    /** All of what is hidden the same. */
    private fun CatanState.hiding(terrain: Terrain, number: Int? = 5) = copy(island = island.copy(hidden = island.fog.associateWith { terrain to number }))

    /** Beside hidden land, a side away from where the ship numbered 1 lies. */
    private val CatanState.unknown get() = ship().at.ends.flatMap(island::sidesAt).first { side -> side in island.seaways && side.around.any(island.fog::contains) }

    /** A side from where something turns up. */
    private val brink = open.island.seaways.first { side -> side.around.none(open.island.fog::contains) && side.ends.flatMap(open.island::sidesAt).any { it in open.island.seaways && it.around.any(open.island.fog::contains) } }

    /** A lair found there, and the ship by it. */
    private fun CatanState.byLair(vararg hold: Cargo): Pair<CatanState, Hex> = hiding(Terrain.GOLD, null).ship(brink, *hold).sets().run { goes(unknown) }.let { it to it.exploring.lairs.keys.single() }

    private fun CatanState.camped(hex: Hex, crews: List<Seat>) = charted { copy(lairs = lairs + (hex to Lair(crews))) }

    @Test
    fun theMapsLieAsInTheBooks() {
        val first = voyage(Scenario.LAND_HO).island
        assertEquals("mfgphppmfgpfhmf", first.start.map { first.terrain.getValue(it).letter }.joinToString(""))

        for ((scenario, players, lands) in listOf(Triple(Scenario.LAND_HO, 4, "ffffgghhmmmpppp"), Triple(Scenario.PIRATE_LAIRS, 4, "ffffgghhmmmpppp"), Triple(Scenario.PIRATE_LAIRS, 6, "fffffggghhhmmmmmpppppp"))) for (seed in 1L..5L) {
            val island = voyage(scenario, players, seed).island
            val numbers = if (players > 4) listOf(2, 9, 11, 8, 4, 10, 10, 3, 8, 6, 5, 4, 5, 3, 10, 6, 8, 4, 11, 6, 12, 9) else listOf(11, 9, 3, 8, 4, 10, 6, 12, 8, 10, 4, 11, 6, 3, 5)

            assertEquals(lands, island.start.map { island.terrain.getValue(it).letter }.sorted().joinToString(""))
            assertEquals(numbers, island.start.map(island.numbers::getValue))
            assertEquals("the frame has a pasture", Terrain.PASTURE, island.terrain.getValue(island.start.minBy { it.right * 2 + it.down }))
            assertEquals(island.fog, island.hidden.keys)
            assertTrue(island.harbors.isEmpty())

            val (north, south) = island.hidden.entries.partition { it.key.down < 0 }.toList().map { area -> area.map { it.value } }
            val lairs = if (scenario == Scenario.LAND_HO) 0 else if (players > 4) 4 else 3
            val more = if (players > 4) listOf(listOf(2, 5, 9), listOf(3, 4, 10)) else listOf(emptyList(), emptyList())

            assertEquals(listOf(lairs, lairs), listOf(north, south).map { area -> area.count { it.first == Terrain.GOLD } })
            assertEquals("a sea lies open with more players", List(2) { if (players > 4) 1 else 2 }, listOf(north, south).map { area -> area.count { it.first == Terrain.SEA } })
            assertEquals(listOf(listOf(3, 4, 5, 6, 9, 10), listOf(4, 5, 8, 9, 10, 11)).zip(more) { some, others -> (some + others).sorted() }, listOf(north, south).map { area -> area.mapNotNull { it.second }.sorted() })
        }
    }

    @Test
    fun theFirstMapHasEveryoneSetOutAsInTheBook() {
        for (players in 2..4) {
            val start = Catan.start(players, Scenario.LAND_HO.sought, 1)

            for (seat in start.colors.indices) {
                assertEquals(listOf(1, 1), listOf(true, false).map { start.built(Seat(seat), it).size })
                assertEquals(1, start.routes.values.count { it.seat == Seat(seat) })
                assertEquals("nobody sails for a color that nobody plays", if (seat < players) listOf(listOf(Cargo.SETTLER)) else emptyList(), start.exploring.ships.values.filter { it.seat == Seat(seat) }.map { it.hold })
            }
            for (seat in start.seats) {
                val home = start.built(seat, isCity = false).keys.single()
                assertEquals(start.island.yields(home).sorted() + listOf(GOLD, GOLD), start.hand(seat))
                assertTrue(start.exploring.ships.values.single { it.seat == seat }.at in start.copy(turn = seat).berths())
            }
            assertEquals("play begins with whoever rolls highest", Phase.Playing, start.startedBy(other).phase)
        }
    }

    @Test
    fun everyoneSetsOutFromTheCoastInTurn() {
        for ((players, quays) in listOf(3 to 14, 6 to 18)) {
            var state = Catan.start(players, Scenario.PIRATE_LAIRS.sought, 1).startedBy(other)
            val order = state.inTurnFrom(other)
            assertEquals(quays, state.spots.size)

            val placed = mutableListOf<Pair<Seat, Build>>()
            while (state.phase is Embarking) {
                placed += state.turn to state.spots.first().build
                state = state.spots.first().run { if (Piles.isCorner(to)) state.places(build, to) else state.plays(state.build(build, to)) }
            }

            assertEquals(order.map { it to Build.HARBOR_SETTLEMENT } + order.reversed().map { it to Build.SETTLEMENT } + order.flatMap { listOf(it to Build.ROAD, it to Build.VESSEL) }, placed)
            assertEquals(other to Phase.Playing, state.turn to state.phase)
            for (seat in state.seats) assertEquals("cards for the settlement alone", state.island.yields(state.built(seat, isCity = false).keys.single()).sorted() + listOf(GOLD, GOLD), state.hand(seat))
            assertEquals(3, state.points(me))
        }
    }

    @Test
    fun twoPlayersPlaceTheColorsThatNobodyPlaysToo() {
        val left = (Catan.start(2, Scenario.PIRATE_LAIRS.sought, 1).startedBy(me).phase as Embarking).left

        assertNull(voyage(players = 2).duel)
        assertEquals(listOf(me to me, other to other, me to white, other to orange), left.take(4).map { it.by to it.of })
        assertEquals(listOf(other to other, me to me, other to orange, me to white), left.drop(4).take(4).map { it.by to it.of })
        assertTrue(left.drop(8).all { it.by == it.of })
    }

    @Test
    fun aHarborSettlementIsBuiltOnTheCoastForTwoPointsButGetsNoMoreThanASettlement() {
        val inland = open.island.corners.first(open.island::isInland)
        val state = open.with(quay to me, inland to me).holds(me, "grain grain ore ore")
        assertEquals(setOf(quay), state.cityCorners)

        val built = state.plays(state.build(Build.HARBOR_SETTLEMENT, Piles.corner(quay)))
        assertEquals(state.points(me) + 1, built.points(me))

        val hex = quay.hexes.single(open.island.start::contains)
        assertEquals(listOf(open.island.terrain.getValue(hex).resource), open.harbor(quay).holding(me, emptyList()).rolls(open.island.numbers.getValue(hex) - 1, 1).last().hand(me))
    }

    @Test
    fun whoeverARollBringsNothingGetsAGold() {
        val hex = quay.hexes.first(open.island.start::contains)
        val rolled = open.harbor(quay).rolls(open.island.numbers.getValue(hex) - 1, 1).last()

        assertEquals(listOf(2, 3, 3), rolled.gold)
        assertEquals("but not for a 7", listOf(2, 2, 2), open.harbor(quay).rolls(3, 4).last().gold)
    }

    @Test
    fun everyoneTradesThreeAlikeWithTheBank() {
        val state = open.holds(me, "wool wool wool")
        val out = state.plays(Move.Play(Piles.hand(me), listOf(0, 1, 2), Piles.setOut(me)))

        assertEquals(listOf(GOLD), out.plays(Move.Flip(Piles.stack(GOLD), Piles.stack(GOLD))).plays(Say.bank).hand(me))
    }

    @Test
    fun aShipIsBuiltByAHarborSettlementButNotWhereItWouldFindAnything() {
        val state = open.harbor(quay).holds(me, "lumber wool")
        assertEquals(coast.toSet(), state.berths().toSet())

        val built = state.plays(state.build(Build.VESSEL, Piles.ship(coast[0])))
        assertEquals(Vessel(me, coast[0]), built.ship())
        assertEquals(emptyList<Resource>(), built.hand(me))

        val near = brink.ends.first { corner -> corner.along { it in open.island.seaways && it.around.any(open.island.fog::contains) }.isNotEmpty() }
        assertTrue(open.harbor(near).berths().none { it.around.any(open.island.fog::contains) })
        assertEquals("two along a side at most", coast.drop(1), state.ship(coast[0], seat = other).ship(coast[0], seat = other).berths())
    }

    @Test
    fun withThreeShipsOneComesBackForAnother() {
        val state = open.harbor(quay).ship(way[3], Cargo.CREW).ship(way[4]).ship(way[5]).holds(me, "lumber wool")
        assertTrue(state.spots.none { it.build == Build.VESSEL })

        val next = state.plays(state.move(1, Piles.ship(coast[0])))
        assertEquals("with what was aboard", listOf(way[4], way[5], coast[0]) to emptyList<Cargo>(), next.exploring.ships.values.run { map { it.at } to flatMap { it.hold } })
        assertEquals(9, next.left(me, Build.CREW))
        assertTrue("or else nothing to pay it with", open.harbor(quay).ship(way[3]).ship(way[4]).ship(way[5]).moves().none { it is Move.Play && it.from.isShip })
        assertTrue("once the dice are rolled", Piles.ship(coast[0]) in state.reach && state.copy(hasRolled = false).reach.isEmpty())
    }

    @Test
    fun settlersAndCrewsBoardAtAHarborSettlement() {
        val state = open.harbor(quay).ship(coast[0]).ship(way[4]).holds(me, "brick lumber wool grain wool ore")
        fun CatanState.boards(cargo: Cargo) = spots.filter { it.build == cargo.build }.map { it.to }

        assertEquals(listOf(Piles.corner(quay), Piles.ship(coast[0])), state.boards(Cargo.SETTLER))

        val settled = state.plays(state.build(Build.SETTLER, Piles.corner(quay)))
        assertEquals(listOf(Cargo.SETTLER), settled.exploring.basin(quay))
        assertEquals("not by one that is full", listOf(Piles.ship(coast[0])), settled.boards(Cargo.CREW))

        val crewed = settled.plays(settled.build(Build.CREW, Piles.ship(coast[0])))
        assertEquals(listOf(Cargo.CREW), crewed.ship().hold)
        assertEquals(listOf(1, 8), listOf(Build.SETTLER, Build.CREW).map { crewed.left(me, it) })
        assertEquals("with nowhere left, in place of a crew", listOf(Piles.ship(coast[0])), crewed.boards(Cargo.SETTLER))
        assertEquals(listOf(Cargo.SETTLER), crewed.holds(me, "brick lumber wool grain").run { plays(build(Build.SETTLER, Piles.ship(coast[0]))) }.ship().hold)
    }

    @Test
    fun ofTwoShipsOnOneSideTheOneThatItFitsTakesOnWhatIsNew() {
        fun boarding(build: Build, vararg holds: List<Cargo>) = holds.fold(open.harbor(quay).charted { copy(basins = mapOf(quay to listOf(Cargo.SETTLER))) }) { state, hold -> state.launched(coast[0], hold) }
            .holds(me, "brick lumber wool grain ore").run { plays(build(build, Piles.ship(coast[0]))) }.exploring.ships.values.map { it.hold }
        val (one, two) = listOf(1, 2).map { count -> List(count) { Cargo.CREW } }

        assertEquals(listOf(one, listOf(Cargo.SETTLER)), boarding(Build.SETTLER, one, emptyList()))
        assertEquals("a crew by another", listOf(two, emptyList()), boarding(Build.CREW, one, emptyList()))
        assertEquals("in place of as little as may be", listOf(two, listOf(Cargo.SETTLER)), boarding(Build.SETTLER, two, one))
    }

    @Test
    fun aShipGoesFourSidesATurnAndTwoMoreForAWool() {
        val state = open.ship(way[0]).holds(me, "ore").sets()
        assertTrue(Piles.ship(way[4]) in state.ways() && Piles.ship(way[5]) !in state.ways())
        assertEquals("those are shown to all as if it had", true, Piles.ship(way[5]) in state.reach)

        val fed = open.ship(way[0]).holds(me, "wool").sets()
        assertTrue(Piles.ship(way[6]) in fed.ways() && Piles.ship(way[7]) !in fed.ways())
        assertEquals("without it if that will do", fed.hand(me), fed.goes(way[4]).hand(me))

        val gone = fed.goes(way[4]).goes(way[6])
        assertEquals(emptyList<Resource>(), gone.hand(me))
        assertEquals("once a turn", emptySet<PileId>(), gone.holds(me, "wool").ways())
        assertEquals(setOf(endTurn), gone.moves().toSet())
    }

    @Test
    fun oneShipIsDoneOnceAnotherMoves() {
        val state = open.ship(way[0]).ship(way[8]).holds(me, "ore").sets()
        val back = state.goes(way[1])

        assertTrue(back.ways(1).isNotEmpty() && back.ways(2).isNotEmpty())
        assertEquals(emptySet<PileId>(), back.goes(way[7], id = 2).ways(1))
    }

    @Test
    fun shipsPassOthersButNoMoreThanTwoLieTogether() {
        val state = open.ship(way[0]).ship(way[1], seat = other).ship(way[1], seat = other).sets()

        assertTrue(Piles.ship(way[2]) in state.ways() && Piles.ship(way[1]) !in state.ways())
    }

    @Test
    fun aShipStopsWhereItFindsSomethingForACardOrGold() {
        val state = open.hiding(Terrain.FIELDS).ship(brink).holds(me, "wool").sets()
        val found = state.goes(state.unknown)
        val hex = state.island.fog.single { it !in found.island.fog }

        assertEquals(cards("wool grain"), found.hand(me))
        assertEquals(5, found.island.numbers[hex])
        assertEquals("not even for a wool", setOf(endTurn), found.moves().toSet())
        assertTrue("nor on past there", state.island.seaways.filter { Piles.ship(it) in state.ways() }.none { side -> side.ends.all { end -> end.hexes.any(state.island.fog::contains) } })

        for (terrain in listOf(Terrain.SEA, Terrain.GOLD)) assertEquals("$terrain", 4, open.hiding(terrain, null).ship(brink).sets().run { goes(unknown) }.gold[0])
    }

    @Test
    fun aSettlerLandsWithoutARoadAndTheShipComesBack() {
        val found = open.hiding(Terrain.FIELDS).run { ship(brink, Cargo.SETTLER).sets().run { goes(unknown) } }
        val land = found.island.terrain.keys.single { it in found.island.land && it !in found.island.start }
        val open = found.copy(island = found.island.copy(terrain = found.island.terrain.mapValues { (_, it) -> if (it == Terrain.FOG) Terrain.SEA else it }))
        val corner = open.ship().at.ends.first { land in it.hexes }

        val settled = open.plays(open.move(1, Piles.corner(corner)))
        assertEquals(Building(me), settled.buildings[corner])
        assertEquals(emptyMap<Int, Vessel>() to 2, settled.exploring.ships to settled.left(me, Build.SETTLER))
        assertTrue("on from there by road", settled.openSides(me, Build.ROAD).isNotEmpty())

        assertFalse("not by another", open.move(1, Piles.corner(corner)) in open.with(open.island.sidesAt(corner).first().other(corner) to other).moves())
    }

    @Test
    fun aShipSharesWhatItHoldsWithItsHarborSettlementInAnyWay() {
        val state = open.harbor(quay).ship(coast[0], Cargo.CREW).charted { copy(basins = mapOf(quay to listOf(Cargo.CREW))) }.sets()
        val shared = generateSequence(state) { it.plays(it.move(1, Piles.corner(quay))) }.take(5).map { it.ship().hold.size to it.exploring.basin(quay).size }.toList()

        assertEquals(listOf(1 to 1, 2 to 0, 1 to 1, 0 to 2, 2 to 0), shared)
        assertTrue("and still moves", Piles.ship(coast[1]) in state.plays(state.move(1, Piles.corner(quay))).ways())
        assertFalse("not with another's", state.move(1, Piles.corner(quay)) in state.harbor(quay, other).moves())
        assertFalse("nor with a settlement, which has no basin", state.move(1, Piles.corner(quay)) in state.with(quay to me).moves())

        val swapped = state.charted { copy(basins = mapOf(quay to listOf(Cargo.SETTLER))) }.run { plays(move(1, Piles.corner(quay))) }
        assertEquals("what doesn't fit together changes places", listOf(Cargo.SETTLER) to listOf(Cargo.CREW), swapped.ship().hold to swapped.exploring.basin(quay))
    }

    @Test
    fun threeCrewsCaptureALairForWhoeverHasAnyThere() {
        val (found, lair) = open.byLair(Cargo.CREW, Cargo.CREW)
        assertTrue("nobody builds there yet", lair in found.exploring.shut(found, me))

        val landed = found.camped(lair, listOf(other)).run { plays(move(1, Piles.number(lair))) }.run { plays(move(1, Piles.number(lair))) }
        assertEquals("there is no room for more", listOf(other, me, me) to setOf(endTurn), landed.exploring.lairs.getValue(lair).crews to landed.moves().toSet())
        assertEquals("not until its ships are done", false, landed.exploring.lairs.getValue(lair).isCaptured)

        val stormed = landed.plays(endTurn)
        assertEquals(landed.gold.zip(listOf(2, 2, 0), Int::plus), stormed.gold)
        assertEquals(listOf(1, 1, 0), stormed.exploring.missions.getValue(Mission.LAIRS).steps)

        val vying = Catan.onward(stormed)!!
        assertEquals("both roll, in any order", listOf(1, 1, 0), vying.seats.map { vying.moves(it).size })
        assertEquals("and those of the turn are not seen to again", emptyList<Int>(), vying.dice)
    }

    private fun CatanState.vying(lair: Hex, vararg faces: Pair<Seat, Int>) = copy(phase = Judging(Vying(lair, emptySet(), faces.toMap())))

    @Test
    fun theHeroIsWhoeverHasTheMostByTheDieAndTheirCrews() {
        val (found, lair) = open.byLair()
        val state = found.camped(lair, listOf(other, me, me)).charted { copy(numbers = listOf(9, 4)) }
        fun CatanState.hero() = unfolding.last { it.phase == Ashore }

        val won = state.vying(lair, me to 2, other to 4).unfolding[1].exploring
        assertEquals("a 4 and one crew beat a 2 and two", listOf(me, me), won.lairs.getValue(lair).crews)
        assertEquals(listOf(0, 1, 0), won.missions.getValue(Mission.LAIRS).steps)

        val tied = state.vying(lair, me to 3, other to 4).hero()
        assertEquals("a tie goes to more crews", listOf(other, me), tied.exploring.lairs.getValue(lair).crews)
        assertEquals("the lair yields from now on", 9 to listOf(4), tied.island.numbers[lair] to tied.exploring.numbers)
        assertFalse(lair in tied.exploring.shut(tied, me))

        val again = found.camped(lair, listOf(other, me, Seat(2))).vying(lair, me to 5, other to 5, Seat(2) to 1).unfolding.last().phase as Vying
        assertEquals("those still tied roll again", setOf(me, other) to 2, again.rolling to again.times)

        val alone = state.camped(lair, listOf(me, me, me)).charted { copy(numbers = listOf(9)) }.copy(phase = Sailing()).plays(endTurn).unfolding.last()
        assertEquals("nobody rolls for one alone", 2, alone.exploring.missions.getValue(Mission.LAIRS).steps[0])
        assertEquals("and then the turn is over", other, alone.turn)
    }

    @Test
    fun aLairThatIsCapturedYieldsTwoGoldAndItsCrewsWaitForAShip() {
        val (found, lair) = open.byLair()
        val captured = found.charted { copy(lairs = mapOf(lair to Lair(listOf(me, other), isCaptured = true))) }.run { copy(island = island.copy(numbers = island.numbers + (lair to 9))) }
        val fetched = captured.run { plays(move(1, Piles.number(lair))) }

        assertEquals(listOf(Cargo.CREW) to listOf(other), fetched.ship().hold to fetched.exploring.lairs.getValue(lair).crews)
        assertFalse("not another's", fetched.move(1, Piles.number(lair)) in fetched.moves())

        val before = captured.harbor(lair.corners[0]).copy(phase = Phase.Playing)
        assertEquals("a harbor settlement no more than another", before.gold[0] + 2, before.rolls(4, 5).last().gold[0])
    }

    @Test
    fun aMissionIsWorthMoreTheFartherItGoesAndItsCardAPoint() {
        val gone = generateSequence(open) { it.advanced(Mission.LAIRS, me) }.take(9).toList()
        assertEquals(listOf(0, 1, 1, 2, 2, 2, 3, 3, 3).mapIndexed { at, points -> points + if (at > 0) 1 else 0 }, gone.map { it.exploring.points(it, me) })

        val level = gone[2].advanced(Mission.LAIRS, other).advanced(Mission.LAIRS, other)
        assertEquals("until another is farther", listOf(2, 1), listOf(me, other).map { level.exploring.points(level, it) })
        assertEquals(listOf(1, 3), level.advanced(Mission.LAIRS, other).run { listOf(me, other).map { exploring.points(this, it) } })
    }

    @Test
    fun aSevenBringsThePirateShipOfWhoeverRolledIt() {
        val hex = open.island.sea.first { hex -> hex.beside.none(open.island.start::contains) }
        val there = hex.sides.first(open.island.seaways::contains)
        val rolled = open.ship(there, seat = other).rolls(3, 4).last()
        val seas = rolled.moves().map { (it as Move.Play).to }

        assertEquals(rolled.island.sea.filter { sea -> sea.beside.none(rolled.island.start::contains) }.map(Piles::number), seas)
        assertEquals("there is none on the first map", Phase.Playing, voyage(Scenario.LAND_HO).rolls(3, 4).last().phase)

        val placed = rolled.holds(other, "ore").run { plays(moves().first { (it as Move.Play).to == Piles.number(hex) }) }
        assertEquals(Raider(me, hex), placed.exploring.raider)
        assertEquals("it robs whoever has a ship there", listOf(3, 0) to Phase.Playing, listOf(me, other).map { placed.hand(it).size } to placed.phase)

        val poor = rolled.run { plays(moves().first { (it as Move.Play).to == Piles.number(hex) }) }
        assertEquals("of a gold without a card", listOf(3, 1, 2), poor.gold)
        assertFalse("and has to move the next time", Piles.number(hex) in poor.rolls(3, 4).last().moves().map { (it as Move.Play).to })

        val both = rolled.ship(there, seat = Seat(2)).run { plays(moves().first { (it as Move.Play).to == Piles.number(hex) }) }
        assertEquals(setOf(Move.Point(other), Move.Point(Seat(2))), both.moves().toSet())
    }

    /** A part of that whose fourth side is along a hex that its first is not along. */
    private val strait = way.windowed(5).first { part -> part[3].hexes.any { it in open.island.sea && it !in part[0].hexes } }

    /** Another's pirate ship there. */
    private fun CatanState.beset() = charted { copy(raider = Raider(other, strait[3].hexes.first { it in open.island.sea && it !in strait[0].hexes })) }

    @Test
    fun othersPayOnceATurnToPassThePirateShip() {
        val state = open.ship(strait[0]).beset().sets()
        val far = state.goes(strait[3])

        assertEquals("to the bank", listOf(1, 2, 2), far.gold)
        assertEquals("and once for a ship", listOf(1, 2, 2), far.goes(strait[4]).gold)
        assertFalse("nobody passes without any", Piles.ship(strait[3]) in open.ship(strait[0]).beset().holding(me, emptyList()).sets().ways())
        assertEquals("its own seat for nothing", listOf(2, 2, 2), open.ship(strait[0]).beset().charted { copy(raider = raider!!.copy(seat = me)) }.sets().goes(strait[3]).gold)
    }

    @Test
    fun aSixDrivesThePirateShipOff() {
        val state = open.ship(strait[3]).beset().sets()
        val touch = Piles.number(state.exploring.raider!!.at).touched

        val failed = Catan.onward(state.plays(touch).copy(dice = listOf(5)))!!
        assertFalse("each ship tries once", touch in failed.moves())
        assertTrue("and may move after that", failed.ways().isNotEmpty())
        assertFalse("but not before", touch in state.goes(strait[2]).moves())

        val driven = Catan.onward(state.plays(touch).copy(dice = listOf(6)))!!
        assertNull(driven.exploring.raider)
        val placed = driven.plays(driven.moves().last())
        assertEquals(me, placed.exploring.raider!!.seat)
        assertTrue("with its ships still to move", placed.phase is Sailing && placed.ways().isNotEmpty())
    }

    @Test
    fun nobodyBuildsARoadBesideWhatIsHiddenOrFindsAnythingByOne() {
        val found = open.hiding(Terrain.FIELDS).ship(brink).sets().run { goes(unknown) }
        val shore = found.island.corners.first { corner -> corner.hexes.any(found.island.fog::contains) }
        val roads = found.with(shore to me).openSides(me, Build.ROAD)

        assertTrue(roads.isNotEmpty() && roads.none { side -> side.hexes.any(found.island.fog::contains) })

        val built = found.with(shore to me).copy(phase = Phase.Playing).holds(me, "brick lumber").run { plays(build(Build.ROAD, Piles.side(roads.first()))) }
        assertTrue("its end may touch a hidden hex", roads.first().around.any(found.island.fog::contains))
        assertEquals(found.island.fog, built.island.fog)
    }

    @Test
    fun aShipLiesAlongItsSideAsSoonAsItIsMoved() {
        val state = open.ship(way[0], Cargo.SETTLER).sets()
        val move = state.move(1, Piles.ship(way[1]))

        assertTrue(Catan.showsAtOnce(move, Catan.view(state, me)))
    }
}
