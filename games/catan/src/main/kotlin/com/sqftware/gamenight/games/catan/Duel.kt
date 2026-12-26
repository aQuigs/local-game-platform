package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** How many colors there are with two players that nobody plays, whose pieces both put on the board. */
private const val NEUTRALS = 2

/** All the trade tokens there are, and how many each starts with. */
private const val TOKENS = 20
private const val STARTING_TOKENS = 5
private const val FOR_THE_DESERT = 2
private const val FOR_THE_COAST = 1
internal const val FOR_A_KNIGHT = 2

/**
 * What only two players have: the trade [tokens] of each, but where there is something else to spend, and what the mover has done of its turn: what its first
 * roll of two [earlier] came to, and whether it [hasActed] for tokens or [hasParted] with a knight for some, each of which it may once.
 */
@Serializable
data class Duel(val tokens: List<Int> = List(2) { STARTING_TOKENS }, val earlier: Int? = null, val hasActed: Boolean = false, val hasParted: Boolean = false) {
    /** With so many [more] for [seat], as far as any are left, or fewer. */
    internal fun paying(seat: Seat, more: Int) = if (tokens.isEmpty()) this else copy(tokens = tokens.with(seat, tokens[seat.index] + minOf(more, TOKENS - tokens.sum())))

    internal val over get() = Duel(tokens)
}

/** How many colors have pieces on the board, for which its map is. */
internal fun crowd(players: Int) = if (players == 2) players + NEUTRALS else players

/** The colors with pieces on the board that nobody plays, past the seats at the table. */
internal val CatanState.neutrals get() = (hands.size until colors.size).map(::Seat)

/** What [seat] is called, which is its color where nobody plays it. */
internal fun CatanState.called(seat: Seat) = if (seat in neutrals) color(seat).title else seat.named

/** Such as "a knight of Ann", or "a white knight". */
internal fun CatanState.oneOf(piece: String, seat: Seat) = if (seat in neutrals) color(seat).title.lowercase().let { "${if (it == "orange") "an" else "a"} $it $piece" } else "a $piece of ${seat.named}"

/** With a settlement of each neutral color where the book has them, or on a map with sea inland as far apart as there is room for. */
internal fun CatanState.withNeutrals(): CatanState {
    val corners = if (island.seaways.isEmpty()) listOf(Corner(0, -4), Corner(0, 4)) else startCorners.run { farthest(filter(island::isInland)) ?: farthest(this)!! }

    return copy(buildings = buildings + corners.zip(neutrals).associate { (corner, seat) -> corner to Building(seat) })
}

/** The two of [corners] with the most between them, if that is more than one side. */
private fun farthest(corners: List<Corner>): List<Corner>? {
    fun away(pair: List<Corner>) = pair.let { (one, two) -> 3 * (one.x - two.x) * (one.x - two.x) + (one.y - two.y) * (one.y - two.y) }

    return corners.flatMap { one -> corners.map { listOf(one, it) } }.maxByOrNull(::away)?.takeIf { away(it) > 4 }
}

/** With the tokens for a settlement or a starting city of the mover's on this [corner], by the desert and on the coast. */
internal fun CatanState.earning(corner: Corner): CatanState {
    if (duel == null) return this

    return copy(duel = duel.paying(turn, own.tokens(this, corner) + (if (corner.hexes.any(island.deserts::contains)) FOR_THE_DESERT else 0) + if (island.isInland(corner)) 0 else FOR_THE_COAST))
}

/** On to the same for a neutral color as the mover has just [built] since [before], if it has anywhere to put that, but not for a road that it has only moved. */
internal fun CatanState.seconding(before: CatanState, built: Build): CatanState =
    if (duel == null || !before.isSetUp || before.phase == Relaying) this else copy(phase = Seconding(built, then = phase)).takeIf { it.spots.isNotEmpty() } ?: this

/** Where the rules let a neutral color have what the mover has [built], or else a road. A settlement of theirs earns nothing. */
private fun CatanState.seconds(built: Build): List<Spot> {
    fun those(places: (Seat) -> List<Spot>) = neutrals.flatMap { inStock(places(it), it) }
    fun roads() = those { laying(Build.ROAD, it) }

    return when (built) {
        Build.ROAD -> roads()
        Build.SHIP, Build.BRIDGE -> those { laying(built, it) }.ifEmpty(::roads)
        Build.SETTLEMENT -> those { seat -> settlementCorners(seat).map { corner -> Spot(built, Piles.corner(corner), seat) { copy(buildings = buildings + (corner to Building(seat))) } } }.ifEmpty(::roads)
        Build.KNIGHT -> those { own.seconds(this, it, built) }.ifEmpty(::roads)
        else -> those { own.seconds(this, it, built) }
    }
}

