package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

private const val CORNER = "corner"

internal object Piles {
    // Kept, since the piles are looked up by them all the time
    private val cornerIds = ConcurrentHashMap<Corner, PileId>()
    private val sideIds = ConcurrentHashMap<Side, PileId>()

    val dice = PileId("dice")
    val deck = PileId("deck")
    val ask = PileId("ask")
    val longest = PileId("longest")
    val largest = PileId("largest")

    fun stack(resource: Resource) = PileId(resource.name.lowercase())

    fun dice(seat: Seat) = PileId("dice", seat)

    fun hand(seat: Seat) = PileId("hand", seat)

    fun held(seat: Seat) = PileId("held", seat)

    fun played(seat: Seat) = PileId("played", seat)

    fun supply(seat: Seat) = PileId("tokens", seat)

    fun placing(seat: Seat) = PileId("placing", seat)

    fun marker(seat: Seat) = PileId("marker", seat)

    fun setOut(seat: Seat) = PileId("shown", seat)

    fun tile(hex: Hex) = PileId("tile ${hex.right},${hex.down}")

    fun number(hex: Hex) = hex.pile

    fun corner(corner: Corner) = cornerIds.computeIfAbsent(corner) { PileId("$CORNER ${it.x},${it.y}") }

    fun isCorner(pile: PileId) = pile.name.startsWith(CORNER)

    fun side(side: Side) = sideIds.computeIfAbsent(side) { PileId("side ${it.ends.sumOf { end -> end.x }},${it.ends.sumOf { end -> end.y }}") }

    fun harbor(side: Side) = PileId("harbor ${side.ends.sumOf { it.x }},${side.ends.sumOf { it.y }}")
}

internal object Say {
    val bank = Move.Say("Trade with the bank")
    val no = Move.Say("No thanks")

    /** What the seat that takes the deal [gives] and [gets], for a word of an offer that has changed since to be none of its moves. */
    fun deal(gives: List<Resource>, gets: List<Resource>) = Move.Say("Give ${gives.counted} for ${gets.counted}")

    private val List<Resource>.counted get() = groupingBy { it }.eachCount().entries.joinToString { (resource, count) -> "${if (count > 1) "$count " else ""}${resource.word.lowercase()}" }
}

internal const val STOLE = "takes a card from"

internal fun CatanState.choices(seat: Seat): List<Choice<CatanState>> = when {
    winner != null -> emptyList()
    phase is Phase.Opening -> if (seat in phase.rolling) listOf(Move.Roll(Piles.dice(seat)).then { rolledOff(phase, seat) }) else emptyList()
    phase is Phase.Discarding -> phase.owed[seat]?.let { owed ->
        listOf(Move.Play(Piles.hand(seat), hand(seat).indices.toList(), Piles.setOut(seat), most = owed).then { discarded(phase, seat, it.positions) })
    }.orEmpty()
    seat != turn -> if (phase == Phase.Playing) answers(seat) else emptyList()
    else -> when (phase) {
        is Phase.Placing, is Phase.RoadBuilding -> spots().map { put(it) }
        Phase.Playing -> cards() + if (hasRolled) spots().filter { affords(it.build) }.map { put(it) } + buying() + trading() + endTurn.then { turnOver() } else listOf(Move.Roll(Piles.dice).then { rolled() })
        Phase.Robbing -> robberTargets().map { hex -> Move.Play(Piles.number(robber), listOf(if (robber in island.numbers) 1 else 0), Piles.number(hex)).then { robbed(hex) } }
        is Phase.Stealing -> phase.victims.map { victim -> Move.Point(victim).then { stole(victim) } }
        is Phase.YearOfPlenty -> Resource.entries.filter { bank(it) > 0 }.map { resource -> Move.Flip(Piles.stack(resource), Piles.hand(turn)).then { tookFromBank(resource, phase.left) } }
        Phase.Monopoly -> Resource.entries.map { resource -> Move.Say(resource.word, listOf(Piles.stack(resource))).then { monopolized(resource) } }
        else -> emptyList()
    }
}

/** Where the robber may go: any other hex, but with the friendly robber none beside anyone who has only 2 points that all can see. */
internal fun CatanState.robberTargets() = island.land.filter { hex -> hex != robber && (!isFriendly || hex.corners.none { buildings[it]?.seat?.let { seat -> publicPoints(seat) <= 2 } == true }) }

/** A piece the mover may put on the board, where it goes, and what that does. */
internal class Spot(val build: Build, val to: PileId, val effect: () -> CatanState)

