package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.games.abalone.Abalone
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey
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
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.bunco.Bunco
import com.sqftware.gamenight.games.candyland.CandyLand
import com.sqftware.gamenight.games.casinowar.CasinoWar
import com.sqftware.gamenight.games.catan.Catan
import com.sqftware.gamenight.games.catchphrase.CatchPhrase
import com.sqftware.gamenight.games.checkers.Checkers
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.chinesecheckers.ChineseCheckers
import com.sqftware.gamenight.games.chutesandladders.ChutesAndLadders
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.codenames.Codenames
import com.sqftware.gamenight.games.concentration.Concentration
import com.sqftware.gamenight.games.coup.Coup
import com.sqftware.gamenight.games.craps.Craps
import com.sqftware.gamenight.games.cribbage.Cribbage
import com.sqftware.gamenight.games.darktower.DarkTower
import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu
import com.sqftware.gamenight.games.dominoes.Dominoes
import com.sqftware.gamenight.games.dontbreaktheice.DontBreakTheIce
import com.sqftware.gamenight.games.dontwakedaddy.DontWakeDaddy
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.familyfeud.FamilyFeud
import com.sqftware.gamenight.games.farkle.Farkle
import com.sqftware.gamenight.games.flip7.Flip7
import com.sqftware.gamenight.games.fourinarow.FourInARow
import com.sqftware.gamenight.games.fs.Fs
import com.sqftware.gamenight.games.ginrummy.GinRummy
import com.sqftware.gamenight.games.go.Go
import com.sqftware.gamenight.games.gofish.GoFish
import com.sqftware.gamenight.games.goldenballs.GoldenBalls
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.games.guesswho.GuessWho
import com.sqftware.gamenight.games.handsandfeet.HandsAndFeet
import com.sqftware.gamenight.games.hangman.Hangman
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.hippos.Hippos
import com.sqftware.gamenight.games.hothoops.HotHoops
import com.sqftware.gamenight.games.indianpoker.IndianPoker
import com.sqftware.gamenight.games.jeopardy.Jeopardy
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu
import com.sqftware.gamenight.games.kerplunk.KerPlunk
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.labyrinth.Labyrinth
import com.sqftware.gamenight.games.liarsdice.LiarsDice
import com.sqftware.gamenight.games.life.Life
import com.sqftware.gamenight.games.mahjong.Mahjong
import com.sqftware.gamenight.games.makuta.Makuta
import com.sqftware.gamenight.games.mao.Mao
import com.sqftware.gamenight.games.mancala.Mancala
import com.sqftware.gamenight.games.mastermind.Mastermind
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.millionaire.Millionaire
import com.sqftware.gamenight.games.mole.TheMole
import com.sqftware.gamenight.games.monopoly.Monopoly
import com.sqftware.gamenight.games.nocca.NoccaNocca
import com.sqftware.gamenight.games.oldmaid.OldMaid
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.paperfootball.PaperFootball
import com.sqftware.gamenight.games.perfection.Perfection
import com.sqftware.gamenight.games.phase10.Phase10
import com.sqftware.gamenight.games.pickup.Pickup
import com.sqftware.gamenight.games.pictionary.Pictionary
import com.sqftware.gamenight.games.pig.PassThePigs
import com.sqftware.gamenight.games.pig.Pig
import com.sqftware.gamenight.games.popparade.PopParade
import com.sqftware.gamenight.games.priceisright.PriceIsRight
import com.sqftware.gamenight.games.puppyracers.PuppyRacers
import com.sqftware.gamenight.games.ratscrew.RatScrew
import com.sqftware.gamenight.games.rebound.Rebound
import com.sqftware.gamenight.games.resistance.Resistance
import com.sqftware.gamenight.games.reversi.Reversi
import com.sqftware.gamenight.games.ringer.Ringer
import com.sqftware.gamenight.games.risk.Risk
import com.sqftware.gamenight.games.roulette.Roulette
import com.sqftware.gamenight.games.rummikub.Rummikub
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.scrabble.Scrabble
import com.sqftware.gamenight.games.sequence.Sequence
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.shutthebox.ShutTheBox
import com.sqftware.gamenight.games.simon.Simon
import com.sqftware.gamenight.games.skipbo.SkipBo
import com.sqftware.gamenight.games.slapjack.Slapjack
import com.sqftware.gamenight.games.snap.Snap
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.sorry.Sorry
import com.sqftware.gamenight.games.spades.Spades
import com.sqftware.gamenight.games.speed.Speed
import com.sqftware.gamenight.games.spoons.Spoons
import com.sqftware.gamenight.games.stratego.Stratego
import com.sqftware.gamenight.games.triominoes.Triominoes
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.games.ultimate.UltimateTicTacToe
import com.sqftware.gamenight.games.uno.Uno
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.werewolf.Werewolf
import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune
import com.sqftware.gamenight.games.whist.Whist
import com.sqftware.gamenight.games.whosit.Whosit
import com.sqftware.gamenight.games.yahtzee.Yahtzee
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.LONGEST_SAID
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.isTimeUp
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    /** Players run from a computer choose so, and have to come to the end of whatever game they are dealt, but for those that take more sense than that: in Whosit, they would have to work out who everybody is, in Monopoly, what to trade and build on, in Risk, where to mass their armies, in Catan, what to build and trade for, in Dark Tower, which way to go, in Abalone, which marbles to push, in Quest for Makuta, which keys to keep and which Rahi to leave alone, and in Mao, what rules nobody tells them. */
    @Test
    fun playersWithSomeSenseFinishEveryGame() {
        for (game in Catalog - setOf(Abalone, Catan, DarkTower, Makuta, Mao, Monopoly, Risk, Whosit)) {
            for (players in game.players) {
                for (seed in 1L..2L) {
                    assertTrue("${game.name}, $players players, seed $seed", game.ends(players, seed))
                }
            }
        }
    }

    /** Each move made at its version and not only tried, as a rule or the shuffle may have changed since it was made, and nothing said of one too long to read under the table. */
    @Test
    fun everyRecordedGameStillPlaysAndIsToldInShortLines() {
        assertTrue("Mao's rules are never told", Mao.inPlay is MidGame)
        for (game in Catalog) {
            val recording = game.inPlay as? Recording ?: continue

            assertTrue("${game.name} opens with the game under way", recording.still in 1..recording.moves.size)
            assertNotNull("${game.name} no longer plays as recorded: make it again with ${game.remake(recording)}, then write its lines", game.replayed(recording))
            assertEquals(game.name, emptyList<String>(), (listOf(recording.said) + recording.moves.map { it.said }).filter { it.length > LONGEST_SAID })
            assertTrue("${game.name} says something of its deal and first move", recording.said.isNotBlank() && recording.moves.first().said.isNotBlank())
        }
    }

    /** How to make its [recording] again once it no longer plays, with the notices it has to show in place of the dots. */
    private fun Game<*>.remake(recording: Recording) = "./gradlew -q :tools:recorder:run --args='${name.lowercase()} ${recording.seats} ${recording.moves.size} 1..100000 ...'"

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
    fun aGameOfTurnsIsPlayedOnOnePhonePassedAroundWhereSeatsHaveSecretsOrASheetToWriteOn() {
        val (passed, open) = Catalog.filter { it.takesTurns }.partition { it.isPassedAround }

        assertEquals(listOf(Abalone, AceyDeucey, Backgammon, BarrelOfMonkeys, Blackjack, BoobyTrap, CandyLand, Checkers, Chess, ChineseCheckers, ChutesAndLadders, Concentration, DontBreakTheIce, DontWakeDaddy, DotsAndBoxes, FourInARow, Go, Golf, KerPlunk, Mancala, NoccaNocca, PaperFootball, Rebound, Reversi, Ringer, Simon, Sorry, Spanish21, PopParade, Twister, UltimateTicTacToe, War), open)
        assertEquals(listOf(Battleship, Makuta, Bridge, Bunco, Catan, CatchPhrase, Clue, Cribbage, DarkTower, DealOrNoDeal, DiceJiuJitsu, Dominoes, Euchre, Farkle, Flip7, GinRummy, GoFish, GuessWho, HandsAndFeet, Hangman, Hearts, IndianPoker, Kings, Whist, LiarsDice, Life, Mastermind, MexicanTrain, Monopoly, OldMaid, PassThePigs, Phase10, Pig, PsychologicalJiuJitsu, Risk, Rummikub, Rummy, Scrabble, Sequence, Shithead, ShutTheBox, SkipBo, Spades, Stratego, PriceIsRight, Triominoes, WheelOfFortune, Whosit, Yahtzee), passed)
    }

    @Test
    fun theGamesPlayedWithoutTurnsSaySo() {
        assertEquals(listOf(Pickup, Bs, Baccarat, Balderdash, Bananagrams, Boggle, CasinoWar, Codenames, Coup, Craps, DoodleBluff, RatScrew, Fs, FamilyFeud, GoldenBalls, HotHoops, Hippos, Jeopardy, Labyrinth, Mahjong, Mao, Perfection, Pictionary, PuppyRacers, Roulette, Slapjack, Snap, Solitaire, Speed, Spoons, TheMole, Resistance, Uno, Werewolf, Millionaire, OpenPlay), Catalog.filterNot { it.takesTurns })
    }

    @Test
    fun theGamesNobodyWatchesAreNamedHere() {
        assertEquals(setOf(Bananagrams, Boggle, CasinoWar, Fs, Millionaire, Monopoly, Perfection, Solitaire, TheMole), Catalog.filterNot { it.isWatched }.toSet())
    }

    @Test
    fun theGamesThatOfferPremovesAreNamedHere() {
        val premoved = setOf(
            Backgammon, Battleship, Blackjack, Bridge, Bunco, CandyLand, Catan, ChutesAndLadders, Clue, Cribbage, DiceJiuJitsu, DontWakeDaddy, Euchre, Farkle, Hearts, Life, Makuta,
            MexicanTrain, Monopoly, PassThePigs, Pig, PopParade, ShutTheBox, Sorry, Spades, Spanish21, Whist, Yahtzee,
        )

        assertEquals(premoved, Catalog.filter { it.offersPremoves() }.toSet())
    }

    private fun <S> Game<S>.offersPremoves(): Boolean {
        val random = Random(1)
        val matches = generateSequence(Match.start(this, players.last, movesShown, seed = 1)) { it.next(random) }

        // Each lists its first long before this
        return matches.take(1_000).any { match -> match.seats.any { match.snapshot(it).premoves.isNotEmpty() } }
    }

    /** But for Mao, whose rules nobody tells. */
    @Test
    fun everyGameShowsItsRulesInPicturesButThoseYetToBeDrawn() {
        val inWords = Catalog.filter { game -> game.howToPlay(Rules.DEFAULT).none { it.shows != null } }

        assertEquals(YET_TO_BE_DRAWN, (inWords - Mao).map { it.name }.toSet())
    }

    @Test
    fun theGamesThatAreRacesSaySo() {
        assertEquals(listOf(Pickup, Bs, Coup, RatScrew, Fs, FamilyFeud, Jeopardy, Mahjong, Perfection, Pictionary, PuppyRacers, Shithead, Slapjack, Snap, Speed, Spoons, TheMole, Uno, Millionaire), Catalog.filter { it.comesToARace() })
    }

    private fun <S> Game<S>.comesToARace(): Boolean {
        val random = Random(1)
        val matches = generateSequence(Match.start(this, players.first, movesShown, seed = 1)) { it.next(random) }

        return matches.take(LONGEST).any { it.isRace }
    }

    private fun <S> Game<S>.ends(players: Int, seed: Long): Boolean {
        val random = Random(seed)
        var match = Match.start(this, players, movesShown, seed)

        while (match.outcome == null && match.version < PATIENCE) {
            match = match.onward ?: if (match.isTimeUp(random)) match.timeUp() else match.able.random(random).let { seat ->
                checkNotNull(match.play(seat, checkNotNull(match.snapshot(seat).sensibleMove(random)), match.version))
            }
        }

        return match.outcome != null
    }

    private companion object {
        // Moves in one game by which a race would have come
        const val LONGEST = 10_000

        // Moves in one game, past which nobody would wait for its end: a toy in hand makes 20 of them a second, so 25 minutes of that
        const val PATIENCE = 30_000

        /** From before rules were drawn. It only gets shorter: a new game has its pictures from the start. */
        val YET_TO_BE_DRAWN = setOf(
            "52 Card Pickup", "Abalone", "Acey Deucey", "BS", "Baccarat", "Backgammon", "Balderdash", "Bananagrams", "Barrel of Monkeys",
            "Battleship", "Bionicle: Quest for Makuta", "Blackjack", "Boggle", "Booby Trap", "Bridge", "Bunco", "Candy Land", "Casino War",
            "Catch Phrase", "Checkers", "Chinese Checkers", "Chutes and Ladders", "Clue", "Codenames", "Concentration", "Coup", "Craps", "Cribbage",
            "Dark Tower", "Deal or No Deal", "Dice Jiu-Jitsu", "Dominoes", "Don't Break the Ice", "Don't Wake Daddy", "Doodle Bluff",
            "Dots and Boxes", "Egyptian Rat Screw", "Euchre", "FS", "Family Feud", "Farkle", "Flip 7", "Four in a Row", "Gin Rummy", "Go", "Go Fish",
            "Golden Balls", "Golf", "Guess Who", "Hands and Feet", "Hangman", "Hearts", "Hot Hoops", "Hungry Hungry Hippos", "Indian Poker", "Jeopardy!",
            "KerPlunk", "Kings in the Corner", "Knockout Whist", "Labyrinth", "Liar's Dice", "Life", "Mahjong", "Mancala", "Mastermind",
            "Mexican Train", "Monopoly", "Nocca Nocca", "Old Maid", "Open Table", "Paper Football", "Pass the Pigs", "Perfection", "Phase 10",
            "Pictionary", "Pig", "Psychological Jiu-Jitsu", "Puppy Racers", "Rebound", "Reversi", "Ringer", "Risk", "Roulette", "Rummikub", "Rummy",
            "Scrabble", "Sequence", "Shut the Box", "Simon", "Skip-Bo", "Slapjack", "Snap", "Solitaire", "Sorry!", "Spades", "Spanish 21", "Speed",
            "Spoons", "Stratego", "The Mole", "The Price Is Right", "The Resistance", "Triominoes", "Trouble", "Twister", "Ultimate Tic-Tac-Toe",
            "Uno", "War", "Werewolf", "Wheel of Fortune", "Who Wants to Be a Millionaire", "Whosit?",
        )
    }
}
