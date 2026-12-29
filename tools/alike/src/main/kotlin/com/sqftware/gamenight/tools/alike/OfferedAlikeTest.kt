package com.sqftware.gamenight.tools.alike

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.anyRules
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.gamesHere
import com.sqftware.gamenight.table.movers
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Test

private const val GAMES = 3L

private const val STEPS = 60

/** As long as a game is followed, since some take more sense than this to end. */
private const val WHOLE = 4_000

/** How seldom a move is asked about past the first [STEPS], as every move of a long game on a big board would be gigabytes of questions. */
private const val ASKED_EVERY = 10

/** [OfferedAlike], of all that a game offers. */
class OfferedAlikeTest : OfferedAlike() {
    @Test
    fun inAGame() {
        for (game in gamesHere) {
            for (players in game.fewestAndMost) {
                for (seed in 1..GAMES) play(game, players, seed, steps = if (seed == GAMES) WHOLE else STEPS)
            }
        }

        assertAlike()
    }

    private fun <S> play(game: Game<S>, players: Int, seed: Long, steps: Int) {
        val random = Random(seed)
        // First by those that most tables have, which a few at random may all miss
        val rules = (if (seed == 1L) Rules.DEFAULT else game.anyRules(random)).fitted(game.options, players)
        var last: Seat? = null
        var played = 0

        val matches = generateSequence(Match.start(game, players, rules, seed)) { match ->
            match.onward ?: match.movers(random).randomOrNull(random)?.let { seat ->
                val shown = match.snapshot(seat)

                val asks = ++played <= STEPS || played % ASKED_EVERY == 0
                if (asks) ask("${game.name}, $players players, seed $seed, version ${match.version}", shown.view, shown.moves, fresh = seat != last, random)
                // Or nobody, so that whoever is asked next has picked nothing, as what they picked was of a table long gone
                last = seat.takeIf { asks }
                match.play(seat, checkNotNull(shown.sensibleMove(random)), match.version)
            } ?: match.takeIf { it.timer != null }?.timeUp()
        }
        matches.take(steps).last()
    }
}
