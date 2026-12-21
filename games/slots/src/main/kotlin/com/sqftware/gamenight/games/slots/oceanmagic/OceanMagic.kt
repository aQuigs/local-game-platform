package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.DeckKey
import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.games.slots.Slot
import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Bonus
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.random.Random

/** IGT's Ocean Magic, by the reels, lines and pays of the real one, whose bubbles come as often as in films of it. */
internal object OceanMagic : Slot {
    /** All that a spin may be for, in the order of its deck: so many times the smallest bet, and the same with Bubble Boost. */
    val WAGERS = listOf(false, true).flatMap { isBoosted -> listOf(1, 2, 3, 5, 10).map { Wager(it, isBoosted) } }

    /** How many bets there are side by side. */
    private const val ACROSS = 5

    /** After how many spins of whoever played at each bet before it is found, for its bubbles to be as those of any other. */
    private const val PLAYED = 12

    override val name = "Ocean Magic"
    override val cabinet = PrintedBoard.OCEAN_MAGIC
    override val smallestBet = Wager(times = 1, isBoosted = false).cost

    override val deck = WAGERS.withIndex().associate { (at, wager) ->
        val sheet = if (wager.isBoosted) TokenSheet.OCEANBOOSTS else TokenSheet.OCEANBETS
        val place = at % ACROSS

        Key.Bet(at) to DeckKey(
            if (wager.isBoosted) bare(4 + 47 * place, 213, 44, 40) else bare(4 + 47 * place, 185, 44, 26),
            "Bet ${wager.cost}" + if (wager.isBoosted) " with Bubble Boost" else "",
            sheet.picture(place),
            lit = sheet.picture(ACROSS + place),
        )
    } + listOf(Key.Spin to "Spin", Key.Stop to "Stop").mapIndexed { at, (key, word) -> key to DeckKey(bare(4, 256, 232, 24), word, TokenSheet.OCEANBARS.picture(at)) }

    override val worths get() = payWorths()

    override fun howToPlay(shown: (SlotScreen) -> TableView) = oceanLessons(shown)

    override fun machine(random: Random): Machine {
        val wager = Wager(times = 1, isBoosted = true)
        val waters = WAGERS.associateWith { each -> (1..PLAYED).fold(Water.STILL) { water, _ -> water.risen(each.tide(isFree = false), random).first } }

        return OceanMachine(wager, waters, standing(spun(isFree = false, random).map { it.window }, waters.getValue(wager), wager))
    }
}

private fun Wager.tide(isFree: Boolean): Tide = if (isFree) if (isBoosted) Tide.FREE_BOOSTED else Tide.FREE else if (isBoosted) Tide.BOOSTED else Tide.PLAIN

/** Where a machine is with a spin, in the order that these come. */
internal enum class Stage {
    IDLE,

    /** The reels turn, and then what they stopped on is counted. */
    TURNING,
    COUNTING,

    /** Bubbles are picked for free games, and then all that those hid is told. */
    PICKING,
    PICKED,

    /** What the free games won is told. */
    TOLD,
}

/**
 * One machine set to a [wager], with the [water] over its reels for each, and for free games that of their own. It is so many ticks from what comes next, as far
 * as that is not up to its player.
 */
