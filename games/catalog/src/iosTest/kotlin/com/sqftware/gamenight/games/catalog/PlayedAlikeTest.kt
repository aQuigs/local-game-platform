package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.table.stock
import kotlin.test.Test
import kotlin.test.assertEquals

/** A phone of either kind hosts the very same games, and one that works out for itself what physics comes to, as each does in Jenga, sees what the others see. */
class PlayedAlikeTest {
    /** The steps of each game by its name, as `PlayedOnJavaTest` wrote them down. */
    private val onJava = stock("played.txt").map { it.split('\t') }.associate { it.first() to it.drop(1) }

    @Test
    fun everyGameComesToTheSameAsOnJava() {
        val apart = Catalog.mapNotNull { game ->
            val there = onJava.getValue(game.name)
            val here = runCatching { game.played() }.getOrElse { return@mapNotNull "${game.name} fails: $it" }

            if (here == there) null else "${game.name} at step ${(here zip there).indexOfFirst { (here, there) -> here != there }}, of ${here.size} here and ${there.size} there"
        }

        assertEquals(emptyList(), apart)
    }
}
