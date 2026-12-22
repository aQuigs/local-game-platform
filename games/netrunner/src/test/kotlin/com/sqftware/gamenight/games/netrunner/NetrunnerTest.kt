package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class NetrunnerTest : GameContract<Table>(Netrunner) {
    override val seeds = 1L..20L

    @Test
    fun everyAgendaWonIsToldOfAndCounted() = seeds.forEach { seed ->
        val random = Random(seed)
        val game = generateSequence(Match.start(Netrunner, 2, Rules.DEFAULT, seed)) { if (it.outcome == null) it.onward ?: it.next(random) else null }.toList()
        val won = game.last().seats.map { seat -> game.flatMap { match -> match.state.scored(match.state.side(seat)).map { it.number } }.distinct().size }
        val results = checkNotNull(game.last().results())
        val told = game.zipWithNext().count { (before, now) -> now.state.won != null && before.state.won == null && now.snapshot(now.seats.first()).view.notice?.sound == Sound.CHEER }

        assertEquals("seed $seed", won.takeIf { it.sum() > 0 }, results.lines.singleOrNull { it.label == "Agendas" }?.numbers)
        // The last one ends the game, which says so itself
        assertEquals("seed $seed", won.sum() - if (game.last().state.end?.how?.endsWith("points") == true) 1 else 0, told)
        assertEquals("seed $seed", game.last().run { seats.map { state.points(state.side(it)) } }, results.chart?.courses?.sortedBy { it.side.first().index }?.map { it.points.last() })
    }
}
