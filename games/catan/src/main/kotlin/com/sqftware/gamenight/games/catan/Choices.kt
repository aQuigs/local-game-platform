package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

private const val CORNER = "corner"
private const val HARBOR = "harbor"
private const val STOP = "wagons"
private const val PATH = "path"

internal object Piles {
    // Kept, since the piles are looked up by them all the time
    private val cornerIds = ConcurrentHashMap<Corner, PileId>()
    private val sideIds = ConcurrentHashMap<Side, PileId>()
    private val shipIds = ConcurrentHashMap<Side, PileId>()
    private val stopIds = ConcurrentHashMap<Corner, PileId>()
    private val pathIds = ConcurrentHashMap<Side, PileId>()

    val dice = PileId("dice")
    val deck = PileId("deck")

    /** The event cards yet to be turned over, and those that have been. */
    val events = PileId("events")
    val turned = PileId("turnedUp")

    /** The barbarians on their way. */
    fun voyage(at: Int) = PileId("barbarians $at")

    val merchant = PileId("merchant")

    /** Where it waits beside the board to come in. */
    val robber = PileId("robber")

    /** The fish tokens face down, and those spent, a seat's own, the boot, and what fish buy. */
    val fish = PileId("fish")
    val spent = PileId("spent fish")

    fun fish(seat: Seat) = PileId("fish", seat)

    fun boot(seat: Seat) = PileId("boot", seat)

    fun favor(favor: Favor) = PileId("favor ${favor.fish}")

    /** The fishing ground around a corner of the coast, and its number. */
    fun ground(corner: Corner) = PileId("ground ${at(corner)}")

    fun groundNumber(corner: Corner) = PileId("ground number ${at(corner)}")

    val heldOut = PileId("heldOut")
    val ask = PileId("ask")

    /** What coins the mover asks for, and those a seat has and has set out. */
    val goldAsked = PileId("gold asked")

    fun gold(seat: Seat) = PileId("gold", seat)

    fun goldOut(seat: Seat) = PileId("gold out", seat)

    val longest = PileId("longest")
    val claimed = PileId("claimed")
    val largest = PileId("largest")
    val harbormaster = PileId("harbormaster")

    fun stack(resource: Resource) = PileId(resource.name.lowercase())

    fun dice(seat: Seat) = PileId("dice", seat)

    fun hand(seat: Seat) = PileId("hand", seat)

    fun deck(area: Area) = PileId("${area.name.lowercase()} deck")

    /** The next improvement of an area, or for all but its own player the last. */
    fun improvements(seat: Seat) = PileId("improvements", seat)
    fun marker(seat: Seat, area: Area) = PileId(area.name.lowercase(), seat)

    fun held(seat: Seat) = PileId("held", seat)

    fun played(seat: Seat) = PileId("played", seat)

    fun supply(seat: Seat) = PileId("tokens", seat)

    fun placing(seat: Seat) = PileId("placing", seat)

    fun stone(seat: Seat) = PileId("stones", seat)

    /** The trade tokens of a seat, and the pieces it is to put on the board for the neutral colors. */
    fun tokens(seat: Seat) = PileId("trades", seat)

    fun neutral(seat: Seat) = PileId("neutral", seat)

    fun setOut(seat: Seat) = PileId("shown", seat)

    fun tile(hex: Hex) = PileId("tile ${hex.right},${hex.down}")

    fun number(hex: Hex) = hex.pile

    /** Another beside that. */
    fun also(hex: Hex) = PileId("also ${hex.right},${hex.down}")

    fun corner(corner: Corner) = cornerIds.computeIfAbsent(corner) { PileId("$CORNER ${at(it)}") }

    /** Whether it takes a second tap to place anything there, as most corners and coasts are open at first. */
    fun isAimedAt(pile: PileId) = isCorner(pile) || pile.name.startsWith(HARBOR)

    fun isCorner(pile: PileId) = pile.name.startsWith(CORNER)

    fun isHand(pile: PileId) = pile.seat?.let(::hand) == pile

    /** For a road. */
    fun side(side: Side) = sideIds.computeIfAbsent(side) { PileId("side ${at(it)}") }

    fun ship(side: Side) = shipIds.computeIfAbsent(side) { PileId("ship ${at(it)}") }

    fun route(side: Side, build: Build) = if (build == Build.SHIP) ship(side) else side(side)

    fun wall(corner: Corner) = PileId("wall ${at(corner)}")

    fun metropolis(area: Area) = PileId("metropolis ${area.name.lowercase()}")

