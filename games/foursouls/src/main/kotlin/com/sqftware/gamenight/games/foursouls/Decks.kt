package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named

// What cards do with the decks and the slots that are filled from them

/** The top [many] cards of [stock], or as many as there are, the first to be drawn first. */
private fun Doing.top(stock: Stock, many: Int = 1): List<Copy> = table.piles.getValue(stock).deck.takeLast(many).asReversed()

private fun Doing.takesAway(stock: Stock, cards: List<Copy>) {
    table = table.with(stock) { copy(deck = deck - cards.toSet()) }
}

/** The first of [cards] on top of the others. */
fun Doing.putOnTop(stock: Stock, cards: List<Copy>) {
    table = table.with(stock) { copy(deck = deck + cards.asReversed()) }
}

/** In an order that nobody knows. */
fun Doing.putUnder(stock: Stock, cards: List<Copy>) {
    val (shuffled, left) = table.shuffled(cards)
    table = left.with(stock) { copy(deck = shuffled + deck) }
}

/** Shows them [cards], for as long as they like. */
suspend fun Doing.look(cards: List<Copy>, says: String) {
    if (cards.isNotEmpty()) ask(Question(me, says, listOf(Doing.DONE), silence = Doing.DONE.takeIf { !isMyTurn }, cards = cards))
}

suspend fun Doing.reorder(stock: Stock, many: Int) {
    val left = top(stock, many).toMutableList()
    val order = mutableListOf<Copy>()
    while (left.isNotEmpty()) order += checkNotNull(choose(left, says = if (order.isEmpty()) "Which goes on top?" else "Which comes next?", cards = left.toList())).also(left::remove)

    takesAway(stock, order)
    putOnTop(stock, order)
}

suspend fun Doing.keepOneOnTop(stock: Stock, many: Int) {
    val cards = top(stock, many)
    val kept = choose(cards, says = "Which stays on top?", cards = cards) ?: return

    takesAway(stock, cards)
    putUnder(stock, cards - kept)
    putOnTop(stock, listOf(kept))
}

suspend fun Doing.lookAtTop(stock: Stock, mayGoUnder: Boolean = false) {
    val cards = top(stock)
    if (cards.isEmpty()) return
    if (!mayGoUnder) return look(cards, "The top of the ${stock.word} deck")

    if (pick("Keep it on top", "Put it on the bottom", says = "The top of the ${stock.word} deck", cards = cards) == 1) {
        takesAway(stock, cards)
        putUnder(stock, cards)
    }
}

/** Turns up the top of [stock] for all to see, to stay or to go to the discard. */
suspend fun Doing.reveal(stock: Stock) {
    val cards = top(stock)

    if (cards.isNotEmpty() && ask(Question(me, "The top of the ${stock.word} deck", listOf(PUT_BACK, DISCARD), silence = PUT_BACK.takeIf { !isMyTurn }, cards = cards, isShownToAll = true)) == DISCARD) mill(stock)
}

private val PUT_BACK = Target.OfWord("Put it back on top")
private val DISCARD = Target.OfWord("Discard it")

/** Puts the top of [stock] in its discard. */
fun Doing.mill(stock: Stock) {
    val (cards, left) = table.drawn(stock, 1)
    table = left.with(stock) { copy(discard = discard + cards) }
}

/** The deck that [card] is of, and that card taken out of its discard. */
fun Doing.fromDiscardToTop(card: Copy) {
    val stock = Stock.entries.first { it.kind == card.card.kind }
    table = table.with(stock) { copy(discard = discard - card) }
    putOnTop(stock, listOf(card))
}

suspend fun Doing.putBack() {
    val card = choose(hand(me), says = "Put which card on the loot deck?") ?: return
    table = table.with(me) { copy(hand = hand - card) }
    putOnTop(Stock.LOOT, listOf(card))
}

/** For a guppy item, of which they pick one where there are more, and shuffles the deck, found or not. */
suspend fun Doing.findGuppyItem() {
    val found = choose(table.piles.getValue(Stock.TREASURE).deck.filter { it.card.isGuppy }.sortedBy { it.card.name })
    if (found != null) takesAway(Stock.TREASURE, listOf(found))
    shuffle(Stock.TREASURE)
    if (found != null) gains(found, me)
}

