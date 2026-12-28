package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Be the first to reach Level ${Table.WINNING}. Everyone starts at Level 1, and goes up a level for each monster they kill, or two for the largest. Some cards give you a level too, but only killing a monster, or the Divine Intervention card, gets you to Level ${Table.WINNING}." +
            if (rules[Munchkin.sharesWins]) " Whoever helped with that last fight wins along with you." else "",
    ),
    Lesson("Everyone picks a sex, is dealt $DEALT Door and $DEALT Treasure cards, and may lay down what they can use of them. Then you roll the die for who goes first."),
    Lesson(
        "You start your turn by ${if (rules[Munchkin.listens]) "drawing a face-down Door card, then " else ""}turning up the top Door card, for everyone to see. A monster has to be fought at once, and a curse strikes you at once. " +
            "If it was no monster, you may look for trouble and fight one from your hand. Otherwise you loot the room, which is to draw a face-down ${if (rules[Munchkin.listens]) "Treasure" else "Door"} card.",
        title = "Your turn",
        shows = Illustration(
            listOf(Card.POTTED_PLANT to "You fight it", Card.CHANGE_SEX to "It strikes you", Card.ELF to "It's yours to keep").map { (card, caption) -> Scene(alone(card), caption) },
            "You fight a monster such as the Potted Plant, a curse such as Change Sex strikes you, and any other card, such as an Elf, goes to your hand.",
        ),
    ),
    Lesson(
        "You need more than the monster to win: your Level and the bonuses of the items you use, against the monster's Level. Only a Warrior wins a tie. You get the Treasures that the foot of its card promises, face down if you fought alone.",
        title = "Fighting",
        shows = fighting,
    ),
    Lesson(
        "Anyone may play cards on your fight, to help you or to hurt you. A potion helps the side that it is put on, and a card with a bonus for the monster goes on the monster. " + responding(rules),
        title = "Meddling",
        shows = meddling,
    ),
    Lesson(
        "When you can't win alone, ask for help. One other player can join you and add their Level and bonuses. Before you accept, they say which of the Treasures they want for it. A helper goes up no level, unless they are an Elf.",
        title = "Asking for help",
    ),
    Lesson(
        "If you still can't win, run away. Roll a die for each monster: only a $ESCAPES or more gets you away. If a monster catches you, its Bad Stuff happens to you. Death costs you all you have but your Level, race, class and curses. The others take a card each from it, and you go on with a new hand.",
        title = "Running away",
        shows = running,
    ),
    Lesson(
        "On your turn outside a fight, lay down what you have to make use of it. You can use one Headgear, one Armor, one Footgear and as many weapons as you have hands, which is two. You can carry more, but only one that says Big. What lies sideways is only carried, as is what your race, class or sex can't use.",
        title = "Items",
        shows = items,
    ),
    Lesson("You can have one race and one class. Lay down another on your turn to change it, or drop it at any time. Without a race you are a Human. What each can do is on its card."),
    Lesson("You can play a curse on anyone, at any time. Put it on them.", title = "Curses", shows = cursing),
    Lesson("On your turn outside a fight, you can sell items for ${LEVEL_PRICE.grouped} Gold Pieces or more in all to go up a level, but not to Level ${Table.WINNING}. You can trade items on the table with anyone who isn't in a fight, whenever you like."),
    Lesson("You end your turn with no more than 5 cards in your hand, or 6 if you are a Dwarf. The rest go to whoever has the lowest Level, or to the discards if that is you."),
    Lesson("Hold any card for a closer look. Tap anyone's cards to read them all."),
)

private fun responding(rules: Rules) = when (val seconds = rules[Munchkin.clock]) {
    NO_CLOCK -> "Once you are winning, say Kill it! You have won once everyone else says OK."
    else -> "Once you are winning, say Kill it! The others then have $seconds seconds to play something, or longer if one of them says Wait!"
}

// Pictures

private val me = Seat(0)
private val other = Seat(1)

private fun alone(vararg cards: Card): TableView = laid(cards.map { Copy(it).piece }, deck = Deck.DUNGEON_DOORS)

/** Mine at Level 3, with one more player at the table who has [theirs] in hand. */
private fun example(mine: List<Card> = emptyList(), hand: List<Card> = emptyList(), theirs: List<Card> = emptyList()): Table {
    fun copies(cards: List<Card>) = cards.map { Copy(it) }
    val players = listOf(Player(level = 3, sex = Trait.MALE, hand = copies(hand), laid = copies(mine).map { Laid(it) }), Player(sex = Trait.FEMALE, hand = copies(theirs)))
    val held = players.flatMap { it.cards }.toSet()
    val (doors, treasures) = listOf(true, false).map { Stock(Card.deck(areDoors = it) - held) }

    return Table(players, doors, treasures, Turn(me), seed = 1)
}

/** As far as it goes until someone has more to do than to answer a question, which they do as mildly as they can. */
private fun Table.settled(): Table = generateSequence(this) { table -> Munchkin.onward(table) ?: table.asked?.question?.run { table.after(silence ?: asks.entries.first().let { (seat, ask) -> Answer(seat, ask.options.first()) }) } }.last()

