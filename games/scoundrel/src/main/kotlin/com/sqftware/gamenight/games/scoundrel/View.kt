package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.games.scoundrel.Scoundrel.equalOption
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.lookingAt
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.signed
import com.sqftware.gamenight.table.written

/** In cells: how wide and high a card is, how far below the room the weapon lies, and the height that has with what it slew. */
private const val CARD = 4
private const val GAP = 1
private const val LENGTH = 9

internal fun ScoundrelState.shownTo(seat: Seat): TableView {
    val (own, watched) = hands[seat.index]
    val owner = watched ?: seat
    val shown = hands[owner.index].delve

    return TableView(
        shown.piles(owner, isOwn = owner == seat, slaysEqual = rules[equalOption]) { owner == seat || own.knows(it) },
        Scoundrel.outcome(this)?.takeIf { hands.size > 1 }?.lastWord() ?: watched?.let(::lookingAt) ?: own.notice,
        facts(),
        ask = if (watched == null) own.ask else "",
    )
}

/** The table of the winner, or until then of whoever is furthest of those still playing, as any player may look at it, less what some of them have yet to turn up. */
internal fun ScoundrelState.shownToAll(): TableView {
    val delves = hands.map { it.delve }
    val outcome = Scoundrel.outcome(this)
    val furthest = outcome?.places?.first()?.first() ?: Seat(delves.indices.filter { !delves[it].isOver }.minBy { delves[it].left })

    return TableView(
        delves[furthest.index].piles(furthest, isOwn = false, slaysEqual = rules[equalOption]) { card -> delves.all { it.knows(card) } },
        outcome?.lastWord() ?: lookingAt(furthest),
        facts(),
    )
}

/** Nothing is left to give away once its own game is over. */
private fun Delve.knows(card: Card) = isOver || card !in unseen

private fun ScoundrelState.facts() = hands.flatMapIndexed { index, hand -> hand.delve.facts(Seat(index)) }

/** The room alone, with its gaps, for How to play. */
internal fun Delve.roomAlone(): TableView = ScoundrelState(listOf(Hand(this)), Rules.DEFAULT).shownTo(Seat(0)).part(CARD until CARD * (1 + ROOM), 0 until CARD)

/** As the authors lay it out: the dungeon to the left of the room and the discards to the right, over the weapon with what it slew. */
private fun Delve.piles(seat: Seat, isOwn: Boolean, slaysEqual: Boolean, isKnown: (Card) -> Boolean): List<PileView> {
    fun pile(id: PileId, label: String, cards: List<Card?>, column: Int) = PileView(id, label, PileLayout.STACK, cards.map { card -> card?.takeIf(isKnown) }, bare(column * CARD, 0, CARD, CARD))
    fun beneath(column: Int, wide: Int = CARD, long: Int = LENGTH) = bare(column * CARD, CARD + GAP, wide, long)

    // What it did would tell which card it was
    val seen = last?.takeIf { isKnown(it.card) }
    val slots = room.mapIndexed { slot, card ->
        // A monster can mostly be faced in two ways, so a touch never faces it where there is only the worse of them
        pile(Scoundrel.room(seat, slot), "Room", listOfNotNull(card), 1 + slot).copy(playsAtTouch = isOwn && card?.isMonster == false, tally = seen?.takeIf { it.slot == slot }?.tally.orEmpty())
    }

    return slots + listOfNotNull(
        pile(Scoundrel.dungeon(seat), "Dungeon", List(left) { null }, 0),
        pile(Scoundrel.discards(seat), "Discards", discards.map { null }, 1 + ROOM),
        pile(Scoundrel.weapon(seat), "Weapon", weapon, 1).copy(layout = PileLayout.FAN, place = beneath(1)),
        slays(slaysEqual, isKnown)?.let { Panel(PanelMake.PLAIN, it, lead = "Slays").at(beneath(0, long = CARD), PileId("limit", seat)) },
        // A row more than the weapon has, since a fan down to the edge is ringed to the end of the table
        PileView(
            PileId("health", seat), "Health", PileLayout.STACK, listOf(OddDie(DieShape.TWENTY, Dye.RED, "$health")), beneath(3, wide = CARD * 2, long = LENGTH + 1).copy(shade = Shade.SPACE), kind = PieceKind.DIE,
            sources = listOfNotNull(seen?.let { Scoundrel.room(seat, it.slot) }),
        ),
    )
}

/** Which monsters the weapon still slays, unless there is none, or its last is not one that [isKnown]. */
private fun Delve.slays(slaysEqual: Boolean, isKnown: (Card) -> Boolean): String? {
    val last = slain.lastOrNull() ?: return "any".takeIf { weapon.isNotEmpty() }

    return when {
        !isKnown(last) -> null
        slaysEqual -> "up to ${last.rank.symbol}"
        last.rank == Rank.TWO -> "no more"
        else -> "under ${last.rank.symbol}"
    }
}

private val Faced.tally get() = if (card.isMonster) changed.written else if (changed > 0) changed.signed else ""

private val Faced.says: String get() = when {
    card.isWeapon -> "Your weapon now takes ${card.strength} off a hit"
    isWasted -> "Only one potion a room heals"
    card.isPotion -> if (changed == 0) "You're already at full health" else "The potion heals $changed" + if (changed < card.strength) ", up to $FULL_HEALTH" else ""
    changed == 0 -> "Your $blocked beats the ${card.rank.word}: no damage"
    else -> "The ${card.rank.word} hits you for " + if (blocked == 0) "${card.strength}" else "${card.strength} − $blocked = ${-changed}"
}

private val Delve.notice: Notice? get() = when {
    isDead -> Notice("You die. Monsters left are worth ${-score}")
    isOver -> Notice("You made it through with ${if (score > FULL_HEALTH) "$FULL_HEALTH + ${score - FULL_HEALTH}" else "$score"}!", sound = Sound.CHEER)
    else -> last?.let { Notice(it.says) }
}

private val Delve.ask: String get() = when {
    isToTurnUp -> "Tap the dungeon for the next room"
    mayAvoid -> "Face $toFace, or avoid the room"
    faced > 0 -> "Face $toFace more"
    hasAvoided -> "Face $toFace: you avoided the last room"
    else -> "Face the last $toFace"
}

private fun Delve.facts(seat: Seat): List<Fact> = setOf(seat).let { own ->
    if (isOver) listOf(Fact("Score", score.written, own), Fact(if (isDead) "Died" else "Made it", seats = own)) else listOf(Fact("Health", "$health", own), Fact("Dungeon", "$left", own))
}
