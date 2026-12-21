package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.signed

/** The middle of the table is so many cells across and down, each as wide for its height as a card. */
private const val ACROSS = 48
private const val DOWN = 26

/** How high the monsters lie, over the shop, and how wide the decks at the sides of each are. */
private const val MONSTERS = 16
private const val SIDE = 8
private const val SHOP_SIDE = 5

/** How high the die is as a roll is told, and at most the cards over it that make it another number. */
private const val TOLD = 10
private const val TELLING = 13

/** How high the room lies under all that where there is one, between its deck and its discard. */
private const val ROOM = 7

/** How many times as wide as high the place of a wide card is, in cells. */
internal const val WIDE = 2

/** How high the stack is, over the die. */
private const val STACKED = 11

/** More cards than this to pick from are too small for a touch alone to pick one. */
private const val FEW = 12

/** A card's text longer than this is read on the card. */
private const val SHORT = 90

private const val OKAY = "OK"
private const val HEART = "♥\uFE0E"
private const val SWORDS = "⚔\uFE0E"
private const val DIE = "⚄\uFE0E"

/** All that waits to happen, the next on top, and the die that does. */
private val stackPile = PileId("stack")
private val diePile = PileId("die")
private val allLaid = PileId("laid out")
private val bonusPile = PileId("bonus souls")

private fun handPile(seat: Seat) = PileId("hand", seat)
private fun ownedPile(seat: Seat) = PileId("owned", seat)
private fun deckPile(stock: Stock) = PileId("${stock.word} deck")
private fun discardPile(stock: Stock) = PileId("${stock.word} discard")
private val Stock.shape get() = if (this == Stock.ROOMS) PieceKind.WIDE_CARD else PieceKind.CARD

private fun slotPile(slot: Spot.Slot) = PileId("${slot.stock.word} ${slot.number}")
private fun laidPile(index: Int) = PileId("laid out $index")

/** The die as a roll is told, and from 1 on the cards that change it. */
private fun toldPile(index: Int) = PileId("told $index")

/** Looks as what it is a copy of, if it is one. */
internal val Thing.piece: Piece get() = (copying?.let { Copy(it.card) } ?: copy).piece

/** What [seat] has in front of them, their character first, and what an item keeps after it. */
private fun Table.cardsOf(seat: Seat): List<Thing> {
    val kept = things.filter { it.at is Spot.Under }

    return things(seat).sortedBy { !it.isPlayers }.flatMap { item -> listOf(item) + kept.filter { it.at == Spot.Under(item.number) } } + souls(seat)
}

/** The hand of [seat] as they see it, without a card that they have yet to aim. */
private fun Table.handOf(seat: Seat): List<Copy> = this[seat].hand - listOfNotNull(aiming(seat)).toSet()
private fun Table.aiming(seat: Seat): Copy? = (asked?.act as? Act.Plays)?.takeIf { it.seat == seat }?.card

/** The card that someone is asked about, unless they may yet put it back in their hand. */
private fun Table.askedAbout(seat: Seat): Copy? = asked?.question?.run { about.takeIf { !canGoBack || seat == this.seat } }

/** A card or a die that lies over the middle for a seat to pick or to look at, and what touching it does, if anything. A die has the number of its throw. */
private class Laid(val piece: Piece?, val does: Action? = null, val isFaded: Boolean = false, val isSideways: Boolean = false, val thrown: Int? = null)

/**
 * All that [seat] is shown there, in rows: at the start each character beside the item that comes with it, or a treasure for one who picks theirs, and else what
 * a question shows, under the card that it is about. What lies before others is too small there to be picked from, so all of that is laid out as well, each player's after their
 * character.
 */