private fun Doing.shuffle(stock: Stock) {
    val (cards, left) = table.shuffled(table.piles.getValue(stock).deck)
    table = left.with(stock) { copy(deck = cards) }
}

/** Puts the monster of the deck named [id], if it is there, over one that nobody attacks, or in the slot that this leaves as it dies. */
suspend fun Doing.findMonster(id: String) {
    val found = table.piles.getValue(Stock.MONSTERS).deck.firstOrNull { it.card.id == id }
    val slot = if (found == null) null else choose<Any>(listOf(EMPTY) + table.monsters.filterNot { it.isAttacked }, says = "Put ${found.card.name} where?")

    if (found != null) {
        takesAway(Stock.MONSTERS, listOf(found))
        val spot = if (slot is Thing) slot.at else checkNotNull(table.stack.firstNotNullOf { (it as? Waiting.Step)?.takeIf { step -> step.who.isSelf() } }.slot)
        table = table.placed(found, spot).let { (thing, table) -> table.happens(Event.Arrived(thing.number)) }
    }
    shuffle(Stock.MONSTERS)
}

private const val EMPTY = "The empty slot"

/** Puts [monster] in the discard and the top of the deck in its place. */
fun Doing.replace(monster: Thing) {
    putInDiscard(monster)
    cover(monster)
}

/** Puts the top of the monster deck where [monster] lies. */
fun Doing.cover(monster: Thing) {
    table = table.turnedUp(Stock.MONSTERS, monster.at as Spot.Slot).second
}

/** Puts this back in its deck under so many others, so that it is nobody's soul and in no discard. Whether it was still there to be put. */
fun Doing.putSelfInDeck(stock: Stock, under: Int): Boolean {
    val thing = self ?: return false
    table = table.without(thing.number).with(stock) { copy(deck = (deck.size - under).coerceAtLeast(0).let { deck.take(it) + thing.copy + deck.drop(it) }) }

    return true
}

fun Doing.moreSlots(stock: Stock, more: Int) {
    table = table.copy(slots = table.slots + (stock to table.slots.getValue(stock) + more))
}

/** Puts all of [things], which lie in slots, under their deck. */
fun Doing.sweepUnder(stock: Stock, things: List<Thing>) {
    table = things.fold(table) { table, thing -> table.without(thing.number) }
    putUnder(stock, things.map { it.copy })
}

val Stock.word: String get() = when (this) {
    Stock.LOOT -> "loot"
    Stock.TREASURE -> "treasure"
    Stock.MONSTERS -> "monster"
}

// What they do with the turn

fun Doing.addLootPlays(more: Int) = lasts(Lasting(cause, me.target, Stat.LOOT_PLAYS, more))

/** For whoever's turn it is, who [must] make them. */
fun Doing.addAttacks(more: Int, must: Boolean = false) {
    table = table.run { copy(turn = turn.copy(moreAttacks = turn.moreAttacks + more, owed = turn.owed + if (must) more else 0)) }
}

fun Doing.addDeckAttack() {
    table = table.run { copy(turn = turn.copy(moreDeckAttacks = turn.moreDeckAttacks + 1)) }
}

/** Has whoever's turn it is attack the deck so many [times] in it, those they already did among them. */
fun Doing.mustAttackDeck(times: Int) {
    val more = (times - table.turn.deckAttacks).coerceAtLeast(0)
    table = table.run { copy(turn = turn.copy(moreDeckAttacks = turn.moreDeckAttacks + more, owedToDeck = turn.owedToDeck + more)) }
}

fun Doing.mustAttack(monster: Thing) {
    table = table.run { copy(turn = turn.copy(owedTo = monster.number)) }
}

fun Doing.skipNextTurn() {
    table = table.with(me) { copy(skips = skips + 1) }
}

fun Doing.extraTurn() {
    table = table.with(me) { copy(extraTurns = extraTurns + 1) }
}

// What they do among players

fun Doing.everyone(does: (Seat) -> Unit) = table.around(me).forEach(does)

/** Whoever has it gives it to [me], or as they choose. */
suspend fun Doing.isGivenLootBy(who: Seat) {
    choose(hand(who), by = who, says = "Give ${me.named} which card?")?.let { giveLoot(it, from = who, to = me) }
}
