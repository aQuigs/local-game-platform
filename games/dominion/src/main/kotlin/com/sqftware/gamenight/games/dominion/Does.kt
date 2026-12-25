package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Seat

/** What an Action does as it is played, from the first line on it to the last, as much of it as can be done. */
suspend fun Doing.does(card: Card) {
    // Those it is for may show a Moat before any of it happens
    val hit = if (card.isAttack) attacked() else emptyList()

    when (card) {
        Card.CELLAR -> {
            gives(actions = 1)
            val thrown = picks("Discard any number of cards", "Discard", Goes.DISCARD, most = Int.MAX_VALUE, not = "Discard none")
            if (thrown.isNotEmpty()) beat()
            draw(thrown.size)
        }

        Card.CHAPEL -> picks("Trash up to 4 cards", "Trash", Goes.TRASH, most = 4, not = "Trash none")
        Card.MOAT -> gives(cards = 2)
        Card.HARBINGER -> {
            gives(cards = 1, actions = 1)
            restores()
        }

        Card.MERCHANT -> {
            gives(cards = 1, actions = 1)
            changeTurn { copy(merchants = merchants + 1) }
        }

        Card.VASSAL -> {
            gives(coins = 2)
            vouches()
        }

        Card.VILLAGE -> gives(cards = 1, actions = 2)
        Card.WORKSHOP -> gains(4)
        Card.BUREAUCRAT -> {
            gain(Card.SILVER, to = Goes.DECK)
            returnsVictories(hit)
        }

        Card.MILITIA -> {
            gives(coins = 2)
            discardDownTo(3, hit)
        }

        Card.MONEYLENDER -> if (Card.COPPER in realm.current.hand && wants(me, "Trash a Copper for 3¢?", yes = "Trash a Copper", no = "Don't")) {
            move(me, listOf(realm.current.hand.indexOf(Card.COPPER)), Goes.TRASH)
            gives(coins = 3)
        }

        Card.POACHER -> {
            gives(cards = 1, actions = 1, coins = 1)
            discardDownTo((realm.current.hand.size - realm.empties).coerceAtLeast(0), listOf(me))
        }

        Card.REMODEL -> picks("Trash a card, to gain one costing up to 2 more", "Trash", Goes.TRASH).singleOrNull()?.let { gains(it.cost + 2) }
        Card.SMITHY -> gives(cards = 3)
        Card.THRONE_ROOM -> picks("Play an Action twice", "Play twice", Goes.PLAY, not = "Don't") { it.isAction }.singleOrNull()?.let { play(it, times = 2) }
        Card.BANDIT -> {
            gain(Card.GOLD)
            robs(hit)
        }

        Card.COUNCIL_ROOM -> {
            gives(cards = 4, buys = 1)
            realm.others.forEach { draw(1, it) }
        }

        Card.FESTIVAL -> gives(actions = 2, buys = 1, coins = 2)
        Card.LABORATORY -> gives(cards = 2, actions = 1)
        Card.LIBRARY -> reads()
        Card.MARKET -> gives(cards = 1, actions = 1, buys = 1, coins = 1)
        Card.MINE -> picks("Trash a Treasure, to gain one costing up to 3 more", "Trash", Goes.TRASH, not = "Don't") { it.isTreasure }.singleOrNull()?.let { old ->
            gains(old.cost + 3, Goes.HAND) { it.isTreasure }
        }

        Card.SENTRY -> {
            gives(cards = 1, actions = 1)
            guards()
        }

        Card.WITCH -> {
            gives(cards = 2)
            val cursed = hit.filter { gain(Card.CURSE, it) }
            if (cursed.isNotEmpty()) tell("hands out ${Count(cursed.size, "Curse", "Curses")}")
        }

        Card.ARTISAN -> {
            gains(5, Goes.HAND)
            picks("Put a card onto your deck", "Put on deck", Goes.DECK)
        }

        else -> error("$card is no Action")
    }
}

/** Harbinger: a card from the discard pile onto the deck. */
private suspend fun Doing.restores() {
    val cards = realm.current.discard.distinct().sortedByDescending { it.cost }.ifEmpty { return }
    val pick = ask(me, "Put a card onto your deck", listOf(Option.Word("Leave them")) + cards.indices.map { Option.Laid(it, "Put on deck") }, cards).option as? Option.Laid ?: return
    val card = cards[pick.at]

    change(me) { copy(discard = discard - card, deck = deck + card) }
}

