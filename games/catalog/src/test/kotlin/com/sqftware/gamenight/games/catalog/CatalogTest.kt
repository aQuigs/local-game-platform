package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.sensibleMove
import com.sqftware.gamenight.games.blackjack.Blackjack
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.gofish.GoFish
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.oldmaid.OldMaid
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.ratscrew.RatScrew
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.slapjack.Slapjack
import com.sqftware.gamenight.games.snap.Snap
import com.sqftware.gamenight.games.spades.Spades
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.spoons.Spoons
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.whist.Whist
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Rules
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    /** Players run from a computer choose so, and have to come to the end of whatever game they are dealt. */
    @Test
    fun playersWithSomeSenseFinishEveryGame() {
        for (game in Catalog) {
            for (players in game.players) {
                for (seed in 1L..2L) {
                    assertTrue("${game.name}, $players players, seed $seed", game.ends(players, seed))
                }
            }
        }
    }

    /** A device remembers a house rule by its key alone. */
    @Test
    fun noTwoGamesShareANameOrTheKeyOfAHouseRule() {
        for (names in listOf(Catalog.map { it.name }, Catalog.flatMap { it.options }.map { it.key })) {
            assertEquals(names.distinct(), names)
        }
    }

    @Test
    fun aGameOfTurnsIsPlayedOnOnePhonePassedAroundWhereSeatsHaveSecrets() {
        val (passed, open) = Catalog.filter { it.takesTurns }.partition { it.hasHands }

        assertEquals(listOf(Blackjack, Golf, War), open)
        assertEquals(listOf(Euchre, GoFish, Hearts, Kings, Whist, OldMaid, Rummy, Shithead, Spades), passed)
    }

    @Test
    fun theGamesPlayedWithoutTurnsSaySo() {
        assertEquals(listOf(Bs, RatScrew, Slapjack, Snap, Speed, Spoons, OpenPlay), Catalog.filterNot { it.takesTurns })
    }

    @Test
    fun theGamesThatAreRacesSaySo() {
        assertEquals(listOf(Bs, RatScrew, Shithead, Slapjack, Snap, Speed, Spoons), Catalog.filter { it.comesToARace() })
    }

    @Test
    fun noGameOnOnePhoneComesToARace() {
        assertEquals(emptyList<CardGame<*>>(), Catalog.filter { it.takesTurns && it.comesToARace(Rules.DEFAULT.withoutRaces()) })
    }

    private fun <S> CardGame<S>.comesToARace(rules: Rules = Rules.DEFAULT): Boolean {
        val random = Random(1)
        val matches = generateSequence(Match.start(this, players.first, rules, seed = 1)) { match ->
            match.onward ?: match.able.randomOrNull(random)?.let { seat -> match.play(seat, checkNotNull(match.snapshot(seat).sensibleMove(random)), match.version) }
        }

        return matches.take(LONGEST).any { it.isRace }
    }

    private fun <S> CardGame<S>.ends(players: Int, seed: Long): Boolean {
        val random = Random(seed)
        var match = Match.start(this, players, Rules.DEFAULT, seed)

        while (match.outcome == null && match.version < LONGEST) {
            match = match.onward ?: match.able.random(random).let { seat ->
                checkNotNull(match.play(seat, checkNotNull(match.snapshot(seat).sensibleMove(random)), match.version))
            }
        }

        return match.outcome != null
    }

    private companion object {
        // Moves in one game, past which nobody would wait for its end
        const val LONGEST = 10_000
    }
}
