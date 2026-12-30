package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.games.backgammon.Backgammon
import com.sqftware.gamenight.games.bridge.Bridge
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.bunco.Bunco
import com.sqftware.gamenight.games.canasta.Canasta
import com.sqftware.gamenight.games.checkers.Checkers
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.chinesecheckers.ChineseCheckers
import com.sqftware.gamenight.games.concentration.Concentration
import com.sqftware.gamenight.games.couronne.Couronne
import com.sqftware.gamenight.games.cribbage.Cribbage
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu
import com.sqftware.gamenight.games.dominoes.AllFives
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.fivesandthrees.FivesAndThrees
import com.sqftware.gamenight.games.fourinarow.FourInARow
import com.sqftware.gamenight.games.fs.Fs
import com.sqftware.gamenight.games.ginrummy.GinRummy
import com.sqftware.gamenight.games.go.Go
import com.sqftware.gamenight.games.gofish.GoFish
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet
import com.sqftware.gamenight.games.hangman.Hangman
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu
import com.sqftware.gamenight.games.kemps.Kemps
import com.sqftware.gamenight.games.kickback.Kickback
import com.sqftware.gamenight.games.liarsdice.LiarsDice
import com.sqftware.gamenight.games.mahjong.Mahjong
import com.sqftware.gamenight.games.mancala.Mancala
import com.sqftware.gamenight.games.mao.Mao
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.ohhell.OhHell
import com.sqftware.gamenight.games.oldmaid.OldMaid
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.paperfootball.PaperFootball
import com.sqftware.gamenight.games.pickup.Pickup
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.pinochle.Pinochle
import com.sqftware.gamenight.games.pool.EightBall
import com.sqftware.gamenight.games.pool.NineBall
import com.sqftware.gamenight.games.ratscrew.RatScrew
import com.sqftware.gamenight.games.reversi.Reversi
import com.sqftware.gamenight.games.ringer.Ringer
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.shuffleboard.DeckShuffleboard
import com.sqftware.gamenight.games.shuffleboard.TableShuffleboard
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.games.slapjack.Slapjack
import com.sqftware.gamenight.games.snap.Snap
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.spades.Spades
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.spoons.Spoons
import com.sqftware.gamenight.games.tens.Tens
import com.sqftware.gamenight.games.tictactoe3d.TicTacToe3D
import com.sqftware.gamenight.games.ultimate.UltimateTicTacToe
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.werewolf.Werewolf
import com.sqftware.gamenight.games.whist.ClassicWhist
import com.sqftware.gamenight.games.whist.GermanWhist
import com.sqftware.gamenight.games.whist.Whist
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.sizes
import com.sqftware.gamenight.table.theOnlyOne
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The only games without one to watch in How to play: the rules of Mao are never told, and an open table has none. */
private val UNWATCHED = setOf("Mao", "Open Table")

class CatalogTest {
    @Test
    fun everyGameIsMeantForAsManyAsItCanSeat() = assertEquals(emptyList<Game<*>>(), Catalog.filter { it.usualMost !in it.sizes })

    /** At a table of the full app's, which has more games, and some of these for more players. */
    @Test
    fun aGameIsHereOnlyForAsManyAsItSeats() {
        assertEquals(listOf(true, true, false), (1..3).map { isHere("Reversi", players = it) })
        assertEquals(false, isHere("Another", players = 2))
    }

    /** Each move made at its version and not only tried, as a rule or the shuffle may have changed since it was made. */
    @Test
    fun everyRecordedGameStillPlaysAndIsTold() {
        assertTrue("Mao's rules are never told", Mao.inPlay is MidGame)
        for (game in Catalog) {
            val recording = game.inPlay as? Recording ?: continue

            assertTrue("${game.name} opens with the game under way", recording.still in 1..recording.moves.size)
            assertNotNull("${game.name} no longer plays as recorded: get it as a script with ./gradlew -q :tools:recorder:run --args='script \"${game.name}\"', and change what is stuck", game.replayed(recording))
            assertTrue("${game.name} says something of its deal and first move", recording.said.isNotBlank() && recording.moves.first().said.isNotBlank())
        }
    }