    fun chits(corner: Corner) = PileId("chits ${at(corner)}")

    fun harbor(side: Side) = PileId("$HARBOR ${at(side)}")

    fun gift(side: Side) = PileId("gift ${at(side)}")

    fun village(corner: Corner) = PileId("village ${at(corner)}")

    fun cloth(corner: Corner) = PileId("cloth ${at(corner)}")

    val supply = PileId("supply")
    val calm = PileId("calm")

    /** The card of a wonder, where a ship of its builder's goes on that, and how far it has come. */
    fun wonder(at: Int) = PileId("wonder $at")

    fun builder(at: Int) = PileId("builder $at")

    fun level(at: Int) = PileId("level $at")

    fun mark(corner: Corner) = PileId("mark ${at(corner)}")

    /** What only some scenarios have a seat win, and what they have it keep for later. */
    fun won(seat: Seat) = PileId("gains", seat)

    fun kept(seat: Seat) = PileId("kept", seat)

    fun barbarians(hex: Hex) = PileId("barbarians ${hex.right},${hex.down}")

    /** The wagons at a corner or on a plaza, and the next card of a seat's baggage train. */
    fun stop(corner: Corner) = stopIds.computeIfAbsent(corner) { PileId("$STOP ${at(it)}") }

    /** Whether several may stand there side by side, for which its place is wider. */
    fun isShared(pile: PileId) = pile.name.startsWith(STOP) || pile.name.startsWith(PATH)

    fun train(seat: Seat) = PileId("train", seat)

    /** Those yet to join a caravan, and where the next may go. */
    val camels = PileId("camels")

    fun next(side: Side) = PileId("next ${at(side)}")

    /** What stands on a path, over any road there. */
    fun path(side: Side) = pathIds.computeIfAbsent(side) { PileId("$PATH ${at(it)}") }

    /** Those that have landed on a hex. */
    fun crews(hex: Hex) = PileId("crews ${hex.right},${hex.down}")

    /** The card of a mission, and whoever is so far on it. */
    fun mission(mission: Mission) = PileId("mission ${mission.name.lowercase()}")

    fun step(mission: Mission, step: Int) = PileId("step ${mission.name.lowercase()} $step")

    private fun at(corner: Corner) = "${corner.x},${corner.y}"

    private fun at(side: Side) = "${side.ends.sumOf { it.x }},${side.ends.sumOf { it.y }}"
}

/** A touch on what lies there, which stays. */
internal val PileId.touched get() = Move.Flip(this, this)

internal object Say {
    val bank = Move.Say("Trade with the bank")
    val done = Move.Say("Done")
    val no = Move.Say("No thanks")
    val abstain = Move.Say("Don't vote")
    val card = Move.Say("Take a card")
    val force = Move.Say("Forced trade")
    val forceAny = Move.Say("Any cards")
    val banish = Move.Say("Robber away")
    val lure = Move.Say("Move barbarian")
    val part = Move.Say("Give up knight")
    val back = Move.Say("Back")
    val cloth = Move.Say("Take a cloth")
    val ride = Move.Say("Move knights")
    val drive = Move.Say("Move wagon")
    val sail = Move.Say("Move ships")

    /** What the seat that takes the deal [gives] and [gets], for a word of an offer that has changed since to be none of its moves. */
    fun deal(gives: List<Resource>, gets: List<Resource>) = Move.Say("Give ${gives.counted} for ${gets.counted}")
}

/** Such as "2 grain, wool". */
internal val List<Resource>.counted get() = groupingBy { it }.eachCount().entries.joinToString { (resource, count) -> "${if (count > 1) "$count " else ""}${resource.word.lowercase()}" }

/** Without the gold among them, which is no card: safe from the robber and a 7. */
internal val List<Resource>.cards get() = filter { it != Resource.GOLD }

internal val List<Resource>.gold get() = count(Resource.GOLD::equals)

internal const val STOLE = "takes a card from"

