package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.without
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CatanTest : CatanContract(Alone) {
    @Test
    fun everyHouseRuleIsOfferedAndTriedWithSomeExpansion() = assertEquals(Catan.options.toSet(), EXPANSIONS.flatMap { Catan.offered(it.rules) }.toSet())
}

class CitiesKnightsTest : CatanContract(CitiesKnights)

class TradersBarbariansTest : CatanContract(TradersBarbarians)

class ExplorersPiratesTest : CatanContract(ExplorersPirates) {
    override val options = super.options + Catan.allBuild

    /** With more players than its first scenario has. */
    override fun alongside(option: RuleOption<*>) = super.alongside(option).run { if (option == Catan.allBuild) with(ExplorersPirates.scenario, Scenario.PIRATE_LAIRS.number) else this }

    override fun checks(playthrough: Playthrough<CatanState>) = super.checks(playthrough) + ::everyPieceIsWhereItMayBe

    private fun everyPieceIsWhereItMayBe(match: Match<CatanState>, told: String): Unit = with(match.state) {
        val explorers = own as? Explorers ?: return

        assertTrue("$told: three ships along a side", explorers.ships.values.groupingBy { it.at }.eachCount().values.all { it <= 2 })
        assertTrue("$told: too much aboard", (explorers.ships.values.map { it.hold } + explorers.basins.values).all { it.room >= 0 })
        assertTrue("$told: something in a settlement that has no basin", explorers.basins.filterValues { it.isNotEmpty() }.keys.all { buildings[it]?.isCity == true })
        assertTrue("$told: a piece too many", seats.all { seat -> listOf(Build.VESSEL, Build.SETTLER, Build.CREW).all { left(seat, it) >= 0 } })
        assertTrue("$told: settled by what is hidden, or by pirates", buildings.none { (corner, building) -> !isOpen(corner.hexes, building.seat) })
        assertTrue("$told: gold owed", gold.all { it >= 0 })
        explorers.raider?.let { raider -> assertTrue("$told: a pirate ship by home", raider.at in island.sea && raider.at.beside.none(island.start::contains)) }
    }
}

class SeafarersTest : CatanContract(Seafarers) {
    override fun checks(playthrough: Playthrough<CatanState>) = super.checks(playthrough) + ::everyoneCanStillSailToTheirFortress

    private fun everyoneCanStillSailToTheirFortress(match: Match<CatanState>, told: String) = with(match.state) {
        for ((seat, quest) in seats.zip((own as? Pirates)?.quests.orEmpty())) {
            assertTrue("$told: $seat is stuck", quest.fortress in own.landings(this, seat) || quest.lairs == 0 || copy(pirate = null).openSides(seat, Build.SHIP).isNotEmpty())
        }
    }
}

/** Catan with this [expansion], a class of tests for each, which run side by side. */
abstract class CatanContract internal constructor(expansion: Expansion) : GameContract<CatanState>(Catan) {
    override val usual = expansion.rules
    override val options = Catan.offered(usual).filter { (it != Catan.expansion || expansion == Alone) && it != Catan.harbormaster }

    /** The variants that go with everything are tried together, as games are long. */
    override fun alongside(option: RuleOption<*>) = super.alongside(option).run { if (option == Catan.events) with(Catan.harbormaster, true) else this }

    override val statsBeyondRandomPlay = (EXPANSIONS - expansion).flatMapTo(mutableSetOf()) { other -> other.tallies.map { it.label } }.apply { if (expansion == CitiesKnights || expansion == ExplorersPirates) add("Knights played") }

    override val seeds = 1L..1L

    /** With 2, who have rules of their own and the map for 4, and on the maps for 3 and for 5 or 6. Another expansion's first game is played by its own class. */
    override fun sizes(rules: Rules) = if (rules[Catan.expansion] == usual[Catan.expansion]) listOf(2, 3, 6) else emptyList()

    override fun checks(playthrough: Playthrough<CatanState>) = super.checks(playthrough) + ::nobodySeesWhatAnotherSeatHoldsUntilItIsOver

