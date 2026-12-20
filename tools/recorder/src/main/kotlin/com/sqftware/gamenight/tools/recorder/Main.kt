package com.sqftware.gamenight.tools.recorder

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.sensiblePlay
import com.sqftware.gamenight.table.settledDeal
import kotlin.random.Random
import kotlin.system.exitProcess
import kotlinx.serialization.json.Json

private val GAMES = Catalog.associateBy { it.name.lowercase() }

/** A move of a game being recorded, which [seat] made of those it was [offered], with what seat 0 was shown before it and of each match it led to. */
private class Played(val seat: Seat, val move: Move, val offered: List<Move>, val before: Snapshot, val after: List<Snapshot>) {
    val said get() = after.mapNotNull { it.view.notice?.text }

    /** What it moved or kept, as seat 0 sees it. */
    val pieces get() = when (move) {
        is Move.Play -> move.positions.map { before.view.piles.first { it.id == move.from }.pieces[it] }
        is Move.Roll -> move.kept.map { before.view.piles.first { it.id == move.pile }.pieces[it] }
        else -> emptyList()
    }
}

/**
 * Prints the first game of the one named, dealt to so many seats from a seed in the range, whose moves up to the most it may have show seat 0
 * each of the notices, as Kotlin for its module, with a line to write for the deal and each move, and what each did beside it.
 */
fun main(args: Array<String>) {
    val game = GAMES[args.getOrNull(0)]
    val seats = args.getOrNull(1)?.toIntOrNull()
    val most = args.getOrNull(2)?.toIntOrNull()
    val seeds = args.getOrNull(3)?.split("..")?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 2 }?.let { (first, last) -> first..last }
    val notices = args.drop(4)

    if (game == null || seats == null || seats !in game.players || most == null || seeds == null) {
        fail("Usage: <game> <seats> <most moves> <first seed>..<last seed> [notice...], where a game is one of ${GAMES.keys.joinToString()}")
    }

    val (seed, played) = seeds.firstNotNullOfOrNull { seed -> game.played(seats, most, seed)?.takeIf { it.shows(notices) }?.let { seed to it } }
        ?: fail("No game from seeds $seeds shows ${notices.joinToString()} within $most moves")
    val deal = game.settledDeal(seats, Rules.DEFAULT, seed).snapshot(Seat(0)).view

    println("/** Made by `./gradlew -q :tools:recorder:run --args='${args.joinToString(" ") { if (' ' in it) "\"$it\"" else it }}'`, with each line written from what it printed. */")
    println("internal val recorded = Recording(seats = $seats, seed = $seed, still = ${played.size / 2}, \"\", listOf( // ${changed(TableView(emptyList()), deal)}")
    for (move in played) {
        val json = Json.encodeToString(Move.serializer(), move.move)
        val changes = (listOf(move.before) + move.after).map { it.view }.zipWithNext(::changed).filter { it.isNotEmpty() }
        val only = if (move.offered.size == 1) " (its only move)" else ""

        println("    moved(${move.seat.index}, \"\"\"$json\"\"\", \"\"), // ${move.pieces.shown()}$only | ${changes.joinToString(" | ")}")
    }
    println("))")
}

/** The first moves of the game dealt from [seed], up to [most] of them or its end, or null where it waits on time running out, which is no move to record. */
private fun <S> Game<S>.played(seats: Int, most: Int, seed: Long): List<Played>? {
    val random = Random(seed)
    var match = settledDeal(seats, Rules.DEFAULT, seed)
    val played = mutableListOf<Played>()

    while (played.size < most && match.outcome == null) {
        val (seat, move) = match.sensiblePlay(random) ?: return null
        val after = checkNotNull(match.play(seat, move, match.version)).onwards.toList()

        played += Played(seat, move, match.snapshot(seat).moves, match.snapshot(Seat(0)), after.map { it.snapshot(Seat(0)) })
        match = after.last()
    }

    return played
}

/** Whether seat 0 is told each of [notices] along the way, in some notice of its own. */
private fun List<Played>.shows(notices: List<String>) = notices.all { wanted -> any { move -> move.said.any { wanted in it } } }

/** What changed from [before] to [after], as seat 0 sees it: the piles, then what is said. */
private fun changed(before: TableView, after: TableView): String {
    val piles = after.piles.filter { pile -> before.piles.firstOrNull { it.id == pile.id }?.pieces != pile.pieces }.map { "${it.id.name}${it.id.seat?.index ?: ""}: ${it.pieces.shown()}" }
    val said = after.notice?.takeIf { it != before.notice }?.let { "\"${it.seat?.index ?: ""} ${it.text}\"" }

    return (piles + listOfNotNull(said)).joinToString("; ")
}

private fun List<Piece?>.shown() = joinToString(" ") { (it as? Die)?.face?.toString() ?: it?.toString() ?: "?" }

private fun fail(why: String): Nothing {
    System.err.println(why)
    exitProcess(1)
}