internal fun CatanState.choices(seat: Seat): List<Choice<CatanState>> = when {
    isOver -> emptyList()
    phase is Phase.Opening -> if (seat in phase.rolling) listOf(Move.Roll(Piles.dice(seat)).then { rolledOff(phase, seat) }) else emptyList()
    phase is Phase.Discarding -> phase.owed[seat]?.let { owed ->
        listOf(Move.Play(Piles.hand(seat), hand(seat).cards.indices.toList(), Piles.setOut(seat), most = owed).then { discarded(phase, seat, it.positions) })
    }.orEmpty()
    phase is Phase.Mining -> if (seat == miner(phase)) taking(seat) { mined(phase, seat, it) } else emptyList()
    phase is Phase.Aside -> if (isUpTo(seat)) put(spots) + phase.choices(past, seat) else emptyList()
    seat != turn -> if (phase == Phase.Playing) answers(seat) else emptyList()
    else -> when (phase) {
        is Phase.Placing, is Phase.Harboring -> put(spots)
        is Phase.RoadBuilding -> put(spots) + repairing { freed(REPAIRED) } + Say.done.then { copy(phase = Phase.Playing) }
        Phase.Playing -> cards() + bargaining() + own.choices(this) + if (hasRolled) put(spots.filter { affords(it.build.cost) }) + repairs() + sailing() + buying() + trading() + endTurn.then { own.partOver(this) } else listOf(start.then { rolled() })
        Phase.Robbing -> movingRobber { stealing(builtBy(it)) } +
            pirateTargets().map { hex -> Move.Play(Piles.number(pirate!!), listOf(0), Piles.number(hex)).then { raided(hex) } }
        is Phase.Stealing -> phase.victims.map { victim -> Move.Point(victim).then { plundering(victim, phase.isPirate) } }
        is Phase.Plundering -> loot(phase.victim, isPirate = true)
        is Phase.YearOfPlenty -> taking(turn) { tookFromBank(it, phase.left) }
        Phase.Monopoly -> Resource.RAW.map { resource -> Move.Say(resource.word, listOf(Piles.stack(resource))).then { monopolized(resource) } }
        else -> emptyList()
    }
}

/** The robber, from its land or beside the board, to any other land it may go to, for what is [moved] by that. */
internal fun CatanState.movingRobber(moved: CatanState.(Hex) -> CatanState): List<Choice<CatanState>> =
    robberTargets().map { hex ->
        Move.Play(robber?.let(Piles::number) ?: Piles.robber, listOf(if (robber in island.numbers) 1 else 0), Piles.number(hex)).then { copy(robber = hex, notice = Notice("moves the robber", turn)).moved(hex) }
    }

/** A card of [seat]'s choice from the bank, of what the lands yield. */
private fun CatanState.taking(seat: Seat, taken: (Resource) -> CatanState) = Resource.RAW.filter { bank(it) > 0 }.map { resource -> Move.Flip(Piles.stack(resource), Piles.hand(seat)).then { taken(resource) } }

/** Where the robber may go: any other land, but with the friendly robber none beside anyone who has 2 or fewer points that all can see. */
internal fun CatanState.robberTargets() = island.open.filter { hex -> hex != robber && builtBy(hex).none(::isSpared) }

/** Where the pirate may, if there is one: anywhere else at sea but where the robber waits to come in, and likewise not beside such a player's ships. */
internal fun CatanState.pirateTargets() = if (pirate == null || !own.freesPirate(this)) emptyList() else island.sea.filter { hex -> hex != pirate && hex != robber && sailedBy(hex).none(::isSpared) }

/** With the friendly robber, for having 2 or fewer points that all can see. */
private fun CatanState.isSpared(seat: Seat) = isFriendly && publicPoints(seat) <= 2

/** Whoever plays and has built by [hex]. */
internal fun CatanState.builtBy(hex: Hex) = hex.corners.mapNotNull { buildings[it]?.seat }.distinct() - neutrals

private fun CatanState.sailedBy(hex: Hex) = hex.sides.mapNotNull { routes[it]?.takeIf { laid -> laid.build == Build.SHIP }?.seat }.distinct() - neutrals

/** A piece of [seat]'s that the mover may put on the board, where it goes, and what that does. */
class Spot(val build: Build, val to: PileId, val seat: Seat, val effect: () -> CatanState) {
    fun then(next: (CatanState, Build) -> CatanState) = Spot(build, to, seat) { next(effect(), build) }
}

/** Where the rules let the mover put a piece now, whatever cards it holds, so that the board tells nobody what those are. */
internal fun CatanState.openSpots(): List<Spot> = when (phase) {
    is Phase.Placing -> placing(phase)
    is Phase.Harboring -> harboring(phase)
    is Phase.RoadBuilding -> inStock(scenario.routes.flatMap { laying(it) }).map { spot -> spot.then { now, build -> now.freed(build.told) } }
    is Phase.Aside -> phase.spots(past)
    Phase.Playing -> if (hasRolled) inStock(building() + own.spots(this)).map { it.then(CatanState::built) } else emptyList()
    else -> emptyList()
}