    /**
     * But for which kind of progress card each is, and what a card played shows the mover. Checked here, as the random nights take a row of cards for one laid
     * down for all to see, which another seat's development cards are not.
     */
    private fun nobodySeesWhatAnotherSeatHoldsUntilItIsOver(match: Match<CatanState>, told: String) {
        if (match.outcome != null) return

        for (seat in match.seats) {
            val shown = (match.state.phase as? Taking)?.pile?.takeIf { seat == match.state.turn }
            val held = (match.seats - seat).flatMap { listOf(Piles.hand(it), Piles.held(it)) }.toSet() - setOfNotNull(shown)
            val seen = match.snapshot(seat).view.piles.filter { it.id in held }

            assertEquals(told, held.size, seen.size)
            seen.firstOrNull { pile -> pile.pieces.any { it != null && it !in backs } }?.let { fail("$told: $seat sees $it") }
        }
    }

    private val backs = Area.entries.map { PrintedCard(it.back) }

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    override fun next(match: Match<CatanState>, random: Random): Pair<Seat, Move> {
        val seat = match.able.random(random)

        return seat to match.state.sensibly(seat, match.snapshot(seat).moves.butToResign, random)
    }
}

/**
 * A player that comes to the end, by the island and its own cards: it builds a city before a settlement, each where the numbers come up most, or half the
 * time on a coast, then buys a development card, and builds a road or a ship toward a corner it could settle once it has none, abroad if it can, or on to its fortress, which
 * it attacks the sooner the stronger it is. It plays what it holds, robs others, trades with the bank for what it lacks, and now and then moves a ship, or offers
 * the others a card for one, asking one of them or trading with whoever accepts. It improves its cities where it can, and keeps some knights and walls, spends
 * its fish or trade tokens now and then and is rid of the old boot as soon as it can be, and builds bridges and buys with gold wherever it can. Its knights ride to where barbarians are, and its wagon to where it can load or deliver.
 * It explores with a ship or two and then more, and settles and storms lairs by them.
 */
internal fun CatanState.sensibly(seat: Seat, moves: List<Move>, random: Random): Move {
    val plays = moves.filterIsInstance<Move.Play>()
    fun builds(build: Build) = plays.filter { it.from == Piles.supply(seat) && it.positions == listOf(scenario.builds.indexOf(build)) || it.from == Piles.placing(seat) && placing(seat) == build }
    fun hexAt(pile: PileId) = island.terrain.keys.first { Piles.number(it) == pile }
    fun pips(pile: PileId) = island.corners.first { Piles.corner(it) == pile }.hexes.sumOf { hex -> island.numbers[hex]?.let { 6 - abs(7 - it) } ?: 0 }
    fun best(those: List<Move.Play>) = those.maxBy { pips(it.to) * 10 + random.nextInt(10) }
    fun isCoast(pile: PileId) = island.corners.first { Piles.corner(it) == pile }.let { corner -> island.sidesAt(corner).any(island.seaways::contains) || own is Fishery && island.shore(corner).isNotEmpty() }
    // The last of them starts a wonder
    val ships = if ((own as? Wonders)?.let { it.of(seat) == null } == true && left(seat, Build.SHIP) == 1) emptyList() else builds(Build.SHIP)
    val routes = builds(Build.BRIDGE).ifEmpty { builds(Build.ROAD) + ships }
    val crossing = listOf(Build.SETTLER, Build.CREW, Build.VESSEL).filter { it in wanted }.map(::builds).firstOrNull { it.isNotEmpty() }.orEmpty()
    val sails = plays.filter { it.from.name.startsWith("ship") }
    val cards = plays.filter { it.from == Piles.held(seat) }
    val roll = start.takeIf(moves::contains)
    val bargain = Piles.tokens(seat).touched.takeIf(moves::contains)
    val repair = damaged(seat)?.let(::repair)?.takeIf(moves::contains)
    val buy = Move.Flip(Piles.deck, Piles.held(seat))
    val upgrade = Move.Flip(Piles.train(seat), Piles.played(seat))
    val wonder = moves.firstOrNull { it is Move.Play && it.to.name.startsWith("builder") || it is Move.Flip && it.from.name.startsWith("wonder") }

    val attack = moves.firstOrNull { it is Move.Flip && Piles.isCorner(it.from) }?.takeIf { (own as? Pirates)?.let { it.strength(this, seat) > random.nextInt(6) } == true }
    val governing = if (phase == Phase.Playing) governing(seat, moves, random) ?: fishing(seat, moves, random) else null

    return when {
        phase is Phase.Discarding -> plays.single().some(random)
        aimed != null -> plays.first { it.to == aimed }
        phase == Riding -> riding(moves, random)
        phase is Hauling -> hauling(seat, moves, random)
        phase is Sailing -> sailing(seat, moves, random)
        phase is Phase.Aside -> moves.filter { it != Say.done }.ifEmpty { moves }.random(random).some(random)
        repair != null -> repair
        wonder != null -> wonder
        builds(scenario.city).isNotEmpty() -> best(builds(scenario.city))
        builds(Build.SETTLEMENT).isNotEmpty() -> best(builds(Build.SETTLEMENT).run { if (random.nextBoolean()) filter { isCoast(it.to) }.ifEmpty { this } else this })
        crossing.isNotEmpty() && phase == Phase.Playing -> crossing.random(random)
        phase == Phase.Robbing -> plays.maxBy { play -> hexAt(play.to).corners.sumOf { buildings[it]?.let { building -> if (building.seat == seat) -5 else 1 } ?: 0 } * 10 + random.nextInt(10) + if (play.from == pirate?.let(Piles::number)) 5 else 0 }
        cards.isNotEmpty() && random.nextInt(3) == 0 -> cards.random(random)
        bargain != null && random.nextInt(8) == 0 -> bargain
        roll != null -> roll
        buy in moves -> buy
        upgrade in moves && random.nextBoolean() -> upgrade
        attack != null -> attack
        governing != null -> governing
        sails.isNotEmpty() && random.nextInt(20) == 0 -> sails.random(random)
        routes.isNotEmpty() && (phase !is Phase.Playing || (settlementCorners(seat).isEmpty() || abroad(seat).isNotEmpty()) && random.nextInt(2) == 0) -> toward(routes, seat, random)
        seat == turn && phase == Phase.Playing -> trading(seat, moves, random).let { if (it == endTurn) moves.firstOrNull(setOf(Say.ride, Say.drive, Say.sail)::contains) ?: it else it }
        else -> moves.random(random)
    }
}

