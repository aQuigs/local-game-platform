package com.sqftware.gamenight.table

import kotlin.random.Random

/** What takes a seat out of a game that lasts until all have cashed out, once it is late: a large stack outlasts any evening. */
fun Snapshot.goingHome(random: Random): Move? {
    val going = moves.filter { it !is Move.Arrange }.takeIf { version > 300 }.orEmpty()

    return cashOut.takeIf { it in going } ?: going.randomOrNull(random)
}
