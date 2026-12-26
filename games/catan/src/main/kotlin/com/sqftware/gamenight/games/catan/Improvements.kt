package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** What cities learn, paid for with a [commodity]: the [titles] of its levels, and the progress [cards] it draws, as many of each as there are, with this [back]. */
enum class Area(val commodity: Resource, val titles: List<String>, val back: Print, cards: Map<Print, Int>) {
    TRADE(
        Resource.CLOTH, listOf("Market", "Trading House", "Merchant Guild", "Bank", "Great Exchange"), Print.TRADE_CARD,
        mapOf(Print.COMMERCIAL_HARBOR to 2, Print.MASTER_MERCHANT to 2, Print.MERCHANT to 6, Print.MERCHANT_FLEET to 2, Print.RESOURCE_MONOPOLY to 4, Print.TRADE_MONOPOLY to 2),
    ),
    POLITICS(
        Resource.COIN, listOf("Town Hall", "Church", "Fortress", "Cathedral", "High Assembly"), Print.POLITICS_CARD,
        mapOf(
            Print.BISHOP to 2, Print.CONSTITUTION to 1, Print.DESERTER to 2, Print.DIPLOMAT to 2, Print.INTRIGUE to 2, Print.SABOTEUR to 2, Print.SPY to 3, Print.WARLORD to 2,
            Print.WEDDING to 2,
        ),
    ),
    SCIENCE(
        Resource.PAPER, listOf("Abbey", "Library", "Aqueduct", "Theater", "University"), Print.SCIENCE_CARD,
        mapOf(
            Print.ALCHEMIST to 2, Print.CRANE to 2, Print.ENGINEER to 1, Print.INVENTOR to 2, Print.IRRIGATION to 2, Print.MEDICINE to 2, Print.MINING to 2, Print.PRINTER to 1,
            Print.ROADS to 2, Print.SMITH to 2,
        ),
    ),
    ;

    val cards = cards.flatMap { (card, count) -> List(count) { card } }

    companion object {
        /** The level that has an ability of its own, and those that win a metropolis and keep it for good. */
        const val ABLE = 3
        const val GREAT = 4
        const val GREATEST = 5

        fun of(card: Print) = entries.first { card in it.cards }
    }
}

internal fun CatanState.level(seat: Seat, area: Area) = realm.levels[seat.index].getValue(area)

/** To trade commodities 2:1, to make knights mighty, or to get something of every roll. */
internal fun CatanState.hasAbility(seat: Seat, area: Area) = level(seat, area) >= Area.ABLE

/** What the next level in [area] costs the mover. */
internal fun CatanState.price(area: Area) = List(level(turn, area) + if (realm.cranes > 0) 0 else 1) { area.commodity }

/** The cities of [seat] that could have a metropolis. */
internal fun CatanState.plainCities(seat: Seat) = built(seat, isCity = true).keys - realm.metropolises.values.toSet()

/** Only with a city, and past the third level only with one that could have a metropolis, or that has this one. */
internal fun CatanState.mayImprove(area: Area) = level(turn, area).let { level ->
    level < Area.GREATEST && built(turn, isCity = true).isNotEmpty() && (level < Area.ABLE || realm.founder(this, area) == turn || plainCities(turn).isNotEmpty())
}

/** A touch on the marker of the next level buys it. */
internal fun CatanState.improving(): List<Choice<CatanState>> =
    Area.entries.filter { mayImprove(it) && affords(price(it)) }.map { area -> Piles.marker(turn, area).touched.then { improved(area) } }

/** The first at the fourth level gets the metropolis, and the first at the fifth keeps it, or takes it from whoever has it. */
private fun CatanState.improved(area: Area): CatanState {
    val level = level(turn, area) + 1
    val founder = realm.founder(this, area)
    val now = withdrawn().paid(price(area)).ruled { copy(levels = levels.with(turn, levels[turn.index] + (area to level)), cranes = maxOf(0, cranes - 1)) }
        .copy(notice = Notice("builds the ${area.titles[level - 1]}", turn))
    val isWon = level >= Area.GREAT && founder != turn && (founder == null || level(founder, area) < level)

    return if (isWon) now.ruled { copy(metropolises = metropolises - area) }.founding(area) else now
}

/** At once where only one city can have it. */
private fun CatanState.founding(area: Area) = plainCities(turn).singleOrNull()?.let { founded(area, it) } ?: copy(phase = Founding(area))

private fun CatanState.founded(area: Area, city: Corner) =
    ruled { copy(metropolises = metropolises + (area to city)) }.copy(notice = Notice("has the metropolis of ${area.name.lowercase()}", turn))

/** The mover says which of its cities is the metropolis of [area]. */
@Serializable
internal data class Founding(val area: Area) : Phase.Aside {
    override fun spots(state: CatanState) = with(state) { plainCities(turn).map { city -> Spot(Build.METROPOLIS, Piles.corner(city), turn) { founded(area, city) } } }

    override fun ask(state: CatanState, seat: Seat) = "Choose a city for the metropolis"
}

/** Walls go under any city without them. */
internal fun CatanState.walling() = (built(turn, isCity = true).keys - realm.walls).map { city -> Spot(Build.WALL, Piles.corner(city), turn) { ruled { copy(walls = walls + city) } } }
