package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then

/** What each of its levels [cost], and what a seat [needs] to start it, in the order of the cards' pictures. */
enum class Wonder(val title: String, val cost: List<Resource>, val needs: String) {
    CATHEDRAL("Cathedral", listOf(BRICK, GRAIN, ORE, ORE, ORE), "a city and 6 points"),
    BRIDGE("Great Bridge", listOf(LUMBER, LUMBER, LUMBER, GRAIN, WOOL), "a building on a purple square"),
    WALL("Great Wall", listOf(LUMBER, BRICK, BRICK, BRICK, GRAIN), "a building on a brown square"),
    MONUMENT("Monument", listOf(GRAIN, GRAIN, GRAIN, ORE, ORE), "a city on a harbor and a route of 5"),
    THEATER("Theater", listOf(LUMBER, BRICK, WOOL, WOOL, WOOL), "2 cities"),
}

/** So many [levels] of a [wonder], with a ship of its [builder]'s on its card once it has one. */
data class Work(val wonder: Wonder, val builder: Seat? = null, val levels: Int = 0) {
    val isFinished get() = levels == 4
}

/** The wonders that each seat may build one of, two of which need a building at the [strait] or the [wasteland]. Nobody starts there, nor at the rest of the [closed] corners. */
data class Wonders(val works: List<Work>, val strait: Set<Corner>, val wasteland: Set<Corner>, override val closed: Set<Corner>) : Own {
    fun of(seat: Seat) = works.firstOrNull { it.builder == seat }

    override fun ships(seat: Seat) = if (of(seat) == null) 0 else 1

    override fun hasWon(state: CatanState, seat: Seat): Boolean {
        val work = of(seat) ?: return false

        return work.isFinished || state.points(seat) >= state.scenario.winning && works.all { it == work || it.levels < work.levels }
    }

    override fun won(state: CatanState, seat: Seat) = of(seat)?.takeIf { it.isFinished }?.let { "finishes the ${it.wonder.title} and wins" } ?: super.won(state, seat)

    /** A ship goes onto the card of a wonder nobody builds, to start it, and a touch of its own card pays for the next level. */
    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        val own = of(turn)

        works.mapIndexedNotNull { at, work ->
            when {
                own == null && work.builder == null && left(turn, Build.SHIP) > 0 && canStart(work.wonder) ->
                    Move.Play(Piles.supply(turn), listOf(scenario.builds.indexOf(Build.SHIP)), Piles.builder(at)).then { working(at, work.copy(builder = turn), "starts the ${work.wonder.title}") }
                work == own && affords(work.wonder.cost) ->
                    Move.Flip(Piles.wonder(at), Piles.wonder(at)).then { withdrawn().paid(work.wonder.cost).working(at, work.copy(levels = work.levels + 1), "builds level ${work.levels + 1} of the ${work.wonder.title}") }
                else -> null
            }
        }
    }

    override fun ask(state: CatanState) = when (choices(state).firstOrNull()?.move) {
        is Move.Play -> "Put a ship on a wonder's card to start it"
        is Move.Flip -> "Touch your wonder to build its next level"
        else -> ""
    }

    private fun CatanState.working(at: Int, work: Work, told: String) = copy(own = this@Wonders.copy(works = works.toMutableList().also { it[at] = work }), notice = Notice(told, turn))

    /** Whether the mover has what it takes to start [wonder], counting the points it alone knows of. */
    fun CatanState.canStart(wonder: Wonder): Boolean {
        val cities = built(turn, isCity = true).keys

        return when (wonder) {
            Wonder.CATHEDRAL -> cities.isNotEmpty() && points(turn) >= 6
            Wonder.BRIDGE -> strait.any(::isOwn)
            Wonder.WALL -> wasteland.any(::isOwn)
            Wonder.MONUMENT -> island.harbors.keys.any { it.ends.any(cities::contains) } && longestRoad(turn) >= 5
            Wonder.THEATER -> cities.size >= 2
        }
    }
}

/** Lays out the cards of the wonders beside a map with these corners marked, each by a hex and which of its corners it is. */
internal fun wonders(strait: String, wasteland: String, others: String): Chart.(CatanState) -> CatanState = { state ->
    val cards = Wonder.entries.flatMap { wonder -> List(if (state.box == Box.EXTENDED && wonder in setOf(Wonder.CATHEDRAL, Wonder.BRIDGE)) 2 else 1) { Work(wonder) } }
    val (purple, brown, red) = listOf(strait, wasteland, others).map { corners(it).toSet() }

    state.copy(own = Wonders(cards, purple, brown, closed = purple + brown + red))
}
