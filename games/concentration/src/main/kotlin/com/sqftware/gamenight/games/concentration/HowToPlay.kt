package com.sqftware.gamenight.games.concentration

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.concentration.Concentration.goAgain
import com.sqftware.gamenight.games.concentration.Concentration.jokers
import com.sqftware.gamenight.games.concentration.Concentration.sameColor
import com.sqftware.gamenight.games.concentration.Concentration.spot
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Find the most pairs. The game ends once every pair is taken. Alone, find them all with as few misses as you can."),
    Lesson("Every card lies face down. On your turn, turn up any card, then another, for everyone to see.", title = "Your turn"),
    Lesson(
        "If your two cards are the same rank${if (rules[sameColor]) " and color, like the 7 of hearts and the 7 of diamonds" else ""}, they're a pair${if (rules[jokers]) ", and so are the two jokers" else ""}. Take them" +
            if (rules[goAgain]) ", and go again." else ". Then it's the next player's turn.",
        title = "A pair",
        shows = turned("7H KC 7D", rules, "The 7 of hearts and the 7 of diamonds are taken."),
    ),
    Lesson(
        "If your two cards aren't a pair, everyone gets a good look before they're turned back face down right where they lay, so remember them! Then it's the next player's turn.",
        title = "A miss",
        shows = if (rules[sameColor]) turned("7H KC 7S", rules, "The 7 of hearts and the 7 of spades are turned back.") else turned("7H KC 4S", rules, "The 7 of hearts and the 4 of spades are turned back."),
    ),
)

/** What comes of turning up the first and the last of these [three]. */
private fun turned(three: String, rules: Rules, described: String): Illustration {
    fun ConcentrationState.making(move: Move) = Concentration.choices(this, turn).single { it.move == move }.effect(move)

    fun ConcentrationState.shown(): TableView {
        val view = Concentration.view(this, turn)
        val columns = view.piles.mapNotNull { (it.place as? PilePlace.Cell)?.column }

        return view.part(columns.min()..columns.max(), rows = 0..0)
    }

    val up = listOf(0, 2).fold(Concentration.laidOut(cards(three), players = 2, rules)) { state, at -> state.making(Move.Flip(spot(at), spot(at))) }
    val after = if (up.isPair) up.making(Move.Take(spot(0), Concentration.taken)) else Concentration.onward(up)

    return Illustration(listOf(Scene(up.shown(), next = after?.shown())), described)
}
