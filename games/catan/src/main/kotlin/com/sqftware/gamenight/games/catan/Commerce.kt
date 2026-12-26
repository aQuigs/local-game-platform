package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlinx.serialization.Serializable

/** What each trade card is for. */
internal val TRADE = mapOf(
    Print.COMMERCIAL_HARBOR to Use({ (hand(turn) + given).any { !it.isCommodity } && isAnyoneHolding }) { bartering(others.filterTo(mutableSetOf()) { hand(it).isNotEmpty() }) },
    Print.MASTER_MERCHANT to On("Choose whose cards to see", { others.filter { points(it) > points(turn) && hand(it).isNotEmpty() } }, Move::Point) { picking(it, left = 2) },
    Print.MERCHANT to Use({ true }) { copy(phase = Venturing) },
    Print.MERCHANT_FLEET to On("Touch what to trade 2 for 1", { scenario.kinds }, { Piles.stack(it).touched }) { kind -> ruled { copy(fleets = fleets + kind) }.copy(notice = Notice("trades ${kind.word.lowercase()} 2 for 1", turn)) },
    Print.RESOURCE_MONOPOLY to On("Touch a resource to take from everyone", { Resource.RAW.takeIf { isAnyoneHolding }.orEmpty() }, { Piles.stack(it).touched }) { taking(it, most = 2) },
    Print.TRADE_MONOPOLY to On("Touch a commodity to take from everyone", { Resource.COMMODITIES.takeIf { isAnyoneHolding }.orEmpty() }, { Piles.stack(it).touched }) { taking(it, most = 1) },
)

private val CatanState.isAnyoneHolding get() = others.any { hand(it).isNotEmpty() }

/** Up to [most] cards of a [kind] from everyone. */
private fun CatanState.taking(kind: Resource, most: Int): CatanState {
    val now = collecting(kind, most)
    val count = now.hand(turn).size - hand(turn).size

    return now.copy(notice = Notice(if (count == 0) "finds no ${kind.word.lowercase()}" else "takes $count ${kind.word.lowercase()}", turn))
}

/** While there is a resource to give, and one of [left] to give it to. */
private fun CatanState.bartering(left: Set<Seat>) = if (left.isEmpty() || hand(turn).all { it.isCommodity }) this else copy(phase = Bartering(left))

/** The mover gives a resource to any of those [left] that it likes, for a commodity of their choice. */
@Serializable
internal data class Bartering(val left: Set<Seat>) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        left.flatMap { other ->
            hand(turn).withIndex().filter { !it.value.isCommodity }.map { (at, resource) -> Move.Play(Piles.hand(turn), listOf(at), Piles.hand(other)).then { offered(other, resource) } }
        } + Say.done.then { this }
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
    giving(other, listOf(commodity)).giving(turn, listOf(resource), to = other).copy(notice = Notice("gives ${turn.named} a commodity", other)).bartering(left)

/** [other] chooses which commodity to give for a [resource] that it gets only then. */
@Serializable
internal data class Repaying(val other: Seat, val resource: Resource, val left: Set<Seat>) : Phase.Aside {
    override val due get() = setOf(other)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        hand(other).withIndex().filter { it.value.isCommodity }.map { (at, commodity) -> Move.Play(Piles.hand(other), listOf(at), Piles.hand(turn)).then { bartered(other, resource, commodity, left) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Give a commodity for a resource"
}

/** So many more cards of [victim]'s for the mover, with nothing to choose where that is all it has. */
private fun CatanState.picking(victim: Seat, left: Int): CatanState {
    val all = hand(victim)
    fun taken(count: Int) = Notice("takes ${if (count == 1) "a card" else "$count cards"} from ${victim.named}", turn)

    return if (left == 0) copy(notice = taken(2)) else if (all.size <= left) giving(victim, all).copy(notice = taken(all.size)) else copy(phase = Picking(victim, left))
}

/** Any so many of all that [victim] has. */
@Serializable
internal data class Picking(val victim: Seat, val left: Int) : Taking {
    override val pile get() = Piles.hand(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        hand(victim).mapIndexed { at, card -> Move.Play(Piles.heldOut, listOf(at), Piles.hand(turn)).then { giving(victim, listOf(card)).picking(victim, left - 1) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Take ${if (left == 1) "another card" else "$left cards"} from ${victim.named}"
}

/** The merchant goes to any land that the mover has built by. */
@Serializable
internal data object Venturing : Phase.Aside {
    override val isOnLand get() = true

    override fun spots(state: CatanState) = with(state) {
        island.land.filter { hex -> turn in builtBy(hex) && realm.merchant != Merchant(turn, hex) }.map { hex ->
            Spot(Build.MERCHANT, Piles.number(hex), turn) { ruled { copy(merchant = Merchant(turn, hex)) }.copy(notice = Notice("has the merchant", turn)) }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Place the merchant by a building of yours"
}
