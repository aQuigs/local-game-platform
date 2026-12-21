package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** The colors that nobody plays at a table of two, past its seats, whose pieces both players put on the board. */
private val NEUTRALS = listOf(Seat(2), Seat(3))

private const val STARTING_TOKENS = 5
private const val FOR_THE_DESERT = 2
private const val FOR_THE_COAST = 1
internal const val FOR_A_KNIGHT = 2

/**
 * What only two players have: the trade [tokens] of each, but where there is something else to spend, and what the mover has done of its turn: what its first
 * roll of two [earlier] came to, and whether it [hasActed] for tokens or [hasParted] with a knight for some, each of which it may once.
 */
data class Duel(val tokens: List<Int> = List(2) { STARTING_TOKENS }, val earlier: Int? = null, val hasActed: Boolean = false, val hasParted: Boolean = false) {
    /** With so many [more] for [seat], or fewer. */
    internal fun paying(seat: Seat, more: Int) = if (tokens.isEmpty()) this else copy(tokens = tokens.with(seat, tokens[seat.index] + more))

    internal val over get() = Duel(tokens)
}

/** How many colors have pieces on the board, for which its map is. */
internal fun crowd(players: Int) = if (players == 2) players + NEUTRALS.size else players

internal val CatanState.neutrals get() = if (duel == null) emptyList() else NEUTRALS

/** What [seat] is called, which is its color where nobody plays it. */
internal fun CatanState.called(seat: Seat) = if (seat in neutrals) color(seat).title else seat.named

/** Such as "a knight of Ann", or "a white knight". */
internal fun CatanState.oneOf(piece: String, seat: Seat) = if (seat in neutrals) color(seat).title.lowercase().let { "${if (it == "orange") "an" else "a"} $it $piece" } else "a $piece of ${seat.named}"

/** With a settlement of each neutral color where the book has them, or on a map with sea inland as far apart as there is room for. */
internal fun CatanState.withNeutrals(): CatanState {
    val corners = if (island.seaways.isEmpty()) listOf(Corner(0, -4), Corner(0, 4)) else startCorners.run { farthest(filter { it.hexes.all(island.land::contains) }) ?: farthest(this)!! }

    return copy(buildings = buildings + corners.zip(neutrals).associate { (corner, seat) -> corner to Building(seat) })
}

/** The two of [corners] with the most between them, if that is more than one side. */
private fun farthest(corners: List<Corner>): List<Corner>? {
    fun away(pair: List<Corner>) = pair.let { (one, two) -> 3 * (one.x - two.x) * (one.x - two.x) + (one.y - two.y) * (one.y - two.y) }

    return corners.flatMap { one -> corners.map { listOf(one, it) } }.maxByOrNull(::away)?.takeIf { away(it) > 4 }
}

/** With the tokens for a settlement or a starting city of [seat]'s on this [corner], by the desert and on the coast. */
internal fun CatanState.earning(seat: Seat, corner: Corner): CatanState {
    val earned = own.tokens(this, corner) + (if (corner.hexes.any(island.deserts::contains)) FOR_THE_DESERT else 0) + (if (corner.hexes.all(island.land::contains)) 0 else FOR_THE_COAST)

    return if (seat in neutrals) this else copy(duel = duel?.paying(seat, earned))
}

/** On to the same for a neutral color as the mover has just [built] since [before], if it has anywhere to put that, but not for a road that it has only moved. */
internal fun CatanState.seconding(before: CatanState, built: Build): CatanState =
    if (duel == null || !before.isSetUp || before.phase == Relaying || seconds(built).isEmpty()) this else copy(phase = Seconding(built, then = phase))

/** Where the rules let a neutral color have what the mover has [built], or else a road. Its knights are never made mighty, and it rides with only one. */
private fun CatanState.seconds(built: Build): List<Spot> {
    fun those(places: CatanState.(Seat) -> List<Spot>) = neutrals.flatMap { seat -> places(seat).filter { left(seat, it.build) > 0 } }
    fun roads() = those { laying(Build.ROAD, it) }

    return when (built) {
        Build.ROAD -> roads()
        Build.SHIP, Build.BRIDGE -> those { laying(built, it) }.ifEmpty(::roads)
        Build.SETTLEMENT -> those(CatanState::settling).ifEmpty(::roads)
        Build.KNIGHT -> those(CatanState::recruiting).ifEmpty(::roads)
        Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT -> those(CatanState::promoting)
        Build.RIDER -> if (invasion.riders.values.any { it.seat in neutrals }) emptyList() else mustering(invasion.gates, neutrals.first())
        else -> emptyList()
    }
}