/** The mover puts what it has [built] on the board for a neutral color as well, before [then] goes on. */
@Serializable
internal data class Seconding(val built: Build, override val then: Phase) : Phase.Aside {
    override fun spots(state: CatanState) = state.seconds(built).map { spot ->
        spot.then { now, build -> now.withLongestRoad().copy(notice = Notice("${build.told} for ${now.color(spot.seat).title.lowercase()}", now.turn)).pressingOn().run { own.seconded(this, build) } }
    }

    override fun ask(state: CatanState, seat: Seat) = when (val build = state.tray.pieces.first().second) {
        Build.STRONG_KNIGHT -> "Make a knight of another color strong too"
        Build.RIDER -> "Place a knight that you both move"
        else -> "Place a ${build.title.lowercase()} for another color too"
    }
}

/** How many tokens an action takes: one more for whoever is ahead by the points that all can see. */
private val CatanState.price get() = if (isBehind(turn.other)) 2 else 1

/** Whether [seat] is one of two, and has fewer points that all can see. */
internal fun CatanState.isBehind(seat: Seat) = duel != null && publicPoints(seat) < publicPoints(seat.other)

/** The way to all that tokens are good for, before the roll as after it. */
internal fun CatanState.bargaining(): List<Choice<CatanState>> = if (duel?.tokens.isNullOrEmpty() || bargains().isEmpty()) emptyList() else listOf(Piles.tokens(turn).touched.then { withdrawn().copy(phase = Bargaining) })

private fun CatanState.bargains() = actions() + partings()

/** What tokens pay for, once a turn. A forced trade is there while the opponent has any card, as nobody knows of what kind. */
private fun CatanState.actions(): List<Choice<CatanState>> = duel!!.run {
    val times = tokens[turn.index] / price
    if (hasActed || times == 0) return emptyList()

    val isAny = hand(turn.other).cards.isNotEmpty()

    return listOfNotNull(
        Say.force.then { acted(price).forcing(any = false) }.takeIf { isAny },
        Say.forceAny.then { acted(2 * price).forcing(any = true) }.takeIf { isAny && scenario.hasCommodities && times > 1 },
        own.banishing(acted(price)),
    )
}

private fun CatanState.partings() = if (duel!!.hasParted) emptyList() else own.partings(this)

/** The mover chooses what to do for its tokens, or thinks better of it. */
@Serializable
internal data object Bargaining : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { bargains() + Say.back.then { this } }

    override fun ask(state: CatanState, seat: Seat) = with(state) {
        val moves = bargains().map { it.move }
        val spends = "spend ${if (price == 1) "a token" else "$price tokens"}" + if (Say.forceAny in moves) " (${2 * price} for any cards)" else ""
        val gets = if (Say.part in moves) "get $FOR_A_KNIGHT for a knight" else "touch a knight to give it up"

        listOfNotNull(spends.takeIf { actions().isNotEmpty() }, gets.takeIf { partings().isNotEmpty() }).joinToString(" or ").replaceFirstChar(Char::uppercase)
    }
}

private fun CatanState.acted(price: Int) = copy(duel = duel!!.paying(turn, -price).copy(hasActed = true))

/** Two cards of the opponent's at random, or the only one, for two of the mover's choice, of [any] kind or with no commodity among them, of which it may have none. */
private fun CatanState.forcing(any: Boolean): CatanState {
    val random = Random(seed)
    val taken = hand(turn.other).cards.filter { any || !it.isCommodity }.shuffled(random).take(2)
    val now = giving(turn.other, taken).copy(seed = random.nextLong())

    return if (taken.isEmpty()) now.copy(notice = Notice("finds no resources to trade for", turn)) else now.copy(phase = Compensating(any), notice = Notice("trades with ${turn.other.named} by force", turn))
}

/** The mover gives so many of its cards for those as are [left] to give, or all it has, of [any] kind or no commodity. */
@Serializable
internal data class Compensating(val any: Boolean, val left: Int = 2) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        listOf(
            Move.Play(Piles.hand(seat), those(this), Piles.hand(seat.other), most = due(this)).then { play ->
                val next = Compensating(any, left - play.positions.size)

                giving(seat, play.positions.map(hand(seat)::get), to = seat.other).run { if (next.due(this) == 0) this else copy(phase = next) }
            },
        )
    }

    override fun ask(state: CatanState, seat: Seat) = "Give ${seat.other.named} ${if (due(state) == 1) "a card" else "2 cards"}${if (any || !state.scenario.hasCommodities) "" else ", but no commodity"}"

    private fun those(state: CatanState) = state.hand(state.turn).run { indices.filter { this[it] != Resource.GOLD && (any || !this[it].isCommodity) } }

    private fun due(state: CatanState) = minOf(left, those(state).size)
}

/** With so many [tokens] for a knight that the mover has given up. */
internal fun CatanState.parted(tokens: Int) = copy(duel = duel!!.paying(turn, tokens).copy(hasParted = true), notice = Notice("gives up a knight", turn))
