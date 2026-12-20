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

/** Shows them [cards], or everyone, for as long as they like. */
suspend fun Doing.look(cards: List<Copy>, says: String, isShownToAll: Boolean = false) {
    if (cards.isNotEmpty()) ask(Question(me, says, listOf(Doing.DONE), silence = Doing.DONE, cards = cards, isShownToAll = isShownToAll))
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

/** The top cards of [stock], of which the only one may go to the bottom or the discard. */
suspend fun Doing.lookAtTop(stock: Stock, many: Int = 1, mayGoUnder: Boolean = false, mayDiscard: Boolean = false) {
    val cards = top(stock, many)
    if (cards.isEmpty()) return
    if (mayDiscard) return if (ask(Question(me, "The top of the ${stock.word} deck", listOf(PUT_BACK, DISCARD), silence = PUT_BACK, cards = cards)) == DISCARD) mill(stock) else Unit
    if (!mayGoUnder) return look(cards, "The top of the ${stock.word} deck")

    if (choose(listOf("Keep it on top", UNDER), says = "The top of the ${stock.word} deck", cards = cards) == UNDER) {
        takesAway(stock, cards)
        putUnder(stock, cards)
    }
}

private const val UNDER = "Put it on the bottom"

/** Turns up the top of [stock] for all to see, to stay or to go to the discard. */
suspend fun Doing.reveal(stock: Stock) {
    val cards = top(stock)

    if (cards.isNotEmpty() && ask(Question(me, "The top of the ${stock.word} deck", listOf(PUT_BACK, DISCARD), silence = PUT_BACK, cards = cards, isShownToAll = true)) == DISCARD) mill(stock)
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
    val stock = checkNotNull(card.card.stock)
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
        table = table.placed(found, spot).second
    }
    shuffle(Stock.MONSTERS)
}

private const val EMPTY = "The empty slot"

/** Turns up the top [many] monsters for all to see, one of which goes off if it is an event and they want it to, and puts the rest under the deck. */
suspend fun Doing.findEvent(many: Int) {
    val cards = top(Stock.MONSTERS, many)
    val events = cards.filter { it.card.isEvent }
    val picked = ask(Question(me, if (events.isEmpty()) "No event" else "Which event happens?", events.map(::target) + Doing.DONE, silence = Doing.DONE, cards = cards, isShownToAll = true))
    val event = events.firstOrNull { target(it) == picked }

    takesAway(Stock.MONSTERS, cards)
    putUnder(Stock.MONSTERS, cards - setOfNotNull(event))
    if (event != null) table = table.happensNow(event)
}

/** Turns up the top [many] monsters for all to see, gives each curse among them to whom they like, and puts the rest under the deck. */
suspend fun Doing.givesCurses(many: Int) {
    val cards = top(Stock.MONSTERS, many)
    look(cards, "The top of the monster deck", isShownToAll = true)
    val given = cards.filter { it.card.isCurse }.map { it to checkNotNull(choosePlayer(says = "Give ${it.card.name} to whom?")) }

    takesAway(Stock.MONSTERS, cards)
    given.forEach { (curse, to) -> gains(curse, to) }
    putUnder(Stock.MONSTERS, cards - given.map { it.first }.toSet())
}

/** Turns up the monster deck as far as so [many] bosses, which they put over monsters that nobody attacks. The rest go to the discard. */
suspend fun Doing.findBosses(many: Int): List<Thing> {
    val seen = mutableListOf<Copy>()
    while (seen.count { it.card.isBoss } < many) seen += table.drawn(Stock.MONSTERS, 1).let { (cards, left) -> cards.singleOrNull()?.also { table = left } } ?: break
    table = table.with(Stock.MONSTERS) { copy(discard = discard + seen) }
    look(seen, "The bosses, and what lay over them", isShownToAll = true)

    val bosses = seen.filter { it.card.isBoss }
    val open = monsters.filterNot { it.isAttacked }
    val spots = bosses.associateWith { boss -> choose(open, says = "Put ${boss.card.name} on which?")?.at }.filterValues { it != null }
    val top = if (spots.size > 1 && spots.values.distinct().size == 1) choose(spots.keys.toList(), says = "Which one lies on top?") else null

    return spots.entries.sortedBy { it.key == top }.map { (boss, spot) ->
        table.with(Stock.MONSTERS) { copy(discard = discard - boss) }.placed(boss, checkNotNull(spot)).let { (thing, left) -> thing.also { table = left } }
    }
}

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

// What they do with the turn

fun Doing.addLootPlays(more: Int) = lasts(Lasting(cause, me.target, Stat.LOOT_PLAYS, more))

/** For whoever's turn it is, who [must] make them. */
fun Doing.addAttacks(more: Int, must: Boolean = false) {
    lasts(Lasting(cause, whoeverTurnItIs.target, Stat.ATTACKS, more))
    if (must) table = table.run { copy(turn = turn.copy(owed = turn.owed + more)) }
}

fun Doing.addDeckAttacks(more: Int, must: Boolean = false) {
    val owed = if (must) more else 0
    table = table.run { copy(turn = turn.copy(moreDeckAttacks = turn.moreDeckAttacks + more, owed = turn.owed + owed, owedToDeck = turn.owedToDeck + owed)) }
}

/** Has whoever's turn it is attack the deck so many [times] in it, those they already did among them. */
fun Doing.mustAttackDeck(times: Int) {
    val more = (times - table.turn.deckAttacks).coerceAtLeast(0)
    table = table.run { copy(turn = turn.copy(moreDeckAttacks = turn.moreDeckAttacks + more, owedToDeck = turn.owedToDeck + more)) }
}

/** One of [monsters]. */
fun Doing.mustAttack(monsters: List<Thing>) {
    table = table.run { copy(turn = turn.copy(owedTo = monsters.map { it.number }.toSet())) }
}

/** Has a player have more or less for the next attack roll of this turn. */
fun Doing.nextAttackRoll(more: Int) = lasts(Lasting(cause, whoeverTurnItIs.target, Stat.ATTACK_ROLL, more, isOnce = true))

fun Doing.skipNextTurn() {
    table = table.with(me) { copy(skips = skips + 1) }
}

fun Doing.extraTurn() {
    table = table.with(me) { copy(extraTurns = extraTurns + 1) }
}

// What they do among players

fun Doing.everyone(does: (Seat) -> Unit) = table.around(me).forEach(does)

/** One that whoever has it picks, if they have any. */
suspend fun Doing.isGivenLootBy(who: Seat): Copy? = choose(hand(who), by = who, says = "Give ${me.named} which card?")?.also { giveLoot(it, from = who, to = me) }

/** What they were given, for all to see, is played at once if it can be. */
suspend fun Doing.mustPlay(card: Copy) {
    look(listOf(card), "${me.named} was given ${card.card.name}", isShownToAll = true)
    if (table.canPlay(me, card.card)) plays(card, must = true)
}