private fun CatanState.fishing(seat: Seat, moves: List<Move>, random: Random): Move? =
    moves.firstOrNull { it is Move.Play && it.from == Piles.boot(seat) } ?: Favor.entries.map { Piles.favor(it).touched }.filter(moves::contains).randomOrNull(random)?.takeIf { random.nextInt(4) == 0 }

/** Each to a side of a hex with barbarians, where the fewest more knights would free it, and home again only from a castle. */
private fun CatanState.riding(moves: List<Move>, random: Random): Move {
    val invasion = own as Invasion
    val sides = island.sides.associateBy(Piles::path)
    fun lacking(side: Side) = side.hexes.mapNotNull { hex -> invasion.barbarians[hex]?.takeIf { it > 0 }?.let { it + 1 - hex.sides.count { at -> at in invasion.riders && at != side } } }.filter { it > 0 }.minOrNull() ?: HORDE * 2
    val rides = moves.filterIsInstance<Move.Play>().filter { lacking(sides.getValue(it.to)) < lacking(sides.getValue(it.from)) }

    return if (rides.isEmpty() || endTurn in moves && random.nextInt(4) == 0) endTurn.takeIf { it in moves } ?: moves.random(random) else rides.shuffled(random).minBy { lacking(sides.getValue(it.to)) }
}

/** What the mover could still use to cross the sea: a ship for what waits in a basin and one more, a settler while it has a settlement for them, and a crew while there may be a use for one. */
private val CatanState.wanted: List<Build> get() {
    val explorers = own as? Explorers ?: return emptyList()
    val hasUse = Build.CREW in scenario.builds && (island.fog.isNotEmpty() || explorers.lairs.values.any { !it.isCaptured } || explorers.villages.values.any { turn !in it.friends })

    return listOfNotNull(
        Build.VESSEL.takeIf { mine.size < 2 },
        Build.SETTLER.takeIf { left(turn, it) > 0 && explorers.used(this, turn, it) < left(turn, Build.SETTLEMENT) },
        Build.CREW.takeIf { hasUse && left(turn, it) > 0 && explorers.used(this, turn, it) - explorers.boons(turn).size < Lair.CREWS + 1 },
    )
}

