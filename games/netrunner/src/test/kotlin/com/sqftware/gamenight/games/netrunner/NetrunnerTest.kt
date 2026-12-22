package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetrunnerTest : GameContract<Table>(Netrunner) {
    override val seeds = 1L..20L

    /** On a phone of 360dp they have some 270dp, where 14sp may shrink by a quarter. More would take a second line, and the table would move as a card is picked. */
    @Test
    fun allThatCanBeDoneWithACardPickedFitsOnOneLine() = seeds.forEach { seed ->
        leaveToCiWhenQuick()
        val random = Random(seed)

        for (match in generateSequence(Match.start(Netrunner, 2, Rules.DEFAULT, seed)) { if (it.outcome == null) it.next(random) else null }) for (seat in match.able) {
            val moves = match.snapshot(seat).moves
            val always = moves.filterIsInstance<Move.Say>().filter { it.bid == null }.map { it.word }
            val picked = moves.mapNotNull { move ->
                when (move) {
                    is Move.PointAt -> move.word?.let { PiecePlace(move.pile, move.position) to it }
                    is Move.Play -> move.word?.let { PiecePlace(move.from, move.positions.first()) to it }
                    else -> null
                }
            }.groupBy({ it.first }, { it.second })

            for (words in picked.values.map { always + it.distinct() }.ifEmpty { listOf(always) }) assertTrue("seed $seed: $words", words.sumOf { it.length } <= 53 - 3 * words.size)
        }
    }

    @Test
    fun everyAgendaWonIsToldOfAndCounted() = seeds.forEach { seed ->
        leaveToCiWhenQuick()
        val random = Random(seed)
        val game = generateSequence(Match.start(Netrunner, 2, Rules.DEFAULT, seed)) { if (it.outcome == null) it.next(random) else null }.toList()
        val won = game.last().seats.map { seat -> game.flatMap { match -> match.state.scored(match.state.side(seat)).map { it.number } }.distinct().size }
        val results = checkNotNull(game.last().results())
        val told = game.zipWithNext().count { (before, now) -> now.state.won != null && before.state.won == null && now.snapshot(now.seats.first()).view.notice?.sound == Sound.CHEER }

        assertEquals("seed $seed", won.takeIf { it.sum() > 0 }, results.line("Agendas"))
        // The last one ends the game, which says so itself
        assertEquals("seed $seed", won.sum() - if (game.last().state.end?.how?.endsWith("points") == true) 1 else 0, told)
        assertEquals("seed $seed", game.last().run { seats.map { state.points(state.side(it)) } }, results.chart?.courses?.sortedBy { it.side.first().index }?.map { it.points.last() })
    }
}
