package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.ScannedCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

private const val HEDGE_FUNDS = "hedge_fund hedge_fund hedge_fund hedge_fund hedge_fund"
private const val GAMBLES = "sure_gamble sure_gamble sure_gamble sure_gamble sure_gamble"

internal fun cards(ids: String): List<Card> = ids.split(' ').filter { it.isNotEmpty() }.map(::card)

/**
 * A table laid out by a test, on which each thing is called by the id of its card, and each answer by what it says or the card it is about:
 * "corroder" breaks all that is left with it, "corroder 0" the first line alone, and "datasucker!" uses it. What a test does not answer is declined.
 */
internal class Laid(turn: Side, corp: String = "making_news", runner: String = "noise", hq: String = "", rnd: String = HEDGE_FUNDS, grip: String = "", stack: String = GAMBLES, credits: Int = 10, clicks: Int = if (turn == Side.CORP) 3 else 4) {
    var table = Table(
        Player(credits, cards(hq), cards(rnd)), Player(credits, cards(grip), cards(stack)), listOf(Thing(0, card(corp), Spot.Before), Thing(1, card(runner), Spot.Before)),
        Turn(turn, clicks), born = 2, seed = 1,
    )

    /** What the last thing done offered on its way, the Corp's cards that the Runner saw, and all that both were shown. */
    val offered = mutableSetOf<Any>()
    val shown = mutableListOf<String>()
    val seen = mutableListOf<String>()

    val corp get() = table.corp
    val runner get() = table.runner
    val clicks get() = table.turn.clicks
    val succeeded: Boolean get() {
        check(table.turn.side == Side.RUNNER) { "Their turn is over, and what happened in it forgotten" }

        return Mark.SUCCEEDED in table.turn.marks
    }

    fun puts(id: String, at: Spot = Spot.Rig, isUp: Boolean = true, advanced: Int = 0, counters: Int = 0, credits: Int = 0): Int {
        table = table.copy(things = table.things + Thing(table.born, card(id), at, isUp, advanced, counters, credits), born = table.born + 1)

        return table.born - 1
    }

    fun change(id: String, change: Thing.() -> Thing) {
        table = table.with(thing(id), change)
    }

    /** The cards that [by] sees on any piece of ice, though they lie elsewhere. */
    fun marksOnIce(by: Side): List<String> = table.seen(table.seat(by)).piles.filter { it.label == "On it" }.flatMap { pile -> pile.faded.map { (pile.pieces[it] as ScannedCard).card } }

    fun find(id: String): Thing? = table.things.firstOrNull { it.card.id == id }
    fun thing(id: String): Thing = checkNotNull(find(id)) { "$id is not in play" }
    fun strength(id: String): Int = table.strength(thing(id))

    fun plays(id: String, vararg says: Any) = does(Action.Plays(card(id)), *says)
    /** In the rig, where exactly is only asked if there is a choice. */
    fun installs(id: String, at: Spot = Spot.Rig, vararg says: Any) = does(installing(id, at), *listOfNotNull(at.takeIf { table.spotsFor(card(id)).count(table::isInRig) > 1 && table.isInRig(at) }).toTypedArray(), *says)
    private fun installing(id: String, at: Spot) = Action.Installs(card(id), if (table.isInRig(at)) Spot.Rig else at)
    fun uses(id: String, vararg says: Any) = does(Pick.Uses(thing(id).number, 0), *says)
    fun runs(server: Int, vararg says: Any) = does(Action.Runs(server), *says)
    fun scores(id: String, vararg says: Any) = does(Pick.Scores(thing(id).number), *says)
    fun rezzes(id: String, vararg says: Any) = does(Pick.Rezzes(thing(id).number), *says)

    fun canPlay(id: String): Boolean = Action.Plays(card(id)) in table.actions()
    fun canUse(id: String): Boolean = Pick.Uses(thing(id).number, 0) in table.actions()
    fun canInstall(id: String, at: Spot = Spot.Rig): Boolean = at in table.spotsFor(card(id)) && installing(id, at) in table.actions()

    fun does(action: Action, vararg says: Any) {
        assertTrue("$action is not among ${table.actions()}", action in table.actions())
        table = table.after(action)
        hears(says.toList())
    }

    /** Ends the turn with whatever clicks are left, and comes to where the other side can act. */
    fun passes(vararg says: Any) {
        table = table.copy(turn = table.turn.copy(clicks = 0)).settled()
        if (table.asked == null && table.turn.side == Side.CORP && table.turn.clicks == 0) table = table.after(Action.EndsTurn)
        hears(says.toList())
    }

    private fun hears(says: List<Any>) {
        val left = says.toMutableList()
        offered.clear()

        while (true) {
            val question = table.asked?.question ?: break
            assertTrue("too long for beside the buttons: ${question.says}", question.says.length <= 30)
            if (question.by != Side.CORP) seen.addAll(question.cards.filter { it.side == Side.CORP }.map { it.id })
            if (question.by == null) shown.addAll(question.cards.map { it.id })
            question.options.forEach { offered.addAll(table.names(it, question)) }

            val said = question.options.firstOrNull { left.firstOrNull() in table.names(it, question) }?.also { left.removeAt(0) }
            table = table.afterAnswer(said ?: question.declined())
        }
        assertEquals("never asked for", emptyList<Any>(), left)
    }

    private fun Question.declined(): Pick = when {
        Pick.Word("Jack out") in options || options.first() is Pick.Many -> options.first()
        options.size == 1 || options.last() is Pick.Word -> options.last()
        else -> error(fail("The test has no answer to $this"))
    }

    private fun Table.namesOf(number: Int): Set<Any> = setOf(number, checkNotNull(this[number]).card.id)

    private fun Table.names(pick: Pick, question: Question): Set<Any> = when (pick) {
        is Pick.It -> namesOf(pick.number)
        is Pick.Rezzes -> namesOf(pick.number)
        is Pick.Scores -> namesOf(pick.number)
        is Pick.Laid -> setOf(question.cards[pick.at].id)
        is Pick.InHand -> setOf(pick.card.id)
        is Pick.Place -> setOf((pick.spot as? Spot.Root)?.server?.serverName ?: pick.spot)
        is Pick.Many -> setOf(pick.number)
        is Pick.Word -> setOf(pick.word)
        is Pick.Breaks -> checkNotNull(this[pick.with]).card.id.let { with -> if (pick.line == null) setOf(with) else setOfNotNull("$with ${pick.line}", with.takeIf { unbroken().size == 1 }) }
        is Pick.Uses -> checkNotNull(this[pick.number]).card.id.let { setOf(if (pick.ability == 0) "$it!" else "$it!${pick.ability}") }
        Pick.Seen -> emptySet()
    }
}

/** The first remote server. */
internal const val REMOTE = ARCHIVES + 1

/** What the Runner pays to get past so [many] of a piece of ice, all of it broken [with] one icebreaker, or null where that cannot. */
internal fun priceToPass(with: String, ice: String, many: Int = 1): Int? {
    fun laid() = Laid(Side.RUNNER, grip = "diesel diesel diesel diesel diesel", credits = 30).apply {
        puts(with)
        repeat(many) { puts(ice, Spot.Ice(HQ)) }
    }
    if (laid().run { runs(HQ).let { with !in offered && "$with 0" !in offered } }) return null

    return laid().run {
        runs(HQ, *Array(many) { with })
        assertTrue("$with did not get past $ice", succeeded)
        30 - runner.credits
    }
}
