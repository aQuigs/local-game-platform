package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** A game on one device, played at [random], where what happens by itself does so now and then, or when nobody can do anything. */
class Play(live: LiveGame, private val random: Random) {
    private val due = mutableListOf<() -> Unit>()

    val links: List<SeatLink> = live.hosted({ _, next -> due += next })
    val isOver: Boolean get() = links.first().now().outcome != null

    /** Goes on by so many [steps], or to the end. Fails where it waits on nobody. */
    fun on(steps: Int): Unit = repeat(steps) {
        if (isOver) return
        val able = links.filter { it.now().moves.isNotEmpty() }
        check(able.isNotEmpty() || due.isNotEmpty()) { "It waits on nobody" }

        if (able.isEmpty() || due.isNotEmpty() && random.nextInt(8) == 0) {
            due.removeFirst().invoke()
        } else {
            val link = able.random(random)
            link.now().let { now -> now.sensibleMove(random)?.let { link.play(it, now.version) } }
        }
    }

    private fun SeatLink.now(): Snapshot = runBlocking { snapshots.first() }
}
