package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Seat

/** A realm where it is the first of so many players' turn, with [hand], and the others hold [others]. The last of a deck is on top. */
internal fun realm(hand: List<Card>, deck: List<Card> = emptyList(), discard: List<Card> = emptyList(), others: List<Player> = listOf(Player())): Realm {
    val players = listOf(Player(hand, deck, discard)) + others

    return Realm(Card.entries.associateWith { it.copies(players.size) }, players, Turn(ME), seed = 1)
}

internal val ME = Seat(0)
internal val YOU = Seat(1)

/** As the first of that card in hand is played. */
internal fun Realm.plays(card: Card): Realm = does(Deed.PlaysAction(current.hand.indexOf(card))).seen()

/** Goes past all that is only there to be seen. */
internal fun Realm.seen(): Realm = generateSequence(this) { if (it.asked?.question?.asks?.isEmpty() == true) it.after(null) else null }.last()

private fun Realm.asks(seat: Seat): Ask = checkNotNull(askOf(seat)) { "$seat is asked nothing" }

internal fun Realm.picks(vararg cards: Card, by: Seat = ME): Realm {
    val option = asks(by).options.filterIsInstance<Option.FromHand>().single()
    val hand = this[by].hand
    val at = cards.fold(emptyList<Int>()) { taken, card -> taken + option.at.first { it !in taken && hand[it] == card } }
    check(at.size <= option.most) { "$by may pick only ${option.most}" }

    return after(Answer(by, option, at)).seen()
}

internal fun Realm.gains(card: Card): Realm = after(Answer(ME, asks(ME).options.first { it is Option.Gain && it.card == card })).seen()
internal fun Realm.says(word: String, by: Seat = ME): Realm = after(Answer(by, asks(by).options.first { it is Option.Word && it.says == word })).seen()
internal fun Realm.lays(card: Card, says: String, by: Seat = ME): Realm = asks(by).run { after(Answer(by, options.first { it is Option.Laid && laid[it.at] == card && it.says == says })).seen() }

/** What there is to gain. */
internal val Realm.gainable: Set<Card> get() = asks(ME).options.filterIsInstance<Option.Gain>().map { it.card }.toSet()
