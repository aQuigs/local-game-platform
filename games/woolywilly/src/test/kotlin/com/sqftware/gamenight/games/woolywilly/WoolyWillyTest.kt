package com.sqftware.gamenight.games.woolywilly

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.notDone
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WoolyWillyTest : GameContract<WillyState>(WoolyWilly) {
    /** Nobody picks up a magnet in a game played at random. */
    override val statsBeyondRandomPlay = setOf("Strokes", "Laps around his head", "Hairs on him in the end")

    private val ann = Seat(0)
    private val bea = Seat(1)

    private val dealt = WoolyWilly.start(players = 2, Rules.DEFAULT, seed = 1)

    private fun WillyState.say(seat: Seat, move: Move) = WoolyWilly.play(this, seat, move)

    private fun WillyState.draws(seat: Seat) = WoolyWilly.view(this, seat).draws

    @Test
    fun everyoneDrawsAtOnceUntilAllAreDone() {
        val one = dealt.say(ann, imDone)
        assertEquals(listOf(dealt.card, dealt.card), listOf(one.draws(ann), one.draws(bea)))
        assertEquals(setOf(bea), WoolyWilly.waitingOn(one, setOf(ann, bea)))
        assertNull(WoolyWilly.onward(one))

        val all = one.say(bea, imDone)
        assertEquals("the last strokes are still on their way", dealt.card, all.draws(ann))
        assertNull("taken back", WoolyWilly.onward(all.say(ann, notDone)))

        val over = checkNotNull(WoolyWilly.onward(all))
        assertEquals(drawn(2), WoolyWilly.outcome(over))
        assertNull(over.draws(ann))
    }

    @Test
    fun aShakeIsAskedForAndTakesHisHairOffForEveryone() {
        val asked = dealt.say(bea, imDone).say(ann, WoolyWilly.shake)
        assertEquals("nobody else is asked", listOf(true, false), listOf(ann, bea).map { "Shake" in WoolyWilly.view(asked, it).ask })
        assertEquals(dealt.card, asked.say(ann, WoolyWilly.keepHim).card)

        val shaken = asked.say(ann, WoolyWilly.shakeHim)
        assertNotEquals(dealt.card, shaken.card)
        assertTrue("nobody has seen him since", imDone in WoolyWilly.legalMoves(shaken, bea))
    }

    @Test
    fun hisHairLiesAnotherWayInAnotherGame() = assertEquals(20, (1L..20L).map { WoolyWilly.start(2, Rules.DEFAULT, it).card }.distinct().size)

    @Test
    fun whatEveryoneDidIsToldAtTheEnd() {
        val tuft = stroke(0, 65.0 to 97.0, 72.0 to 74.0, 70.0 to 48.0, 62.0 to 26.0, 44.0 to 14.0)
        val lap = stroke(1, 5.0 to 80.0, 5.0 to 5.0, 72.0 to 5.0, 72.0 to 80.0, 5.0 to 80.0)
        val nudge = stroke(1, 5.0 to 60.0, 6.0 to 50.0)
        val over = listOf(ann, bea).fold(Match.start(WoolyWilly, 2, Rules.DEFAULT, seed = 1)) { match, seat -> checkNotNull(match.play(seat, imDone, match.version)) }.let { checkNotNull(it.onward) }

        val results = checkNotNull(over.results(drawn = mapOf(dealt.card - 1 to Drawing(lap), dealt.card to Drawing(tuft + nudge))))
        val (strokes, laps, hairs) = results.lines.filter { it.label != "Turns" }.map { it.numbers }

        assertEquals(listOf(1, 2), strokes)
        assertEquals(listOf(0, 1), laps)
        assertTrue("$hairs", checkNotNull(hairs[0]) in 400..2_500 && hairs[1] == 0)
    }

    @Test
    fun theRecordedPortraitHasHairWhereItIsSaidToBe() {
        val all = recorded.moves.last { it.move == null }.drawings.values.single()
        val placed = all.placed(dealt.card)

        assertTrue("$placed", placed.getValue(Seat(0)) > 1_500 && placed.getValue(Seat(1)) > 300 && placed.getValue(Seat(2)) > 50)
    }
}
