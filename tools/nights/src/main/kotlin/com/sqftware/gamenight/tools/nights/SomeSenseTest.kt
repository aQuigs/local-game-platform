package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.gamesHere
import com.sqftware.gamenight.table.isThorough
import com.sqftware.gamenight.table.isTimeUp
import com.sqftware.gamenight.table.mostPlayed
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.sensiblePlay
import com.sqftware.gamenight.table.standIn
import com.sqftware.gamenight.table.tables
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Those that take more sense than players run from a computer have: in Whosit, they would have to work out who everybody is, in Monopoly, what to trade and
 * build on, in Munchkin, when to leave off trading, in Risk, where to mass their armies, in Canasta, which cards to hold until they make one, in Catan, what to
 * build and trade for, in Dark Tower, which way to go, in Abalone, which marbles to push, in Quest for Makuta, which keys to keep and which Rahi to leave alone,
 * and in Mao, what rules nobody tells them.
 */
private val DEMANDING = setOf("Abalone", "Bionicle: Quest for Makuta", "Canasta", "Catan", "Dark Tower", "Mao", "Monopoly", "Munchkin", "Risk", "Whosit?")

/** Those that take such players too many moves in a crowd: each has a board of their own, or a wrong snap or a kick gives others cards. */
private val LONG_IN_A_CROWD = setOf("Bananagrams", "Kickback", "Scoundrel", "Snap", "Solitaire")

private val RACES = setOf(
    "52 Card Pickup", "BS", "CharDee MacDennis", "Coup", "Eels and Escalators", "Egyptian Rat Screw", "Exploding Kittens", "FS", "Family Feud", "Isaac: Four Souls", "Jeopardy!", "Kemps", "Mahjong", "Munchkin", "Perfection", "Pictionary",
    "Press Your Luck", "Puppy Racers", "Shithead", "Slapjack", "Snap", "Speed", "Spoons", "The Mole", "Uno", "Uno No Mercy", "We're Doomed!", "Who Wants to Be a Millionaire",
)

private val PREMOVED = setOf(
    "Backgammon", "Battleship", "Bionicle: Quest for Makuta", "Blackjack", "Bridge", "Bunco", "Candy Land", "Catan", "Chutes and Ladders", "Classic Whist", "Clue", "Cribbage", "Dice Jiu-Jitsu", "Don't Wake Daddy", "Eels and Escalators", "Euchre", "Farkle",
    "Flip 7", "German Whist", "Hearts", "Knockout Whist", "Life", "Magical Athlete", "Mexican Train", "Monopoly", "Mouse Trap", "Oh Hell", "Parcheesi", "Pass the Pigs", "Pig", "Pinochle", "Press Your Luck", "Sequence", "Shithead",
    "Shut the Box", "Sorry!", "Spades", "Spanish 21", "The Price Is Right", "Trouble", "Wheel of Fortune", "Yahtzee",
)

/** What a game comes to when it is played with some sense, as players run from a computer do ([next]). */
class SomeSenseTest {
    /** Of any number of players, and more than once, only where it has all night, since a crowd takes far longer than the rest together. */
    @Test
    fun aGameComesToItsEnd() {
        for (game in gamesHere.filter { it.name !in DEMANDING }) {
            val tables = if (isThorough) game.tables.filter { it <= game.mostPlayed || game.name !in LONG_IN_A_CROWD } else game.fewestAndMost

            for (players in tables) {
                for (seed in 1L..(if (isThorough) 5L else 1L)) assertTrue("${game.name}, $players players, seed $seed", game.ends(players, seed))
            }
        }
    }

    /** One that takes more sense at least never waits for that player. One that never holds for them has nothing to go on without. */
    @Test
    fun soDoesOneThatGoesOnWithoutAPlayer() {
        for (game in gamesHere.filter { it.players.last > 1 }) {
            val players = game.tables.first { it > 1 }
            val most = if (game.name in DEMANDING) A_WHILE else PATIENCE

            for (seed in 1L..(if (isThorough) 5L else 1L)) {
                val leaving = Seat(Random(seed).nextInt(players))
                assertTrue("${game.name}, $players players, seed $seed, without $leaving", game.ends(players, seed, leaving, most))
            }
        }
    }

    @Test
    fun theGamesThatAreRacesAreNamedHere() = gamesHere.forEach { assertEquals(it.name, it.name in RACES, it.comesToARace()) }

    @Test
    fun theGamesThatOfferPremovesAreNamedHere() = gamesHere.forEach { assertEquals(it.name, it.name in PREMOVED, it.offersPremoves()) }

    /** Whether it comes to its end, or to [most] moves where that is enough, without waiting for the player who is [leaving] from when it would first hold for them. */
    private fun <S> Game<S>.ends(players: Int, seed: Long, leaving: Seat? = null, most: Int = PATIENCE): Boolean {
        val random = Random(seed)
        var match = Match.start(this, players, movesShown, seed)
        var gone = emptySet<Seat>()
        var awaited = 0

        while (match.outcome == null && match.version < most) {
            if (leaving != null && leaving in match.toAct && match.isRealTime) gone = setOf(leaving)
            awaited = if (match.toAct.any(gone::contains)) awaited + 1 else 0
            match = match.onward ?: if (match.isTimeUp(random)) match.timeUp() else {
                val play = match.standIn(gone) ?: match.sensiblePlay(random, gone)

                play?.let { (seat, move) -> checkNotNull(match.play(seat, move, match.version)) } ?: if (match.timer != null) match.timeUp() else return false
            }
        }

        return match.outcome != null || most < PATIENCE && awaited < most / 2
    }

    private fun <S> Game<S>.comesToARace(): Boolean {
        // In a few games, as one may end before it comes to that
        val matches = (1L..3L).asSequence().flatMap { seed ->
            val random = Random(1)

            generateSequence(Match.start(this, players.first, movesShown, seed)) { it.next(random) }
        }

        return matches.take(LONGEST).any { it.isRace }
    }

    private fun <S> Game<S>.offersPremoves(): Boolean {
        val random = Random(1)
        val matches = generateSequence(Match.start(this, usualMost, movesShown, seed = 1)) { it.next(random) }

        // Each lists its first long before this
        return matches.take(1_000).any { match -> match.seats.any { match.snapshot(it).premoves.isNotEmpty() } }
    }

    private companion object {
        // Moves by which a race would have come
        const val LONGEST = 10_000

        // Moves in one game, past which nobody would wait for its end: a toy in hand makes 20 of them a second, so 25 minutes of that
        const val PATIENCE = 30_000

        // Enough for the turn of a player who is gone to come again and again
        const val A_WHILE = 2_000
    }
}
