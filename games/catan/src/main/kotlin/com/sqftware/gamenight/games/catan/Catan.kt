package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** Catan, 5th edition: [Settling] on one island. The first to 10 points wins. */
object Catan : Settling() {
    const val RANDOM = 0
    const val BEGINNER = 1
    const val RANDOM_NUMBERS = 2

    val board = RuleOption.Pick("catan.board", "Board", listOf(RANDOM, BEGINNER, RANDOM_NUMBERS), RANDOM, words = mapOf(RANDOM to "Random", BEGINNER to "Beginner", RANDOM_NUMBERS to "Random numbers"))

    override val name = "Catan"
    override val options = listOf(board, friendly, allBuild)
    override val inPlay = MidGame(600, deal = 3)
    override val wire = 160

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun scenario(rules: Rules) = Scenario.CATAN

    override fun island(players: Int, rules: Rules, random: Random) = laid(players, rules, random)

    /** The one island as the [board] its host picked has it. */
    internal fun laid(players: Int, rules: Rules, random: Random) = Box.of(players).layout.run { if (rules[board] == BEGINNER) first else dealt(random, shuffled = rules[board] == RANDOM_NUMBERS) }

    /** With 5 players, a color drawn at random sits out a first game. */
    override fun colors(players: Int, rules: Rules, random: Random) = if (rules[board] == BEGINNER && players == 5) COLORS - COLORS.random(random) else super.colors(players, rules, random)

    override fun start(players: Int, rules: Rules, seed: Long) = super.start(players, rules, seed).run { if (rules[board] == BEGINNER) withStarts() else this }

    /** With the rulebook's settlements and roads of each color, and the starting cards of the second settlement. Of 6 colors, one left out keeps its settlements there. */
    private fun CatanState.withStarts(): CatanState {
        val starts = box.layout.starts
        val idle = if (box == Box.EXTENDED) (starts - colors.toSet()).values.flatten() else emptyList()

        return seats.fold(copy(buildings = idle.associate { it.first to Building(null) })) { state, seat ->
            val its = starts.getValue(color(seat))

            state.copy(buildings = state.buildings + its.associate { it.first to Building(seat) }, routes = state.routes + its.associate { it.second to Laid(seat, Build.ROAD) }).holding(seat, island.yields(its.last().first))
        }
    }
}
