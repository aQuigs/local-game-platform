package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val level = rules[DarkTower.level]
    val mode = rules.pegasusMode

    return listOfNotNull(
        Lesson(
            if (level == DarkTower.SHORT) "You're home with all three keys, and a Scout, a Healer, a Beast and a Sword. Be the first to solve the Riddle of the Keys and defeat the 16 Brigands in the Dark Tower."
            else "Travel through the three foreign kingdoms and find a key in each. Then be the first to get home, solve the Riddle of the Keys and defeat the Brigands in the Dark Tower, ${DarkTower.garrisons[level]?.run { "$first to $last" } ?: "17 to 64"} of them.",
        ),
        Lesson(
            "You travel from kingdom to kingdom, always to your right. The first of them has the Brass Key, the next the Silver Key, and the last the Gold Key. " +
                "Once you have the key of the kingdom you're in, its Frontier takes you to the next one. You can't go back.",
            title = "The kingdoms",
            shows = route,
        ).takeIf { level != DarkTower.SHORT },
        Lesson(
            "On your turn, step to a space that touches yours, or stay, and press the key that names it." +
                (if (mode.isKept) " Or fly with Pegasus, who is always yours," else " Or fly once with Pegasus, if you've found it,") +
                " anywhere in the kingdom you're in${if (mode.isOverFrontiers && level != DarkTower.SHORT) ", or to a building in the next once you have this one's key" else ""}." +
                " The tower shows what happens." + if (rules[DarkTower.isFast]) " It's quick about it." else "",
            title = "Your turn",
            shows = steps,
        ),
        Lesson("Each turn your band eats one food for every 15 warriors. Without enough, a warrior dies. A warrior carries 6 gold, and a Beast 50 more."),
        Lesson(
            "In a Tomb or a Ruin, you fight Brigands for treasure, unless you find it with no fight, or find nothing. There's always gold, and maybe ${if (level == DarkTower.SHORT) "" else "the key of that kingdom, "}a Sword, Pegasus, or the Wizard, who robs another player for you.",
            title = "The buildings",
            shows = buildings,
        ),
        Lesson("In the Bazaar, buy one kind of thing, if you like. Haggling may bring the price down or close the Bazaar, and asking for more than you can pay for closes it."),
        Lesson("In a Sanctuary or your Citadel, you get warriors, gold or food if you're nearly out. At your own Citadel with all three keys, up to 24 warriors are doubled, but not twice in a row."),
        Lesson(
            "On a space with no building, press Move. You may be safe, or meet Brigands, plague or the Dragon, or get lost and go back. A Healer cures plague, a Scout finds the way and gives you another turn, and a Sword slays the Dragon and wins its hoard. " +
                "If the Dragon robs you, you put it on a space that nobody can enter until it attacks again.",
            title = "The other spaces",
        ),
        Lesson(
            "In a battle you win a round and halve the Brigands, or lose it and a warrior. More warriors win more often. Retreat costs a warrior, and the battle ends by itself when you have two or fewer. Alone, you fight on to the last warrior, and lose when that one dies.",
            title = "Battles",
        ),
        Lesson("At the Dark Tower, say which key goes first and which second. If you're wrong, your turn is over, so keep the answer to yourself."),
    )
}

private val you = Seat(0)

/** The turn of a player alone, from Arisilon, whose band is [at] that space. */
private fun turn(at: Space) = DarkTower.start(players = 1, Rules.DEFAULT, seed = 1).with(World(mapOf(you to Band(Kingdom.ARISILON, at)))).copy(phase = Phase.Stepping(at))

private val route: Illustration get() {
    val home = turn(Realm.space(Place.CITADEL, Kingdom.ARISILON)).copy(phase = Phase.Choosing).seenBy(you)
    val keys = Key.entries.map { pile(PileId(it.title), it.title, listOf(it.token), Realm.space(Place.TOMB, Kingdom.ARISILON.after(it.ordinal + 1)).center.standing()) }

    return Illustration(
        listOf(Scene(TableView(home.piles.filter { it.id != den } + keys, board = home.board))),
        "Your warrior starts at the Citadel nearest to you. The Brass Key is in the kingdom to the right, the Silver Key in the one across from yours, and the Gold Key in the one to the left. From there you come home.",
    )
}

private val steps: Illustration get() {
    val state = turn(Realm.space("a15"))

    return Illustration(
        listOf(Scene(state.seenBy(you), goes = (state.inReach(you) - state.band.at).map { it.pile }.toSet())),
        "A warrior in the middle of a kingdom can step to any of the spaces around it, the Bazaar and the Ruin among them.",
    )
}

private val buildings get() = Illustration(
    listOf(Place.TOMB, Place.RUIN, Place.BAZAAR, Place.SANCTUARY).map { place ->
        val space = Realm.space(place, Kingdom.ARISILON)
        val cell = space.center.around()
        val spot = PileView(space.pile, space.title, PileLayout.STACK, emptyList(), cell, kind = PieceKind.TOKEN)

        Scene(TableView(listOf(spot), board = PrintedBoard.DARKTOWER).part(cell.column - 12..cell.column + 21, cell.row - 8..cell.row + 17), place.key)
    },
    "Each kingdom has a Tomb, which is a low square building, a Ruin with broken walls, a long Bazaar, and a Sanctuary with a round end.",
)
