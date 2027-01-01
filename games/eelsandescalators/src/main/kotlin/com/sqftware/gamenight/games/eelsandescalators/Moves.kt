package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** Whom play waits for. */
internal val EelsState.waitsFor: Set<Seat> get() = asked?.question?.waitsFor ?: if (isOver) emptySet() else setOf(active)

/** Whether others than those could do something, as far as everyone can see, or several are asked at once. */
internal val EelsState.isOpen: Boolean get() = when {
    asked != null -> asked.question.asks.size > 1
    else -> !isLaying && others(active).any { this[it].hand.isNotEmpty() }
}

/** What a move answers, to go stale with it: all that has been done, or what someone is asked and about which card, whoever else has answered that. */
internal val EelsState.prompt: Any? get() = if (asked == null) acts else asked.question.run { listOf(acts, alone, asks.values.firstOrNull()?.says, shown, rolls) }

/** All that [seat] may do now, or answer where anyone is asked. */
internal fun EelsState.may(seat: Seat): List<Act> = if (asked != null) asked.question.asks[seat]?.acts.orEmpty() else acts(seat)

/** The table once what [answer] sets off is over, or as far as the next question. */
internal fun EelsState.makes(answer: Answer): EelsState = if (asked != null) after(answer) else does(answer)

/** All that [seat] may do now, each as it is done at the table. */
internal fun EelsState.choices(seat: Seat): List<Choice<EelsState>> {
    val prompt = prompt.takeIf { asked != null || isOpen }

    return may(seat).map { act -> moveFor(seat, act).then(prompt, isPassing = act == OKAY || act == WAIT) { makes(Answer(seat, act)) } }
}

internal fun EelsState.moveFor(seat: Seat, act: Act): Move = when (act) {
    is Act.Rolls -> Move.Say("Roll", at = listOf(DICE))
    is Act.EndsTurn -> endTurn
    is Act.Goes -> Move.Play(pawnPile(act.seat), listOf(0), spacePile(act.space))
    is Act.Plays -> Move.Play(handPile(seat), listOf(this[seat].hand.indexOf(act.copy)), act.on?.let(::characterPile) ?: SHOWN)
    is Act.Uses -> if (act.on == null) Move.PointAt(characterPile(seat), 0, "Use ${this[seat].sailor?.title}") else Move.Play(characterPile(seat), listOf(0), characterPile(act.on))
    is Act.Lays -> Move.Play(ridePile(act.ride), listOf(0), spacePile(act.square))
    is Act.Picks -> laid.first { it.ride == act.ride }.let { Move.Say("${it.ride.title} on ${it.entry}", at = listOf(spacePile(it.entry))) }
    is Act.PicksSeat -> Move.Say(act.seat.named, at = listOf(characterPile(act.seat)))
    is Act.DrawsFrom -> Move.Say(act.pack.called, at = listOf(packPile(act.pack)))
    is Act.Discards -> Move.PointAt(handPile(seat), this[seat].hand.indexOf(act.copy), "Discard")
    is Act.Says -> Move.Say(act.word)
}

/** Everyone who has yet to answer gives the mildest answer there is, as long as that is still what they are asked. */
internal fun EelsState.timeIsUp(): EelsState {
    val question = checkNotNull(asked).question

    return question.waitsFor.fold(this) { table, seat ->
        val ask = table.asked?.question?.takeIf { it.hurries }?.asks?.get(seat)

        if (ask != null && ask == question.asks[seat]) table.after(Answer(seat, ask.silence)) else table
    }
}

/** How many spaces an escalator took [seat] ahead by this, or an eel back. */
internal fun Change<EelsState>.rode(seat: Seat): Int {
    val (from, to) = before[seat].space to after[seat].space

    return if (before.laid.any { it.entry == from && it.exit == to }) to - from else 0
}
