package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.games.abalone.Abalone
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey
import com.sqftware.gamenight.games.avalon.Avalon
import com.sqftware.gamenight.games.baccarat.Baccarat
import com.sqftware.gamenight.games.backgammon.Backgammon
import com.sqftware.gamenight.games.balderdash.Balderdash
import com.sqftware.gamenight.games.bananagrams.Bananagrams
import com.sqftware.gamenight.games.barrelofmonkeys.BarrelOfMonkeys
import com.sqftware.gamenight.games.battleship.Battleship
import com.sqftware.gamenight.games.blackjack.Blackjack
import com.sqftware.gamenight.games.blackjack.Spanish21
import com.sqftware.gamenight.games.boggle.Boggle
import com.sqftware.gamenight.games.boobytrap.BoobyTrap
import com.sqftware.gamenight.games.bridge.Bridge
import com.sqftware.gamenight.games.blokus.Blokus
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.bunco.Bunco
import com.sqftware.gamenight.games.canasta.Canasta
import com.sqftware.gamenight.games.candyland.CandyLand
import com.sqftware.gamenight.games.casinowar.CasinoWar
import com.sqftware.gamenight.games.catan.Catan
import com.sqftware.gamenight.games.catchphrase.CatchPhrase
import com.sqftware.gamenight.games.chardee.Chardee
import com.sqftware.gamenight.games.checkers.Checkers
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.chinesecheckers.ChineseCheckers
import com.sqftware.gamenight.games.chutesandladders.ChutesAndLadders
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.codenames.Codenames
import com.sqftware.gamenight.games.concentration.Concentration
import com.sqftware.gamenight.games.coup.Coup
import com.sqftware.gamenight.games.couronne.Couronne
import com.sqftware.gamenight.games.craps.Craps
import com.sqftware.gamenight.games.cribbage.Cribbage
import com.sqftware.gamenight.games.darktower.DarkTower
import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu
import com.sqftware.gamenight.games.dominion.Dominion
import com.sqftware.gamenight.games.dominoes.AllFives
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.dontbreaktheice.DontBreakTheIce
import com.sqftware.gamenight.games.dontwakedaddy.DontWakeDaddy
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.familyfeud.FamilyFeud
import com.sqftware.gamenight.games.farkle.Farkle
import com.sqftware.gamenight.games.fivesandthrees.FivesAndThrees
import com.sqftware.gamenight.games.flip7.Flip7
import com.sqftware.gamenight.games.fourinarow.FourInARow
import com.sqftware.gamenight.games.foursouls.FourSouls
import com.sqftware.gamenight.games.fs.Fs
import com.sqftware.gamenight.games.ginrummy.GinRummy
import com.sqftware.gamenight.games.go.Go
import com.sqftware.gamenight.games.gofish.GoFish
import com.sqftware.gamenight.games.goldenballs.GoldenBalls
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.games.guesswho.GuessWho
import com.sqftware.gamenight.games.hanabi.Hanabi
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet
import com.sqftware.gamenight.games.hangman.Hangman
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.hippos.Hippos
import com.sqftware.gamenight.games.hive.Hive
import com.sqftware.gamenight.games.horseracing.HorseRacing
import com.sqftware.gamenight.games.hothoops.HotHoops
import com.sqftware.gamenight.games.indianpoker.IndianPoker
import com.sqftware.gamenight.games.jenga.Jenga
import com.sqftware.gamenight.games.jeopardy.Jeopardy
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu
import com.sqftware.gamenight.games.kemps.Kemps
import com.sqftware.gamenight.games.kerplunk.KerPlunk
import com.sqftware.gamenight.games.kickback.Kickback
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.labyrinth.Labyrinth
import com.sqftware.gamenight.games.liarsdice.LiarsDice
import com.sqftware.gamenight.games.life.Life
import com.sqftware.gamenight.games.magicalathlete.MagicalAthlete
import com.sqftware.gamenight.games.mahjong.Mahjong
import com.sqftware.gamenight.games.makuta.Makuta
import com.sqftware.gamenight.games.mao.Mao
import com.sqftware.gamenight.games.mancala.Mancala
import com.sqftware.gamenight.games.mastermind.Mastermind
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.millionaire.Millionaire
import com.sqftware.gamenight.games.mole.TheMole
import com.sqftware.gamenight.games.monopoly.Monopoly
import com.sqftware.gamenight.games.mousetrap.MouseTrap
import com.sqftware.gamenight.games.netrunner.Netrunner
import com.sqftware.gamenight.games.nocca.NoccaNocca
import com.sqftware.gamenight.games.ohhell.OhHell
import com.sqftware.gamenight.games.oldmaid.OldMaid
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.paperfootball.PaperFootball
import com.sqftware.gamenight.games.parcheesi.Parcheesi
import com.sqftware.gamenight.games.patchwork.Patchwork
import com.sqftware.gamenight.games.perfection.Perfection
import com.sqftware.gamenight.games.phase10.Phase10
import com.sqftware.gamenight.games.pickup.Pickup
import com.sqftware.gamenight.games.pictionary.Pictionary
import com.sqftware.gamenight.games.pig.PassThePigs
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.pinochle.Pinochle
import com.sqftware.gamenight.games.pool.EightBall
import com.sqftware.gamenight.games.pool.NineBall
import com.sqftware.gamenight.games.popparade.PopParade
import com.sqftware.gamenight.games.pressyourluck.PressYourLuck
import com.sqftware.gamenight.games.priceisright.PriceIsRight
import com.sqftware.gamenight.games.puppyracers.PuppyRacers
import com.sqftware.gamenight.games.quiddler.Quiddler
import com.sqftware.gamenight.games.ratscrew.RatScrew
import com.sqftware.gamenight.games.rebound.Rebound
import com.sqftware.gamenight.games.resistance.Resistance
import com.sqftware.gamenight.games.reversi.Reversi
import com.sqftware.gamenight.games.ringer.Ringer
import com.sqftware.gamenight.games.risk.Risk
import com.sqftware.gamenight.games.roulette.Roulette
import com.sqftware.gamenight.games.rummikub.Rummikub
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.scattergories.Scattergories
import com.sqftware.gamenight.games.scoundrel.Scoundrel
import com.sqftware.gamenight.games.scrabble.Scrabble
import com.sqftware.gamenight.games.secrethitler.SecretHitler
import com.sqftware.gamenight.games.sequence.Sequence
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.games.shuffleboard.DeckShuffleboard
import com.sqftware.gamenight.games.shuffleboard.TableShuffleboard
import com.sqftware.gamenight.games.simon.Simon
import com.sqftware.gamenight.games.skipbo.SkipBo
import com.sqftware.gamenight.games.slapjack.Slapjack
import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.games.snap.Snap
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.sorry.Sorry
import com.sqftware.gamenight.games.spades.Spades
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.spoons.Spoons
import com.sqftware.gamenight.games.stratego.Stratego
import com.sqftware.gamenight.games.tens.Tens
import com.sqftware.gamenight.games.thinice.ThinIce
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker
import com.sqftware.gamenight.games.tictactoe3d.TicTacToe3D
import com.sqftware.gamenight.games.triominoes.Triominoes
import com.sqftware.gamenight.games.tsuro.Tsuro
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.games.ultimate.UltimateTicTacToe
import com.sqftware.gamenight.games.uno.Uno
import com.sqftware.gamenight.games.uno.UnoNoMercy
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.weredoomed.WereDoomed
import com.sqftware.gamenight.games.werewolf.Werewolf
import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune
import com.sqftware.gamenight.games.whist.ClassicWhist
import com.sqftware.gamenight.games.whist.GermanWhist
import com.sqftware.gamenight.games.whist.Whist
import com.sqftware.gamenight.games.whosit.Whosit
import com.sqftware.gamenight.games.woolywilly.WoolyWilly
import com.sqftware.gamenight.games.yahtzee.Yahtzee
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.isTimeUp
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.sizes
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The games that have none to watch in How to play: Mao's rules are never told and an open table has none, and the rest are yet to be recorded. No new one is added. */
private val UNWATCHED = setOf(
    "3D Tic-Tac-Toe", "52 Card Pickup", "8-Ball Pool", "9-Ball Pool", "Abalone", "Acey Deucey", "All Fives", "Avalon", "BS", "Baccarat", "Backgammon", "Barrel of Monkeys",
    "Battleship", "Bionicle: Quest for Makuta", "Blackjack", "Blokus", "Booby Trap", "Bridge", "Bunco", "Canasta", "Candy Land", "Casino War", "Catan", "Catch Phrase",
    "CharDee MacDennis", "Checkers", "Chinese Checkers", "Chutes and Ladders", "Classic Whist", "Clue", "Codenames", "Concentration", "Coup", "Couronne", "Craps", "Cribbage",
    "Dark Tower", "Deal or No Deal", "Deck Shuffleboard", "Dice Jiu-Jitsu", "Dominion", "Dominoes", "Don't Break the Ice", "Don't Wake Daddy", "Dots and Boxes",
    "Egyptian Rat Screw", "Euchre", "FS", "Farkle", "Fives and Threes", "Flip 7", "Four in a Row", "German Whist", "Gin Rummy", "Go", "Go Fish", "Golden Balls", "Golf",
    "Hands and Feet", "Horse Racing", "Hot Hoops", "Hungry Hungry Hippos", "Indian Poker", "Isaac: Four Souls", "Jenga", "Jeopardy!", "Kemps", "KerPlunk",
    "Kings in the Corner", "Knockout Whist", "Labyrinth", "Liar's Dice", "Life", "Magical Athlete", "Mahjong", "Mancala", "Mao", "Mastermind", "Mexican Train", "Monopoly",
    "Mouse Trap", "Netrunner", "Nocca Nocca", "Oh Hell", "Old Maid", "Open Table", "Paper Football", "Parcheesi", "Pass the Pigs", "Patchwork", "Perfection", "Phase 10",
    "Pig", "Pinochle", "Press Your Luck", "Psychological Jiu-Jitsu", "Puppy Racers", "Rebound", "Reversi", "Ringer", "Risk", "Roulette", "Rummikub", "Rummy", "Secret Hitler",
    "Sequence", "Shadow Theater", "Shut the Box", "Skip-Bo", "Slapjack", "Slots", "Snap", "Solitaire", "Sorry!", "Spades", "Spanish 21", "Speed", "Spoons", "Stratego",
    "Table Shuffleboard", "Tens", "The Mole", "The Price Is Right", "The Resistance", "Thin Ice", "Three Card Poker", "Triominoes", "Trouble", "Tsuro", "Twister",
    "Ultimate Tic-Tac-Toe", "Uno", "Uno No Mercy", "War", "We're Doomed!", "Wheel of Fortune", "Whosit?",
)

