package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rulebook's own example of a fight, with the numbers it gives at each step. */
class StrengthTest {
    private val aric = Player(level = 4, laid = listOf(Laid(Copy(Card.WARRIOR)), Laid(Copy(Card.CHAINSAW_OF_BLOODY_DISMEMBERMENT))))
    private val suzan = Player(level = 2, laid = listOf(Laid(Copy(Card.ELF)), Laid(Copy(Card.BOOTS_OF_BUTT_KICKING))))
    private val table = Table(listOf(aric, suzan, Player()), Stock(emptyList()), Stock(emptyList()), Turn(Seat(0)), seed = 1)

    private val netTroll = Foe(1, Copy(Card.NET_TROLL))
    private val fight = Fight(Seat(0), listOf(netTroll))
    private val withMissile = fight.copy(played = listOf(Played(ANN, Copy(Card.MAGIC_MISSILE))))
    private val enraged = withMissile.copy(foes = listOf(netTroll.copy(enhancers = listOf(Copy(Card.ENRAGED)))))

    private fun assertStrengths(ours: Int, theirs: Int, fight: Fight) = assertEquals(ours to theirs, table.ours(fight) to table.theirs(fight))

    @Test
    fun `Aric is at a 7 against the Net Troll's 10, and the Magic Missile brings him to 12`() {
        assertStrengths(7, 10, fight)
        assertStrengths(12, 10, withMissile)
    }

    @Test
    fun `enraged the troll has 15, which Suzan's 4 would beat`() {
        assertStrengths(12, 15, enraged)
        assertFalse(table.isWinning(enraged))
        assertStrengths(16, 15, enraged.copy(helper = Seat(1)))
        assertTrue(table.isWinning(enraged.copy(helper = Seat(1))))
    }

    @Test
    fun `three cards make a Warrior's 15, who wins the tie and four Treasures`() {
        val berserk = enraged.copy(spent = List(3) { Spent(Seat(0), Power.BERSERK) })

        assertStrengths(15, 15, berserk)
        assertTrue(table.isWinning(berserk))
        assertEquals(4, table.treasuresFor(berserk))
    }
}
