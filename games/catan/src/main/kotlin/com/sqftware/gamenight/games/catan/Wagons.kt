package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** How many points farther a card takes a wagon, once each time it is moved. */
private const val FARTHER = 2

/** What everyone starts with. */
private val PURSE = List(5) { Resource.GOLD }

/** What a wagon brings to where it is [wanted]. */
enum class Ware(val wanted: Terrain) {
    TOOLS(Terrain.QUARRY), SAND(Terrain.GLASSWORKS), MARBLE(Terrain.CASTLE), GLASS(Terrain.CASTLE);

    val word = name.lowercase()
}

/** What each trade hex has. */
internal val WARES = mapOf(Terrain.CASTLE to listOf(Ware.TOOLS, Ware.SAND), Terrain.QUARRY to listOf(Ware.MARBLE, Ware.SAND), Terrain.GLASSWORKS to listOf(Ware.GLASS, Ware.TOOLS))

/** A card of a baggage train: how many points it moves its wagon by, the least on a die that drives off a barbarian, and what it costs. */
enum class Train(val points: Int, val drives: Int, val cost: List<Resource>) {
    /** No die has that. */
    FIRST(4, 7, emptyList()),
    SECOND(5, 6, listOf(LUMBER, WOOL, ORE)),
    THIRD(6, 5, listOf(LUMBER, WOOL, ORE)),
    FOURTH(7, 4, listOf(LUMBER, LUMBER, WOOL, ORE)),
    FIFTH(7, 3, listOf(LUMBER, LUMBER, WOOL, ORE)),
    ;

    /** What it brings for a delivery. */
    val gold get() = ordinal + 1

    val next get() = entries.getOrNull(ordinal + 1)
}

/** A wagon [at] a corner or on a plaza, by the last card of its [train], with what it is to deliver, if it has a [load], and how often it has [delivered] any. */
data class Wagon(val at: Corner, val train: Train = Train.FIRST, val load: Ware? = null, val delivered: Int = 0)

/** Each trade hex as its [tiles] have it, what is left of the wares at each kind of those, the next first, the [barbarians] on the paths, and the wagon of each seat once it has a city. */
data class Wagons(private val tiles: Map<Hex, Token>, val stocks: Map<Terrain, List<Ware>>, val barbarians: Set<Side>, val wagons: Map<Seat, Wagon> = emptyMap()) : Own {
    override val knight get() = Print.PATROL

    override fun tile(hex: Hex) = tiles[hex]

    /** One for each delivery, and for the last card of its train. */
    override fun points(state: CatanState, seat: Seat) = wagons[seat]?.run { delivered + if (train.next == null) 1 else 0 } ?: 0

    override fun lasting(seat: Seat) = listOfNotNull(wagons[seat]?.train?.card)

    /** A seat's wagon starts at the city that it places. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val city = state.built(before.turn, isCity = true).keys.singleOrNull()?.takeIf { before.turn !in wagons } ?: return state

        return state.hauling(before.turn, Wagon(city))
    }

    /** What no land has is rolled again, or another card is turned over. */
    override fun unfolded(state: CatanState) = with(state) {
        when {
            phase is Charging -> charged(phase)
            roll == 7 || roll in island.numbers.values -> produced()
            else -> cast("rolls again:")
        }
    }

    override fun robbing(state: CatanState) = state.copy(phase = Shifting(then = state.phase as? Hauling))

    override fun tokens(state: CatanState, corner: Corner) = if (corner.hexes.any(tiles::contains)) 1 else 0

    override fun banishing(state: CatanState) = Say.lure.then { state.copy(phase = Shifting(isLured = true)) }

    /** The wagon goes once more, for all its points. */
    override fun unusual(state: CatanState, card: Print) = (state.phase as? Hauling)?.takeIf { card == Print.SWIFT_JOURNEY && it.left < state.wagon.train.points }?.let { state.copy(phase = state.setOff().copy(tried = it.tried, card = card)) }

