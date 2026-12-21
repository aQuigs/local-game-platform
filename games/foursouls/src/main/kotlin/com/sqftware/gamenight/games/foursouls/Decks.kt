package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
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

/** The top cards of [stock], of which the only one may go to the bottom. */
suspend fun Doing.lookAtTop(stock: Stock, many: Int = 1, mayGoUnder: Boolean = false) {
    val cards = top(stock, many)
    if (cards.isEmpty()) return
    if (!mayGoUnder) return look(cards, "The top of the ${stock.word} deck")

    if (choose(listOf("Keep it on top", UNDER), says = "The top of the ${stock.word} deck", cards = cards) == UNDER) {
        takesAway(stock, cards)
        putUnder(stock, cards)
    }
}

private const val UNDER = "Put it on the bottom"

/** Turns up the top of [stock] for all to see, or them alone, to stay or to go to the discard. */
suspend fun Doing.reveal(stock: Stock, isShownToAll: Boolean = true) {
    val cards = top(stock)

    if (cards.isNotEmpty() && ask(Question(me, "The top of the ${stock.word} deck", listOf(PUT_BACK, DISCARD), silence = PUT_BACK, cards = cards, isShownToAll = isShownToAll)) == DISCARD) mill(stock)
}

private val PUT_BACK = Target.OfWord("Put it back on top")
private val DISCARD = Target.OfWord("Discard it")

/** Puts the top of [stock] in its discard. */
fun Doing.mill(stock: Stock) {
    val (cards, left) = table.drawn(stock, 1)
    table = left.with(stock) { copy(discard = discard + cards) }
}

/** Puts [card], out of its discard, on top of its deck. */
fun Doing.fromDiscardToTop(card: Copy) {
    takesOutOfDiscard(card)
    putOnTop(checkNotNull(card.card.stock), listOf(card))
}

/** Puts [card], out of the loot discard, in the hand of [who]. */
fun Doing.fromDiscardToHand(card: Copy, who: Seat = me) {
    takesOutOfDiscard(card)
    table = table.with(who) { copy(hand = hand + card) }
}

/** So [many] cards of their hand on top of the loot, the last to be picked on top of the others. */
suspend fun Doing.putBack(many: Int = 1) {
    repeat(many) {
        val card = choose(hand(me), says = "Put which card on the loot deck?") ?: return
        table = table.with(me) { copy(hand = hand - card) }
        putOnTop(Stock.LOOT, listOf(card))
    }
}

/** Has them take whatever [isWanted] among the top [many] cards of the loot, for all to see, and puts the rest under it. */
suspend fun Doing.takesFromLoot(many: Int, isWanted: (Card) -> Boolean) {
    val cards = top(Stock.LOOT, many)
    look(cards, "The top of the loot deck", isShownToAll = true)
    val (wanted, others) = cards.partition { isWanted(it.card) }

    takesAway(Stock.LOOT, cards)
    putUnder(Stock.LOOT, others)
    table = table.with(me) { copy(hand = hand + wanted) }
}

/** As that, one of the discard. */
suspend fun Doing.takesFromDiscard(isWanted: (Card) -> Boolean) {
    choose(discard(Stock.LOOT).filter { isWanted(it.card) }.asReversed(), says = "Take which card?")?.let { fromDiscardToHand(it) }
}

private fun Doing.takesOutOfDiscard(card: Copy) {
    table = table.with(checkNotNull(card.card.stock)) { copy(discard = discard - card) }
}

/** The loot card that this was, from the discard to the hand of [who]. */
fun Doing.goesToHandOf(who: Seat) {
    cause.copy?.takeIf { it in discard(Stock.LOOT) }?.let { fromDiscardToHand(it, who) }
}