private fun Table.laidOut(seat: Seat): List<List<Laid>> {
    val offered = opening?.run { offered[seat.index].takeIf { picked[seat.index] == null } }.orEmpty()
    if (offered.isNotEmpty()) return offered.map { listOf(Laid(Copy(it).piece, Action.Picks(it)), Laid(it.startsWith?.let(::Copy)?.piece)) }

    val question = asked?.question?.takeIf { it.seat == seat || it.isShownToAll } ?: return emptyList()
    val laid = laidOut(question, seat)
    val about = question.about?.takeIf { about -> laid.flatten().none { it.piece == about.piece } } ?: return laid

    // Whoever just picked it knows it, and it covers nothing that is to be touched, or that it may be about
    return if (laid.isEmpty() && (asked.act is Act.Plays || asked.act is Act.Uses || stack.isNotEmpty() || question.options.any { it is Target.OfStock || it is Target.OfThing && thing(it.number)?.at?.seat == null })) laid else listOf(listOf(Laid(about.piece))) + laid
}

private val Waiting.Roll.thrown: Int get() = if (throws == 0) 0 else number * THROWS + throws

private fun Table.laidOut(question: Question, seat: Seat): List<List<Laid>> {
    if (question.dice.isNotEmpty()) return listOf(question.dice.mapIndexed { index, value -> Laid(Die(value), Action.Answers(Target.OfNumber(index)), thrown = born * THROWS + index) })

    val picked = question.options.filter { it is Target.OfCard && it.copy !in handOf(question.seat) || it is Target.OfWaiting }
    val cards = (question.cards.map(Target::OfCard) + picked).distinct()
    if (cards.isNotEmpty()) return listOf(cards.map { Laid(pieceOf(it), Action.Answers(it)) })

    val things = question.options.mapNotNull { (it as? Target.OfThing)?.let { thing -> thing(thing.number) } }
    if (things.all { it.at.seat == null || it.at.seat == seat }) return emptyList()

    return things.groupBy { it.at.seat }.map { (owner, theirs) ->
        listOfNotNull(owner?.let(::character)?.takeIf { it !in theirs }?.let { Laid(it.piece, isFaded = true) }) + theirs.map { Laid(it.piece, Action.Answers(it.target), isSideways = it.isUsed) }
    }
}

/** What [by] is shown. */
internal fun Table.seen(by: Seat): TableView = TableView(
    (inMiddle(by) to around(by).map(::inFrontOf) + openHands(by) + PileView(handPile(by), "", PileLayout.SPREAD, handOf(by).map { it.piece }, deck = Deck.LOOT)).let { (middle, theirs) -> middle + over(by, middle + theirs) + theirs },
    notice = said,
    facts = around(by).flatMap { seat -> factsOf(seat, by).map { Fact(it, seats = setOf(seat)) } } + Fact(detail),
    ask = if (by in waitsFor) asking(by) else "",
    deck = Deck.LOOT,
    silence = if (asked == null) OKAY else asked.question.silence?.let(::answer).orEmpty(),
    cash = seats.map { it.cents },
    inPennies = true,
)

/** What [by] is to do, whom all wait for. */
private fun Table.asking(by: Seat): String = when {
    opening != null -> if (opening.picked[by.index] == null) "Who will you be?" else "Roll to go first"
    asked != null -> asked.question.says
    window == null && turn.fight != null -> "Roll to attack"
    window == null -> if (owesAttack) "You must attack${attackable().singleOrNull()?.let { " ${name(it)}" }.orEmpty()}" else "Attack, buy or play a card"
    by in window.holding -> "Play a card, or go on"
    else -> "Will you respond?"
}

// Where all of it lies

/** So many cards side by side, each so [tall] and [broad] times as wide, in the middle of the cells [from] one across [to] another and [high] from the [top]. */
private fun sideBySide(many: Int, tall: Int, from: Int, to: Int, top: Int, high: Int, broad: Int = 1): List<PilePlace.Cell> =
    List(many) { bare(from + (to - from - tall * broad * many) / 2 + tall * broad * it, top + (high - tall) / 2, tall * broad, tall) }

private fun inOneRow(many: Int, from: Int, to: Int, top: Int, high: Int) = sideBySide(many, minOf(high, (to - from) / maxOf(many, 1)), from, to, top, high)