/** Those that [seat] has a piece left for. */
internal fun CatanState.inStock(spots: List<Spot>, seat: Seat = turn) = spots.mapTo(mutableSetOf()) { it.build }.filter { left(seat, it) > 0 }.let { builds -> spots.filter { it.build in builds } }

internal fun CatanState.laying(build: Build, seat: Seat = turn) = openSides(seat, build).map { side -> Spot(build, Piles.route(side, build), seat) { withRoute(side, build, seat) } }

private fun CatanState.building() = laying(Build.ROAD) +
    settlementCorners(turn).map { corner -> Spot(Build.SETTLEMENT, Piles.corner(corner), turn) { withBuilding(corner) } } +
    raising() +
    if (Build.SHIP in scenario.builds) laying(Build.SHIP) else emptyList()

/** A city in the place of any settlement of the mover's, or whatever else it becomes. */
internal fun CatanState.raising() = cityCorners.map { corner -> Spot(scenario.city, Piles.corner(corner), turn) { withCity(corner) } }

/** The one piece the mover must place while that is all it may do, which lies apart from its supply, for it to be picked already as a supply's never is. */
internal fun CatanState.placing(seat: Seat): Build? = if (seat == turn && phase !is Seconding && (phase is Phase.Placing || phase is Phase.Harboring || phase is Phase.RoadBuilding || phase is Phase.Aside)) spots.map { it.build }.distinct().singleOrNull() else null

/** The [pile] that a player takes the pieces from that it puts on the board, and each of those in it with whose it is. */
internal class Tray(val pile: PileId, val pieces: List<Pair<Seat, Build>>) {
    /** How any of its pieces of a [build] would lie on the board as whoever's they are, each by its place in the pile. */
    fun lying(build: Build, look: (Seat) -> Token) = pieces.withIndex().filter { it.value.second == build }.associate { (at, its) -> at to look(its.first) }
}

/** The mover's own supply, but for the one piece it must place, or those that it may for the neutral colors. */
internal fun CatanState.openTray(): Tray =
    if (phase is Seconding) Tray(Piles.neutral(turn), spots.map { it.seat to it.build }.distinct()) else placing(turn)?.let { Tray(Piles.placing(turn), listOf(spots.first().seat to it)) } ?: supplies(turn)

internal fun CatanState.supplies(seat: Seat) = Tray(Piles.supply(seat), scenario.builds.map { seat to it })

/** A piece of [seat]'s goes there. */
internal fun CatanState.supplied(build: Build, to: PileId, seat: Seat = turn) = Move.Play(tray.pile, listOf(tray.pieces.indexOf(seat to build)), to)

private fun CatanState.put(those: List<Spot>): List<Choice<CatanState>> =
    those.map { spot -> supplied(spot.build, spot.to, spot.seat).then { spot.effect().let { if (spot.seat == turn) it.reached(this).seconding(this, spot.build) else it } } }

internal fun CatanState.affords(cost: List<Resource>) = cost.without(hand(turn) + given).isEmpty()

internal fun CatanState.faces(count: Int): Pair<CatanState, List<Int>> {
    val random = Random(seed)
    val faces = List(count) { Die.faces.random(random) }

    return copy(seed = random.nextLong()) to faces
}

/** With [count] dice rolled on the table. */
internal fun CatanState.thrown(count: Int) = faces(count).let { (now, faces) -> now.copy(dice = faces, rolls = rolls + 1) }

/** With the mover's die rolled for [what], which [then] sees to. */
internal fun CatanState.thrownFor(what: String, then: Phase) = thrown(1).run { copy(phase = then, notice = Notice("rolls ${dice.single()} for $what", turn)) }

private fun CatanState.rolledOff(phase: Phase.Opening, seat: Seat): CatanState {
    val (now, faces) = faces(2)

    return now.copy(phase = phase.copy(rolling = phase.rolling - seat, faces = phase.faces.with(seat, faces), times = phase.times.with(seat, phase.times[seat.index] + 1)))
}

/** Whoever rolled the highest starts, by placing their first settlement where nothing is built yet, or else those tied for it roll again. */
internal fun CatanState.openingDecided(phase: Phase.Opening): CatanState {
    val best = phase.round.maxOf { phase.faces[it.index].sum() }
    val top = phase.round.filterTo(mutableSetOf()) { phase.faces[it.index].sum() == best }
    val first = top.singleOrNull() ?: return copy(phase = phase.copy(round = top, rolling = top), notice = Notice("A tie for the highest roll: roll again"))

    val now = copy(notice = Notice("rolls the highest and starts", first))

    // Unless the map has what everyone starts with
    return if (built(first, isCity = false).size < scenario.settlements) own.founding(now, first) else now.copy(turn = first, phase = Phase.Playing)
}

