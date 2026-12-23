package com.sqftware.gamenight

import com.sqftware.gamenight.games.slots.Slots
import com.sqftware.gamenight.games.slots.SlotsState
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What the reels of a slot machine do, when, and to what sounds is worked out by `MoneyReels` and its cues for the app and by `money.js` for the page, which must come to the same. */
class MoneyAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val seat = Seat(0)

    /** All that the reels of the machine in [cabinet] show as it is played for a while, at any bet, with some of its spins stopped. */
    private fun played(cabinet: PrintedBoard): List<MoneyReels> {
        val option = Slots.options.first() as RuleOption.Pick
        val random = Random(5)
        val rules = option.choices.map { Rules.DEFAULT.with(option, it) }.first { rules -> reels(Slots.start(1, rules, seed = 1)).any { it.cabinet == cabinet } }

        return generateSequence(Slots.start(1, rules, seed = 1)) { state ->
            // As someone would who mostly waits, as a spin takes a while
            val pressed = Slots.choices(state, seat).filter { it.move is Move.Say && it.move != cashOut }.randomOrNull(random)?.takeIf { random.nextInt(4) == 0 }

            pressed?.run { effect(move) } ?: Slots.timeUp(state)
        }.take(20_000).flatMap(::reels).filter { it.cabinet == cabinet && !it.isAside }.distinct().toList()
    }

    private fun reels(state: SlotsState) = Slots.view(state, seat).piles.flatMap { it.pieces }.filterIsInstance<MoneyReels>()

    @Test
    fun thePageHasEveryMachineDoAndSoundAsTheAppDoes() {
        val asked = listOf(PrintedBoard.CASH_MACHINE, PrintedBoard.GREEN_MACHINE, PrintedBoard.TRIPLE_RED_HOT).flatMap(::played)
        val questions = folder.newFile()

        assertTrue("some of its reels spin again", asked.count { it.spins.size > 1 } > 20)
        assertTrue("some win free games, and more in those", asked.any { it.free?.isOver == true && it.free!!.of > 7 })
        questions.writeText(asked.joinToString("") { "${Json.encodeToString(Piece.serializer(), it)}\n" })
        val answers = folder.answers(questions, mapOf("moneyed.mjs" to "/moneyed.mjs"), "moneyed.mjs").readLines()

        for ((reels, answer) in asked zip answers) assertEquals("$reels", reels.told(), answer)
    }

    /** As moneyed.mjs has it: how long it goes, how much is counted at times and which reels then count, and all that is heard. */
    private fun MoneyReels.told(): String {
        val shown = (0..millis + 500 step 487).joinToString(" ") { at ->
            val (_, spin) = under(at.toFloat())

            "${counted(at.toFloat())}" + from.indices.joinToString("") { reel -> if (counts(spin, reel, at.toFloat())) "+" else "-" }
        }

        return listOf("$millis", shown, heard.joinToString(" ") { (cue, at) -> "$cue@$at" }, kept.joinToString(" ") { "${it.heard}@${it.from}-${it.until}~${it.fades}" }).joinToString(" | ")
    }
}