/** Each ship always nearer to where what it holds is wanted, or an empty one to what there is to load or find, and never back, so that it comes to an end. */
private fun CatanState.sailing(seat: Seat, moves: List<Move>, random: Random): Move {
    val explorers = exploring
    val seaways = island.seaways.associateBy(Piles::ship)
    val corners = island.corners.associateBy(Piles::corner)
    val plays = moves.filterIsInstance<Move.Play>()
    val isAfterLairs = explorers.lairs.values.any { !it.isCaptured }
    val free = freeCorners.toSet()
    fun ship(play: Move.Play) = explorers.along(seaways.getValue(play.from))[play.positions.single()].let(explorers.ships::getValue)
    fun goals(ship: Vessel): Set<Side> {
        val quays = built(seat, isCity = true).keys
        val wanted = island.seaways.filterTo(mutableSetOf()) { side ->
            when {
                ship.hold.goods.isNotEmpty() -> side.ends.any(island.docks::contains)
                Cargo.SETTLER in ship.hold -> side.ends.any { corner -> corner in free && corner.hexes.any { it in island.land && it !in island.start } && isOpen(corner.hexes, seat) }
                Cargo.CREW in ship.hold -> side.around.any { hex -> explorers.lairs[hex]?.run { !isCaptured && !isBeset } == true || explorers.villages[hex]?.run { seat !in friends } == true }
                else -> side.ends.any { it in quays && explorers.basin(it).isNotEmpty() } || side.around.any { explorers.shoals[it]?.hasHaul == true }
            }
        }

        return wanted.ifEmpty { island.verge }
    }
    fun far(goals: Set<Side>) = within(island.seaways.size, goals) { side -> island.lanes.getValue(side) - island.verge }

    val does = plays.filter { play ->
        val corner = corners[play.to]
        when {
            play.to in seaways -> false
            corner != null -> buildings[corner]?.seat != turn || ship(play).hold.isEmpty() || random.nextInt(4) == 0
            explorers.lairs.keys.none { Piles.number(it) == play.to } -> true
            else -> Cargo.CREW in ship(play).hold && explorers.lairs.any { (hex, lair) -> Piles.number(hex) == play.to && !lair.isCaptured } || isAfterLairs && ship(play).hold.isEmpty()
        }
    }
    val rolls = moves.filter { it is Move.Flip || it is Move.Roll }.randomOrNull(random)?.takeIf { random.nextBoolean() }
    val nearer = plays.filter { it.to in seaways }.groupBy(::ship).mapNotNull { (ship, ways) ->
        val far = far(goals(ship))
        val best = ways.shuffled(random).minBy { far[seaways.getValue(it.to)] ?: Int.MAX_VALUE }

        best.takeIf { (far[seaways.getValue(it.to)] ?: Int.MAX_VALUE) < (far[ship.at] ?: Int.MAX_VALUE) }
    }

    return rolls ?: does.randomOrNull(random) ?: nearer.randomOrNull(random) ?: endTurn
}

/** Always nearer to a plaza that wants what the wagon has, or has something for it, past the barbarians or by driving them off. */
private fun CatanState.hauling(seat: Seat, moves: List<Move>, random: Random): Move {
    val wagon = wagoning.wagons.getValue(seat)
    val stops = island.stops.associateBy(Piles::stop)
    val goals = island.plazas.keys.filter { hex -> island.terrain.getValue(hex).let { if (wagon.load == null) wagoning.stocks.getValue(it).isNotEmpty() else it == wagon.load.wanted } }.map { it.plaza }
    val far = mutableMapOf<Corner, Int>()
    generateSequence(goals.associateWith { 0 }) { edge ->
        far += edge
        edge.entries.filter { (at, _) -> !at.isPlaza || at in goals }.flatMap { (at, steps) -> island.sidesAt(at).map { it.other(at) to steps + if (it in routes) 1 else 2 } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.min() }.filter { (at, steps) -> steps < (far[at] ?: Int.MAX_VALUE) }
    }.takeWhile { it.isNotEmpty() }.count()

    val nearest = moves.filterIsInstance<Move.Play>().filter { it.from == Piles.stop(wagon.at) }.minByOrNull { far.getValue(stops.getValue(it.to)) }?.takeIf { far.getValue(stops.getValue(it.to)) < far.getValue(wagon.at) }
    val others = moves.filter { it is Move.Flip || it is Move.Play && it.from == Piles.held(seat) }

    return if (others.isNotEmpty() && (nearest == null || random.nextInt(3) == 0)) others.random(random) else nearest ?: endTurn
}

/** With as many of its cards as it is to be of, where it says how many. */
private fun Move.some(random: Random) = if (this is Move.Play && most != null) copy(positions = positions.shuffled(random).take(most!!).sorted()) else this

