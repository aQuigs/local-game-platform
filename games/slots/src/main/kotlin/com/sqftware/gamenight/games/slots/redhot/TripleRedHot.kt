package com.sqftware.gamenight.games.slots.redhot

import com.sqftware.gamenight.games.slots.DeckKey
import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Shown
import com.sqftware.gamenight.games.slots.Weights
import com.sqftware.gamenight.games.slots.bar
import com.sqftware.gamenight.games.slots.money.Bet
import com.sqftware.gamenight.games.slots.money.MoneySlot
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BLANK
import com.sqftware.gamenight.table.MoneyReels.Companion.BONUS
import com.sqftware.gamenight.table.MoneyReels.Companion.LINE_EVERY
import com.sqftware.gamenight.table.MoneyReels.Companion.WILD
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import com.sqftware.gamenight.table.SlotScreen.LineWin
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.random.Random

/** What three of each symbol along a line pay for a credit on it: as many red sevens as that, a blue one or a white one. */
internal val SEVENS = mapOf('3' to 150, '2' to 80, '1' to 40, 'b' to 25, 'w' to 20)

/** The same of three wilds, of any sevens, and of one wild or two beside anything. */
internal const val TOP = 20_000
internal const val ANY = 5
internal val WILDS = listOf(0, 2, 10)

/** How many free games a bonus on every reel wins, and how many there are at most. */
internal const val FREE = 7
internal const val MOST = 700

/**
 * IGT's Triple Red Hot 7s Free Games with Spitfire Multipliers. Its reels, how often each stops where, and what it pays are as IGT's own online game has them. How often a free game
 * pays how many times as much is as counted in films of 182 of them, evened out for it to pay back the 96.13% that IGT states.
 */
