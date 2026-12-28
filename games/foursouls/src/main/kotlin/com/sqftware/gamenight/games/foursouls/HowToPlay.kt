package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.WIDE_PLACE
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.captioned

internal fun lessons(rules: Rules): List<Lesson> = base(rules) + Box.entries.filter { it.isIn(rules) }.mapNotNull { box -> box.rule?.let { added(box, it.label) } }

private fun added(box: Box, name: String): Lesson {
    val (characters, cards) = allCards.flatMap { it.copies(setOf(box)) }.filter { it.card.kind != Kind.STARTING }.partition { it.card.kind == Kind.CHARACTER }

    return Lesson(
        if (box == Box.ROOMS) {
            "Everyone is in the same room, one of ${cards.size}, and what it says goes for all of you. Only whoever's turn it is can use one that can be used. If a monster died on your turn, you may leave for the next room as your turn ends."
        } else {
            "$name adds ${characters.size} characters to pick from, and ${cards.size} cards to the decks."
        },
        title = name,
        shows = box.shown.map(::card).map { Scene(it.alone, it.name) }.captioned("Three of its cards:"),
    )
}

private fun base(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "The first player with ${Table.SOULS} souls wins. The ghosts in the corner of a card say how many souls it is worth. Kill a boss, such as Monstro or Satan, and its card becomes a soul for whoever's turn it is. A few loot cards and items are worth souls too.${if (rules[FourSouls.wipesShop]) " All in the shop is discarded as a boss is killed, for new items to come." else ""}",
        title = "Souls",
        shows = listOf("monstro", "satan", "lost_soul").map(::card).map { Scene(it.alone, if (it.souls == 1) "1 soul" else "${it.souls} souls") }
            .let { Illustration(it, "Monstro is worth 1 soul, Satan 2, and the loot card Lost Soul 1.") },
    ),
    Lesson(
        "Everyone ${if (rules[FourSouls.characters] == AT_RANDOM) "is dealt a character, which comes" else "picks one of ${rules[FourSouls.characters]} characters, which each come"} with an item, and starts with 3 loot cards and 3¢. " +
            "The lowest roll of a die goes first, unless someone is Cain, who always does.",
    ),
    Lesson(
        "Your turn starts with drawing a loot card. Then you may play a loot card, attack a monster and buy an item for ${Table.PRICE}¢, each once and in any order. Instead of a card on the table, you can attack or buy the top card of its deck. " +
            "When your turn ends, everyone heals, and you keep no more than ${Table.HAND} loot cards.",
        title = "Your turn",
        shows = Illustration(
            listOf("bomb" to "Play loot", "monstro" to "Attack", "mr_boom" to "Buy an item").map { (id, caption) -> Scene(card(id).alone, caption) },
            "A loot card to play, a monster to attack and an item to buy.",
        ),
    ),
    Lesson(
        "The numbers on a monster are its health, the lowest roll that hits it and the damage it deals. Any lower roll hits you instead. Keep rolling until one of you is dead. Whoever's turn it is when it dies gets what its last line says, beside the skull.",
        title = "Fighting",
        shows = fighting,
    ),
    Lesson(
        "Using a card marked with a curved arrow turns it sideways until your next turn. One marked with a $ can be used as often as you can pay what it asks, and whatever else your items say happens by itself. " +
            "Turning your character sideways lets you play one more loot card, on anyone's turn.",
        title = "Using cards",
        shows = using,
    ),
    Lesson(
        "Before anything happens, the others may respond to it with a loot card or an item${if (rules[FourSouls.clock] == NO_CLOCK) "" else ", for ${rules[FourSouls.clock]} seconds"}. The last card played happens first, so here Soul Heart is ready before the bomb goes off. " +
            (if (rules[FourSouls.clock] == NO_CLOCK) "" else "Tap Wait! to stop the clock while you think. ") + "You can respond to your own play too: tap Wait! right after it. Tap Let things go to be asked no more.",
        title = "Responding",
        shows = responding,
    ),
    Lesson(
        "Dying costs you an item, a loot card and 1¢, and turns your cards that have a curved arrow sideways. You pick what you lose, but never an item marked Eternal. If it is your turn, it ends. Once the turn is over you are alive again, with all your health.",
        title = "Dying",
        shows = dying,
    ),
    Lesson(
        "Each of these goes to the first player to have what it asks for.",
        title = "Bonus souls",
        shows = listOf("soul_of_gluttony" to "10 loot cards", "soul_of_greed" to "25¢", "soul_of_guppy" to "2 Guppy items").map { (id, caption) -> Scene(card(id).alone, caption) }.captioned("The bonus souls are for having:"),
    ).takeIf { rules[FourSouls.bonusSouls] },
    Lesson("A trinket is a loot card that becomes one of your items. A curse goes to a player, who has it until they die. An event happens as it is turned up."),
    Lesson("You may give coins to anyone at any time: tap their character. So bribe, bargain and break your word, out loud."),
    Lesson("Tap anyone's cards to read them all, or hold any card for a closer look."),
)

