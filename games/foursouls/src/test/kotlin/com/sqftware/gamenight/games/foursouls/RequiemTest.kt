package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Requiem adds, where no situation of the other version says it. */
class RequiemTest {
    @Test
    fun whoeverIsAttackedIsNamedAndHitsBack() = played(monsters = "the_siren dip", items = listOf("", "halo_of_flies")).run {
        attacks(You)
        assertEquals("${Me.named} fights ${You.named}", table.told)

        attackRoll(5)
        assertEquals("That hits ${You.named}", table.seen(Me).facts.last().words)
        goesOn()
        assertEquals(1, You.health)

        strikes(6)
        assertEquals("spared by the Halo Of Flies", 1, You.health)
        strikes(3)
        assertEquals(1, Me.health)
        strikes(4)
        assertTrue(table[You].isDead)
        assertEquals("the attack is over", null, table.turn.fight)
    }

    @Test
    fun theDeckCanBeAttackedWhereAnotherPlayersItemCanToo() = played(monsters = "fatty dip", items = listOf("", "punching_bag")).run {
        Me.does(Action.Declares(Declaration.ATTACK))
        goesOn()
        val deck = Action.Answers(Target.OfStock(Stock.MONSTERS))

        assertTrue(deck in table.actions(Me))
        assertEquals("by a button, as it lies under all that is laid out", Move.Say("The monster deck"), table.moveFor(Me, deck))
    }

    @Test
    fun theHarbingersDiscardedAreGoneUntilDogmaDies() = played(items = listOf("broken_remote mr_boom jawbone", ""), monsters = "dogma the_harbingers", deck = "dip").run {
        Me.uses("mr_boom", "dogma")
        answers("the_harbingers")
        goesOn()
        assertFalse(isThere("the_harbingers"))
        assertFalse("the_harbingers" in discarded(Stock.MONSTERS))

        table = table.with(thing("dogma").target) { copy(hurt = 4) }.settled()
        goesOn()
        assertEquals("in a slot of its own", Spot.Slot(Stock.MONSTERS, 2), thing("the_harbingers").at)
        assertFalse("and must be attacked", Action.Declares(Declaration.END) in table.actions(Me))
    }

    @Test
    fun whoeverRollsTheLowestUnderTheBeastDies() = played(players = 3, monsters = "dip fatty").run {
        table = table.placed(Copy(card("the_beast")), Spot.Slot(Stock.MONSTERS, 0)).second.settled()
        attacks("the_beast")
        for (rolled in listOf(4, 2, 2)) {
            nextRolls(rolled)
            answers("Roll")
            goesOn()
        }

        assertEquals(listOf(false, true, true), table.seats.map { it.isDead })
        assertEquals("the attack goes on", thing("the_beast").number, table.turn.foe)
    }

    @Test
    fun magicMarkerMovesARollOfACard() = played(hands = listOf("magic_marker pills"), items = listOf("the_battery mystery_sack")).run {
        table = table.with(Me) { copy(played = -1) }
        // 1-2: Loot 1. 3-4: Gain 4¢.
        Me.plays("magic_marker")
        goesOn()
        listOf("A roll of 4", 5).forEach(::answers)
        goesOn()

        Me.uses("mystery_sack")
        goesOn()
        nextRolls(5)
        answers("Roll")
        goesOn()
        assertEquals(3 + 4, Me.cents)
    }

    @Test
    fun anAuctionGoesOnUntilNobodyTopsTheLastBid() = played(players = 3, items = listOf("auction_gavel"), shop = "meat dinner", cents = 6).run {
        Me.uses("auction_gavel", "meat")
        goesOn()
        listOf("1¢", "2¢", "4¢", "5¢", "Pass").forEach(::answers)
        goesOn()

        assertEquals(listOf(11, 6, 1), listOf(Me, You, Third).map { it.cents })
        assertTrue("meat" in Third.items())
    }

