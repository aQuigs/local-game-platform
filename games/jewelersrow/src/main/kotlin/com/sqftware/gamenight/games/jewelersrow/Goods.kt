package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.listed

/** What jewelry is paid for with. The guild's [SEAL] is good for any of the others. */
enum class Gem {
    GARNET,
    AMBER,
    JADE,
    LAPIS,
    PEARL,
    SEAL,
    ;

    val word = name.lowercase()
    val title = capitalized(name)
    val token = Token(TokenSheet.JEWELERSTOKENS.picture(ordinal), word)

    internal companion object {
        val stones = entries - SEAL
    }
}

typealias Price = Map<Gem, Int>

internal val Price.words get() = map { (gem, count) -> "$count ${gem.word}" }.listed()

/** The three rows that jewelry is sold in, each dearer than the one before. */
enum class Shop(internal val piece: String, val deck: Deck, private val designs: List<Design>) {
    STALL(
        "ring", Deck.STALL,
        listOf(
            Design(0, 0, 1, 1, 0, 1),
            Design(0, 0, 2, 0, 1, 0),
            Design(0, 0, 0, 3, 0, 0),
            Design(0, 0, 1, 0, 2, 1),
            Design(0, 0, 0, 1, 1, 2),
            Design(0, 1, 0, 2, 0, 2),
            Design(1, 0, 2, 0, 0, 3),
            Design(1, 0, 0, 0, 5, 0),
        ),
    ),
    PARLOR(
        "brooch", Deck.PARLOR,
        listOf(
            Design(1, 0, 3, 2, 0, 1),
            Design(1, 2, 0, 0, 3, 2),
            Design(2, 0, 0, 4, 2, 1),
            Design(2, 0, 5, 0, 0, 2),
            Design(2, 0, 0, 0, 3, 5),
            Design(3, 1, 0, 6, 0, 0),
        ),
    ),
    SALON(
        "necklace", Deck.SALON,
        listOf(
            Design(3, 0, 3, 3, 3, 4),
            Design(4, 0, 0, 7, 0, 1),
            Design(4, 3, 6, 0, 2, 0),
            Design(5, 3, 0, 0, 8, 0),
        ),
    ),
    ;

    val word = name.lowercase()
    val title = capitalized(name)

    /** Every design in each stone, so that none is any dearer than another. */
    val jewels: List<Jewel> by lazy { Gem.stones.flatMap { gem -> designs.mapIndexed { index, design -> design.of(this, gem, index + 1) } } }
}

/** What a piece is worth, and how many it costs of its own stone and of each after that in turn. */
class Design(private val points: Int, private vararg val costs: Int) {
    internal fun of(shop: Shop, gem: Gem, number: Int): Jewel {
        val stones = Gem.stones
        val price = costs.withIndex().filter { it.value > 0 }.associate { (after, count) -> stones[(gem.ordinal + after) % stones.size] to count }

        return Jewel(shop, gem, number, points, price.toSortedMap())
    }
}

/** A card: once bought, its [gem] is there to pay with at every turn. */
data class Jewel(val shop: Shop, val gem: Gem, val number: Int, val points: Int, val price: Price) {
    val name get() = "${gem.word} ${shop.piece}"
    val piece: ScannedCard get() = ScannedCard(CardSet.JEWELERS_ROW, "${shop.word}_${gem.word}_$number", listOfNotNull(name, points.takeIf { it > 0 }?.let(::points), "costs ${price.words}").joinToString())
}

/** What each patron is worth. */
internal const val PATRON_POINTS = 3

/** Someone who comes to whoever has bought enough of what they [like]. */
enum class Patron(val likes: Price) {
    CAPTAIN(likes(4, Gem.GARNET, Gem.JADE)),
    CHEF(likes(4, Gem.AMBER, Gem.LAPIS)),
    BOTANIST(likes(4, Gem.JADE, Gem.PEARL)),
    DIVER(likes(4, Gem.GARNET, Gem.LAPIS)),
    SOPRANO(likes(4, Gem.AMBER, Gem.PEARL)),
    JUDGE(likes(3, Gem.GARNET, Gem.AMBER, Gem.JADE)),
    PAINTER(likes(3, Gem.AMBER, Gem.JADE, Gem.LAPIS)),
    PILOT(likes(3, Gem.JADE, Gem.LAPIS, Gem.PEARL)),
    ASTRONOMER(likes(3, Gem.GARNET, Gem.LAPIS, Gem.PEARL)),
    MAYOR(likes(3, Gem.GARNET, Gem.AMBER, Gem.PEARL)),
    ;

    val title = "the ${capitalized(name)}"
    val token = Token(TokenSheet.JEWELERSTOKENS.picture(Gem.entries.size + ordinal), "$title, ${points(PATRON_POINTS)}, likes ${likes.words}")
}

private fun likes(each: Int, vararg gems: Gem): Price = gems.associateWith { each }

internal fun points(count: Int) = if (count == 1) "1 point" else "$count points"

private val jewels by lazy { Shop.entries.flatMap { it.jewels }.associateBy { it.piece } }
private val patrons by lazy { Patron.entries.associateBy { it.token } }

internal val ScannedCard.jewel: Jewel get() = jewels.getValue(this)
internal val Token.patron: Patron get() = patrons.getValue(this)
