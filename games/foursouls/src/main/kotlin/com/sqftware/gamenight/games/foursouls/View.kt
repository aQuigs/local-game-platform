package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.table.WordLine
import com.sqftware.gamenight.table.named

private val played = PileId("played")
private val look = PileId("look")

private fun handOf(seat: Seat) = PileId("hand", seat)
private fun itemsOf(seat: Seat) = PileId("items", seat)
private fun soulsOf(seat: Seat) = PileId("souls", seat)
private fun deck(stock: Stock) = PileId(stock.name.lowercase())
private fun discard(stock: Stock) = PileId("${stock.name.lowercase()} discard")
private fun slot(stock: Stock, number: Int) = PileId("${stock.name.lowercase()} $number")

private val Card.piece: Piece get() = WordCard(listOf(WordLine("", Dye.WHITE, name)), at = 0)

/** What [seat] is shown. */
internal fun Table.seen(by: Seat): TableView {
    fun row(id: PileId, label: String, cards: List<Piece?>, place: PilePlace = PilePlace.AtSeat) = PileView(id, label, PileLayout.ROW, cards, place)
    fun stack(id: PileId, label: String, cards: List<Piece?>) = PileView(id, label, PileLayout.STACK, cards, PilePlace.InMiddle)

    val stocks = slots.keys.flatMap { stock -> inSlots(stock).map { stack(slot(stock, (it.at as Spot.Slot).number), healthOf(it), listOf(it.card.piece)) } }
    val seesTreasure = by == active && items(by).any { it.card.does.showsTopTreasure }
    val decks = piles.flatMap { (stock, pile) -> listOf(stack(deck(stock), stock.word.replaceFirstChar(Char::uppercase), pile.deck.mapIndexed { index, copy -> if (seesTreasure && stock == Stock.TREASURE && index == pile.deck.lastIndex) copy.card.piece else null }), stack(discard(stock), "", pile.discard.map { it.card.piece })) }
    // Theirs alone to see, until they have aimed it
    val aimed = (asked?.act as? Act.Plays)?.takeIf { it.seat == by }?.card
    val laidOut = asked?.question?.takeIf { it.seat == by || it.isShownToAll }?.cards.orEmpty()

    val theirs = around(by).flatMap { seat ->
        listOf(
            row(itemsOf(seat), "", things(seat).map { it.card.piece }),
            row(soulsOf(seat), "", souls(seat).map { it.card.piece }),
            PileView(handOf(seat), "", PileLayout.SPREAD, if (seat == by) (this[seat].hand - listOfNotNull(aimed).toSet()).map { it.card.piece } else this[seat].hand.map { null }),
        )
    }

    return TableView(
        stocks + decks + listOfNotNull(stack(played, "", listOfNotNull(topCard?.piece, aimed?.card?.piece)), stack(look, "", laidOut.map { it.card.piece }).takeIf { laidOut.isNotEmpty() }) + theirs,
        notice = told.ifEmpty { null }?.let { Notice(it) },
        facts = if (opening != null) emptyList() else around(by).flatMap { factsOf(it) },
        ask = asked?.question?.takeIf { it.seat == by }?.says.orEmpty(),
    )
}

private fun Table.factsOf(seat: Seat): List<Fact> = listOf(
    Fact("Souls", "${score(seat)}", setOf(seat)),
    Fact("♥", if (this[seat].isDead) "dead" else "${health(seat.target)}/${mostHealth(seat.target)}", setOf(seat)),
    Fact("⚔", "${attack(seat.target)}", setOf(seat)),
    Fact("¢", "${this[seat].cents}", setOf(seat)),
)

private fun Table.healthOf(thing: Thing): String = if (thing.card.kind == Kind.MONSTER) "${health(thing.target)} of ${mostHealth(thing.target)}" else ""

/** The card on top of the stack, or that it comes from. */
private val Table.topCard: Card? get() = stack.lastOrNull()?.cause?.run { part?.card ?: source?.let(::thing)?.card }

