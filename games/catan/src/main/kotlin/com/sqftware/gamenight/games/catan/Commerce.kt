package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** What each trade card is for. */
internal val TRADE = mapOf(
    Print.COMMERCIAL_HARBOR to Use({ hand(turn).any { !it.isCommodity } && isAnyoneHolding }) { bartering(others.filterTo(mutableSetOf()) { hand(it).isNotEmpty() }) },
    Print.MASTER_MERCHANT to Against("Choose whose cards to see", { others.filter { points(it) > points(turn) && hand(it).isNotEmpty() } }) { picking(it, left = 2) },
    Print.MERCHANT to Use({ true }) { copy(phase = Venturing) },
    Print.MERCHANT_FLEET to Named("Touch what to trade 2 for 1", Resource.entries, { true }) { kind -> ruled { copy(fleets = fleets + kind) }.copy(notice = Notice("trades ${kind.word.lowercase()} 2 for 1", turn)) },
    Print.RESOURCE_MONOPOLY to Named("Touch a resource to take from everyone", Resource.RAW, { isAnyoneHolding }) { taking(it, most = 2) },
    Print.TRADE_MONOPOLY to Named("Touch a commodity to take from everyone", Resource.COMMODITIES, { isAnyoneHolding }) { taking(it, most = 1) },
)

private val CatanState.isAnyoneHolding get() = others.any { hand(it).isNotEmpty() }

/** Up to [most] cards of a [kind] from everyone. */
private fun CatanState.taking(kind: Resource, most: Int): CatanState {
    val given = others.associateWith { seat -> hand(seat).filter(kind::equals).take(most) }
    val count = given.values.sumOf { it.size }

    return given.entries.fold(this) { state, (seat, cards) -> state.giving(seat, cards) }.copy(notice = Notice(if (count == 0) "finds no ${kind.word.lowercase()}" else "takes $count ${kind.word.lowercase()}", turn))
}

/** While there is a resource to give, and one of [left] to give it to. */
private fun CatanState.bartering(left: Set<Seat>) = copy(phase = if (left.isEmpty() || hand(turn).all { it.isCommodity }) Phase.Playing else Bartering(left))

/** The mover gives a resource to any of those [left] that it likes, for a commodity of their choice. */
internal data class Bartering(val left: Set<Seat>) : Using {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        left.flatMap { other ->
            hand(turn).withIndex().filter { !it.value.isCommodity }.map { (at, resource) -> Move.Play(Piles.hand(turn), listOf(at), Piles.hand(other)).then { offered(other, resource) } }
        } + Say.done.then { copy(phase = Phase.Playing) }
    }

    /** Back it comes from one with no commodity, and one with a single kind has no choice. */
    private fun CatanState.offered(other: Seat, resource: Resource): CatanState {
        val kinds = hand(other).filter { it.isCommodity }.distinct()

        return when (kinds.size) {
            0 -> copy(notice = Notice("has no commodity to give", other)).bartering(left - other)
            1 -> bartered(other, resource, kinds.single(), left - other)
            else -> copy(phase = Repaying(other, resource, left - other))
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Give a resource for a commodity"
}

private fun CatanState.bartered(other: Seat, resource: Resource, commodity: Resource, left: Set<Seat>) =
    giving(other, listOf(commodity)).run { holding(turn, hand(turn) - resource) }.gaining(other, listOf(resource)).copy(notice = Notice("gives ${turn.named} a commodity", other)).bartering(left)

/** [other] chooses which commodity to give for a [resource] that it gets only then. */
internal data class Repaying(val other: Seat, val resource: Resource, val left: Set<Seat>) : Using {
    override val due get() = setOf(other)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        hand(other).withIndex().filter { it.value.isCommodity }.map { (at, commodity) -> Move.Play(Piles.hand(other), listOf(at), Piles.hand(turn)).then { bartered(other, resource, commodity, left) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Give a commodity for a resource"
}

/** So many more cards of [victim]'s for the mover, with nothing to choose where that is all it has. */
private fun CatanState.picking(victim: Seat, left: Int) = if (hand(victim).size <= left) giving(victim, hand(victim)).copy(phase = Phase.Playing) else copy(phase = if (left == 0) Phase.Playing else Picking(victim, left))

/** Any so many of all that [victim] has. */
internal data class Picking(val victim: Seat, val left: Int) : Taking {
    override val pile get() = Piles.hand(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        hand(victim).mapIndexed { at, card -> Move.Play(Piles.offered, listOf(at), Piles.hand(turn)).then { giving(victim, listOf(card)).picking(victim, left - 1) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Take ${if (left == 1) "another card" else "$left cards"} from ${victim.named}"
}

/** The merchant goes to any land that the mover has built by. */
internal data object Venturing : Using {
    override val isOnLand get() = true

    override fun spots(state: CatanState) = with(state) {
        island.land.filter { hex -> turn in builtBy(hex) && realm.merchant != Merchant(turn, hex) }.map { hex ->
            Spot(Build.MERCHANT, Piles.number(hex)) { ruled { copy(merchant = Merchant(turn, hex)) }.copy(phase = Phase.Playing, notice = Notice("has the merchant", turn)) }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Place the merchant by a building of yours"
}
