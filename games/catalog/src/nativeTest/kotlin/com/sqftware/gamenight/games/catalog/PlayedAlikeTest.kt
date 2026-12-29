package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.stock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

/** A phone of either kind hosts the very same games, and one that works out for itself what physics comes to, as each does in Jenga, sees what the others see. */
class PlayedAlikeTest {
    /** The steps of each game by its name, as `PlayedOnJavaTest` wrote them down. */
    private val onJava = stock("played.txt").map { it.split('\t') }.associate { it.first() to it.drop(1) }

    @Test
    fun everyGameComesToTheSameAsOnJava() {
        // Side by side, since it takes minutes
        val apart = runBlocking(Dispatchers.Default) { Catalog.map { async { it.apartFrom(onJava.getValue(it.name)) } }.awaitAll() }

        assertEquals(emptyList(), apart.filterNotNull())
    }

    private fun Game<*>.apartFrom(there: List<String>): String? {
        val here = runCatching { played() }.getOrElse { return "$name fails: $it" }

        return if (here == there) null else "$name at step ${(here zip there).indexOfFirst { (here, there) -> here != there }}, of ${here.size} here and ${there.size} there"
    }
}