private val me = Seat(0)
private val other = Seat(1)

/** So many cells of a picture are as wide as a card, and as high. */
private const val CARD = 4
private const val DIE = CARD / 2

/** A table in the middle of the first of these [players]' turn, each with their [cards], their character first, and with [monsters], [shop] and the [room], if there is one, in the slots. */
internal fun midTurn(players: List<Player>, cards: List<List<Copy>>, monsters: List<Copy>, shop: List<Copy>, piles: Map<Stock, Pile>, room: List<Copy> = emptyList()): Table {
    val inSlots = mapOf(Stock.MONSTERS to monsters, Stock.TREASURE to shop, Stock.ROOMS to room).filterKeys { it in piles }
    val bare = Table(players, emptyList(), piles, slots = inSlots.mapValues { it.value.size }, turn = Turn(me, Phase.ACTION), seed = 1)
    val slots = inSlots.flatMap { (stock, copies) -> copies.mapIndexed { slot, copy -> copy to Spot.Slot(stock, slot) } }
    val theirs = cards.flatMapIndexed { index, copies -> copies.map { it to Spot.With(Seat(index)) } }

    return (slots + theirs).fold(bare) { table, (copy, spot) -> table.placed(copy, spot).second }.settled()
}

/** One of two, with Isaac and [items] on this side of it and Monstro to fight, whose players have these loot cards. */
private fun example(items: List<String> = emptyList(), mine: List<String> = emptyList(), theirs: List<String> = emptyList(), hurt: Int = 0): Table {
    fun copies(ids: List<String>) = ids.map { Copy(card(it)) }
    val rest = mapOf(Stock.LOOT to "a_penny", Stock.TREASURE to "breakfast", Stock.MONSTERS to "fly").mapValues { (_, id) -> Pile(List(CARD) { Copy(card(id), it + 2) }) }

    return midTurn(
        listOf(Player(cents = 3, hand = copies(mine)), Player(cents = 3, hand = copies(theirs))),
        listOf(copies(listOf("isaac", "the_d6") + items), copies(listOf("maggy", "yum_heart"))),
        copies(listOf("monstro")), emptyList(), rest,
    ).with(me.target) { copy(hurt = hurt) }
}

/** As far as it goes until someone has more to choose than what a question asks first, with nobody responding. */
private fun Table.played(): Table = generateSequence(this) { table ->
    FourSouls.onward(table) ?: table.asked?.question?.run { table.after(seat, Action.Answers(options.first())) } ?: table.window?.let { window -> table.after((table.around() - window.okayed).first(), Action.SaysOkay) }
}.last()

/** Isaac about to roll against Monstro. */
private fun Table.attacking(): Table = after(me, Action.Declares(Declaration.ATTACK)).played()

private fun Table.rolling(number: Int): Table = generateSequence(0L) { it + 1 }.map { copy(seed = it).after(me, Action.RollsAttack) }.first { (it.stack.last() as Waiting.Roll).value == number }

private fun Table.item(id: String): Thing = things.first { it.card.id == id }

private val Card.alone: TableView get() = TableView(listOf(lying(PileId(id), listOf(Copy(this).piece), bare(0, 0, CARD, if (kind == Kind.ROOM) CARD / WIDE_PLACE else CARD))))