/**
 * Each seat in turn places a harbor while there are any to, now the [next], and then from the [first] on a settlement with a road or a ship, and again back
 * the other way, and so on, as often as there are any to.
 */
internal fun CatanState.settingUp(first: Seat, next: Seat): CatanState {
    val there = inTurnFrom(first)
    val placing = Phase.Placing(first, later = List(scenario.settlements) { if (it % 2 == 0) there else there.reversed() }.flatten().drop(1))
    val harbors = island.unplaced.ifEmpty { return copy(turn = first, phase = placing) }

    return copy(turn = next, island = island.copy(unplaced = harbors.drop(1)), phase = Phase.Harboring(harbors.first(), then = placing))
}

/** Where the mover may put a harbor: anywhere that is open on the coast while everyone sets up, and after that only by a building of its own. */
internal val CatanState.harborSides: List<Side> get() = if (isSetUp) island.openCoast.filter { it.ends.any(::isOwn) } else island.openCoast

private fun CatanState.harboring(phase: Phase.Harboring) = harborSides.map { side -> aiming(Build.HARBOR, Piles.harbor(side)) { harbored(phase, side) } }

private fun CatanState.harbored(phase: Phase.Harboring, side: Side): CatanState {
    val now = copy(island = island.copy(harbors = island.harbors + (side to phase.harbor)), phase = phase.then, notice = Notice("places a harbor", turn))

    return if (phase.then is Phase.Placing) now.settingUp(phase.then.first, next = turn.after(seats.size)) else now.pressingOn()
}

/** A first tap on a corner or a coast only aims there, as most are open, and a second on the same one places the piece. */
internal fun CatanState.aiming(build: Build, to: PileId, seat: Seat = turn, placed: CatanState.() -> CatanState) = Spot(build, to, seat) { if (to == aimed) copy(aimed = null).placed() else copy(aimed = to) }

private fun CatanState.placing(phase: Phase.Placing): List<Spot> {
    val build = if (scenario.startsWithCity && turn !in phase.later) Build.CITY else Build.SETTLEMENT
    val settlement = phase.settlement ?: return startCorners.map { corner -> aiming(build, Piles.corner(corner)) { settled(phase, corner, build) } }

    val beside = island.sidesAt(settlement).flatMap { side -> scenario.routes.map { Piles.route(side, it) } }

    return scenario.routes.flatMap { laying(it) }.filter { it.to in beside }.map { spot -> spot.then { now, build -> now.placed(phase, build) } }
}

/** The last settlement of each seat, or city, earns a card of each hex around it. */
private fun CatanState.settled(phase: Phase.Placing, corner: Corner, build: Build): CatanState {
    val now = withBuilding(corner).run { if (build == Build.CITY) withCity(corner) else this }.copy(phase = phase.copy(settlement = corner), notice = Notice("places a ${build.title.lowercase()}", turn))

    return if (turn in phase.later) now else now.gaining(turn, island.yields(corner))
}

private fun CatanState.placed(phase: Phase.Placing, build: Build): CatanState {
    val now = copy(launched = emptySet(), notice = Notice("places a ${build.title.lowercase()}", turn))

    return phase.later.firstOrNull()?.let { now.copy(turn = it, phase = Phase.Placing(phase.first, phase.later.drop(1))) } ?: now.copy(turn = phase.first, phase = Phase.Playing)
}

/** What it reaches in the fog turns up, unless only ships do that, which is one hex at most, since those around the end it goes on from have already. */
internal fun CatanState.withRoute(side: Side, build: Build, seat: Seat = turn) = copy(
    routes = routes + (side to Laid(seat, build.laid)), launched = if (build == Build.SHIP) launched + side else launched,
    island = side.around.firstOrNull(island.fog::contains)?.takeIf { !own.isWary }?.let(island::explored) ?: island,
)

/** With what the mover's move since [before] came to, once it is paid for. */
private fun CatanState.reached(before: CatanState): CatanState = foundSince(before).run { own.reached(this, before) }

/** With what has turned up in the fog since [before] told, and a card for it if the bank has one, or for gold any card. */
private fun CatanState.foundSince(before: CatanState): CatanState {
    val found = (before.island.fog - island.fog).firstOrNull()?.let(island.terrain::getValue) ?: return this
    val told = telling("finds ${found.title.lowercase()}")

    return if (found == Terrain.GOLD) told.mining(Phase.Mining(mapOf(before.turn to 1), phase)) else told.gaining(before.turn, listOfNotNull(found.resource?.takeIf { bank(it) > 0 }))
}

