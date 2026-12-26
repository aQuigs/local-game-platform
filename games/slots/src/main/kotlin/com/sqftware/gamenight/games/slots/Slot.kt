package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.games.slots.money.MoneyMachine
import com.sqftware.gamenight.games.slots.oceanmagic.OceanMachine
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.OneOf
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Worth
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Looks closely at what is on the screen of a cabinet. */
internal typealias Shown = (Prop) -> TableView

/** A make of slot machine that a table can choose to play. A state is kept by how it is written, so each is a `data object`, or that would be another each time the app runs. */
internal interface Slot {
    val name: String

    /** Its cabinet, with its [deck] of keys under the screen, which lies at [screenCell] of it. */
    val cabinet: PrintedBoard
    val deck: Map<Key, DeckKey>
    val screenCell: PilePlace.Cell

    /** The least that a spin costs. */
    val smallestBet: Int

    /** After how many moves of it How to play opens. */
    val inPlay: Int

    /** One as whoever played it last left it. */
    fun machine(random: Random): Machine

    /** How it wins, as [shown] on the screen of its cabinet. */
    fun howToPlay(shown: Shown): List<Lesson>

    /** What each of its symbols pays at the smallest bet, or each of its bets, where there is more to tell than its reels show. */
    val worths: List<Worth> get() = emptyList()
}

internal object AnyMachine : OneOf<Machine>("slots.Machine", Machine::class, OceanMachine::class to OceanMachine.serializer(), MoneyMachine::class to MoneyMachine.serializer())

/** One slot machine, whoever plays it, as a value. */
@Serializable(with = AnyMachine::class)
internal interface Machine {
    /** What a spin at it costs, and the key that it is set so by, which stays lit. */
    val bet: Int
    val set: Key

    /** All that it shows, as its player sees it and small beside the others, and how many times that has set off anew. */
    val screen: Prop
    val aside: Prop
    val rolls: Int

    /** Whether something in it goes on by itself, as its reels turn, a [Slots.TICK] at a time. */
    val isRunning: Boolean

    /** What its last spin came to with all that this led to, until its player is [paid], or null while that is yet to be known. */
    val owed: Int?

    /** Whether its player may leave it, or play for more or less: nothing is under way or [owed]. */
    val isIdle: Boolean

    /** Whether its last spin led to another of some reels, and how many free games it has won, once that is known. */
    val isRespun: Boolean get() = false
    val freeGames: Int? get() = null

    /** What a player with so many [credits] can press now. */
    fun keys(credits: Int): Set<Key>

    /** With one of its [keys] pressed by a player who has so many [credits]. A spin costs its [bet] of those. */
    fun pressed(key: Key, credits: Int, random: Random): Machine

    fun ticked(random: Random): Machine

    fun paid(): Machine

    /** As a player with so many [credits] sits down at it. */
    fun seating(credits: Int): Machine
}

/** What a player presses on a machine. */
@Serializable
internal sealed interface Key {
    /** Sets it to the bet at that place among those on its deck. */
    @Serializable
    data class Bet(val at: Int) : Key

    @Serializable
    data object Spin : Key
    @Serializable
    data object Stop : Key

    /** Starts the free games that a spin has won, and goes on to what comes after one of them, which costs nothing. */
    @Serializable
    data object Start : Key
    @Serializable
    data object Next : Key

    /** On its screen, not on its deck. */
    @Serializable
    data object Bubble : Key
}

/** A key at [cell] of a cabinet, which does what its [word] says, as the [Token.picture] it has while it can be pressed, or is [lit] for being what the machine is set to. */
internal class DeckKey(val cell: PilePlace.Cell, val word: String, val picture: Int, val lit: Int? = null)

/** The bar at [cell] that spins the reels, and stops them while they turn. */
internal fun bar(cell: PilePlace.Cell, sheet: TokenSheet): Map<Key, DeckKey> = mapOf(Key.Spin to DeckKey(cell, "Spin", sheet.picture(0)), Key.Stop to DeckKey(cell, "Stop", sheet.picture(1)))
