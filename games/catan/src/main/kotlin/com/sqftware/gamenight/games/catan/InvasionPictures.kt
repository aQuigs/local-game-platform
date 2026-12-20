package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.later

private val me = Seat(0)
private val other = Seat(1)

/** The island under attack with nothing built on it, and nobody on its coast. */
private val bareCoast get() = TradersBarbarians.first(Scenario.ATTACK).bare.invaded { copy(barbarians = barbarians.mapValues { 0 }) }

/** A land of the coast, which one corner has no other land beside. */
private val CatanState.shore get() = invasion.barbarians.keys.elementAt(4)

/** With [riders] on the sides of that land, clockwise from the upper right, and so many [barbarians] on it. */
private fun CatanState.fought(barbarians: Int, riders: List<Seat>) =
    massing(shore, barbarians).invaded { copy(riders = shore.sides.zip(riders).associate { (side, seat) -> side to Rider(seat) }) }

private fun CatanState.around(hex: Hex) =
    part((hex.sides.map(Piles::rider) + hex.corners.map(Piles::corner) + Piles.tile(hex) + Piles.number(hex) + Piles.barbarians(hex)).toSet())

internal val overrun: Illustration get() = Illustration(
    later { bareCoast.overrun },
    "A land with 2 barbarians still gives a card. A third conquers it, so its number is turned over, and the settlement there lies on its side.",
)

private val CatanState.overrun: List<Scene> get() {
    val corner = shore.corners.single { corner -> corner.hexes.count(island.land::contains) == 1 }
    val (camp, conquest) = listOf(2, 3).map { copy(buildings = mapOf(corner to Building(me))).massing(shore, it) }

    return listOf(
        Scene(camp.around(shore), "2 change nothing", next = gained(camp.copy(dice = listOf(island.numbers.getValue(shore))).produced().hand(me).map { it.card })),
        Scene(camp.around(shore), "A third conquers it", next = conquest.around(shore)),
    )
}

internal val riding: Illustration get() = Illustration(later { listOf(bareCoast.riding) }, "From the path between two lands, a knight can go to any other path around them.")

private val CatanState.riding: Scene get() {
    val from = shore.sides.first { side -> side.hexes.all { it in island.numbers } }
    val out = invaded { copy(riders = mapOf(from to Rider(me))) }.copy(phase = Riding)
    val goes = out.own.reach(out).intersect(from.hexes.flatMapTo(mutableSetOf()) { hex -> hex.sides.map(Piles::rider) })

    return Scene(out.part(goes + from.hexes.map(Piles::tile) + Piles.rider(from)), goes = goes)
}

internal val expelling: Illustration get() = Illustration(
    later { bareCoast.expelling },
    "3 knights of one player and 1 of another free a land from 3 barbarians. The first takes 2 of them prisoner, and the other 1.",
)

private val CatanState.expelling: List<Scene> get() {
    val before = fought(barbarians = 3, riders = listOf(me, me, me, other))
    val after = before.own.partOver(before)

    return listOf(Scene(before.around(shore), "4 knights beat 3", next = after.around(shore))) + listOf(me, other).map { seat ->
        val knights = before.own.used(before, seat, Build.RIDER)

        Scene(many(riderToken(color(seat)), knights), "For ${if (knights == 1) "1 knight" else "$knights knights"}", next = many(barbarianToken, after.invasion.prisoners[seat.index]))
    }
}

private fun many(token: Token, count: Int) = TableView(listOf(beside("many", token).copy(counts = listOf(count))))

internal val falling: Illustration get() = Illustration(
    later { listOf(1, 2, 3).map(bareCoast::falling) },
    "On a 1 or 4, the knights to the upper left and the lower right of the land fall, on a 2 or 5 those to the upper right and the lower left, and on a 3 or 6 those to the right and the left.",
)

private fun CatanState.falling(face: Int): Scene {
    val before = fought(barbarians = 0, riders = List(6) { me }).copy(phase = Battling(emptyList(), shore), dice = listOf(face))

    return Scene(before.around(shore), "On a $face or ${face + 3} these two fall", next = before.own.unfolded(before).around(shore))
}

private val each get() = ORDERS.groupingBy { it }.eachCount()

/** Each card there is, and how many of it. */
internal val orders: Illustration get() = Illustration(
    later { each.map { (card, count) -> Scene(gained(listOf(PrintedCard(card))), "$count of them") } },
    each.map { (card, count) -> "$count ${card.word}" }.joinToString(postfix = "."),
)
