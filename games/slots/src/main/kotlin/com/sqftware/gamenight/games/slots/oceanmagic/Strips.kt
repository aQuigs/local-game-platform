package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.table.SlotScreen.Big
import kotlin.random.Random

/** So many [reels] side by side, of which so many [rows] show. A cell is counted along the rows, from the top left. */
internal data class Grid(val reels: Int, val rows: Int) {
    private val cells = 0 until reels * rows

    /** Where a big bubble may be blown to, by the cell of its lower left quarter: none of it in the top row, and then up a row. */
    val landings: List<Int> = cells.filter { it / reels in 1..rows - 2 && it % reels < reels - 1 }

    /** This cell and all around it. */
    fun around(cell: Int): List<Int> = cells.filter { it / reels - cell / reels in -1..1 && it % reels - cell % reels in -1..1 }

    /** The cells of a big bubble by that of its lower left quarter, as far as it is on the screen. */
    fun big(cell: Int): List<Int> = Big.cells(cell, reels)

    /** Those of a big bubble, and all beside its sides. */
    fun beside(cell: Int): List<Int> = cells.filter {
        val (down, across) = it / reels - cell / reels to it % reels - cell % reels

        down in -1..0 && across in -1..2 || (down == -2 || down == 1) && across in 0..1
    }
}

internal const val LOGO = 'L'
internal const val CHEST = 'C'

/**
 * What takes the place of the letters [from] on a ring: one of [to] for each spin, letter for letter, by [weights] as they are in a paid spin and in a free
 * one. Where there are none, it goes by the symbol that the big stacks of all five reels share.
 */
internal class Fill(val from: String, to: String, vararg weights: String) {
    private val to = to.split(' ')
    private val weights = weights.map(::Weights)

    fun into(letters: MutableMap<Char, Char>, shared: Int, isFree: Boolean, random: Random) {
        val chosen = to[if (weights.isEmpty()) shared else weights[if (isFree) 1 else 0].draw(random)]

        from.forEachIndexed { at, letter -> letters[letter] = chosen[at] }
    }
}

/** How likely each of several is, for one to be drawn. */
internal class Weights(private val each: List<Int>) {
    constructor(written: String) : this(written.split(' ').map(String::toInt))

    private val sum = each.sum()

    fun draw(random: Random): Int {
        var left = random.nextInt(sum)

        return each.indexOfFirst { left -= it; left < 0 }
    }
}

/** What a reel stops on: its [ring] as it is filled for this spin, and the place of that at the top of the screen. */
internal class Stop(val ring: String, val at: Int) {
    /** What shows of it in so many [rows]. */
    fun window(rows: Int): String = (ring + ring).substring(at, at + rows)
}

/** A [ring] of symbols by their letters: Logo, Shark, Jellyfish, Fish, Turtle, seaHorse, Yellow, Red and Green star, and Chest. The others are what each spin [fills] anew. It stops at each place as often as [paid] and [free] say. */
internal class Strip(private val ring: String, paid: Weights, free: Weights, private vararg val fills: Fill) {
    constructor(ring: String, paid: String, free: String, vararg fills: Fill) : this(ring, Weights(paid), Weights(free), *fills)

    private val stops = listOf(paid, free)

    fun stop(shared: Int, isFree: Boolean, random: Random): Stop {
        val letters = mutableMapOf<Char, Char>().also { letters -> fills.forEach { it.into(letters, shared, isFree, random) } }

        return Stop(ring.map { letters[it] ?: it }.joinToString(""), stops[if (isFree) 1 else 0].draw(random))
    }
}

/** The [strips] of a make's reels, of which the big stacks of all share one symbol, drawn by its [shared] weights. */
internal class Strips(private val shared: Weights, private vararg val strips: Strip) {
    /** Where the reels stop, all by chance. */
    fun spun(isFree: Boolean, random: Random): List<Stop> {
        val symbol = shared.draw(random)

        return strips.map { it.stop(symbol, isFree, random) }
    }
}

