package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.seats
import kotlin.random.Random

/** Catan: Cities & Knights, 5th edition: [Settling] on one island, whose cities make goods, learn and are held by knights against barbarians. The first to 13 points wins. */
object CitiesKnights : Settling() {
    override val name = "Catan: Cities & Knights"
    override val options = listOf(Catan.board, allBuild)
    override val inPlay = MidGame(500, deal = 29)
    override val wire = 170

    override fun howToPlay(rules: Rules) = lessons(rules)

    override val tallies get() = arrayOf(
        count<CatanState>("Progress cards played") { seat -> this.seat == seat && (move as? Move.Play)?.to == Piles.played(seat) },
        count("Improvements built") { seat -> after.realm.levels[seat.index] != before.realm.levels[seat.index] },
        count("Times Defender of Catan") { seat -> after.realm.laid[seat.index].count(Print.DEFENDER::equals) > before.realm.laid[seat.index].count(Print.DEFENDER::equals) },
    )

    override fun showsAtOnce(move: Move, view: TableView) = super.showsAtOnce(move, view) && (move !is Move.Play || !isTold(move, view))

    /** Only the host shows what a knight does, which is no longer active once it has, what comes to lie beside where it is put, and a card that goes from hand to hand or back to its stack. */
    private fun isTold(move: Move.Play, view: TableView) =
        Piles.isCorner(move.from) || Piles.isHand(move.from) && Piles.isHand(move.to) || Area.entries.any { move.to == Piles.deck(it) } ||
            view.pile(move.from)?.pieces?.getOrNull(move.positions.first())?.let(::liesBeside) == true

    override fun scenario(rules: Rules) = Scenario.KNIGHTS

    /** Its own book has a map for a first game, but only of the smaller island. */
    override fun island(players: Int, rules: Rules, random: Random) = Box.of(players).let { box ->
        when (rules[Catan.board]) {
            Catan.BEGINNER -> if (box == Box.BASE) box.layout.printed("h6 m2 h5 f3 m9 d f10 f8 g4 h11 p3 g8 p10 g5 m6 p4 g9 p12 f11", listOf(BRICK, ORE, LUMBER, GRAIN, null, null, null, WOOL, null)) else box.layout.first
            else -> box.layout.dealt(random, shuffled = rules[Catan.board] == Catan.RANDOM_NUMBERS)
        }
    }

    override fun start(players: Int, rules: Rules, seed: Long) = super.start(players, rules, seed).run {
        val random = Random(this.seed)

        copy(
            seed = random.nextLong(),
            own = Realm(
                levels = seats(players).map { Area.entries.associateWith { 0 } },
                decks = Area.entries.associateWith { it.cards.shuffled(random) },
                laid = seats(players).map { emptyList() },
            ),
        )
    }
}
