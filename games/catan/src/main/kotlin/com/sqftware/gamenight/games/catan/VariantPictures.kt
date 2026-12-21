package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.later

private val me = Seat(0)

private val bareIsland get() = Alone.first().bare

internal val harboring: Illustration get() = Illustration(later { bareIsland.harboring }, "A settlement at a harbor counts 1 point there, and a city 2.")

private val CatanState.harboring: List<Scene> get() {
    val harbor = island.harbors.keys.first()
    val port = harbor.ends.first()
    val around = (harbor.ends.flatMap { it.hexes }.map(Piles::tile) + Piles.harbor(harbor) + Piles.corner(port)).toSet()

    return listOf(false, true).map { isCity -> copy(buildings = mapOf(port to Building(me, isCity))) }.map { Scene(it.part(around), "${it.harborPoints(me)} at a harbor") }
}

/** One of each kind of card that something happens on. */
internal val happenings: Illustration get() = listOf(
    Print.PLENTIFUL_YEAR to "Everyone takes any card.",
    Print.CONFLICT to "The Largest Army, or else the most knights, steals a card.",
    Print.ROBBER_FLEES to "The robber goes back to the desert, or off the board.",
    Print.TOURNAMENT to "Those with the most knights take any card.",
    Print.TRADE_ADVANTAGE to "The Longest Road, or else the most roads, steals a card.",
    Print.EARTHQUAKE to "Everyone has a road damaged.",
    Print.GOOD_NEIGHBORS to "Everyone gives a card to their left.",
    Print.EPIDEMIC_6 to "Cities give only 1 card.",
    Print.ROBBER_ATTACKS to "A 7 like any other.",
    Print.CALM_SEAS_9 to "Those with the most harbors take any card.",
    Print.NEIGHBORLY_ASSISTANCE_10 to "Those with the most points give a card to someone with fewer.",
).map { (card, does) -> Scene(gained(listOf(PrintedCard(card))), does) }.captioned()

internal val damaging: Illustration get() = Illustration(later { listOf(bareIsland.damaging) }, "Of two roads in a row, the damaged one lies crosswise on its path. A tap there turns it back.")

/** Two roads from a settlement, before the second is repaired and after. */
private val CatanState.damaging: Scene get() {
    val hex = island.land.toList()[island.land.size / 2]
    val (first, second) = hex.sides
    val home = first.ends.single { it !in second.ends }
    val shown = (hex.beside.map(Piles::tile) + Piles.tile(hex) + Piles.corner(home) + Piles.side(first) + Piles.side(second)).toSet()
    val broken = copy(buildings = mapOf(home to Building(me)), routes = mapOf(first to Laid(me, Build.ROAD), second to Laid(me, Build.ROAD, isDamaged = true)))

    return Scene(broken.part(shown), takes = setOf(Piles.side(second)), next = broken.repairing { this }.single().let { it.effect(it.move) }.part(shown))
}
