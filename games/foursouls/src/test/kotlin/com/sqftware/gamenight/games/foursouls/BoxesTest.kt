package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Gold Box and Four Souls+ add, where no situation of the other version says it. */
class BoxesTest {
    @Test
    fun eachIsInTheDecksOnlyByItsRule() {
        assertEquals(setOf(Box.BASE), dealt(Rules.DEFAULT))
        for (box in Box.entries - Box.BASE) assertEquals(setOf(Box.BASE, box), dealt(Rules.DEFAULT.with(checkNotNull(box.rule), true)))
    }

    private fun dealt(rules: Rules): Set<Box> = FourSouls.start(3, rules, seed = 1).run { piles.values.flatMap { it.deck } }.map { it.card.boxes[it.number - 1] }.toSet()

    @Test
    fun getOutOfJailCardSilencesTheOthersUntilTheTurnIsOver() = played(hands = listOf("get_out_of_jail_card two_cents bomb", "butter_bean"), items = listOf("", "mr_boom")).run {
        Me.plays("get_out_of_jail_card")
        goesOn()
        Me.plays("two_cents")
        goesOn()
        assertEquals("nobody could answer it", 5, Me.cents)

        endsTurn()
        You.uses("mr_boom", "dip")
        assertEquals(1, waiting.size)
    }

    @Test
    fun curseOfTinyHandsKeepsTwoCards() = played(hands = listOf("a_penny bomb two_cents a_dime"), items = listOf("curse_of_tiny_hands")).run {
        endsTurn()
        listOf("bomb", "a_dime").forEach(::answers)

        assertEquals(listOf("a_penny", "two_cents"), Me.hand())
        assertEquals(You, table.active)
    }

    /** Else the Penny would add to it twice. */
    @Test
    fun aGainThatADieDecidesIsAddedToOnce() = played(hands = listOf("three_cents"), items = listOf("counterfeit_penny poker_chip"), cents = 0).run {
        Me.plays("three_cents")
        goesOn()
        nextRolls(5)
        answers("Roll")
        goesOn()

        assertEquals("twice 3¢, and 1¢ more", 7, Me.cents)
    }

    /** They would leave an item nowhere. */
    @Test
    fun aLootCardIsNeverUsedAsWhatHasToBeAnItem() = played(hands = listOf("questionmark_card"), items = listOf("", "decoy modeling_clay diplopia chaos_card pandoras_box jar_of_flies meat")).run {
        assertFalse(Action.Plays(table[Me].hand.single()) in table.actions(Me))
    }

    @Test
    fun aFirstAttackThatMissesKnightHurtsItByAsMuchAsOneThatHits() = played(items = listOf("curved_horn"), monsters = "knight dip").run {
        attacks("knight")
        strikes(1)

        assertFalse("2 health, by an attack of 1 and 1 more", isThere("knight"))
        assertEquals("dead before it could hurt Me", table.mostHealth(Me.target), Me.health)
    }

    /** "Each player takes" it, whoever used the card. */
    @Test
    fun whatEachPlayerTakesIsNobodysDoing() = played(items = listOf("head_of_the_keeper rainbow_baby head_of_krampus"), cents = 0).run {
        Me.uses("rainbow_baby", "Each player takes 1 damage")
        goesOn()
        assertEquals(0, Me.cents)

        Me.uses("head_of_krampus")
        goesOn()
        nextRolls(4)
        answers("Roll")
        goesOn()
        assertEquals("dealt to two monsters, with 2¢ for the Dip it killed and 1¢ on it", 5, Me.cents)
    }

    @Test
    fun whatAMonsterDoesIsNoPlayersDoing() = played(items = listOf("head_of_the_keeper", "head_of_the_keeper"), monsters = "dople fatty", cents = 0).run {
        attacks("dople")
        strikes(6)

        assertEquals("for the hit alone", 1, Me.cents)
        assertEquals("hurt by the Dople", table.mostHealth(You.target) - 1, You.health)
        assertEquals(0, You.cents)
    }

    /** All of a table is somewhere, whatever is asked. */
    @Test
    fun blackCandleAsksBeforeAnyCardMoves() = played(items = listOf("black_candle"), deck = "curse_of_pain dip").run {
        val before = table.piles.getValue(Stock.MONSTERS).deck.size
        Me.uses("black_candle")
        goesOn()
        answers("Done")

        assertEquals(before, table.piles.getValue(Stock.MONSTERS).deck.size)
    }

