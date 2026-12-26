package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** A way to end a game before it is over: how a seat asks for that, and the two answers. */
enum class EarlyEnd(val ask: Move.Say, val no: Move.Say, val yes: Move.Say) {
    /** For the other of two seats to answer. */
    DRAW(Move.Say("Offer draw"), Move.Say("Decline"), Move.Say("Accept draw")),

    /** For the seat itself to answer, since a tap may be a slip. */
    RESIGNING(Move.Say("Resign"), Move.Say("Keep playing"), Move.Say("Yes, resign")),
}

/** What two seats have said in this turn of ending the game in a draw: whether one [isOffered], and whether one has been [declined]. */
@Serializable
data class Talk(val isOffered: Boolean = false, val declined: Boolean = false) {
    /**
     * What [seat] may say in the turn of [turn], which comes to what it has then [said], as everyone hears, or to a draw that is [agreed].
     * While one is offered, there is nothing else to do.
     */
    fun <S> choices(seat: Seat, turn: Seat, said: (Talk, Notice) -> S, agreed: () -> S): List<Choice<S>> = when {
        isOffered -> if (seat == turn) emptyList() else listOf(EarlyEnd.DRAW.yes.then { agreed() }, EarlyEnd.DRAW.no.then { said(Talk(declined = true), Notice("wants to play on", seat)) })
        seat != turn || declined -> emptyList()
        else -> listOf(EarlyEnd.DRAW.ask.then { said(Talk(isOffered = true), Notice("offers a draw", seat)) })
    }
}