/** A cell for each card of these [groups] over all of the middle: each group from a row of its own on, and all as high as they can be, up to so many. Cards that are all wide are as wide as they are printed. */
private fun inRows(groups: List<List<Laid>>, most: Int, down: Int): List<PilePlace.Cell> {
    val broad = groups.map { group -> if (group.all { it.piece.isWide }) WIDE else 1 }
    fun rows(tall: Int) = groups.zip(broad).flatMap { (group, broad) -> group.chunked(ACROSS / (tall * broad)) { it.size to broad } }
    val tall = (minOf(most, ACROSS / broad.max()) downTo 1).first { rows(it).size * it <= down }
    val rows = rows(tall)
    val high = down / rows.size

    return rows.flatMapIndexed { row, (many, broad) -> sideBySide(many, tall, 0, ACROSS, high * row, high, broad) }
}

private fun Table.inMiddle(by: Seat): List<PileView> {
    val aside = things.filter { it.at == Spot.Aside }
    val shopEnd = ACROSS - SHOP_SIDE - 1 - if (aside.isEmpty()) 0 else SIDE
    val monsters = slotted(Stock.MONSTERS, inOneRow(slots.getValue(Stock.MONSTERS), SIDE, ACROSS - SIDE, 0, MONSTERS))
    val shop = slotted(Stock.TREASURE, inOneRow(slots.getValue(Stock.TREASURE), SHOP_SIDE + 1, shopEnd, MONSTERS, DOWN - MONSTERS))
    val roll = stack.filterIsInstance<Waiting.Roll>().lastOrNull()

    return decks(Stock.MONSTERS, by, 0, 0, SIDE) + monsters +
        lying(stackPile, (stack.filter { it !is Waiting.Step }.map { pieceOf(it) } + askedAbout(by)?.piece).filterNotNull(), bare(ACROSS - SIDE, 0, SIDE, STACKED), "Stack", kind = PieceKind.CARD).copy(layout = PileLayout.FAN) +
        lying(diePile, listOfNotNull(roll?.takeIf { telling == null }?.let { Die(countedAs(it)) }), bare(ACROSS - SIDE, STACKED, SIDE, MONSTERS - STACKED).copy(shade = Shade.SPACE)).copy(kind = PieceKind.DIE, rolls = listOfNotNull(roll?.thrown), sources = listOf(toldPile(0))) +
        decks(Stock.TREASURE, by, 1, MONSTERS, SHOP_SIDE) + shop +
        listOf(lying(bonusPile, aside.map { it.piece }, bare(shopEnd, MONSTERS + 1, SIDE, SIDE), "Bonus souls")).filter { aside.isNotEmpty() } +
        decks(Stock.LOOT, by, ACROSS - SHOP_SIDE - 1, MONSTERS, SHOP_SIDE) + theRoom(by)
}

/** The room everyone is in, in the middle of its deck and its discard. */
private fun Table.theRoom(by: Seat): List<PileView> {
    if (Stock.ROOMS !in slots) return emptyList()
    val (deck, room, discard) = List(3) { bare((ACROSS - WIDE * ROOM) / 2 * it, DOWN, WIDE * ROOM, ROOM) }

    return decks(Stock.ROOMS, by, deck, discard) + slotted(Stock.ROOMS, listOf(room))
}

private fun PilePlace.Cell.over() = copy(shade = Shade.CHOICE)

/** What lies over all of that for [by] and is as large as it, if anything: how a roll becomes another, by cards that lie in the [others], or what is [laidOut]. */
private fun Table.over(by: Seat, others: List<PileView>): List<PileView> {
    val down = DOWN + if (Stock.ROOMS in slots) ROOM else 0
    val laid = telling?.told(others, down) ?: laidOut(by).ifEmpty { return emptyList() }.let { rows ->
        val cards = rows.flatten()

        cards.zip(inRows(rows, most = if (cards.any { it.piece is Die }) SIDE else down, down)).mapIndexed { index, (card, cell) ->
            lying(laidPile(index), listOf(card.piece), cell.over(), deck = Deck.TREASURE).copy(faded = theOne(card.isFaded), sideways = theOne(card.isSideways), rolls = listOfNotNull(card.thrown))
        }
    }

    return laid + lying(allLaid, emptyList(), bare(0, 0, ACROSS, down).over())
}