/** Vassal: the top card of the deck is discarded, and may be played if it is an Action. */
private suspend fun Doing.vouches() {
    val card = take(me, 1).singleOrNull() ?: return
    put(me, listOf(card), Goes.DISCARD)
    tell("discards ${card.title}")
    if (!card.isAction) return
    if (!wants(me, "Play ${card.title}?", yes = "Play ${card.title}", no = "Don't")) return

    change(me) { copy(discard = discard.dropLast(1)) }
    put(me, listOf(card), Goes.PLAY)
    play(card)
}

/** Bureaucrat: each of them shows a Victory card and puts it onto their deck, or shows a hand without any. */
private suspend fun Doing.returnsVictories(hit: List<Seat>) {
    val shown = mutableMapOf<Seat, Card>()
    fun victories(seat: Seat) = realm[seat].hand.filter { it.isVictory }.distinct()

    hit.forEach { seat -> victories(seat).singleOrNull()?.let { shown[seat] = it } }
    askEach(
        hit,
        ask = { seat -> if (seat in shown || victories(seat).isEmpty()) null else Ask("Put a Victory card onto your deck", listOf(Option.FromHand(realm.inHand(seat) { it.isVictory }, Goes.DECK, "Put on deck"))) },
        does = { shown[it.by] = realm[it.by].hand[it.at.single()] },
    )
    if (hit.isEmpty()) return

    for (seat in hit) {
        val card = shown[seat]
        change(seat) { if (card == null) copy(shown = hand, hand = emptyList()) else copy(shown = listOf(card), hand = hand - card) }
    }
    beat(isRead = true)
    for (seat in hit) change(seat) { copy(shown = emptyList(), hand = if (seat in shown) hand else this.shown, deck = if (seat in shown) deck + this.shown else deck) }
}

/** Bandit: each of them turns up two cards, of which a Treasure other than Copper is trashed and the rest is discarded. */
private suspend fun Doing.robs(hit: List<Seat>) {
    val seen = hit.filter { seat -> take(seat, 2).also { change(seat) { copy(shown = it) } }.isNotEmpty() }.ifEmpty { return }
    beat(isRead = true)

    fun lose(seat: Seat, card: Card?) {
        put(seat, realm[seat].shown.let { if (card == null) it else it - card }, Goes.DISCARD)
        put(seat, listOfNotNull(card), Goes.TRASH)
        change(seat) { copy(shown = emptyList()) }
    }
    fun worthTaking(seat: Seat) = realm[seat].shown.filter { it.isTreasure && it != Card.COPPER }.distinct()

    seen.filter { worthTaking(it).size < 2 }.forEach { lose(it, worthTaking(it).singleOrNull()) }
    askEach(
        seen,
        ask = { seat -> worthTaking(seat).takeIf { it.size > 1 }?.let { cards -> Ask("Trash one of them", cards.map { Option.Word("Trash ${it.title}") }) } },
        does = { answer -> lose(answer.by, worthTaking(answer.by).first { Option.Word("Trash ${it.title}") == answer.option }) },
    )
}

/** Library: up to seven cards in hand, past any Actions set aside. */
private suspend fun Doing.reads() {
    while (realm.current.hand.size < 7) {
        val card = take(me, 1).singleOrNull() ?: break
        val isKept = !card.isAction || ask(me, "Keep ${card.title}?", listOf(Option.Word("Set aside"), KEEP), listOf(card)).option == KEEP
        if (isKept) put(me, listOf(card), Goes.HAND) else change(me) { copy(shown = shown + card) }
    }

    val aside = realm.current.shown.ifEmpty { return }
    beat()
    put(me, aside, Goes.DISCARD)
    change(me) { copy(shown = emptyList()) }
}

private val KEEP = Option.Word("Keep")

/** Sentry: the top two cards, each of which is trashed, discarded or put back. */
private suspend fun Doing.guards() {
    var cards = take(me, 2)
    while (cards.isNotEmpty()) {
        val says = if (cards.size > 1) "What you put back last is on top" else "Trash it, discard it or put it back?"
        val pick = ask(me, says, cards.indices.flatMap { at -> GUARDED.keys.map { Option.Laid(at, it) } }, cards).option as Option.Laid

        put(me, listOf(cards[pick.at]), GUARDED.getValue(pick.says))
        cards = cards.filterIndexed { at, _ -> at != pick.at }
    }
}

private val GUARDED = mapOf("Trash" to Goes.TRASH, "Discard" to Goes.DISCARD, "Put back" to Goes.DECK)