internal data object TripleRedHot : MoneySlot(
    "Triple Red Hot 7s",
    PrintedBoard.TRIPLE_RED_HOT,
    bare(0, 62, 240, 150),
    // From the top down
    rings = listOf("-1-2-*-3-w-T-b-3-*-2-1", "-b-w-*-1-3-T-2-1-*-w-b", "-b-w-*-1-3-T-2-*-b-w-b"),
    bets = (1..5).map { Bet(costs = it * LINES, reels = 3) },
) {
    /** How often each place of a ring stops on the middle row, of so many. */
    val often = listOf(
        "11 10 9 6 3 5 7 4 1 1 1 1 1 1 1 4 7 5 3 6 9 10",
        "37 26 14 17 20 15 10 10 10 10 10 10 10 10 10 10 10 15 20 17 14 25",
        "10 12 15 16 9 5 1 1 1 1 1 1 1 1 1 5 9 17 16 15 22 12",
    ).map { it.split(' ').map(String::toInt) }
    private val stops = often.map(::Weights)

    /** How often a free game pays from 2 to 7 times as much, of a thousand. */
    val times = listOf(450, 251, 131, 90, 39, 39)
    private val multipliers = Weights(times)

    /** The rows of its lines on each reel: the middle, the top, the foot, and both ways across. */
    private val lines = listOf("111", "000", "222", "012", "210")

    override val inPlay = 59

    override val freeGames = FREE

    override val worths = redHotWorths()

    override val deck = bare(4, 248, 232, 28).let { bar ->
        deck(TokenSheet.REDHOTKEYS, bar(bar, TokenSheet.REDHOTBARS)) { at -> bare(4 + 47 * at, 216, 44, 28) } +
            mapOf(Key.Start to DeckKey(bar, "Start free games", TokenSheet.REDHOTBARS.picture(2)), Key.Next to DeckKey(bar, "Next", TokenSheet.REDHOTBARS.picture(3)))
    }

    override fun howToPlay(shown: Shown) = redHotLessons(shown)

    /** Its top row, which is the place before the one that stops on the middle. */
    override fun stop(reel: Int, random: Random) = (stops[reel].draw(random) - 1).mod(rings[reel].length)

    /**
     * What these [letters] along a line pay for a credit on it, in a game that pays so many [times] as much. A wild stands for any seven, and triples what those pay.
     * IGT's rules say that only three wilds are never worth more in a free game, though its server's paytable marks them as if they were.
     */
    fun pays(letters: String, times: Int = 1): Int {
        val wilds = letters.count { it == WILD }
        val sevens = letters.filter { it != WILD }.toSet()

        return when {
            wilds == letters.length -> TOP
            sevens.any { it == BLANK || it == BONUS } -> WILDS[wilds] * times
            else -> (sevens.singleOrNull()?.let(SEVENS::getValue) ?: ANY) * TRIPLES[wilds] * times
        }
    }

    override fun spun(set: MoneyReels, random: Random) = spun(set.from.indices.map { stop(it, random) }, set)

    /** Reels that are [set] to a bet, or to one of their free games, with a spin that stops [at] these places. */
    fun spun(at: List<Int>, set: MoneyReels): MoneyReels {
        val times = set.free?.times ?: 1
        val setsOff = if (set.free?.played == 1) SETS_OFF else 0
        val columns = at.mapIndexed(set::column)
        val wins = lines.mapIndexedNotNull { line, rows ->
            val pays = pays(rows.mapIndexed { reel, row -> columns[reel][row.digitToInt()] }.joinToString(""), times) * set.bet / LINES

            if (pays == 0) null else LineWin(line + 1, rows, count = rows.length, pays)
        }.sortedByDescending { it.pays }
        val spin = ReelSpin(at, STOPS.mapIndexed { reel, stop -> setsOff + stop + if (reel == 2 && columns.take(2).all { BONUS in it }) HELD else 0 }, from = setsOff)
        val shown = set.copy(spins = listOf(spin), lines = wins)
        val pays = wins.sumOf { it.pays } + if (shown.isBonus) set.bet * times else 0
        val counts = if (pays == 0) 0 else (pays * CREDIT).coerceIn(COUNTS)

        return shown.copy(
            pays = pays,
            waits = SETTLES,
            counts = counts,
            grows = when {
                set.free != null -> SETTLES + if (pays == 0) LOSES else maxOf(LINE_EVERY * wins.size, counts) + GOES_ON
                shown.isBonus -> 0
                else -> SETTLES + LINE_EVERY * wins.size
            },
        )
    }

    /** The free games once a bonus has won some, each of them, 7 more after one that wins those, and what they won in the end. */
    override fun next(shown: MoneyReels, random: Random): MoneyReels {
        val won = shown.won + shown.pays
        val free = shown.free ?: FreeGames(played = 0, of = 0)
        val set = standing(Bet(shown.bet, shown.played), shown.places, shown.credits).copy(won = won)

        return when {
            shown.isBonus && free.of < MOST -> set.copy(free = free.copy(of = free.of + FREE), grows = if (free.of == 0) WINS else WINS_MORE)
            free.played < free.of -> spun(set.copy(free = free.copy(played = free.played + 1, times = 2 + multipliers.draw(random))), random)
            else -> set.copy(free = free.copy(isOver = true), won = 0, pays = won, counts = TOTALS, grows = TELLS)
        }
    }

    // In milliseconds, as in films of it: when each reel stops, how much later the last one does behind two bonuses, and how long they take to settle
    private val STOPS = listOf(1_600, 2_100, 2_650)
    private const val HELD = 3_850
    private const val SETTLES = 200

    /** How long a credit takes to count, and how long all of them do at least and at most. */
    private const val CREDIT = 50
    private val COUNTS = 400..9_000

    /** How long after its player starts them the first free game sets off, and how long after one that loses or that wins the next does. */
    private const val SETS_OFF = 900
    private const val LOSES = 100
    private const val GOES_ON = 250

    /** How long it is said that free games are won, and more of them, and how long what they won takes to count and is shown. */
    private const val WINS = 4_600
    private const val WINS_MORE = 2_600
    private const val TOTALS = 900
    private const val TELLS = 3_200
}

/** How many lines it has, all of which every spin plays, and how much more sevens pay with so many wilds among them. */
private const val LINES = 5
private val TRIPLES = listOf(1, 3, 9)