/**
 * One die that stays where it is as each card that changes it comes over it and does so, and is dim once the next has come. A card comes from where it lies in the [others], first of all
 * with whoever rolls. The die is the one that lay by the stack, unless it is still to fall, and says so where it can go no higher or lower.
 */
private fun Waiting.Roll.told(others: List<PileView>, down: Int): List<PileView> {
    val near = others.sortedBy { if (it.id.seat == by) 0 else if (it.id.seat != null) 1 else 2 }
    val high = (ACROSS / tale.size).coerceAtMost(TELLING)
    val top = (down - high - 1 - TOLD) / 2
    val turned = tale.getOrNull(told / 2 - 1)?.takeIf { told % 2 == 0 }
    val cards = tale.zip(sideBySide(tale.size, high, 0, ACROSS, top, high)).mapIndexedNotNull { index, (step, cell) ->
        val card = step.card?.takeIf { index * 2 < told }?.let { Copy(it).piece } ?: return@mapIndexedNotNull null

        lying(toldPile(index + 1), listOf(card), cell.over(), deck = Deck.TREASURE).copy(
            tally = if (step.many == 0) "= ${step.to}" else step.many.signed, faded = theOne(index * 2 + 2 < told), sources = listOfNotNull(near.firstOrNull { card in it.pieces }?.id),
        )
    }
    val die = lying(toldPile(0), listOf(Die(shown)), bare((ACROSS - TOLD) / 2, top + high + 1, TOLD, TOLD).over()).copy(
        rolls = listOfNotNull(thrown.takeIf { isFalling }), tally = if (turned?.isCut != true) "" else if (turned.many > 0) "max" else "min",
        sources = listOf(diePile) + if (turned == null) emptyList() else listOf(toldPile(told / 2)),
    )

    return cards + die
}

/** The position of the one card of a pile, if it [isSo]. */
private fun theOne(isSo: Boolean): Set<Int> = if (isSo) setOf(0) else emptySet()

/** More than one die is ever thrown again, or are ever thrown together. */
private const val THROWS = 100

private val Piece?.isWide get() = this is ScannedCard && isWide

internal fun lying(id: PileId, pieces: List<Piece?>, cell: PilePlace.Cell, label: String = "", deck: Deck? = null, kind: PieceKind = pieces.lastOrNull().let { if (it is Die) PieceKind.DIE else if (it.isWide) PieceKind.WIDE_CARD else PieceKind.CARD }) =
    PileView(id, label, PileLayout.STACK, pieces, cell, kind = kind, deck = deck)

/** The deck of [stock] over its discard pile, so [wide]. */
private fun Table.decks(stock: Stock, by: Seat, column: Int, row: Int, wide: Int) = decks(stock, by, bare(column, row, wide, wide), bare(column, row + wide, wide, wide))

/** The deck of [stock], [here], and its discard pile, [there], of which the top of one may be there to see. */
private fun Table.decks(stock: Stock, by: Seat, here: PilePlace.Cell, there: PilePlace.Cell): List<PileView> {
    val (deck, discard) = piles.getValue(stock)
    val seesTop = stock == Stock.TREASURE && by == active && items(by).anySays { it.showsTopTreasure }
    val name = capitalized(stock.word)

    return listOf(
        lying(deckPile(stock), List(deck.size) { if (seesTop && it == deck.lastIndex) deck[it].piece else null }, here, "$name deck", stock.back, stock.shape),
        lying(discardPile(stock), discard.map { it.piece }, there, "$name discard", kind = stock.shape),
    )
}