/** The mover puts what it has [built] on the board for a neutral color as well, before [then] goes on. */
internal data class Seconding(val built: Build, override val then: Phase) : Phase.Aside {
    override fun spots(state: CatanState) = state.seconds(built).map { spot -> spot.then { now, build -> now.withLongestRoad().copy(notice = Notice("${build.told} for ${now.color(spot.seat).title.lowercase()}", now.turn)) } }

    override fun ask(state: CatanState, seat: Seat) = when (val build = state.seconds.first().second) {
        Build.STRONG_KNIGHT -> "Make a knight of another color strong too"
        Build.RIDER -> "Place a knight that you both move"
        else -> "Place a ${build.title.lowercase()} for another color too"
    }
}

/** The pieces that the mover may put on the board for the neutral colors, one of each. */
internal val CatanState.seconds: List<Pair<Seat, Build>> get() = if (phase is Seconding) spots.map { it.seat!! to it.build }.distinct() else emptyList()

/** How many tokens an action takes: one more for whoever is ahead by the points that all can see. */
private val CatanState.price get() = if (isBehind(others.single())) 2 else 1

/** Whether [seat] is one of two, and has fewer points that all can see. */
internal fun CatanState.isBehind(seat: Seat) = duel != null && publicPoints(seat) < publicPoints((seats - seat).single())

/** The way to all that tokens are good for, before the roll as after it. */
internal fun CatanState.bargaining(): List<Choice<CatanState>> = if (duel?.tokens.isNullOrEmpty() || bargains().isEmpty()) emptyList() else listOf(Piles.tokens(turn).touched.then { withdrawn().copy(phase = Bargaining) })

private fun CatanState.bargains(): List<Choice<CatanState>> = duel!!.run {
    val cards = hand(others.single()).cards
    val times = tokens[turn.index] / price
    val acts = if (hasActed || times == 0) emptyList() else listOfNotNull(
        Say.force.then { acted(price).forcing(any = false) }.takeIf { cards.any { !it.isCommodity } },
        Say.forceAny.then { acted(2 * price).forcing(any = true) }.takeIf { Resource.COMMODITIES.any(scenario.kinds::contains) && times > 1 && cards.isNotEmpty() },
        own.banishing(acted(price)),
    )

    acts + if (hasParted) emptyList() else own.partings(this@bargains)
}

/** The mover chooses what to do for its tokens, or thinks better of it. */
internal data object Bargaining : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { bargains() + Say.back.then { this } }

    override fun ask(state: CatanState, seat: Seat) = with(state) {
        val moves = bargains().map { it.move }
        val gives = if (duel!!.hasParted) emptyList() else own.partings(this)
        val spends = "spend ${if (price == 1) "a token" else "$price tokens"}" + if (Say.forceAny in moves) " (${2 * price} for any cards)" else ""
        val gets = if (own is Realm) "touch a knight to give it up" else "get $FOR_A_KNIGHT for a knight"

        listOfNotNull(spends.takeIf { moves.size > gives.size }, gets.takeIf { gives.isNotEmpty() }).joinToString(" or ").replaceFirstChar(Char::uppercase)
    }
}

private fun CatanState.acted(price: Int) = copy(duel = duel!!.paying(turn, -price).copy(hasActed = true))

/** Two cards of the opponent's at random, or the only one, for two of the mover's choice, of [any] kind or with no commodity among them. */
private fun CatanState.forcing(any: Boolean): CatanState {
    val random = Random(seed)
    val other = others.single()
    val taken = hand(other).cards.filter { any || !it.isCommodity }.shuffled(random).take(2)

    return giving(other, taken).copy(seed = random.nextLong(), phase = Compensating(any), notice = Notice("trades with ${other.named} by force", turn))
}

/** The mover gives two of its cards for those, or all it has, of [any] kind or no commodity. */
internal data class Compensating(val any: Boolean) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        listOf(Move.Play(Piles.hand(seat), those(state), Piles.hand(others.single()), most = due(state)).then { play -> giving(seat, play.positions.map(hand(seat)::get), to = others.single()) })
    }

    override fun ask(state: CatanState, seat: Seat) = "Give ${state.others.single().named} ${if (due(state) == 1) "a card" else "2 cards"}${if (any || state.own !is Realm) "" else ", but no commodity"}"

    private fun those(state: CatanState) = state.hand(state.turn).run { indices.filter { this[it] != Resource.GOLD && (any || !this[it].isCommodity) } }

    private fun due(state: CatanState) = minOf(2, those(state).size)
}

/** With so many [tokens] for a knight that the mover has given up. */
internal fun CatanState.parted(tokens: Int) = copy(duel = duel!!.paying(turn, tokens).copy(hasParted = true), notice = Notice("gives up a knight", turn))
