package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId

private fun priced(word: String, price: Int?): String = if (price == null || price == 0) word else "$word $price¢"
private fun PiecePlace.pointed(word: String? = null) = Move.PointAt(pile, position, word)

/** Pointing at [server]: at anything that is in it, or else at its name. */
private fun Table.pointing(server: Int, word: String? = null): List<Move> {
    val inside = if (server.isRemote) root(server).map(::placeOf) else listOf(PiecePlace(centerPile(server), inCenter(server) - 1)).filter { it.position >= 0 }

    return inside.ifEmpty { listOf(PiecePlace(namePile(server), 0)) }.map { it.pointed(word) }
}

/** How many cards lie in the middle of a central [server], where its hand is one, by its identity. */
private fun Table.inCenter(server: Int): Int = when (server) {
    HQ -> 1
    RND -> corp.deck.size
    else -> corp.trash.size + if (playing?.side == Side.CORP) 1 else 0
}

/** Playing any copy of [card] from the hand of [side] to [to]. */
private fun Table.playing(side: Side, card: Card, to: PileId, word: String? = null): List<Move> =
    this[side].hand.indices.filter { this[side].hand[it] == card }.map { Move.Play(handPile(seat(side)), listOf(it), to, word = word) }

private fun Table.using(what: Pick.Uses): Move = thing(what.number).let { thing -> thing.does.abilities[what.ability].run { placeOf(thing).pointed(priced(says, credits)) } }

/** How [side] makes [action] at the table: any of these. */
internal fun Table.movesFor(side: Side, action: Action): List<Move> {
    fun at(number: Int) = placeOf(thing(number))

    return when (action) {
        Action.Gains -> listOf(Move.Say("Take 1¢"))
        Action.Draws -> listOf(Move.Say("Draw"))
        // At what they are about, for what can always be done to fit on one line with what a card picked can do
        Action.RemovesTag -> listOf(placeOf(checkNotNull(identity(Side.RUNNER))).pointed("Remove a tag $TAG_COST¢"))
        Action.Purges -> viruses.map { placeOf(it).pointed("Purge viruses") }
        Action.EndsTurn -> listOf(Move.Say("End turn"))
        is Action.Plays -> playing(side, action.card, if (side == Side.CORP) centerPile(ARCHIVES) else heapPile, priced("Play", action.card.cost))
        is Action.Installs -> installing(side, action)
        is Action.Advances -> listOf(at(action.number).pointed("Advance 1¢"))
        is Action.TrashesResource -> listOf(at(action.number).pointed("Trash it $TAG_COST¢"))
        is Action.Runs -> pointing(action.server, "Run on ${action.server.serverName}")
        is Pick -> movesFor(side, pick = action)
    }
}

private fun Table.installing(side: Side, action: Action.Installs): List<Move> {
    val at = action.at
    val to = when {
        at is Spot.Ice -> action.over?.let { placeOf(thing(it)).pile } ?: frontPile(at.server)
        at is Spot.Root -> if (at.server.isRemote) rootPile(at.server) else centerPile(at.server)
        at is Spot.On -> placeOf(thing(at.number)).pile
        else -> ownPile(seat(side))
    }

    return playing(side, action.card, to, priced("Install", priceToInstall(action.card)).takeIf { side == Side.RUNNER })
}

/** How [side] answers with [pick]: any of these. */
internal fun Table.movesFor(side: Side, pick: Pick): List<Move> {
    val about = asked?.question?.about
    laidFor(side, pick)?.let { return listOf(it.pointed()) }

    return when (pick) {
        is Pick.It -> listOf(placeOf(thing(pick.number)).pointed())
        // What is asked about needs no touch to tell which is meant
        is Pick.Rezzes -> priced("Rez", priceToRez(thing(pick.number))).let { listOf(if (pick.number == about) Move.Say(it) else placeOf(thing(pick.number)).pointed(it)) }
        is Pick.Scores -> listOf(placeOf(thing(pick.number)).pointed("Score"))
        is Pick.InHand -> this[side].hand.indices.filter { this[side].hand[it] == pick.card }.map { Move.PointAt(handPile(seat(side)), it) }
        is Pick.Place -> when (val spot = pick.spot) {
            is Spot.Root -> pointing(spot.server)
            is Spot.Ice -> pointing(spot.server)
            is Spot.On -> listOf(placeOf(thing(spot.number)).pointed())
            else -> listOf(Move.Say("On its own"))
        }
        is Pick.Many -> listOf(Move.Say(pick.says, bid = if (pick.number == 0) null else Bid(pick.number)))
        is Pick.Word -> listOf(Move.Say(pick.word))
        is Pick.Breaks -> listOf(breaking(thing(pick.with), pick.line))
        is Pick.Uses -> listOf(using(pick))
        is Pick.Laid, Pick.Seen -> error("$pick is no answer to this")
    }
}

/** A breaker onto a line of the ice, or by a button onto all that are left. Ice that is broken with clicks is itself what breaks it. */
private fun Table.breaking(with: Thing, line: Int?): Move {
    val from = if (with.isIce) PiecePlace(metPile, 0) else placeOf(with)

    return if (line == null) from.pointed(priced("Break all", priceToBreak(with, unbroken().size))) else Move.Play(from.pile, listOf(from.position), linePile(line))
}
