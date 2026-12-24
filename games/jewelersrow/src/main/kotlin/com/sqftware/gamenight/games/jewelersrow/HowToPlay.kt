package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.games.jewelersrow.JewelersRow.ENOUGH_FOR_TWO
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.MOST_GEMS
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.MOST_RESERVED
import com.sqftware.gamenight.games.jewelersrow.JewelersRow.targetOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

private val example = Shop.STALL.jewels.first { it.gem == Gem.LAPIS && it.points == 1 }

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Buy jewelry with gems. Each piece you buy makes the next ones cheaper, and the dearer ones are worth points. Whoever has the most points wins."),
    Lesson(
        "On your turn, do one of three things: take gems, reserve a card or buy one. To take gems, tap them one at a time and then Done. You can take two alike only while there are at least $ENOUGH_FOR_TWO of that gem.",
        title = "Take gems",
        shows = listOf(
            Scene(gems(Gem.GARNET, Gem.JADE, Gem.PEARL), "Three different gems,"),
            Scene(gems(Gem.LAPIS, Gem.LAPIS), "or two alike."),
        ).captioned(),
    ),
    Lesson("You can keep $MOST_GEMS gems, seals included. With more than that after you've done your part of the turn, tap the ones to give back."),
    Lesson(
        "Tap a card and then Buy to pay what is along its foot. The gem in its corner is yours for good: from then on, it takes one of that gem off the price of every card.",
        title = "Buy a card",
        shows = Illustration(
            listOf(Scene(laid(listOf(example.piece)), "The card"), Scene(gems(*example.price.flatMap { (gem, count) -> List(count) { gem } }.toTypedArray()), "What it costs")),
            "The ${example.name} is worth ${points(example.points)}. It costs ${example.price.words}, and then counts as 1 ${example.gem.word} each time you buy.",
        ),
    ),
    Lesson(
        "Tap a card and then Reserve to keep it for yourself and buy it later. You can also tap a deck to reserve its top card without seeing it first. You get a seal with it, if there is one left, which pays for any one gem. You can have $MOST_RESERVED cards reserved at a time.",
        title = "Reserve a card",
        shows = Illustration(listOf(Scene(gems(Gem.SEAL))), "The guild's seal."),
    ),
    Lesson(
        "At the end of your turn, a patron comes to you if you've bought enough cards with the gems they like. The gems you hold don't count. Each patron is worth ${points(PATRON_POINTS)} and stays. Only one comes in a turn, so if more would, pick one.",
        title = "Patrons",
        shows = Illustration(listOf(Scene(laid(listOf(Patron.CAPTAIN.token), kind = PieceKind.TOKEN))), "${Patron.CAPTAIN.title.replaceFirstChar(Char::titlecase)} likes ${Patron.CAPTAIN.likes.words}."),
    ),
    Lesson("Once someone has ${rules[targetOption]} points, everyone plays until they've had as many turns. Between players with the same points, whoever bought fewer cards is ahead.", title = "The end"),
)

private fun gems(vararg gems: Gem) = laid(gems.map<Gem, Piece> { it.token }, kind = PieceKind.TOKEN)
