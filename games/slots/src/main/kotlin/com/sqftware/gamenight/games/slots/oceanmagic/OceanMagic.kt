package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.DeckKey
import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.games.slots.Slot
import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.games.slots.bar
import com.sqftware.gamenight.table.ById
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Big
import com.sqftware.gamenight.table.SlotScreen.Bonus
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import com.sqftware.gamenight.table.SlotScreen.LineWin
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A make of IGT's Ocean Magic, which an [OceanMachine] plays from what it is: its [name], its [cabinet] with the screen at [screenCell] of it, the [grid] of its
 * reels, the [strips] that those stop on, and in free games the [freeStrips], where the first starts with bubbles under so many [freeBubbles] reels, the [lines] that
 * every spin plays and what so many alike along one pay without and with Bubble Boost, from the best down, how its bubbles come in each of its [tides], and the
 * [wagers] it takes, in the order of its deck.
 */
@Serializable(with = OceanById::class)
internal abstract class Ocean(
    override val name: String,
    override val cabinet: PrintedBoard,
    override val screenCell: PilePlace.Cell,
    val grid: Grid,
    val strips: Strips,
    val lines: List<String>,
    private val pays: List<Pays>,
    private val boostedPays: List<Pays> = pays,
    val tides: Tides,
    val wagers: List<Wager>,
    override val inPlay: Int,
    private val freeStrips: Strips = strips,
    private val freeBubbles: Int = 0,
) : Slot {
    @Transient
    private val tables = listOf(false, true).associateWith { isBoosted -> pays(isBoosted).associateBy { it.symbol } }

    @Transient
    private val usual = Wager(times = 1, isBoosted = true)

    override val smallestBet get() = wagers.first().cost

    override val worths get() = payWorths()

    override fun howToPlay(shown: Shown) = lessons(shown)

    fun pays(isBoosted: Boolean): List<Pays> = if (isBoosted) boostedPays else pays

    /** Its keys, as IGT's are on the deck under its screen, wherever that ends: its bets, those with Bubble Boost under them, and a bar to spin and stop. */
    @Transient
    override val deck = run {
        val under = screenCell.row + screenCell.rows

        wagers.withIndex().associate { (at, wager) ->
            val sheet = if (wager.isBoosted) TokenSheet.OCEANBOOSTS else TokenSheet.OCEANBETS
            val place = at % ACROSS

            Key.Bet(at) to DeckKey(
                if (wager.isBoosted) bare(4 + 47 * place, under + 33, 44, 40) else bare(4 + 47 * place, under + 5, 44, 26),
                "Bet ${wager.cost}" + if (wager.isBoosted) " with Bubble Boost" else "",
                sheet.picture(place),
                lit = sheet.picture(ACROSS + place),
            )
        } + bar(bare(4, under + 76, 232, 24), TokenSheet.OCEANBARS)
    }

    override fun machine(random: Random): Machine {
        val waters = wagers.associateWith { each -> (1..PLAYED).fold(Water.STILL) { water, _ -> water.risen(tides.of(each, isFree = false), grid, random).first } }

        return OceanMachine(this, usual, waters, standing(strips.spun(isFree = false, random).map { it.window(grid.rows) }, waters.getValue(usual), usual))
    }

    fun spun(isFree: Boolean, random: Random) = (if (isFree) freeStrips else strips).spun(isFree, random)

    // A make whose first free game starts with none draws nothing for it, for its games to be as they were
    fun firstFree(random: Random): Water = if (freeBubbles == 0) Water.STILL else Water(next = (0 until grid.reels).shuffled(random).take(freeBubbles).sorted())

    /** What each line wins on reels that stopped on these [windows] with these cells [wild], as played for a [wager], the best of them first. */
    fun wins(windows: List<String>, wild: Set<Int>, wager: Wager): List<LineWin> {
        val table = tables.getValue(wager.isBoosted)

        return lines.mapIndexedNotNull { line, rows ->
            val along = rows.mapIndexed { reel, row -> windows[reel][row.digitToInt()].takeUnless { row.digitToInt() * grid.reels + reel in wild } }
            val kind = along.firstNotNullOfOrNull { it }
            val wilds = along.takeWhile { it == null }.size
            val alike = along.takeWhile { it == null || it == kind }.size
            // Wilds alone may pay more than they do with what comes after them
            val best = listOfNotNull(table.getValue(LOGO).of(wilds, grid.reels) to wilds, table[kind]?.let { it.of(alike, grid.reels) to alike }).maxBy { (pays) -> pays }

            best.takeIf { (pays) -> pays > 0 }?.let { (pays, count) -> LineWin(line + 1, rows, count, pays * wager.times) }
        }.sortedByDescending { it.pays }
    }

    private companion object {
        /** How many bets there are side by side. */
        const val ACROSS = 5

        /** After how many spins of whoever played at each bet before it is found, for its bubbles to be as those of any other. */
        const val PLAYED = 12
    }
}

