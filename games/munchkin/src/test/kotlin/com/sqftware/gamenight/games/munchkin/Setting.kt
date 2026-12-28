package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

internal val ANN = Seat(0)
internal val BEN = Seat(1)
internal val CAT = Seat(2)

/** One of the copies of a card, by the number of it. */
internal operator fun Card.get(number: Int) = Copy(this, number)
internal val Card.one get() = Copy(this)

internal fun player(level: Int = 1, vararg laid: Card, hand: List<Card> = emptyList(), sex: Trait = Trait.MALE) = Player(level, sex, hand.map { it.one }, laid.map { Laid(it.one) })

/** Ann's turn, before she has opened the door. The last of a deck is on top, and there are enough more under those named. */
internal fun table(vararg players: Player, doors: List<Card> = emptyList(), treasures: List<Card> = emptyList(), sharesWins: Boolean = false): Table {
    val used = (players.flatMap { it.cards } + (doors + treasures).map { it.one }).toSet()
    fun stock(areDoors: Boolean, top: List<Card>) = Stock(Card.deck(areDoors).filter { it !in used && it.card != Card.HOARD && it.card != Card.DIVINE_INTERVENTION } + top.map { it.one })

    return Table(players.toList(), stock(areDoors = true, doors), stock(areDoors = false, treasures), Turn(ANN), seed = 1, sharesWins = sharesWins)
}

/** Goes past all that is only there to be seen. */
internal fun Table.seen(): Table = generateSequence(this) { if (it.asked?.question?.waitsFor?.isEmpty() == true) it.after(null) else null }.last()

/** As [deed] is done, which has to be one that its player may do. */
internal fun Table.after(deed: Deed): Table {
    check(deed in deeds(deed.by)) { "$deed is none of ${deeds(deed.by)}" }

    return does(deed).seen()
}

private fun Table.answers(by: Seat, isIt: (Option) -> Boolean): Table = after(Answer(by, checkNotNull(asked?.question?.asks?.get(by)) { "$by is asked nothing, but ${asked?.question}" }.options.first(isIt))).seen()

internal fun Table.says(by: Seat, word: String): Table = answers(by) { it is Option.Word && it.says == word }
internal fun Table.picks(by: Seat, card: Card): Table = answers(by) { it is Option.OfCard && it.copy.card == card }
internal fun Table.points(by: Seat, at: Seat): Table = answers(by) { it == Option.OfPlayer(at) }

/** Kicks open the door on whatever is on top. */
internal fun Table.kicks(): Table = after(Deed.KicksDoor(active))

/** The fighter wins, with everyone else saying OK. */
internal fun Table.wins(): Table = generateSequence(after(Deed.Claims(checkNotNull(fight).fighter))) { table -> table.fight?.claim?.let { table.after(Deed.SaysOkay(table.waitsFor.first())) } }.last()

internal val Player.lies: List<Card> get() = laid.map { it.card }
internal val Player.holds: List<Card> get() = hand.map { it.card }

/** A seed of which the first roll is [face]. */
internal fun rolling(face: Int): Long = (1L..1000L).first { Die.faces.random(Random(it)) == face }
