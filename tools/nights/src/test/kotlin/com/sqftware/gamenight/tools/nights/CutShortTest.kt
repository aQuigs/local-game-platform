package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Stock
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private const val STEPS = 150

/** Every game goes on as it was after the app was killed at any moment of it, or from there by itself, where it is one that does ([Game.resumed]). */
class CutShortTest {
    private val stock = Stock(TestStore())

    @Test
    fun everyGameGoesOnAsItWas() = Catalog.forEach { game ->
        for (players in setOf(game.players.first, game.players.last)) {
            (1L..3L).forEach { seed -> goesOn(game, players, Rules.DEFAULT, Random(seed)) }
        }
    }

    /** Such as each expansion of Catan, and each scenario of that, whose state has something of its own in it. */
    @Test
    fun soDoesOneByAnyChoiceThatOtherHouseRulesDependOn() = Catalog.forEach { game ->
        val usual = game.offered(Rules.DEFAULT)
        val chosen = usual.flatMap { it.each(Rules.DEFAULT) }.filter { game.offered(it) != usual }

        for (rules in chosen + chosen.flatMap { rules -> (game.offered(rules) - usual.toSet()).flatMap { it.each(rules) } }) goesOn(game, game.players.last, rules, Random(1))
    }

    private fun <T : Any> RuleOption<T>.each(rules: Rules): List<Rules> = choices.map { rules.with(this, it) }

    private fun goesOn(game: Game<*>, players: Int, rules: Rules, random: Random) {
        val saved = SavedGames(TestJournals(), Catalog)
        val due = mutableListOf<() -> Unit>()
        val deal = stock.deal(game, players, rules.fitted(game.options, players), random.nextLong())
        val links = saved.keep(deal, emptyMap()).hosted({ _, next -> due += next })

        repeat(random.nextInt(STEPS)) {
            val able = links.filter { it.now().moves.isNotEmpty() }

            if (able.isEmpty() || due.isNotEmpty() && random.nextInt(8) == 0) {
                due.removeFirstOrNull()?.invoke()
            } else {
                val link = able.random(random)
                link.now().let { now -> now.sensibleMove(random)?.let { link.play(it, now.version) } }
            }
        }

        val told = "${game.name}, $players players, $rules, after ${links.first().now().version} steps"
        val again = saved.unfinished().singleOrNull()?.let(saved::resume)?.hosted({ _, _ -> })
        val isOver = links.first().now().outcome != null
        val log = again?.first()?.log?.toList().orEmpty()
        val wentOn = log.lastOrNull()?.contains(" Resumed: ") == true

        if (!wentOn) assertEquals(told, if (isOver) null else links.map { it.now() }, again?.map { it.now() })
        if (again != null) assertEquals(told, links.first().log?.last(), log[log.lastIndex - if (wentOn) 1 else 0])
    }

    // A timer starts over, and so does how a hand lies that is handled
    private fun SeatLink.now(): Snapshot = runBlocking { snapshots.first() }.copy(timer = null, handled = emptyMap(), replaysFrom = null, replaysAt = Duration.ZERO)
}
