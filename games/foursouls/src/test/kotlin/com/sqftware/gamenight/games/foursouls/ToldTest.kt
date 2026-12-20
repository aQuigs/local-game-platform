package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** What everyone is told as a game goes on, and once it is over. */
class ToldTest {
    @Test
    fun theLowestRollGoesFirst() {
        val offered = listOf("isaac", "maggy", "judas").map { listOf(card(it)) }
        val table = FourSouls.start(3, Rules.DEFAULT, seed = 1).copy(opening = Opening(offered, picked = List(3) { null }, rolling = seats(3).toSet())).opened()
        assertEquals("The lowest roll goes first", table.told)

        val rolled = table.copy(opening = checkNotNull(table.opening).copy(rolls = mapOf(Me to 4, You to 6, Third to 2)))
        assertEquals(Third, rolled.opened().active)
    }

    @Test
    fun aSoulIsCheeredBeforeAnythingElseHappens() = played(monsters = "monstro dip").run {
        table = table.with(thing("monstro").number) { copy(hurt = 3) }
        attacks("monstro")
        attackRoll(6)
        goesOnUntil { table.won != null }

        assertEquals(Notice("wins a soul!", Me, Sound.CHEER), FourSouls.view(table, You).notice)
        assertFalse(Action.Declares(Declaration.END) in table.actions(Me))

        sees()
        assertEquals(Notice("${Me.named}'s turn"), FourSouls.view(table, You).notice)
    }

    @Test
    fun nobodyActsBeforeTheirTurnHasGivenThemALootCard() = played(hands = listOf("", "a_penny")).run {
        Me.does(Action.Declares(Declaration.END))
        goesOnUntil { table.active == You }

        assertEquals(Phase.START, table.turn.phase)
        assertEquals(emptyList<Action>(), table.actions(You).filter { it is Action.Declares || it is Action.Plays })
        sees()
        assertEquals(2, You.hand().size)
    }

    @Test
    fun aPlayerAboutToDieIsGroanedAt() = played(monsters = "monstro dip").run {
        table = table.with(Me.target) { copy(hurt = 1) }
        attacks("monstro")
        attackRoll(1)
        goesOnUntil { table.stack.lastOrNull() is Waiting.Dying }

        assertEquals(Notice("${Me.named} is about to die", sound = Sound.BUST), FourSouls.view(table, You).notice)
    }

    private fun Played.goesOnUntil(isIt: () -> Boolean) {
        while (!isIt()) table = if (table.isShowing) table.sawIt().settled() else table.after(table.waitsFor.first(), Action.SaysOkay)
    }

    @Test
    fun whatEachPlayerDidIsCounted() {
        val dealt = played(monsters = "gurdy_jr dip", shop = "breakfast meat", hands = listOf("xiii_death a_nickel", "a_penny gold_bomb"), cents = 10).table
        val start = List(3) { Copy(card("lost_soul"), it) }.fold(dealt) { table, soul -> table.placed(soul, Spot.SoulOf(You)).second }.copy(letting = setOf(Me, You))

        var table = start
        val moves = mutableListOf<Pair<Seat, Move>>()
        fun Seat.does(action: Action) {
            moves += this to table.moveFor(this, action)
            table = FourSouls.settled(table.after(this, action))
        }
        fun answers(isIt: (Target) -> Boolean) = checkNotNull(table.asked).question.run { seat.does(Action.Answers(options.first(isIt))) }
        fun Target.isA(id: String) = this is Target.OfThing && table.thing(number)?.card?.id == id

        Me.does(Action.Plays(Copy(card("xiii_death"), 0)))
        answers { it == You.target }
        answers { it == Target.OfCard(Copy(card("a_penny"), 0)) }
        Me.does(Action.Plays(Copy(card("a_nickel"), 0)))
        Me.does(Action.Declares(Declaration.BUY))
        answers { it.isA("breakfast") }
        Me.does(Action.Declares(Declaration.END))
        You.does(Action.Plays(Copy(card("gold_bomb"), 0)))
        answers { it.isA("gurdy_jr") }

        val told = FourSouls.results(start, players = 2, *moves.toTypedArray())
        assertEquals(listOf(Count(2, "turn", "turns")), told.totals)
        assertEquals(
            mapOf("Monsters killed" to listOf(0, 1), "Deaths" to listOf(0, 1), "Items bought" to listOf(1, 0), "Loot cards played" to listOf(2, 1), "Coins gained" to listOf(5, 0)),
            told.lines.associate { it.label to it.numbers },
        )
        assertEquals(mapOf(setOf(Me) to listOf(0, 0, 0), setOf(You) to listOf(3, 3, 4)), told.chart?.courses?.associate { it.side to it.points })
    }
}
