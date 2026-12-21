package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the table shows of numbers that are not as printed, of a die that counts as another, and of what a player is asked about. */
class SeenTest {
    @Test
    fun aMonsterTellsWhateverIsNotAsPrinted() {
        fun tally(monsters: String, of: String) = played(monsters = monsters).table.run { seen(You).piles.first { it.pieces == listOf(Copy(card(of), 0).piece) }.tally }

        assertEquals("", tally("fatty dip", "dip"))
        assertEquals("⚄\uFE0E 3+", tally("fatty stoney", "fatty"))
        assertEquals("⚔\uFE0E 2", tally("fatty deaths_head", "fatty"))
        assertEquals("one that nobody can hit", "", tally("fatty stoney", "stoney"))
    }

    @Test
    fun whatAPlayerHasMoreOfIsAmongTheirNumbers() = played(items = listOf("synthoil", "meat")).run {
        for (seat in listOf(Me, You)) assertEquals(setOf(setOf(Me), setOf(You)), table.seen(seat).facts.filter { it.words == "⚄\uFE0E +1 to hit" }.map { it.seats }.toSet())
    }

    @Test
    fun whatEveryoneHasIsTheirPennies() = played(cents = 7).run {
        assertEquals(listOf(7, 7), table.seen(You).cash)
        assertTrue(table.seen(You).inPennies)
    }

    @Test
    fun aRollIsSeenToBecomeWhatItCountsAs() = played(items = listOf("synthoil", "spoon_bender"), monsters = "fatty dip").run {
        attacks("fatty")
        attackRoll(3)
        assertEquals(listOf("3"), tale())
        assertEquals("${Me.named} rolls a 3", table.told)

        assertEquals(listOf("3", "Synthoil +1", "4"), next())
        next()
        assertTrue(table.isOpen)
        assertEquals("${Me.named} rolls a 3, which counts as 4", table.told)

        You.uses("spoon_bender", 3)
        while (tale().size < 5) next()
        assertEquals(listOf("3", "Spoon Bender +1", "4", "Synthoil +1", "5"), tale())
    }

    @Test
    fun aSixWithMoreAddedIsSeenToStayOne() = played(items = listOf("synthoil"), monsters = "fatty dip").run {
        attacks("fatty")
        attackRoll(6)

        assertEquals(listOf("6", "Synthoil +1", "6"), next())
    }

    @Test
    fun aRollThatNothingChangesHoldsNobodyUp() = played(monsters = "fatty dip", items = listOf("", "spoon_bender")).run {
        attacks("fatty")
        attackRoll(3)

        assertTrue(table.isOpen)
        assertEquals(emptyList<String>(), tale())
    }

    @Test
    fun aDieThatHasLandedIsNotThrownAgainAsItIsChanged() = played(hands = listOf("", "iii_the_empress"), monsters = "fatty dip").run {
        fun firstDie() = table.seen(Me).piles.first { it.id.name == "laid out 0" }.rolls

        attacks("fatty")
        attackRoll(3)
        You.plays("iii_the_empress", Me)
        while (tale().isEmpty()) next()
        assertEquals(listOf("3"), tale())
        assertEquals("already there", emptyList<Int>(), firstDie())

        goesOn()
        attackRoll(4)
        assertEquals("a new one", 1, firstDie().size)
    }

    @Test
    fun whatIsLeftOfADeathIsNoCardOnTheStack() = played(monsters = "monstro dip", items = listOf("the_midas_touch")).run {
        table = table.with(thing("monstro").number) { copy(hurt = 3) }
        attacks("monstro")
        attackRoll(6)
        while (table.stack.none { it is Waiting.Step }) next()

        val stack = table.seen(You).piles.first { it.id.name == "stack" }.pieces
        assertTrue("$stack", Copy(card("monstro"), 0).piece !in stack)
    }