/** What lies in each slot of [stock], over whatever it covers, with what is no longer as a monster's card has it. */
private fun Table.slotted(stock: Stock, cells: List<PilePlace.Cell>): List<PileView> = cells.mapIndexed { number, cell ->
    val slot = Spot.Slot(stock, number)
    val lying = things.filter { it.at == slot }
    val top = lying.lastOrNull()
    lying(slotPile(slot), lying.map { it.piece }, cell, when (stock) { Stock.MONSTERS -> "Monster"; Stock.ROOMS -> "Room"; else -> "Shop" }, kind = stock.shape).copy(
        tally = top?.takeIf { it.card.health > 0 }?.let(::changes).orEmpty().joinToString("\n"),
        glow = if (top != null && top.target in aimedAt) mapOf(lying.lastIndex to Glow.THREATENED) else emptyMap(),
        counters = lying.counters,
    )
}

/** Each number of [body] that is not as its card has it, and what health it has left once it is hurt. */
private fun Table.changes(body: Thing): List<String> = body.run {
    val (dice, attack) = dice(this) to attack(target)

    listOfNotNull(
        if (hurt > 0 || mostHealth(target) != card.health) healthOf(target) else null,
        if (card.dice > 0 && dice != card.dice) needed(dice) else null,
        if (attack != card.attack) "$SWORDS $attack" else null,
    )
}

internal fun Table.healthOf(target: Target): String = "$HEART ${health(target)}/${mostHealth(target)}"

/** What it takes to hit one of these [dice], as it is printed. */
private fun needed(dice: Int): String = if (dice == Die.faces.last) "$DIE $dice" else "$DIE $dice+"

private val List<Thing>.counters get() = mapIndexed { index, thing -> index to thing.run { counters + gold + levels + goalsMet } }.filter { it.second > 0 }.toMap()

private fun Table.inFrontOf(seat: Seat): PileView {
    val cards = if (opening == null || opening.picked[seat.index] == null) cardsOf(seat) else emptyList()
    val aimed = aimedAt

    return PileView(
        ownedPile(seat), "", PileLayout.ROW, cards.map { it.piece }, deck = Deck.TREASURE,
        glow = cards.indices.filter { cards[it].target in aimed || it == 0 && seat.target in aimed }.associateWith { Glow.THREATENED },
        sideways = cards.indices.filter { cards[it].isUsed }.toSet(),
        faded = cards.indices.filter { cards[it].at is Spot.Under }.toSet(),
        counters = cards.counters,
    )
}

/** The hands that lie open but for [by]'s own, as an item of someone else has them. */
private fun Table.openHands(by: Seat): List<PileView> {
    val holders = inPlay.filter { item -> item.says { it.showsHands } }.map(::holder)

    return around(by).drop(1).filter { seat -> this[seat].hand.isNotEmpty() && holders.any { it != seat } }
        .map { seat -> PileView(handPile(seat), "Hand", PileLayout.ROW, this[seat].hand.map { it.piece }, deck = Deck.LOOT) }
}

/** Whom or what the next thing to happen is aimed at, or who is fought. */
private val Table.aimedAt: Set<Target> get() {
    val top = stack.lastOrNull()
    val aimed = when (top) {
        is Waiting.Hit -> top.who
        is Waiting.Dying -> top.who
        else -> top?.cause?.aim
    }

    return (aimed?.each.orEmpty() + listOfNotNull(foe?.foeTarget)).toSet()
}

private fun Table.pieceOf(target: Target): Piece? = when (target) {
    is Target.OfCard -> target.copy.piece
    is Target.OfWaiting -> stack.firstOrNull { it.number == target.number }?.let { if (it is Waiting.Roll) Die(countedAs(it)) else pieceOf(it) }
    else -> null
}

internal fun Table.pieceOf(waiting: Waiting): Piece? = from(waiting)?.piece

/** The card that [waiting] comes from, if any, which may be gone. */
private fun Table.from(waiting: Waiting): Copy? = Scope(this, waiting.cause).comesFrom

// What is said of it

