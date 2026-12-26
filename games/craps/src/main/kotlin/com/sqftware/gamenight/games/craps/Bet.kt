package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Settled
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** The numbers that can be a point. */
internal val POINTS = listOf(4, 5, 6, 8, 9, 10)

internal const val SEVEN = 7

private val craps = setOf(2, 3, 12)

/** As two dice came to lie. */
@Serializable
data class Throw(val first: Int, val second: Int) {
    val total get() = first + second
    val isPair get() = first == second
}

/** What a bet wins: so many for every so many, in whole chips. */
@Serializable
data class Pays(val win: Int, val per: Int = 1) {
    /** What is won by betting on the other side of it. */
    val against: Pays get() = Pays(per, per = win)

    fun on(bet: Int): Int = bet * win / per

    override fun toString() = "$win:$per"
}

/** What a throw does to a bet. */
sealed interface Verdict {
    /** One that [comesDown] goes back to its seat with what it wins, and any other stays up for the next throw. */
    data class Wins(val pays: Pays, val comesDown: Boolean = false) : Verdict

    data object Loses : Verdict

    data object Stands : Verdict

    data object ComesDown : Verdict

    data class Travels(val to: Bet) : Verdict
}

private val even = Pays(1)

/** What the odds on each point truly are, against a seven. */
internal fun trueOdds(point: Int): Pays = when (point) {
    4, 10 -> Pays(2)
    5, 9 -> Pays(3, per = 2)
    else -> Pays(6, per = 5)
}

/** Something to bet on. */
@Serializable
sealed interface Bet {
    /** What [thrown] does to it, where [point] was the one to make, or null on a come-out, and [since] is all that came up since the last seven, this included. */
    fun after(thrown: Throw, point: Int?, since: Set<Int>): Verdict

