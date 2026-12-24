package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StackTest {
    @Test
    fun theLastAddedHappensFirst() = played(hands = listOf("two_cents", "butter_bean"), cents = 0).run {
        Me.plays("two_cents")
        You.plays("butter_bean", "two_cents")
        goesOn()

        assertEquals(0, Me.cents)
        assertEquals(listOf("butter_bean", "two_cents").sorted(), discarded(Stock.LOOT).sorted())
    }

    @Test
    fun everyoneMayRespondAgainOnceTheTopHasHappened() = played(hands = listOf("bomb dice_shard", "pills a_penny")).run {
        Me.does(Action.Declares(Declaration.END))
        You.plays("pills")
        assertEquals(setOf(Me), table.waitsFor)

        okay()
        answers("Roll")
        assertTrue(waiting.last() is Waiting.Roll)
        assertEquals("not You, who has turned Maggy sideways and has nothing to use", setOf(Me), table.waitsFor)
    }

    /** What is aimed at something is of no use once that is gone. */
    @Test
    fun whatIsAimedAtSomethingGoneDoesNothing() = played(hands = listOf("bomb", "bomb"), monsters = "dip fatty").run {
        Me.plays("bomb", "dip")
        You.plays("bomb", "dip")
        goesOn()

        assertEquals(listOf("bomb", "bomb"), discarded(Stock.LOOT))
        assertEquals(1, discarded(Stock.MONSTERS).size)
        assertEquals("fly", table.monsters.first().card.id)
        assertEquals(1, table.health(table.monsters.first().target))
    }

    @Test
    fun aCardMayBePutBackBeforeItIsAimed() = played(hands = listOf("bomb")).run {
        val before = table
        Me.does(Action.Plays(table[Me].hand.single()))
        Me.does(Action.PutsBack)

        assertEquals(before, table)
    }

    @Test
    fun whoeverLetsThingsGoWhileACardIsAimedIsNotAskedOnceItIsPutBack() = played(players = 3, hands = listOf("a_penny", "bomb", "bomb")).run {
        Me.plays("a_penny")
        You.does(Action.Plays(table[You].hand.single()))
        Third.does(Action.LetsGo(true))
        You.does(Action.PutsBack)

        assertEquals(setOf(You), table.waitsFor)
    }

    /** Each has the whole time, though nothing new has come onto the stack. */
    @Test
    fun theClockStartsAnewForWhateverIsAskedNext() = played(items = listOf("", "dead_bird"), hands = listOf("soul_heart bomb"), monsters = "fatty dip").run {
        attacks("fatty")
        attackRoll(3)
        val clocks = mutableListOf(FourSouls.timerFrom(table))
        while (table.isOpen) {
            table = FourSouls.timeUp(table)
            sees()
        }
        clocks += FourSouls.timerFrom(table)
        answers("No")
        clocks += FourSouls.timerFrom(table)

        assertTrue("${waiting.last()}", waiting.last() is Waiting.Hit && table.isOpen)
        assertEquals("$clocks", clocks.size, clocks.distinct().size)
    }

    @Test
    fun nobodyIsAskedWhoCouldNotRespond() = played(hands = listOf("a_penny")).run {
        Me.plays("a_penny")

        assertTrue(table.isShowing)
        assertFalse(table.isOpen)
        assertEquals(emptySet<Any>(), table.waitsFor)
    }

    @Test
    fun whoeverPlaysSomethingMayRespondToItThoughNobodyWaitsForThem() = played(hands = listOf("a_penny a_nickel", "bomb")).run {
        Me.plays("a_penny")
        assertEquals(setOf(You), table.waitsFor)
        assertTrue(table.actions(Me).any { it is Action.Plays })

        Me.does(Action.Waits)
        You.does(Action.SaysOkay)
        assertEquals("not before they go on", setOf(Me), table.waitsFor)
        Me.does(Action.SaysOkay)
        assertEquals(4, Me.cents)
    }

    @Test
    fun whoeverPlaysSomethingThatNobodyElseCouldRespondToHasAMomentTo() = played(hands = listOf("a_penny a_nickel")).run {
        Me.plays("a_penny")
        assertTrue(table.isShowing && FourSouls.canBeStopped(table))
        assertEquals(listOf(listOf(Action.Waits), emptyList()), listOf(Me, You).map { table.actions(it) })

        val passed = checkNotNull(FourSouls.onward(table))
        assertEquals("nothing is asked of them", 4, passed.seats.first().cents)

        Me.does(Action.Waits)
        assertEquals(setOf(Me), table.waitsFor)
        Me.plays("a_nickel")
        goesOn()
        assertEquals(9, Me.cents)
    }

    /** Or everyone would know that they have nothing to say to it. */
    @Test
    fun whoeverHasCardsIsAskedThoughNoneOfThemFits() = played(hands = listOf("a_penny", "dice_shard")).run {
        Me.plays("a_penny")

        assertEquals(setOf(You), table.waitsFor)
        assertEquals(setOf(Action.SaysOkay, Action.Waits), table.actions(You).filter { it !is Action.Gives && it !is Action.LetsGo }.toSet())
    }

    @Test
    fun waitingStopsTheClockAndGoingOnStartsItAnew() = played(players = 3, hands = listOf("a_penny", "bomb", "bomb")).run {
        table = table.copy(seconds = 5)
        Me.plays("a_penny")
        assertTrue(table.isTimed)
        val from = FourSouls.timerFrom(table)

        You.does(Action.Waits)
        assertFalse(table.isTimed)
        assertEquals(setOf(You, Third), table.waitsFor)

        You.does(Action.SaysOkay)
        assertTrue(table.isTimed)
        assertNotEquals(from, FourSouls.timerFrom(table))
        assertEquals(setOf(Third), table.waitsFor)

        table = table.timeIsUp()
        sees()
        assertEquals(4, Me.cents)
    }

    @Test
    fun whoeverLetsThingsGoIsNotAskedUntilTheyWantToBe() = played(hands = listOf("a_penny a_nickel", "bomb")).run {
        Me.plays("a_penny")
        You.does(Action.LetsGo(true))
        assertEquals(4, Me.cents)

        You.does(Action.LetsGo(false))
        Me.plays("a_nickel")
        assertEquals(setOf(You), table.waitsFor)
    }

    /** The first to respond changes what everyone answers, and the other sees that before they may. */
    @Test
    fun aRaceToRespondGoesToOne() {
        val match = generateSequence(Match.start(FourSouls, 3, Rules.DEFAULT, seed = 5)) { match ->
            match.onward ?: match.toAct.first().let { seat -> match.play(seat, match.snapshot(seat).moves.first(), match.version) }
        }.first { it.isRace && it.toAct.size == 2 }
        val (one, other) = match.toAct.toList()
        val card = match.snapshot(one).moves.first()
        val late = match.snapshot(other).moves.first()

        val after = checkNotNull(match.play(one, card, match.version))
        assertEquals(null, after.play(other, late, match.version))
    }

    /** An OK is another's own business, and never makes a response stale. */
    @Test
    fun anOkayDoesNotGetInTheWayOfAResponse() = played(players = 3, hands = listOf("a_penny", "bomb", "bomb")).run {
        Me.plays("a_penny")
        val asked = table.window?.number
        You.does(Action.SaysOkay)

        assertEquals(asked, table.window?.number)
        Third.plays("bomb", You)
        goesOn()
        assertEquals(1, You.health)
    }

    @Test
    fun coinsChangeHandsWhileSomeoneIsAsked() = played(hands = listOf("bomb", "a_dime"), cents = 5).run {
        Me.does(Action.Plays(table[Me].hand.single()))
        You.does(Action.Gives(Me, 5))
        assertEquals(listOf(10, 0), listOf(Me.cents, You.cents))

        answers(You)
        goesOn()
        assertEquals(listOf(10, 0, 1), listOf(Me.cents, You.cents, You.health))
    }

    @Test
    fun aCardPutBackKeepsWhatElseWasDone() = played(hands = listOf("bomb"), cents = 5).run {
        Me.does(Action.Plays(table[Me].hand.single()))
        You.does(Action.Gives(Me, 1))
        Me.does(Action.PutsBack)

        assertEquals(listOf(6, 4), listOf(Me.cents, You.cents))
        assertEquals(listOf("bomb"), Me.hand())
    }

    /** What has gone off is put in order by whoever it is for, the last player's first on the stack, so that it happens in turn. */
    @Test
    fun whatGoesOffTogetherHappensInTurnAndInItsPlayersOrder() = played(items = listOf("curse_of_pain edens_blessing curse_of_greed", ""), cents = 4).run {
        table.active.does(Action.Declares(Declaration.END))
        assertEquals("only the curse, since there are 4¢", 1, waiting.size)
        goesOn()

        assertEquals(0, Me.cents)
    }

    @Test
    fun aPlayerPicksWhichOfTheirsHappensFirst() = played(items = listOf("eye_of_greed", "swallowed_penny fanny_pack"), hands = listOf("bomb")).run {
        Me.plays("bomb", You)
        goesOn()
        answers("fanny_pack")

        assertEquals("fanny_pack", waiting.last().cause.part?.card?.id)
        goesOn()
        assertEquals(4, You.cents)
        assertEquals(1, You.hand().size)
    }

    @Test
    fun whatIsNotAnsweredInTimeIsLeft() = played(items = listOf("", "moms_box"), hands = listOf("pills"), loot = "bomb").run {
        table = table.copy(seconds = 5)
        nextRolls(4)
        Me.plays("pills")
        goesOn()
        answers("Roll")
        goesOn()
        assertEquals(You, table.asked?.question?.seat)
        assertTrue(table.isTimed)

        table = table.timeIsUp()
        goesOn()
        assertEquals(emptyList<String>(), You.hand())
    }

    @Test
    fun whatIsAskedOnTheirOwnTurnMayTakeAsLongAsTheyLike() = played(hands = listOf("pills")).run {
        table = table.copy(seconds = 5)
        Me.plays("pills")
        goesOn()

        assertEquals("Roll the die", table.asked?.question?.says)
        assertFalse(table.isTimed)
    }

    @Test
    fun aTurnCutShortCancelsAllThatWaitsAndEndsOnce() = played(items = listOf("dark_bum edens_blessing"), hands = listOf("", "bomb o_the_fool"), monsters = "gurdy dip", cents = 0).run {
        attacks("gurdy")
        attackRoll(1)
        You.plays("o_the_fool")
        goesOn()

        assertEquals(2, Me.health)
        assertEquals("what comes at the end of a turn still does", 6, Me.cents)
        assertEquals(You, table.active)
    }

    @Test
    fun aTurnThatIsEndingDoesNotEndTwice() = played(items = listOf("edens_blessing fanny_pack"), hands = listOf("", "o_the_fool"), cents = 0).run {
        table.active.does(Action.Declares(Declaration.END))
        You.does(Action.SaysOkay)
        assertEquals("edens_blessing", waiting.last().cause.part?.card?.id)
        You.plays("o_the_fool")
        goesOn()

        assertEquals(0, Me.cents)
        assertEquals(You, table.active)
    }

    /** A saved game is known by its text. */
    @Test
    fun theSameMovesLeadToTheSameStateByItsTextToo() {
        fun again() = played(hands = listOf("vii_the_chariot pills", "bomb"), items = listOf("the_dead_cat", "swallowed_penny")).run {
            Me.plays("vii_the_chariot", You)
            goesOn()
            attacks("fatty")
            strikes(5)
            Me.plays("pills")
            goesOn()
            table
        }

        assertEquals(again(), again())
        assertEquals(again().toString(), again().toString())
        assertFalse("a lambda in ${again()}", Regex("Lambda|@[0-9a-f]{5,}").containsMatchIn(again().toString()))
    }
}
