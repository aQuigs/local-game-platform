package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.ById
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** In the order that they are traveled, each to the right of the one before it. */
enum class Kingdom {
    ARISILON,
    BRYNTHIA,
    DURNIN,
    ZENON,
    ;

    val title = capitalized(name)

    fun after(steps: Int) = entries[(ordinal + steps) % entries.size]
}

/** What a space is, with the [key] of the tower that is pressed there, and what is said of whoever [does] so. */
enum class Place(val key: String, val does: String) {
    PLAIN("Move", "moves"),
    TOMB("Tomb", "opens the Tomb"),
    RUIN("Ruin", "opens the Ruin"),
    BAZAAR("Bazaar", "enters the Bazaar"),
    SANCTUARY("Sanctuary", "enters the Sanctuary"),
    CITADEL("Citadel", "enters the Citadel"),
    DARKTOWER("Dark Tower", "storms the tower"),
    FRONTIER("Frontier", "comes to the frontier"),
}

/**
 * A space of the board, from a [line] of its map: what it is called, its place and kingdom, its center, what touches it, and for a Citadel where its flag stands.
 * A frontier is in the kingdom that it leads out of, until it has opened.
 */
@Serializable(with = SpaceById::class)
class Space internal constructor(line: List<String>) {
    @Transient
    val place = Place.valueOf(line[1])
    @Transient
    val kingdom = Kingdom.valueOf(line[2])
    @Transient
    val pile = PileId(line[0])
    @Transient
    val center = point(line[3])
    @Transient
    val flag = line.getOrNull(5)?.let(::point)

    @Transient
    val title = if (place == Place.PLAIN) "${kingdom.title} ${pile.name.drop(1)}" else "${place.key} of ${kingdom.title}"

    val touching: Set<Space> by lazy { line[4].split(' ').map(Realm::space).toSet() }

    private fun point(written: String) = written.split(' ').map(String::toInt).let { (x, y) -> Point(x, y) }

    override fun toString() = pile.name
}

internal object SpaceById : ById<Space>("darktower.Space", { it.pile.name }, Realm::spaces)

/** The map, as the rules know it. */
object Realm {
    val spaces: List<Space> = stock("darktower/spaces.txt").map { Space(it.split('|')) }

    private val named = spaces.associateBy { it.pile.name }

    fun space(name: String): Space = named.getValue(name)

    /** Each kingdom has one of every place but the plain one. */
    fun space(place: Place, kingdom: Kingdom): Space = spaces.first { it.place == place && it.kingdom == kingdom }

    /**
     * Where a pawn of [band] may be when its key is pressed, if it was on the space [from] when its turn began. The space that the Dragon is on
     * is closed to it, and so is most of what is not in the kingdom that it is in. Pegasus lands in the next kingdom only on a building.
     */
    fun reach(band: Band, from: Space, dragon: Space?, pegasus: PegasusMode): Set<Space> {
        fun isOpen(space: Space) = space != dragon && when (space.place) {
            Place.CITADEL -> space.kingdom == band.home
            Place.DARKTOWER -> space.kingdom == band.home && band.isBack
            Place.FRONTIER -> !band.isBack
            else -> true
        }

        val stepped = from.touching.filter { it.kingdom == band.kingdom }
        val skies = band.skies(pegasus)
        val flown = spaces.filter { it.kingdom in skies && (it.kingdom == band.kingdom || it.place != Place.PLAIN) }
        val landed = (listOf(from) + flown).filter { it.place != Place.FRONTIER }

        return (stepped + landed).filterTo(mutableSetOf(), ::isOpen)
    }
}
