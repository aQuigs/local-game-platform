package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.games.backgammon.Backgammon
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.bridge.Bridge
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
import com.sqftware.gamenight.games.shuffleboard.DeckShuffleboard
import com.sqftware.gamenight.games.shuffleboard.TableShuffleboard
import com.sqftware.gamenight.games.rummy.Rummy
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater
import com.sqftware.gamenight.games.shithead.Shithead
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

/**
 * Every game there is, by name, and then the table for any other. A new one is added here, and its picture to
 * [GamePictures]: the app offers it, and the tests over all games play it.
 */
val Catalog: List<Game<*>> = listOf(
    Backgammon,
    Bs,
    Bridge,
    Bunco,
    Canasta,
    Checkers,
    Chess,
    ChineseCheckers,
    ClassicWhist,
    Concentration,
    Couronne,
    Cribbage,
    DeckShuffleboard,
    DiceJiuJitsu,
    Dominoes,
    AllFives,
    DoodleBluff,
    DotsAndBoxes,
    Euchre,
    FivesAndThrees,
    FourInARow,
    Fs,
    GermanWhist,
    GinRummy,
    Go,
    GoFish,
    Golf,
    HandsAndFeet,
    Hangman,
    Hearts,
    Kemps,
    Kickback,
    LiarsDice,
    Mahjong,
    Mancala,
    Mao,
    MexicanTrain,
    OhHell,
    OldMaid,
    PaperFootball,
    Pickup,
    Pig,
    Pinochle,
    EightBall,
    NineBall,
    PsychologicalJiuJitsu,
    RatScrew,
    Reversi,
    Ringer,
    Rummy,
    ShadowTheater,
    Shithead,
    ShutTheBox,
    Slapjack,
    Snap,
    Solitaire,
    Spades,
    Speed,
    Spoons,
    TableShuffleboard,
    Tens,
    TicTacToe3D,
    UltimateTicTacToe,
    War,
    Werewolf,
    Whist,
).sortedBy { it.name } + OpenPlay

/** Whether this app can show [game] at another's table of so many [players]. It may be one that it leaves out, or has for fewer. */
fun isHere(game: String, players: Int) = Catalog.any { it.name == game && players <= it.players.last }