    @Test
    fun momsHeartNamesTheWinner() = played(players = 3, items = listOf("chaos_card"), monsters = "moms_heart dip").run {
        table = listOf(You, Third).fold(table) { table, seat -> table.placed(Copy(card("monstro"), seat.index), Spot.SoulOf(seat)).second }.let { it.placed(Copy(card("satan"), 0), Spot.SoulOf(You)).second }.with(You) { copy(isDead = true) }
        Me.uses("chaos_card", "Kill a player or monster", "moms_heart")
        goesOn()
        assertEquals("the only one to pick from, dead or not", listOf(You.target), checkNotNull(table.asked).question.options)
        answers(You)
        goesOn()

        assertEquals(setOf(You), table.winners)
        assertEquals(listOf(setOf(You), setOf(Me), setOf(Third)), checkNotNull(FourSouls.outcome(table)).places.map { it.toSet() })
    }

    @Test
    fun guppysEyeOpensEveryHandButItsHoldersOwn() = played(players = 3, hands = listOf("bomb a_dime", "two_cents pills", "a_nickel"), items = listOf("guppys_eye")).run {
        fun open(by: Seat) = table.seen(by).piles.filter { it.id.name == "hand" && it.id.seat != by }.associate { it.id.seat to it.pieces.map(Any?::toString) }

        assertEquals(mapOf(You to listOf("2 Cents!", "Pills!"), Third to listOf("A Nickel!")), open(Me))
        assertEquals("all see it, but nobody sees Mine", mapOf(Third to listOf("A Nickel!")), open(You))
    }

    @Test
    fun ofTheDiceOfMutantSpiderItsPlayerTouchesTheOneThatCounts() = played(items = listOf("", "mutant_spider"), monsters = "fatty dip").run {
        Me.does(Action.Declares(Declaration.ATTACK))
        You.uses("mutant_spider")
        goesOn()
        answers("fatty")
        goesOn()
        attackRoll(3)

        val dice = table.seen(Me).piles.filter { it.id.name.startsWith("laid out ") && it.pieces.single() is Die }
        assertEquals("all four are there for everyone to see", dice, table.seen(You).piles.filter { it in dice })
        assertEquals(4, dice.size)
        assertEquals("not for Me to pick", emptyList<Action>(), table.actions(Me).filterIsInstance<Action.Answers>())
        assertEquals("each of them, equal or not", 4, table.actions(You).filterIsInstance<Action.Answers>().map { table.moveFor(You, it) }.toSet().size)

        val last = checkNotNull(table.asked).question.dice.last()
        You.does(Action.Answers(Target.OfNumber(3)))
        assertEquals(last, (waiting.last() as Waiting.Roll).value)
        assertEquals("one die, that lies as it was picked", listOf(0), table.seen(Me).piles.single { it.id.name == "die" }.rolls)
    }

    @Test
    fun whatMustBeAttackedAddsUp() = played(items = listOf("monster_manual the_battery"), monsters = "fatty dip").run {
        for (monster in listOf("fatty", "dip")) {
            Me.uses("monster_manual", monster)
            goesOn()
            if (thing("monster_manual").isUsed && monster == "fatty") Me.uses("the_battery", "monster_manual").also { goesOn() }
        }

        assertEquals(setOf("fatty", "dip"), table.attackable().map { checkNotNull(table.thing((it as Target.OfThing).number)).card.id }.toSet())
        assertEquals(listOf("fatty", "dip"), table.turn.owedTo.map { checkNotNull(table.thing(it.single())).card.id })
    }

    @Test
    fun whoeverMustAttackIsToldWhat() {
        assertEquals("You must attack Krampus", played(monsters = "krampus dip").table.seen(Me).ask)
        assertEquals("You must attack", played(items = listOf("curse_of_blood_lust")).table.seen(Me).ask)
    }

    @Test
    fun aCardUsedAsAnotherSaysSo() = played(hands = listOf("questionmark_card"), items = listOf("", "mystery_sack")).run {
        Me.plays("questionmark_card")

        assertEquals("${Me.named} plays ? Card as Mystery Sack", table.told)
    }
}
