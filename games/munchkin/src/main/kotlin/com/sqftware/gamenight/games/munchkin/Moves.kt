package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** Whether it matters who is first to do something, as it does while several are asked at once or a fight can still be changed. */
val Table.isContested: Boolean get() = if (asked != null) asked.question.asks.size > 1 else stakes != null

/** All that [seat] may do now, each as it is done at the table. */
internal fun Table.choices(seat: Seat): List<Choice<Table>> {
    val answers = asked?.question?.asks?.get(seat)?.options.orEmpty()

    return answers.map { option -> moveFor(seat, option).then(asked?.answers?.size, isPassing = (option as? Option.Word)?.isPassing == true) { after(Answer(seat, option)) } } +
        deeds(seat).map { deed -> moveFor(seat, deed).then(promptOf(deed), isPassing = deed is Deed.SaysOkay || deed is Deed.Waits) { does(deed) } }
}

/** What [deed] answers, for it to go stale with that: the fight as it stands, and someone's offer for what it is. */
private fun Table.promptOf(deed: Deed): Any? = if (deed is Deed.Trades) listOf(stakes, deed.with, this[deed.with].desk) else stakes

private fun Table.moveFor(seat: Seat, option: Option): Move = when (option) {
    is Option.Word -> Move.Say(option.says)
    is Option.OfPlayer -> Move.Say(option.seat.named, at = listOf(ownedPile(option.seat)))
    is Option.OfCard -> pointing(seat, option.copy, option.says)
}

private fun Table.pointing(seat: Seat, copy: Copy, word: String? = null): Move = checkNotNull(placeOf(seat, copy)) { "$seat can't touch $copy" }.let { Move.PointAt(it.pile, it.position, word) }

private fun Table.playing(seat: Seat, copy: Copy, to: PileId, word: String? = null): Move = checkNotNull(placeOf(seat, copy)) { "$seat can't touch $copy" }.let { Move.Play(it.pile, listOf(it.position), to, word = word) }

private fun Table.moveFor(seat: Seat, deed: Deed): Move = when (deed) {
    is Deed.PicksSex -> Move.Say(deed.sex.word)
    is Deed.SaysReady -> Move.Say("Ready")
    is Deed.RollsToStart -> Move.Say("Roll")

    is Deed.KicksDoor -> if (deed.raises) Move.Say("Resurrect", at = listOf(discardPile(areDoors = true))) else Move.Say("Kick open the door", at = listOf(deckPile(areDoors = true)))
    is Deed.LooksForTrouble -> pointing(seat, deed.monster, "Look for trouble")
    is Deed.Loots -> Move.Say("Loot the room", at = listOf(deckPile(areDoors = !listens)))
    is Deed.Gives -> giving(seat, deed.copy, deed.to)
    is Deed.EndsTurn -> Move.Say("End turn")

    is Deed.Lays -> pointing(seat, deed.copy, "Lay it down")
    is Deed.Turns -> pointing(seat, deed.copy, if (this[seat].laid.any { it.copy == deed.copy && it.isUsed }) "Set it aside" else "Use it")
    is Deed.HandsOver -> pointing(seat, deed.copy, "Give to the Hireling")
    is Deed.Drops -> pointing(seat, deed.copy, "Discard")

    is Deed.Plays -> playing(seat, deed)
    is Deed.Uses -> if (deed.power == Power.CHARM) foeAt((deed.at as Aim.OfFoe).number, deed.power.word) else pointing(seat, deed.copies.single(), deed.power.word + (deed.at as? Aim.OfPlayer)?.let { " ${it.seat.named}" }.orEmpty())

    is Deed.AsksForHelp -> Move.Say(if (fight?.isAsking == true) "Never mind" else "Ask for help")
    is Deed.NamesPrice -> when (val many = deed.price?.treasures) {
        null -> Move.Say("No")
        0 -> Move.Say(if (deed.price.items.isEmpty()) "Help for free" else "Help for that alone")
        else -> Move.Say("Help for ${Count(many, "Treasure", "Treasures")}", bid = Bid(many))
    }
    is Deed.TakesHelp -> Move.Say(if (deed.isCompelled) "Make ${deed.helper.named} help" else "Accept ${deed.helper.named}")
    is Deed.Claims -> Move.Say(if (fight?.foes?.sumOf { it.many } == 1) "Kill it!" else "Kill them!")
    is Deed.SaysOkay -> Move.Say(OKAY.says)
    is Deed.Waits -> Move.Say(WAIT.says)
    is Deed.Dismisses -> if (deed.paying != null) pointing(seat, deed.paying, "Bribe the Nose") else Move.Say(if (fight?.foe(deed.foe)?.card == Card.WANNABE_VAMPIRE) "Chase it away" else "Walk past the Golem")

    is Deed.Flees -> Move.Say("Run away")
    is Deed.Runs -> running(seat, deed)

    is Deed.SitsDown -> sitting(seat, this[seat].desk, deed.desk)
    is Deed.Sells -> Move.Say("Sell for ${Count(worthOf(seat, this[seat].desk?.goods.orEmpty()) / LEVEL_PRICE, "level", "levels")}")
    is Deed.Trades -> Move.Say(if (deed.isAgreed) "Agree" else "Decline")
}

