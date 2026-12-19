package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Holding
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Monkeys.Companion.HANGS
import com.sqftware.gamenight.table.Monkeys.Companion.fine
import com.sqftware.gamenight.table.Monkeys.Monkey
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.hooking
import com.sqftware.gamenight.table.ticked
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How near the page's toy has to be to the app's at each check, in what a piece tells: a millimeter, and a few degrees. */
private const val NEAR = 1_000
private const val TURNED = 3_000

/** How many ticks a chain is held still before a check, and how far a finger goes in one as it carries, in millimeters: at 5 no faster than the films' careful play, and at 3 still too fast for a hook to catch. */
private const val SETTLES = 20
private const val STEP = 5.0
private const val SWEPT = 3.0
private const val EASED = 2.0

/**
 * How a barrel of monkeys moves in its holder's hand, when its host is told, and how it goes on there by itself, is worked out by `Swing.kt` for
 * the app and by `swing.js` for the page, which must come to the same from the same finger, but for the last digit of what each works out.
 */
class SwingAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** A holder's screen and the host of its toy, which shows what it was last told, a tick at a time, and the toy as that host has it at each check. */
    private class Playing(val start: Monkeys) {
        var shows = start
        var holding: Holding? = null
        var finger: Vector? = null
        val path = mutableListOf<String>()
        val checks = mutableListOf<Monkeys>()

        val toy: Monkeys get() = holding?.toy ?: shows

        /** The hook at the end of the chain, its lowest. */
        val free: Vector get() = toy.monkeys.filter { it.isOfChain }.flatMap { it.hooks }.minBy { it.y }

        fun tick(to: Vector?) {
            val next = holding.ticked(shows, to)

            finger = to
            holding = next
            if (next.isTold) shows = next.toy
            path += to?.let { "[${it.x},${it.y}]" } ?: "null"
        }

        fun hold(ticks: Int) = repeat(ticks) { tick(finger) }

        fun check() {
            hold(SETTLES)
            path += "\"check\""
            checks += shows
        }

        fun pickUp(arm: Vector) {
            tick(arm)
            carry(Vector(0.0, 80.0))
        }

        fun carry(way: Vector, step: Double = STEP) {
            val from = checkNotNull(finger)
            val steps = ceil(way.length / step).toInt()

            for (each in 1..steps) tick(from + way * (each.toDouble() / steps))
        }

        /** Until the hook at the end of the chain has caught another monkey and lifted it. */
        fun hook() {
            val caught = toy.catches

            repeat(600) {
                if (toy.catches > caught && toy.monkeys.none { it.isOfChain && it.floor != null }) return
                tick(toy.hooking())
            }
            throw AssertionError("No hook caught: $toy")
        }

        /** The host has the toy go on by itself until all of it lies again, and then clears what its chain kept, as a game does for the next turn. */
        fun onward() {
            shows = generateSequence(shows) { it.ticked() }.first { it.isAtRest }
            path += "\"onward\""
            checks += shows
            shows = shows.copy(kept = null)
        }
    }

    private val table = Monkeys(List(ALL) { Monkey(fine(40.0 + 24 * (it % 6)), fine(30.0 + 30 * (it / 6)), turn = 17_000 * it) })

    private fun Monkeys.counted() = copy(monkeys = emptyList(), hand = null)

    @Test
    fun asAChainIsPickedUpHookedCarriedLetGoAndShakenAndAsAllTwelveHangOnAndOneSweepsPastAnArmAndComesDownOnTheFrontEdge() {
        val carried = Playing(table).apply {
            pickUp(toy.monkeys[0].hooks[1])
            check()
            repeat(2) {
                hook()
                check()
            }
            carry(Vector(60.0, 0.0))
            check()
            tick(null)
            onward()

            // The next turn, on a screen that never saw its host go on
            pickUp(toy.monkeys[3].hooks[0])
            hook()
            check()
            val from = checkNotNull(finger)
            repeat(2) { tick(from + Vector(100.0, 0.0)) }
            repeat(40) { tick(from) }
            onward()
        }
        val whole = Playing(table).apply {
            tick(toy.monkeys[0].hooks[1])
            repeat(ALL - 1) { hook() }
            check()
            onward()
        }
        val edged = Playing(Monkeys(listOf(Monkey(60_000, 40_000), Monkey(140_000, 40_000)))).apply {
            val arms = toy.monkeys[1].hooks

            pickUp(toy.monkeys[0].hooks[1])
            hold(2 * SETTLES)
            carry(Vector(60 - free.x, arms[0].y - free.y))
            hold(2 * SETTLES)
            assertTrue("$free before $arms", free.x < arms.minOf { it.x })
            carry(Vector(135.0, 0.0), SWEPT)
            check()
            assertTrue("$free past $arms, in reach of both", free.x > arms.maxOf { it.x } && arms.all { abs(it.y - free.y) < 4 })

            hook()
            check()
            carry(Vector(0.0, -free.y - 10), EASED)
            carry(Vector(20.0, 0.0), EASED)
            check()
            assertEquals("the front edge is as low as anything hangs, though its hand is 10 mm lower", 0.0, free.y, 0.1)
        }
        val plays = listOf(carried, whole, edged)
        val questions = folder.newFile()

        assertEquals(listOf(1, 2, 3, 3, 0, 2, 0), carried.checks.map { it.hanging })
        assertEquals(Monkeys(emptyList(), catches = 2, landings = 3, kept = 0), carried.checks[4].counted())
        assertEquals("a flick shakes one off, and the other is put down", Monkeys(emptyList(), catches = 3, landings = 5, kept = 1), carried.checks[6].counted())
        assertEquals(listOf(true to HANGS, false to 0), whole.checks.map { it.isWhole to it.hangs })
        assertEquals(Monkeys(emptyList(), catches = ALL - 1, landings = ALL, kept = ALL), whole.checks[1].counted())
        assertEquals("a hook that sweeps past an arm catches nothing", listOf(0, 1, 1), edged.checks.map { it.catches })
        assertEquals(listOf(1, 2, 2), edged.checks.map { it.hanging })

        questions.writeText(plays.joinToString("") { "{\"toy\":${Json.encodeToString(Monkeys.serializer(), it.start)},\"path\":${it.path}}\n" })
        val answers = folder.answers(questions, mapOf("swing.js" to "/browser/swing.js", "live.js" to "/browser/live.js", "swings.mjs" to "/swings.mjs"), "swings.mjs")

        for ((play, answer) in plays zip answers.readLines()) {
            val page = Json.decodeFromString(ListSerializer(Monkeys.serializer()), answer)

            // Where each comes to lie after a flick turns on the last digit of how it flew
            for ((at, app) in play.checks.withIndex()) assertAlike("check $at of ${plays.indexOf(play)}", app, page[at], lies = play != carried || at < 6)
        }
    }

    /** That the [page] has the toy as the [app] does, and where it [lies] too. */
    private fun assertAlike(at: String, app: Monkeys, page: Monkeys, lies: Boolean) {
        fun far(one: Int, other: Int, most: Int) = abs(one - other) > most

        assertEquals(at, app.counted(), page.counted())
        assertEquals(at, app.monkeys.map { it.link to (it.floor != null) }, page.monkeys.map { it.link to (it.floor != null) })
        if (lies) {
            assertEquals(at, emptyList<Pair<Monkey, Monkey>>(), (app.monkeys zip page.monkeys).filter { (one, other) -> far(one.x, other.x, NEAR) || far(one.y, other.y, NEAR) || far(one.turn, other.turn, TURNED) })
            assertEquals(at, emptyList<Monkeys.Hand>(), listOfNotNull(app.hand).filter { hand -> page.hand.let { it == null || far(hand.x, it.x, NEAR) || far(hand.y, it.y, NEAR) } })
        }
    }
}
