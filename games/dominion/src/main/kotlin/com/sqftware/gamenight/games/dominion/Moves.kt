package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then

/** Where a card of [seat] goes to at the table. */
private fun Goes.pile(seat: Seat): PileId = when (this) {
    Goes.DISCARD -> discardPile(seat)
    Goes.DECK -> deckPile(seat)
    Goes.HAND -> handPile(seat)
    Goes.TRASH -> trashPile
    Goes.PLAY -> playedPile
}

internal fun Realm.choices(seat: Seat): List<Choice<Realm>> {
    val asked = asked

    return when {
        asked != null -> asked.question.asks[seat]?.run { options.map { answering(seat, it, isAlone = laid.size == 1) } }.orEmpty()
        seat == turn.seat && !isTurnDone -> deeds().sortedByDescending { it.goesOn }.map(::doing)
        else -> emptyList()
    }
}

/** Whether it leaves behind what could still be done, which a slip would cost, so that its button comes first. */
private val Deed.goesOn: Boolean get() = this == Deed.GoesToBuy || this == Deed.CleansUp

private fun Realm.doing(deed: Deed): Choice<Realm> = when (deed) {
    is Deed.PlaysAction -> Move.Play(handPile(turn.seat), listOf(deed.at), playedPile, word = "Play ${current.hand[deed.at].title}").then { does(deed) }
    is Deed.PlaysTreasures -> Move.Play(handPile(turn.seat), deed.at, playedPile, most = deed.at.size, word = "Play Treasures").then { does(Deed.PlaysTreasures(it.positions)) }
    is Deed.Buys -> taking(deed.card, Goes.DISCARD, "Buy").then { does(deed) }
    Deed.GoesToBuy -> Move.Say("Go to buying").then { does(deed) }
    Deed.CleansUp -> Move.Say("End turn").then { does(deed) }
}

/** What [seat] does to answer so. It need not touch a card that is laid out [alone][isAlone]. */
private fun Realm.answering(seat: Seat, option: Option, isAlone: Boolean): Choice<Realm> = when (option) {
    is Option.FromHand -> Move.Play(handPile(seat), option.at, option.to.pile(seat), most = option.most, word = option.says).then { after(Answer(seat, option, it.positions)) }
    is Option.Gain -> taking(option.card, option.to, "Gain").then { after(Answer(seat, option)) }
    is Option.Laid -> if (isAlone) Move.Say(option.says).then { after(Answer(seat, option)) } else Move.PointAt(laidPile(option.at), 0, option.says).then { after(Answer(seat, option)) }
    is Option.Word -> Move.Say(option.says).then(isPassing = option.isPassing) { after(Answer(seat, option)) }
}

private fun Realm.taking(card: Card, to: Goes, word: String) = Move.Play(supplyPile(card), listOf(0), to.pile(turn.seat), word = "$word ${card.title}")