/** Where [seat] could settle in an area it has yet to, or come to by ship where nobody settles, or by the only way it has. */
private fun CatanState.abroad(seat: Seat): List<Corner> {
    own.course(this, seat)?.let { course -> return course.flatMap { it.ends } }
    val areas = island.areas.filter { area -> buildings.none { (at, building) -> building.seat == seat && at.hexes.any(area::contains) } }

    return if (areas.isEmpty()) emptyList() else freeCorners.filter { corner -> areas.any { area -> corner.hexes.any(area::contains) } }
}

/** The ship that ends nearest a corner abroad for [seat], or the road or ship nearest any, or now and then one at random. */
private fun CatanState.toward(routes: List<Move.Play>, seat: Seat, random: Random): Move {
    val abroad = abroad(seat)
    val goals = abroad.ifEmpty { freeCorners }
    val ships = island.seaways.associateBy(Piles::ship)
    val sides = island.sides.associateBy(Piles::side) + ships
    val best = routes.filter { abroad.isNotEmpty() && it.to in ships }.ifEmpty { routes }

    return if (goals.isEmpty() || random.nextInt(4) == 0) routes.random(random) else best.shuffled(random).minBy { route -> sides.getValue(route.to).ends.minOf { end -> goals.minOf { abs(it.x - end.x) + abs(it.y - end.y) } } }
}

/** Toward what it means to build next: with the bank where it has enough to spare, or with the others now and then, and otherwise it ends its turn. */
private fun CatanState.trading(seat: Seat, moves: List<Move>, random: Random): Move {
    val target = when {
        random.nextInt(3) == 0 && left(seat, Build.SHIP) > 0 && abroad(seat).isNotEmpty() -> Build.SHIP
        cityCorners.isNotEmpty() && left(seat, scenario.city) > 0 && (own !is Explorers || random.nextBoolean()) -> scenario.city
        settlementCorners(seat).isNotEmpty() && left(seat, Build.SETTLEMENT) > 0 -> Build.SETTLEMENT
        own is Explorers && wanted.isNotEmpty() -> wanted.random(random)
        // A deck that never runs out would keep whoever gets no lumber from ever building a road
        deck.isNotEmpty() && (own !is Invasion || random.nextInt(3) > 0) -> Build.DEVELOPMENT
        own is Realm && random.nextBoolean() -> Build.KNIGHT
        else -> scenario.routes.filter { left(seat, it) > 0 }.randomOrNull(random) ?: Build.ROAD
    }
    val all = (hand(seat) + given).cards
    val cost = (own as? Wonders)?.of(seat)?.wonder?.cost ?: (own as? Realm)?.let { Area.entries.filter(::mayImprove).randomOrNull(random)?.takeIf { random.nextBoolean() } }?.let(::price) ?: target.cost
    val missing = cost.without(all)
    val spare = all.without(cost)
    val tradable = scenario.kinds.firstOrNull { resource -> spare.count(resource::equals) >= ratio(seat, resource) }
    val coin = Piles.gold(seat).touched.takeIf { it in moves && (given.isEmpty() && purchases < 2 && gold(seat) > 1 || given == listOf(Resource.GOLD)) }
    val isSelling = given.gold == 0 && own.sales(seat) > sales
    fun setOut(positions: List<Int>) = moves.filterIsInstance<Move.Play>().first { it.to == Piles.setOut(seat) }.copy(positions = positions)

    return when {
        onlyBuilds -> endTurn
        Say.bank in moves -> Say.bank
        trade.accepted.isNotEmpty() -> Move.Point(trade.accepted.first())
        tradesWithAll && isOffered && trade.putTo == null && random.nextBoolean() -> moves.filterIsInstance<Move.Point>().random(random)
        missing.isEmpty() || trade.asked.isNotEmpty() -> endTurn
        coin != null -> coin
        given.size == 1 && isSelling -> Piles.stack(Resource.GOLD).touched
        given.isNotEmpty() -> Piles.stack(missing.first()).let { Move.Flip(it, it) }
        tradable != null -> setOut(hand(seat).indices.filter { hand(seat)[it] == tradable }.take(ratio(seat, tradable)))
        spare.isNotEmpty() && random.nextInt(if (isSelling) 2 else 20) == 0 -> setOut(listOf(hand(seat).indexOf(spare.random(random))))
        else -> endTurn
    }
}
