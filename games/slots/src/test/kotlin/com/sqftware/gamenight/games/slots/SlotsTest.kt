package com.sqftware.gamenight.games.slots

import com.sqftware.gamenight.games.slots.oceanmagic.ocean
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SlotsTest : GameContract<SlotsState>(Slots) {
    override val statsBeyondRandomPlay = setOf("Bonus rounds", "Free games")

    // Every machine ticks on until everyone has had enough of it
    override val seeds = 1L..2L

    // Most of the time nobody touches a machine while it runs
    override fun next(match: Match<SlotsState>, random: Random): Pair<Seat, Move>? = if (match.state.isTicking && random.nextInt(4) > 0) null else super.next(match, random)

    override fun choose(snapshot: Snapshot, random: Random): Move? = snapshot.goingHome(random) ?: snapshot.mostlyStaying(random).takeUnless { it == buyIn }

    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun SlotsState.moves(seat: Seat = ann) = Slots.legalMoves(this, seat)

    private fun press(key: Key, seat: Seat) = Cabinet.press(Slots.slot(Rules.DEFAULT), key, seat)

    private fun SlotsState.pressing(key: Key, seat: Seat = ann) = Slots.play(this, seat, press(key, seat))

    private fun SlotsState.ticking(times: Int = 1) = (1..times).fold(this) { state, _ -> Slots.timeUp(state) }

    /** Until its player can spin again, picking all that is to be picked. */
    private fun SlotsState.playedOut(seat: Seat = ann): SlotsState = generateSequence(this) { if (press(Key.Bubble, seat) in it.moves(seat)) it.pressing(Key.Bubble, seat) else Slots.timeUp(it) }.first { it.machine(seat).isIdle }

    private fun spins(count: Int, seed: Long = 1) = generateSequence(Slots.start(1, Rules.DEFAULT.with(buyInOption, 1_000_000), seed)) { it.pressing(Key.Spin).playedOut() }.take(count + 1).toList()

    private fun shown(state: SlotsState, seat: Seat = ann) = Slots.view(state, seat).pile(Cabinet.screen(seat))!!.pieces.single() as SlotScreen

    @Test
    fun theLastCreditsOfASeatPayWhatTheyWonBeforeItIsOut() {
        for (choice in Slots.slotOption.choices) {
            val rules = Rules.DEFAULT.with(Slots.slotOption, choice)
            val smallest = Slots.slot(rules).smallestBet

            val won = (1L..60L).map { seed ->
                val last = Slots.start(1, rules, seed).run { copy(purse = purse.copy(chips = mapOf(ann to smallest))) }
                val bet = last.pressed(Key.Bet(0)) ?: last
                val ended = generateSequence(bet.pressed(Key.Spin)) { it.pressed(Key.Bubble) ?: it.pressed(Key.Start) ?: Slots.timeUp(it) }.first { Slots.outcome(it) != null || it.machine(ann).isIdle }

                assertTrue("seed $seed of ${Slots.slot(rules).name} is over while its machine still goes", ended.machine(ann).isIdle)
                ended.purse.chips.getValue(ann)
            }

            assertTrue("some win", won.any { it > 0 })
        }
    }

    @Test
    fun everyCabinetFoldsBetweenItsScreenAndItsKeys() {
        for (choice in Slots.slotOption.choices) {
            val slot = Slots.slot(Rules.DEFAULT.with(Slots.slotOption, choice))
            val under = slot.deck.values.map { it.cell } + Cabinet.cells(slot, machines = 6).flatMap { it.toList() }

            assertTrue(slot.name, slot.cabinet.fold in slot.screenCell.run { row + rows }..under.minOf { it.row })
        }
    }

    /** Once its player has pressed [key], or null if they can't. */
    private fun SlotsState.pressed(key: Key): SlotsState? = with(Slots) { press(key, ann) }.takeIf { it in moves() && key in machine(ann).keys(Int.MAX_VALUE) }?.let { Slots.play(this, ann, it) }

    @Test
    fun aSpinCostsItsBetAndPaysWhatItsScreenSays() {
        for ((before, after) in spins(300).zipWithNext()) {
            val spun = before.pressing(Key.Spin)
            val screen = shown(spun)

            assertEquals(before.purse.chips.getValue(ann) - 100, screen.credits)
            assertEquals("what is bet is lost only once the reels stop", before.purse.scores, spun.purse.scores)
            if (shown(after).free == null && shown(after).won == 0) assertEquals(screen.credits + screen.pays, after.purse.chips.getValue(ann))
        }
    }

    @Test
    fun nobodyIsSeenToWinBeforeTheMachineHasCountedIt() {
        val won = spins(60).first { it.pressing(Key.Spin).machine(ann).ocean.run { pays > 0 && held.isEmpty() } }.pressing(Key.Spin)
        val steps = generateSequence(won) { Slots.timeUp(it) }.takeWhile { it.isTicking }.toList()

        val worth = steps.map { it.purse.worth(ann) }

        assertEquals("$worth", worth.sortedDescending(), worth)
        assertTrue(steps.size * 250 >= checkNotNull(won.machine(ann).ocean.times).done)
    }

    @Test
    fun aSpinDuringTheCountPaysItAtOnce() {
        val counting = spins(60).first { it.pressing(Key.Spin).machine(ann).ocean.run { pays > 0 && held.isEmpty() } }.pressing(Key.Spin)
            .let { spun -> generateSequence(spun) { Slots.timeUp(it) }.first { it.machine(ann).owed != null } }
        val pays = counting.machine(ann).ocean.pays

        assertEquals(counting.purse.chips.getValue(ann) + pays - 100, counting.pressing(Key.Spin).purse.chips.getValue(ann))
    }

    @Test
    fun chestsLeadToPicksAndFreeGamesThatAreAllPaidAtTheEnd() {
        val (before, after) = (1L..40L).firstNotNullOf { seed -> spins(80, seed).zipWithNext().firstOrNull { (_, after) -> shown(after).won > 0 } }
        val steps = generateSequence(before.pressing(Key.Spin)) { if (press(Key.Bubble, ann) in it.moves()) it.pressing(Key.Bubble) else Slots.timeUp(it) }.takeWhile { !it.machine(ann).isIdle }.map(::shown).toList()
        val games = steps.mapNotNull { it.bonus }.filter { it.isOver }.distinct().sumOf { it.games }

        assertEquals(games, steps.mapNotNull { it.free?.played }.distinct().size)
        assertEquals(before.purse.chips.getValue(ann) - 100 + shown(after).won, after.purse.chips.getValue(ann))
        assertEquals(steps.filter { it.times != null }.distinctBy { it.free?.played }.sumOf { it.pays }, shown(after).won)
    }

    @Test
    fun ofTwoOnTheWayToOneMachineOneIsDrawn() {
        val game = Slots.start(2, Rules.DEFAULT, seed = 1)
        val to = Move.PointAt(Cabinet.machine(3), 0)
        val first = (1L..40L).map { seed ->
            val arrived = Slots.play(Slots.play(game.copy(seed = seed), ann, to), bob, to).ticking(Walk(0).left)

            assertEquals(1, arrived.at.values.count { it == 3 })
            assertEquals(emptyMap<Seat, Walk>(), arrived.walks)
            arrived.at.getValue(ann) == 3
        }

        assertTrue("${first.count { it }}", first.count { it } in 10..30)
    }

    @Test
    fun aMachineKeepsItsBubblesForWhoeverComesNext() {
        val played = spins(20).last()
        val moved = Slots.play(played, ann, Move.PointAt(Cabinet.machine(2), 0)).ticking(Walk(0).left)

        assertEquals(2, moved.at.getValue(ann))
        assertEquals(listOf(0, 1), moved.free)
        assertEquals(played.machines[0], moved.machines[0])
        assertEquals(moved.purse.chips.getValue(ann), shown(moved).credits)
    }

    @Test
    fun theGameIsOverOnceEveryoneHasCashedOut() {
        val one = Slots.play(Slots.start(2, Rules.DEFAULT, seed = 1), ann, cashOut)

        assertEquals(null, Slots.outcome(one))
        assertEquals(listOf(buyIn), one.moves())
        assertEquals(listOf(setOf(ann, bob)), Slots.outcome(Slots.play(one, bob, cashOut))?.places)
    }

    @Test
    fun aMachineThatSetsOffWhileOthersRunIsNotDoneEarly() {
        val spun = Slots.start(2, Rules.DEFAULT, seed = 4).pressing(Key.Spin).ticking(3)
        val both = spun.pressing(Key.Spin, bob)
        val stood = checkNotNull(both.machine(bob).ocean.times).stood
        val ticks = generateSequence(both) { Slots.timeUp(it) }.indexOfFirst { !it.machine(bob).isRunning || it.machine(bob).owed != null }

        assertTrue("$ticks ticks for $stood", (ticks - 1) * 250 >= stood)
    }
}