/** What happens next, for everyone to read. */
internal val Table.told: String get() {
    if (opening != null) return ""

    return when (val top = stack.lastOrNull()) {
        null -> if (turn.fight == null) "${active.named}'s turn" else "${active.named} fights ${thing(turn.fight.monster)?.card?.name}"
        is Waiting.Loot -> "${top.by.named} plays ${name(top)}${aimedAt(top.cause)}"
        is Waiting.Use -> "${top.by.named} uses ${name(top)}${aimedAt(top.cause)}"
        is Waiting.WentOff -> "${name(top)}${aimedAt(top.cause)}"
        is Waiting.Roll -> "${top.by.named} rolls a ${top.value}"
        is Waiting.Hit -> "${name(top.who)} is about to take ${top.amount} damage"
        is Waiting.Dying -> "${name(top.who)} is about to die"
        is Waiting.Declared -> "${top.by.named} ${top.what.told}"
        is Waiting.Step -> "${name(top.who)} is dead"
    }
}

private val Declaration.told get() = when (this) {
    Declaration.ATTACK -> "is about to attack"
    Declaration.BUY -> "is about to buy something"
    Declaration.END -> "ends their turn"
}

private fun name(waiting: Waiting): String = waiting.cause.part?.card?.name ?: "a trinket"
private fun Table.aimedAt(cause: Cause): String = cause.aim?.let { ": ${name(it)}" }.orEmpty()

private fun Table.name(target: Target): String = when (target) {
    is Target.OfPlayer -> target.seat.named
    is Target.OfThing -> thing(target.number)?.card?.name ?: "what is gone"
    is Target.OfWaiting -> stack.firstOrNull { it.number == target.number }?.let { if (it is Waiting.Roll) "the ${it.value}" else name(it) } ?: "what is gone"
    is Target.OfCard -> target.copy.card.name
    is Target.OfStock -> "the ${target.stock.word} deck"
    is Target.OfNumber -> "${target.number}"
    is Target.OfWord -> target.word
    is Target.OfBoth -> "${name(target.one)} and ${name(target.other)}"
}

/** How [seat] makes [action] at the table. */
internal fun Table.moveFor(seat: Seat, action: Action): Move = when (action) {
    is Action.Picks -> Move.Say(action.character.name)
    Action.RollsToStart, Action.RollsAttack -> Move.Say("Roll")
    is Action.Plays -> Move.Play(handOf(seat), listOf(this[seat].hand.indexOf(action.card)), played)
    is Action.Uses -> Move.Say("Use ${thing(action.thing)?.card?.name} (${action.thing})", at = listOf(itemsOf(seat)))
    is Action.Declares -> Move.Say(action.what.word)
    is Action.Answers -> if (action.with is Target.OfPlayer) Move.Point(action.with.seat) else Move.Say(answer(action.with))
    Action.PutsBack -> Move.Say("Put it back")
    Action.SaysOkay -> Move.Say("OK")
    Action.Waits -> Move.Say("Wait!")
    Action.GoesOn -> Move.Say("Go on")
    is Action.LetsGo -> Move.Say(if (action.isOn) "Let things go" else "Respond again")
    is Action.Gives -> Move.Say("Give ${action.to.named} ${action.cents}¢")
}

/** With its number, where two may have the same name. */
private fun Table.answer(target: Target): String = when (target) {
    is Target.OfThing -> "${name(target)} (${target.number})"
    is Target.OfWaiting -> "${name(target)} (${target.number})"
    is Target.OfCard -> "${name(target)} (${target.copy.card.id} ${target.copy.number})"
    else -> name(target).replaceFirstChar(Char::uppercase)
}

private val Declaration.word get() = when (this) {
    Declaration.ATTACK -> "Attack"
    Declaration.BUY -> "Buy"
    Declaration.END -> "End turn"
}
