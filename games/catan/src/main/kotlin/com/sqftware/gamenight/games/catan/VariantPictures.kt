package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.laid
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

/** The events that are alike side by side, with what each does in that order. */
private val ALIKE = listOf(
    listOf(Print.PLENTIFUL_YEAR, Print.TOURNAMENT, Print.CALM_SEAS_9) to "Everyone, or whoever has the most knights or the most harbors, takes any card.",
    listOf(Print.CONFLICT, Print.TRADE_ADVANTAGE) to "The Largest Army or the Longest Road steals a card. If nobody has it, whoever alone has the most knights or roads does.",
    listOf(Print.GOOD_NEIGHBORS, Print.NEIGHBORLY_ASSISTANCE_10) to "Everyone gives a card to their left, or whoever has the most points gives one to someone with fewer.",
    listOf(Print.EPIDEMIC_6, Print.EARTHQUAKE, Print.ROBBER_FLEES) to "Cities give only 1 card, everyone has a road damaged, or the robber goes back to the desert.",
)

internal val happenings: Illustration get() = Illustration(
    ALIKE.map { (cards, does) -> Scene(laid(cards.map(::PrintedCard), deck = Deck.EVENT), does) },
    ALIKE.joinToString(" ") { (cards, does) -> "${cards.joinToString { it.word.substringAfter(", ") }}: $does" },
)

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