    /** Whether or not the mover has the grain for it, which would tell everyone that it does. */
    override fun reach(state: CatanState): Set<PileId> = with(state) {
        when (phase) {
            is Hauling -> ways(phase, isFed = true).keys.mapTo(mutableSetOf(), Piles::stop)
            is Shifting -> phase.open(this).mapTo(mutableSetOf(), Piles::path)
            else -> emptySet()
        }
    }

    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (!hasRolled) return emptyList()

        val next = wagon.train.next?.takeIf { affords(it.cost) }

        listOfNotNull(next?.let { train -> Move.Flip(Piles.train(turn), Piles.played(turn)).then { upgraded(train) } }, if (onlyBuilds) null else Say.drive.then { withdrawn().copy(phase = setOff()) })
    }
}

internal val CatanState.wagoning get() = own as Wagons

internal fun CatanState.carted(change: Wagons.() -> Wagons) = copy(own = wagoning.change())

/** The mover's. */
private val CatanState.wagon get() = wagoning.wagons.getValue(turn)

/** With the wagon of [seat] as it is [now]. */
internal fun CatanState.hauling(seat: Seat, now: Wagon) = carted { copy(wagons = wagons + (seat to now)) }

private fun CatanState.upgraded(train: Train) = withdrawn().paid(train.cost).hauling(turn, wagon.copy(train = train)).copy(notice = Notice("adds to the baggage train", turn))

/**
 * The mover has traded and built, and moves its wagon, by as many points as it has [left] and more for a card, unless it [isFed] already. It has [tried] to
 * drive off the barbarians on these paths. On a plaza, it is done with both. It may go for the second time, by a [card]. So much of its gold went for the roads
 * of [neutral] colors.
 */
internal data class Hauling(val left: Int, val isFed: Boolean = false, val tried: Set<Side> = emptySet(), override val card: Print? = null, val neutral: Int = 0) : Phase.Aside, Phase.Progress {
    /** By how many points it may move yet, for whoever [hasGrain] or would have it. */
    fun most(hasGrain: Boolean) = left + if (hasGrain && !isFed) FARTHER else 0

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state.copy(phase = this)) {
        val from = Piles.stop(wagon.at)
        val at = listOf(wagoning.standing(wagon.at).indexOf(seat))

        ways(this@Hauling).map { (to, way) -> Move.Play(from, at, Piles.stop(to)).then { hauled(to, way) } } +
            charges(this@Hauling).map { side -> Piles.path(side).touched.then { charging(side) } } +
            cards() + endTurn.then { turnOver() }
    }

    override fun ask(state: CatanState, seat: Seat) = when {
        left > 0 -> "Move your wagon: $left ${if (left == 1) "point" else "points"} left"
        isFed -> "Your wagon is done"
        else -> "$FARTHER more points cost a grain"
    }
}

private fun CatanState.setOff() = Hauling(wagon.train.points)

/** The seats whose wagons are at a corner, as they came there, so that one is seen last at once as it joins others. */
internal fun Wagons.standing(corner: Corner) = wagons.filterValues { it.at == corner }.keys.toList()

/** What a step along [side] takes, on a damaged road as much as on none, once no barbarian is there where that [isClear]. */
internal fun CatanState.step(side: Side, isClear: Boolean = side !in wagoning.barbarians) =
    Way((if (routes[side]?.isDamaged == false) 1 else 2) + (if (isClear) 0 else 2), listOfNotNull(routes[side]?.seat?.takeIf { it != turn }))

/**
 * The way to each corner that the mover's wagon can come to, and no farther than a plaza: without a grain if that will do, then for the least gold, and then by the fewest
 * points. Whoever would rather go another way goes there corner by corner.
 */
private fun CatanState.ways(haul: Hauling, isFed: Boolean = affords(FODDER)): Map<Corner, Way> {
    val start = wagon.at
    val all = waysFrom(start, haul.most(isFed), gold(turn)) { at -> if (at.isPlaza && at != start) emptyList() else island.sidesAt(at).map { it.other(at) to step(it) } }

    return all.mapValues { (_, ways) -> ways.minWith(compareBy({ it.points > haul.left }, { it.tolls.size }, { it.points })) }
}

