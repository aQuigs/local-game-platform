package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.stock
import com.sqftware.gamenight.table.twoDigits
import kotlin.random.Random
import kotlinx.serialization.Serializable

enum class Kind { GROCERY, SMALL, PRIZE, CAR, TRIP }

/** What costs about so many [cents] in a store. Only groceries don't come to whole dollars. */
@Serializable
data class Product(val kind: Kind, val cents: Int, val name: String, val line: String) {
    val dollars: Int get() = cents / 100

    val price: String get() = if (kind == Kind.GROCERY) "$$dollars.${(cents % 100).twoDigits}" else dollars.dollars
}

internal val products: List<Product> by lazy {
    stock("priceisright/products.txt").map { text ->
        val (kind, price, name, line) = text.split('|')

        Product(Kind.valueOf(kind.uppercase()), price.substringBefore('.').toInt() * 100 + price.substringAfter('.', "0").toInt(), name, line)
    }
}

/** Where everything for a game comes from: what was not [had] in one before goes first, and nothing twice while there is something else. */
internal class Store(private val random: Random, had: List<String>) {
    private val sold = had.toMutableList()

    /** So [many] that cost [under] so many dollars. */
    fun take(kind: Kind, many: Int, under: Int = Int.MAX_VALUE): List<Product> =
        products.filter { it.kind == kind && it.dollars < under }.drawn(many, random, sold) { it.name }.also { sold += it.map(Product::name) }

    fun take(kind: Kind): Product = take(kind, 1).single()

    /** So [many] that together are what is wanted. */
    fun take(kind: Kind, many: Int, isFit: (List<Product>) -> Boolean): List<Product> =
        products.filter { it.kind == kind }.let { all -> all.drawn(all.size, random, sold) { it.name } }.windowed(many).first(isFit).also { sold += it.map(Product::name) }
}
