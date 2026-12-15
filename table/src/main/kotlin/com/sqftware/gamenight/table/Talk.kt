package com.sqftware.gamenight.table

/** A way for one of two seats to end a game before it is over: how it asks for that, and the two answers. */
enum class EarlyEnd(val ask: Move.Say, val no: Move.Say, val yes: Move.Say) {
    /** For the other seat to answer. */
    DRAW(Move.Say("Offer draw"), Move.Say("Decline"), Move.Say("Accept draw")),

    /** For the seat itself to answer, since a tap may be a slip. */
    RESIGNING(Move.Say("Resign"), Move.Say("Keep playing"), Move.Say("Yes, resign")),
}

/** What two seats have said in this turn of ending the game: what is [asked], if anything is, and whether a draw has been [declined]. */
data class Talk(val asked: EarlyEnd? = null, val declined: Boolean = false) {
    /**
     * What [seat] may say in the turn of [turn], of the [ends] a game has, which comes to what it has then [said], or to the game having [ended] with these winners, and why.
     * While anything is asked, there is nothing else to do.
     */
    fun <S> choices(seat: Seat, turn: Seat, said: (Talk) -> S, ended: (Set<Seat>, Notice) -> S, ends: List<EarlyEnd> = EarlyEnd.entries): List<Choice<S>> = when {
        asked != null -> if (seat != asked.answeredIn(turn)) emptyList() else listOf(asked.yes.then { asked.end(turn, ended) }, asked.no.then { said(Talk(declined = declined || asked == EarlyEnd.DRAW)) })
        seat != turn -> emptyList()
        else -> ends.filterNot { declined && it == EarlyEnd.DRAW }.map { end -> end.ask.then { said(copy(asked = end)) } }
    }

    /** What everyone hears as this becomes [next] in the turn of [turn], if anything. */
    fun heard(next: Talk, turn: Seat): Notice? = when {
        next.asked == EarlyEnd.DRAW -> Notice("offers a draw", turn)
        asked == EarlyEnd.DRAW -> Notice("wants to play on", turn.other)
        else -> null
    }

    /** What [seat] alone is asked in the turn of [turn], if anything. */
    fun question(seat: Seat, turn: Seat): Notice? = Notice("Resign the game?").takeIf { asked == EarlyEnd.RESIGNING && seat == turn }

    private fun <S> EarlyEnd.end(turn: Seat, ended: (Set<Seat>, Notice) -> S): S = when (this) {
        EarlyEnd.DRAW -> ended(seats(2).toSet(), Notice("It's a draw"))
        EarlyEnd.RESIGNING -> ended(setOf(turn.other), Notice("resigns", turn))
    }

    private fun EarlyEnd.answeredIn(turn: Seat) = if (this == EarlyEnd.DRAW) turn.other else turn
}