    /** So that a newcomer can watch each played, but for those [UNWATCHED]. */
    @Test
    fun everyGameHasOneToWatch() {
        assertEquals(UNWATCHED, Catalog.filter { it.inPlay !is Recording }.map { it.name }.toSet())
    }

    @Test
    fun everyGameHasAPicture() {
        val pictured = Regex("<symbol id=\"(\\w+)\"").findAll(GamePictures.svg).map { it.groupValues[1] }

        assertEquals(Catalog.map { GamePictures.symbolOf(it.name) }.sorted(), pictured.sorted().toList())
    }

    /** A device remembers a house rule by its key alone. */
    @Test
    fun noTwoGamesShareANameNorTwoHouseRulesAKey() {
        for (names in listOf(Catalog.map { it.name }, Catalog.flatMap { it.options }.distinct().map { it.key })) {
            assertEquals(names.distinct(), names)
        }
    }

    @Test
    fun onlyCardAndBoardGamesAreEverListedAsExtraOnes() {
        assertEquals(emptyList<Game<*>>(), Catalog.filter { it.isNiche && it.category !in setOf(GameCategory.CARDS, GameCategory.BOARD) })
    }

    @Test
    fun aGameOfTurnsIsPlayedOnOnePhonePassedAroundWhereSeatsHaveSecretsOrASheetToWriteOn() {
        val (passed, open) = Catalog.filter { it.takesTurns }.partition { it.isPassedAround }

        assertEquals(listOf(TicTacToe3D, EightBall, NineBall, Backgammon, Checkers, Chess, ChineseCheckers, Concentration, Couronne, DeckShuffleboard, DotsAndBoxes, FourInARow, Go, Golf, Mancala, PaperFootball, Reversi, Ringer, TableShuffleboard, UltimateTicTacToe, War), open)
        assertEquals(listOf(AllFives, Bridge, Bunco, Canasta, ClassicWhist, Cribbage, DiceJiuJitsu, Dominoes, Euchre, FivesAndThrees, GermanWhist, GinRummy, GoFish, HandsAndFeet, Hangman, Hearts, Kickback, Whist, LiarsDice, MexicanTrain, OhHell, OldMaid, Pig, Pinochle, PsychologicalJiuJitsu, Rummy, Shithead, ShutTheBox, Spades, Tens), passed)
    }

    @Test
    fun theGamesPlayedWithoutTurnsSaySo() {
        assertEquals(listOf(Pickup, Bs, DoodleBluff, RatScrew, Fs, Kemps, Mahjong, Mao, ShadowTheater, Slapjack, Snap, Solitaire, Speed, Spoons, Werewolf, OpenPlay), Catalog.filterNot { it.takesTurns })
    }

    @Test
    fun theGamesThatLeaveSomeoneOutAtSomeSizesAreNamedHere() {
        assertEquals(mapOf(Canasta to listOf(5), Kemps to listOf(5, 7)), Catalog.associateWith { it.players - it.sizes.toSet() }.filterValues { it.isNotEmpty() })
    }

    @Test
    fun theGamesNobodyWatchesAreNamedHere() {
        assertEquals(setOf(Fs, ShadowTheater, Solitaire), Catalog.filterNot { it.isWatched }.toSet())
    }

    @Test
    fun theGamesWhoseLastMoveIsNotReplayedAreNamedHere() {
        val notReplayed = setOf(
            Concentration, DoodleBluff, Kemps, Mao, Pickup, RatScrew, ShadowTheater, Slapjack, Snap, Solitaire, Speed, Spoons,                     )

        assertEquals(notReplayed, Catalog.filterNot { it.isReplayed }.toSet())
    }

    /** But for Mao, whose rules nobody tells. */
    @Test
    fun everyGameShowsItsRulesInPictures() {
        assertEquals(listOf(Mao), Catalog.filter { game -> game.howToPlay(Rules.DEFAULT).none { it.shows != null } })
    }

    /** By which the tests of each game's own find it. */
    @Test
    fun everyGameIsAnObject() = assertEquals(emptyList<Game<*>>(), Catalog.filter { it.javaClass.theOnlyOne !== it })
}
