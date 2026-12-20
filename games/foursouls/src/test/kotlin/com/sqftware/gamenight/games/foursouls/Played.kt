package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats

internal val Me = Seat(0)
internal val You = Seat(1)
internal val Third = Seat(2)

/**
 * A table in the middle of [Me]'s turn, with cards by the names they have in the card list, a space between them. The decks have nothing in them that does anything when it
 * comes, but for those put on top: the last of [loot], [treasure] and [deck] is drawn first.
 */
internal fun played(
    players: Int = 2, hands: List<String> = emptyList(), items: List<String> = emptyList(), monsters: String = "fatty dip", shop: String = "meat synthoil",
    loot: String = "", treasure: String = "", deck: String = "", cents: Int = 3, characters: String = "isaac maggy judas samson lilith eve",
): Played {
    fun copies(said: String) = said.split(' ').filter { it.isNotEmpty() }.map { Copy(card(it), 0) }
    fun filler(id: String) = List(FILLER) { Copy(card(id), it + 1) }

    val bare = Table(
        seats = seats(players).map { Player(cents, hand = copies(hands.getOrElse(it.index) { "" })) },
        things = emptyList(),
        piles = mapOf(Stock.LOOT to Pile(filler("a_penny") + copies(loot)), Stock.TREASURE to Pile(filler("breakfast") + copies(treasure)), Stock.MONSTERS to Pile(filler("fly") + copies(deck))),
        slots = mapOf(Stock.MONSTERS to copies(monsters).size, Stock.TREASURE to copies(shop).size),
        turn = Turn(Me, Phase.ACTION),
        seed = 1,
    )
    val laid = copies(monsters).mapIndexed { slot, card -> card to Spot.Slot(Stock.MONSTERS, slot) } + copies(shop).mapIndexed { slot, card -> card to Spot.Slot(Stock.TREASURE, slot) } +
        seats(players).flatMap { seat -> (copies(characters.split(' ')[seat.index]) + copies(items.getOrElse(seat.index) { "" })).map { it to Spot.With(seat) } }

    return Played(laid.fold(bare) { table, (card, spot) -> table.placed(card, spot).second }.settled())
}

private const val FILLER = 30

/** A game that a test plays, move by move. */
internal class Played(var table: Table) {
    // What a test says to do

    /** Plays [card], aimed as it asks: at a seat, at a card in play by its name, or with a word or a number. */
    fun Seat.plays(card: String, vararg aims: Any) = does(Action.Plays(table[this].hand.first { it.card.id == card }), *aims)
    fun Seat.uses(item: String, vararg aims: Any) = does(Action.Uses(thing(item).number), *aims)

    fun Seat.does(action: Action, vararg aims: Any) {
        check(action in table.actions(this)) { "$this can't do $action, only ${table.actions(this)}" }
        table = table.after(this, action)
        aims.forEach { answers(it) }
    }

    /** Whoever is asked picks [with]. */
    fun answers(with: Any) {
        val question = checkNotNull(table.asked) { "Nobody is asked anything, with ${table.stack} on the stack" }.question
        val answer = question.options.firstOrNull { it.means(with) } ?: error("Asked ${question.says}, nobody can answer $with, only ${question.options}")

        question.seat.does(Action.Answers(answer))
    }

    private fun Target.means(said: Any): Boolean = when (this) {
        is Target.OfPlayer -> seat == said
        is Target.OfThing -> table.thing(number)?.card?.id == said
        is Target.OfWaiting -> table.stack.first { it.number == number }.let { it.cause.part?.card?.id == said || it is Waiting.Roll && it.value == said }
        is Target.OfCard -> copy.card.id == said
        is Target.OfStock -> stock == said
        is Target.OfNumber -> number == said
        is Target.OfWord -> word == said
        is Target.OfBoth -> error("Asked one at a time")
    }

    fun attacks(what: Any, vararg more: Any) {
        table.active.does(Action.Declares(Declaration.ATTACK))
        goesOn()
        answers(what)
        more.forEach(::answers)
        goesOn()
    }

    /** Throws the next die of the fight, which shows [number], and waits on it. */
    fun attackRoll(number: Int) {
        nextRolls(number)
        table.active.does(Action.RollsAttack)
    }

    /** As that, with all that comes of it. */
    fun strikes(number: Int) {
        attackRoll(number)
        goesOn()
    }

    fun endsTurn() {
        table.active.does(Action.Declares(Declaration.END))
        goesOn()
    }

    /** Everyone says OK to the top of the stack, and has seen what comes of it. */
    fun okay() {
        table.seats.indices.map(::Seat).filter { Action.SaysOkay in table.actions(it) }.forEach { if (table.isOpen) it.does(Action.SaysOkay) }
        sees()
    }

    fun sees() {
        while (table.isShowing) table = checkNotNull(FourSouls.onward(table))
    }

    /** Everyone says OK to all there is, until someone has something to decide. */
    fun goesOn() {
        sees()
        while (table.isOpen) okay()
    }

    /** Has the next dice show [numbers]. */
    fun nextRolls(vararg numbers: Int) {
        val seed = generateSequence(0L) { it + 1 }.first { seed ->
            generateSequence(table.copy(seed = seed).random { it.nextInt(1, 7) }) { (_, table) -> table.random { it.nextInt(1, 7) } }.take(numbers.size).map { it.first }.toList() == numbers.toList()
        }
        // What is under way starts from there again with each answer
        table = table.copy(seed = seed, asked = table.asked?.run { copy(from = from.copy(seed = seed)) })
    }

    // What a test looks at

    fun thing(id: String): Thing = table.things.last { it.card.id == id }
    fun isThere(id: String): Boolean = table.things.any { it.card.id == id }
    fun Seat.items(): List<String> = table.items(this).map { it.card.id }
    fun Seat.hand(): List<String> = table[this].hand.map { it.card.id }
    val Seat.cents: Int get() = table[this].cents
    val Seat.health: Int get() = table.health(target)
    fun health(id: String): Int = table.health(thing(id).target)
    fun discarded(stock: Stock): List<String> = table.piles.getValue(stock).discard.map { it.card.id }
    val waiting: List<Waiting> get() = table.stack
}