    @Test
    fun whatFriendlyBallKeepsGoesWithIt() = played(items = listOf("friendly_ball glass_cannon"), monsters = "leech dip").run {
        Me.uses("friendly_ball", "leech")
        goesOn()
        assertFalse("leech" in table.monsters.map { it.card.id })
        assertEquals("everyone sees what it keeps", listOf("Leech"), table.seen(You).piles.first { it.id.name == "owned" && it.id.seat == Me }.run { faded.map { "${pieces[it]}" } })

        Me.uses("glass_cannon", "friendly_ball")
        goesOn()
        assertTrue("leech" in discarded(Stock.MONSTERS))
    }

    @Test
    fun whoeverBecomesEdenPicksAnItemToStartWith() = played(items = listOf("the_d6 the_clicker"), treasure = "meat dinner synthoil").run {
        table = table.copy(outside = listOf(card("eden"), card("cain")))
        Me.uses("the_clicker")
        goesOn()
        listOf("eden", "dinner").forEach(::answers)

        assertEquals("eden", table.character(Me).card.id)
        assertEquals(listOf("dinner"), Me.items())
        assertTrue(table.isEternal(thing("dinner")))
        assertEquals(listOf("cain", "isaac"), table.outside.map { it.id })
    }

    @Test
    fun aHelperIsAskedToRoll() = played(items = listOf("", "sibling_rivalry"), monsters = "fatty dip").run {
        Me.does(Action.Declares(Declaration.ATTACK))
        You.uses("sibling_rivalry", You)
        goesOn()
        answers("fatty")
        goesOn()
        strikes(6)

        assertEquals("Roll to attack", table.seen(You).ask)
        assertEquals(setOf(You), table.waitsFor)
    }

    /** The item that would keep it from dying is out of play by then. */
    @Test
    fun theRevenantMayBeGoneBeforeItTurns() = played(characters = "isaac the_deserter", items = listOf("", "anima_sola the_clicker"), monsters = "fatty dip").run {
        table = table.copy(outside = listOf(card("cain"))).with(thing("anima_sola").number) { copy(copy = Copy(card("the_revenant"))) }
        attacks("the_revenant")
        repeat(thing("the_revenant").card.health - 1) { strikes(6) }
        attackRoll(6)
        while (waiting.none { it.cause.part?.card?.id == "the_revenant" }) okay()
        You.uses("the_clicker")
        goesOn()

        assertFalse(isThere("the_revenant"))
        assertEquals("cain", table.character(You).card.id)
    }

    @Test
    fun deadWeightCancelsWhatGoesOffAlone() = played(items = listOf("dead_weight", "sack_of_pennies"), monsters = "fatty dip").run {
        val number = 1
        fun waits(card: String, event: Event) = Waiting.WentOff(number, Cause(You, thing(card).number, Part(card(card), 0), event = event))
        fun mayCancel(waiting: Waiting) = Scope(table.copy(stack = listOf(waiting)), Cause(Me)).let { aTrigger.finds(it).isNotEmpty() }

        assertTrue(mayCancel(waits("sack_of_pennies", Event.GainedSoul(Me))))
        assertTrue(mayCancel(waits("fatty", Event.GainedSoul(Me))))
        assertFalse("instead of something", mayCancel(waits("fatty", Event.AboutTo(number))))
        assertFalse("neither a monster's nor an item's", mayCancel(waits("dead_weight", Event.GainedSoul(Me)).run { copy(cause = cause.copy(part = Part(card("soul_of_envy"), 0))) }))
    }

    @Test
    fun friendlyBallCatchesNothingOnceItIsGoneOrFull() {
        played(items = listOf("friendly_ball glass_cannon"), monsters = "leech dip").run {
            Me.uses("friendly_ball", "leech")
            table = table.without(thing("friendly_ball").number)
            goesOn()
            assertTrue("leech" in table.monsters.map { it.card.id })
        }
        played(items = listOf("friendly_ball"), monsters = "leech dip").run {
            Me.uses("friendly_ball", "leech")
            table = table.placed(Copy(card("clotty")), Spot.Under(thing("friendly_ball").number)).second
            goesOn()
            assertEquals(listOf("clotty"), table.things.filter { it.at is Spot.Under }.map { it.card.id })
        }
    }