/** One of the top [many] loot cards for them, the rest [with] someone else. */
suspend fun Doing.sharesLoot(many: Int, with: Seat) {
    val cards = top(Stock.LOOT, many)
    val mine = choose(cards, says = "Keep which card?", cards = cards) ?: return

    takesAway(Stock.LOOT, cards)
    table = table.with(me) { copy(hand = hand + mine) }.with(with) { copy(hand = hand + (cards - mine)) }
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
    val slot = if (found == null) null else choose<Any>(listOf(EMPTY) + every(aFreeSlot), says = "Put ${found.card.name} where?", about = found)

    if (found != null) {
        takesAway(Stock.MONSTERS, listOf(found))
        val spot = if (slot is Thing) slot.at else checkNotNull(table.stack.firstNotNullOf { (it as? Waiting.Step)?.takeIf { step -> step.who.isSelf() } }.slot)
        table = table.placed(found, spot).second
    }
    shuffle(Stock.MONSTERS)
}

private const val EMPTY = "The empty slot"

/** Puts [card], from the discard if it is there, in [over]'s slot, or in one they pick where nobody attacks. */
suspend fun Doing.putInASlot(card: Copy, over: Thing? = null): Thing? {
    val stock = checkNotNull(card.card.stock)
    val slot = (over ?: choose(aFreeSlotOf(stock)))?.at as? Spot.Slot ?: return null
    if (card in discard(stock)) takesOutOfDiscard(card)

    return table.laid(card, slot).taken()
}

/** Has this keep [monster] under it, if it is still there and keeps none yet. */
fun Doing.keepsUnder(monster: Thing) {
    val on = self?.takeIf { kept == null } ?: return
    table = table.without(monster.number).placed(monster.copy, Spot.Under(on.number)).second
}

/** Puts what this keeps under it in [slot]. */
suspend fun Doing.letsOut(slot: Thing): Thing? = kept?.let { monster ->
    table = table.without(monster.number)
    putInASlot(monster.copy, slot)
}

/** Puts one of the top [many] cards of [stock] in a slot, if they like. */
suspend fun Doing.putsOutOneOf(stock: Stock, many: Int) {
    val cards = top(stock, many)
    val card = mayChoose(cards, "Put which one out?", cards = cards) ?: return
    if (card.card.isEvent) return takesAway(stock, listOf(card)).also { table = table.wentOff(card).second }

    val slot = choose(aFreeSlotOf(stock)) ?: return
    takesAway(stock, listOf(card))
    putInASlot(card, slot)
}

/** Brings in the card named [id] that is in no deck, unless it is there already. */
suspend fun Doing.bringsIn(id: String) {
    val isIn = (table.things.map { it.copy } + table.piles.values.flatMap { it.deck }).any { it.card.front.id == id }
    if (!isIn) putInASlot(Copy(card(id)))
}

/** The first curse of the monster deck goes off, and that deck is shuffled. */
fun Doing.findCurse() {
    val curse = table.piles.getValue(Stock.MONSTERS).deck.lastOrNull { it.card.isCurse }
    if (curse != null) {
        takesAway(Stock.MONSTERS, listOf(curse))
        table = table.wentOff(curse).second
    }
    shuffle(Stock.MONSTERS)
}

/** Turns up the top [many] monsters for all to see, one of which goes off if it is an event and they want it to, and puts the rest under the deck. */
suspend fun Doing.findEvent(many: Int) {
    val cards = top(Stock.MONSTERS, many)
    val events = cards.filter { it.card.isEvent }
    val event = mayChoose(events, if (events.isEmpty()) "No event" else "Which event happens?", cards = cards, isShownToAll = true)

    takesAway(Stock.MONSTERS, cards)
    putUnder(Stock.MONSTERS, cards - setOfNotNull(event))
    if (event != null) table = table.wentOff(event).second
}

/** Turns up the top [many] monsters for all to see, gives each curse among them to whom they like, and puts the rest under the deck. */
suspend fun Doing.givesCurses(many: Int) {
    val cards = top(Stock.MONSTERS, many)
    look(cards, "The top of the monster deck", isShownToAll = true)
    val given = cards.filter { it.card.isCurse }.map { it to checkNotNull(choose(players, says = "Give ${it.card.name} to whom?", about = it)) }

    takesAway(Stock.MONSTERS, cards)
    given.forEach { (curse, to) -> gains(curse, to) }
    putUnder(Stock.MONSTERS, cards - given.map { it.first }.toSet())
}

