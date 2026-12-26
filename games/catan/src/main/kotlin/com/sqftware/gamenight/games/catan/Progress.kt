package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** How many progress cards a seat may hold for long. */
private const val MOST_HELD = 4

/** Those that lie open from the moment they are drawn, for a point each. */
private val LAID = setOf(Print.PRINTER, Print.CONSTITUTION)

/** What a progress card is for: whether it would do anything now, as far as its player can tell, and what comes of playing it. */
internal open class Use(val isAny: CatanState.() -> Boolean, val made: CatanState.() -> CatanState)

private val USES: Map<Print, Use> = SCIENCE + POLITICS + TRADE

/** The mover sees what another has in this [pile], which is held out to it as [Piles.heldOut], and takes from that. */
@Serializable
internal sealed interface Taking : Phase.Aside {
    val pile: PileId
}

/** What the card played last is for, which its player is in the midst of. */
private inline fun <reified T : Use> CatanState.inUse() = USES.getValue(realm.played.last()) as T

internal fun CatanState.isPlenty(seat: Seat) = heldBy(seat).size > MOST_HELD

/** The Alchemist before the roll, and any other after that, as many as the mover likes. */
internal fun CatanState.progress(): List<Choice<CatanState>> = if (onlyBuilds) emptyList() else heldBy(turn).withIndex()
    .filter { (_, card) -> (if (card == Print.ALCHEMIST) !hasRolled && duel?.earlier == null else hasRolled) && USES.getValue(card).isAny(this) }
    .map { (at, card) -> Move.Play(Piles.held(turn), listOf(at), Piles.played(turn)).then { using(at, card) } }

/** Played, it goes under its stack. */
private fun CatanState.using(at: Int, card: Print): CatanState {
    val now = withdrawn().without(turn, at).ruled { copy(played = played + card) }.copy(notice = Notice("plays ${card.word}", turn))

    return USES.getValue(card).made(now)
}

/** With the card at [at] of those that [seat] holds back under its stack. */
private fun CatanState.without(seat: Seat, at: Int): CatanState {
    val card = heldBy(seat)[at]
    val area = Area.of(card)

    return parting(seat, at).ruled { copy(decks = decks + (area to decks.getValue(area) + card)) }
}

/** With the next card of [area] for [seat], if there is any. */
internal fun CatanState.drawing(seat: Seat, area: Area): CatanState {
    val card = realm.decks.getValue(area).firstOrNull() ?: return this
    val now = ruled { copy(decks = decks + (area to decks.getValue(area).drop(1))) }

    return if (card in LAID) now.laying(card, seat) else now.copy(held = held.with(seat, heldBy(seat) + card))
}

/** Whether whoever has come to this [level] of an area draws as its gate opens with this number on the [red] die. */
internal fun drawsWith(level: Int, red: Int) = level > 0 && red <= level + 1

/** The gate of [area] opens, and whoever has come so far there that the red die is among their numbers draws, in turn from the roller. */
internal fun CatanState.opened(area: Area): CatanState {
    val drawing = fromRoller.filter { drawsWith(level(it, area), red = dice[1]) }.take(realm.decks.getValue(area).size)
    if (drawing.isEmpty()) return yielding()

    return drawing.fold(this) { state, seat -> state.drawing(seat, area) }
        .copy(phase = Yielding, notice = Notice("${if (drawing.size == 1) "draws" else "${drawing.named} draw"} a ${area.name.lowercase()} card", drawing.singleOrNull())).returning(drawing.toSet())
}

/** Before anything else, those of [seats] with too many cards put one back, but not whoever has a part of this turn to play them in. */
internal fun CatanState.returning(seats: Set<Seat>) = seats.filterTo(mutableSetOf()) { isPlenty(it) && it != roller && it != paired }.let { if (it.isEmpty()) this else copy(phase = Returning(it, then = phase)) }

/** Those [due] each put a progress card back, and where there is no more to come, the mover's part is over with that. */
@Serializable
internal data class Returning(override val due: Set<Seat>, override val then: Phase?) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        heldBy(seat).mapIndexed { at, card -> Move.Play(Piles.held(seat), listOf(at), Piles.deck(Area.of(card))).then { without(seat, at).returned(seat) } }
    }

    private fun CatanState.returned(seat: Seat) = when {
        isPlenty(seat) -> copy(phase = this@Returning)
        due.size > 1 -> copy(phase = this@Returning.copy(due = due - seat))
        then == null -> own.partOver(this)
        else -> this
    }

    override fun ask(state: CatanState, seat: Seat) = "Put a card back: you may keep 4"
}

/** A card played on one of [those], which a [touch] chooses if there are more. */
internal class On<T : Any>(val ask: String, val those: CatanState.() -> Collection<T>, val touch: (T) -> Move, val done: CatanState.(T) -> CatanState) :
    Use({ those().isNotEmpty() }, { those().singleOrNull()?.let { done(it) } ?: copy(phase = Choosing) }) {
    fun choices(state: CatanState): List<Choice<CatanState>> = with(state) { those().map { one -> touch(one).then { done(one) } } }
}

@Serializable
internal data object Choosing : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat) = state.inUse<On<*>>().choices(state)

    override fun ask(state: CatanState, seat: Seat) = state.inUse<On<*>>().ask
}

/** A piece goes to one of the [places] it may, for no more than this [cost], or at once if there is only one. */
internal class Placed(val ask: String, cost: List<Resource> = emptyList(), val places: CatanState.() -> List<Spot>) : Use(
    { affords(cost) && places().isNotEmpty() },
    { paid(cost).run { places().singleOrNull()?.effect() ?: copy(phase = Placing) } },
)

@Serializable
internal data object Placing : Phase.Aside {
    override fun spots(state: CatanState) = with(state) { inUse<Placed>().places(this) }

    override fun ask(state: CatanState, seat: Seat) = state.inUse<Placed>().ask
}