    @Test
    fun whatIsBidCannotBeGivenAway() = played(players = 3, items = listOf("auction_gavel"), cents = 10).run {
        table = table.with(Third) { copy(cents = 20) }
        Me.uses("auction_gavel", "meat")
        goesOn()
        answers("10¢")
        assertEquals(0, You.cents)
        assertFalse(Action.Gives(Me, 1) in table.actions(You))
        answers("Pass")

        assertEquals(listOf(20, 0), listOf(Me, You).map { it.cents })
        assertTrue("meat" in You.items())
    }

    @Test
    fun aHelperIsPaidForWhatWasAttackedAlone() = played(players = 3, items = listOf("sibling_rivalry", "", "mr_boom"), monsters = "fatty pooter").run {
        Me.uses("sibling_rivalry", You)
        goesOn()
        attacks("fatty")
        val had = You.hand().size + You.cents
        table = table.with(thing("pooter").number) { copy(hurt = card.health - 1) }
        attackRoll(6)
        Third.uses("mr_boom", "pooter")
        goesOn()

        assertFalse("pooter" in table.monsters.map { it.card.id })
        assertEquals(had, You.hand().size + You.cents)
    }

    @Test
    fun hemoptysisMakesAnAttackOneForGood() = played(items = listOf("hemoptysis curse_of_the_hunted"), monsters = "fatty dip").run {
        table = table.with(thing("hemoptysis").number) { copy(counters = 1) }
        Me.uses("hemoptysis", "Make its attack 1", "fatty")
        goesOn()
        assertEquals(1, table.attack(thing("fatty").target))
        table = table.without(thing("curse_of_the_hunted").number)
        assertEquals(1, table.attack(thing("fatty").target))
    }

    @Test
    fun blackHeartGoesOffOnceForADeath() = played(players = 3, hands = listOf("black_heart xiii_death"), characters = "isaac maggy bethany").run {
        table = table.with(Me.target) { copy(isUsed = false) }
        Me.plays("black_heart", You)
        goesOn()
        val part = table.lasting.filter { it.what == null }.map { it.cause.part }
        assertEquals(1, part.size)
        assertEquals(1, table.happens(Event.Died(You.target, null, null)).due.count { it.cause.source == table.lasting.first().cause.source })
    }

    /** By Magic Marker, here a 1 or 2 is a 2 alone. */
    @Test
    fun rollThreeTimesGoesOnPastARollItSaysNothingOf() = played(hands = listOf("pills_2_r")).run {
        Me.plays("pills_2_r")
        table = table.copy(lasting = listOf(Lasting(Cause(Me, fixed = listOf(Marked.ROLL.ordinal, 1)), thing("pills_2_r").target, Stat.MARKED, 1)))
        goesOn()
        for (number in listOf(1, 1, 2)) {
            nextRolls(number)
            answers("Roll")
            goesOn()
        }

        assertEquals(listOf(1, 1, 2), table.turn.rolls.map { it.number })
        assertEquals(1, table.sum(Stat.ATTACK, Me.target))
    }

    @Test
    fun twoItemsAreTwo() = played(items = listOf("contract_from_below punching_bag meat", "mr_boom sack_of_pennies")).run {
        Me.uses("contract_from_below", "mr_boom", "punching_bag")

        assertFalse(thing("punching_bag").target in checkNotNull(table.asked).question.options)
    }

    @Test
    fun shadowGetsNothingThatRibOfGreedKeeps() = played(hands = listOf("a_penny"), items = listOf("rib_of_greed meat", "shadow")).run {
        table = table.with(Me.target) { copy(hurt = 1) }.with(You) { copy(hand = listOf(Copy(card("bomb")))) }.copy(turn = Turn(You, Phase.ACTION))
        You.plays("bomb", Me)
        goesOn()
        while (table.asked != null) { answers("meat"); goesOn() }

        assertEquals(listOf("a_penny"), Me.hand())
        assertEquals(listOf(3, 3), listOf(Me, You).map { it.cents })
    }
}