private fun CatanState.hauled(to: Corner, way: Way): CatanState {
    val haul = phase as Hauling
    val isFeeding = way.points > haul.left
    val next = if (to.isPlaza) haul.copy(left = 0, isFed = true) else haul.copy(left = haul.most(isFeeding) - way.points, isFed = haul.isFed || isFeeding)
    val (neutral, played) = way.tolls.partition(neutrals::contains)
    // Every other gold for those goes to the opponent, by all that the wagon has come
    val shared = List((haul.neutral + neutral.size) / 2 - haul.neutral / 2) { others.single() }
    val banked = neutral.size - shared.size
    val paid = (played + shared).fold(if (isFeeding) paid(FODDER) else this) { state, seat -> state.giving(turn, listOf(Resource.GOLD), to = seat) }.paid(List(banked) { Resource.GOLD })
    val pays = ((played + shared).groupingBy { it.named }.eachCount() + mapOf("the bank" to banked).filterValues { it > 0 }).map { (seat, count) -> "$seat $count gold" }.let { if (it.isEmpty()) emptyList() else listOf("pays ${it.listed()}") }
    val now = paid.carted { copy(wagons = wagons - turn + (turn to wagon.copy(at = to))) }.copy(phase = next.copy(neutral = haul.neutral + neutral.size), notice = Notice((listOf("moves a wagon") + pays).listed(), turn))

    return if (to.isPlaza) now.arrived(pays) else now
}

/** On a plaza, the wagon delivers what is wanted there, for a point and gold, and then takes the next ware from there, unless it has yet to deliver another. It is [told] what else it did. */
private fun CatanState.arrived(told: List<String>): CatanState {
    val terrain = island.terrain.getValue(wagon.at.hexes.single())
    val load = wagon.load
    if (load != null && load.wanted != terrain) return this

    val wares = wagoning.stocks.getValue(terrain)
    val next = wares.firstOrNull()
    val does = listOfNotNull(load?.let { "delivers ${it.word} for ${wagon.train.gold} gold" }, if (next == null) "finds nothing to load" else "loads ${next.word}")

    return carted { copy(stocks = stocks + (terrain to wares.drop(1))) }
        .hauling(turn, wagon.copy(load = next, delivered = wagon.delivered + if (load == null) 0 else 1))
        .gaining(turn, List(if (load == null) 0 else wagon.train.gold) { Resource.GOLD })
        .copy(notice = Notice((told + does).listed(), turn))
}

/** The barbarians beside the mover's wagon that it may roll for, once a turn each, where it can then take their path, as it has to. */
private fun CatanState.charges(haul: Hauling): List<Side> = if (wagon.train.drives > 6) emptyList() else island.sidesAt(wagon.at).filter { side ->
    val (points, tolls) = step(side, isClear = true)

    side in wagoning.barbarians && side !in haul.tried && points <= haul.most(affords(FODDER)) && tolls.size <= gold(turn)
}

/** A die is rolled for the barbarian on this path, in the midst of moving a wagon. */
internal data class Charging(val at: Side, override val then: Hauling) : Phase.Unfolding, Phase.Interim

private fun CatanState.charging(side: Side) = (phase as Hauling).let { haul -> thrown(1).run { copy(phase = Charging(side, haul.copy(tried = haul.tried + side)), notice = Notice("rolls ${dice.single()} for a barbarian", turn)) } }

private fun CatanState.charged(charge: Charging) =
    if (dice.single() >= wagon.train.drives) copy(phase = Shifting(charge.at, charge.then), notice = Notice("drives off a barbarian", turn)) else copy(phase = charge.then, notice = Notice("The barbarian stays"))

/** The mover has any barbarian go to another path, after a 7 or by a knight, or the one it has [driven] off, whose path its wagon takes at once, or where it [isLured] by trade tokens only to one with no road. */
internal data class Shifting(val driven: Side? = null, override val then: Hauling? = null, val isLured: Boolean = false) : Phase.Aside {
    fun open(state: CatanState) = state.island.sides - state.wagoning.barbarians - if (isLured) state.routes.keys else emptySet()

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val open = open(this)

