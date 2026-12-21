package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.count
import kotlin.random.Random

/** Catan: Cities & Knights: one island whose cities make goods, learn and are held by knights against barbarians. The first to 13 points wins. */
internal object CitiesKnights : Expansion("Cities & Knights") {
    override fun howToPlay(rules: Rules) = lessons(rules)

    override val tallies = listOf<Stat<CatanState>>(
        count("Progress cards played") { seat -> this.seat == seat && (move as? Move.Play)?.to == Piles.played(seat) },
        count("Improvements built") { seat -> after.levels(seat) != before.levels(seat) },
        count("Times Defender of Catan") { seat -> after.defenders(seat) > before.defenders(seat) },
    )

    private fun CatanState.levels(seat: Seat) = (own as? Realm)?.levels?.get(seat.index)

    private fun CatanState.defenders(seat: Seat) = (own as? Realm)?.laid?.get(seat.index).orEmpty().count(Print.DEFENDER::equals)

    override fun scenario(rules: Rules) = Scenario.KNIGHTS

    /** Its own book has a map for a first game, but only of the smaller island. */
    override fun island(players: Int, rules: Rules, random: Random) =
        if (Box.of(players) == Box.BASE && rules[Catan.board] == Catan.BEGINNER) {
            Box.BASE.layout.printed("h6 m2 h5 f3 m9 d f10 f8 g4 h11 p3 g8 p10 g5 m6 p4 g9 p12 f11", listOf(BRICK, ORE, LUMBER, GRAIN, null, null, null, WOOL, null))
        } else {
            Alone.island(players, rules, random)
        }

    override fun begun(state: CatanState, rules: Rules): CatanState {
        val random = Random(state.seed)

        return state.copy(
            seed = random.nextLong(),
            own = Realm(
                levels = state.colors.map { Area.entries.associateWith { 0 } },
                decks = Area.entries.associateWith { it.cards.shuffled(random) },
                laid = state.seats.map { emptyList() },
            ),
        )
    }
}