/** A seat's first settlement in an area earns it chits, but not one it starts from. */
internal fun CatanState.withBuilding(corner: Corner): CatanState {
    val area = island.areas.firstOrNull { area -> corner.hexes.any(area::contains) }
    val isFirst = isSetUp && area != null && buildings.none { (at, building) -> building.seat == turn && at.hexes.any(area::contains) }

    return copy(buildings = buildings + (corner to Building(turn, chits = if (isFirst) scenario.reward else 0))).earning(corner)
}

internal fun CatanState.withCity(corner: Corner) = copy(buildings = buildings + (corner to buildings.getValue(corner).copy(isCity = true, isToppled = false)))

/** What a turn starts with: a roll, or a card in its place. */
internal val CatanState.start: Move get() = if (events == null) Move.Roll(Piles.dice) else Move.Flip(Piles.events, Piles.turned)

internal fun CatanState.rolled() = starting().cast()

/** Once the mover has rolled, or one of two players twice. */
internal fun CatanState.starting() = copy(hasRolled = duel == null || duel.earlier != null)

/** What the lands go by, as often as it takes, which of two rolls is never the same twice. */
internal fun CatanState.cast(does: String = "rolls") = if (events == null) generateSequence(thrown(own.dice)) { it.thrown(own.dice) }.first { it.roll != duel?.earlier }.lying(does) else turningOver()

/** Once the dice show what they do, and no card. */
internal fun CatanState.lying(does: String = "rolls") = copy(events = events?.copy(open = null), phase = Phase.Rolled).run { copy(notice = Notice("$does $roll", turn)) }

/**
 * Once the dice lie still, every hex with their number pays a card to each settlement around it and two to each city, or as many as an event has it, but the one the robber is on and any that is conquered. Where the
 * bank is short of a kind, nobody gets it, unless only one seat is owed it, which gets what is left. Gold pays any, once the rest is paid. On a 7, the
 * robber moves instead.
 */
internal fun CatanState.produced(): CatanState {
    val now = copy(duel = duel?.copy(earlier = roll))
    if (roll == 7) {
        val owed = seats.filter { hand(it).cards.size > own.safe(this, it) }.associateWith { hand(it).cards.size / 2 }

        return if (owed.isEmpty()) own.robbing(now) else now.copy(phase = Phase.Discarding(owed))
    }

    val owed = (island.numbers.entries + island.also.entries).filter { (hex, number) -> number == roll && hex != robber && hex !in own.conquered }.flatMap { (hex) ->
        hex.corners.mapNotNull(buildings::get).flatMap { building -> own.yields(building, island.terrain.getValue(hex)).take(events?.event?.most ?: 2).mapNotNull { building.seat.takeIf(seats::contains)?.to(it) } }
    }.groupBy({ it.second }, { it.first })
    val paid = owed.flatMap { (resource, each) -> if (resource == null || each.size > bank(resource) && each.distinct().size > 1) emptyList() else each.take(bank(resource)).map { it to resource } }

    return paid.fold(now) { state, (seat, resource) -> state.gaining(seat, listOf(resource)) }.mining(Phase.Mining(owed[null].orEmpty().groupingBy { it }.eachCount()))
}

/** On to what is [due] while anyone is owed a card and the bank has any, and then what that came in the midst of goes on, or else play. */
internal fun CatanState.mining(due: Phase.Mining) = copy(phase = if (due.owed.isEmpty() || Resource.RAW.none { bank(it) > 0 }) due.then ?: Phase.Playing else due).pressingOn()

/** A resource of their choice for each of [those], and then what goes on. */
internal fun CatanState.rewarding(those: Collection<Seat>, why: String) = mining(Phase.Mining(those.associateWith { 1 }, then = phase, why))

/** Whose choice it is, for the last card of a kind to go to nobody by being quicker. */
internal fun CatanState.miner(phase: Phase.Mining) = fromRoller.first { it in phase.owed }

private fun CatanState.mined(phase: Phase.Mining, seat: Seat, resource: Resource) = gaining(seat, listOf(resource)).mining(phase.copy(owed = phase.owed.less(seat, 1)))

private fun CatanState.discarded(phase: Phase.Discarding, seat: Seat, positions: List<Int>) = settingOut(seat, positions.map(hand(seat)::get)).copy(phase = phase.copy(owed = phase.owed.less(seat, positions.size)))