    /** A bet with the shooter, or if it [isDont], against. */
    @Serializable
    data class Line(val isDont: Boolean) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = if (point == null) first(thrown.total, isDont) ?: Verdict.Stands else later(thrown.total, point, isDont)
    }

    /** A line bet of its own, for which the next throw is the first. Nobody makes one on a come-out, so a seven takes it down. */
    @Serializable
    data class Come(val isDont: Boolean) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>): Verdict = when (val verdict = first(thrown.total, isDont)) {
            null -> Verdict.Travels(ComeOn(thrown.total, isDont))
            is Verdict.Wins -> verdict.copy(comesDown = thrown.total == SEVEN)
            else -> verdict
        }
    }

    /** A [Come] that has a point of its own. */
    @Serializable
    data class ComeOn(val number: Int, val isDont: Boolean) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = later(thrown.total, number, isDont, Verdict.Wins(even, comesDown = true))
    }

    /** What is added to a [Line], or with a [number] to a [ComeOn]. With the shooter, it is off on a come-out. */
    @Serializable
    data class Odds(val isDont: Boolean, val number: Int? = null) : Bet {
        /** The bet it goes with. */
        val flat: Bet get() = if (number == null) Line(isDont) else ComeOn(number, isDont)

        override fun after(thrown: Throw, point: Int?, since: Set<Int>): Verdict {
            val target = checkNotNull(number ?: point)
            val verdict = later(thrown.total, target, isDont, Verdict.Wins(trueOdds(target).run { if (isDont) against else this }, comesDown = true))

            return if (point == null && !isDont && verdict != Verdict.Stands) Verdict.ComesDown else verdict
        }
    }

    /** Off on a come-out. */
    @Serializable
    data class Place(val number: Int) : Bet {
        @Transient
        val pays = when (number) {
            4, 10 -> Pays(9, per = 5)
            5, 9 -> Pays(7, per = 5)
            else -> Pays(7, per = 6)
        }

        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = if (point == null) Verdict.Stands else later(thrown.total, number, wins = Verdict.Wins(pays))
    }

    /** On a pair, before any other way to come to its [number]. Off on a come-out. */
    @Serializable
    data class Hard(val number: Int) : Bet {
        @Transient
        val pays = Pays(if (number == 4 || number == 10) 7 else 9)

        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = when {
            point == null -> Verdict.Stands
            thrown.total == number && !thrown.isPair -> Verdict.Loses
            else -> later(thrown.total, number, wins = Verdict.Wins(pays))
        }
    }

    /** As a [Place], for less, but never off. */
    @Serializable
    data class Big(val number: Int) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = later(thrown.total, number)
    }

    /** On all of the [numbers] coming up before a seven. */
    @Serializable
    data class Every(val numbers: Set<Int>, val pays: Pays) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = when {
            thrown.total == SEVEN -> Verdict.Loses
            since.containsAll(numbers) -> Verdict.Wins(pays, comesDown = true)
            else -> Verdict.Stands
        }
    }

    /** On the next throw alone, by what it comes to. */
    @Serializable
    data class OneThrow(val pays: Map<Int, Pays>) : Bet {
        override fun after(thrown: Throw, point: Int?, since: Set<Int>) = pays[thrown.total]?.let { Verdict.Wins(it) } ?: Verdict.Loses
    }

    companion object {
        val pass = Line(isDont = false)
        val dontPass = Line(isDont = true)
        val anySeven = OneThrow(mapOf(SEVEN to Pays(4)))
        val anyCraps = OneThrow(craps.associateWith { Pays(7) })

        // Each is split evenly between some of those on one throw, and wins what is left of what one of them does once the others have lost
        val horn = OneThrow(listOf(2, 12).associateWith { Pays(27, per = 4) } + listOf(3, 11).associateWith { Pays(3) })
        val world = OneThrow(listOf(2, 12).associateWith { Pays(26, per = 5) } + listOf(3, 11).associateWith { Pays(11, per = 5) } + (SEVEN to Pays(0)))
        val crapsEleven = OneThrow(craps.associateWith { Pays(3) } + (11 to Pays(7)))

        val small = Every((2..6).toSet(), Pays(30))
        val tall = Every((8..12).toSet(), Pays(30))
        val all = Every(small.numbers + tall.numbers, Pays(150))

        fun field(isTriple: Boolean) = OneThrow(listOf(3, 4, 9, 10, 11).associateWith { even } + (2 to Pays(2)) + (12 to Pays(if (isTriple) 3 else 2)))

        fun only(number: Int) = OneThrow(mapOf(number to Pays(if (number == 2 || number == 12) 30 else 15)))

        /** What its first throw does to a bet with or against the shooter, or null where that makes a point. */
        private fun first(total: Int, isDont: Boolean): Verdict? = when (total) {
            12 -> if (isDont) Verdict.Stands else Verdict.Loses
            SEVEN, 11 -> if (isDont) Verdict.Loses else Verdict.Wins(even)
            in craps -> if (isDont) Verdict.Wins(even) else Verdict.Loses
            else -> null
        }

        /** What a throw does to a bet that [number] comes before a seven, or if it [isDont], after. */
        private fun later(total: Int, number: Int, isDont: Boolean = false, wins: Verdict = Verdict.Wins(even)): Verdict = when (total) {
            number -> if (isDont) Verdict.Loses else wins
            SEVEN -> if (isDont) wins else Verdict.Loses
            else -> Verdict.Stands
        }
    }
}

/** What becomes of [amount] on it. */
internal fun Bet.settled(amount: Int, verdict: Verdict): Settled<Bet> = when (verdict) {
    is Verdict.Wins -> verdict.pays.on(amount).let { won -> if (verdict.comesDown) Settled(emptyMap(), amount + won) else Settled(mapOf(this to amount), won) }
    Verdict.Loses -> Settled(emptyMap())
    Verdict.Stands -> Settled(mapOf(this to amount))
    Verdict.ComesDown -> Settled(emptyMap(), amount)
    is Verdict.Travels -> Settled(mapOf(verdict.to to amount))
}
