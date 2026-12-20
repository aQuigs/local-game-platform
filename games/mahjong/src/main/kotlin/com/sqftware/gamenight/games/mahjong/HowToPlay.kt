package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules) = listOf(
    Lesson("Be the first to collect four sets and a pair."),
    Lesson("A set is a chow, a pung or a kong. The tiles of a chow have to be of one suit.", title = "Sets", shows = sets),
    Lesson(
        "You win with four sets and a pair. You also win with seven pairs, or with thirteen orphans: one of each wind and dragon, one of each 1 and 9, and one more of any of those. " +
            if (rules[Mahjong.leastOption] == 0) "Any of these wins, however few faan it has." else "Your hand also needs at least ${rules[Mahjong.leastOption]} faan to win.",
        title = "A winning hand",
        shows = winning,
    ),
    Lesson(
        "Build the wall, and take ${Mahjong.DEALT} tiles each. On your turn, draw a tile from the wall and discard one, which you can drag to the middle of the table. " +
            if (rules[Mahjong.flowersOption]) "Flowers are a bonus. Lay yours in front of you, and new tiles replace them." else "There are no flowers.",
        title = "Your turn",
    ),
    Lesson(
        "When someone discards a tile you need, call it: Pung or Kong if it makes one, whoever's turn it is, or Chow if you're next. Lay the set face up, and discard. Mahjong, to win, goes before a pung, and a pung before a chow. " +
            "A kong counts as three tiles, so draw another. If someone adds a fourth tile to a pung and you could win with it, you can call it.",
        title = "Calling a tile",
    ),
    Lesson(
        "A hand is worth faan for what it has, as listed above. Only the winner is paid, and more faan pay more, from ${POINTS.first()} point to ${POINTS.last()}. " +
            "Whoever discarded the winning tile pays double. If you drew it yourself, everyone does.",
        title = "Scoring",
    ),
    Lesson(
        "The dealer is East. " + (if (rules[Mahjong.staysOption]) "They deal again if they win, or nobody does. Otherwise the" else "After every hand, the") + " next player deals. " +
            if (rules[Mahjong.roundsOption] == 1) "Once everyone has been East, the game is over." else "The game is over once everyone has been East ${rules[Mahjong.roundsOption]} times: the rounds of East, South, West and North.",
        title = "Dealing",
    ),
)

private val sets get() = Illustration(
    listOf(
        "b2 b3 b4" to "A chow: three in a row of one suit",
        "o5 o5 o5" to "A pung: three of a kind",
        "d2 d2 d2 d2" to "A kong: four of a kind",
    ).map { (set, says) -> Scene(laid(tiles(set), kind = PieceKind.MAHJONG_TILE), says) },
    "A chow is three in a row of one suit, like 2, 3 and 4 of bamboo. A pung is three of a kind, like three 5s of circles. A kong is four of a kind, like four green dragons.",
)

/** All one suit and honors, which has the faan to win under any house rule. Each tile has two columns and two rows. */
private val winning: Illustration get() {
    val hand = Hand(tiles("o1 o2 o3 o4 o5 o6 o7 o7 o7 w1 w1 w1 d1 d1"), laid = emptyList(), flowers = null, ownWind = 1, roundWind = 1, isSelfDrawn = false)
    val piles = checkNotNull(hand.sets).mapIndexed { index, set ->
        val place = PilePlace.Cell(index % ABREAST * (SET_COLUMNS + 1), index / ABREAST * 2, Shade.BARE, columns = set.size * 2, rows = 2)

        PileView(PileId("set$index"), "", PileLayout.SPREAD, set, place, kind = PieceKind.MAHJONG_TILE)
    }

    return Illustration(
        listOf(Scene(TableView(piles))),
        "A winning hand: 1, 2 and 3 of circles, 4, 5 and 6 of circles, three 7s of circles, three east winds, and a pair of red dragons.",
    )
}

private const val ABREAST = 3
private const val SET_COLUMNS = 6