class CatalogTest {
    /** Players run from a computer choose so, and have to come to the end of whatever game they are dealt, but for those that take more sense than that: in Whosit, they would have to work out who everybody is, in Monopoly, what to trade and build on, in Risk, where to mass their armies, in Canasta, which cards to hold until they make one, in Catan, what to build and trade for, in Dark Tower, which way to go, in Abalone, which marbles to push, in Quest for Makuta, which keys to keep and which Rahi to leave alone, and in Mao, what rules nobody tells them. */
    @Test
    fun playersWithSomeSenseFinishEveryGame() {
        leaveToCiWhenQuick()

        (Catalog - setOf(Abalone, Canasta, Catan, DarkTower, Makuta, Mao, Monopoly, Risk, Whosit)).parallelStream().forEach { game ->
            for (players in game.sizes) {
                for (seed in 1L..2L) {
                    assertTrue("${game.name}, $players players, seed $seed", game.ends(players, seed))
                }
            }
        }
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
        assertEquals(UNWATCHED.sorted(), Catalog.filter { it.inPlay !is Recording }.map { it.name }.sorted())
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

        assertEquals(listOf(TicTacToe3D, EightBall, NineBall, Abalone, AceyDeucey, Backgammon, BarrelOfMonkeys, Blackjack, Blokus, BoobyTrap, CandyLand, Checkers, Chess, ChineseCheckers, ChutesAndLadders, Concentration, Couronne, DeckShuffleboard, DontBreakTheIce, DontWakeDaddy, DotsAndBoxes, FourInARow, Go, Golf, Hive, Jenga, KerPlunk, Mancala, MouseTrap, NoccaNocca, PaperFootball, Parcheesi, Patchwork, Rebound, Reversi, Ringer, Simon, Sorry, Spanish21, TableShuffleboard, ThinIce, PopParade, Twister, UltimateTicTacToe, War), open)
        assertEquals(listOf(AllFives, Battleship, Makuta, Bridge, Bunco, Canasta, Catan, CatchPhrase, ClassicWhist, Clue, Cribbage, DarkTower, DealOrNoDeal, DiceJiuJitsu, Dominion, Dominoes, Euchre, Farkle, FivesAndThrees, Flip7, GermanWhist, GinRummy, GoFish, GuessWho, Hanabi, HandsAndFeet, Hangman, Hearts, IndianPoker, Kickback, Kings, Whist, LiarsDice, Life, MagicalAthlete, Mastermind, MexicanTrain, Monopoly, OhHell, OldMaid, PassThePigs, Phase10, Pig, Pinochle, PsychologicalJiuJitsu, Quiddler, Risk, Rummikub, Rummy, Scrabble, Sequence, Shithead, ShutTheBox, SkipBo, Spades, Stratego, Tens, PriceIsRight, Triominoes, Tsuro, WheelOfFortune, Whosit, Yahtzee), passed)
    }