internal data class OceanMachine(
    private val wager: Wager,
    private val waters: Map<Wager, Water>,
    override val screen: SlotScreen,
    override val rolls: Int = 0,
    private val stage: Stage = Stage.IDLE,
    private val left: Int = 0,
    private val freeWater: Water? = null,
) : Machine {
    override val bet: Int get() = wager.cost
    override val set get() = Key.Bet(OceanMagic.WAGERS.indexOf(wager))

    override val isRunning: Boolean get() = left > 0

    override val isIdle: Boolean get() = stage == Stage.IDLE

    /** A spin that leads to more is told of as one once that is over. */
    override val owed: Int? get() = (screen.won + screen.pays).takeIf { stage == Stage.TOLD && !isRunning || stage == Stage.COUNTING && screen.free == null && !hasBonus }

    private val hasBonus: Boolean get() = screen.lit.isNotEmpty()

    private val water: Water get() = freeWater ?: waters.getValue(wager)

    override fun keys(credits: Int): Set<Key> = when (stage) {
        Stage.IDLE -> setOfNotNull(Key.Spin.takeIf { bet <= credits }) + OceanMagic.WAGERS.indices.map(Key::Bet) - set
        Stage.TURNING -> setOfNotNull(Key.Stop.takeUnless { screen.isHurried })
        Stage.COUNTING -> setOfNotNull(Key.Spin.takeIf { owed != null && bet <= credits })
        Stage.PICKING -> setOf(Key.Bubble)
        Stage.PICKED, Stage.TOLD -> emptySet()
    }

    override fun pressed(key: Key, credits: Int, random: Random): OceanMachine = when (key) {
        is Key.Bet -> copy(wager = OceanMagic.WAGERS[key.at]).seating(credits)
        Key.Spin -> spinning(screen.copy(credits = credits - bet, won = 0), random)
        Key.Stop -> turning(screen.copy(isHurried = true))
        Key.Bubble -> popped(random)
    }

    override fun seating(credits: Int): OceanMachine = copy(screen = standing(screen.reels.map { it.window }, waters.getValue(wager), wager).copy(credits = credits))

    /** With a spin under way of a machine that says [shown] besides, one of its free games where it is in those. */
    private fun spinning(shown: SlotScreen, random: Random): OceanMachine {
        val isFree = shown.free != null
        val (after, bubbles) = water.risen(wager.tide(isFree), random)
        val reels = spun(isFree, random).zip(screen.reels) { stop, before -> Reel(stop.ring, stop.at, before.window) }

        return copy(waters = if (isFree) waters else waters + (wager to after), freeWater = after.takeIf { isFree })
            .turning(stopped(reels, after.bubbles, bubbles, wager).copy(credits = shown.credits, won = shown.won, free = shown.free))
    }

    private fun turning(shown: SlotScreen) = showing(shown, Stage.TURNING, Slots.ticks(checkNotNull(shown.times).stood))

    /** That sets its screen off anew. */
    private fun showing(shown: SlotScreen, stage: Stage, ticks: Int = 0) = copy(screen = shown, rolls = rolls + 1, stage = stage, left = ticks)

    override fun ticked(random: Random): OceanMachine {
        val later = copy(left = left - 1)

        return if (later.isRunning) later else when (stage) {
            Stage.TURNING -> later.counting()
            Stage.COUNTING -> later.goingOn(random)
            Stage.PICKED -> later.playing(random)
            else -> later
        }
    }

    /** Where nothing is won or comes next, its player may spin again at once. */
    private fun counting(): OceanMachine {
        val times = checkNotNull(screen.times)
        val rests = when {
            hasBonus -> LIT
            screen.free == null -> 0
            times.isBig -> RESTS_BIG
            else -> RESTS
        }

        return copy(stage = Stage.COUNTING, left = Slots.ticks(times.done - times.stood + rests))
    }

    private fun goingOn(random: Random): OceanMachine {
        val free = screen.free
        val banked = screen.copy(won = screen.won + screen.pays)
        val closed = banked.copy(pays = 0, lines = emptyList())

        return when {
            hasBonus -> showing(closed.copy(bonus = Bonus(PICKS[minOf(screen.lit.size, MOST_CHESTS) - CHESTS])), Stage.PICKING)
            free == null -> this
            free.played < free.of -> spinning(banked.copy(free = free.copy(played = free.played + 1)), random)
            else -> copy(freeWater = null).showing(closed.copy(free = free.copy(isOver = true)), Stage.TOLD, Slots.ticks(TELLS))
        }
    }

    private fun popped(random: Random): OceanMachine {
        val bonus = checkNotNull(screen.bonus)
        val hidden = hidden(random)
        val popped = bonus.copy(picks = bonus.picks + hidden.picks, popped = bonus.popped + hidden)
        val isOver = popped.popped.size == popped.picks

        return if (isOver) showing(screen.copy(bonus = popped.copy(isOver = true)), Stage.PICKED, Slots.ticks(SlotScreen.SHOWN + SlotScreen.OPENS + TELLS)) else showing(screen.copy(bonus = popped), Stage.PICKING)
    }

    /** The first of the free games just won, or the next once there are more. */
    private fun playing(random: Random): OceanMachine {
        val games = checkNotNull(screen.bonus).games
        val free = screen.free?.let { it.copy(played = it.played + 1, of = it.of + games) } ?: FreeGames(played = 1, of = games)

        return copy(freeWater = freeWater ?: Water.STILL).spinning(screen.copy(free = free), random)
    }

    override fun paid(): OceanMachine {
        val idle = copy(stage = Stage.IDLE, left = 0)

        // What free games won stays on the screen until the next spin
        return if (screen.free == null) idle else idle.seating(screen.credits + screen.won).let { it.copy(screen = it.screen.copy(won = screen.won)) }
    }
}

/** How many chests it takes for the bonus, past how many no more are counted, and how many bubbles each number of them picks. */
internal const val CHESTS = 3
private const val MOST_CHESTS = 5
private val PICKS = listOf(5, 10, 20)

/** Where the chests are on these [windows]. */
private fun chests(windows: List<String>): List<Int> = windows.flatMapIndexed { reel, window -> window.indices.filter { window[it] == CHEST }.map { it * REELS + reel } }

/** How many of the lines it won on it shows, one after another. */
private const val MOST_LINES = 12

/** How long the chests are lit up, a free game rests before the next, and what a round of them came to is told, in milliseconds. */
private const val LIT = 1_900
private const val RESTS = 500
private const val RESTS_BIG = 1_400
private const val TELLS = 3_200

/** What a spin for this [wager] comes to where its [reels] stop with [bubbles] over them, which came as [seen]. */
internal fun stopped(reels: List<Reel>, bubbles: List<Int>, seen: Bubbles, wager: Wager): SlotScreen {
    val windows = reels.map { it.window }
    val bursts = bubbles.filter { windows[it % REELS][it / REELS] == LOGO }
    val wilds = bubbles.toSet() + bursts.flatMap(::around)
    val wins = wins(windows, wilds, wager)

    return SlotScreen(
        reels,
        held = windows.indices.filter { chests(windows.take(it)).size >= CHESTS - 1 },
        land = windows.indices.filter { CHEST in windows[it] },
        wilds = wilds.sorted(),
        lines = wins.take(MOST_LINES),
        lit = chests(windows).takeIf { it.size >= CHESTS }.orEmpty(),
        pays = wins.sumOf { it.pays },
        bet = wager.cost,
        bubbles = seen.copy(bursts = bursts, isBoosted = wager.isBoosted),
    )
}

/** A machine that nobody has spun since it was set to this. */
private fun standing(windows: List<String>, water: Water, wager: Wager) = SlotScreen(
    windows.map { Reel(it, at = 0, from = it) },
    wilds = water.bubbles,
    bet = wager.cost,
    bubbles = Bubbles(before = water.bubbles, next = water.next, isBoosted = wager.isBoosted),
    isStill = true,
)
