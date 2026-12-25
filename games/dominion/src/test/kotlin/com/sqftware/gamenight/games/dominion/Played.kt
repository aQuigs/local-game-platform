package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** Every answer to what is asked, or one of many where any cards of a hand may be picked. */
internal fun Realm.answers(random: Random): List<Answer?> = checkNotNull(asked).question.asks.flatMap { (seat, ask) ->
    ask.options.map { option -> Answer(seat, option, if (option is Option.FromHand) option.at.shuffled(random).take(random.nextInt(option.most) + 1) else emptyList()) }
}.ifEmpty { listOf(null) }

/** Each realm of a game played at random until it is over, but that whoever can buy something dear mostly does. */
internal fun played(players: Int, kingdom: List<Card>, seed: Long, most: Int = 20_000): Sequence<Realm> {
    val random = Random(seed)

    return generateSequence(Realm.dealt(players, kingdom, seed)) { realm ->
        when {
            realm.isOver -> null
            realm.asked != null -> realm.after(realm.answers(random).random(random))
            realm.isTurnDone -> realm.does(Deed.CleansUp)
            else -> realm.does(realm.likes(random))
        }
    }.take(most)
}

private fun Realm.likes(random: Random): Deed {
    val deeds = deeds()
    deeds.firstOrNull { it is Deed.PlaysTreasures }?.let { return it }
    val dearest = deeds.filterIsInstance<Deed.Buys>().filter { it.card.cost > 0 }.groupBy { it.card.cost }.maxByOrNull { it.key }?.value

    return if (dearest != null && random.nextInt(4) > 0) dearest.random(random) else (deeds.filter { it != Deed.GoesToBuy || deeds.size == 1 || random.nextInt(8) == 0 }.ifEmpty { deeds }).random(random)
}

/** A realm where it is the first of so many players' turn, with [hand], and the others hold [others]. The last of a deck is on top. */
internal fun realm(hand: List<Card>, deck: List<Card> = emptyList(), discard: List<Card> = emptyList(), others: List<Player> = listOf(Player()), actions: Int = 1, kingdom: List<Card> = Card.entries.filter { !it.isBasic }): Realm {
    val players = listOf(Player(hand, deck, discard)) + others
    val supply = (Card.entries.filter { it.isBasic } + kingdom).associateWith { it.copies(players.size) }

    return Realm(supply, players, Turn(ME, actions = actions), seed = 1).settled()
}

internal val ME = Seat(0)
internal val YOU = Seat(1)

/** As the first of that card in hand is played. */
internal fun Realm.plays(card: Card): Realm = does(Deed.PlaysAction(current.hand.indexOf(card))).seen()

/** Goes past all that is only there to be seen. */
internal fun Realm.seen(): Realm = generateSequence(this) { if (it.asked?.question?.asks?.isEmpty() == true) it.after(null) else null }.last()

private fun Realm.asks(seat: Seat): Ask = checkNotNull(asked?.question?.asks?.get(seat)) { "$seat is asked nothing" }

internal fun Realm.picks(vararg cards: Card, by: Seat = ME): Realm {
    val option = asks(by).options.filterIsInstance<Option.FromHand>().single()
    val hand = this[by].hand
    val at = cards.fold(emptyList<Int>()) { taken, card -> taken + option.at.first { it !in taken && hand[it] == card } }
    check(at.size <= option.most) { "$by may pick only ${option.most}" }

    return after(Answer(by, option, at)).seen()
}

internal fun Realm.gains(card: Card): Realm = after(Answer(ME, asks(ME).options.first { it is Option.Gain && it.card == card })).seen()
internal fun Realm.says(word: String, by: Seat = ME): Realm = after(Answer(by, asks(by).options.first { it is Option.Word && it.says == word })).seen()
internal fun Realm.lays(card: Card, says: String): Realm = asks(ME).run { after(Answer(ME, options.first { it is Option.Laid && laid[it.at] == card && it.says == says })).seen() }

/** What there is to gain. */
internal val Realm.gainable: Set<Card> get() = asks(ME).options.filterIsInstance<Option.Gain>().map { it.card }.toSet()