    @Test
    fun theGamesPlayedWithoutTurnsSaySo() {
        assertEquals(listOf(Pickup, Avalon, Bs, Baccarat, Balderdash, Bananagrams, Boggle, CasinoWar, Chardee, Codenames, Coup, Craps, DoodleBluff, RatScrew, Fs, FamilyFeud, GoldenBalls, HorseRacing, HotHoops, Hippos, FourSouls, Jeopardy, Kemps, Labyrinth, Mahjong, Mao, Netrunner, Perfection, Pictionary, PressYourLuck, PuppyRacers, Roulette, Scattergories, Scoundrel, SecretHitler, ShadowTheater, Slapjack, Slots, Snap, Solitaire, Speed, Spoons, TheMole, Resistance, ThreeCardPoker, Uno, UnoNoMercy, WereDoomed, Werewolf, Millionaire, WoolyWilly, OpenPlay), Catalog.filterNot { it.takesTurns })
    }

    @Test
    fun theGamesThatLeaveSomeoneOutAtSomeSizesAreNamedHere() {
        assertEquals(mapOf(Canasta to listOf(5), Kemps to listOf(5, 7)), Catalog.associateWith { it.players - it.sizes.toSet() }.filterValues { it.isNotEmpty() })
    }

    @Test
    fun theGamesNobodyWatchesAreNamedHere() {
        assertEquals(setOf(Bananagrams, Boggle, CasinoWar, Fs, Millionaire, Monopoly, Perfection, Scoundrel, ShadowTheater, Solitaire, TheMole), Catalog.filterNot { it.isWatched }.toSet())
    }