/** Where the rules let the mover put a piece now, whatever cards it holds, so that the board tells nobody what those are. */
internal fun CatanState.spots(): List<Spot> = when (phase) {
    is Phase.Placing -> placing(phase)
    is Phase.RoadBuilding -> roadSides(turn).map { side -> Spot(Build.ROAD, Piles.side(side)) { freeRoad(side, phase.left) } }
    Phase.Playing -> if (hasRolled) building() else emptyList()
    else -> emptyList()
}

/** The one piece the mover must place while that is all it may do, which lies apart from its supply, for it to be picked already as a supply's never is. */
internal fun CatanState.placing(seat: Seat): Build? = when {
    seat != turn -> null
    phase is Phase.Placing -> if (phase.settlement == null) Build.SETTLEMENT else Build.ROAD
    phase is Phase.RoadBuilding -> Build.ROAD
    else -> null
}

private fun CatanState.put(spot: Spot) =
    (if (placing(turn) == null) Move.Play(Piles.supply(turn), listOf(spot.build.ordinal), spot.to) else Move.Play(Piles.placing(turn), listOf(0), spot.to)).then { spot.effect() }

private fun CatanState.affords(build: Build) = build.cost.without(hand(turn) + given).isEmpty()

private fun CatanState.thrown(): Pair<CatanState, List<Int>> {
    val random = Random(seed)
    val faces = List(2) { Die.faces.random(random) }

    return copy(seed = random.nextLong()) to faces
}

private fun CatanState.rolledOff(phase: Phase.Opening, seat: Seat): CatanState {
    val (now, faces) = thrown()

    return now.copy(phase = phase.copy(rolling = phase.rolling - seat, faces = phase.faces.with(seat, faces), times = phase.times.with(seat, phase.times[seat.index] + 1)))
}

/** Whoever rolled the highest starts, by placing their first settlement where nothing is built yet, or else those tied for it roll again. */
internal fun CatanState.openingDecided(phase: Phase.Opening): CatanState {
    val best = phase.round.maxOf { phase.faces[it.index].sum() }
    val top = phase.round.filterTo(mutableSetOf()) { phase.faces[it.index].sum() == best }
    val first = top.singleOrNull() ?: return copy(phase = phase.copy(round = top, rolling = top), notice = Notice("A tie for the highest roll: roll again"))

    return copy(turn = first, phase = if (buildings.isEmpty()) Phase.Placing(first) else Phase.Playing, notice = Notice("rolls the highest and starts", first))
}

/** A first tap on a corner only aims there, as most corners are open, and a second on the same one places the settlement. */
private fun CatanState.placing(phase: Phase.Placing): List<Spot> {
    val settlement = phase.settlement ?: return freeCorners.map { corner ->
        Spot(Build.SETTLEMENT, Piles.corner(corner)) { if (corner == phase.aimed) settled(phase, corner) else copy(phase = phase.copy(aimed = corner)) }
    }

    return settlement.sides.filter(island.sides::contains).map { side -> Spot(Build.ROAD, Piles.side(side)) { roadPlaced(phase.first, side) } }
}

/** The second settlement of each seat earns a card of each hex around it. */
private fun CatanState.settled(phase: Phase.Placing, corner: Corner): CatanState {
    val now = withBuilding(corner).copy(phase = phase.copy(settlement = corner, aimed = null), notice = Notice("places a settlement", turn))

    return if (roads.size < seats.size) now else now.holding(turn, island.yields(corner))
}

/** On to the next seat in turn, and then back the other way, the first placing last and then taking the first turn. */
private fun CatanState.roadPlaced(first: Seat, side: Side): CatanState {
    val now = withRoad(side).copy(notice = Notice("places a road", turn))
    val placed = now.roads.size
    val all = 2 * seats.size

    return when (placed) {
        all -> now.copy(turn = first, phase = Phase.Playing)
        else -> now.copy(turn = first.after(seats.size, steps = minOf(placed, all - 1 - placed)), phase = Phase.Placing(first))
    }
}

private fun CatanState.withRoad(side: Side) = copy(roads = roads + (side to turn))

private fun CatanState.withBuilding(corner: Corner, isCity: Boolean = false) = copy(buildings = buildings + (corner to Building(turn, isCity)))

private fun CatanState.rolled(): CatanState {
    val (now, faces) = thrown()

    return now.copy(dice = faces, rolls = rolls + 1, hasRolled = true, phase = Phase.Rolled, notice = Notice("rolls ${faces.sum()}", turn))
}