private fun Table.done(deed: Deed): Table = does(deed).settled()

/** My fight with [monster], which was behind the door. */
private fun Table.against(monster: Card): Table = Copy(monster).let { copy(doors = Stock(doors.deck - it + it)) }.done(Deed.KicksDoor(me))

private val SWORD_AND_HELM = listOf(Card.HELM_OF_COURAGE, Card.SNEAKY_BASTARD_SWORD)

/** What each side has come to, under the monster and over what was played. One card alone is no fan, which would have all the room under it. */
private fun Table.battlefield(): TableView = TableView(battle(checkNotNull(fight)).filter { it.pieces.isNotEmpty() }.map { if (it.pieces.size == 1) it.copy(layout = PileLayout.STACK) else it }, deck = Deck.DUNGEON_DOORS).run { part(piles.map { it.id }.toSet()) }

private fun Table.score() = checkNotNull(fight).let { "${ours(it)} to ${theirs(it)}" }

private val fighting: Illustration get() {
    val armed = example(SWORD_AND_HELM)
    // As large as the monsters beside them
    val arms = armed[me].laid.mapIndexed { index, laid -> lying(PileId("item $index"), listOf(laid.copy.piece), bare(FOE * index, 0, FOE, FOE)) }
    val (won, lost) = listOf(Card.HARPIES, Card.SHRIEKING_GEEK).map(armed::against)

    return Illustration(
        listOf(Scene(TableView(arms, deck = Deck.DUNGEON_DOORS), "Level 3, +1 and +2"), Scene(won.battlefield(), "${won.score()}: you win"), Scene(lost.battlefield(), "${lost.score()}: you don't")),
        "At Level 3, with a helmet for 1 and a sword for 2, you come to 6. That kills the Harpies, at Level 4, but not the Shrieking Geek, at Level 6.",
    )
}

private val meddling: Illustration get() {
    val winning = example(SWORD_AND_HELM, hand = listOf(Card.MAGIC_MISSILE), theirs = listOf(Card.ENRAGED)).against(Card.HARPIES)
    val foe = checkNotNull(winning.fight).foes.single().number
    val losing = winning.done(Deed.Plays(other, Copy(Card.ENRAGED), Aim.OfFoe(foe)))
    val again = losing.done(Deed.Plays(me, Copy(Card.MAGIC_MISSILE), Aim.OfSide(isAgainst = false)))

    return Illustration(
        listOf(winning to "You're winning", losing to "They enrage it", again to "You fire a missile").map { (table, caption) -> Scene(table.battlefield(), caption) },
        "You are winning, ${winning.score()}. Someone plays Enraged on the monster, which makes it ${losing.score()}. You play a Magic Missile on your own side, and win, ${again.score()}.", inOrder = true,
    )
}

private val running: Illustration get() =
    listOf(ESCAPES - 1 to "${ESCAPES - 1} or less: it catches you", ESCAPES to "$ESCAPES or more: you get away").let { rolls ->
        Illustration(rolls.map { (face, caption) -> Scene(laid(listOf(Die(face)), kind = PieceKind.DIE), caption) }, "On a ${rolls.joinToString(", and on a ") { it.second }}.")
    }

/** What lies before me, as everyone sees it. */
private fun Table.mine(): TableView = TableView(listOf(inFrontOf(me)), deck = Deck.DUNGEON_DOORS)

private val items: Illustration get() {
    val dressed = example(listOf(Card.HELM_OF_COURAGE, Card.SLIMY_ARMOR, Card.BOOTS_OF_BUTT_KICKING, Card.SNEAKY_BASTARD_SWORD, Card.BUCKLER_OF_SWASHING))
    val carrying = example(listOf(Card.SNEAKY_BASTARD_SWORD, Card.BUCKLER_OF_SWASHING), hand = listOf(Card.RAT_ON_A_STICK)).done(Deed.Lays(me, Copy(Card.RAT_ON_A_STICK)))

    return Illustration(
        listOf(Scene(dressed.mine(), "All in use"), Scene(carrying.mine(), "No hand left for the rat")),
        "A helmet, an armor, boots, a sword and a shield can all be used at once. With a sword and a shield, a Rat on a Stick is only carried, since it takes a third hand.",
    )
}

private val cursing: Illustration get() {
    val before = example(SWORD_AND_HELM, theirs = listOf(Card.LOSE_HEADGEAR))
    val after = before.done(Deed.Plays(other, Copy(Card.LOSE_HEADGEAR), Aim.OfPlayer(me)))

    return Illustration(
        listOf(Scene(before.mine(), "Before"), Scene(alone(Card.LOSE_HEADGEAR), "Someone curses you"), Scene(after.mine(), "After")),
        "Someone plays a curse on you that takes the headgear you are wearing, so you lose your helmet and keep your sword.", inOrder = true,
    )
}