/** Turns up the monster deck as far as so [many] bosses, which they put over monsters that nobody attacks. The rest go to the discard. */
suspend fun Doing.findBosses(many: Int): List<Thing> {
    val seen = mutableListOf<Copy>()
    while (seen.count { it.card.isBoss } < many) seen += table.drawn(Stock.MONSTERS, 1).taken().singleOrNull() ?: break
    table = table.with(Stock.MONSTERS) { copy(discard = discard + seen) }
    look(seen, "The bosses, and what lay over them", isShownToAll = true)

    val open = every(aFreeSlot).ifEmpty { return emptyList() }
    val slots = seen.filter { it.card.isBoss }.associateWith { boss -> checkNotNull(choose(open, says = "Put ${boss.card.name} on which?", about = boss)) }
    val top = if (slots.values.distinct().size == 1) choose(slots.keys.toList(), says = "Which one lies on top?") else null

    return slots.entries.sortedBy { it.key == top }.mapNotNull { (boss, slot) -> putInASlot(boss, over = slot) }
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

/** Puts this back in its deck under so many others, so that it is nobody's soul and in no discard, as an event is already. Whether it was still there to be put. */
fun Doing.putSelfInDeck(stock: Stock, under: Int): Boolean {
    val card = self?.copy ?: cause.copy?.takeIf { it in discard(stock) } ?: return false
    self?.let { table = table.without(it.number) }
    table = table.with(stock) { copy(deck = (deck.size - under).coerceAtLeast(0).let { deck.take(it) + card + deck.drop(it) }, discard = discard - card) }

    return true
}

fun Doing.moreSlots(stock: Stock, more: Int) {
    table = table.copy(slots = table.slots + (stock to table.slots.getValue(stock) + more))
}

/** Puts all of [things], which lie in slots, under their deck. */
fun Doing.sweepUnder(stock: Stock, things: List<Thing>) {
    table = things.fold(table) { table, thing -> table.without(thing.number) }
    putUnder(stock, things.map { it.copy.copy(card = it.copy.card.front) })
}

// What they do with the turn

fun Doing.addLootPlays(more: Int) = lasts(Lasting(cause, me.target, Stat.LOOT_PLAYS, more))

/** For whoever's turn it is, who [must] make them, besides one that is said and yet to begin. */
fun Doing.addAttacks(more: Int, must: Boolean = false) {
    val said = if (saidAttack == null) 0 else 1
    lasts(Lasting(cause, whoeverTurnItIs.target, Stat.ATTACKS, more))
    if (must) table = table.run { copy(turn = turn.copy(owed = maxOf(turn.owed, said) + more)) }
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

/** One of [monsters], besides whatever else they must. */
fun Doing.mustAttack(monsters: List<Thing>) {
    table = table.run { copy(turn = turn.copy(owedTo = turn.owedTo.plusElement(monsters.map { it.number }.toSet()))) }
}

/** Has a player have more or less for the next attack roll of this turn. */
fun Doing.nextAttackRoll(more: Int) = lasts(Lasting(cause, whoeverTurnItIs.target, Stat.ATTACK_ROLL, more, isOnce = true))

fun Doing.skipNextTurn(who: Seat = me) {
    table = table.with(who) { copy(skips = skips + 1) }
}

fun Doing.extraTurn() {
    table = table.with(me) { copy(extraTurns = extraTurns + 1) }
}

// What they do among players

inline fun Doing.everyone(does: (Seat) -> Unit) = table.around(me).forEach(does)

/** One that [who] picks. */
suspend fun Doing.losesSoul(who: Seat) = destroy(choose(souls(who).nonEternal, by = who, says = "Destroy which soul?"))

/** One that whoever has it picks, if they have any. */
suspend fun Doing.isGivenLootBy(who: Seat): Copy? = choose(hand(who), by = who, says = "Give ${me.named} which card?")?.also { giveLoot(it, from = who, to = me) }

/** Destroys [item], for whoever had it to have one of the shop instead, which they may leave there unless they [must steal][mustSteal]. */
suspend fun Doing.tradesForShop(item: Thing, mustSteal: Boolean = true) {
    val who = item.at.seat
    if (!destroy(item) || who == null) return

    pass(if (mustSteal) choose(table.shop, by = who, says = "Steal which item?") else mayChoose(table.shop, "Steal which item?", by = who), to = who)
}

/** 3 new cards for all they had in hand. */
fun Doing.drawsAnew(who: Seat = me) {
    discardHand(who)
    loot(3, who)
}

/** Sells [item] to whoever of the others bids the most ¢, each in turn topping the last or out of it. What is bid is out of its player's hands, for them not to give it away. */
suspend fun Doing.auctions(item: Thing) {
    val bidding = ArrayDeque(everyoneElse)
    var high = 0
    var bidder: Seat? = null
    fun returnsBid() = bidder?.let { table = table.with(it) { copy(cents = cents + high) } }

    while (bidding.isNotEmpty() && bidding.first() != bidder) {
        val next = bidding.removeFirst()
        val bids = (listOf(1, 2, 5, 10).map { high + it } + cents(next)).filter { it in high + 1..cents(next) }.distinct().sorted()
        val says = "Bid for ${item.card.name}? ${if (bidder == null) "No bids yet" else "${bidder.named} bids $high¢"}"
        val bid = mayChoose(bids.map { "$it¢" }, says, by = next, not = PASS) ?: continue

        returnsBid()
        high = bid.dropLast(1).toInt()
        bidder = next
        table = table.with(next) { copy(cents = cents - high) }
        bidding.addLast(next)
    }

    if (bidder == null) return
    returnsBid()
    table = table.given(high, from = bidder, to = me)
    pass(item, to = bidder)
}

private val PASS = Target.OfWord("Pass")

/** Puts a counter on [thing] or takes one off, of [any kind][isAnyKind] that it already has or a plain one. */
suspend fun Doing.changesCounters(thing: Thing, isAnyKind: Boolean = true) {
    val ways = buildMap<String, Doing.() -> Unit> {
        if (thing.counters > 0 || !isAnyKind) put("Add a counter") { addCounters(thing, 1) }
        if (thing.counters > 0) put("Remove a counter") { addCounters(thing, -1) }
        if (thing.gold > 0 && isAnyKind) put("Add a gold counter") { gild(thing) }
        if (thing.gold > 0) put("Remove a gold counter") { table = table.with(thing.number) { copy(gold = gold - 1) } }
        if (thing.levels > 0 && isAnyKind) {
            put("Level it up") { levelUp(thing = thing) }
            put("Level it down") { levelUp(-1, thing) }
        }
    }

    choose(ways.keys.toList(), says = thing.card.name)?.let { ways.getValue(it)(this) }
}

/** Has one number that a card in play or being played says be 1 more or less till the end of the turn. */
suspend fun Doing.changesANumber() {
    fun Thing.numbers() = Marked.entries.flatMap { what -> what.numbersIn(card.text).filter { it in Die.faces }.map { what to it } }
    val cards = (table.inPlay + table.stack.mapNotNull { (it as? Waiting.Loot)?.cause?.source?.let(table::thing) }).filter { it.number != source && it.numbers().isNotEmpty() }

    val card = choose(cards, says = "Change a number of which card?") ?: return
    val numbers = card.numbers().associateBy { (what, number) -> what.word(number) }
    val (what, number) = numbers.getValue(checkNotNull(choose(numbers.keys.toList(), says = "${card.card.name}: change which number?")))
    val now = checkNotNull(choose(listOf(number - 1, number + 1).filter { it in Die.faces }, says = "Make it what?"))

    lasts(Lasting(cause.copy(fixed = listOf(what.ordinal, number)), card.target, Stat.MARKED, now - number))
}

/** What they were given, for all to see, is played at once if it can be. */
suspend fun Doing.mustPlay(card: Copy) {
    look(listOf(card), "${me.named} was given ${card.card.name}", isShownToAll = true)
    if (table.canPlay(me, card.card)) plays(card, must = true)
}