// Read off IGT's film of the machine and some 1,900 spins in films from casinos, which stop nowhere but on these reels
internal val oceanMagicStrips = Strips(
    shared = Weights(List(8) { 1 }),
    Strip(
        "TJGSYHFRHaYCbYFRHYTRYTRopqXXXXopqJLSTJGLLLL",
        paid = "17 31 18 21 32 25 9 9 23 16 18 20 17 19 28 24 19 11 10 9 26 24 23 63 50 53 48 55 58 53 18 16 22 25 20 19 8 9 4 12 1 8 10",
        free = "20 18 28 7 26 27 9 14 10 10 7 20 20 3 25 14 22 9 9 22 33 32 18 68 52 43 70 38 51 57 22 29 17 27 15 27 14 12 14 24 2 4 11",
        Fill("Xopq", "SJGT JSRH FSGT TSRH HSGT YSRH RSGT GSYH"),
        Fill("ab", "JJ JS JT SJ SS ST TJ TS TT", "428 17 12 32 398 95 6 6 5", "452 62 18 85 274 46 30 21 12"),
    ),
    Strip(
        "CTJVVVSGHsdeXXXXsdeJRHJRHuFcTGLRTuFcSGHTYHR",
        paid = "22 19 16 19 23 28 35 34 36 14 18 17 18 23 26 16 41 37 27 16 13 20 25 41 39 18 15 20 22 19 18 16 17 41 38 24 19 17 11 24 19 19 22",
        free = "17 17 23 17 15 17 53 40 45 18 17 20 36 23 14 23 59 37 37 20 10 31 29 45 30 14 15 18 14 17 15 22 9 21 26 35 9 6 6 32 15 17 15",
        Fill("Xsde", "SJFY JSFY FSHY TSFY HSFY YSFG RSFY GSFY"),
        Fill("V", "Y G R F H S T J", "295 233 422 8 24 3 3 12", "293 237 365 38 28 12 11 14"),
        Fill("u", "S G", "511 488", "507 493"),
        Fill("c", "R J", "739 261", "747 253"),
    ),
    Strip(
        "abcLLLLGYJSHGCTYGHmnkZZZZmnkJYFJYFYGHTLWWW",
        paid = "26 19 20 21 17 21 20 10 2 5 4 10 7 10 4 29 20 37 66 69 62 68 64 62 53 35 24 29 22 17 14 31 23 28 1 4 3 10 14 6 8 6",
        free = "14 26 20 28 10 23 14 9 14 13 8 6 11 13 7 18 18 21 51 70 59 99 71 68 54 34 16 21 5 16 21 21 20 22 1 11 9 20 14 9 10 5",
        Fill("Zmnk", "SRYF JRYF FRYS TRYF HRYF YRGF RSYF GRYF"),
        Fill("Wabc", "GJYF SGYJ RGYJ JGYJ FGYJ TGYJ HGYJ YGYJ", "104 75 221 91 175 7 177 150", "142 94 286 93 171 15 96 104"),
    ),
    Strip(
        "CGSYFSYFfghXXXXfghJiTGHRFYLLLLRFYSGJYLjVVV",
        paid = "15 12 12 14 16 19 14 15 61 79 63 94 75 67 66 13 9 13 12 13 15 18 12 16 14 14 15 17 13 13 14 12 14 15 11 17 13 9 11 15 19 21",
        free = "17 4 15 18 25 13 14 16 59 63 68 109 65 61 50 17 17 16 15 15 8 10 12 18 8 14 19 31 13 9 10 11 17 14 21 15 18 10 8 16 18 21",
        Fill("Xfgh", "SRHG JRHG FRHG TRHG HRTG YRHG RTHG GRHY"),
        Fill("i", "Y F", "757 243", "865 135"),
        Fill("Vj", "GR SR RJ JR FR TR HR YR", "114 150 161 117 172 148 26 111", "151 206 118 127 127 152 10 110"),
    ),
    Strip(
        "CGSYFSYFfghXXXXfghVVVLpqzXXXyJYFLLLLJYFTR",
        paid = "14 13 15 10 11 14 7 20 68 83 72 113 84 72 66 23 11 25 15 13 12 10 13 17 13 14 14 9 9 10 9 10 7 13 8 16 10 14 11 16 15",
        free = "8 7 15 8 26 5 10 14 62 67 105 96 67 56 75 26 35 28 18 14 17 12 3 17 9 10 29 12 6 17 8 17 11 10 14 12 9 8 6 14 15",
        Fill("Xfghypqz", "SRHGGRFY JRHGGRFY FRHGGRSY TRHGGRFY HRTGGRFY YRHGGRFS RTHGGRFY GRHYRRFY"),
        Fill("V", "G S R J F T H Y", "39 120 7 124 259 318 50 83", "11 224 19 304 219 150 33 40"),
    ),
)