private fun Table.giving(seat: Seat, copy: Copy, to: Seat?): Move =
    if (to == null) pointing(seat, copy, if (neediest().isEmpty()) "Discard" else "Give away") else playing(seat, copy, ownedPile(to))

private fun Table.foeAt(number: Int, word: String? = null): Move = Move.PointAt(foePile(number), checkNotNull(fight?.foe(number)).cards.lastIndex, word)

private fun Table.playing(seat: Seat, deed: Deed.Plays): Move = when (val at = deed.at) {
    null -> pointing(seat, deed.copy, "Play it")
    is Aim.OfPlayer -> if (at.seat == seat && deed.copy.card.kind is Kind.LevelUp) pointing(seat, deed.copy, "Go up a level") else playing(seat, deed.copy, ownedPile(at.seat))
    is Aim.OfFoe -> playing(seat, deed.copy, foePile(at.number))
    is Aim.OfSide -> playing(seat, deed.copy, sidePile(at.isAgainst))
    // Found with the Wand of Dowsing
    is Aim.OfCard -> pointing(seat, at.copy, "Take it")
}

private fun Table.running(seat: Seat, deed: Deed.Runs): Move {
    val foe = checkNotNull(fight?.foe(deed.foe))
    val chases = fight?.chases.orEmpty().filter { it.seat == seat }

    return when {
        deed.leaving != null -> playing(seat, deed.leaving, foePile(deed.foe), "Leave it behind")
        chases.distinctBy { it.foe }.size > 1 -> foeAt(deed.foe)
        foe.card.cannotBeFled -> Move.Say("Face it")
        isLetGo(seat, foe) && !chases.first().mustRoll -> Move.Say("Walk away")
        else -> Move.Say("Roll to get away")
    }
}

/** What takes a player from one [desk][from] to another, or sets out one thing more or less there. */
private fun Table.sitting(seat: Seat, from: Desk?, to: Desk?): Move {
    val changed = (to?.goods.orEmpty() - from?.goods.orEmpty() + (from?.goods.orEmpty() - to?.goods.orEmpty())).singleOrNull()

    return when {
        to == null -> Move.Say(if ((from as? Desk.Trading)?.isOffered == true) "Take it back" else "Cancel")
        from != null && changed != null -> pointing(seat, changed)
        to == Desk.Pointing -> Move.Say("Trade")
        to is Desk.Selling -> Move.Say("Sell")
        to is Desk.Trading -> if (to.isOffered) Move.Say("Offer it") else Move.Say(to.with.named, at = listOf(ownedPile(to.with)))
        to is Desk.Pricing -> Move.Say(if (from == null) "Help" else if (to.price.picksFirst) "Pick first instead" else "Pick last instead")
        from == null -> pointing(seat, this[seat].cards.first { it.card == Card.WAND_OF_DOWSING }, "Use the wand")
        else -> Move.Say(if ((to as Desk.Browsing).areDoors) "See the Doors" else "See the Treasures")
    }
}
