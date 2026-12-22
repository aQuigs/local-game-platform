package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.leaveToCiWhenQuick
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That the Runner learns nothing of a card that lies face down, not even by whether the Corp is asked anything. */
class SecretsTest {
    @Test
    fun otherCardsFaceDownLookTheSameToTheRunner() {
        leaveToCiWhenQuick()
        var compared = 0
        val asked = mutableSetOf<String>()

        for ((corp, runner) in pairs) for (seed in 0L until GAMES) {
            val random = Random(seed)
            for ((_, table) in played(corp, runner, seed, Style.STEADY)) {
                if (table.asked != null || table.end != null || table.turn.side != Side.RUNNER) continue
                val other = table.withAnotherFaceDown(random) ?: continue
                compared += alike(table, other, random, asked)
            }
        }

        assertTrue("too few to tell: $compared", compared > 10_000)
        assertTrue("the Corp was never asked about a card being exposed: $asked", asked.any { "expose" in it })
    }

    /** Plays on from both by the same moves, where the Corp turns nothing up, until the Runner sees a card, and how many moves that was. */
    private fun alike(one: Table, other: Table, random: Random, asked: MutableSet<String>): Int {
        var (first, second) = one to other
        var moves = 0

        while (true) {
            assertEquals("whether the Runner sees a card, after $moves moves", first.showsRunner, second.showsRunner)
            if (first.showsRunner) return moves
            assertEquals("after $moves moves", first.forRunner(), second.forRunner())
            val question = first.asked?.question
            if (first.end != null || question == null && moves > 0) return moves

            if (question == null) {
                val action = first.actions().random(random)
                first = first.after(action)
                second = second.after(action)
            } else {
                if (question.by == Side.CORP) asked += question.says
                val pick = if (question.by == Side.CORP) question.options.last() else question.options.random(random)
                first = first.afterAnswer(pick)
                second = second.afterAnswer(pick)
            }
            moves++
        }
    }

    private val Table.showsRunner get() = run?.access != null || exposed != null

    /** The table, had the Corp put another card where one lies face down. */
    private fun Table.withAnotherFaceDown(random: Random): Table? {
        val thing = faceDown.randomOrNull(random) ?: return null
        val at = corp.deck.indices.filter { corp.deck[it] != thing.card && fits(corp.deck[it], thing.at) }.randomOrNull(random) ?: return null
        val card = corp.deck[at]

        return with(thing) { copy(card = card) }.with(Side.CORP) { copy(deck = deck.toMutableList().apply { this[at] = thing.card }) }
    }

    private fun fits(card: Card, at: Spot) = when (at) {
        is Spot.Ice -> card.kind == Kind.ICE
        is Spot.Root -> card.kind == Kind.UPGRADE || at.server.isRemote && (card.kind == Kind.AGENDA || card.kind == Kind.ASSET)
        else -> false
    }

    /** All that the Runner knows. */
    private fun Table.forRunner(): List<Any?> = listOf(
        waitsFor, end, turn, tags, brain, badPublicity, playing, run, runner,
        listOf(corp.credits, corp.hand.size, corp.deck.size, corp.trash.map { if (it.isUp) it.card else null }),
        things.map { if (it.isUp) it else listOf(it.number, it.at, it.advanced, it.counters, it.credits) },
        asked?.question?.takeIf { it.by != Side.CORP },
        // Everything is turned up once the game is over
        if (end == null) Netrunner.view(this, seat(Side.RUNNER)) to Netrunner.choices(this, seat(Side.RUNNER)).map { it.move } else null,
    )

    private companion object {
        const val GAMES = 12L
    }
}
