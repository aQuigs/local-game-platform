package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stat
import kotlin.random.Random

/** Whether [option] is on, where it is offered. */
internal fun Rules.has(option: RuleOption.Switch) = this[option] && option.onlyWith(this)

/** In the order they came out, by which a phone keeps the one picked, so another goes at the end. */
internal val EXPANSIONS = listOf(Alone, Seafarers, CitiesKnights, TradersBarbarians, ExplorersPirates)

/** What Catan is played with, one at a time: what its box has [scenario]s and maps for. What goes on in one of those is its [Own]. */
internal sealed class Expansion(val title: String) {
    /** The house rules that nothing else has. */
    open val options: List<RuleOption<*>> get() = emptyList()

    /** Whether the variants go with it, Catan for Two among them, which are for what it may not have. */
    open val hasVariants: Boolean get() = true

    /** How many moves into a game played at random How to play shows it. */
    open val shownAfter: Int get() = 700

    /** What there is to say of a game that comes to nothing without it. */
    open val tallies: List<Stat<CatanState>> get() = emptyList()

    abstract fun scenario(rules: Rules): Scenario

    abstract fun howToPlay(rules: Rules): List<Lesson>

    open fun island(players: Int, rules: Rules, random: Random): Island = scenario(rules).waters(players).dealt(random, isVaried = false)

    /** The color of each seat, and then those that nobody plays. */
    open fun colors(players: Int, rules: Rules, random: Random): List<Color> = COLORS.takeLast(players)

    /** With what only it lays out before play. */
    open fun begun(state: CatanState, rules: Rules): CatanState = scenario(rules).waters(state.colors.size).begun(state)
}

/** One whose book has several [scenarios], of which a house rule picks one. */
internal sealed class Book(title: String, key: String, val scenarios: List<Scenario>) : Expansion(title) {
    val scenario = RuleOption.Pick(
        "$key.scenario", "$title scenario", scenarios.map { it.number }, scenarios.first().number, words = scenarios.associate { it.number to it.title },
        most = scenarios.mapNotNull { each -> each.most?.let { each.number to it } }.toMap(), least = scenarios.mapNotNull { each -> each.least?.let { each.number to it } }.toMap(),
        onlyWith = { Catan.expansion(it) == this },
    )

    override val options: List<RuleOption<*>> get() = listOf(scenario)

    override fun scenario(rules: Rules) = scenarios.single { it.number == rules[scenario] }
}

/** The island by itself. */
internal object Alone : Expansion("None") {
    override fun scenario(rules: Rules) = Scenario.CATAN

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun island(players: Int, rules: Rules, random: Random) =
        Box.of(players).layout.run { if (rules[Catan.board] == Catan.BEGINNER) first else dealt(random, shuffled = rules[Catan.board] == Catan.RANDOM_NUMBERS) }

    /** With 5 players, a color drawn at random sits out a first game. */
    override fun colors(players: Int, rules: Rules, random: Random) = if (rules[Catan.board] == Catan.BEGINNER && players == 5) COLORS.random(random).let { COLORS - it + it } else super.colors(players, rules, random)

    override fun begun(state: CatanState, rules: Rules) = if (rules[Catan.board] == Catan.BEGINNER && state.duel == null) state.withStarts() else state

    /** With the rulebook's settlements and roads of each color, and the starting cards of the second settlement. One that nobody plays has only its settlements there. */
    private fun CatanState.withStarts(): CatanState {
        val starts = box.layout.starts
        val idle = neutrals.flatMap { seat -> starts.getValue(color(seat)).map { it.first to Building(seat) } }

        return seats.fold(copy(buildings = idle.toMap())) { state, seat ->
            val its = starts.getValue(color(seat))

            state.copy(buildings = state.buildings + its.associate { it.first to Building(seat) }, routes = state.routes + its.associate { it.second to Laid(seat, Build.ROAD) }).holding(seat, island.yields(its.last().first))
        }
    }
}