/**
 * Once the dice lie still, every hex with their number pays a card to each settlement around it and two to each city, but the one the robber is on. Where the
 * bank is short of a resource, nobody gets it, unless only one seat is owed it, which gets what is left. On a 7, the robber moves instead.
 */
internal fun CatanState.produced(): CatanState {
    val roll = dice.sum()
    if (roll == 7) {
        val owed = seats.filter { hand(it).size > 7 }.associateWith { hand(it).size / 2 }

        return if (owed.isEmpty()) robbing() else copy(phase = Phase.Discarding(owed))
    }

    val owed = island.numbers.filter { (hex, number) -> number == roll && hex != robber }.keys.flatMap { hex ->
        hex.corners.mapNotNull(buildings::get).flatMap { building -> List(if (building.isCity) 2 else 1) { building.seat?.to(island.terrain.getValue(hex).resource!!) } }
    }.filterNotNull()
    val paid = owed.groupBy { it.second }.filter { (resource, each) -> each.size <= bank(resource) || each.distinctBy { it.first }.size == 1 }.flatMap { (resource, each) -> each.take(bank(resource)) }

    return paid.fold(copy(phase = Phase.Playing)) { state, (seat, resource) -> state.holding(seat, state.hand(seat) + resource) }
}

private fun CatanState.discarded(phase: Phase.Discarding, seat: Seat, positions: List<Int>): CatanState {
    val left = phase.owed.getValue(seat) - positions.size

    return settingOut(seat, positions).copy(phase = Phase.Discarding(if (left == 0) phase.owed - seat else phase.owed + (seat to left)))
}

/** The robber moves, or with the friendly robber and nowhere it may go, stays on a desert or goes to one by itself. */
internal fun CatanState.robbing(): CatanState = if (robberTargets().isEmpty()) copy(robber = robber.takeIf { it in island.deserts } ?: island.deserts.first()).stealing() else copy(phase = Phase.Robbing)

private fun CatanState.robbed(hex: Hex) = copy(robber = hex, notice = Notice("moves the robber", turn)).stealing()

/** From whoever has a building by the robber and any cards, but with the friendly robber not from anyone with only 2 points. */
private fun CatanState.stealing(): CatanState {
    val victims = robber.corners.mapNotNull { buildings[it]?.seat }.distinct().filter { it != turn && hand(it).isNotEmpty() && (!isFriendly || publicPoints(it) > 2) }

    return when (victims.size) {
        0 -> copy(phase = Phase.Playing)
        1 -> stole(victims.single())
        else -> copy(phase = Phase.Stealing(victims.toSet()))
    }
}

private fun CatanState.stole(victim: Seat): CatanState {
    val random = Random(seed)
    val card = hand(victim).random(random)

    return holding(victim, hand(victim) - card).holding(turn, hand(turn) + card).copy(seed = random.nextLong(), phase = Phase.Playing, notice = Notice("$STOLE ${victim.named}", turn))
}

/** One development card a turn, even before the roll, but not one bought this turn, nor a victory point card, which counts as it is. */
private fun CatanState.cards(): List<Choice<CatanState>> = if (hasPlayed || onlyBuilds) emptyList() else heldBy(turn).dropLast(bought).withIndex().filter { (_, card) -> isPlayable(card) }.map { (at, card) ->
    Move.Play(Piles.held(turn), listOf(at), Piles.played(turn)).then { playing(at, card) }
}

/** Road Building and Year of Plenty give only what they can, which may be nothing to give. */
private fun CatanState.isPlayable(card: Print) = when (card) {
    Print.KNIGHT, Print.MONOPOLY -> true
    Print.ROAD_BUILDING -> left(turn, Build.ROAD) > 0 && roadSides(turn).isNotEmpty()
    Print.YEAR_OF_PLENTY -> Resource.entries.any { bank(it) > 0 }
    else -> false
}

private fun CatanState.playing(at: Int, card: Print): CatanState {
    val now = withdrawn().copy(held = held.with(turn, heldBy(turn).filterIndexed { index, _ -> index != at }), hasPlayed = true, notice = Notice("plays ${card.word}", turn))

    return when (card) {
        Print.KNIGHT -> now.copy(knights = knights.with(turn, knights[turn.index] + 1)).withLargestArmy().robbing()
        Print.ROAD_BUILDING -> now.copy(phase = Phase.RoadBuilding(minOf(2, left(turn, Build.ROAD))))
        Print.YEAR_OF_PLENTY -> now.copy(phase = Phase.YearOfPlenty(minOf(2, Resource.entries.sumOf(::bank))))
        else -> now.copy(phase = Phase.Monopoly)
    }
}