private fun Table.factsOf(seat: Seat, by: Seat): List<String> {
    if (opening != null) return listOfNotNull(opening.rolls[seat]?.let { "rolled $it" })
    val souls = score(seat)

    return listOfNotNull(
        if (souls == 1) "1 soul" else "$souls souls",
        if (this[seat].isDead) "dead" else healthOf(seat.target),
        attack(seat.target).let { if (seat == by || it != character(seat).card.attack) "$SWORDS $it" else null },
        foe?.takeIf { it == character(seat) }?.let { needed(dice(it)) },
        added(sum(Stat.ROLL, seat.target), "to rolls"),
        added(sum(Stat.ATTACK_ROLL, seat.target), "to hit"),
        "${this[seat].cents}¢",
        "${this[seat].hand.size} loot".takeIf { seat != by },
        "Wait!".takeIf { window?.holding.orEmpty().contains(seat) },
    ) + bodies.filter { it.at.seat == seat }.mapNotNull { body -> changes(body).takeIf { it.isNotEmpty() }?.joinToString(" ", prefix = "${body.card.name} ") }
}

private fun added(more: Int, to: String): String? = if (more == 0) null else "$DIE ${more.signed} $to"

/** What everyone is told: that someone has won a soul, or else what happens next, with a groan for a player who is about to die. */
private val Table.said: Notice get() {
    val soul = won?.let(::thing)?.takeIf { it.card.souls > 0 }
    val dies = (stack.lastOrNull() as? Waiting.Dying)?.who is Target.OfPlayer

    return if (soul == null) Notice(told, sound = Sound.BUST.takeIf { dies }) else Notice("wins ${if (soul.card.souls == 1) "a soul" else "${soul.card.souls} souls"}!", soul.at.seat, Sound.CHEER)
}

/** The throw of several dice of which someone is to pick one, if that is what goes on. */
private val Table.picksDie: Asked? get() = asked?.takeIf { it.question.dice.isNotEmpty() }

/** What happens next, for everyone to read. */
internal val Table.told: String get() {
    if (opening != null) return if (opening.picked.any { it == null }) "Everyone picks a character" else "The lowest roll goes first"
    picksDie?.run { return "${act.cause.me.named} rolls ${question.dice.size} dice" }

    return when (val top = stack.lastOrNull()) {
        null -> foe?.let { "${active.named} fights ${name(it.foeTarget)}" } ?: "${active.named}'s turn"
        is Waiting.Loot -> "${top.by.named} plays ${name(top)}${aimed(top.cause)}"
        is Waiting.Use -> "${top.by.named} uses ${name(top)}${aimed(top.cause)}"
        is Waiting.WentOff -> "${name(top)}${aimed(top.cause)}"
        is Waiting.Roll -> "${top.by.named} rolls a ${top.thrownAs}${(telling?.shown ?: countedAs(top)).let { if (it == top.thrownAs) "" else ", which counts as $it" }}"
        is Waiting.Hit -> "${name(top.who)} is about to take ${top.amount} damage"
        is Waiting.Dying -> "${name(top.who)} is about to die"
        is Waiting.Declared -> "${top.by.named} ${top.what.told}"
        is Waiting.Step -> "${name(top.who)} is dead"
    }
}

/** What comes of that, or what a turn has left. */
private val Table.detail: String get() {
    if (opening != null) return ""
    picksDie?.run { return if (act is Act.RollsAttack) foe?.let { "${name(it.foeTarget)} takes ${dice(it)} or more" }.orEmpty() else textOf(act.cause) }

    return when (val top = stack.lastOrNull()) {
        null -> listOfNotNull("attack" to attacksLeft.coerceAtLeast(0), ("deck attack" to turn.moreDeckAttacks).takeIf { it.second > 0 }, "purchase" to purchasesLeft, "loot play" to lootPlaysLeft(active)).joinToString(" · ") { (what, many) -> if (many >= ANY / 2) "any ${what}s" else "$many $what${if (many == 1) "" else "s"}" } + " left"
        is Waiting.Roll -> if (top.fight == null) textOf(top.cause) else if (telling == null) hitting(top, top.fight) else ""
        else -> textOf(top.cause)
    }
}

/** Which of the things it can do was picked, or all that it says where that is short. */
private fun textOf(cause: Cause): String = cause.part?.run { ability.word?.replaceFirstChar(Char::uppercase) ?: card.text.replace("↷ ", "").takeIf { it.length <= SHORT } }.orEmpty()