    @Test
    fun theGamesWhoseLastMoveIsNotReplayedAreNamedHere() {
        val notReplayed = setOf(
            Bananagrams, Boggle, Chardee, Concentration, DoodleBluff, Hippos, HotHoops, Kemps, Labyrinth, Mao, Perfection, Pickup, Pictionary, PuppyRacers, RatScrew, Scattergories, Scoundrel, ShadowTheater, Simon, Slapjack, Slots, Snap, Solitaire, Speed, Spoons, TheMole, Twister,
            WereDoomed, WoolyWilly,
        )

        assertEquals(notReplayed, Catalog.filterNot { it.isReplayed }.toSet())
    }

    @Test
    fun theGamesThatOfferPremovesAreNamedHere() {
        leaveToCiWhenQuick()

        val premoved = setOf(
            Backgammon, Battleship, Blackjack, Bridge, Bunco, CandyLand, Catan, ChutesAndLadders, ClassicWhist, Clue, Cribbage, DiceJiuJitsu, DontWakeDaddy, Euchre, Farkle, Flip7, GermanWhist, Hearts, Life, MagicalAthlete, Makuta,
            MexicanTrain, Monopoly, MouseTrap, OhHell, Parcheesi, PassThePigs, Pig, Pinochle, PopParade, PressYourLuck, PriceIsRight, Sequence, Shithead, ShutTheBox, Sorry, Spades, Spanish21, WheelOfFortune, Whist, Yahtzee,
        )

        assertEquals(premoved, Catalog.parallelStream().filter { it.offersPremoves() }.toList().toSet())
    }

    private fun <S> Game<S>.offersPremoves(): Boolean {
        val random = Random(1)
        val matches = generateSequence(Match.start(this, players.last, movesShown, seed = 1)) { it.next(random) }

        // Each lists its first long before this
        return matches.take(1_000).any { match -> match.seats.any { match.snapshot(it).premoves.isNotEmpty() } }
    }

    /** But for Mao, whose rules nobody tells. */
    @Test
    fun everyGameShowsItsRulesInPictures() {
        assertEquals(listOf(Mao), Catalog.filter { game -> game.howToPlay(Rules.DEFAULT).none { it.shows != null } })
    }

    @Test
    fun theGamesThatAreRacesSaySo() {
        leaveToCiWhenQuick()

        assertEquals(listOf(Pickup, Bs, Chardee, Coup, RatScrew, Fs, FamilyFeud, FourSouls, Jeopardy, Kemps, Mahjong, Perfection, Pictionary, PressYourLuck, PuppyRacers, Shithead, Slapjack, Snap, Speed, Spoons, TheMole, Uno, UnoNoMercy, WereDoomed, Millionaire), Catalog.parallelStream().filter { it.comesToARace() }.toList())
    }

    private fun <S> Game<S>.comesToARace(): Boolean {
        // In a few games, as one may end before it comes to that
        val matches = (1L..3L).asSequence().flatMap { seed ->
            val random = Random(1)

            generateSequence(Match.start(this, players.first, movesShown, seed)) { it.next(random) }
        }

        return matches.take(LONGEST).any { it.isRace }
    }

    private fun <S> Game<S>.ends(players: Int, seed: Long): Boolean {
        val random = Random(seed)
        var match = Match.start(this, players, movesShown, seed)

        while (match.outcome == null && match.version < PATIENCE) {
            match = match.onward ?: if (match.isTimeUp(random)) match.timeUp() else checkNotNull(match.next(random))
        }

        return match.outcome != null
    }

    private companion object {
        // Moves by which a race would have come
        const val LONGEST = 10_000

        // Moves in one game, past which nobody would wait for its end: a toy in hand makes 20 of them a second, so 25 minutes of that
        const val PATIENCE = 30_000
    }
}
