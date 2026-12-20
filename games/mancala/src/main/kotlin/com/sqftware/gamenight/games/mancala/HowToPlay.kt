package com.sqftware.gamenight.games.mancala

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules) = listOf(
    Lesson("Get the most stones into your store. The six pits down the left are yours, or along the bottom of a wide screen, and your store is at the end of them. Every pit starts with ${rules[Mancala.stonesOption]} stones."),
    Lesson(
        "On your turn, tap one of your pits to scoop up its stones. They drop one at a time down your side, into your store and up the other side, but never into the other player's store. If the last one lands in your store, go again.",
        title = "Your turn",
        shows = intoTheStore(rules),
    ),
    if (rules[Mancala.avalancheOption]) Lesson(
        "If the last stone lands in a pit with stones in it, on either side, you scoop them all up and keep going from there. Your turn ends when it lands in an empty pit. Nothing is captured.",
        title = "Landing on stones",
        shows = avalanche,
    ) else Lesson(
        "If the last stone lands in an empty pit of yours, and there are stones across from it, you capture those and your own. Tap them to put them in your store.",
        title = "Capturing",
        shows = capture,
    ),
    Lesson("The game ends when either player's pits are all empty. The other player puts what is left in their own store."),
)

private val you = Seat(0)

/** From the pit that is as far from the store as there are stones in it. */
private fun intoTheStore(rules: Rules): Illustration {
    val stones = rules[Mancala.stonesOption]
    val start = Mancala.start(players = 2, rules, seed = 1).copy(turn = you)
    val from = store(you) - stones

    return Illustration(
        listOf(start.scooping(from, "Scoop $stones"), Scene(start.scooped(from).landed.seen, "Go again")),
        "You scoop up the $stones stones of a pit, and one drops into each of the next $stones places. The last of those is your store, so you go again.",
        inOrder = true,
    )
}

private val capture: Illustration get() {
    val start = few(third = 0)
    val landed = start.scooped(0).landed
    val taken = Mancala.choices(landed, you).first().run { effect(move) }

    return Illustration(
        listOf(start.scooping(0, "Scoop 2"), Scene(landed.seen, "The last stone"), Scene(taken.seen, "Take both")),
        "You scoop up two stones, and the last one lands in an empty pit of yours. The pit across from it has five stones, so all six go into your store.",
        inOrder = true,
    )
}

private val avalanche: Illustration get() {
    val start = few(third = 3).copy(avalanche = true)
    val landed = start.scooped(0).landed

    return Illustration(
        listOf(start.scooping(0, "Scoop 2"), landed.scooping(checkNotNull(landed.last), "Scoop again"), Scene(landed.scooped(checkNotNull(landed.last)).landed.seen, "Go again")),
        "You scoop up two stones, and the last one lands on three others. You scoop up all four and go on from there, and the last one lands in your store.",
        inOrder = true,
    )
}

/** Some way into a game, with so many stones in your [third] pit. */
private fun few(third: Int) = MancalaState(listOf(2, 1, third, 3, 0, 1, 4, 1, 3, 0, 5, 2, 1, 3).map { count -> List(count) { Orb(Mancala.colors[it]) } }, you)

private fun MancalaState.scooped(pit: Int) = if (keepsGoing) checkNotNull(Mancala.onward(this)) else Mancala.choices(this, you).first { (it.move as Move.Take).from == pile(pit) }.run { effect(move) }

/** Once the last of the stones in hand has dropped. */
private val MancalaState.landed get() = generateSequence(this, Mancala::onward).first { it.hand.isEmpty() }

/** The pit that is scooped up is ringed, and each place where one of its stones drops has a dot. */
private fun MancalaState.scooping(pit: Int, caption: String): Scene {
    val scooped = scooped(pit)
    val sown = holes.indices.filter { scooped.landed.holes[it].size > scooped.holes[it].size }

    return Scene(seen, caption, goes = sown.map(::pile).toSet(), takes = setOf(pile(pit)))
}

private val MancalaState.seen get() = Mancala.view(this, you).run { TableView(piles.filter { it.place is PilePlace.Cell }) }
