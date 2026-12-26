package com.sqftware.gamenight.games.slots.money

import com.sqftware.gamenight.games.slots.DeckKey
import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.games.slots.Slot
import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.table.ById
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.TokenSheet
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** What a spin [costs], and how many reels it plays. */
@Serializable
internal data class Bet(val costs: Int, val reels: Int)

/** A make that a [MoneyMachine] plays from what it is: its [rings], what can be [bet][bets], how it is [spun], and what that may lead to. */
@Serializable(with = MoneySlotById::class)
internal abstract class MoneySlot(
    override val name: String,
    override val cabinet: PrintedBoard,
    override val screenCell: PilePlace.Cell,
    val rings: List<String>,
    val bets: List<Bet>,
) : Slot {
    override val smallestBet get() = bets.first().costs

    /** How many free games it wins at a time, if any. */
    @Transient
    open val freeGames = 0

    /** A place that [reel] may stop at, so many of which there are for each time it is drawn. */
    abstract fun stop(reel: Int, random: Random): Int

    /** Reels that are [set] to a bet, with a spin of them. */
    abstract fun spun(set: MoneyReels, random: Random): MoneyReels

    /** What free games go on with after what its reels have [shown]. */
    open fun next(shown: MoneyReels, random: Random): MoneyReels = shown

    /** One that nobody has spun since it was set to this. */
    fun standing(bet: Bet, at: List<Int>, credits: Int) = MoneyReels(cabinet, rings, at, bet.reels, bet.costs, credits = credits)

    /** Its bets in [keys], each in a [cell] of its own, and [bar] under them. */
    protected fun deck(keys: TokenSheet, bar: Map<Key, DeckKey>, cell: (Int) -> PilePlace.Cell): Map<Key, DeckKey> =
        bets.withIndex().associate { (at, bet) -> Key.Bet(at) to DeckKey(cell(at), "Bet ${bet.costs}", keys.picture(at), lit = keys.picture(bets.size + at)) } + bar

    // Set to all of its reels, as most play it, for the least that those cost
    override fun machine(random: Random): Machine =
        bets.first { it.reels == bets.last().reels }.let { all -> MoneyMachine(this, all, standing(all, List(all.reels) { stop(it, random) }, credits = 0)) }
}

internal object MoneySlotById : ById<MoneySlot>("slots.MoneySlot", { it.name }, { Slots.slots.filterIsInstance<MoneySlot>() })

/** One machine set to a [wager], whose screen has [gone] for so many ticks since it set off, or null once what that came to is paid. */
@Serializable
internal data class MoneyMachine(
    private val slot: MoneySlot,
    private val wager: Bet,
    override val screen: MoneyReels,
    override val rolls: Int = 0,
    private val gone: Int? = null,
) : Machine {
    override val bet: Int get() = wager.costs
    override val set get() = Key.Bet(slot.bets.indexOf(wager))
    override val isRunning: Boolean get() = gone != null && gone < rests + Slots.ticks((if (leadsOn) screen.millis else screen.done) - screen.rests)
    override val isIdle: Boolean get() = gone == null
    override val owed: Int? get() = screen.pays.takeIf { gone != null && gone >= rests && !leadsOn }
    // Bills that go on growing for long are not to be seen on one so small, which would be drawn all that time
    override val aside get() = screen.copy(isAside = true, grows = 0)
    override val isRespun: Boolean get() = screen.spins.size > 1
    override val freeGames: Int? get() = slot.freeGames.takeIf { screen.isTelling }

    private val rests: Int get() = Slots.ticks(screen.rests).coerceAtLeast(1)

    /** Whether what its reels have shown leads to more before any of it is paid, as free games. */
    private val leadsOn: Boolean get() = screen.free?.isOver?.not() ?: screen.isBonus

    /** Whether it has free games that its player is yet to start. */
    private val awaits: Boolean get() = screen.free?.played == 0

    // Nothing is to be stopped until the reels spin again, so that a tap meant for one spin does not stop the next. A long count is over once its player goes on, but
    // a free game that lost goes on too soon for that
    override fun keys(credits: Int): Set<Key> = when {
        gone != null && gone < rests -> setOfNotNull(Key.Stop.takeIf { under(Slots.millis(gone))?.let { (at, spin) -> at == 0 || spin.from <= Slots.millis(gone) } == true })
        leadsOn -> setOfNotNull(if (awaits) Key.Start else Key.Next.takeIf { screen.pays > 0 || screen.isTelling })
        else -> setOfNotNull(Key.Spin.takeIf { bet <= credits }) + slot.bets.indices.map(Key::Bet) - set
    }

    override fun pressed(key: Key, credits: Int, random: Random): MoneyMachine = when (key) {
        is Key.Bet -> copy(wager = slot.bets[key.at]).seating(credits)
        Key.Spin -> turning(slot.spun(slot.standing(wager, screen.places, credits - bet), random))
        Key.Start, Key.Next -> turning(slot.next(screen, random))
        else -> turning(stopped(Slots.millis(checkNotNull(gone))))
    }

    override fun seating(credits: Int): MoneyMachine = copy(screen = slot.standing(wager, screen.places, credits), gone = null)

    /** That sets its screen off anew. */
    private fun turning(shown: MoneyReels) = copy(screen = shown, rolls = rolls + 1, gone = 0)

    /** The one of its spins that is under way after so many [millis], or next. */
    private fun under(millis: Int): IndexedValue<ReelSpin>? = screen.spins.withIndex().firstOrNull { (_, spin) -> spin.rests > millis }

    /** With the reels that still turn after so many [millis] stopped at once, and what they lead to as long after that as it would have been. */
    private fun stopped(millis: Int): MoneyReels {
        val (at, spin) = checkNotNull(under(millis))
        val now = spin.copy(from = 0, stops = spin.stops.map { if (it > millis) 0 else ReelSpin.STANDS })
        val later = screen.spins.drop(at + 1).map { next -> next.copy(from = next.from - spin.rests, stops = next.stops.map { if (it == ReelSpin.STANDS) it else it - spin.rests }) }

        return screen.copy(from = spin.at, spins = listOf(now) + later)
    }

    override fun ticked(random: Random): MoneyMachine {
        val later = copy(gone = checkNotNull(gone) + 1)

        return if (later.isRunning || !leadsOn || awaits) later else turning(slot.next(screen, random))
    }

    // A count that is cut short sets its screen off anew, for it not to be heard on
    override fun paid(): MoneyMachine = copy(rolls = if (isRunning) rolls + 1 else rolls, gone = null)
}