/** Once [seat] owes so many fewer, and is no longer among them if that leaves none. */
internal fun Map<Seat, Int>.less(seat: Seat, count: Int) = (this + (seat to getValue(seat) - count)).filterValues { it > 0 }

/** The robber moves, or with the friendly robber and nowhere it may go, stays on a desert or goes to one by itself, or else stays where it is. */
internal fun CatanState.robbing(): CatanState =
    if ((robberTargets() + pirateTargets()).isNotEmpty()) {
        copy(phase = Phase.Robbing)
    } else {
        copy(robber = robber.takeIf { it in island.deserts } ?: island.home ?: robber).run { stealing(robber?.let(::builtBy).orEmpty()) }
    }

private fun CatanState.raided(hex: Hex) = copy(pirate = hex, notice = Notice("moves the pirate", turn)).stealing(sailedBy(hex), isPirate = true)

/** From whichever of [those] beside it has anything, but with the friendly robber not from anyone so poor. */
internal fun CatanState.stealing(those: List<Seat>, isPirate: Boolean = false) = takingFrom(those.filterNot(::isSpared), isPirate)

/** The mover takes something from whichever of [those] has anything. */
internal fun CatanState.takingFrom(those: List<Seat>, isPirate: Boolean = false): CatanState {
    val victims = those.filter { it != turn && loot(it, isPirate).isNotEmpty() }

    return when (victims.size) {
        0 -> past
        1 -> plundering(victims.single(), isPirate)
        else -> copy(phase = Phase.Stealing(victims.toSet(), isPirate, (phase as? Phase.Interim)?.then))
    }
}

/** What the mover may take from [victim]. */
private fun CatanState.loot(victim: Seat, isPirate: Boolean): List<Choice<CatanState>> =
    listOfNotNull(Say.card.then { stole(victim) }.takeIf { hand(victim).cards.isNotEmpty() }, if (isPirate) own.loot(this, victim) else null)

/** At once where there is no choice. */
private fun CatanState.plundering(victim: Seat, isPirate: Boolean) = loot(victim, isPirate).singleOrNull()?.run { effect(move) } ?: copy(phase = Phase.Plundering(victim))

private fun CatanState.stole(victim: Seat) = robbedOf(victim).past.copy(notice = Notice("$STOLE ${victim.named}", turn))

/** With a card of [victim]'s for the mover, or for whoever else it goes [to], at random. */
internal fun CatanState.robbedOf(victim: Seat, to: Seat = turn): CatanState {
    val random = Random(seed)

    return giving(victim, listOf(hand(victim).cards.random(random)), to).copy(seed = random.nextLong())
}

/** One development card a turn, even before the roll, but not one bought this turn, nor a victory point card, which counts as it is. */
internal fun CatanState.cards(): List<Choice<CatanState>> = if (hasPlayed || onlyBuilds) emptyList() else heldBy(turn).dropLast(bought).withIndex().filter { (_, card) -> isPlayable(card) }.map { (at, card) ->
    Move.Play(Piles.held(turn), listOf(at), Piles.played(turn)).then { playing(at, card) }
}

/** Road Building and Year of Plenty give only what they can, which may be nothing to give, and nobody builds in the midst of something else. */
private fun CatanState.isPlayable(card: Print) = when (card) {
    own.knight -> own.knighted(this) != null
    Print.MONOPOLY -> true
    Print.ROAD_BUILDING -> phase == Phase.Playing && freeRoads().hasRoads
    Print.YEAR_OF_PLENTY -> Resource.RAW.any { bank(it) > 0 }
    else -> own.unusual(this, card) != null
}

private fun CatanState.playing(at: Int, card: Print): CatanState {
    val now = withdrawn().parting(turn, at).copy(hasPlayed = true, notice = Notice("plays ${card.word}", turn))

    return when (card) {
        own.knight -> now.copy(knights = knights.with(turn, knights[turn.index] + 1)).let { own.knighted(it)!! }
        Print.ROAD_BUILDING -> now.freeRoads()
        Print.YEAR_OF_PLENTY -> now.copy(phase = Phase.YearOfPlenty(minOf(2, Resource.RAW.sumOf(::bank))))
        Print.MONOPOLY -> now.copy(phase = Phase.Monopoly)
        else -> own.unusual(now, card)!!
    }
}

/** For the mover to put two roads, or ships in place of any, or as many as it has left, of which the repair of one takes none. */
internal fun CatanState.freeRoads() = copy(phase = Phase.RoadBuilding(minOf(2, scenario.routes.sumOf { left(turn, it) } + if (damaged(turn) == null) 0 else 1)))