/** [thing] at a place in a picture, with the health that is left where that is less than it has. */
private fun Table.shown(thing: Thing, column: Int = 0, row: Int = 0): PileView {
    val whose = if (thing.card.kind == Kind.CHARACTER) checkNotNull(thing.at.seat).target else thing.target

    return lying(PileId(thing.card.id), listOf(thing.piece), bare(column * CARD, row * CARD, CARD, CARD))
        .copy(tally = if (thing.hurt > 0) healthOf(whose) else "", sideways = if (thing.isUsed) setOf(0) else emptySet())
}

/** A roll that hits, on Monstro, and one that misses, on whoever rolled it. */
private val fighting: Illustration get() {
    val fight = example().attacking()
    val needed = fight.dice(fight.item("monstro"))

    return Illustration(
        listOf(needed + 1 to "monstro", needed - 1 to "isaac").map { (number, hurt) ->
            val die = lying(PileId("die"), listOf(Die(number)), bare(CARD, DIE / 2, DIE, DIE))

            Scene(TableView(listOf(fight.rolling(number).played().run { shown(item(hurt)) }, die)), if (number >= needed) "A $number hits it" else "A $number hits you")
        },
        "Monstro has 4 health and is hit by a 4 or more. A 5 leaves it 3 health, and a 3 leaves Isaac 1 of 2.",
    )
}

private val using: Illustration get() {
    val ready = example(items = listOf("mr_boom"))
    val used = ready.after(me, Action.Uses(ready.item("mr_boom").number)).played()
    val next = listOf(me, other).fold(used) { table, seat -> table.after(seat, Action.Declares(Declaration.END)).played() }

    return Illustration(
        listOf(ready to "Ready", used to "Used", next to "Your next turn").map { (table, caption) -> Scene(TableView(listOf(table.shown(table.item("mr_boom")))), caption) },
        "Mr. Boom is upright, turns sideways as it is used, and is upright again on its owner's next turn.", inOrder = true,
    )
}

private val responding: Illustration get() {
    val hurt = example(mine = listOf("soul_heart"), theirs = listOf("bomb"), hurt = 1)
    val bombed = hurt.playing(other, "bomb")
    val answered = bombed.playing(me, "soul_heart")
    val top = { table: Table -> TableView(listOf(lying(PileId("stack"), listOf(table.pieceOf(table.stack.last())), bare(0, 0, CARD, CARD)))) }

    return Illustration(
        listOf(Scene(top(bombed), "Bomb! on you"), Scene(top(answered), "You respond"), Scene(answered.played().run { TableView(listOf(shown(item("isaac")))) }, "You live")),
        "Someone plays Bomb! on Isaac, who has 1 health left. Isaac responds with Soul Heart, which prevents that damage, and lives.", inOrder = true,
    )
}

/** With [seat] playing the loot card [id] on [me]. */
private fun Table.playing(seat: Seat, id: String): Table = after(seat, Action.Plays(this[seat].hand.first { it.card.id == id })).after(seat, Action.Answers(me.target))

private val dying: Illustration get() {
    val before = example(items = listOf("mr_boom"), mine = listOf("a_nickel", "two_cents"), theirs = listOf("bomb"), hurt = 1).copy(turn = Turn(other, Phase.ACTION))
    val after = before.playing(other, "bomb").played()

    return Illustration(
        listOf(before to "Before", after to "After").map { (table, caption) -> Scene(table.mine(), "$caption: ${table[me].cents}¢") },
        "Isaac dies with two items, two loot cards and 3¢. That leaves an item, a loot card and 2¢, with Isaac and that item turned sideways.", inOrder = true,
    )
}

/** All that is mine: my character and items over my loot cards. */
private fun Table.mine(): TableView = TableView(
    things(me).mapIndexed { column, thing -> shown(thing, column) } +
        this[me].hand.mapIndexed { column, copy -> lying(PileId("loot $column"), listOf(copy.piece), bare(column * CARD, CARD, CARD, CARD)) },
)