    @Test
    fun onlyWhoeverMayPutACardBackSeesItUntilTheyHavePicked() = played(monsters = "fatty dip", items = listOf("", "spoon_bender")).run {
        fun isSeenBy(seat: Seat) = table.seen(seat).piles.first { it.id.name == "stack" }.pieces.isNotEmpty()

        attacks("fatty")
        attackRoll(3)
        You.does(Action.Uses(thing("spoon_bender").number))
        assertEquals(listOf(false, true), listOf(Me, You).map(::isSeenBy))

        answers(3)
        assertEquals(listOf(true, true), listOf(Me, You).map(::isSeenBy))
    }

    @Test
    fun aRoomToReadIsAsWideAsItIsPrinted() = played(hands = listOf("xii_the_hanged_man"), room = "gus", rooms = "slot_machine").run {
        Me.does(Action.Plays(Copy(card("xii_the_hanged_man"), 0)))
        goesOn()
        while (table.asked != null && table.seen(Me).piles.none { it.id.name.startsWith("laid out ") && (it.pieces.singleOrNull() as? ScannedCard)?.isWide == true }) answers(checkNotNull(table.asked).question.options.first().let { (it as Target.OfWord).word })

        val laid = table.seen(Me).piles.filter { it.id.name.startsWith("laid out ") && it.pieces.isNotEmpty() }.associate { (it.pieces.single() as ScannedCard).isWide to it.place as PilePlace.Cell }
        assertTrue("$laid", laid.getValue(true).columns > laid.getValue(false).columns)
    }

    @Test
    fun theCardOfAQuestionLiesThereToBeRead() = played(players = 3, monsters = "fatty dip").run {
        table = List(3) { Copy(card("lost_soul"), it) }.fold(table) { now, soul -> now.placed(soul, Spot.SoulOf(You)).second }.placed(Copy(card("soul_of_envy")), Spot.Aside).second.settled()
        goesOn()

        assertTrue(checkNotNull(table.asked).question.says.startsWith("Soul Of Envy"))
        for (seat in listOf(Me, You)) assertTrue("to $seat", table.seen(seat).piles.any { Copy(card("soul_of_envy")).piece in it.pieces })
    }

    @Test
    fun everyQuestionOfACardShowsIt() = played(hands = listOf("xiii_death"), monsters = "fatty dip").run {
        Me.does(Action.Plays(Copy(card("xiii_death"), 0)))

        assertEquals(card("xiii_death"), checkNotNull(table.asked).question.about?.card)
        assertTrue(table.seen(Me).piles.any { Copy(card("xiii_death"), 0).piece in it.pieces })
    }

    @Test
    fun aBossWipesTheShopWhereItsRuleIsOn() {
        fun shopAfter(killed: String, isOn: Boolean) = played(monsters = "$killed dip", shop = "meat synthoil").run {
            table = table.with(thing(killed).number) { copy(hurt = table.mostHealth(target) - 1) }.copy(wipesShop = isOn)
            attacks(killed)
            strikes(6)
            table.shop.map { it.card.id } to discarded(Stock.TREASURE)
        }

        assertEquals(listOf("breakfast", "breakfast") to listOf("meat", "synthoil"), shopAfter("monstro", isOn = true))
        assertEquals("not by any other monster", listOf("meat", "synthoil") to emptyList<String>(), shopAfter("fatty", isOn = true))
        assertEquals("nor without the rule", listOf("meat", "synthoil") to emptyList<String>(), shopAfter("monstro", isOn = false))
        assertFalse(FourSouls.start(2, Rules.DEFAULT, seed = 1).wipesShop)
    }

    /** What lies over the middle, in words: each die by its number, and each card by its name and what it does to one. */
    private fun Played.tale(): List<String> = table.seen(You).piles.filter { it.id.name.startsWith("laid out ") }.mapNotNull(::said)

    private fun said(pile: PileView): String? = when (val piece = pile.pieces.singleOrNull()) {
        null -> null
        is Die -> "${piece.face}"
        else -> allCards.first { Copy(it).piece == piece }.name + " " + pile.tally
    }

    private fun Played.next(): List<String> {
        table = FourSouls.onward(table) ?: table.after(table.waitsFor.first(), Action.SaysOkay)

        return tale()
    }
}