        (if (driven == null) wagoning.barbarians else setOf(driven)).flatMap { from ->
            open.map { to -> Move.Play(Piles.path(from), listOf(0), Piles.path(to)).then { shifted(from, to).run { if (driven == null) plundered(to) else hauled(driven.other(wagon.at), step(driven)) } } }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = if (isLured) "Move a barbarian to a path without a road" else if (driven == null) "Move a barbarian to another path" else "Move the barbarian to another path"
}

/** One that the mover has rolled for is still that one where it goes. */
private fun CatanState.shifted(from: Side, to: Side) = copy(
    own = wagoning.copy(barbarians = wagoning.barbarians - from + to),
    phase = (phase as? Hauling)?.run { if (from in tried) copy(tried = tried - from + to) else this } ?: phase,
    notice = Notice("moves a barbarian", turn),
)

/** Whoever's road is there loses a card to the mover. */
private fun CatanState.plundered(side: Side): CatanState {
    val owner = routes[side]?.seat?.takeIf { it in others && hand(it).cards.isNotEmpty() } ?: return this

    return robbedOf(owner).telling("$STOLE ${owner.named}")
}

/** Its development cards, for so many [players]. */
internal fun errands(players: Int): List<Print> {
    val (knights, others) = if (players > 4) 22 to 6 else 16 to 3

    return List(knights) { Print.PATROL } + listOf(Print.ROAD_BUILDING, Print.SWIFT_JOURNEY).flatMap { card -> List(others) { card } } + CRAFTS
}

/** The island of a [layout] with its trade hexes on a [map] and these [barbarians], each on a side of a hex, where they always are, and the lands at random. Where the map has no numbers, they are laid as in any game, but for the 2 and the 12. All the corners of a trade hex in capitals have a path to its plaza, and of the others those with other land beside them. There are so many of each kind of [wares] at each of those. */
internal class Highways(private val layout: Layout, private val map: String, private val barbarians: String, private val wares: Int) : Waters {
    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island = with(layout) {
        val printed = printed(map.lowercase(), first.harbors.values.shuffled(random))
        val lands = printed.terrain.filterValues { it.isNumbered }
        val terrain = printed.terrain + lands.keys.zip(lands.values.shuffled(random))
        val open = land.zip(map.split(' ')).filter { (_, letter) -> letter[0].isUpperCase() }.map { it.first }
        val plazas = terrain.filterValues(WARES::contains).keys.associateWith { hex -> hex.corners.filter { corner -> hex in open || corner.hexes.count(land::contains) > 1 } }

        printed.copy(terrain = terrain, numbers = printed.numbers.ifEmpty { dealt(random, shuffled = false, terrain, letters - setOf(2, 12)).numbers }, plazas = plazas)
    }

    override fun begun(state: CatanState): CatanState {
        val random = Random(state.seed)
        val stocks = WARES.mapValues { (_, kinds) -> kinds.flatMap { ware -> List(wares) { ware } }.shuffled(random) }

        return state.copy(seed = random.nextLong(), hands = state.hands.map { it + PURSE }, own = Wagons(state.island.plazas.mapValues { (hex) -> marketToken(state.island, hex) }, stocks, layout.land.at(barbarians, Hex::sides).toSet()))
    }
}

/** The map for 5 and 6 players, whose numbers always lie the same, larger than that of any other game. */
internal const val TRADE_MAP = "q f6 f10 K f4 d f3 f12 p8 p3 p5 p10 p5 p9 g11 K g8 g12 C g2 g6 Q g11 h9 h4 h9 h5 h3 m6 m2 m11 d m4 Q m10 f8 k"

internal val TRADE_LAYOUT by lazy {
    Layout(
        rows = listOf(4, 5, 6, 7, 6, 5, 4), letters = emptyList(), hexes = TRADE_MAP.lowercase(),
        harbors = listOf(
            Triple(1, 5, ORE), Triple(3, 0, null), Triple(8, 1, WOOL), Triple(27, 1, null), Triple(35, 2, LUMBER), Triple(33, 2, WOOL),
            Triple(33, 3, null), Triple(28, 4, Resource.BRICK), Triple(15, 4, null), Triple(9, 5, Resource.GRAIN), Triple(0, 4, null),
        ),
        starts = emptyMap(),
    )
}