/** With the Largest Army card where the rules leave it: with the first to play 3 knights, until another plays more. */
private fun CatanState.withLargestArmy(): CatanState {
    val count = knights[turn.index]

    return if (count >= 3 && count > (largest?.let { knights[it.index] } ?: 0)) copy(largest = turn) else this
}

private fun CatanState.freeRoad(side: Side, left: Int): CatanState {
    val now = withRoad(side).withLongestRoad()

    return now.copy(phase = if (left > 1 && now.roadSides(turn).isNotEmpty()) Phase.RoadBuilding(left - 1) else Phase.Playing, notice = Notice("builds a road", turn))
}

private fun CatanState.tookFromBank(resource: Resource, left: Int) =
    holding(turn, hand(turn) + resource).copy(phase = if (left > 1) Phase.YearOfPlenty(left - 1) else Phase.Playing)

private fun CatanState.monopolized(resource: Resource): CatanState {
    val taken = seats.filter { it != turn }.sumOf { seat -> hand(seat).count(resource::equals) }
    val emptied = seats.filter { it != turn }.fold(this) { state, seat -> state.holding(seat, hand(seat).filter { it != resource }) }

    return emptied.holding(turn, hand(turn) + List(taken) { resource }).copy(phase = Phase.Playing, notice = Notice("takes every ${resource.word.lowercase()}", turn))
}

/** Where it has pieces left to build, which it pays for with the cards it has set out back in hand. */
private fun CatanState.building(): List<Spot> {
    fun <T> each(build: Build, places: Collection<T>, pile: (T) -> PileId, placed: CatanState.(T) -> CatanState) =
        if (left(turn, build) > 0) places.map { place -> Spot(build, pile(place)) { built(build) { placed(place) } } } else emptyList()

    return each(Build.ROAD, roadSides(turn), Piles::side) { withRoad(it) } +
        each(Build.SETTLEMENT, settlementCorners(turn), Piles::corner) { withBuilding(it) } +
        each(Build.CITY, buildings.filterValues { it == Building(turn) }.keys, Piles::corner) { withBuilding(it, isCity = true) }
}

private fun CatanState.buying() = if (affords(Build.DEVELOPMENT) && deck.isNotEmpty()) listOf(Move.Flip(Piles.deck, Piles.held(turn)).then { bought() }) else emptyList()

private fun CatanState.built(build: Build, placed: CatanState.() -> CatanState) =
    withdrawn().paid(build).placed().withLongestRoad().copy(notice = Notice("builds a ${build.title.lowercase()}", turn))

private fun CatanState.bought() = withdrawn().paid(Build.DEVELOPMENT).copy(deck = deck.drop(1), held = held.with(turn, heldBy(turn) + deck.first()), bought = bought + 1, notice = Notice("buys a development card", turn))

/** To an offer, by whoever could take it, and by whoever it was put to, who may say no with nothing to give as well. */
private fun CatanState.answers(seat: Seat): List<Choice<CatanState>> = buildList {
    if (mayAccept(seat)) add(Say.deal(gives = trade.asked, gets = given).then { accepting(seat) })
    if (seat == trade.putTo) add(Say.no.then { declining(seat) })
}

/** Cards set out and taken back, what is asked for from the bank's stacks, and the trade with the bank or, on its own turn, with anyone, whether or not they could take it. */
private fun CatanState.trading(): List<Choice<CatanState>> = if (onlyBuilds) emptyList() else buildList {
    if (hand(turn).isNotEmpty()) add(Move.Play(Piles.hand(turn), hand(turn).indices.toList(), Piles.setOut(turn), most = hand(turn).size).then { settingOut(turn, it.positions) })
    if (given.isNotEmpty()) add(Move.Play(Piles.setOut(turn), given.indices.toList(), Piles.hand(turn), most = given.size).then { takingBack(it.positions) })
    Resource.entries.mapTo(this) { resource -> Move.Flip(Piles.stack(resource), Piles.stack(resource)).then { asking(resource) } }
    if (trade.asked.isNotEmpty()) add(Move.Flip(Piles.ask, Piles.ask).then { unasked() })
    if (isMaritime) add(Say.bank.then { traded() })
    if (tradesWithAll && isOffered) seats.filter { it != turn && it != trade.putTo }.mapTo(this) { seat -> Move.Point(seat).then { puttingTo(seat) } }
}