private fun Table.hitting(roll: Waiting.Roll, fight: Int): String {
    val foe = thing(fight) ?: return ""
    val named = name(foe.foeTarget)
    val counted = countedAs(roll)

    return if (counted >= dice(foe)) "That hits $named" else "That misses: $named takes ${dice(foe)}"
}

/** By the card it comes from, and the one that is used as. */
private fun Table.name(waiting: Waiting): String {
    val from = from(waiting)?.card ?: return "a card"
    val used = waiting.cause.part?.card?.takeIf { it != from }

    return from.name + used?.let { " as ${it.name}" }.orEmpty()
}
private fun Table.aimed(cause: Cause): String = cause.aim?.let { ": ${name(it)}" }.orEmpty()

private fun Table.name(target: Target): String = when (target) {
    is Target.OfPlayer -> target.seat.named
    is Target.OfThing -> thing(target.number)?.card?.name ?: "what is gone"
    is Target.OfWaiting -> stack.firstOrNull { it.number == target.number }?.let { if (it is Waiting.Roll) "the ${countedAs(it)}" else name(it) } ?: "what is gone"
    is Target.OfCard -> target.copy.card.name
    is Target.OfStock -> "the ${target.stock.word} deck"
    is Target.OfNumber -> "${target.number}"
    is Target.OfWord -> target.word
    is Target.OfBoth -> "${name(target.one)} and ${name(target.other)}"
}

private fun Table.answer(target: Target): String = name(target).replaceFirstChar(Char::uppercase)

// How it is touched

/** How [seat] makes [action] at the table. */
internal fun Table.moveFor(seat: Seat, action: Action): Move = when (action) {
    is Action.Picks -> checkNotNull(pointing(seat, action))
    Action.RollsToStart, Action.RollsAttack -> Move.Say("Roll")
    is Action.Plays -> Move.Play(handPile(seat), listOf(handOf(seat).indexOf(action.card)), stackPile, word = "Play")
    is Action.Uses -> checkNotNull(placeOf(checkNotNull(thing(action.thing)))).let { Move.PointAt(it.pile, it.position, "Use") }
    is Action.Declares -> Move.Say(action.what.word)
    is Action.Answers -> pointing(seat, action) ?: Move.Say(answer(action.with))
    Action.PutsBack -> Move.Say("Put it back")
    Action.SaysOkay -> Move.Say(if (seat in window?.holding.orEmpty()) "Go on" else OKAY)
    Action.Waits -> Move.Say("Wait!")
    is Action.LetsGo -> Move.Say(if (action.isOn) "Let things go" else "Respond again")
    is Action.Gives -> Move.PointAt(ownedPile(action.to), 0, "Give ${action.cents}¢")
}

/** What [seat] touches for [action], if anything on the table. */
private fun Table.pointing(seat: Seat, action: Action): Move? {
    val laid = laidOut(seat).flatten()
    val at = laid.indexOfFirst { it.does == action }
    val with = (action as? Action.Answers)?.with

    val place = when {
        at >= 0 -> return Move.PointAt(laidPile(at), 0, "Pick it".takeIf { laid.size > FEW })
        with is Target.OfPlayer -> return Move.Point(with.seat)
        with is Target.OfThing -> thing(with.number)?.let(::placeOf)
        with is Target.OfCard -> PiecePlace(handPile(seat), handOf(seat).indexOf(with.copy))
        with is Target.OfStock -> PiecePlace(deckPile(with.stock), piles.getValue(with.stock).deck.lastIndex).takeIf { it.position >= 0 }
        else -> null
    }

    return place?.let { Move.PointAt(it.pile, it.position) }
}

private fun Table.placeOf(thing: Thing): PiecePlace? {
    val at = thing.at
    val seat = at.seat

    return when {
        seat != null -> PiecePlace(ownedPile(seat), cardsOf(seat).indexOf(thing))
        at is Spot.Slot -> PiecePlace(slotPile(at), things.filter { it.at == at }.indexOf(thing))
        else -> null
    }
}