/** Whether the mover may put any of those. */
internal val CatanState.hasRoads get() = spots.isNotEmpty() || damaged(turn) != null

/** After one of the free roads or ships, as it is [told]. */
private fun CatanState.freed(told: String) = withLongestRoad().copy(phase = (phase as Phase.RoadBuilding).run { copy(left = left - 1) }, notice = Notice(told, turn)).pressingOn()

/** On to the next free road, or to play once there are no more or nowhere for one. */
internal fun CatanState.pressingOn() = if (phase is Phase.RoadBuilding && (phase.left == 0 || !hasRoads)) copy(phase = Phase.Playing) else this

private fun CatanState.tookFromBank(resource: Resource, left: Int) =
    gaining(turn, listOf(resource)).copy(phase = if (left > 1) Phase.YearOfPlenty(left - 1) else Phase.Playing)

/** With all cards of a [kind], or up to [most], from everyone else for the mover. */
internal fun CatanState.collecting(kind: Resource, most: Int = Int.MAX_VALUE) = others.fold(this) { state, seat -> state.giving(seat, hand(seat).filter(kind::equals).take(most)) }

private fun CatanState.monopolized(resource: Resource) = collecting(resource).copy(phase = Phase.Playing, notice = Notice("takes every ${resource.word.lowercase()}", turn))

private fun CatanState.sailing(): List<Choice<CatanState>> = sailings.flatMap { (from, places) -> places.map { to -> Move.Play(Piles.ship(from), listOf(0), Piles.ship(to)).then { sailed(from, to).reached(this) } } }

private fun CatanState.sailed(from: Side, to: Side) =
    withdrawn().copy(routes = routes - from, hasSailed = true).withRoute(to, Build.SHIP).withLongestRoad().copy(notice = Notice("moves a ship", turn))

private fun CatanState.buying() = if (affords(Build.DEVELOPMENT.cost) && deck.isNotEmpty()) listOf(Move.Flip(Piles.deck, Piles.held(turn)).then { bought() }) else emptyList()

/** Paid for with the cards it has set out back in hand. */
private fun CatanState.built(build: Build) = withdrawn().paid(build.cost).withLongestRoad().copy(notice = Notice(build.told, turn))

private const val REPAIRED = "repairs a road"

/** For what a road costs. */
private fun CatanState.repairs() = if (affords(Build.ROAD.cost)) repairing { withdrawn().paid(Build.ROAD.cost).copy(notice = Notice(REPAIRED, turn)) } else emptyList()

private fun CatanState.bought() = withdrawn().paid(Build.DEVELOPMENT.cost).let(own::bought)

/** To an offer, by whoever could take it, and by whoever it was put to, who may say no with nothing to give as well. */
private fun CatanState.answers(seat: Seat): List<Choice<CatanState>> = buildList {
    if (mayAccept(seat)) add(Say.deal(gives = trade.asked, gets = given).then { accepting(seat) })
    if (seat == trade.putTo) add(Say.no.then { declining(seat) })
}

/** Cards and coins set out and taken back, what is asked for from the bank's stacks, and the trade with the bank or, on its own turn, with anyone, whether or not they could take it. */
private fun CatanState.trading(): List<Choice<CatanState>> = if (onlyBuilds) emptyList() else buildList {
    val cards = hand(turn).cards
    val out = given.cards

    if (cards.isNotEmpty()) add(Move.Play(Piles.hand(turn), cards.indices.toList(), Piles.setOut(turn), most = cards.size).then { settingOut(turn, it.positions.map(cards::get)) })
    if (out.isNotEmpty()) add(Move.Play(Piles.setOut(turn), out.indices.toList(), Piles.hand(turn), most = out.size).then { takingBack(it.positions.map(out::get)) })
    if (Resource.GOLD in hand(turn)) add(Piles.gold(turn).touched.then { settingOut(turn, listOf(Resource.GOLD)) })
    if (Resource.GOLD in given) add(Piles.goldOut(turn).touched.then { takingBack(listOf(Resource.GOLD)) })
    scenario.kinds.mapTo(this) { resource -> Piles.stack(resource).touched.then { asking(resource) } }
    if (trade.asked.cards.isNotEmpty()) add(Piles.ask.touched.then { unasked() })
    if (Resource.GOLD in trade.asked) add(Piles.goldAsked.touched.then { unasked() })
    if (isMaritime) add(Say.bank.then { traded() })
    if (tradesWithAll && isOffered) seats.filter { it != turn && it != trade.putTo }.mapTo(this) { seat -> Move.Point(seat).then { puttingTo(seat) } }
}
