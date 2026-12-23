package com.sqftware.gamenight.table

import kotlin.random.Random

/** What so many [hands] do at once on a [Filings] card at random: each carries hair up from the heap and along, a few times over. */
fun scribbled(random: Random, hands: Int, strokes: Int = 3): Drawing {
    val each = List(hands) { hand -> List(strokes) { stroke(random) }.flatten().map { Drawing.byHand(hand, it) }.toMutableList() }

    return Drawing(
        buildList {
            while (each.any { it.isNotEmpty() }) add(each.filter { it.isNotEmpty() }.random(random).removeFirst())
        },
    )
}

private fun stroke(random: Random): List<Int> {
    fun place(down: ClosedFloatingPointRange<Double>) = random.nextDouble(4.0, 73.0) to random.nextDouble(down.start, down.endInclusive)

    return Grooming.stroke(place(96.0..104.0), place(10.0..85.0), place(10.0..85.0)) + Drawing.LIFT
}
