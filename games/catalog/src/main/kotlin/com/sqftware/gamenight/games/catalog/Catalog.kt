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
import com.sqftware.gamenight.games.blokus.Blokus
import com.sqftware.gamenight.games.bs.Bs
import com.sqftware.gamenight.games.boggle.Boggle
import com.sqftware.gamenight.games.boobytrap.BoobyTrap
import com.sqftware.gamenight.games.bridge.Bridge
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
import com.sqftware.gamenight.games.eelsandescalators.EelsAndEscalators
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.explodingkittens.ExplodingKittens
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
import com.sqftware.gamenight.games.mancala.Mancala
import com.sqftware.gamenight.games.mao.Mao
import com.sqftware.gamenight.games.mastermind.Mastermind
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain
import com.sqftware.gamenight.games.millionaire.Millionaire
import com.sqftware.gamenight.games.mole.TheMole
import com.sqftware.gamenight.games.monopoly.Monopoly
import com.sqftware.gamenight.games.mousetrap.MouseTrap
import com.sqftware.gamenight.games.munchkin.Munchkin
import com.sqftware.gamenight.games.netrunner.Netrunner
import com.sqftware.gamenight.games.nocca.NoccaNocca
import com.sqftware.gamenight.games.ohhell.OhHell
import com.sqftware.gamenight.games.oldmaid.OldMaid
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.paperfootball.PaperFootball
import com.sqftware.gamenight.games.parcheesi.Parcheesi
import com.sqftware.gamenight.games.patchwork.Patchwork
import com.sqftware.gamenight.games.peggame.PegGame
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
import com.sqftware.gamenight.games.regicide.Regicide
import com.sqftware.gamenight.games.resistance.Resistance
import com.sqftware.gamenight.games.reversi.Reversi
import com.sqftware.gamenight.games.ringer.Ringer
import com.sqftware.gamenight.games.shuffleboard.DeckShuffleboard
import com.sqftware.gamenight.games.shuffleboard.TableShuffleboard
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
import com.sqftware.gamenight.games.ultimate.UltimateTicTacToe
import com.sqftware.gamenight.games.triominoes.Triominoes
import com.sqftware.gamenight.games.tsuro.Tsuro
import com.sqftware.gamenight.games.twister.Twister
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

/**
 * Every game there is, by name, and then the table for any other. A new one is added here, and its picture to
 * [GamePictures]: the app offers it, and the tests over all games play it.
 */
val Catalog: List<Game<*>> = listOf(
    Abalone,
    AceyDeucey,
    Avalon,
    Baccarat,
    Backgammon,
    Balderdash,
    Bananagrams,
    BarrelOfMonkeys,
    Battleship,
    Blackjack,
    Blokus,
    Boggle,
    BoobyTrap,
    Bs,
    Bridge,
    Bunco,
    Canasta,
    CandyLand,
    CasinoWar,
    Catan,
    CatchPhrase,
    Chardee,
    Checkers,
    Chess,
    ChineseCheckers,
    ChutesAndLadders,
    ClassicWhist,
    Clue,
    Codenames,
    Concentration,
    Coup,
    Couronne,
    Craps,
    Cribbage,
    DarkTower,
    DealOrNoDeal,
    DeckShuffleboard,
    DiceJiuJitsu,
    Dominion,
    Dominoes,
    AllFives,
    DontBreakTheIce,
    DontWakeDaddy,
    DoodleBluff,
    DotsAndBoxes,
    EelsAndEscalators,
    Euchre,
    ExplodingKittens,
    FamilyFeud,
    Farkle,
    FivesAndThrees,
    Flip7,
    FourInARow,
    FourSouls,
    Fs,
    GermanWhist,
    GinRummy,
    Go,
    GoFish,
    GoldenBalls,
    Golf,
    GuessWho,
    Hanabi,
    HandsAndFeet,
    Hangman,
    Hearts,
    Hippos,
    Hive,
    HorseRacing,
    HotHoops,
    IndianPoker,
    Jenga,
    Jeopardy,
    Kemps,
    KerPlunk,
    Kickback,
    Kings,
    Labyrinth,
    LiarsDice,
    Life,
    MagicalAthlete,
    Mahjong,
    Makuta,
    Mancala,
    Mao,
    Mastermind,
    MexicanTrain,
    Millionaire,
    Monopoly,
    MouseTrap,
    Munchkin,
    TheMole,
    Netrunner,
    NoccaNocca,
    OhHell,
    OldMaid,
    PaperFootball,
    Parcheesi,
    PassThePigs,
    Patchwork,
    PegGame,
    Perfection,
    Phase10,
    Pickup,
    Pictionary,
    Pig,
    Pinochle,
    EightBall,
    NineBall,
    PopParade,
    PressYourLuck,
    PriceIsRight,
    PsychologicalJiuJitsu,
    PuppyRacers,
    Quiddler,
    RatScrew,
    Rebound,
    Regicide,
    Resistance,
    Reversi,
    Ringer,
    Risk,
    Roulette,
    Rummikub,
    Rummy,
    Scattergories,
    Scoundrel,
    Scrabble,
    SecretHitler,
    Sequence,
    ShadowTheater,
    Shithead,
    ShutTheBox,
    Simon,
    SkipBo,
    Slapjack,
    Slots,
    Snap,
    Solitaire,
    Sorry,
    Spades,
    Spanish21,
    Speed,
    Spoons,
    TableShuffleboard,
    Tens,
    ThinIce,
    ThreeCardPoker,
    TicTacToe3D,
    Triominoes,
    Tsuro,
    Twister,
    Stratego,
    UltimateTicTacToe,
    Uno,
    UnoNoMercy,
    War,
    WereDoomed,
    Werewolf,
    WheelOfFortune,
    Whist,
    Whosit,
    WoolyWilly,
    Yahtzee,
).sortedBy { it.name } + OpenPlay
