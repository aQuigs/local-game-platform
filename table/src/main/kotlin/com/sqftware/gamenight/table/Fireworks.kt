package com.sqftware.gamenight.table

/**
 * A front of [CardSet.HANABI]: over a sky that they all have, [bursts] of the firework that comes [at] a place in a sheet with one of each color, and over those
 * these [symbols] of `cards/hanabi.svg`, in one [ink].
 */
class Fireworks private constructor(val at: Int, val ink: String, val bursts: List<Burst>, val symbols: List<String>) {
    /** Where one is, and how [wide], as parts of the card's width, but [top] of its height. */
    class Burst(x: Float, y: Float, across: Float) {
        val left = (x - across / 2) / WIDE
        val top = (y - across / 2) / TALL
        val wide = across / WIDE
    }

    companion object {
        // As tools/hanabicards.py has them, with places on a card so large
        private const val WIDE = 353
        private const val TALL = 494
        private val INKS = mapOf("red" to "#d8483a", "yellow" to "#eed033", "green" to "#a9c94c", "blue" to "#9ccbe6", "white" to "#ecebec", "multicolor" to "#000000")
        private val BURSTS = listOf(
            listOf(Burst(170f, 254f, 250f)),
            listOf(Burst(113f, 299.5f, 154f), Burst(205f, 229f, 204f)),
            listOf(Burst(103.5f, 309f, 140f), Burst(212f, 254.5f, 190f), Burst(129.5f, 186f, 120f)),
            listOf(Burst(217.5f, 213f, 184f), Burst(141.5f, 320f, 114f), Burst(106.5f, 252f, 141f), Burst(213f, 289f, 100f)),
            listOf(Burst(119.5f, 314f, 132.5f), Burst(175.5f, 245.5f, 164f), Burst(232f, 180.5f, 104f), Burst(112.5f, 188f, 124f), Burst(259f, 253.5f, 100f)),
        )

        /** By what their cards are called. */
        val all: Map<String, Fireworks> = INKS.entries.flatMapIndexed { at, (color, ink) ->
            // Its numbers and lights are in bands of every ink, so they are symbols of their own
            val own = if (color == "multicolor") "_MULTICOLOR" else ""

            BURSTS.mapIndexed { index, bursts ->
                val number = index + 1

                "${color}_$number" to Fireworks(at, ink, bursts, listOf("TOWN", "LIGHTS$own", "$number$own", color.uppercase()).map { "HANABI_$it" })
            }
        }.toMap()

        /** Null for any other card. */
        fun of(card: ScannedCard): Fireworks? = if (card.set == CardSet.HANABI) all[card.card] else null
    }
}