internal object OceanById : ById<Ocean>("slots.Ocean", { it.name }, { Slots.slots.filterIsInstance<Ocean>() })

/** IGT's Ocean Magic, by the reels, lines and pays of the real one, whose bubbles come as often as in films of it. */
internal data object OceanMagic : Ocean(
    "Ocean Magic",
    PrintedBoard.OCEAN_MAGIC,
    bare(4, 34, 232, 146),
    Grid(reels = 5, rows = 4),
    oceanMagicStrips,
    oceanMagicLines,
    oceanMagicPays(isBoosted = false),
    oceanMagicPays(isBoosted = true),
    // As counted over some 1,000 spins, and a little more, for what is paid back to be within what IGT says
    Tides(plain = Tide(0.028), boosted = Tide(0.0245, blows = 0.17, mean = 1.75), free = Tide(0.0726), freeBoosted = Tide(0.0726, blows = 0.233, mean = 1.5)),
    // So many times the smallest bet, and the same with Bubble Boost
    wagers = listOf(false, true).flatMap { isBoosted -> listOf(1, 2, 3, 5, 10).map { Wager(it, isBoosted) } },
    inPlay = 7,
)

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
@Serializable
internal data class OceanMachine(
    private val ocean: Ocean,
    private val wager: Wager,
    private val waters: Map<Wager, Water>,
    override val screen: SlotScreen,
    override val rolls: Int = 0,
    private val stage: Stage = Stage.IDLE,
    private val left: Int = 0,
    private val freeWater: Water? = null,
) : Machine {
    override val bet: Int get() = wager.cost
    override val set get() = Key.Bet(ocean.wagers.indexOf(wager))

    override val isRunning: Boolean get() = left > 0

    override val isIdle: Boolean get() = stage == Stage.IDLE

    /** With only as much of each reel as shows, since every phone is sent every machine. */
    override val aside get() = screen.copy(reels = screen.reels.map { Reel(it.window + it.from, at = 0, from = it.from) }, lines = emptyList(), isAside = true)

    override val freeGames: Int? get() = screen.bonus?.takeIf { it.isOver }?.games

    /** A spin that leads to more is told of as one once that is over. */
    override val owed: Int? get() = (screen.won + screen.pays).takeIf { stage == Stage.TOLD && !isRunning || stage == Stage.COUNTING && screen.free == null && !hasBonus }

    private val hasBonus: Boolean get() = screen.lit.isNotEmpty()

    private val water: Water get() = freeWater ?: waters.getValue(wager)

    override fun keys(credits: Int): Set<Key> = when (stage) {
        Stage.IDLE -> setOfNotNull(Key.Spin.takeIf { bet <= credits }) + ocean.wagers.indices.map(Key::Bet) - set
        Stage.TURNING -> setOfNotNull(Key.Stop.takeUnless { screen.isHurried })
        Stage.COUNTING -> setOfNotNull(Key.Spin.takeIf { owed != null && bet <= credits })
        Stage.PICKING -> setOf(Key.Bubble)
        Stage.PICKED, Stage.TOLD -> emptySet()
    }

    override fun pressed(key: Key, credits: Int, random: Random): OceanMachine = when (key) {
        is Key.Bet -> copy(wager = ocean.wagers[key.at]).seating(credits)
        Key.Spin -> spinning(screen.copy(credits = credits - bet, won = 0), random)
        Key.Stop -> turning(screen.copy(isHurried = true))
        Key.Bubble -> popped(random)
        Key.Start, Key.Next -> error("$key is not on its deck")
    }

    override fun seating(credits: Int): OceanMachine = copy(screen = ocean.standing(screen.reels.map { it.window }, waters.getValue(wager), wager).copy(credits = credits))

    /** With a spin under way of a machine that says [shown] besides, one of its free games where it is in those. */
    private fun spinning(shown: SlotScreen, random: Random): OceanMachine {
        val isFree = shown.free != null
        val (after, bubbles) = water.risen(ocean.tides.of(wager, isFree), ocean.grid, random)
        val reels = ocean.spun(isFree, random).zip(screen.reels) { stop, before -> Reel(stop.ring, stop.at, before.window) }

        return copy(waters = if (isFree) waters else waters + (wager to after), freeWater = after.takeIf { isFree })
            .turning(ocean.stopped(reels, after, bubbles, wager).copy(credits = shown.credits, won = shown.won, free = shown.free))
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

        return copy(freeWater = freeWater ?: ocean.firstFree(random)).spinning(screen.copy(free = free), random)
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
private fun chests(windows: List<String>): List<Int> = windows.flatMapIndexed { reel, window -> window.indices.filter { window[it] == CHEST }.map { it * windows.size + reel } }

/** How many of the lines it won on it shows, one after another. */
private const val MOST_LINES = 12

/** How long the chests are lit up, a free game rests before the next, and what a round of them came to is told, in milliseconds. */
private const val LIT = 1_900
private const val RESTS = 500
private const val RESTS_BIG = 1_400
private const val TELLS = 3_200

/**
 * What a spin for this [wager] comes to where its [reels] stop with the bubbles of this [water] over them, which came as [seen]. A bubble on a logo turns all around
 * it wild, and a big one all beside it.
 */
internal fun Ocean.stopped(reels: List<Reel>, water: Water, seen: Bubbles, wager: Wager): SlotScreen {
    val windows = reels.map { it.window }
    fun isLogo(cell: Int) = windows[cell % grid.reels][cell / grid.reels] == LOGO
    val bursts = water.bubbles.filter(::isLogo)
    val bigBursts = water.big.filter { grid.big(it).any(::isLogo) }
    val wilds = water.bubbles.toSet() + water.big.flatMap(grid::big) + bursts.flatMap(grid::around) + bigBursts.flatMap(grid::beside)
    val wins = wins(windows, wilds, wager)

    return SlotScreen(
        reels,
        held = windows.indices.filter { reel -> windows.take(reel).sumOf { window -> window.count { it == CHEST } } >= CHESTS - 1 },
        land = windows.indices.filter { CHEST in windows[it] },
        wilds = wilds.sorted(),
        lines = wins.take(MOST_LINES),
        lit = chests(windows).takeIf { it.size >= CHESTS }.orEmpty(),
        pays = wins.sumOf { it.pays },
        bet = wager.cost,
        bubbles = seen.copy(bursts = bursts, big = seen.big.copy(bursts = bigBursts), isBoosted = wager.isBoosted),
        cabinet = cabinet,
    )
}

/** A machine that nobody has spun since it was set to this. */
private fun Ocean.standing(windows: List<String>, water: Water, wager: Wager) = SlotScreen(
    windows.map { Reel(it, at = 0, from = it) },
    wilds = water.bubbles + water.big.flatMap(grid::big),
    bet = wager.cost,
    bubbles = Bubbles(before = water.bubbles, next = water.next, big = Big(before = water.big), isBoosted = wager.isBoosted),
    cabinet = cabinet,
    isStill = true,
)
