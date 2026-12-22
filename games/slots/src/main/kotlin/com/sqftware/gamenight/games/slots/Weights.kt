package com.sqftware.gamenight.games.slots

import kotlin.random.Random

/** How likely each of several is, for one to be drawn. */
internal class Weights(private val each: List<Int>) {
    constructor(written: String) : this(written.split(' ').map(String::toInt))

    private val sum = each.sum()

    fun draw(random: Random): Int {
        var left = random.nextInt(sum)

        return each.indexOfFirst { left -= it; left < 0 }
    }
}
